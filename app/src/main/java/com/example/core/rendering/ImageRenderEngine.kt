package com.example.core.rendering

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.net.Uri
import android.os.Build
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import com.example.R
import com.example.core.typography.FontCatalog
import com.example.data.local.StickerCatalogData
import com.example.domain.model.AppFont
import com.example.domain.model.BackgroundStyle
import com.example.domain.model.BlendModeOption
import com.example.domain.model.BrushStyle
import com.example.domain.model.CropMaskShape
import com.example.domain.model.DrawingLayer
import com.example.domain.model.ImageAdjustments
import com.example.domain.model.ImageExportFormat
import com.example.domain.model.ImageOverlayLayer
import com.example.domain.model.ImageProjectDocument
import com.example.domain.model.MemeLayer
import com.example.domain.model.ShapeLayer
import com.example.domain.model.StickerLayer
import com.example.domain.model.TextAlignMode
import com.example.domain.model.TextLayer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * High-fidelity Android Canvas rendering engine for ImageProjectDocument.
 * Used identically for live preview, thumbnails, and PNG/JPG/WebP export so
 * WYSIWYG output matches the canvas 1:1.
 */
class ImageRenderEngine(private val context: Context) {

    private data class BaseCacheKey(
        val safeW: Int,
        val safeH: Int,
        val backgroundStyle: BackgroundStyle,
        val backgroundColorHex: Long,
        val backgroundEndColorHex: Long,
        val panelColors: List<Long>,
        val baseImagePath: String?,
        val baseDrawableName: String?,
        val baseAdjustments: com.example.domain.model.ImageAdjustments
    )

    @Volatile
    private var cachedBaseKey: BaseCacheKey? = null
    @Volatile
    private var cachedBaseBitmap: Bitmap? = null
    private val baseCacheLock = Any()

    private fun getOrRenderBaseBitmap(document: ImageProjectDocument, safeW: Int, safeH: Int): Bitmap {
        val key = BaseCacheKey(
            safeW = safeW,
            safeH = safeH,
            backgroundStyle = document.backgroundStyle,
            backgroundColorHex = document.backgroundColorHex,
            backgroundEndColorHex = document.backgroundEndColorHex,
            panelColors = document.basePanelSplitColors,
            baseImagePath = document.baseImagePath,
            baseDrawableName = document.baseDrawableName,
            baseAdjustments = document.baseAdjustments
        )
        synchronized(baseCacheLock) {
            val existing = cachedBaseBitmap
            if (cachedBaseKey == key && existing != null && !existing.isRecycled) {
                return existing.copy(Bitmap.Config.ARGB_8888, true)
            }
        }

        val fresh = Bitmap.createBitmap(safeW, safeH, Bitmap.Config.ARGB_8888)
        val c = Canvas(fresh)
        val scaleFactor = safeW.toFloat() / document.canvasWidthPx.coerceAtLeast(1).toFloat()

        // 1. Background
        drawBackground(c, document, safeW.toFloat(), safeH.toFloat())

        // 2. Panel splits (for classic two-panel editable meme templates)
        if (document.basePanelSplitColors.size >= 2) {
            val count = document.basePanelSplitColors.size
            val panelH = safeH.toFloat() / count
            val pPaint = Paint(Paint.ANTI_ALIAS_FLAG)
            document.basePanelSplitColors.forEachIndexed { idx, colorHex ->
                pPaint.color = colorHex.toInt()
                c.drawRect(0f, idx * panelH, safeW.toFloat(), (idx + 1) * panelH, pPaint)
            }
            pPaint.color = Color.argb(230, 255, 255, 255)
            pPaint.strokeWidth = 6f * scaleFactor
            for (i in 1 until count) {
                c.drawLine(0f, i * panelH, safeW.toFloat(), i * panelH, pPaint)
            }
        }

        // 3. Base drawable or imported photo with crop / rotate / flip / filters / blur
        val baseBitmap = loadBaseBitmap(document, safeW, safeH)
        if (baseBitmap != null) {
            drawBasePhotoWithAdjustments(c, baseBitmap, document, safeW, safeH)
            baseBitmap.recycle()
        }

        // Only cache preview-sized renders to keep memory footprint tight
        if (safeW <= 1080 && safeH <= 1920) {
            synchronized(baseCacheLock) {
                cachedBaseKey = key
                cachedBaseBitmap = fresh.copy(Bitmap.Config.ARGB_8888, false)
            }
        }
        return fresh
    }

    fun renderDocumentToBitmap(
        document: ImageProjectDocument,
        targetWidthPx: Int = document.canvasWidthPx,
        targetHeightPx: Int = document.canvasHeightPx,
        customFonts: List<AppFont> = emptyList(),
        selectedLayerId: String? = null,
        drawSafeArea: Boolean = false,
        excludedLayerId: String? = null
    ): Bitmap {
        val safeW = targetWidthPx.coerceIn(64, 4096)
        val safeH = targetHeightPx.coerceIn(64, 4096)
        val bitmap = getOrRenderBaseBitmap(document, safeW, safeH)
        val canvas = Canvas(bitmap)
        val scaleFactor = safeW.toFloat() / document.canvasWidthPx.coerceAtLeast(1).toFloat()

        // 4. Ordered editable layers
        for (layer in document.layers) {
            if (!layer.isVisible || layer.id == excludedLayerId) continue
            drawLayer(canvas, bitmap, layer, safeW.toFloat(), safeH.toFloat(), scaleFactor, customFonts, layer.id == selectedLayerId)
        }

        // 5. Optional safe-area guide (never drawn during export)
        if (drawSafeArea) {
            drawSafeAreaOverlay(canvas, document.canvasPresetId, safeW.toFloat(), safeH.toFloat())
        }

        return bitmap
    }

