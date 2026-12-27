package com.example.core.video

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.util.LruCache
import com.example.domain.model.AudioClip
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.abs
import kotlin.math.min

/** Pure playhead controller tracking exact millisecond playback position. */
class PlayheadController {
    private val _positionMs = MutableStateFlow(0L)
    val positionMs: StateFlow<Long> = _positionMs.asStateFlow()

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

    fun seekTo(ms: Long, maxDurationMs: Long) {
        _positionMs.value = ms.coerceIn(0L, maxDurationMs.coerceAtLeast(0L))
    }

    fun stepBy(deltaMs: Long, maxDurationMs: Long) {
        seekTo(_positionMs.value + deltaMs, maxDurationMs)
    }

    fun setPlaying(playing: Boolean) {
        _isPlaying.value = playing
    }
}

/**
 * Computes effective volume envelopes (volume + fade-in + fade-out + mute)
 * and extracts lightweight downsampled waveform peaks for the Audio Studio timeline.
 */
object AudioMixer {

    fun effectiveVolumeAt(clip: AudioClip, timelineTimeMs: Long): Float {
        if (clip.isMuted) return 0f
        val offset = timelineTimeMs - clip.timelineStartMs
        val dur = clip.effectiveDurationMs
        if (offset < 0L || offset > dur) return 0f
        var gain = clip.volume.coerceIn(0f, 2f)
        if (clip.fadeInMs > 0L && offset < clip.fadeInMs) {
            gain *= (offset.toFloat() / clip.fadeInMs.toFloat()).coerceIn(0f, 1f)
        }
        val remaining = dur - offset
        if (clip.fadeOutMs > 0L && remaining < clip.fadeOutMs) {
            gain *= (remaining.toFloat() / clip.fadeOutMs.toFloat()).coerceIn(0f, 1f)
        }
        return gain
    }

    /** Generates a compact normalized waveform peak list for visual timeline rendering. */
    suspend fun extractWaveformPeaks(filePath: String, bucketCount: Int = 48): List<Float> =
        withContext(Dispatchers.IO) {
            val file = File(filePath)
            if (!file.exists()) return@withContext List(bucketCount) { 0.25f }
            val extractor = MediaExtractor()
            try {
                extractor.setDataSource(filePath)
                var audioTrackIndex = -1
                for (i in 0 until extractor.trackCount) {
                    val fmt = extractor.getTrackFormat(i)
                    val mime = fmt.getString(MediaFormat.KEY_MIME) ?: ""
                    if (mime.startsWith("audio/")) {
                        audioTrackIndex = i
                        break
                    }
                }
                if (audioTrackIndex == -1) return@withContext List(bucketCount) { 0.15f }
                extractor.selectTrack(audioTrackIndex)
                val peaks = FloatArray(bucketCount)
                val counts = IntArray(bucketCount)
                val buf = java.nio.ByteBuffer.allocate(8192)
                val durationUs = extractor.getTrackFormat(audioTrackIndex)
                    .getLong(MediaFormat.KEY_DURATION).coerceAtLeast(1L)
                var samples = 0
                while (samples < 600) {
                    val read = extractor.readSampleData(buf, 0)
                    if (read <= 0) break
                    val sampleTimeUs = extractor.sampleTime.coerceAtLeast(0L)
                    val bucket = ((sampleTimeUs.toDouble() / durationUs.toDouble()) * bucketCount)
                        .toInt().coerceIn(0, bucketCount - 1)
                    var sum = 0f
                    val step = maxOf(2, read / 32)
                    var i = 0
                    while (i + 1 < read) {
                        val value = ((buf.get(i + 1).toInt() shl 8) or (buf.get(i).toInt() and 0xFF)).toShort()
                        sum += abs(value.toFloat()) / 32768f
                        i += step
                    }
                    peaks[bucket] += sum / maxOf(1, read / step)
                    counts[bucket]++
                    buf.clear()
                    extractor.advance()
                    samples++
                }
                val maxPeak = (0 until bucketCount).maxOfOrNull { idx ->
                    if (counts[idx] > 0) peaks[idx] / counts[idx] else 0f
                }?.coerceAtLeast(0.01f) ?: 1f
                List(bucketCount) { idx ->
                    val raw = if (counts[idx] > 0) (peaks[idx] / counts[idx]) / maxPeak else 0.18f
                    raw.coerceIn(0.12f, 1f)
                }
            } catch (_: Exception) {
                List(bucketCount) { idx -> 0.25f + (idx % 5) * 0.12f }
            } finally {
                runCatching { extractor.release() }
            }
        }
}

/** Lazy, bounded LRU-cached thumbnail generator for video timeline filmstrips. */
class ThumbnailGenerator {
    private val cache = LruCache<String, Bitmap>(48)

    suspend fun getFrame(
        mediaPath: String,
        timeMs: Long,
        targetWidth: Int = 160,
        targetHeight: Int = 90
    ): Bitmap? = withContext(Dispatchers.IO) {
        val bucketMs = (timeMs / 500L) * 500L
        val key = "${mediaPath}_${bucketMs}_${targetWidth}"
        cache.get(key)?.let { if (!it.isRecycled) return@withContext it }
        if (!File(mediaPath).exists()) return@withContext null

        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(mediaPath)
            val raw = retriever.getFrameAtTime(bucketMs * 1000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                ?: return@withContext null
            val scale = min(targetWidth.toFloat() / raw.width, targetHeight.toFloat() / raw.height)
            val bmp = Bitmap.createScaledBitmap(
                raw,
                maxOf(16, (raw.width * scale).toInt()),
                maxOf(16, (raw.height * scale).toInt()),
                true
            )
            if (bmp !== raw) raw.recycle()
            cache.put(key, bmp)
            bmp
        } catch (_: Exception) {
            null
        } finally {
            runCatching { retriever.release() }
        }
    }

    fun clear() {
        cache.evictAll()
    }
}

/** Safely inspects imported local video/image/audio media metadata without loading files into RAM. */
class MediaImportManager(private val context: Context) {
    data class MediaProbeResult(
        val durationMs: Long,
        val widthPx: Int,
        val heightPx: Int,
        val hasAudio: Boolean
    )

    suspend fun probeMedia(filePath: String, isImage: Boolean = false): MediaProbeResult =
        withContext(Dispatchers.IO) {
            if (isImage) {
                val opts = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
                android.graphics.BitmapFactory.decodeFile(filePath, opts)
                return@withContext MediaProbeResult(
                    durationMs = 3000L,
                    widthPx = opts.outWidth.coerceAtLeast(1080),
                    heightPx = opts.outHeight.coerceAtLeast(1080),
                    hasAudio = false
                )
            }
            val retriever = MediaMetadataRetriever()
            try {
                retriever.setDataSource(filePath)
                val dur = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                    ?.toLongOrNull()?.coerceAtLeast(500L) ?: 3000L
                val w = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
                    ?.toIntOrNull() ?: 1080
                val h = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
                    ?.toIntOrNull() ?: 1920
                val hasAudio = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_AUDIO) == "yes"
                MediaProbeResult(dur, w, h, hasAudio)
            } catch (_: Exception) {
                MediaProbeResult(durationMs = 3000L, widthPx = 1080, heightPx = 1920, hasAudio = false)
            } finally {
                runCatching { retriever.release() }
            }
        }
}
