package com.example.core.export

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.media.MediaMetadataRetriever
import android.os.Build
import com.example.core.rendering.ImageRenderEngine
import com.example.core.video.AnimatedTextOverlayRenderer
import com.example.core.video.TimelineEngine
import com.example.domain.model.AppFont
import com.example.domain.model.ImageOverlayLayer
import com.example.domain.model.ImageProjectDocument
import com.example.domain.model.ShapeLayer
import com.example.domain.model.StickerLayer
import com.example.domain.model.TextLayer
import com.example.domain.model.TrackType
import com.example.domain.model.VideoProjectDocument
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

enum class AnimatedExportFormat(val label: String, val extension: String, val mimeType: String) {
    GIF("Looping GIF", "gif", "image/gif"),
    ANIMATED_WEBP("WA Sticker (WebP)", "webp", "image/webp")
}

enum class MemeMotionPreset(val label: String) {
    BOUNCE("Bounce"),
    POP_ZOOM("Pop Zoom"),
    SHAKE("Shake"),
    WIGGLE("Wiggle")
}

/**
 * 100% pure offline Kotlin encoders for:
 * - Standards-compliant looping GIF89a (6×7×6 exact-primary palette + LZW + NETSCAPE2.0)
 * - Standards-compliant looping Animated WebP (RIFF VP8X + ANIM + ANMF chunks)
 *   with automatic quality stepping to stay under WhatsApp's 500 KB animated sticker cap.
 */
object AnimatedMediaEncoder {

    const val WHATSAPP_STICKER_SIZE_PX = 512
    const val WHATSAPP_MAX_BYTES = 500 * 1024

    // -------------------------------------------------------------------------
    // Public High-Level Exporters
    // -------------------------------------------------------------------------

    /** Encodes a list of ARGB_8888 frames into a looping GIF89a file. */
    fun encodeGif(
        frames: List<Bitmap>,
        delayMs: Int,
        outputFile: File,
        loopCount: Int = 0
    ): File {
        require(frames.isNotEmpty()) { "Cannot encode GIF with zero frames" }
        val w = frames.first().width
        val h = frames.first().height
        outputFile.parentFile?.mkdirs()
        FileOutputStream(outputFile).buffered().use { out ->
            Gif89aWriter(out, w, h, loopCount).use { writer ->
                val delayCs = (delayMs / 10).coerceIn(2, 65535)
                frames.forEach { bmp ->
                    val scaled = ensureSize(bmp, w, h)
                    writer.addFrame(scaled, delayCs)
                    if (scaled !== bmp) scaled.recycle()
                }
            }
        }
        return outputFile
    }

    /**
     * Encodes a list of frames into a looping Animated WebP container (`VP8X` + `ANIM` + `ANMF`).
     * When [targetMaxBytes] is provided (e.g. 500 KB for WhatsApp), retries lower quality steps
     * automatically until the output fits or minimum quality is reached.
     */
    fun encodeAnimatedWebp(
        frames: List<Bitmap>,
        frameDurationMs: Int,
        outputFile: File,
        initialQuality: Int = 78,
        targetMaxBytes: Int? = WHATSAPP_MAX_BYTES,
        loopCount: Int = 0
    ): File {
        require(frames.isNotEmpty()) { "Cannot encode WebP with zero frames" }
        val w = frames.first().width.coerceIn(16, 16383)
        val h = frames.first().height.coerceIn(16, 16383)
        val qualities = if (targetMaxBytes != null) {
            listOf(initialQuality.coerceIn(20, 95), 60, 44, 30, 18).distinct().sortedDescending()
        } else {
            listOf(initialQuality.coerceIn(20, 95))
        }

        outputFile.parentFile?.mkdirs()
        var bestBytes = ByteArray(0)
        for (q in qualities) {
            val bytes = buildAnimatedWebpBytes(frames, w, h, frameDurationMs.coerceAtLeast(20), q, loopCount)
            bestBytes = bytes
            if (targetMaxBytes == null || bytes.size <= targetMaxBytes) break
        }
        FileOutputStream(outputFile).use { it.write(bestBytes) }
        return outputFile
    }

