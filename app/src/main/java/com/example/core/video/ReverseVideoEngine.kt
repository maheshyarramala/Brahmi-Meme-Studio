package com.example.core.video

import android.graphics.Bitmap
import android.media.AudioFormat
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaCodecList
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.media.MediaMuxer
import android.os.StatFs
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import kotlin.coroutines.coroutineContext
import kotlin.math.ceil
import kotlin.math.min
import kotlin.math.roundToLong

enum class ReverseAudioMode(val label: String) {
    MUTE("Mute Audio"),
    REVERSE_AUDIO("Reverse Audio")
}

/**
 * Genuine offline, bounded-memory Reverse Video encoder using Android MediaMetadataRetriever,
 * MediaExtractor, MediaCodec (H.264 + optional AAC), and MediaMuxer.
 *
 * Design guarantees:
 * - Never loads the entire video or audio file into RAM (at most 1 frame Bitmap + small chunk buffers).
 * - Independent audio handling: Mute (default) or chunked on-disk 16-bit PCM reversal re-encoded to AAC.
 * - Pre-flight storage exhaustion check via StatFs before encoding starts.
 * - Cooperative cancellation and guaranteed MediaCodec/MediaMuxer/MediaExtractor release + temp cleanup.
 * - Fails with clear, actionable messages when codec/format/storage limits are hit.
 */
object ReverseVideoEngine {

    const val MAX_OFFLINE_REVERSE_DURATION_MS = 60_000L
    const val SAFETY_STORAGE_MARGIN_BYTES = 25L * 1024L * 1024L
    private const val CHUNK_BYTES = 64 * 1024
    private const val TIMEOUT_US = 10_000L

    data class ReverseConfig(
        val trimStartMs: Long,
        val trimEndMs: Long,
        val fps: Int = 24,
        val maxLongSidePx: Int = 720,
        val audioMode: ReverseAudioMode = ReverseAudioMode.MUTE
    )

    data class ReverseResult(
        val outputFile: File,
        val widthPx: Int,
        val heightPx: Int,
        val durationMs: Long,
        val frameCount: Int,
        val hasReversedAudio: Boolean
    )

    /** Returns true if clip duration is within safe offline reversal bounds. */
    fun isDurationSafeForOfflineReverse(durationMs: Long): Boolean =
        durationMs in 200L..MAX_OFFLINE_REVERSE_DURATION_MS

    /** Computes even, H.264-compatible dimensions capped at [maxLongSidePx]. */
    fun computeSafeDimensions(srcW: Int, srcH: Int, maxLongSidePx: Int = 720): Pair<Int, Int> {
        val safeW = srcW.coerceAtLeast(64)
        val safeH = srcH.coerceAtLeast(64)
        val cap = maxLongSidePx.coerceIn(128, 1280)
        val longest = maxOf(safeW, safeH)
        val scale = if (longest > cap) cap.toFloat() / longest.toFloat() else 1f
        val evenW = ((safeW * scale).toInt().coerceAtLeast(64) / 2) * 2
        val evenH = ((safeH * scale).toInt().coerceAtLeast(64) / 2) * 2
        return evenW to evenH
    }

    /** Generates descending source timestamps (microseconds) for exact reverse frame ordering. */
    fun computeReversedTimestampsUs(trimStartMs: Long, trimEndMs: Long, fps: Int): LongArray {
        val safeFps = fps.coerceIn(10, 30)
        val startMs = trimStartMs.coerceAtLeast(0L)
        val endMs = trimEndMs.coerceAtLeast(startMs + 200L)
        val durationMs = endMs - startMs
        val stepUs = 1_000_000.0 / safeFps.toDouble()
        val count = ceil((durationMs * 1000.0) / stepUs).toInt().coerceIn(2, safeFps * 65)
        val startUs = startMs * 1000L
        val endUs = (endMs * 1000L).coerceAtLeast(startUs + 1_000L)
        return LongArray(count) { idx ->
            val t = endUs - (idx * stepUs).roundToLong()
            t.coerceIn(startUs, endUs)
        }
    }