    /** Renders one layer onto a transparent canvas-sized bitmap for smooth 60fps GPU live dragging. */
    fun renderSingleLayerToBitmap(
        document: ImageProjectDocument,
        layer: MemeLayer,
        targetWidthPx: Int = document.canvasWidthPx,
        targetHeightPx: Int = document.canvasHeightPx,
        customFonts: List<AppFont> = emptyList(),
        showSelectionBox: Boolean = true
    ): Bitmap {
        val safeW = targetWidthPx.coerceIn(64, 4096)
        val safeH = targetHeightPx.coerceIn(64, 4096)
        val bitmap = Bitmap.createBitmap(safeW, safeH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val scaleFactor = safeW.toFloat() / document.canvasWidthPx.coerceAtLeast(1).toFloat()
        drawLayer(canvas, bitmap, layer, safeW.toFloat(), safeH.toFloat(), scaleFactor, customFonts, showSelectionBox)
        return bitmap
    }

    suspend fun exportToFile(
        document: ImageProjectDocument,
        outputFile: File,
        format: ImageExportFormat,
        quality: Int,
        customFonts: List<AppFont> = emptyList()
    ): File = withContext(Dispatchers.IO) {
        val bitmap = renderDocumentToBitmap(
            document = document,
            targetWidthPx = document.canvasWidthPx,
            targetHeightPx = document.canvasHeightPx,
            customFonts = customFonts,
            selectedLayerId = null,
            drawSafeArea = false
        )
        try {
            FileOutputStream(outputFile).use { out ->
                val compressFormat = when (format) {
                    ImageExportFormat.PNG -> Bitmap.CompressFormat.PNG
                    ImageExportFormat.JPG -> Bitmap.CompressFormat.JPEG
                    ImageExportFormat.WEBP -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        Bitmap.CompressFormat.WEBP_LOSSY
                    } else {
                        @Suppress("DEPRECATION")
                        Bitmap.CompressFormat.WEBP
                    }
                }
                bitmap.compress(compressFormat, quality.coerceIn(10, 100), out)
            }
            outputFile
        } finally {
            bitmap.recycle()
        }
    }