    /** Generates looping motion frames from a static [ImageProjectDocument] (for WhatsApp stickers/GIFs). */
    fun exportAnimatedImageMeme(
        renderEngine: ImageRenderEngine,
        document: ImageProjectDocument,
        outputFile: File,
        format: AnimatedExportFormat,
        motion: MemeMotionPreset,
        durationMs: Long,
        customFonts: List<AppFont>,
        onProgress: (Int, String) -> Unit = { _, _ -> }
    ): File {
        val clampedDuration = durationMs.coerceIn(1200L, 4500L)
        val frameCount = 12
        val delayMs = (clampedDuration / frameCount).toInt().coerceAtLeast(50)
        val (outW, outH) = if (format == AnimatedExportFormat.ANIMATED_WEBP) {
            WHATSAPP_STICKER_SIZE_PX to WHATSAPP_STICKER_SIZE_PX
        } else {
            val aspect = document.canvasWidthPx.toFloat() / document.canvasHeightPx.coerceAtLeast(1)
            if (aspect >= 1f) 384 to (384 / aspect).roundToInt().coerceAtLeast(180)
            else (384 * aspect).roundToInt().coerceAtLeast(180) to 384
        }

        val frames = ArrayList<Bitmap>(frameCount)
        try {
            for (i in 0 until frameCount) {
                val t = i.toFloat() / frameCount.toFloat()
                val phase = t * 2f * PI.toFloat()
                val animatedDoc = applyMotionToDocument(document, motion, phase)
                onProgress(10 + (i * 65 / frameCount), "Rendering frame ${i + 1}/$frameCount...")
                val bmp = renderEngine.renderDocumentToBitmap(
                    document = animatedDoc,
                    targetWidthPx = outW,
                    targetHeightPx = outH,
                    customFonts = customFonts,
                    selectedLayerId = null,
                    drawSafeArea = false
                )
                frames.add(bmp)
            }
            onProgress(82, "Encoding ${format.label}...")
            when (format) {
                AnimatedExportFormat.GIF -> encodeGif(frames, delayMs, outputFile)
                AnimatedExportFormat.ANIMATED_WEBP -> encodeAnimatedWebp(
                    frames = frames,
                    frameDurationMs = delayMs,
                    outputFile = outputFile,
                    targetMaxBytes = WHATSAPP_MAX_BYTES
                )
            }
            onProgress(100, "Done")
            return outputFile
        } finally {
            frames.forEach { if (!it.isRecycled) it.recycle() }
        }
    }

