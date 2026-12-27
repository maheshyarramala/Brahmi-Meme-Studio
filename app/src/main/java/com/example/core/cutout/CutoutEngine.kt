package com.example.core.cutout

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapShader
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Shader
import java.io.File
import java.io.FileOutputStream
import kotlin.math.sqrt

enum class CutoutTool(val label: String) {
    LASSO("Lasso"),
    ERASE_BRUSH("Erase"),
    RESTORE_BRUSH("Restore"),
    TAP_COLOR_ERASE("Tap BG"),
    GLOBAL_COLOR_KEY("Color Key")
}

data class CutoutItem(
    val id: String,
    val name: String,
    val file: File,
    val createdAtMs: Long
)

/**
 * Pure offline cutout & background-eraser engine (zero AI/network).
 * Supports freehand lasso masking (with optional feathering & invert),
 * erase/restore brushes, iterative BFS flood-fill tap-to-erase,
 * global color-key removal, auto-trimming transparent bounds,
 * and local PNG library management under [cutoutsDir].
 */
object CutoutEngine {

    /** Decodes an image file safely downsampled to maxDim pixels on its longest edge. */
    fun decodeWorkingBitmap(filePath: String, maxDim: Int = 1080): Bitmap? {
        return runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(filePath, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
            var sample = 1
            while (maxOf(bounds.outWidth, bounds.outHeight) / sample > maxDim * 2) {
                sample *= 2
            }
            val raw = BitmapFactory.decodeFile(
                filePath,
                BitmapFactory.Options().apply { inSampleSize = sample }
            ) ?: return null
            val longest = maxOf(raw.width, raw.height)
            val scaled = if (longest > maxDim) {
                val ratio = maxDim.toFloat() / longest.toFloat()
                val nw = (raw.width * ratio).toInt().coerceAtLeast(16)
                val nh = (raw.height * ratio).toInt().coerceAtLeast(16)
                Bitmap.createScaledBitmap(raw, nw, nh, true).also {
                    if (it !== raw) raw.recycle()
                }
            } else raw
            if (scaled.config == Bitmap.Config.ARGB_8888 && scaled.isMutable) {
                scaled
            } else {
                scaled.copy(Bitmap.Config.ARGB_8888, true).also {
                    if (it !== scaled) scaled.recycle()
                }
            }
        }.getOrNull()
    }

    /**
     * Applies a freehand closed lasso mask.
     * When [invert] is false, keeps only pixels inside the lasso polygon.
     * When [invert] is true, erases pixels inside the lasso polygon.
     */
    fun applyLassoCutout(
        working: Bitmap,
        normalizedPoints: List<Pair<Float, Float>>,
        featherPx: Float = 0f,
        invert: Boolean = false
    ): Bitmap {
        if (normalizedPoints.size < 3) return working.copy(Bitmap.Config.ARGB_8888, true)
        val w = working.width
        val h = working.height
        val path = Path().apply {
            moveTo(normalizedPoints[0].first * w, normalizedPoints[0].second * h)
            for (i in 1 until normalizedPoints.size) {
                lineTo(normalizedPoints[i].first * w, normalizedPoints[i].second * h)
            }
            close()
        }

        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val maskPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = Color.WHITE
            if (featherPx >= 1f) {
                maskFilter = BlurMaskFilter(featherPx.coerceIn(1f, 36f), BlurMaskFilter.Blur.NORMAL)
            }
        }

