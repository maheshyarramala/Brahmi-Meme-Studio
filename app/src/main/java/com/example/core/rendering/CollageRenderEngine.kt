package com.example.core.rendering

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.net.Uri
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import com.example.core.typography.FontCatalog
import com.example.domain.model.AppFont
import com.example.domain.model.BackgroundStyle
import com.example.domain.model.CollageCaption
import com.example.domain.model.CollageCell
import com.example.domain.model.CollageFrameStyle
import com.example.domain.model.CollageLayoutCatalog
import com.example.domain.model.CollageProjectDocument
import com.example.domain.model.ImageAdjustments
import com.example.domain.model.ImageExportFormat
import com.example.domain.model.ImageFilterPreset
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max
import kotlin.math.min

/**
 * High-resolution Android Canvas renderer for CollageProjectDocument.
 * Used identically for live WYSIWYG preview, thumbnails, and PNG/JPG export.
 */
class CollageRenderEngine(private val context: Context) {

    fun renderCollageToBitmap(
        document: CollageProjectDocument,
        targetWidthPx: Int = document.canvasWidthPx,
        targetHeightPx: Int = document.canvasHeightPx,
        selectedCellIndex: Int? = null,
        swapSourceIndex: Int? = null,
        selectedCaptionId: String? = null,
        customFonts: List<AppFont> = emptyList()
    ): Bitmap {
        val w = targetWidthPx.coerceIn(64, 4096)
        val h = targetHeightPx.coerceIn(64, 4096)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val scale = w.toFloat() / document.canvasWidthPx.coerceAtLeast(1).toFloat()

        // 1. Background (color, gradient, or background image)
        drawBackground(canvas, document, w.toFloat(), h.toFloat())

        // 2. Grid slots OR Freestyle Scrapbook cards
        val radius = document.cornerRadiusPx * scale
        if (document.isFreestyle) {
            document.cells.forEachIndexed { idx, cell ->
                val cardW = (w * cell.freeScale.coerceIn(0.18f, 0.92f)).coerceAtLeast(60f)
                val cardH = when (document.frameStyle) {
                    CollageFrameStyle.POLAROID -> cardW * 1.18f
                    CollageFrameStyle.FILM -> cardW * 1.06f
                    else -> cardW * 0.92f
                }
                val cx = cell.freeX.coerceIn(0.05f, 0.95f) * w
                val cy = cell.freeY.coerceIn(0.05f, 0.95f) * h
                val localRect = RectF(-cardW / 2f, -cardH / 2f, cardW / 2f, cardH / 2f)

                canvas.save()
                canvas.translate(cx, cy)
                canvas.rotate(cell.freeRotationDeg)
                drawFramedCell(
                    canvas = canvas,
                    outerRect = localRect,
                    cell = cell,
                    frameStyle = document.frameStyle,
                    cornerRadius = radius,
                    scale = scale,
                    isSelected = idx == selectedCellIndex,
                    isSwapSource = idx == swapSourceIndex
                )
                canvas.restore()
            }
        } else {
            val layout = CollageLayoutCatalog.byId(document.layoutId)
            val border = document.borderWidthPx * scale
            val halfGap = (document.spacingPx * scale) / 2f
            val innerLeft = border
            val innerTop = border
            val innerW = (w - border * 2f).coerceAtLeast(10f)
            val innerH = (h - border * 2f).coerceAtLeast(10f)

            layout.slots.forEachIndexed { idx, slot ->
                val l = innerLeft + slot.left * innerW + if (slot.left > 0.001f) halfGap else 0f
                val t = innerTop + slot.top * innerH + if (slot.top > 0.001f) halfGap else 0f
                val r = innerLeft + slot.right * innerW - if (slot.right < 0.999f) halfGap else 0f
                val b = innerTop + slot.bottom * innerH - if (slot.bottom < 0.999f) halfGap else 0f
                if (r <= l + 2f || b <= t + 2f) return@forEachIndexed

                drawFramedCell(
                    canvas = canvas,
                    outerRect = RectF(l, t, r, b),
                    cell = document.cells.getOrNull(idx),
                    frameStyle = document.frameStyle,
                    cornerRadius = radius,
                    scale = scale,
                    isSelected = idx == selectedCellIndex,
                    isSwapSource = idx == swapSourceIndex
                )
            }
        }

        // 3. Text caption overlays
        document.captions.forEach { cap ->
            drawCaption(canvas, cap, w.toFloat(), h.toFloat(), scale, customFonts, cap.id == selectedCaptionId)
        }
        return bmp
    }