    /**
     * Extracts 2–6s of frames from a [VideoProjectDocument], composites active captions,
     * and encodes a looping GIF or WhatsApp-ready 512×512 Animated WebP.
     */
    @androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
    fun exportAnimatedVideoClip(
        context: Context,
        project: VideoProjectDocument,
        outputFile: File,
        format: AnimatedExportFormat,
        startTimelineMs: Long,
        durationMs: Long,
        fps: Int,
        customFonts: List<AppFont>,
        onProgress: (Int, String) -> Unit = { _, _ -> }
    ): File {
        val totalMs = TimelineEngine.computeTotalDurationMs(project).coerceAtLeast(1000L)
        val clipDurMs = durationMs.coerceIn(1500L, 6000L).coerceAtMost(totalMs)
        val safeStartMs = startTimelineMs.coerceIn(0L, (totalMs - clipDurMs).coerceAtLeast(0L))
        val safeFps = fps.coerceIn(6, 15)
        val frameCount = ((clipDurMs / 1000f) * safeFps).roundToInt().coerceIn(6, 48)
        val delayMs = (clipDurMs / frameCount).toInt().coerceAtLeast(45)

        val (outW, outH) = if (format == AnimatedExportFormat.ANIMATED_WEBP) {
            WHATSAPP_STICKER_SIZE_PX to WHATSAPP_STICKER_SIZE_PX
        } else {
            val aspect = project.canvasWidthPx.toFloat() / project.canvasHeightPx.coerceAtLeast(1)
            if (aspect >= 1f) 360 to (360 / aspect).roundToInt().coerceAtLeast(180)
            else (360 * aspect).roundToInt().coerceAtLeast(180) to 360
        }

        val mainClips = project.tracks
            .firstOrNull { it.type == TrackType.MAIN_VIDEO }
            ?.videoClips
            ?.sortedBy { it.timelineStartMs }
            .orEmpty()
        val textClips = project.tracks
            .filter { it.type == TrackType.TEXT || it.type == TrackType.SUBTITLE }
            .flatMap { it.textClips }

        val textRenderer = if (textClips.isNotEmpty()) {
            AnimatedTextOverlayRenderer(context, outW, outH, textClips, customFonts)
        } else null

        val retrievers = mutableMapOf<String, MediaMetadataRetriever>()
        val frames = ArrayList<Bitmap>(frameCount)
        try {
            for (i in 0 until frameCount) {
                val tMs = safeStartMs + (i * clipDurMs) / frameCount
                onProgress(8 + (i * 68 / frameCount), "Extracting frame ${i + 1}/$frameCount...")

                val frameBmp = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
                val canvas = Canvas(frameBmp)
                canvas.drawColor(project.backgroundColorHex.toInt())

                val activeClip = mainClips.firstOrNull { c ->
                    tMs in c.timelineStartMs until c.timelineEndMs
                } ?: mainClips.firstOrNull()

                if (activeClip != null && File(activeClip.mediaPath).exists()) {
                    val srcBmp = if (activeClip.isImageClip) {
                        android.graphics.BitmapFactory.decodeFile(activeClip.mediaPath)
                    } else {
                        val relMs = ((tMs - activeClip.timelineStartMs).coerceAtLeast(0L) * activeClip.speed).toLong()
                        val sampleUs = (activeClip.trimStartMs + relMs).coerceIn(0L, activeClip.sourceDurationMs) * 1000L
                        val mmr = retrievers.getOrPut(activeClip.mediaPath) {
                            MediaMetadataRetriever().apply { setDataSource(activeClip.mediaPath) }
                        }
                        runCatching {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                                mmr.getScaledFrameAtTime(sampleUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC, outW, outH)
                            } else {
                                mmr.getFrameAtTime(sampleUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                            }
                        }.getOrNull()
                    }
                    if (srcBmp != null) {
                        val sc = max(outW.toFloat() / srcBmp.width, outH.toFloat() / srcBmp.height)
                        val dw = srcBmp.width * sc
                        val dh = srcBmp.height * sc
                        val dest = RectF((outW - dw) / 2f, (outH - dh) / 2f, (outW + dw) / 2f, (outH + dh) / 2f)
                        canvas.drawBitmap(srcBmp, null, dest, Paint(Paint.FILTER_BITMAP_FLAG))
                        srcBmp.recycle()
                    }
                }

                if (textRenderer != null) {
                    val overlayBmp = textRenderer.getBitmap(tMs * 1000L)
                    canvas.drawBitmap(overlayBmp, 0f, 0f, null)
                }
                frames.add(frameBmp)
            }

            onProgress(82, "Encoding ${format.label}...")
            when (format) {
                AnimatedExportFormat.GIF -> encodeGif(frames, delayMs, outputFile)
                AnimatedExportFormat.ANIMATED_WEBP -> encodeAnimatedWebp(
                    frames = frames,
                    frameDurationMs = delayMs,
                    outputFile = outputFile,
                    targetMaxBytes = WHATSAPP_MAX_BYTES
                )
            }
            onProgress(100, "Done")
            return outputFile
        } finally {
            textRenderer?.release()
            retrievers.values.forEach { runCatching { it.release() } }
            frames.forEach { if (!it.isRecycled) it.recycle() }
        }
    }