    /** Estimates disk bytes required for temporary PCM scratch + encoded MP4 output. */
    fun estimateRequiredBytes(widthPx: Int, heightPx: Int, durationMs: Long, fps: Int, reverseAudio: Boolean): Long {
        val seconds = (durationMs.coerceAtLeast(1000L)) / 1000.0
        val pixels = widthPx.toLong() * heightPx.toLong()
        val estVideoBps = (pixels * fps * 0.14).toLong().coerceIn(800_000L, 6_000_000L)
        val videoBytes = ((estVideoBps / 8L) * seconds).toLong()
        // 48kHz stereo 16-bit PCM = ~192 KB/s; keep 2x for src + reversed scratch
        val audioScratchBytes = if (reverseAudio) (seconds * 192_000L * 2L).toLong() else 0L
        return videoBytes + audioScratchBytes + (4L * 1024L * 1024L)
    }

    /** Returns true only for 16-bit signed linear PCM that [reversePcm16File] can safely reverse. */
    fun isPcm16Encoding(pcmEncoding: Int): Boolean =
        pcmEncoding == AudioFormat.ENCODING_PCM_16BIT

    /**
     * Reverses a raw 16-bit PCM file on disk using bounded chunk buffers (never loads full file in RAM).
     * Reverses by complete multi-channel sample frames so stereo L/R channels stay properly paired.
     */
    fun reversePcm16File(srcFile: File, dstFile: File, channels: Int): Boolean {
        if (!srcFile.exists() || srcFile.length() == 0L) return false
        val frameSize = (channels.coerceAtLeast(1) * 2) // 16-bit = 2 bytes per sample
        val totalBytes = srcFile.length() - (srcFile.length() % frameSize)
        if (totalBytes < frameSize) return false
        val chunkFrames = (CHUNK_BYTES / frameSize).coerceAtLeast(1)
        val bufBytes = chunkFrames * frameSize
        val readBuf = ByteArray(bufBytes)
        val revBuf = ByteArray(bufBytes)

        RandomAccessFile(srcFile, "r").use { reader ->
            FileOutputStream(dstFile).use { writer ->
                var remaining = totalBytes
                while (remaining > 0L) {
                    val toRead = min(remaining, bufBytes.toLong()).toInt()
                    val startOffset = remaining - toRead
                    reader.seek(startOffset)
                    reader.readFully(readBuf, 0, toRead)
                    val framesInChunk = toRead / frameSize
                    for (f in 0 until framesInChunk) {
                        val srcIdx = (framesInChunk - 1 - f) * frameSize
                        val dstIdx = f * frameSize
                        System.arraycopy(readBuf, srcIdx, revBuf, dstIdx, frameSize)
                    }
                    writer.write(revBuf, 0, toRead)
                    remaining -= toRead
                }
            }
        }
        return dstFile.exists() && dstFile.length() == totalBytes
    }

    /** Converts ARGB_8888 pixels to YUV420 Semi-Planar (NV12) for hardware/software H.264 encoders. */
    fun argbToNv12(argb: IntArray, width: Int, height: Int, outYuv: ByteArray) {
        val frameSize = width * height
        var yIndex = 0
        var uvIndex = frameSize
        for (j in 0 until height) {
            val rowOff = j * width
            val evenRow = (j and 1) == 0
            for (i in 0 until width) {
                val px = argb[rowOff + i]
                val r = (px shr 16) and 0xFF
                val g = (px shr 8) and 0xFF
                val b = px and 0xFF
                val y = ((66 * r + 129 * g + 25 * b + 128) shr 8) + 16
                outYuv[yIndex++] = y.coerceIn(16, 235).toByte()
                if (evenRow && (i and 1) == 0 && uvIndex + 1 < outYuv.size) {
                    val u = ((-38 * r - 74 * g + 112 * b + 128) shr 8) + 128
                    val v = ((112 * r - 94 * g - 18 * b + 128) shr 8) + 128
                    outYuv[uvIndex++] = u.coerceIn(16, 240).toByte()
                    outYuv[uvIndex++] = v.coerceIn(16, 240).toByte()
                }
            }
        }
    }