    private fun drawBackground(canvas: Canvas, doc: ImageProjectDocument, w: Float, h: Float) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val c1 = doc.backgroundColorHex.toInt()
        val c2 = doc.backgroundEndColorHex.toInt()
        when (doc.backgroundStyle) {
            BackgroundStyle.SOLID -> {
                paint.color = c1
                canvas.drawRect(0f, 0f, w, h, paint)
            }
            BackgroundStyle.GRADIENT_LINEAR -> {
                paint.shader = LinearGradient(0f, 0f, w, h, c1, c2, Shader.TileMode.CLAMP)
                canvas.drawRect(0f, 0f, w, h, paint)
            }
            BackgroundStyle.GRADIENT_RADIAL -> {
                paint.shader = RadialGradient(w * 0.5f, h * 0.45f, max(w, h) * 0.72f, c1, c2, Shader.TileMode.CLAMP)
                canvas.drawRect(0f, 0f, w, h, paint)
            }
            BackgroundStyle.CHECKERBOARD -> {
                val cell = max(24f, min(w, h) / 22f)
                paint.color = Color.WHITE
                canvas.drawRect(0f, 0f, w, h, paint)
                paint.color = Color.rgb(222, 226, 234)
                var y = 0f
                var row = 0
                while (y < h) {
                    var x = if (row % 2 == 0) 0f else cell
                    while (x < w) {
                        canvas.drawRect(x, y, x + cell, y + cell, paint)
                        x += cell * 2f
                    }
                    y += cell
                    row++
                }
            }
        }
    }

    private fun drawBasePhotoWithAdjustments(
        canvas: Canvas,
        src: Bitmap,
        doc: ImageProjectDocument,
        canvasW: Int,
        canvasH: Int
    ) {
        val adj = doc.baseAdjustments
        val cl = adj.cropLeft.coerceIn(0f, 0.85f)
        val ct = adj.cropTop.coerceIn(0f, 0.85f)
        val cr = adj.cropRight.coerceIn(cl + 0.1f, 1f)
        val cb = adj.cropBottom.coerceIn(ct + 0.1f, 1f)

        val sx = (cl * src.width).roundToInt().coerceIn(0, src.width - 1)
        val sy = (ct * src.height).roundToInt().coerceIn(0, src.height - 1)
        val sw = ((cr - cl) * src.width).roundToInt().coerceIn(1, src.width - sx)
        val sh = ((cb - ct) * src.height).roundToInt().coerceIn(1, src.height - sy)

        val cropped = if (sx == 0 && sy == 0 && sw == src.width && sh == src.height) {
            src
        } else {
            Bitmap.createBitmap(src, sx, sy, sw, sh)
        }

        val matrix = Matrix()
        if (adj.flipHorizontal || adj.flipVertical) {
            matrix.postScale(if (adj.flipHorizontal) -1f else 1f, if (adj.flipVertical) -1f else 1f)
        }
        val turns = ((adj.rotationQuarterTurns % 4) + 4) % 4
        if (turns != 0) {
            matrix.postRotate(turns * 90f)
        }
        val transformed = if (matrix.isIdentity) cropped else {
            Bitmap.createBitmap(cropped, 0, 0, cropped.width, cropped.height, matrix, true)
        }

        val finalBmp = if (adj.blurRadius > 0.5f) {
            fastDownsampleBlur(transformed, adj.blurRadius)
        } else transformed

        // Center-crop fill into canvas
        val scale = max(canvasW.toFloat() / finalBmp.width, canvasH.toFloat() / finalBmp.height)
        val drawW = finalBmp.width * scale
        val drawH = finalBmp.height * scale
        val left = (canvasW - drawW) / 2f
        val top = (canvasH - drawH) / 2f
        val destRect = RectF(left, top, left + drawW, top + drawH)

        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            colorFilter = ShaderColorFilters.fromAdjustments(adj)
        }
        val maskPath = when (adj.cropMaskShape) {
            CropMaskShape.CIRCLE -> Path().apply {
                val r = min(canvasW, canvasH) * 0.48f
                addCircle(canvasW / 2f, canvasH / 2f, r, Path.Direction.CW)
            }
            CropMaskShape.ROUNDED -> Path().apply {
                val pad = min(canvasW, canvasH) * 0.03f
                val corner = min(canvasW, canvasH) * 0.14f
                addRoundRect(RectF(pad, pad, canvasW - pad, canvasH - pad), corner, corner, Path.Direction.CW)
            }
            else -> null
        }
        if (maskPath != null) {
            canvas.save()
            canvas.clipPath(maskPath)
            canvas.drawBitmap(finalBmp, Rect(0, 0, finalBmp.width, finalBmp.height), destRect, paint)
            canvas.restore()
        } else {
            canvas.drawBitmap(finalBmp, Rect(0, 0, finalBmp.width, finalBmp.height), destRect, paint)
        }

        if (finalBmp !== transformed && finalBmp !== src) finalBmp.recycle()
        if (transformed !== cropped && transformed !== src) transformed.recycle()
        if (cropped !== src) cropped.recycle()
    }

    private fun drawLayer(
        canvas: Canvas,
        backingBitmap: Bitmap,
        layer: MemeLayer,
        w: Float,
        h: Float,
        scaleFactor: Float,
        customFonts: List<AppFont>,
        isSelected: Boolean
    ) {
        val cx = layer.x * w
        val cy = layer.y * h
        val alphaInt = (layer.opacity.coerceIn(0f, 1f) * 255f).roundToInt()

        canvas.save()
        canvas.translate(cx, cy)
        canvas.rotate(layer.rotationDeg)
        canvas.scale(layer.scale, layer.scale)

        var boundsW = 0f
        var boundsH = 0f

        when (layer) {
            is TextLayer -> {
                val pair = drawTextLayer(canvas, layer, w, scaleFactor, alphaInt, customFonts)
                boundsW = pair.first
                boundsH = pair.second
            }
            is StickerLayer -> {
                val sticker = StickerCatalogData.byId(layer.stickerId)
                val sizePx = min(w, h) * layer.baseSizeFraction
                if (sticker != null) {
                    StickerArtRenderer.drawSticker(canvas, sticker, sizePx, alphaInt)
                }
                boundsW = sizePx * 1.15f
                boundsH = sizePx * 0.9f
            }
            is ShapeLayer -> {
                val sw = w * layer.widthFraction
                val sh = h * layer.heightFraction
                StickerArtRenderer.drawShape(
                    canvas = canvas,
                    kind = layer.kind,
                    width = sw,
                    height = sh,
                    fillColor = layer.fillColorHex.toInt(),
                    strokeColor = layer.strokeColorHex.toInt(),
                    strokeWidth = layer.strokeWidthPx * scaleFactor,
                    alpha = alphaInt,
                    label = layer.labelText,
                    tailDir = layer.tailDir
                )
                boundsW = sw
                boundsH = sh
            }
            is ImageOverlayLayer -> {
                val drawW = w * layer.widthFraction
                val bmp = decodeBoundedBitmap(layer.imageUriOrPath, drawW.roundToInt().coerceIn(64, 1024), 1024)
                if (bmp != null) {
                    val aspect = bmp.height.toFloat() / bmp.width.coerceAtLeast(1)
                    val drawH = drawW * aspect
                    val rect = RectF(-drawW / 2f, -drawH / 2f, drawW / 2f, drawH / 2f)
                    val radius = layer.cornerRadiusPx * scaleFactor
                    val clipPath = Path().apply { addRoundRect(rect, radius, radius, Path.Direction.CW) }
                    canvas.save()
                    if (abs(layer.skewX) > 0.005f || abs(layer.skewY) > 0.005f) {
                        canvas.skew(layer.skewX.coerceIn(-0.6f, 0.6f), layer.skewY.coerceIn(-0.4f, 0.4f))
                    }
                    canvas.clipPath(clipPath)
                    val p = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                        alpha = alphaInt
                        if (layer.brightness != 0f || layer.contrast != 1f) {
                            colorFilter = ShaderColorFilters.fromAdjustments(
                                ImageAdjustments(brightness = layer.brightness, contrast = layer.contrast)
                            )
                        }
                        xfermode = when (layer.blendMode) {
                            BlendModeOption.NORMAL -> null
                            BlendModeOption.MULTIPLY -> PorterDuffXfermode(PorterDuff.Mode.MULTIPLY)
                            BlendModeOption.SCREEN -> PorterDuffXfermode(PorterDuff.Mode.SCREEN)
                            BlendModeOption.OVERLAY -> PorterDuffXfermode(PorterDuff.Mode.OVERLAY)
                        }
                    }
                    canvas.drawBitmap(bmp, null, rect, p)
                    canvas.restore()
                    if (layer.borderWidthPx > 0f && Color.alpha(layer.borderColorHex.toInt()) > 0) {
                        canvas.save()
                        if (abs(layer.skewX) > 0.005f || abs(layer.skewY) > 0.005f) {
                            canvas.skew(layer.skewX.coerceIn(-0.6f, 0.6f), layer.skewY.coerceIn(-0.4f, 0.4f))
                        }
                        val bp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                            style = Paint.Style.STROKE
                            strokeWidth = layer.borderWidthPx * scaleFactor
                            color = layer.borderColorHex.toInt()
                            alpha = alphaInt
                        }
                        canvas.drawRoundRect(rect, radius, radius, bp)
                        canvas.restore()
                    }
                    bmp.recycle()
                    boundsW = drawW
                    boundsH = drawH
                }
            }
            is DrawingLayer -> {
                drawFreehandLayer(canvas, backingBitmap, layer, w, h, alphaInt)
            }
        }

        if (isSelected && boundsW > 0f && boundsH > 0f) {
            val pad = 14f * scaleFactor
            val selRect = RectF(-boundsW / 2f - pad, -boundsH / 2f - pad, boundsW / 2f + pad, boundsH / 2f + pad)
            val selPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = max(2.5f, 3.5f * scaleFactor)
                color = Color.parseColor("#00D2FF")
            }
            canvas.drawRoundRect(selRect, 12f * scaleFactor, 12f * scaleFactor, selPaint)
            // Corner handle dots
            val handlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#00D2FF") }
            val r = max(6f, 8f * scaleFactor)
            canvas.drawCircle(selRect.left, selRect.top, r, handlePaint)
            canvas.drawCircle(selRect.right, selRect.top, r, handlePaint)
            canvas.drawCircle(selRect.left, selRect.bottom, r, handlePaint)
            canvas.drawCircle(selRect.right, selRect.bottom, r, handlePaint)
        }

        canvas.restore()
    }

    private fun drawTextLayer(
        canvas: Canvas,
        layer: TextLayer,
        canvasW: Float,
        scaleFactor: Float,
        alphaInt: Int,
        customFonts: List<AppFont>
    ): Pair<Float, Float> {
        val displayText = if (layer.isAllCaps) layer.text.uppercase() else layer.text
        if (displayText.isBlank()) return 0f to 0f

        val typeface = FontCatalog.resolveTypeface(
            context = context,
            fontId = layer.fontId,
            textForFallback = displayText,
            customFonts = customFonts,
            bold = layer.fontWeight >= 600,
            italic = layer.isItalic
        )

        val maxTextW = (canvasW * layer.maxWidthFraction).roundToInt().coerceAtLeast(100)
        val fontSize = layer.fontSizePx * scaleFactor

        val textAlign = when (layer.alignment) {
            TextAlignMode.LEFT -> Layout.Alignment.ALIGN_NORMAL
            TextAlignMode.CENTER -> Layout.Alignment.ALIGN_CENTER
            TextAlignMode.RIGHT -> Layout.Alignment.ALIGN_OPPOSITE
        }

        val textureBmp = layer.textureImagePath?.let { path ->
            decodeBoundedBitmap(path, 512, 512)
        }
        try {
            val fillPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                this.typeface = typeface
                this.textSize = fontSize
                this.letterSpacing = layer.letterSpacingEm
                this.alpha = alphaInt
                color = layer.textColorHex.toInt()
            }

            canvas.save()
            if (abs(layer.skewX) > 0.005f || abs(layer.skewY) > 0.005f) {
                canvas.skew(layer.skewX.coerceIn(-0.6f, 0.6f), layer.skewY.coerceIn(-0.4f, 0.4f))
            }

            // Curved / Arc Text Path (single-line join for crisp circular meme badges & punchlines)
            if (abs(layer.curveDeg) >= 4f) {
                val singleLine = displayText.replace('\n', ' ')
                val textW = fillPaint.measureText(singleLine).coerceAtLeast(fontSize)
                val sweepDeg = layer.curveDeg.coerceIn(-180f, 180f)
                val absSweepRad = (abs(sweepDeg) * PI / 180.0).toFloat()
                val arcRadius = (textW / absSweepRad).coerceIn(fontSize * 1.1f, canvasW * 2.5f)
                val path = Path()
                val oval = if (sweepDeg > 0f) {
                    // Arch upward (rainbow)
                    RectF(-arcRadius, 0f, arcRadius, arcRadius * 2f)
                } else {
                    // Smile downward
                    RectF(-arcRadius, -arcRadius * 2f, arcRadius, 0f)
                }
                val startAngle = if (sweepDeg > 0f) -90f - sweepDeg / 2f else 90f + abs(sweepDeg) / 2f
                val sweepAngle = if (sweepDeg > 0f) sweepDeg else sweepDeg
                path.addArc(oval, startAngle, sweepAngle)
                fillPaint.textAlign = Paint.Align.CENTER

                val vShift = if (sweepDeg > 0f) -arcRadius * (1f - kotlin.math.cos(absSweepRad / 2f)) * 0.5f else arcRadius * (1f - kotlin.math.cos(absSweepRad / 2f)) * 0.5f
                canvas.translate(0f, vShift)

                // 3D Extrude on arc
                if (layer.depth3dPx > 0.5f) {
                    val steps = (layer.depth3dPx * scaleFactor).roundToInt().coerceIn(1, 24)
                    val dPaint = TextPaint(fillPaint).apply {
                        style = Paint.Style.FILL
                        color = layer.depth3dColorHex.toInt()
                        alpha = alphaInt
                        shader = null
                    }
                    for (s in steps downTo 1) {
                        canvas.save()
                        canvas.translate(s * 0.7f, s * 1.0f)
                        canvas.drawTextOnPath(singleLine, path, 0f, 0f, dPaint)
                        canvas.restore()
                    }
                }
                // Stroke on arc
                if (layer.strokeWidthPx > 0.5f) {
                    val sPaint = TextPaint(fillPaint).apply {
                        style = Paint.Style.STROKE
                        strokeJoin = Paint.Join.ROUND
                        strokeCap = Paint.Cap.ROUND
                        strokeWidth = layer.strokeWidthPx * scaleFactor
                        color = layer.strokeColorHex.toInt()
                        alpha = alphaInt
                        if (layer.shadowEnabled) {
                            setShadowLayer(layer.shadowRadiusPx * scaleFactor, 0f, 4f * scaleFactor, layer.shadowColorHex.toInt())
                        }
                    }
                    canvas.drawTextOnPath(singleLine, path, 0f, 0f, sPaint)
                }
                applyTextFillShader(fillPaint, layer, textureBmp, -textW / 2f, -fontSize, textW / 2f, fontSize, alphaInt)
                if (layer.strokeWidthPx <= 0.5f && layer.shadowEnabled && layer.depth3dPx <= 0.5f) {
                    fillPaint.setShadowLayer(layer.shadowRadiusPx * scaleFactor, 0f, 4f * scaleFactor, layer.shadowColorHex.toInt())
                }
                canvas.drawTextOnPath(singleLine, path, 0f, 0f, fillPaint)
                canvas.restore()
                val estW = min(canvasW * 0.92f, textW * 1.05f)
                val estH = max(fontSize * 1.5f, arcRadius * (1f - kotlin.math.cos(absSweepRad / 2f)) + fontSize * 1.4f)
                return estW to estH
            }

            // Straight / Multiline Text Layout
            val layout = buildStaticLayout(displayText, fillPaint, maxTextW, textAlign, layer.lineHeightMultiplier)
            val contentW = (0 until layout.lineCount).maxOfOrNull { layout.getLineWidth(it) } ?: maxTextW.toFloat()
            val contentH = layout.height.toFloat()

            canvas.translate(-layout.width / 2f, -contentH / 2f)

            // Optional background pill
            val bgColor = layer.backgroundColorHex.toInt()
            if (Color.alpha(bgColor) > 0) {
                val pad = layer.backgroundPaddingPx * scaleFactor
                val bgLeft = (layout.width - contentW) / 2f - pad
                val bgRight = bgLeft + contentW + pad * 2f
                val bgRect = RectF(bgLeft, -pad * 0.6f, bgRight, contentH + pad * 0.6f)
                val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = bgColor
                    alpha = ((Color.alpha(bgColor) / 255f) * (alphaInt / 255f) * 255f).roundToInt()
                }
                val r = layer.backgroundCornerPx * scaleFactor
                canvas.drawRoundRect(bgRect, r, r, bgPaint)
            }

            // Optional mirror reflection underneath baseline
            if (layer.reflectionEnabled) {
                val reflTop = contentH + 4f * scaleFactor
                val reflSave = canvas.saveLayer(0f, reflTop, layout.width.toFloat(), reflTop + contentH, null)
                canvas.save()
                canvas.translate(0f, reflTop + contentH)
                canvas.scale(1f, -1f)
                val reflPaint = TextPaint(fillPaint).apply {
                    shader = null
                    color = layer.textColorHex.toInt()
                    alpha = (alphaInt * layer.reflectionOpacity.coerceIn(0.1f, 0.85f)).roundToInt()
                }
                buildStaticLayout(displayText, reflPaint, maxTextW, textAlign, layer.lineHeightMultiplier).draw(canvas)
                canvas.restore()
                val fadePaint = Paint().apply {
                    xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN)
                    shader = LinearGradient(
                        0f, reflTop, 0f, reflTop + contentH * 0.72f,
                        Color.WHITE, Color.TRANSPARENT, Shader.TileMode.CLAMP
                    )
                }
                canvas.drawRect(0f, reflTop, layout.width.toFloat(), reflTop + contentH, fadePaint)
                canvas.restoreToCount(reflSave)
            }

            // Pseudo-3D Extrude Depth stack
            if (layer.depth3dPx > 0.5f) {
                val steps = (layer.depth3dPx * scaleFactor).roundToInt().coerceIn(1, 24)
                val depthPaint = TextPaint(fillPaint).apply {
                    style = Paint.Style.FILL
                    color = layer.depth3dColorHex.toInt()
                    alpha = alphaInt
                    shader = null
                }
                if (layer.shadowEnabled) {
                    depthPaint.setShadowLayer(
                        layer.shadowRadiusPx * scaleFactor,
                        steps * 0.4f,
                        steps * 0.6f,
                        layer.shadowColorHex.toInt()
                    )
                }
                val depthLayout = buildStaticLayout(displayText, depthPaint, maxTextW, textAlign, layer.lineHeightMultiplier)
                for (s in steps downTo 1) {
                    canvas.save()
                    canvas.translate(s * 0.75f, s * 1.0f)
                    depthLayout.draw(canvas)
                    canvas.restore()
                }
            }

            // Stroke outline
            if (layer.strokeWidthPx > 0.5f) {
                val strokePaint = TextPaint(fillPaint).apply {
                    style = Paint.Style.STROKE
                    strokeJoin = Paint.Join.ROUND
                    strokeCap = Paint.Cap.ROUND
                    strokeWidth = layer.strokeWidthPx * scaleFactor
                    color = layer.strokeColorHex.toInt()
                    alpha = alphaInt
                    if (layer.shadowEnabled && layer.depth3dPx <= 0.5f) {
                        setShadowLayer(
                            layer.shadowRadiusPx * scaleFactor,
                            0f,
                            4f * scaleFactor,
                            layer.shadowColorHex.toInt()
                        )
                    }
                }
                buildStaticLayout(displayText, strokePaint, maxTextW, textAlign, layer.lineHeightMultiplier).draw(canvas)
            }

            // Fill (solid, gradient, or photo texture shader)
            applyTextFillShader(fillPaint, layer, textureBmp, 0f, 0f, layout.width.toFloat(), contentH, alphaInt)
            if (layer.strokeWidthPx <= 0.5f && layer.shadowEnabled && layer.depth3dPx <= 0.5f) {
                fillPaint.setShadowLayer(
                    layer.shadowRadiusPx * scaleFactor,
                    0f,
                    4f * scaleFactor,
                    layer.shadowColorHex.toInt()
                )
            }

            if (layer.innerShadowEnabled) {
                val pad = max(8f, layer.innerShadowRadiusPx * 2f * scaleFactor)
                val innerSave = canvas.saveLayer(-pad, -pad, layout.width + pad, contentH + pad, null)
                buildStaticLayout(displayText, fillPaint, maxTextW, textAlign, layer.lineHeightMultiplier).draw(canvas)
                // Draw an inward-offset inner-edge shadow clipped strictly to glyph alpha
                val innerEdgePaint = TextPaint(fillPaint).apply {
                    shader = null
                    style = Paint.Style.STROKE
                    strokeWidth = max(2f, layer.innerShadowRadiusPx * scaleFactor * 1.4f)
                    strokeJoin = Paint.Join.ROUND
                    color = layer.innerShadowColorHex.toInt()
                    alpha = ((Color.alpha(layer.innerShadowColorHex.toInt()) / 255f) * 0.72f * 255f).roundToInt()
                    xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_ATOP)
                }
                canvas.save()
                canvas.translate(1.5f * scaleFactor, 2f * scaleFactor)
                buildStaticLayout(displayText, innerEdgePaint, maxTextW, textAlign, layer.lineHeightMultiplier).draw(canvas)
                canvas.restore()
                canvas.restoreToCount(innerSave)
            } else {
                buildStaticLayout(displayText, fillPaint, maxTextW, textAlign, layer.lineHeightMultiplier).draw(canvas)
            }

            canvas.restore()
            return contentW to contentH
        } finally {
            if (textureBmp != null && !textureBmp.isRecycled) textureBmp.recycle()
        }
    }

    private fun applyTextFillShader(
        paint: TextPaint,
        layer: TextLayer,
        textureBmp: Bitmap?,
        left: Float,
        top: Float,
        right: Float,
        bottom: Float,
        alphaInt: Int
    ) {
        if (textureBmp != null && !textureBmp.isRecycled) {
            val w = (right - left).coerceAtLeast(1f)
            val h = (bottom - top).coerceAtLeast(1f)
            val sc = max(w / textureBmp.width, h / textureBmp.height)
            val m = Matrix().apply {
                setScale(sc, sc)
                postTranslate(left, top)
            }
            paint.shader = BitmapShader(textureBmp, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).apply {
                setLocalMatrix(m)
            }
            paint.alpha = alphaInt
        } else if (layer.gradientEnabled) {
            paint.shader = LinearGradient(
                left, top, right, bottom,
                layer.textColorHex.toInt(),
                layer.gradientEndColorHex.toInt(),
                Shader.TileMode.CLAMP
            )
            paint.alpha = alphaInt
        } else {
            paint.shader = null
            paint.color = layer.textColorHex.toInt()
            paint.alpha = alphaInt
        }
    }

    private fun buildStaticLayout(
        text: String,
        paint: TextPaint,
        width: Int,
        align: Layout.Alignment,
        lineMult: Float
    ): StaticLayout {
        return StaticLayout.Builder.obtain(text, 0, text.length, paint, width)
            .setAlignment(align)
            .setLineSpacing(0f, lineMult.coerceIn(0.8f, 2.5f))
            .setIncludePad(true)
            .build()
    }

    private fun loadBaseBitmap(doc: ImageProjectDocument, reqW: Int, reqH: Int): Bitmap? {
        if (!doc.baseImagePath.isNullOrBlank()) {
            decodeBoundedBitmap(doc.baseImagePath, reqW, reqH)?.let { return it }
        }
        val drawableName = doc.baseDrawableName ?: return null
        val resId = when (drawableName) {
            "img_tpl_reaction_duo" -> R.drawable.img_tpl_reaction_duo
            "img_tpl_office_chaos" -> R.drawable.img_tpl_office_chaos
            "img_tpl_cricket_hype" -> R.drawable.img_tpl_cricket_hype
            "img_home_hero" -> R.drawable.img_home_hero
            else -> return null
        }
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeResource(context.resources, resId, opts)
        opts.inSampleSize = calculateInSampleSize(opts.outWidth, opts.outHeight, reqW, reqH)
        opts.inJustDecodeBounds = false
        return BitmapFactory.decodeResource(context.resources, resId, opts)
    }

    private fun decodeBoundedBitmap(pathOrUri: String, reqW: Int, reqH: Int): Bitmap? {
        return runCatching {
            val isContent = pathOrUri.startsWith("content://")
            val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            if (isContent) {
                context.contentResolver.openInputStream(Uri.parse(pathOrUri))?.use {
                    BitmapFactory.decodeStream(it, null, boundsOpts)
                }
            } else {
                BitmapFactory.decodeFile(pathOrUri, boundsOpts)
            }
            if (boundsOpts.outWidth <= 0 || boundsOpts.outHeight <= 0) return null
            val opts = BitmapFactory.Options().apply {
                inSampleSize = calculateInSampleSize(boundsOpts.outWidth, boundsOpts.outHeight, reqW, reqH)
            }
            if (isContent) {
                context.contentResolver.openInputStream(Uri.parse(pathOrUri))?.use {
                    BitmapFactory.decodeStream(it, null, opts)
                }
            } else {
                BitmapFactory.decodeFile(pathOrUri, opts)
            }
        }.getOrNull()
    }

    private fun calculateInSampleSize(srcW: Int, srcH: Int, reqW: Int, reqH: Int): Int {
        var inSampleSize = 1
        if (srcH > reqH || srcW > reqW) {
            val halfH = srcH / 2
            val halfW = srcW / 2
            while ((halfH / inSampleSize) >= reqH && (halfW / inSampleSize) >= reqW) {
                inSampleSize *= 2
            }
        }
        return inSampleSize.coerceAtLeast(1)
    }

    private fun fastDownsampleBlur(src: Bitmap, radius: Float): Bitmap {
        val factor = (1f + (radius / 2.2f)).coerceIn(1.5f, 12f)
        val sw = max(8, (src.width / factor).roundToInt())
        val sh = max(8, (src.height / factor).roundToInt())
        val small = Bitmap.createScaledBitmap(src, sw, sh, true)
        val blurred = Bitmap.createScaledBitmap(small, src.width, src.height, true)
        small.recycle()
        return blurred
    }

    private fun drawFreehandLayer(
        canvas: Canvas,
        backingBitmap: Bitmap,
        layer: DrawingLayer,
        w: Float,
        h: Float,
        alphaInt: Int
    ) {
        if (layer.strokes.isEmpty()) return
        val hasMosaic = layer.strokes.any { it.style == BrushStyle.CENSOR_MOSAIC }
        val hasEraser = layer.strokes.any { it.style == BrushStyle.ERASER }

        // Read backing pixels once for fast mosaic sampling instead of per-pixel JNI getPixel calls
        val snapW = backingBitmap.width
        val snapH = backingBitmap.height
        val snapshotPixels = if (hasMosaic && snapW > 0 && snapH > 0) {
            IntArray(snapW * snapH).also {
                runCatching { backingBitmap.getPixels(it, 0, snapW, 0, 0, snapW, snapH) }
            }
        } else null

        canvas.save()
        canvas.translate(-w / 2f, -h / 2f)
        // Use an offscreen layer when erasing so PorterDuff.Mode.CLEAR only erases ink strokes, never the photo
        val saveLayerId = if (hasEraser) {
            canvas.saveLayer(0f, 0f, w, h, null)
        } else -1

        val minDim = min(w, h)
        val clearXfer = if (hasEraser) PorterDuffXfermode(PorterDuff.Mode.CLEAR) else null
        try {
            layer.strokes.forEach { stroke ->
                if (stroke.points.isEmpty()) return@forEach
                val sw = max(4f, stroke.widthFraction * minDim)
                when (stroke.style) {
                    BrushStyle.PEN, BrushStyle.HIGHLIGHTER, BrushStyle.ERASER -> {
                        val strokeWidthPx = when (stroke.style) {
                            BrushStyle.HIGHLIGHTER -> sw * 1.9f
                            BrushStyle.ERASER -> sw * 1.6f
                            else -> sw
                        }
                        val colorInt = stroke.colorHex.toInt()
                        val colorAlpha = Color.alpha(colorInt) / 255f
                        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                            style = Paint.Style.STROKE
                            strokeCap = Paint.Cap.ROUND
                            strokeJoin = Paint.Join.ROUND
                            strokeWidth = strokeWidthPx
                            if (stroke.style == BrushStyle.ERASER) {
                                xfermode = clearXfer
                                color = Color.TRANSPARENT
                                alpha = 255
                            } else {
                                color = colorInt
                                val baseAlpha = if (stroke.style == BrushStyle.HIGHLIGHTER) 0.42f else 1f
                                alpha = (alphaInt * colorAlpha * baseAlpha).roundToInt().coerceIn(0, 255)
                            }
                        }
                        if (stroke.points.size == 1) {
                            val pt = stroke.points.first()
                            paint.style = Paint.Style.FILL
                            canvas.drawCircle(pt.x * w, pt.y * h, strokeWidthPx / 2f, paint)
                        } else {
                            val path = buildSmoothPath(stroke.points, w, h)
                            canvas.drawPath(path, paint)
                        }
                    }
                    BrushStyle.LINE, BrushStyle.ARROW, BrushStyle.CIRCLE -> {
                        val colorInt = stroke.colorHex.toInt()
                        val colorAlpha = Color.alpha(colorInt) / 255f
                        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                            style = Paint.Style.STROKE
                            strokeCap = Paint.Cap.ROUND
                            strokeJoin = Paint.Join.ROUND
                            strokeWidth = sw
                            color = colorInt
                            alpha = (alphaInt * colorAlpha).roundToInt().coerceIn(0, 255)
                        }
                        val p1 = stroke.points.first()
                        val p2 = stroke.points.last()
                        val x1 = p1.x * w
                        val y1 = p1.y * h
                        val x2 = p2.x * w
                        val y2 = p2.y * h
                        when (stroke.style) {
                            BrushStyle.LINE -> canvas.drawLine(x1, y1, x2, y2, paint)
                            BrushStyle.ARROW -> {
                                canvas.drawLine(x1, y1, x2, y2, paint)
                                val angle = kotlin.math.atan2((y2 - y1).toDouble(), (x2 - x1).toDouble())
                                val headLen = max(18f, sw * 3.8f)
                                val a1 = angle - Math.PI / 6.0
                                val a2 = angle + Math.PI / 6.0
                                val headPath = Path().apply {
                                    moveTo(x2, y2)
                                    lineTo((x2 - headLen * kotlin.math.cos(a1)).toFloat(), (y2 - headLen * kotlin.math.sin(a1)).toFloat())
                                    moveTo(x2, y2)
                                    lineTo((x2 - headLen * kotlin.math.cos(a2)).toFloat(), (y2 - headLen * kotlin.math.sin(a2)).toFloat())
                                }
                                canvas.drawPath(headPath, paint)
                            }
                            BrushStyle.CIRCLE -> {
                                val oval = RectF(min(x1, x2), min(y1, y2), max(x1, x2), max(y1, y2))
                                canvas.drawOval(oval, paint)
                            }
                            else -> Unit
                        }
                    }
                    BrushStyle.CENSOR_MOSAIC -> {
                        val cell = max(10f, sw * 0.72f)
                        val blockPaint = Paint().apply { style = Paint.Style.FILL }
                        val visited = HashSet<Long>(stroke.points.size * 9)
                        stroke.points.forEach { pt ->
                            val px = pt.x * w
                            val py = pt.y * h
                            for (dx in -1..1) {
                                for (dy in -1..1) {
                                    val gx = (px / cell).toInt() + dx
                                    val gy = (py / cell).toInt() + dy
                                    val cellKey = (gx.toLong() shl 32) or (gy.toLong() and 0xffffffffL)
                                    if (!visited.add(cellKey)) continue
                                    val left = gx * cell
                                    val top = gy * cell
                                    val sampledColor = if (snapshotPixels != null) {
                                        sampleBlockColorFast(snapshotPixels, left, top, cell, snapW, snapH)
                                    } else {
                                        Color.rgb(68, 76, 94)
                                    }
                                    blockPaint.color = sampledColor
                                    blockPaint.alpha = alphaInt
                                    canvas.drawRect(left, top, left + cell, top + cell, blockPaint)
                                }
                            }
                        }
                    }
                }
            }
        } finally {
            if (saveLayerId != -1) {
                canvas.restoreToCount(saveLayerId)
            }
            canvas.restore()
        }
    }

    /** Builds a smooth midpoint quadratic Bezier path from normalized stroke points. */
    private fun buildSmoothPath(points: List<com.example.domain.model.StrokePoint>, w: Float, h: Float): Path {
        val path = Path()
        val first = points[0]
        var prevX = first.x * w
        var prevY = first.y * h
        path.moveTo(prevX, prevY)
        for (i in 1 until points.size) {
            val curX = points[i].x * w
            val curY = points[i].y * h
            val midX = (prevX + curX) * 0.5f
            val midY = (prevY + curY) * 0.5f
            path.quadTo(prevX, prevY, midX, midY)
            prevX = curX
            prevY = curY
        }
        path.lineTo(prevX, prevY)
        return path
    }

    /** Samples a 3×3 grid inside a mosaic block directly from the pre-read ARGB pixel array. */
    private fun sampleBlockColorFast(pixels: IntArray, left: Float, top: Float, cell: Float, w: Int, h: Int): Int {
        var rSum = 0
        var gSum = 0
        var bSum = 0
        var count = 0
        for (sy in 0..2) {
            val y = (top + cell * ((sy + 0.5f) / 3f)).roundToInt().coerceIn(0, h - 1)
            val rowOffset = y * w
            for (sx in 0..2) {
                val x = (left + cell * ((sx + 0.5f) / 3f)).roundToInt().coerceIn(0, w - 1)
                val px = pixels[rowOffset + x]
                rSum += Color.red(px)
                gSum += Color.green(px)
                bSum += Color.blue(px)
                count++
            }
        }
        return if (count > 0) Color.rgb(rSum / count, gSum / count, bSum / count) else Color.rgb(68, 76, 94)
    }

    private fun drawSafeAreaOverlay(canvas: Canvas, presetId: String, w: Float, h: Float) {
        val preset = com.example.core.common.CanvasPresets.byId(presetId)
        val isVertical = preset.heightPx > preset.widthPx
        if (isVertical) {
            val dangerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.FILL
                color = Color.argb(56, 255, 94, 126)
            }
            // Bottom caption/description bar danger zone (18%)
            canvas.drawRect(0f, h * 0.82f, w, h, dangerPaint)
            // Right-side like/comment/share rail danger zone (12%)
            canvas.drawRect(w * 0.88f, h * 0.28f, w, h * 0.82f, dangerPaint)
        }
        val left = w * preset.safeSideFraction
        val right = w * (1f - preset.safeSideFraction)
        val top = h * preset.safeTopFraction
        val bottom = h * (1f - preset.safeBottomFraction)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 3f
            color = Color.argb(180, 0, 210, 255)
        }
        canvas.drawRect(left, top, right, bottom, paint)
    }
}