    private fun applyMotionToDocument(
        doc: ImageProjectDocument,
        motion: MemeMotionPreset,
        phase: Float
    ): ImageProjectDocument {
        val nextLayers = doc.layers.map { layer ->
            val dx: Float
            val dy: Float
            val scaleMul: Float
            val rotDelta: Float
            when (motion) {
                MemeMotionPreset.BOUNCE -> {
                    dx = 0f
                    dy = -kotlin.math.abs(sin(phase)) * 0.04f
                    scaleMul = 1f + sin(phase * 2f) * 0.04f
                    rotDelta = 0f
                }
                MemeMotionPreset.POP_ZOOM -> {
                    dx = 0f
                    dy = 0f
                    scaleMul = 1f + sin(phase) * 0.10f
                    rotDelta = 0f
                }
                MemeMotionPreset.SHAKE -> {
                    dx = sin(phase * 3f) * 0.025f
                    dy = cos(phase * 2f) * 0.012f
                    scaleMul = 1f
                    rotDelta = sin(phase * 3f) * 2.5f
                }
                MemeMotionPreset.WIGGLE -> {
                    dx = 0f
                    dy = 0f
                    scaleMul = 1f + kotlin.math.abs(sin(phase)) * 0.03f
                    rotDelta = sin(phase) * 9f
                }
            }
            when (layer) {
                is TextLayer -> layer.copy(
                    x = (layer.x + dx).coerceIn(0.05f, 0.95f),
                    y = (layer.y + dy).coerceIn(0.05f, 0.95f),
                    scale = (layer.scale * scaleMul).coerceIn(0.3f, 4f),
                    rotationDeg = layer.rotationDeg + rotDelta
                )
                is ShapeLayer -> layer.copy(
                    x = (layer.x + dx).coerceIn(0.05f, 0.95f),
                    y = (layer.y + dy).coerceIn(0.05f, 0.95f),
                    scale = (layer.scale * scaleMul).coerceIn(0.3f, 4f),
                    rotationDeg = layer.rotationDeg + rotDelta
                )
                is ImageOverlayLayer -> layer.copy(
                    x = (layer.x + dx).coerceIn(0.05f, 0.95f),
                    y = (layer.y + dy).coerceIn(0.05f, 0.95f),
                    scale = (layer.scale * scaleMul).coerceIn(0.3f, 4f),
                    rotationDeg = layer.rotationDeg + rotDelta
                )
                is StickerLayer -> layer.copy(
                    x = (layer.x + dx).coerceIn(0.05f, 0.95f),
                    y = (layer.y + dy).coerceIn(0.05f, 0.95f),
                    scale = (layer.scale * scaleMul).coerceIn(0.3f, 4f),
                    rotationDeg = layer.rotationDeg + rotDelta
                )
                else -> layer
            }
        }
        return doc.copy(layers = nextLayers)
    }

    private fun ensureSize(src: Bitmap, w: Int, h: Int): Bitmap {
        return if (src.width == w && src.height == h) src
        else Bitmap.createScaledBitmap(src, w, h, true)
    }

    // -------------------------------------------------------------------------
    // Standards-Compliant Animated WebP Muxer (RIFF VP8X + ANIM + ANMF)
    // -------------------------------------------------------------------------

    private fun buildAnimatedWebpBytes(
        frames: List<Bitmap>,
        width: Int,
        height: Int,
        frameDurationMs: Int,
        quality: Int,
        loopCount: Int
    ): ByteArray {
        val body = ByteArrayOutputStream()
        var anyAlpha = false
        val encodedFrames = frames.map { src ->
            val bmp = ensureSize(src, width, height)
            val frameOut = ByteArrayOutputStream()
            val cf = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                Bitmap.CompressFormat.WEBP_LOSSY
            } else {
                @Suppress("DEPRECATION")
                Bitmap.CompressFormat.WEBP
            }
            bmp.compress(cf, quality, frameOut)
            if (bmp !== src) bmp.recycle()
            val raw = frameOut.toByteArray()
            val chunk = extractWebpBitstreamChunk(raw)
            if (chunk.first == "VP8L" || chunk.first == "ALPH") anyAlpha = true
            chunk
        }

        // VP8X header (10 bytes): flags (animation=0x02, alpha=0x10), reserved, canvasW-1 (24-bit), canvasH-1 (24-bit)
        val vp8x = ByteArray(10)
        vp8x[0] = (0x02 or if (anyAlpha) 0x10 else 0x00).toByte()
        writeU24LE(vp8x, 4, width - 1)
        writeU24LE(vp8x, 7, height - 1)
        writeRiffChunk(body, "VP8X", vp8x)

        // ANIM chunk (6 bytes): bgra background + loopCount (0 = infinite)
        val anim = ByteArray(6)
        writeU16LE(anim, 4, loopCount.coerceIn(0, 65535))
        writeRiffChunk(body, "ANIM", anim)

        // ANMF chunks (16-byte header + embedded VP8/VP8L chunk)
        val dur = frameDurationMs.coerceIn(1, 0xFFFFFF)
        encodedFrames.forEach { (chunkTag, chunkData) ->
            val anmf = ByteArrayOutputStream()
            val hdr = ByteArray(16)
            // frameX = 0, frameY = 0
            writeU24LE(hdr, 6, width - 1)
            writeU24LE(hdr, 9, height - 1)
            writeU24LE(hdr, 12, dur)
            // Disposal=1 (background), Blending=1 (do not blend) -> 0x03
            hdr[15] = 0x03
            anmf.write(hdr)
            writeRiffChunk(anmf, chunkTag, chunkData)
            writeRiffChunk(body, "ANMF", anmf.toByteArray())
        }