    /** Converts ARGB_8888 pixels to YUV420 Planar (I420) for encoders preferring planar buffers. */
    fun argbToI420(argb: IntArray, width: Int, height: Int, outYuv: ByteArray) {
        val frameSize = width * height
        val chromaSize = frameSize / 4
        var yIndex = 0
        var uIndex = frameSize
        var vIndex = frameSize + chromaSize
        for (j in 0 until height) {
            val rowOff = j * width
            val evenRow = (j and 1) == 0
            for (i in 0 until width) {
                val px = argb[rowOff + i]
                val r = (px shr 16) and 0xFF
                val g = (px shr 8) and 0xFF
                val b = px and 0xFF
                val y = ((66 * r + 129 * g + 25 * b + 128) shr 8) + 16
                outYuv[yIndex++] = y.coerceIn(16, 235).toByte()
                if (evenRow && (i and 1) == 0 && vIndex < outYuv.size) {
                    val u = ((-38 * r - 74 * g + 112 * b + 128) shr 8) + 128
                    val v = ((112 * r - 94 * g - 18 * b + 128) shr 8) + 128
                    outYuv[uIndex++] = u.coerceIn(16, 240).toByte()
                    outYuv[vIndex++] = v.coerceIn(16, 240).toByte()
                }
            }
        }
    }

    @Suppress("DEPRECATION")
    private fun chooseYuvColorFormat(): Int {
        val list = MediaCodecList(MediaCodecList.REGULAR_CODECS)
        for (info in list.codecInfos) {
            if (!info.isEncoder) continue
            if (!info.supportedTypes.any { it.equals(MediaFormat.MIMETYPE_VIDEO_AVC, ignoreCase = true) }) continue
            val caps = runCatching { info.getCapabilitiesForType(MediaFormat.MIMETYPE_VIDEO_AVC) }.getOrNull() ?: continue
            val fmts = caps.colorFormats
            if (fmts.contains(MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420SemiPlanar)) {
                return MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420SemiPlanar
            }
            if (fmts.contains(MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420Planar)) {
                return MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420Planar
            }
        }
        return MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420Flexible
    }