    private fun drawFramedCell(
        canvas: Canvas,
        outerRect: RectF,
        cell: CollageCell?,
        frameStyle: CollageFrameStyle,
        cornerRadius: Float,
        scale: Float,
        isSelected: Boolean,
        isSwapSource: Boolean
    ) {
        val frameRad = when (frameStyle) {
            CollageFrameStyle.POLAROID, CollageFrameStyle.COMIC -> max(4f * scale, cornerRadius * 0.3f)
            CollageFrameStyle.FILM -> 6f * scale
            else -> cornerRadius
        }

        // Optional outer drop shadow & decorative frame card
        val photoRect = when (frameStyle) {
            CollageFrameStyle.SHADOW_CARD -> {
                val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.parseColor("#161B2A")
                    setShadowLayer(18f * scale, 0f, 8f * scale, 0x77000000)
                }
                canvas.drawRoundRect(outerRect, frameRad, frameRad, shadowPaint)
                outerRect
            }
            CollageFrameStyle.POLAROID -> {
                val pad = max(8f * scale, outerRect.width() * 0.055f)
                val bottomExtra = max(24f * scale, outerRect.height() * 0.16f)
                val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.parseColor("#FAF8F4")
                    setShadowLayer(18f * scale, 0f, 8f * scale, 0x66000000)
                }
                canvas.drawRoundRect(outerRect, frameRad, frameRad, cardPaint)
                RectF(outerRect.left + pad, outerRect.top + pad, outerRect.right - pad, outerRect.bottom - bottomExtra)
            }
            CollageFrameStyle.FILM -> {
                val rail = max(12f * scale, outerRect.height() * 0.10f)
                val side = max(6f * scale, outerRect.width() * 0.03f)
                val filmPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.parseColor("#111216")
                    setShadowLayer(14f * scale, 0f, 6f * scale, 0x66000000)
                }
                canvas.drawRoundRect(outerRect, frameRad, frameRad, filmPaint)
                val holePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#E5E7EB") }
                val holeW = max(6f * scale, rail * 0.65f)
                val holeH = max(5f * scale, rail * 0.45f)
                val count = max(3, (outerRect.width() / (holeW * 2.1f)).toInt())
                val step = outerRect.width() / count
                for (i in 0 until count) {
                    val hx = outerRect.left + step * i + (step - holeW) / 2f
                    canvas.drawRoundRect(RectF(hx, outerRect.top + (rail - holeH) / 2f, hx + holeW, outerRect.top + (rail + holeH) / 2f), 2f * scale, 2f * scale, holePaint)
                    canvas.drawRoundRect(RectF(hx, outerRect.bottom - (rail + holeH) / 2f, hx + holeW, outerRect.bottom - (rail - holeH) / 2f), 2f * scale, 2f * scale, holePaint)
                }
                RectF(outerRect.left + side, outerRect.top + rail, outerRect.right - side, outerRect.bottom - rail)
            }
            CollageFrameStyle.COMIC -> {
                val inset = max(3f * scale, 6f * scale)
                RectF(outerRect.left + inset, outerRect.top + inset, outerRect.right - inset, outerRect.bottom - inset)
            }
            CollageFrameStyle.CLASSIC -> outerRect
        }

        if (photoRect.width() <= 4f || photoRect.height() <= 4f) return
        val innerRad = if (frameStyle == CollageFrameStyle.POLAROID || frameStyle == CollageFrameStyle.FILM) 4f * scale else frameRad
        val clipPath = Path().apply { addRoundRect(photoRect, innerRad, innerRad, Path.Direction.CW) }

        canvas.save()
        canvas.clipPath(clipPath)
        val photoBmp = cell?.imagePath?.let { path ->
            decodeBounded(path, photoRect.width().toInt().coerceIn(64, 1600), photoRect.height().toInt().coerceIn(64, 1600))
        }
        if (photoBmp != null) {
            val cLeft = cell.cropLeft.coerceIn(0f, 0.95f)
            val cTop = cell.cropTop.coerceIn(0f, 0.95f)
            val cRight = cell.cropRight.coerceIn(cLeft + 0.05f, 1f)
            val cBottom = cell.cropBottom.coerceIn(cTop + 0.05f, 1f)
            val srcLeft = (cLeft * photoBmp.width).toInt().coerceIn(0, photoBmp.width - 1)
            val srcTop = (cTop * photoBmp.height).toInt().coerceIn(0, photoBmp.height - 1)
            val srcRight = (cRight * photoBmp.width).toInt().coerceIn(srcLeft + 1, photoBmp.width)
            val srcBottom = (cBottom * photoBmp.height).toInt().coerceIn(srcTop + 1, photoBmp.height)
            val srcRect = Rect(srcLeft, srcTop, srcRight, srcBottom)
            val srcW = srcRect.width().toFloat().coerceAtLeast(1f)
            val srcH = srcRect.height().toFloat().coerceAtLeast(1f)

            val baseScale = max(photoRect.width() / srcW, photoRect.height() / srcH)
            val finalScale = baseScale * (cell.zoom.coerceIn(1f, 4f))
            val drawW = srcW * finalScale
            val drawH = srcH * finalScale
            val maxShiftX = ((drawW - photoRect.width()) / 2f).coerceAtLeast(0f)
            val maxShiftY = ((drawH - photoRect.height()) / 2f).coerceAtLeast(0f)
            val cx = photoRect.centerX() + (cell.panX.coerceIn(-1f, 1f) * maxShiftX)
            val cy = photoRect.centerY() + (cell.panY.coerceIn(-1f, 1f) * maxShiftY)
            val dest = RectF(cx - drawW / 2f, cy - drawH / 2f, cx + drawW / 2f, cy + drawH / 2f)
            val imgPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                if (cell.brightness != 0f || cell.filterPreset != ImageFilterPreset.NONE) {
                    colorFilter = ShaderColorFilters.fromAdjustments(
                        ImageAdjustments(
                            brightness = cell.brightness,
                            filterPreset = cell.filterPreset
                        )
                    )
                }
            }
            if (cell.flipHorizontal || cell.flipVertical) {
                canvas.save()
                canvas.scale(
                    if (cell.flipHorizontal) -1f else 1f,
                    if (cell.flipVertical) -1f else 1f,
                    photoRect.centerX(),
                    photoRect.centerY()
                )
                canvas.drawBitmap(photoBmp, srcRect, dest, imgPaint)
                canvas.restore()
            } else {
                canvas.drawBitmap(photoBmp, srcRect, dest, imgPaint)
            }
            photoBmp.recycle()
        } else {
            val emptyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#1B2235") }
            canvas.drawRect(photoRect, emptyPaint)
            val plusPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#00D2FF")
                strokeWidth = max(3f, 5f * scale)
                strokeCap = Paint.Cap.ROUND
            }
            val arm = min(photoRect.width(), photoRect.height()) * 0.14f
            canvas.drawLine(photoRect.centerX() - arm, photoRect.centerY(), photoRect.centerX() + arm, photoRect.centerY(), plusPaint)
            canvas.drawLine(photoRect.centerX(), photoRect.centerY() - arm, photoRect.centerX(), photoRect.centerY() + arm, plusPaint)
        }
        canvas.restore()

        if (frameStyle == CollageFrameStyle.COMIC) {
            val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = max(4f * scale, 10f * scale)
                color = Color.BLACK
            }
            canvas.drawRoundRect(photoRect, innerRad, innerRad, borderPaint)
        }

        // Per-cell custom border stroke
        if (cell != null && cell.borderWidthPx > 0.5f) {
            val sw = cell.borderWidthPx * scale
            val half = sw / 2f
            val insetRect = RectF(photoRect.left + half, photoRect.top + half, photoRect.right - half, photoRect.bottom - half)
            if (insetRect.width() > 2f && insetRect.height() > 2f) {
                val cellBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = sw
                    color = cell.borderColorHex.toInt()
                }
                canvas.drawRoundRect(insetRect, (innerRad - half).coerceAtLeast(0f), (innerRad - half).coerceAtLeast(0f), cellBorderPaint)
            }
        }

        // Selection / swap outline (never drawn on export)
        if (isSelected || isSwapSource) {
            val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = max(4f, 6f * scale)
                color = if (isSwapSource) Color.parseColor("#FFD43B") else Color.parseColor("#00D2FF")
            }
            canvas.drawRoundRect(outerRect, frameRad, frameRad, strokePaint)
        }
    }

    private fun drawCaption(
        canvas: Canvas,
        cap: CollageCaption,
        w: Float,
        h: Float,
        scale: Float,
        customFonts: List<AppFont>,
        isSelected: Boolean
    ) {
        if (cap.text.isBlank()) return
        val cx = cap.x.coerceIn(0f, 1f) * w
        val cy = cap.y.coerceIn(0f, 1f) * h
        val textSize = (cap.fontSizeSp * 1.45f * scale * cap.scale.coerceIn(0.4f, 3f)).coerceAtLeast(12f)
        val typeface = FontCatalog.resolveTypeface(
            context = context,
            fontId = cap.fontId,
            textForFallback = cap.text,
            customFonts = customFonts,
            bold = true,
            italic = false
        )
        val maxW = (w * 0.90f).toInt().coerceAtLeast(80)
        val fillPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            this.typeface = typeface
            this.textSize = textSize
            color = cap.textColorHex.toInt()
        }
        val layout = StaticLayout.Builder.obtain(cap.text, 0, cap.text.length, fillPaint, maxW)
            .setAlignment(Layout.Alignment.ALIGN_CENTER)
            .setIncludePad(true)
            .build()
        val contentW = (0 until layout.lineCount).maxOfOrNull { layout.getLineWidth(it) } ?: maxW.toFloat()
        val contentH = layout.height.toFloat()

        canvas.save()
        canvas.translate(cx, cy)

        val bgColor = cap.bgColorHex.toInt()
        val pad = 16f * scale
        if (Color.alpha(bgColor) > 0) {
            val bgRect = RectF(-contentW / 2f - pad, -contentH / 2f - pad * 0.55f, contentW / 2f + pad, contentH / 2f + pad * 0.55f)
            val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = bgColor }
            canvas.drawRoundRect(bgRect, 14f * scale, 14f * scale, bgPaint)
        }

        canvas.save()
        canvas.translate(-layout.width / 2f, -contentH / 2f)
        val strokePaint = TextPaint(fillPaint).apply {
            style = Paint.Style.STROKE
            strokeJoin = Paint.Join.ROUND
            strokeCap = Paint.Cap.ROUND
            strokeWidth = max(2f, 8f * scale)
            color = cap.strokeColorHex.toInt()
        }
        StaticLayout.Builder.obtain(cap.text, 0, cap.text.length, strokePaint, maxW)
            .setAlignment(Layout.Alignment.ALIGN_CENTER)
            .setIncludePad(true)
            .build()
            .draw(canvas)
        layout.draw(canvas)
        canvas.restore()

        if (isSelected) {
            val selRect = RectF(-contentW / 2f - pad, -contentH / 2f - pad * 0.65f, contentW / 2f + pad, contentH / 2f + pad * 0.65f)
            val selPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = max(2.5f, 3.5f * scale)
                color = Color.parseColor("#00D2FF")
            }
            canvas.drawRoundRect(selRect, 10f * scale, 10f * scale, selPaint)
        }
        canvas.restore()
    }

    suspend fun exportToFile(
        document: CollageProjectDocument,
        outputFile: File,
        format: ImageExportFormat,
        quality: Int,
        customFonts: List<AppFont> = emptyList()
    ): File = withContext(Dispatchers.IO) {
        val bmp = renderCollageToBitmap(
            document = document,
            targetWidthPx = document.canvasWidthPx,
            targetHeightPx = document.canvasHeightPx,
            selectedCellIndex = null,
            swapSourceIndex = null,
            customFonts = customFonts
        )
        try {
            FileOutputStream(outputFile).use { out ->
                val cf = when (format) {
                    ImageExportFormat.PNG -> Bitmap.CompressFormat.PNG
                    ImageExportFormat.JPG -> Bitmap.CompressFormat.JPEG
                    ImageExportFormat.WEBP -> if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
                        Bitmap.CompressFormat.WEBP_LOSSY
                    } else {
                        @Suppress("DEPRECATION")
                        Bitmap.CompressFormat.WEBP
                    }
                }
                bmp.compress(cf, quality.coerceIn(10, 100), out)
            }
            outputFile
        } finally {
            bmp.recycle()
        }
    }

    private fun drawBackground(canvas: Canvas, doc: CollageProjectDocument, w: Float, h: Float) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val c1 = doc.backgroundColorHex.toInt()
        val c2 = doc.backgroundEndColorHex.toInt()
        when (doc.backgroundStyle) {
            BackgroundStyle.SOLID, BackgroundStyle.CHECKERBOARD -> {
                paint.color = c1
                canvas.drawRect(0f, 0f, w, h, paint)
            }
            BackgroundStyle.GRADIENT_LINEAR -> {
                paint.shader = LinearGradient(0f, 0f, w, h, c1, c2, Shader.TileMode.CLAMP)
                canvas.drawRect(0f, 0f, w, h, paint)
            }
            BackgroundStyle.GRADIENT_RADIAL -> {
                paint.shader = RadialGradient(w * 0.5f, h * 0.5f, max(w, h) * 0.7f, c1, c2, Shader.TileMode.CLAMP)
                canvas.drawRect(0f, 0f, w, h, paint)
            }
        }
        val bgPath = doc.backgroundImagePath
        if (!bgPath.isNullOrBlank()) {
            val bgBmp = decodeBounded(bgPath, w.toInt(), h.toInt())
            if (bgBmp != null) {
                val sc = max(w / bgBmp.width, h / bgBmp.height)
                val dw = bgBmp.width * sc
                val dh = bgBmp.height * sc
                canvas.drawBitmap(bgBmp, null, RectF((w - dw) / 2f, (h - dh) / 2f, (w + dw) / 2f, (h + dh) / 2f), Paint(Paint.FILTER_BITMAP_FLAG))
                bgBmp.recycle()
            }
        }
    }

    private fun decodeBounded(pathOrUri: String, reqW: Int, reqH: Int): Bitmap? {
        return runCatching {
            val isContent = pathOrUri.startsWith("content://")
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            if (isContent) {
                context.contentResolver.openInputStream(Uri.parse(pathOrUri))?.use {
                    BitmapFactory.decodeStream(it, null, bounds)
                }
            } else {
                BitmapFactory.decodeFile(pathOrUri, bounds)
            }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
            var sample = 1
            val hh = bounds.outHeight / 2
            val hw = bounds.outWidth / 2
            while ((hh / sample) >= reqH && (hw / sample) >= reqW) sample *= 2
            val opts = BitmapFactory.Options().apply { inSampleSize = sample.coerceAtLeast(1) }
            if (isContent) {
                context.contentResolver.openInputStream(Uri.parse(pathOrUri))?.use {
                    BitmapFactory.decodeStream(it, null, opts)
                }
            } else {
                BitmapFactory.decodeFile(pathOrUri, opts)
            }
        }.getOrNull()
    }
}