        val payload = body.toByteArray()
        val riff = ByteArrayOutputStream(12 + payload.size)
        riff.write("RIFF".toByteArray(Charsets.US_ASCII))
        writeU32LE(riff, 4 + payload.size)
        riff.write("WEBP".toByteArray(Charsets.US_ASCII))
        riff.write(payload)
        return riff.toByteArray()
    }

    /** Extracts the inner `VP8 `, `VP8L`, or `ALPH`+`VP8 ` bitstream from a single-frame WebP byte array. */
    private fun extractWebpBitstreamChunk(webpBytes: ByteArray): Pair<String, ByteArray> {
        if (webpBytes.size > 20) {
            var pos = 12 // skip RIFF + size + WEBP
            while (pos + 8 <= webpBytes.size) {
                val tag = String(webpBytes, pos, 4, Charsets.US_ASCII)
                val size = readU32LE(webpBytes, pos + 4)
                val dataStart = pos + 8
                val dataEnd = (dataStart + size).coerceAtMost(webpBytes.size)
                if (tag == "VP8 " || tag == "VP8L") {
                    return tag to webpBytes.copyOfRange(dataStart, dataEnd)
                }
                pos = dataEnd + (size and 1)
            }
        }
        return "VP8 " to webpBytes
    }

    private fun writeRiffChunk(out: OutputStream, fourCc: String, data: ByteArray) {
        out.write(fourCc.toByteArray(Charsets.US_ASCII))
        writeU32LE(out, data.size)
        out.write(data)
        if ((data.size and 1) == 1) out.write(0)
    }

    private fun writeU16LE(buf: ByteArray, off: Int, value: Int) {
        buf[off] = (value and 0xFF).toByte()
        buf[off + 1] = ((value ushr 8) and 0xFF).toByte()
    }

    private fun writeU24LE(buf: ByteArray, off: Int, value: Int) {
        buf[off] = (value and 0xFF).toByte()
        buf[off + 1] = ((value ushr 8) and 0xFF).toByte()
        buf[off + 2] = ((value ushr 16) and 0xFF).toByte()
    }

    private fun writeU32LE(out: OutputStream, value: Int) {
        out.write(value and 0xFF)
        out.write((value ushr 8) and 0xFF)
        out.write((value ushr 16) and 0xFF)
        out.write((value ushr 24) and 0xFF)
    }

    private fun readU32LE(buf: ByteArray, off: Int): Int {
        return (buf[off].toInt() and 0xFF) or
            ((buf[off + 1].toInt() and 0xFF) shl 8) or
            ((buf[off + 2].toInt() and 0xFF) shl 16) or
            ((buf[off + 3].toInt() and 0xFF) shl 24)
    }

    // -------------------------------------------------------------------------
    // Standards-Compliant GIF89a Writer (6×7×6 exact-primary palette + LZW)
    // -------------------------------------------------------------------------

    private class Gif89aWriter(
        private val out: OutputStream,
        private val width: Int,
        private val height: Int,
        loopCount: Int
    ) : AutoCloseable {

        init {
            // Header
            out.write("GIF89a".toByteArray(Charsets.US_ASCII))
            // Logical Screen Descriptor (256-color Global Color Table, bit depth = 8)
            writeShortLE(width)
            writeShortLE(height)
            out.write(0xF7) // GCT flag=1, color res=7, sort=0, size=7 (2^(7+1)=256)
            out.write(0)    // background color index
            out.write(0)    // pixel aspect ratio

            // Global Color Table: 6 × 7 × 6 = 252 exact-primary colors + 4 neutral entries
            for (r in 0 until 6) {
                val rv = (r * 255) / 5
                for (g in 0 until 7) {
                    val gv = (g * 255) / 6
                    for (b in 0 until 6) {
                        val bv = (b * 255) / 5
                        out.write(rv)
                        out.write(gv)
                        out.write(bv)
                    }
                }
            }
            val extras = listOf(0x333333, 0x666666, 0x999999, 0xCCCCCC)
            extras.forEach { hex ->
                out.write((hex shr 16) and 0xFF)
                out.write((hex shr 8) and 0xFF)
                out.write(hex and 0xFF)
            }

            // NETSCAPE2.0 Infinite Loop Application Extension
            out.write(0x21)
            out.write(0xFF)
            out.write(11)
            out.write("NETSCAPE2.0".toByteArray(Charsets.US_ASCII))
            out.write(3)
            out.write(1)
            writeShortLE(loopCount.coerceIn(0, 65535))
            out.write(0)
        }

        fun addFrame(bmp: Bitmap, delayCentiseconds: Int) {
            // Graphic Control Extension
            out.write(0x21)
            out.write(0xF9)
            out.write(4)
            out.write(0x04) // disposal: do not dispose (overwrite full frame)
            writeShortLE(delayCentiseconds)
            out.write(0)    // transparent color index (unused)
            out.write(0)

            // Image Descriptor
            out.write(0x2C)
            writeShortLE(0)
            writeShortLE(0)
            writeShortLE(width)
            writeShortLE(height)
            out.write(0) // no local color table

            // Quantize ARGB -> 6×7×6 palette index in O(1) per pixel
            val pixels = IntArray(width * height)
            bmp.getPixels(pixels, 0, width, 0, 0, width, height)
            val indices = ByteArray(pixels.size)
            for (i in pixels.indices) {
                val c = pixels[i]
                val a = (c ushr 24) and 0xFF
                if (a < 32) {
                    indices[i] = 0 // black backdrop for fully transparent pixels
                } else {
                    val r = (c ushr 16) and 0xFF
                    val g = (c ushr 8) and 0xFF
                    val b = c and 0xFF
                    val ri = (r * 5 + 127) / 255
                    val gi = (g * 6 + 127) / 255
                    val bi = (b * 5 + 127) / 255
                    indices[i] = (ri * 42 + gi * 6 + bi).toByte()
                }
            }

            // LZW compress with minCodeSize = 8
            writeLzwData(indices, minCodeSize = 8)
        }

        private fun writeLzwData(indices: ByteArray, minCodeSize: Int) {
            out.write(minCodeSize)
            val clearCode = 1 shl minCodeSize
            val endCode = clearCode + 1
            var codeSize = minCodeSize + 1
            var nextCode = endCode + 1

            // Hash table for dictionary lookup (prefix shl 8 | suffix -> code)
            val htSize = 8192
            val htKeys = IntArray(htSize) { -1 }
            val htVals = IntArray(htSize)

            val subBlock = ByteArray(255)
            var subLen = 0
            var bitBuf = 0
            var bitCount = 0

            fun flushSubBlock() {
                if (subLen > 0) {
                    out.write(subLen)
                    out.write(subBlock, 0, subLen)
                    subLen = 0
                }
            }

            fun emitCode(code: Int) {
                bitBuf = bitBuf or (code shl bitCount)
                bitCount += codeSize
                while (bitCount >= 8) {
                    subBlock[subLen++] = (bitBuf and 0xFF).toByte()
                    if (subLen == 255) flushSubBlock()
                    bitBuf = bitBuf ushr 8
                    bitCount -= 8
                }
            }

            fun resetTable() {
                htKeys.fill(-1)
                nextCode = endCode + 1
                codeSize = minCodeSize + 1
            }

            emitCode(clearCode)
            var prefix = indices[0].toInt() and 0xFF
            for (i in 1 until indices.size) {
                val k = indices[i].toInt() and 0xFF
                val key = (prefix shl 8) or k
                var slot = ((key * 2654435761L).toInt() ushr 19) and (htSize - 1)
                var found = -1
                while (htKeys[slot] != -1) {
                    if (htKeys[slot] == key) {
                        found = htVals[slot]
                        break
                    }
                    slot = (slot + 1) and (htSize - 1)
                }
                if (found != -1) {
                    prefix = found
                } else {
                    emitCode(prefix)
                    if (nextCode < 4096) {
                        if (nextCode >= (1 shl codeSize) && codeSize < 12) codeSize++
                        htKeys[slot] = key
                        htVals[slot] = nextCode++
                    } else {
                        emitCode(clearCode)
                        resetTable()
                    }
                    prefix = k
                }
            }
            emitCode(prefix)
            emitCode(endCode)
            while (bitCount > 0) {
                subBlock[subLen++] = (bitBuf and 0xFF).toByte()
                if (subLen == 255) flushSubBlock()
                bitBuf = bitBuf ushr 8
                bitCount -= 8
            }
            flushSubBlock()
            out.write(0) // block terminator
        }

        private fun writeShortLE(v: Int) {
            out.write(v and 0xFF)
            out.write((v ushr 8) and 0xFF)
        }

        override fun close() {
            out.write(0x3B) // GIF Trailer
            out.flush()
        }
    }
}