        if (invert) {
            canvas.drawBitmap(working, 0f, 0f, null)
            maskPaint.xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_OUT)
            canvas.drawPath(path, maskPaint)
        } else {
            canvas.drawPath(path, maskPaint)
            val srcPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_IN)
            }
            canvas.drawBitmap(working, 0f, 0f, srcPaint)
        }
        return out
    }

    /**
     * Erases or restores pixels along a freehand brush stroke.
     * [restore] uses a [BitmapShader] backed by [original] to paint back untouched image pixels.
     */
    fun applyBrushStroke(
        working: Bitmap,
        original: Bitmap,
        normalizedPoints: List<Pair<Float, Float>>,
        radiusFraction: Float,
        restore: Boolean,
        featherPx: Float = 0f
    ): Bitmap {
        if (normalizedPoints.isEmpty()) return working.copy(Bitmap.Config.ARGB_8888, true)
        val out = working.copy(Bitmap.Config.ARGB_8888, true)
        val canvas = Canvas(out)
        val w = out.width.toFloat()
        val h = out.height.toFloat()
        val strokeWidthPx = (radiusFraction.coerceIn(0.01f, 0.25f) * minOf(w, h) * 2f).coerceAtLeast(6f)

        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = strokeWidthPx
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
            if (featherPx >= 1f) {
                maskFilter = BlurMaskFilter(featherPx.coerceIn(1f, 24f), BlurMaskFilter.Blur.NORMAL)
            }
            if (restore) {
                val matchedOriginal = if (original.width == out.width && original.height == out.height) {
                    original
                } else {
                    Bitmap.createScaledBitmap(original, out.width, out.height, true)
                }
                shader = BitmapShader(matchedOriginal, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
            } else {
                xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR)
                color = Color.TRANSPARENT
            }
        }

        if (normalizedPoints.size == 1) {
            paint.style = Paint.Style.FILL
            canvas.drawCircle(
                normalizedPoints[0].first * w,
                normalizedPoints[0].second * h,
                strokeWidthPx / 2f,
                paint
            )
        } else {
            val path = Path().apply {
                moveTo(normalizedPoints[0].first * w, normalizedPoints[0].second * h)
                for (i in 1 until normalizedPoints.size) {
                    val prev = normalizedPoints[i - 1]
                    val curr = normalizedPoints[i]
                    val mx = (prev.first + curr.first) * 0.5f * w
                    val my = (prev.second + curr.second) * 0.5f * h
                    quadTo(prev.first * w, prev.second * h, mx, my)
                }
                lineTo(normalizedPoints.last().first * w, normalizedPoints.last().second * h)
            }
            canvas.drawPath(path, paint)
        }
        return out
    }

    /**
     * Erases contiguous pixels matching the sampled color at ([normX], [normY]) using an
     * iterative BFS queue (no recursion / stack overflow), or removes matching color globally
     * when [globalKey] is true.
     */
    fun floodEraseFromPoint(
        working: Bitmap,
        normX: Float,
        normY: Float,
        tolerance: Float,
        globalKey: Boolean = false
    ): Bitmap {
        val w = working.width
        val h = working.height
        val startX = (normX.coerceIn(0f, 1f) * (w - 1)).toInt()
        val startY = (normY.coerceIn(0f, 1f) * (h - 1)).toInt()
        val targetColor = working.getPixel(startX, startY)
        if (Color.alpha(targetColor) == 0) return working.copy(Bitmap.Config.ARGB_8888, true)
        return eraseMatchingColor(working, targetColor, startX, startY, tolerance, globalKey)
    }

    /**
     * Global removal helper for quick 1-tap buttons (e.g., Remove White / Green / Black BG).
     */
    fun removeColorGlobal(
        working: Bitmap,
        targetColor: Int,
        tolerance: Float
    ): Bitmap {
        return eraseMatchingColor(working, targetColor, 0, 0, tolerance, globalKey = true)
    }

    private fun eraseMatchingColor(
        working: Bitmap,
        targetColor: Int,
        startX: Int,
        startY: Int,
        tolerance: Float,
        globalKey: Boolean
    ): Bitmap {
        val w = working.width
        val h = working.height
        val total = w * h
        val pixels = IntArray(total)
        working.getPixels(pixels, 0, w, 0, 0, w, h)

        val tR = Color.red(targetColor) / 255f
        val tG = Color.green(targetColor) / 255f
        val tB = Color.blue(targetColor) / 255f
        val thresh = tolerance.coerceIn(0.03f, 0.75f)
        val soft = 0.06f
        val outer = thresh + soft

        fun colorDist(c: Int): Float {
            val dr = (Color.red(c) / 255f) - tR
            val dg = (Color.green(c) / 255f) - tG
            val db = (Color.blue(c) / 255f) - tB
            return sqrt(dr * dr + dg * dg + db * db) / 1.7320508f
        }

        if (globalKey) {
            for (i in 0 until total) {
                val c = pixels[i]
                val a = Color.alpha(c)
                if (a == 0) continue
                val d = colorDist(c)
                when {
                    d <= thresh -> pixels[i] = 0
                    d < outer -> {
                        val factor = ((d - thresh) / soft).coerceIn(0f, 1f)
                        pixels[i] = Color.argb((a * factor).toInt().coerceIn(0, 255), Color.red(c), Color.green(c), Color.blue(c))
                    }
                }
            }
        } else {
            val visited = BooleanArray(total)
            val queue = IntArray(total)
            var head = 0
            var tail = 0
            val startIdx = startY * w + startX
            queue[tail++] = startIdx
            visited[startIdx] = true

            while (head < tail) {
                val idx = queue[head++]
                val c = pixels[idx]
                val a = Color.alpha(c)
                if (a == 0) continue
                val d = colorDist(c)
                if (d <= thresh) {
                    pixels[idx] = 0
                    val x = idx % w
                    val y = idx / w
                    if (x > 0 && !visited[idx - 1]) { visited[idx - 1] = true; queue[tail++] = idx - 1 }
                    if (x < w - 1 && !visited[idx + 1]) { visited[idx + 1] = true; queue[tail++] = idx + 1 }
                    if (y > 0 && !visited[idx - w]) { visited[idx - w] = true; queue[tail++] = idx - w }
                    if (y < h - 1 && !visited[idx + w]) { visited[idx + w] = true; queue[tail++] = idx + w }
                } else if (d < outer) {
                    val factor = ((d - thresh) / soft).coerceIn(0f, 1f)
                    pixels[idx] = Color.argb((a * factor).toInt().coerceIn(0, 255), Color.red(c), Color.green(c), Color.blue(c))
                }
            }
        }

        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        out.setPixels(pixels, 0, w, 0, 0, w, h)
        return out
    }

    /** Crops transparent margins tightly around non-transparent pixels while keeping small padding. */
    fun trimTransparentBounds(bitmap: Bitmap, paddingPx: Int = 8): Bitmap {
        val w = bitmap.width
        val h = bitmap.height
        val pixels = IntArray(w * h)
        bitmap.getPixels(pixels, 0, w, 0, 0, w, h)

        var minX = w
        var minY = h
        var maxX = -1
        var maxY = -1
        for (y in 0 until h) {
            val rowOffset = y * w
            for (x in 0 until w) {
                if (Color.alpha(pixels[rowOffset + x]) > 8) {
                    if (x < minX) minX = x
                    if (x > maxX) maxX = x
                    if (y < minY) minY = y
                    if (y > maxY) maxY = y
                }
            }
        }
        if (maxX < minX || maxY < minY) return bitmap.copy(Bitmap.Config.ARGB_8888, false)
        val left = (minX - paddingPx).coerceAtLeast(0)
        val top = (minY - paddingPx).coerceAtLeast(0)
        val right = (maxX + paddingPx + 1).coerceAtMost(w)
        val bottom = (maxY + paddingPx + 1).coerceAtMost(h)
        return Bitmap.createBitmap(bitmap, left, top, (right - left).coerceAtLeast(1), (bottom - top).coerceAtLeast(1))
    }

    fun saveCutoutPng(cutoutsDir: File, rawName: String, bitmap: Bitmap): File {
        cutoutsDir.mkdirs()
        val safeName = rawName.trim()
            .replace(Regex("[^A-Za-z0-9 _-]"), "")
            .replace(Regex("\\s+"), "_")
            .take(28)
            .ifBlank { "Cutout" }
        val file = File(cutoutsDir, "cutout_${System.currentTimeMillis()}_$safeName.png")
        val trimmed = trimTransparentBounds(bitmap, paddingPx = 8)
        FileOutputStream(file).use { out ->
            trimmed.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        if (trimmed !== bitmap) trimmed.recycle()
        return file
    }

    fun listCutouts(cutoutsDir: File): List<CutoutItem> {
        if (!cutoutsDir.exists()) return emptyList()
        return cutoutsDir.listFiles()
            ?.filter { it.isFile && it.extension.equals("png", ignoreCase = true) }
            ?.sortedByDescending { it.lastModified() }
            ?.map { file ->
                val prettyName = file.nameWithoutExtension
                    .removePrefix("cutout_")
                    .substringAfter('_', file.nameWithoutExtension)
                    .replace('_', ' ')
                    .ifBlank { "Cutout" }
                CutoutItem(
                    id = file.absolutePath,
                    name = prettyName,
                    file = file,
                    createdAtMs = file.lastModified()
                )
            }
            .orEmpty()
    }

    fun deleteCutout(item: CutoutItem): Boolean {
        return runCatching { item.file.delete() }.getOrDefault(false)
    }
}