    /**
     * Reverses [sourceFile] into [outputFile] using bounded frame & audio chunk processing.
     * Cleans up all temporary scratch files and partially written outputs on error/cancellation.
     */
    suspend fun reverseVideoToMp4(
        sourceFile: File,
        outputFile: File,
        tempDir: File,
        config: ReverseConfig,
        onProgress: (percent: Int, stage: String) -> Unit
    ): ReverseResult = withContext(Dispatchers.IO) {
        if (!sourceFile.exists() || sourceFile.length() == 0L) {
            error("Source video file is missing or empty.")
        }
        val durationMs = (config.trimEndMs - config.trimStartMs).coerceAtLeast(0L)
        if (!isDurationSafeForOfflineReverse(durationMs)) {
            error("Offline reverse supports clips up to ${MAX_OFFLINE_REVERSE_DURATION_MS / 1000}s. Trim or split the clip first.")
        }

        val retriever = MediaMetadataRetriever()
        val tempFiles = mutableListOf<File>()
        var videoEncoder: MediaCodec? = null
        var audioEncoder: MediaCodec? = null
        var muxer: MediaMuxer? = null
        var muxerStarted = false

        try {
            retriever.setDataSource(sourceFile.absolutePath)
            val rawW = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0
            val rawH = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0
            val rotation = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
            if (rawW <= 0 || rawH <= 0) {
                error("Could not read video dimensions from source clip.")
            }
            val dispW = if (rotation == 90 || rotation == 270) rawH else rawW
            val dispH = if (rotation == 90 || rotation == 270) rawW else rawH
            val (outW, outH) = computeSafeDimensions(dispW, dispH, config.maxLongSidePx)
            val safeFps = config.fps.coerceIn(10, 30)
            val timestampsUs = computeReversedTimestampsUs(config.trimStartMs, config.trimEndMs, safeFps)

            val wantAudioReverse = config.audioMode == ReverseAudioMode.REVERSE_AUDIO
            val reqBytes = estimateRequiredBytes(outW, outH, durationMs, safeFps, wantAudioReverse)
            val availBytes = runCatching {
                val stat = StatFs(tempDir.absolutePath)
                stat.availableBlocksLong * stat.blockSizeLong
            }.getOrDefault(Long.MAX_VALUE)
            if (availBytes < reqBytes + SAFETY_STORAGE_MARGIN_BYTES) {
                error("Insufficient storage for offline reverse. Free up space and retry.")
            }

            // Optional Phase A: Decode & reverse 16-bit PCM audio on disk (bounded 64KB buffers)
            val reversedAudioFile = if (wantAudioReverse) {
                onProgress(5, "Reversing audio track…")
                decodeAndReverseAudio(sourceFile, tempDir, config.trimStartMs, config.trimEndMs, tempFiles)
            } else null

            // Phase B: Configure H.264 encoder & optional AAC encoder
            val colorFmt = chooseYuvColorFormat()
            @Suppress("DEPRECATION")
            val useSemiPlanar = colorFmt != MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420Planar
            val videoBitrate = (outW.toLong() * outH.toLong() * safeFps * 0.14).toInt().coerceIn(800_000, 6_000_000)
            val vFormat = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, outW, outH).apply {
                setInteger(MediaFormat.KEY_COLOR_FORMAT, colorFmt)
                setInteger(MediaFormat.KEY_BIT_RATE, videoBitrate)
                setInteger(MediaFormat.KEY_FRAME_RATE, safeFps)
                setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
            }

            val activeVideoEncoder = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC).apply {
                configure(vFormat, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
                start()
            }
            videoEncoder = activeVideoEncoder

            var audioSampleRate = 44_100
            var audioChannels = 1
            if (reversedAudioFile != null) {
                audioSampleRate = reversedAudioFile.sampleRate
                audioChannels = reversedAudioFile.channels
                val aFormat = MediaFormat.createAudioFormat(
                    MediaFormat.MIMETYPE_AUDIO_AAC,
                    audioSampleRate,
                    audioChannels
                ).apply {
                    setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC)
                    setInteger(MediaFormat.KEY_BIT_RATE, if (audioChannels >= 2) 128_000 else 96_000)
                    setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, CHUNK_BYTES)
                }
                audioEncoder = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_AAC).apply {
                    configure(aFormat, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
                    start()
                }
            }

            outputFile.parentFile?.mkdirs()
            val activeMuxer = MediaMuxer(outputFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            muxer = activeMuxer

            val vBufInfo = MediaCodec.BufferInfo()
            val aBufInfo = MediaCodec.BufferInfo()
            var videoTrackIdx = -1
            var audioTrackIdx = -1
            val needAudioTrack = audioEncoder != null

            fun maybeStartMuxer() {
                if (muxerStarted) return
                val vReady = videoTrackIdx >= 0
                val aReady = !needAudioTrack || audioTrackIdx >= 0
                if (vReady && aReady) {
                    activeMuxer.start()
                    muxerStarted = true
                }
            }

            fun drainVideo(endOfStream: Boolean) {
                while (true) {
                    val outIdx = activeVideoEncoder.dequeueOutputBuffer(vBufInfo, TIMEOUT_US)
                    when {
                        outIdx == MediaCodec.INFO_TRY_AGAIN_LATER -> if (!endOfStream) return
                        outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                            videoTrackIdx = activeMuxer.addTrack(activeVideoEncoder.outputFormat)
                            maybeStartMuxer()
                        }
                        outIdx >= 0 -> {
                            val outBuf = activeVideoEncoder.getOutputBuffer(outIdx)
                            if (outBuf != null && vBufInfo.size > 0 && muxerStarted && videoTrackIdx >= 0) {
                                if ((vBufInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0) {
                                    outBuf.position(vBufInfo.offset)
                                    outBuf.limit(vBufInfo.offset + vBufInfo.size)
                                    activeMuxer.writeSampleData(videoTrackIdx, outBuf, vBufInfo)
                                }
                            }
                            activeVideoEncoder.releaseOutputBuffer(outIdx, false)
                            if ((vBufInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) return
                        }
                    }
                }
            }

            fun drainAudio(endOfStream: Boolean) {
                val enc = audioEncoder ?: return
                while (true) {
                    val outIdx = enc.dequeueOutputBuffer(aBufInfo, TIMEOUT_US)
                    when {
                        outIdx == MediaCodec.INFO_TRY_AGAIN_LATER -> if (!endOfStream) return
                        outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                            audioTrackIdx = activeMuxer.addTrack(enc.outputFormat)
                            maybeStartMuxer()
                        }
                        outIdx >= 0 -> {
                            val outBuf = enc.getOutputBuffer(outIdx)
                            if (outBuf != null && aBufInfo.size > 0 && muxerStarted && audioTrackIdx >= 0) {
                                if ((aBufInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0) {
                                    outBuf.position(aBufInfo.offset)
                                    outBuf.limit(aBufInfo.offset + aBufInfo.size)
                                    activeMuxer.writeSampleData(audioTrackIdx, outBuf, aBufInfo)
                                }
                            }
                            enc.releaseOutputBuffer(outIdx, false)
                            if ((aBufInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) return
                        }
                    }
                }
            }

            // Interleaved, deadlock-free audio + video encoding loop (1 Bitmap in RAM at a time).
            // Kick off audio encoder format negotiation by draining a single frame if present,
            // then pump audio in lockstep with each video frame's PTS so MediaMuxer starts promptly
            // and writes well-interleaved MP4 chunks.
            val argb = IntArray(outW * outH)
            val yuv = ByteArray(outW * outH * 3 / 2)
            val frameDurationUs = 1_000_000L / safeFps.toLong()
            val audioStream = reversedAudioFile?.file?.inputStream()
            val audioFrameBytes = audioChannels * 2
            val audioReadBuf = ByteArray(4096)
            var audioFramesFed = 0L
            var audioEof = (audioStream == null || audioEncoder == null)
            var audioFormatRequested = false

            fun pumpAudioUpTo(targetPtsUs: Long, flushAll: Boolean) {
                val enc = audioEncoder ?: return
                val stream = audioStream ?: return
                if (audioEof) return
                var guard = 0
                while (!audioEof && guard < 120) {
                    val currentAudioPtsUs = (audioFramesFed * 1_000_000L) / audioSampleRate.toLong()
                    if (!flushAll && audioFormatRequested && currentAudioPtsUs > targetPtsUs) break
                    val inIdx = enc.dequeueInputBuffer(TIMEOUT_US)
                    if (inIdx >= 0) {
                        val inBuf = enc.getInputBuffer(inIdx)
                        val read = stream.read(audioReadBuf)
                        if (read <= 0) {
                            enc.queueInputBuffer(inIdx, 0, 0, currentAudioPtsUs, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                            audioEof = true
                        } else if (inBuf != null) {
                            val aligned = read - (read % audioFrameBytes)
                            if (aligned > 0) {
                                inBuf.clear()
                                inBuf.put(audioReadBuf, 0, aligned)
                                enc.queueInputBuffer(inIdx, 0, aligned, currentAudioPtsUs, 0)
                                audioFramesFed += aligned / audioFrameBytes
                                audioFormatRequested = true
                            } else {
                                enc.queueInputBuffer(inIdx, 0, 0, currentAudioPtsUs, 0)
                            }
                        }
                    }
                    drainAudio(endOfStream = false)
                    guard++
                }
            }

            try {
                for (i in timestampsUs.indices) {
                    coroutineContext.ensureActive()
                    val videoPtsUs = i * frameDurationUs
                    val rawBmp = retriever.getFrameAtTime(timestampsUs[i], MediaMetadataRetriever.OPTION_CLOSEST)
                        ?: retriever.getFrameAtTime(timestampsUs[i], MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                    val scaledBmp = if (rawBmp != null) {
                        if (rawBmp.width == outW && rawBmp.height == outH) rawBmp
                        else Bitmap.createScaledBitmap(rawBmp, outW, outH, true).also {
                            if (it !== rawBmp) rawBmp.recycle()
                        }
                    } else null

                    if (scaledBmp != null) {
                        try {
                            scaledBmp.getPixels(argb, 0, outW, 0, 0, outW, outH)
                        } finally {
                            scaledBmp.recycle()
                        }
                        if (useSemiPlanar) argbToNv12(argb, outW, outH, yuv)
                        else argbToI420(argb, outW, outH, yuv)
                    }

                    val inIdx = activeVideoEncoder.dequeueInputBuffer(TIMEOUT_US)
                    if (inIdx >= 0) {
                        val inBuf = activeVideoEncoder.getInputBuffer(inIdx)
                        if (inBuf != null) {
                            inBuf.clear()
                            val copyLen = min(inBuf.capacity(), yuv.size)
                            inBuf.put(yuv, 0, copyLen)
                            activeVideoEncoder.queueInputBuffer(inIdx, 0, copyLen, videoPtsUs, 0)
                        }
                    }
                    drainVideo(endOfStream = false)
                    if (audioEncoder != null && !audioEof) {
                        pumpAudioUpTo(videoPtsUs + frameDurationUs, flushAll = false)
                    }

                    val pct = (10 + (i + 1) * 85 / timestampsUs.size).coerceIn(10, 95)
                    onProgress(pct, "Reversing frame ${i + 1}/${timestampsUs.size}…")
                }

                // Flush remaining audio up to EOS before draining video EOS
                if (audioEncoder != null && !audioEof) {
                    pumpAudioUpTo(Long.MAX_VALUE, flushAll = true)
                }
                if (audioEncoder != null) {
                    drainAudio(endOfStream = true)
                }

                // Signal EOS for video
                var eosSent = false
                var retries = 0
                while (!eosSent && retries < 25) {
                    coroutineContext.ensureActive()
                    val inIdx = activeVideoEncoder.dequeueInputBuffer(TIMEOUT_US)
                    if (inIdx >= 0) {
                        activeVideoEncoder.queueInputBuffer(inIdx, 0, 0, timestampsUs.size * frameDurationUs, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                        eosSent = true
                    } else {
                        drainVideo(endOfStream = false)
                        retries++
                    }
                }
                drainVideo(endOfStream = true)
            } finally {
                runCatching { audioStream?.close() }
            }

            if (!muxerStarted || !outputFile.exists() || outputFile.length() == 0L) {
                error("Reverse MP4 encoding produced an empty file.")
            }

            onProgress(100, "Reversed MP4 ready")
            ReverseResult(
                outputFile = outputFile,
                widthPx = outW,
                heightPx = outH,
                durationMs = durationMs,
                frameCount = timestampsUs.size,
                hasReversedAudio = reversedAudioFile != null
            )
        } catch (ce: CancellationException) {
            runCatching { outputFile.delete() }
            throw ce
        } catch (t: Throwable) {
            runCatching { outputFile.delete() }
            throw t
        } finally {
            runCatching { retriever.release() }
            runCatching { videoEncoder?.stop() }
            runCatching { videoEncoder?.release() }
            runCatching { audioEncoder?.stop() }
            runCatching { audioEncoder?.release() }
            if (muxerStarted) {
                runCatching { muxer?.stop() }
            }
            runCatching { muxer?.release() }
            tempFiles.forEach { runCatching { it.delete() } }
        }
    }

    private data class ReversedPcmResult(val file: File, val sampleRate: Int, val channels: Int)

    private fun decodeAndReverseAudio(
        sourceFile: File,
        tempDir: File,
        trimStartMs: Long,
        trimEndMs: Long,
        tempFiles: MutableList<File>
    ): ReversedPcmResult? {
        val extractor = MediaExtractor()
        var decoder: MediaCodec? = null
        val rawPcm = File(tempDir, "reverse_src_${System.nanoTime()}.pcm")
        val revPcm = File(tempDir, "reverse_out_${System.nanoTime()}.pcm")
        tempFiles.add(rawPcm)
        tempFiles.add(revPcm)

        return try {
            extractor.setDataSource(sourceFile.absolutePath)
            var audioIdx = -1
            var audioFmt: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val f = extractor.getTrackFormat(i)
                val mime = f.getString(MediaFormat.KEY_MIME) ?: continue
                if (mime.startsWith("audio/")) {
                    audioIdx = i
                    audioFmt = f
                    break
                }
            }
            if (audioIdx < 0 || audioFmt == null) return null

            val mime = audioFmt.getString(MediaFormat.KEY_MIME) ?: return null
            var sampleRate = if (audioFmt.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                audioFmt.getInteger(MediaFormat.KEY_SAMPLE_RATE)
            } else 44_100
            var channels = if (audioFmt.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                audioFmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
            } else 1
            if (audioFmt.containsKey(MediaFormat.KEY_PCM_ENCODING)) {
                if (!isPcm16Encoding(audioFmt.getInteger(MediaFormat.KEY_PCM_ENCODING))) {
                    return null
                }
            }

            extractor.selectTrack(audioIdx)
            val startUs = trimStartMs.coerceAtLeast(0L) * 1000L
            val endUs = trimEndMs.coerceAtLeast(trimStartMs + 200L) * 1000L
            extractor.seekTo(startUs, MediaExtractor.SEEK_TO_CLOSEST_SYNC)

            decoder = MediaCodec.createDecoderByType(mime).apply {
                configure(audioFmt, null, null, 0)
                start()
            }

            val bufInfo = MediaCodec.BufferInfo()
            var inputDone = false
            var outputDone = false
            var unsupportedPcm = false
            FileOutputStream(rawPcm).use { out ->
                while (!outputDone) {
                    if (!inputDone) {
                        val inIdx = decoder.dequeueInputBuffer(TIMEOUT_US)
                        if (inIdx >= 0) {
                            val inBuf = decoder.getInputBuffer(inIdx) ?: continue
                            val sampleSize = extractor.readSampleData(inBuf, 0)
                            val sampleTimeUs = extractor.sampleTime
                            if (sampleSize < 0 || sampleTimeUs > endUs) {
                                decoder.queueInputBuffer(inIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                                inputDone = true
                            } else {
                                decoder.queueInputBuffer(inIdx, 0, sampleSize, sampleTimeUs, 0)
                                extractor.advance()
                            }
                        }
                    }
                    val outIdx = decoder.dequeueOutputBuffer(bufInfo, TIMEOUT_US)
                    when {
                        outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                            val outFmt = decoder.outputFormat
                            if (outFmt.containsKey(MediaFormat.KEY_PCM_ENCODING) &&
                                !isPcm16Encoding(outFmt.getInteger(MediaFormat.KEY_PCM_ENCODING))
                            ) {
                                unsupportedPcm = true
                                outputDone = true
                            } else {
                                if (outFmt.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                                    sampleRate = outFmt.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                                }
                                if (outFmt.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                                    channels = outFmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                                }
                            }
                        }
                        outIdx >= 0 -> {
                            val outBuf: ByteBuffer? = decoder.getOutputBuffer(outIdx)
                            if (outBuf != null && bufInfo.size > 0 && bufInfo.presentationTimeUs >= startUs) {
                                val bytes = ByteArray(bufInfo.size)
                                outBuf.position(bufInfo.offset)
                                outBuf.get(bytes)
                                out.write(bytes)
                            }
                            decoder.releaseOutputBuffer(outIdx, false)
                            if ((bufInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                                outputDone = true
                            }
                        }
                    }
                }
            }

            if (unsupportedPcm) {
                runCatching { rawPcm.delete() }
                return null
            }
            val ok = reversePcm16File(rawPcm, revPcm, channels)
            runCatching { rawPcm.delete() }
            if (ok) ReversedPcmResult(revPcm, sampleRate, channels) else null
        } catch (_: Throwable) {
            null
        } finally {
            runCatching { decoder?.stop() }
            runCatching { decoder?.release() }
            runCatching { extractor.release() }
        }
    }
}
