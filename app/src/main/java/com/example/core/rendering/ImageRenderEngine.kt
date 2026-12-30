package com.example.core.rendering

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapShader
import android.graphics.BlendMode
import android.graphics.BlurMaskFilter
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
import android.util.LruCache
import android.text.Spannable
import android.text.SpannableString
import android.text.StaticLayout
import android.text.TextPaint
import android.text.style.ForegroundColorSpan
import com.example.R
import com.example.core.typography.FontCatalog
import com.example.core.typography.InlineHighlightParser
import com.example.core.typography.ParsedHighlightText
import com.example.data.local.StickerCatalogData
import com.example.domain.model.AppFont
import com.example.domain.model.BackgroundStyle
import com.example.domain.model.BlendModeOption
import com.example.domain.model.BrushStyle
import com.example.domain.model.CropMaskShape
import com.example.domain.model.DrawingLayer
import com.example.domain.model.GradientScrimMode
import com.example.domain.model.ImageAdjustments
import com.example.domain.model.ImageExportFormat
import com.example.domain.model.ImageFilterPreset
import com.example.domain.model.ImageOverlayLayer
import com.example.domain.model.ImageProjectDocument
import com.example.domain.model.MemeLayer
import com.example.domain.model.OverlayMaskShape
import com.example.domain.model.SafeAreaPreset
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
 * Unscaled rendered bounds of a layer expressed as fractions of the canvas width/height.
 * Used by Compose interactive selection boxes and edge/corner resize handles.
 */
data class RenderedLayerBounds(
    val widthFraction: Float,
    val heightFraction: Float,
    val boxWidthFraction: Float = widthFraction
)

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
        val baseAdjustments: com.example.domain.model.ImageAdjustments,
        val headerBarHeightFraction: Float,
        val headerBarColorHex: Long,
        val photoSlots: List<com.example.domain.model.TemplatePhotoSlot>,
        val panelGapPx: Float = 0f,
        val panelCornerRadiusPx: Float = 0f
    )

    @Volatile
    private var cachedBaseKey: BaseCacheKey? = null
    @Volatile
    private var cachedBaseBitmap: Bitmap? = null
    private val baseCacheLock = Any()

    // Bounded in-memory caches so overlay photos & sticker outlines never re-decode from disk on drag/release
    private val decodedOverlayCache = object : LruCache<String, Bitmap>(24 * 1024) {
        override fun sizeOf(key: String, value: Bitmap): Int = (value.allocationByteCount / 1024).coerceAtLeast(1)
    }
    private val outlineTintCache = object : LruCache<String, Bitmap>(8 * 1024) {
        override fun sizeOf(key: String, value: Bitmap): Int = (value.allocationByteCount / 1024).coerceAtLeast(1)
    }

    private fun getCachedDecodedBitmap(pathOrUri: String, reqW: Int, reqH: Int): Bitmap? {
        val qW = ((reqW.coerceIn(128, 1024) + 63) / 64) * 64
        val qH = ((reqH.coerceIn(128, 1024) + 63) / 64) * 64
        val stamp = if (!pathOrUri.startsWith("content://")) {
            runCatching { File(pathOrUri).lastModified() }.getOrDefault(0L)
        } else 0L
        val key = "$pathOrUri|$stamp|$qW|$qH"
        synchronized(decodedOverlayCache) {
            val cached = decodedOverlayCache.get(key)
            if (cached != null && !cached.isRecycled) return cached
        }
        val decoded = decodeBoundedBitmap(pathOrUri, qW, qH) ?: return null
        synchronized(decodedOverlayCache) {
            decodedOverlayCache.put(key, decoded)
        }
        return decoded
    }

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
            baseAdjustments = document.baseAdjustments,
            headerBarHeightFraction = document.headerBarHeightFraction,
            headerBarColorHex = document.headerBarColorHex,
            photoSlots = document.photoSlots,
            panelGapPx = document.panelGapPx,
            panelCornerRadiusPx = document.panelCornerRadiusPx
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
            val gap = (document.panelGapPx * scaleFactor).coerceIn(0f, safeH * 0.1f)
            val corner = (document.panelCornerRadiusPx * scaleFactor).coerceIn(0f, 64f)
            val totalGap = gap * (count - 1)
            val panelH = ((safeH.toFloat() - totalGap) / count).coerceAtLeast(1f)
            val pPaint = Paint(Paint.ANTI_ALIAS_FLAG)
            document.basePanelSplitColors.forEachIndexed { idx, colorHex ->
                pPaint.color = colorHex.toInt()
                val top = idx * (panelH + gap)
                val rect = RectF(
                    if (gap > 0.5f) gap * 0.5f else 0f,
                    if (idx == 0 && gap > 0.5f) gap * 0.5f else top,
                    if (gap > 0.5f) safeW.toFloat() - gap * 0.5f else safeW.toFloat(),
                    if (idx == count - 1 && gap > 0.5f) safeH.toFloat() - gap * 0.5f else top + panelH
                )
                if (corner > 0.5f) c.drawRoundRect(rect, corner, corner, pPaint)
                else c.drawRect(rect, pPaint)
            }
            if (gap <= 0.5f) {
                pPaint.color = Color.argb(230, 255, 255, 255)
                pPaint.strokeWidth = 6f * scaleFactor
                for (i in 1 until count) {
                    c.drawLine(0f, i * panelH, safeW.toFloat(), i * panelH, pPaint)
                }
            }
        }

        val headerH = if (document.headerBarHeightFraction > 0.005f) {
            safeH * document.headerBarHeightFraction.coerceIn(0f, 0.34f)
        } else 0f

        // 3. Base drawable or imported photo with crop / rotate / flip / filters / blur
        val baseBitmap = loadBaseBitmap(document, safeW, safeH)
        if (baseBitmap != null) {
            drawBasePhotoWithAdjustments(c, baseBitmap, document, safeW, safeH, topOffsetPx = headerH)
            baseBitmap.recycle()
        }

        // 3a. Multi-panel tappable template photo slots (clipped cleanly, graded with baseAdjustments)
        if (document.photoSlots.isNotEmpty()) {
            drawTemplatePhotoSlots(c, document, safeW.toFloat(), safeH.toFloat(), scaleFactor)
        }

        // 3b. Atmosphere overlays: Gradient Fade Scrim, Vignette & deterministic Film Grain
        val adj = document.baseAdjustments
        if (adj.scrimMode != GradientScrimMode.NONE && adj.scrimIntensity > 0.01f) {
            drawGradientScrim(c, adj, safeW.toFloat(), safeH.toFloat())
        }
        if (adj.vignette > 0.01f) {
            drawVignette(c, adj.vignette, safeW.toFloat(), safeH.toFloat())
        }
        if (adj.grain > 0.01f) {
            drawFilmGrain(c, adj.grain, safeW.toFloat(), safeH.toFloat())
        }

        // 3c. Classic top caption bar drawn crisp above scrim/vignette/grain (behind text layers)
        if (headerH > 1f) {
            val barColor = document.headerBarColorHex.toInt()
            val barPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.FILL
                color = barColor
            }
            c.drawRect(0f, 0f, safeW.toFloat(), headerH, barPaint)
            val lum = 0.299 * Color.red(barColor) + 0.587 * Color.green(barColor) + 0.114 * Color.blue(barColor)
            val divPaint = Paint().apply {
                color = if (lum > 150) Color.argb(40, 0, 0, 0) else Color.argb(60, 255, 255, 255)
                strokeWidth = max(1.5f, 2f * scaleFactor)
            }
            c.drawLine(0f, headerH, safeW.toFloat(), headerH, divPaint)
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

    /** Generates miniature live preview bitmaps for every ImageFilterPreset from the current base canvas. */
    fun renderBaseFilterThumbnails(
        document: ImageProjectDocument,
        thumbSizePx: Int = 96
    ): Map<ImageFilterPreset, Bitmap> {
        val safeThumb = thumbSizePx.coerceIn(48, 160)
        val rawDoc = document.copy(
            baseAdjustments = document.baseAdjustments.copy(
                filterPreset = ImageFilterPreset.NONE,
                blurRadius = 0f,
                vignette = 0f,
                grain = 0f,
                scrimMode = GradientScrimMode.NONE
            )
        )
        val raw = Bitmap.createBitmap(safeThumb, safeThumb, Bitmap.Config.ARGB_8888)
        val rc = Canvas(raw)
        drawBackground(rc, rawDoc, safeThumb.toFloat(), safeThumb.toFloat())
        if (rawDoc.basePanelSplitColors.size >= 2) {
            val count = rawDoc.basePanelSplitColors.size
            val panelH = safeThumb.toFloat() / count
            val pPaint = Paint(Paint.ANTI_ALIAS_FLAG)
            rawDoc.basePanelSplitColors.forEachIndexed { idx, colorHex ->
                pPaint.color = colorHex.toInt()
                rc.drawRect(0f, idx * panelH, safeThumb.toFloat(), (idx + 1) * panelH, pPaint)
            }
        }
        val basePhoto = loadBaseBitmap(rawDoc, safeThumb * 2, safeThumb * 2)
        if (basePhoto != null) {
            // Draw unfiltered transformed/cropped base into thumbnail square
            val neutralDoc = rawDoc.copy(
                baseAdjustments = rawDoc.baseAdjustments.copy(
                    brightness = 0f,
                    contrast = 1f,
                    saturation = 1f,
                    warmth = 0f,
                    tint = 0f,
                    highlights = 0f,
                    shadows = 0f,
                    sharpen = 0f,
                    fade = 0f
                )
            )
            drawBasePhotoWithAdjustments(rc, basePhoto, neutralDoc, safeThumb, safeThumb)
            basePhoto.recycle()
        }

        val adj = document.baseAdjustments
        val result = LinkedHashMap<ImageFilterPreset, Bitmap>(ImageFilterPreset.entries.size)
        for (preset in ImageFilterPreset.entries) {
            val out = Bitmap.createBitmap(safeThumb, safeThumb, Bitmap.Config.ARGB_8888)
            val oc = Canvas(out)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                colorFilter = android.graphics.ColorMatrixColorFilter(
                    ShaderColorFilters.buildMatrix(
                        brightness = adj.brightness,
                        contrast = adj.contrast,
                        saturation = adj.saturation,
                        preset = preset,
                        warmth = adj.warmth,
                        filterStrength = if (preset == ImageFilterPreset.NONE) 1f else adj.filterStrength,
                        tint = adj.tint,
                        highlights = adj.highlights,
                        shadows = adj.shadows,
                        fade = adj.fade
                    )
                )
            }
            oc.drawBitmap(raw, 0f, 0f, paint)
            result[preset] = out
        }
        raw.recycle()
        return result
    }

    private fun drawGradientScrim(canvas: Canvas, adj: ImageAdjustments, w: Float, h: Float) {
        val baseRgb = adj.scrimColorHex.toInt() and 0x00FFFFFF
        val maxAlpha = (adj.scrimIntensity.coerceIn(0f, 1f) * 255f).roundToInt().coerceIn(0, 255)
        val solidColor = (maxAlpha shl 24) or baseRgb
        val clearColor = baseRgb // alpha = 0
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        when (adj.scrimMode) {
            GradientScrimMode.NONE -> return
            GradientScrimMode.BOTTOM -> {
                val startY = h * 0.48f
                paint.shader = LinearGradient(0f, startY, 0f, h, clearColor, solidColor, Shader.TileMode.CLAMP)
                canvas.drawRect(0f, startY, w, h, paint)
            }
            GradientScrimMode.TOP -> {
                val endY = h * 0.52f
                paint.shader = LinearGradient(0f, 0f, 0f, endY, solidColor, clearColor, Shader.TileMode.CLAMP)
                canvas.drawRect(0f, 0f, w, endY, paint)
            }
            GradientScrimMode.BOTH -> {
                val topEnd = h * 0.40f
                paint.shader = LinearGradient(0f, 0f, 0f, topEnd, solidColor, clearColor, Shader.TileMode.CLAMP)
                canvas.drawRect(0f, 0f, w, topEnd, paint)
                val botStart = h * 0.60f
                paint.shader = LinearGradient(0f, botStart, 0f, h, clearColor, solidColor, Shader.TileMode.CLAMP)
                canvas.drawRect(0f, botStart, w, h, paint)
            }
            GradientScrimMode.LEFT -> {
                val endX = w * 0.52f
                paint.shader = LinearGradient(0f, 0f, endX, 0f, solidColor, clearColor, Shader.TileMode.CLAMP)
                canvas.drawRect(0f, 0f, endX, h, paint)
            }
            GradientScrimMode.RIGHT -> {
                val startX = w * 0.48f
                paint.shader = LinearGradient(startX, 0f, w, 0f, clearColor, solidColor, Shader.TileMode.CLAMP)
                canvas.drawRect(startX, 0f, w, h, paint)
            }
        }
    }

    private fun drawVignette(canvas: Canvas, strength: Float, w: Float, h: Float) {
        val clamped = strength.coerceIn(0f, 1f)
        val radius = max(w, h) * 0.78f
        val edgeAlpha = (clamped * 220f).roundToInt().coerceIn(0, 230)
        val midAlpha = (clamped * 68f).roundToInt().coerceIn(0, 120)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                w * 0.5f,
                h * 0.5f,
                radius,
                intArrayOf(
                    Color.TRANSPARENT,
                    Color.TRANSPARENT,
                    Color.argb(midAlpha, 0, 0, 0),
                    Color.argb(edgeAlpha, 0, 0, 0)
                ),
                floatArrayOf(0f, 0.36f, 0.72f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, w, h, paint)
    }

    private fun drawFilmGrain(canvas: Canvas, strength: Float, w: Float, h: Float) {
        val tile = getOrCreateGrainTile()
        val alphaInt = (strength.coerceIn(0f, 1f) * 92f).roundToInt().coerceIn(0, 110)
        val paint = Paint().apply {
            shader = BitmapShader(tile, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT)
            alpha = alphaInt
        }
        canvas.drawRect(0f, 0f, w, h, paint)
    }

    private fun getOrCreateGrainTile(): Bitmap {
        val existing = sharedGrainTile
        if (existing != null && !existing.isRecycled) return existing
        synchronized(grainLock) {
            val cached = sharedGrainTile
            if (cached != null && !cached.isRecycled) return cached
            val size = 128
            val pixels = IntArray(size * size)
            val rng = java.util.Random(42L)
            for (i in pixels.indices) {
                val lum = if (rng.nextBoolean()) 255 else 0
                val a = 40 + rng.nextInt(190)
                pixels[i] = Color.argb(a, lum, lum, lum)
            }
            return Bitmap.createBitmap(pixels, size, size, Bitmap.Config.ARGB_8888).also {
                sharedGrainTile = it
            }
        }
    }

    companion object {
        private val grainLock = Any()
        @Volatile
        private var sharedGrainTile: Bitmap? = null
    }

    fun renderDocumentToBitmap(
        document: ImageProjectDocument,
        targetWidthPx: Int = document.canvasWidthPx,
        targetHeightPx: Int = document.canvasHeightPx,
        customFonts: List<AppFont> = emptyList(),
        selectedLayerId: String? = null,
        drawSafeArea: Boolean = false,
        excludedLayerId: String? = null,
        drawSlotPlaceholders: Boolean = false
    ): Bitmap {
        val safeW = targetWidthPx.coerceIn(64, 4096)
        val safeH = targetHeightPx.coerceIn(64, 4096)
        val bitmap = getOrRenderBaseBitmap(document, safeW, safeH)
        val canvas = Canvas(bitmap)
        val scaleFactor = safeW.toFloat() / document.canvasWidthPx.coerceAtLeast(1).toFloat()

        // 3d. Editor-only subtle dashed cues on empty template photo slots (never exported!)
        if (drawSlotPlaceholders && document.photoSlots.any { it.imagePath.isNullOrBlank() }) {
            drawEmptySlotGuides(canvas, document.photoSlots, safeW.toFloat(), safeH.toFloat(), scaleFactor)
        }

        // 4. Ordered editable layers
        for (layer in document.layers) {
            if (!layer.isVisible || layer.id == excludedLayerId) continue
            drawLayer(canvas, bitmap, layer, safeW.toFloat(), safeH.toFloat(), scaleFactor, customFonts, layer.id == selectedLayerId)
        }

        // 4b. Crisp outer meme frame drawn above layers so nothing bleeds over the border
        if (document.frameWidthPx > 0.5f && Color.alpha(document.frameColorHex.toInt()) > 0) {
            val fw = (document.frameWidthPx * scaleFactor).coerceAtLeast(1f)
            val framePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = fw * 2f
                color = document.frameColorHex.toInt()
            }
            canvas.drawRect(0f, 0f, safeW.toFloat(), safeH.toFloat(), framePaint)
        }

        // 5. Optional safe-area guide (never drawn during export)
        if (drawSafeArea) {
            val activePreset = if (document.safeAreaPreset != SafeAreaPreset.NONE) {
                document.safeAreaPreset
            } else {
                SafeAreaPreset.IG_REEL
            }
            drawSafeAreaOverlay(canvas, document.canvasPresetId, activePreset, safeW.toFloat(), safeH.toFloat())
        }

        return bitmap
    }

    /** Renders all currently visible layers onto a transparent ARGB bitmap for non-destructive flattening. */
    fun renderVisibleLayersToBitmap(
        document: ImageProjectDocument,
        targetWidthPx: Int = document.canvasWidthPx,
        targetHeightPx: Int = document.canvasHeightPx,
        customFonts: List<AppFont> = emptyList()
    ): Bitmap {
        val safeW = targetWidthPx.coerceIn(64, 2048)
        val safeH = targetHeightPx.coerceIn(64, 2048)
        val out = Bitmap.createBitmap(safeW, safeH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val scaleFactor = safeW.toFloat() / document.canvasWidthPx.coerceAtLeast(1).toFloat()
        val hasMosaicOrBlur = document.layers.any {
            it.isVisible && it is DrawingLayer && it.strokes.any { s ->
                s.style == BrushStyle.CENSOR_MOSAIC || s.style == BrushStyle.CENSOR_BLUR || s.style == BrushStyle.SPOT_HEAL
            }
        }
        val backing = if (hasMosaicOrBlur) getOrRenderBaseBitmap(document, safeW, safeH) else out
        try {
            for (layer in document.layers) {
                if (!layer.isVisible) continue
                drawLayer(canvas, backing, layer, safeW.toFloat(), safeH.toFloat(), scaleFactor, customFonts, isSelected = false)
            }
        } finally {
            if (backing !== out && !backing.isRecycled) backing.recycle()
        }
        return out
    }

    private fun drawTemplatePhotoSlots(
        canvas: Canvas,
        doc: ImageProjectDocument,
        w: Float,
        h: Float,
        scaleFactor: Float
    ) {
        val adjFilter = ShaderColorFilters.fromAdjustments(doc.baseAdjustments)
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = max(1.5f, 3f * scaleFactor)
            color = Color.argb(190, 241, 245, 249)
        }
        val gapInset = (doc.panelGapPx * scaleFactor * 0.5f).coerceIn(0f, min(w, h) * 0.08f)
        val cornerPx = (doc.panelCornerRadiusPx * scaleFactor).coerceIn(0f, 64f)
        doc.photoSlots.forEach { slot ->
            val l = (slot.left.coerceIn(0f, 0.98f) * w) + gapInset
            val t = (slot.top.coerceIn(0f, 0.98f) * h) + gapInset
            val r = (slot.right.coerceIn(slot.left + 0.02f, 1f) * w) - gapInset
            val b = (slot.bottom.coerceIn(slot.top + 0.02f, 1f) * h) - gapInset
            if (r <= l + 1f || b <= t + 1f) return@forEach
            val rect = RectF(l, t, r, b)
            val slotW = (r - l).coerceAtLeast(1f)
            val slotH = (b - t).coerceAtLeast(1f)
            val clipPath = if (cornerPx > 0.5f) {
                Path().apply { addRoundRect(rect, cornerPx, cornerPx, Path.Direction.CW) }
            } else null

            bgPaint.color = slot.placeholderColorHex.toInt()
            if (clipPath != null) canvas.drawPath(clipPath, bgPaint) else canvas.drawRect(rect, bgPaint)

            val path = slot.imagePath
            if (!path.isNullOrBlank()) {
                val bmp = decodeBoundedBitmap(path, slotW.roundToInt().coerceIn(64, 1440), slotH.roundToInt().coerceIn(64, 1440))
                if (bmp != null) {
                    val coverScale = max(slotW / bmp.width.coerceAtLeast(1), slotH / bmp.height.coerceAtLeast(1))
                    val z = slot.zoom.coerceIn(1f, 4f)
                    val drawW = bmp.width * coverScale * z
                    val drawH = bmp.height * coverScale * z
                    val maxPanX = ((drawW - slotW) / 2f).coerceAtLeast(0f)
                    val maxPanY = ((drawH - slotH) / 2f).coerceAtLeast(0f)
                    val cx = rect.centerX() + (slot.panX.coerceIn(-1f, 1f) * maxPanX)
                    val cy = rect.centerY() + (slot.panY.coerceIn(-1f, 1f) * maxPanY)
                    val dest = RectF(cx - drawW / 2f, cy - drawH / 2f, cx + drawW / 2f, cy + drawH / 2f)
                    val imgPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                        colorFilter = adjFilter
                    }
                    canvas.save()
                    if (clipPath != null) canvas.clipPath(clipPath) else canvas.clipRect(rect)
                    canvas.drawBitmap(bmp, null, dest, imgPaint)
                    canvas.restore()
                    bmp.recycle()
                }
            }
            if (doc.photoSlots.size >= 2) {
                if (clipPath != null) canvas.drawPath(clipPath, borderPaint) else canvas.drawRect(rect, borderPaint)
            }
        }
    }

    private fun drawEmptySlotGuides(
        canvas: Canvas,
        slots: List<com.example.domain.model.TemplatePhotoSlot>,
        w: Float,
        h: Float,
        scaleFactor: Float
    ) {
        val dash = max(6f, 12f * scaleFactor)
        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = max(1.5f, 2.5f * scaleFactor)
            color = Color.argb(145, 0, 210, 255)
            pathEffect = android.graphics.DashPathEffect(floatArrayOf(dash, dash * 0.7f), 0f)
        }
        val pillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = Color.argb(128, 10, 14, 24)
        }
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(225, 226, 232, 240)
            textAlign = Paint.Align.CENTER
            textSize = max(12f, 22f * scaleFactor)
            isFakeBoldText = true
        }
        slots.filter { it.imagePath.isNullOrBlank() }.forEach { slot ->
            val pad = max(4f, 10f * scaleFactor)
            val rect = RectF(slot.left * w + pad, slot.top * h + pad, slot.right * w - pad, slot.bottom * h - pad)
            if (rect.width() < 24f || rect.height() < 24f) return@forEach
            canvas.drawRoundRect(rect, 8f * scaleFactor, 8f * scaleFactor, strokePaint)
            val chipLabel = "+ ${slot.label}"
            val tw = textPaint.measureText(chipLabel)
            val pillW = min(rect.width() - pad * 2f, tw + 24f * scaleFactor)
            val pillH = textPaint.textSize * 1.9f
            if (pillW > 30f && rect.height() > pillH * 1.2f) {
                val py = (rect.top + pillH * 0.9f).coerceAtMost(rect.centerY())
                val pillRect = RectF(rect.centerX() - pillW / 2f, py - pillH / 2f, rect.centerX() + pillW / 2f, py + pillH / 2f)
                canvas.drawRoundRect(pillRect, pillH / 2f, pillH / 2f, pillPaint)
                val fm = textPaint.fontMetrics
                canvas.drawText(chipLabel, rect.centerX(), py - (fm.ascent + fm.descent) / 2f, textPaint)
            }
        }
    }

    /** Renders one layer onto a transparent canvas-sized bitmap for smooth 60fps GPU live dragging. */
    fun renderSingleLayerToBitmap(
        document: ImageProjectDocument,
        layer: MemeLayer,
        targetWidthPx: Int = document.canvasWidthPx,
        targetHeightPx: Int = document.canvasHeightPx,
        customFonts: List<AppFont> = emptyList(),
        showSelectionBox: Boolean = true
    ): Bitmap = renderSingleLayerWithBounds(
        document = document,
        layer = layer,
        targetWidthPx = targetWidthPx,
        targetHeightPx = targetHeightPx,
        customFonts = customFonts,
        showSelectionBox = showSelectionBox
    ).first

    /** Renders one layer and returns its exact unscaled normalized bounds for live resize handles. */
    fun renderSingleLayerWithBounds(
        document: ImageProjectDocument,
        layer: MemeLayer,
        targetWidthPx: Int = document.canvasWidthPx,
        targetHeightPx: Int = document.canvasHeightPx,
        customFonts: List<AppFont> = emptyList(),
        showSelectionBox: Boolean = false
    ): Pair<Bitmap, RenderedLayerBounds> {
        val safeW = targetWidthPx.coerceIn(64, 4096)
        val safeH = targetHeightPx.coerceIn(64, 4096)
        val bitmap = Bitmap.createBitmap(safeW, safeH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val scaleFactor = safeW.toFloat() / document.canvasWidthPx.coerceAtLeast(1).toFloat()
        val bounds = drawLayer(canvas, bitmap, layer, safeW.toFloat(), safeH.toFloat(), scaleFactor, customFonts, showSelectionBox)
        return bitmap to bounds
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
                val ok = bitmap.compress(compressFormat, quality.coerceIn(10, 100), out)
                if (!ok) {
                    throw java.io.IOException("Failed to encode ${format.label} image output.")
                }
            }
            if (!outputFile.exists() || outputFile.length() == 0L) {
                throw java.io.IOException("Exported ${format.label} file is empty.")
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
        canvasH: Int,
        topOffsetPx: Float = 0f
    ) {
        val adj = doc.baseAdjustments
        val cl = adj.cropLeft.coerceIn(0f, 0.88f)
        val ct = adj.cropTop.coerceIn(0f, 0.88f)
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

        val blurredBmp = if (adj.blurRadius > 0.5f) {
            fastDownsampleBlur(transformed, adj.blurRadius)
        } else transformed

        val sharpenedBmp = if (adj.sharpen > 0.04f && adj.blurRadius <= 0.5f) {
            applyFastSharpen(blurredBmp, adj.sharpen)
        } else blurredBmp

        val creativeBmp = if (adj.duotoneEnabled || adj.colorPopEnabled) {
            applyCreativeColorEffects(sharpenedBmp, adj)
        } else sharpenedBmp

        val finalBmp = RgbCurvesEngine.applyCurves(
            src = creativeBmp,
            masterEncoded = adj.curvesMaster,
            redEncoded = adj.curvesRed,
            greenEncoded = adj.curvesGreen,
            blueEncoded = adj.curvesBlue
        )

        // Optional free-angle straighten with automatic inner zoom to eliminate corner triangles
        val straightDeg = adj.straightenAngleDeg.coerceIn(-45f, 45f)
        val hasStraighten = abs(straightDeg) > 0.1f
        val availH = (canvasH.toFloat() - topOffsetPx).coerceAtLeast(1f)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            colorFilter = ShaderColorFilters.fromAdjustments(adj)
        }
        val maskPath = when (adj.cropMaskShape) {
            CropMaskShape.CIRCLE -> Path().apply {
                val r = min(canvasW.toFloat(), availH) * 0.48f
                addCircle(canvasW / 2f, topOffsetPx + availH / 2f, r, Path.Direction.CW)
            }
            CropMaskShape.ROUNDED -> Path().apply {
                val pad = min(canvasW.toFloat(), availH) * 0.03f
                val corner = min(canvasW.toFloat(), availH) * 0.14f
                addRoundRect(RectF(pad, topOffsetPx + pad, canvasW - pad, canvasH - pad), corner, corner, Path.Direction.CW)
            }
            else -> null
        }

        canvas.save()
        if (topOffsetPx > 0.5f) {
            canvas.clipRect(0f, topOffsetPx, canvasW.toFloat(), canvasH.toFloat())
        }
        if (maskPath != null) {
            canvas.clipPath(maskPath)
        }

        // Optional Blur-Fill background: heavily blurred cover-crop behind a cleanly fitted foreground photo
        if (adj.blurFillBackground) {
            val blurRadius = (6f + adj.blurFillStrength.coerceIn(0.15f, 1f) * 24f)
            val bgBlur = fastDownsampleBlur(finalBmp, blurRadius)
            val coverScale = max(canvasW.toFloat() / bgBlur.width.coerceAtLeast(1), availH / bgBlur.height.coerceAtLeast(1))
            val bgW = bgBlur.width * coverScale
            val bgH = bgBlur.height * coverScale
            val bgLeft = (canvasW - bgW) / 2f
            val bgTop = topOffsetPx + (availH - bgH) / 2f
            canvas.drawBitmap(
                bgBlur,
                Rect(0, 0, bgBlur.width, bgBlur.height),
                RectF(bgLeft, bgTop, bgLeft + bgW, bgTop + bgH),
                paint
            )
            // Subtle dim wash for clean separation between blurred filler and sharp photo
            val dimPaint = Paint().apply { color = Color.argb(65, 0, 0, 0) }
            canvas.drawRect(0f, topOffsetPx, canvasW.toFloat(), canvasH.toFloat(), dimPaint)
            if (bgBlur !== finalBmp) bgBlur.recycle()
        }

        val scale = if (adj.blurFillBackground) {
            min(canvasW.toFloat() / finalBmp.width, availH / finalBmp.height)
        } else {
            max(canvasW.toFloat() / finalBmp.width, availH / finalBmp.height)
        }
        val drawW = finalBmp.width * scale
        val drawH = finalBmp.height * scale
        val left = (canvasW - drawW) / 2f
        val top = topOffsetPx + (availH - drawH) / 2f
        val destRect = RectF(left, top, left + drawW, top + drawH)

        if (hasStraighten) {
            val rad = Math.toRadians(abs(straightDeg).toDouble())
            val aspectRatio = max(drawW / drawH.coerceAtLeast(1f), drawH / drawW.coerceAtLeast(1f))
            val fillZoom = (kotlin.math.cos(rad) + aspectRatio * kotlin.math.sin(rad)).toFloat().coerceIn(1f, 2.2f)
            val cx = destRect.centerX()
            val cy = destRect.centerY()
            canvas.save()
            canvas.rotate(straightDeg, cx, cy)
            canvas.scale(fillZoom, fillZoom, cx, cy)
            canvas.drawBitmap(finalBmp, Rect(0, 0, finalBmp.width, finalBmp.height), destRect, paint)
            canvas.restore()
        } else {
            canvas.drawBitmap(finalBmp, Rect(0, 0, finalBmp.width, finalBmp.height), destRect, paint)
        }
        canvas.restore()

        if (finalBmp !== creativeBmp && finalBmp !== src) finalBmp.recycle()
        if (creativeBmp !== sharpenedBmp && creativeBmp !== src) creativeBmp.recycle()
        if (sharpenedBmp !== blurredBmp && sharpenedBmp !== src) sharpenedBmp.recycle()
        if (blurredBmp !== transformed && blurredBmp !== src) blurredBmp.recycle()
        if (transformed !== cropped && transformed !== src) transformed.recycle()
        if (cropped !== src) cropped.recycle()
    }

    /**
     * Renders the FULL uncropped base photo (with current flip, rotation, and color adjustments)
     * at its natural aspect ratio for interactive Crop Mode. Returning null means the document
     * has no base photo to crop directly.
     */
    fun renderUncroppedBaseForCrop(
        document: ImageProjectDocument,
        maxDimensionPx: Int = 960
    ): Bitmap? {
        val safeMax = maxDimensionPx.coerceIn(256, 1600)
        val src = loadBaseBitmap(document, safeMax, safeMax) ?: return null
        val adj = document.baseAdjustments
        val matrix = Matrix()
        if (adj.flipHorizontal || adj.flipVertical) {
            matrix.postScale(if (adj.flipHorizontal) -1f else 1f, if (adj.flipVertical) -1f else 1f)
        }
        val turns = ((adj.rotationQuarterTurns % 4) + 4) % 4
        if (turns != 0) {
            matrix.postRotate(turns * 90f)
        }
        val transformed = if (matrix.isIdentity) src else {
            Bitmap.createBitmap(src, 0, 0, src.width, src.height, matrix, true)
        }
        val scale = min(1f, safeMax.toFloat() / max(transformed.width, transformed.height).coerceAtLeast(1))
        val outW = (transformed.width * scale).roundToInt().coerceAtLeast(1)
        val outH = (transformed.height * scale).roundToInt().coerceAtLeast(1)
        val out = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            colorFilter = ShaderColorFilters.fromAdjustments(adj)
        }
        c.drawBitmap(
            transformed,
            Rect(0, 0, transformed.width, transformed.height),
            RectF(0f, 0f, outW.toFloat(), outH.toFloat()),
            paint
        )
        if (transformed !== src) transformed.recycle()
        src.recycle()
        return out
    }

    /** Renders an uncropped overlay photo for interactive edge-drag cropping. */
    fun renderUncroppedOverlayForCrop(layer: ImageOverlayLayer, maxDimensionPx: Int = 960): Bitmap? {
        val safeMax = maxDimensionPx.coerceIn(256, 1400)
        return decodeBoundedBitmap(layer.imageUriOrPath, safeMax, safeMax)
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
    ): RenderedLayerBounds {
        val cx = layer.x * w
        val cy = layer.y * h
        val alphaInt = (layer.opacity.coerceIn(0f, 1f) * 255f).roundToInt()

        canvas.save()
        canvas.translate(cx, cy)
        canvas.rotate(layer.rotationDeg)
        canvas.scale(layer.scale, layer.scale)

        var boundsW = 0f
        var boundsH = 0f
        var boxBoundsW = 0f

        when (layer) {
            is TextLayer -> {
                val pair = drawTextLayer(canvas, layer, w, scaleFactor, alphaInt, customFonts)
                boundsW = pair.first
                boundsH = pair.second
                boxBoundsW = if (abs(layer.curveDeg) >= 4f) boundsW else max(boundsW, w * layer.maxWidthFraction)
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
                val bubbleTypeface = if (layer.labelText.isNotBlank()) {
                    FontCatalog.resolveTypeface(
                        context = context,
                        fontId = layer.labelFontId.ifBlank { "noto_sans_telugu" },
                        textForFallback = layer.labelText,
                        customFonts = customFonts,
                        bold = true
                    )
                } else null
                val bubbleLabelColor = if (Color.alpha(layer.labelColorHex.toInt()) > 0) layer.labelColorHex.toInt() else null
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
                    tailDir = layer.tailDir,
                    labelTypeface = bubbleTypeface,
                    labelColorOverride = bubbleLabelColor
                )
                boundsW = sw
                boundsH = sh
            }
            is ImageOverlayLayer -> {
                val drawW = w * layer.widthFraction
                val rawBmp = getCachedDecodedBitmap(layer.imageUriOrPath, drawW.roundToInt().coerceIn(64, 1024), 1024)
                if (rawBmp != null) {
                    val cl = layer.cropLeft.coerceIn(0f, 0.88f)
                    val ct = layer.cropTop.coerceIn(0f, 0.88f)
                    val cr = layer.cropRight.coerceIn(cl + 0.1f, 1f)
                    val cb = layer.cropBottom.coerceIn(ct + 0.1f, 1f)
                    val sx = (cl * rawBmp.width).roundToInt().coerceIn(0, rawBmp.width - 1)
                    val sy = (ct * rawBmp.height).roundToInt().coerceIn(0, rawBmp.height - 1)
                    val sw = ((cr - cl) * rawBmp.width).roundToInt().coerceIn(1, rawBmp.width - sx)
                    val sh = ((cb - ct) * rawBmp.height).roundToInt().coerceIn(1, rawBmp.height - sy)
                    val rawCropped = if (sx == 0 && sy == 0 && sw == rawBmp.width && sh == rawBmp.height) {
                        rawBmp
                    } else {
                        Bitmap.createBitmap(rawBmp, sx, sy, sw, sh)
                    }
                    val rawEdited = if (layer.eraseStrokes.isNotEmpty()) {
                        val masked = Bitmap.createBitmap(rawCropped.width, rawCropped.height, Bitmap.Config.ARGB_8888)
                        val mc = Canvas(masked)
                        val mW = masked.width.toFloat()
                        val mH = masked.height.toFloat()
                        val minM = min(mW, mH)
                        mc.drawBitmap(rawCropped, 0f, 0f, null)
                        val clearPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                            style = Paint.Style.STROKE
                            strokeCap = Paint.Cap.ROUND
                            strokeJoin = Paint.Join.ROUND
                            color = Color.TRANSPARENT
                            xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR)
                        }
                        layer.eraseStrokes.forEach { st ->
                            if (st.points.isEmpty()) return@forEach
                            val strokeW = max(4f, st.widthFraction * minM)
                            if (st.style == BrushStyle.ERASER) {
                                clearPaint.strokeWidth = strokeW
                                if (st.points.size == 1) {
                                    val pt = st.points.first()
                                    clearPaint.style = Paint.Style.FILL
                                    mc.drawCircle(pt.x * mW, pt.y * mH, strokeW / 2f, clearPaint)
                                    clearPaint.style = Paint.Style.STROKE
                                } else {
                                    mc.drawPath(buildSmoothPath(st.points, mW, mH), clearPaint)
                                }
                            } else {
                                // Restore original pixels inside stroke mask
                                val restoreLayer = mc.saveLayer(0f, 0f, mW, mH, null)
                                val rMask = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                                    style = Paint.Style.STROKE
                                    strokeCap = Paint.Cap.ROUND
                                    strokeJoin = Paint.Join.ROUND
                                    strokeWidth = strokeW
                                    color = Color.WHITE
                                }
                                if (st.points.size == 1) {
                                    val pt = st.points.first()
                                    rMask.style = Paint.Style.FILL
                                    mc.drawCircle(pt.x * mW, pt.y * mH, strokeW / 2f, rMask)
                                } else {
                                    mc.drawPath(buildSmoothPath(st.points, mW, mH), rMask)
                                }
                                val srcInPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                                    xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_IN)
                                }
                                mc.drawBitmap(rawCropped, 0f, 0f, srcInPaint)
                                mc.restoreToCount(restoreLayer)
                            }
                        }
                        if (rawCropped !== rawBmp) rawCropped.recycle()
                        masked
                    } else rawCropped
                    val bmp = if (layer.blurRadius > 0.5f) {
                        fastDownsampleBlur(rawEdited, layer.blurRadius).also {
                            if (rawEdited !== rawBmp) rawEdited.recycle()
                        }
                    } else {
                        rawEdited
                    }
                    val aspect = bmp.height.toFloat() / bmp.width.coerceAtLeast(1)
                    val drawH = drawW * aspect
                    val rect = RectF(-drawW / 2f, -drawH / 2f, drawW / 2f, drawH / 2f)
                    val radius = layer.cornerRadiusPx * scaleFactor
                    val maskPath = buildOverlayMaskPath(rect, layer.maskShape, radius)
                    val hasSkew = abs(layer.skewX) > 0.005f || abs(layer.skewY) > 0.005f
                    val flipSx = if (layer.flipHorizontal) -1f else 1f
                    val flipSy = if (layer.flipVertical) -1f else 1f
                    val hasFlip = layer.flipHorizontal || layer.flipVertical
                    val featherPx = (layer.maskFeatherPx * scaleFactor).coerceIn(0f, 64f)

                    // Optional blurred silhouette drop shadow beneath masked overlay
                    if (layer.shadowEnabled && Color.alpha(layer.shadowColorHex.toInt()) > 0) {
                        canvas.save()
                        if (hasSkew) {
                            canvas.skew(layer.skewX.coerceIn(-0.6f, 0.6f), layer.skewY.coerceIn(-0.4f, 0.4f))
                        }
                        if (hasFlip) canvas.scale(flipSx, flipSy)
                        canvas.translate(0f, layer.shadowOffsetY * scaleFactor)
                        val blur = (layer.shadowRadiusPx * scaleFactor).coerceAtLeast(1f)
                        val sp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                            style = Paint.Style.FILL
                            color = layer.shadowColorHex.toInt()
                            alpha = ((Color.alpha(layer.shadowColorHex.toInt()) / 255f) * (alphaInt / 255f) * 255f).roundToInt()
                            maskFilter = BlurMaskFilter(blur, BlurMaskFilter.Blur.NORMAL)
                        }
                        canvas.drawPath(maskPath, sp)
                        canvas.restore()
                    }

                    // True PicsArt-style die-cut sticker outline hugging the PNG alpha silhouette
                    if (layer.outlineWidthPx > 0.5f && Color.alpha(layer.outlineColorHex.toInt()) > 0) {
                        canvas.save()
                        if (hasSkew) {
                            canvas.skew(layer.skewX.coerceIn(-0.6f, 0.6f), layer.skewY.coerceIn(-0.4f, 0.4f))
                        }
                        if (hasFlip) canvas.scale(flipSx, flipSy)
                        drawAlphaSilhouetteOutline(
                            canvas = canvas,
                            sourceBmp = bmp,
                            destRect = rect,
                            radiusPx = (layer.outlineWidthPx * scaleFactor).coerceAtLeast(1.5f),
                            outlineColor = layer.outlineColorHex.toInt(),
                            alphaInt = alphaInt,
                            cacheKey = "${layer.id}|${layer.imageUriOrPath}|$cl|$ct|$cr|$cb|${layer.outlineColorHex}|${bmp.width}x${bmp.height}|${layer.blurRadius}|${layer.eraseStrokes.size}|${layer.eraseStrokes.hashCode()}"
                        )
                        canvas.restore()
                    }

                    val hasColorAdj = layer.brightness != 0f || layer.contrast != 1f ||
                        layer.saturation != 1f || layer.warmth != 0f ||
                        layer.filterPreset != ImageFilterPreset.NONE
                    val overlayPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                        alpha = alphaInt
                        if (hasColorAdj) {
                            colorFilter = ShaderColorFilters.fromAdjustments(
                                ImageAdjustments(
                                    brightness = layer.brightness,
                                    contrast = layer.contrast,
                                    saturation = layer.saturation,
                                    warmth = layer.warmth,
                                    filterPreset = layer.filterPreset
                                )
                            )
                        }
                        when (layer.blendMode) {
                            BlendModeOption.NORMAL -> Unit
                            BlendModeOption.MULTIPLY -> xfermode = PorterDuffXfermode(PorterDuff.Mode.MULTIPLY)
                            BlendModeOption.SCREEN -> xfermode = PorterDuffXfermode(PorterDuff.Mode.SCREEN)
                            BlendModeOption.OVERLAY -> xfermode = PorterDuffXfermode(PorterDuff.Mode.OVERLAY)
                            BlendModeOption.DARKEN -> xfermode = PorterDuffXfermode(PorterDuff.Mode.DARKEN)
                            BlendModeOption.LIGHTEN -> xfermode = PorterDuffXfermode(PorterDuff.Mode.LIGHTEN)
                            BlendModeOption.SOFT_LIGHT -> {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                                    blendMode = BlendMode.SOFT_LIGHT
                                } else {
                                    xfermode = PorterDuffXfermode(PorterDuff.Mode.OVERLAY)
                                }
                            }
                        }
                    }

                    canvas.save()
                    if (hasSkew) {
                        canvas.skew(layer.skewX.coerceIn(-0.6f, 0.6f), layer.skewY.coerceIn(-0.4f, 0.4f))
                    }
                    if (hasFlip) canvas.scale(flipSx, flipSy)
                    if (featherPx > 0.5f) {
                        val layerRect = RectF(rect.left - featherPx * 2f, rect.top - featherPx * 2f, rect.right + featherPx * 2f, rect.bottom + featherPx * 2f)
                        val saveBlend = if (layer.blendMode != BlendModeOption.NORMAL) {
                            val bp = Paint().apply {
                                alpha = alphaInt
                                when (layer.blendMode) {
                                    BlendModeOption.MULTIPLY -> xfermode = PorterDuffXfermode(PorterDuff.Mode.MULTIPLY)
                                    BlendModeOption.SCREEN -> xfermode = PorterDuffXfermode(PorterDuff.Mode.SCREEN)
                                    BlendModeOption.OVERLAY -> xfermode = PorterDuffXfermode(PorterDuff.Mode.OVERLAY)
                                    BlendModeOption.DARKEN -> xfermode = PorterDuffXfermode(PorterDuff.Mode.DARKEN)
                                    BlendModeOption.LIGHTEN -> xfermode = PorterDuffXfermode(PorterDuff.Mode.LIGHTEN)
                                    BlendModeOption.SOFT_LIGHT -> {
                                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) blendMode = BlendMode.SOFT_LIGHT
                                        else xfermode = PorterDuffXfermode(PorterDuff.Mode.OVERLAY)
                                    }
                                    BlendModeOption.NORMAL -> Unit
                                }
                            }
                            canvas.saveLayer(layerRect, bp)
                        } else {
                            canvas.saveLayer(layerRect, null)
                        }
                        val imgPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                            alpha = if (layer.blendMode != BlendModeOption.NORMAL) 255 else alphaInt
                            colorFilter = overlayPaint.colorFilter
                        }
                        canvas.drawBitmap(bmp, null, rect, imgPaint)
                        val inset = (featherPx * 0.45f).coerceAtMost(min(drawW, drawH) * 0.25f)
                        val insetRect = RectF(rect.left + inset, rect.top + inset, rect.right - inset, rect.bottom - inset)
                        val featherMaskPath = buildOverlayMaskPath(insetRect, layer.maskShape, (radius - inset).coerceAtLeast(0f))
                        val maskPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                            style = Paint.Style.FILL
                            color = Color.WHITE
                            maskFilter = BlurMaskFilter(featherPx, BlurMaskFilter.Blur.NORMAL)
                            xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN)
                        }
                        canvas.drawPath(featherMaskPath, maskPaint)
                        canvas.restoreToCount(saveBlend)
                    } else {
                        canvas.clipPath(maskPath)
                        canvas.drawBitmap(bmp, null, rect, overlayPaint)
                    }
                    canvas.restore()
                    if (layer.borderWidthPx > 0f && Color.alpha(layer.borderColorHex.toInt()) > 0) {
                        canvas.save()
                        if (hasSkew) {
                            canvas.skew(layer.skewX.coerceIn(-0.6f, 0.6f), layer.skewY.coerceIn(-0.4f, 0.4f))
                        }
                        if (hasFlip) canvas.scale(flipSx, flipSy)
                        val bp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                            style = Paint.Style.STROKE
                            strokeJoin = Paint.Join.ROUND
                            strokeWidth = layer.borderWidthPx * scaleFactor
                            color = layer.borderColorHex.toInt()
                            alpha = alphaInt
                        }
                        canvas.drawPath(maskPath, bp)
                        canvas.restore()
                    }
                    if (bmp !== rawBmp) bmp.recycle()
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
        val safeW = w.coerceAtLeast(1f)
        val safeH = h.coerceAtLeast(1f)
        val resolvedBoxW = if (boxBoundsW > 0f) boxBoundsW else boundsW
        return RenderedLayerBounds(
            widthFraction = (boundsW / safeW).coerceIn(0f, 2f),
            heightFraction = (boundsH / safeH).coerceIn(0f, 2f),
            boxWidthFraction = (resolvedBoxW / safeW).coerceIn(0f, 2f)
        )
    }

    private fun drawTextLayer(
        canvas: Canvas,
        layer: TextLayer,
        canvasW: Float,
        scaleFactor: Float,
        alphaInt: Int,
        customFonts: List<AppFont>
    ): Pair<Float, Float> {
        val rawDisplayText = if (layer.isAllCaps) layer.text.uppercase() else layer.text
        if (rawDisplayText.isBlank()) return 0f to 0f
        val parsed = InlineHighlightParser.parse(rawDisplayText)
        val baseDisplayText = parsed.plainText
        if (baseDisplayText.isBlank()) return 0f to 0f
        val displayText = if (layer.isVertical && abs(layer.curveDeg) < 4f) {
            formatVerticalGraphemes(baseDisplayText)
        } else {
            baseDisplayText
        }

        val typeface = FontCatalog.resolveTypeface(
            context = context,
            fontId = layer.fontId,
            textForFallback = displayText,
            customFonts = customFonts,
            bold = layer.fontWeight >= 600,
            italic = layer.isItalic
        )

        val fontSize = layer.fontSizePx * scaleFactor
        val minTextW = (fontSize * 1.25f).coerceAtMost(canvasW.coerceAtLeast(100f)).roundToInt()
        val maxTextW = (canvasW * layer.maxWidthFraction).roundToInt().coerceAtLeast(maxOf(100, minTextW))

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
                this.isUnderlineText = layer.isUnderline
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
                val sweepAngle = sweepDeg
                path.addArc(oval, startAngle, sweepAngle)
                fillPaint.textAlign = Paint.Align.CENTER

                val vShift = if (sweepDeg > 0f) -arcRadius * (1f - kotlin.math.cos(absSweepRad / 2f)) * 0.5f else arcRadius * (1f - kotlin.math.cos(absSweepRad / 2f)) * 0.5f
                canvas.translate(0f, vShift)

                // Directional 3D Extrude on arc
                if (layer.depth3dPx > 0.5f) {
                    val steps = (layer.depth3dPx * scaleFactor).roundToInt().coerceIn(1, 24)
                    val angleRad = layer.depth3dAngleDeg * PI / 180.0
                    val stepDx = kotlin.math.cos(angleRad).toFloat() * 1.1f
                    val stepDy = kotlin.math.sin(angleRad).toFloat() * 1.1f
                    val dPaint = TextPaint(fillPaint).apply {
                        style = Paint.Style.FILL
                        color = layer.depth3dColorHex.toInt()
                        alpha = alphaInt
                        shader = null
                    }
                    for (s in steps downTo 1) {
                        canvas.save()
                        canvas.translate(s * stepDx, s * stepDy)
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
                            setShadowLayer(
                                layer.shadowRadiusPx * scaleFactor,
                                layer.shadowOffsetX * scaleFactor,
                                layer.shadowOffsetY * scaleFactor,
                                layer.shadowColorHex.toInt()
                            )
                        }
                    }
                    canvas.drawTextOnPath(singleLine, path, 0f, 0f, sPaint)
                }
                applyTextFillShader(fillPaint, layer, textureBmp, -textW / 2f, -fontSize, textW / 2f, fontSize, alphaInt)
                if (layer.strokeWidthPx <= 0.5f && layer.shadowEnabled && layer.depth3dPx <= 0.5f) {
                    fillPaint.setShadowLayer(
                        layer.shadowRadiusPx * scaleFactor,
                        layer.shadowOffsetX * scaleFactor,
                        layer.shadowOffsetY * scaleFactor,
                        layer.shadowColorHex.toInt()
                    )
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

            // Optional background pill (honors LEFT / CENTER / RIGHT alignment accurately)
            val bgColor = layer.backgroundColorHex.toInt()
            if (Color.alpha(bgColor) > 0) {
                val pad = layer.backgroundPaddingPx * scaleFactor
                val bgLeft = when (layer.alignment) {
                    TextAlignMode.LEFT -> ((0 until layout.lineCount).minOfOrNull { layout.getLineLeft(it) } ?: 0f) - pad
                    TextAlignMode.RIGHT -> ((0 until layout.lineCount).minOfOrNull { layout.getLineLeft(it) } ?: (layout.width - contentW)) - pad
                    TextAlignMode.CENTER -> (layout.width - contentW) / 2f - pad
                }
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

            // Directional Pseudo-3D Extrude Depth stack
            if (layer.depth3dPx > 0.5f) {
                val steps = (layer.depth3dPx * scaleFactor).roundToInt().coerceIn(1, 24)
                val angleRad = layer.depth3dAngleDeg * PI / 180.0
                val stepDx = kotlin.math.cos(angleRad).toFloat() * 1.15f
                val stepDy = kotlin.math.sin(angleRad).toFloat() * 1.15f
                val depthPaint = TextPaint(fillPaint).apply {
                    style = Paint.Style.FILL
                    color = layer.depth3dColorHex.toInt()
                    alpha = alphaInt
                    shader = null
                }
                if (layer.shadowEnabled) {
                    depthPaint.setShadowLayer(
                        layer.shadowRadiusPx * scaleFactor,
                        layer.shadowOffsetX * scaleFactor + steps * stepDx * 0.45f,
                        layer.shadowOffsetY * scaleFactor + steps * stepDy * 0.45f,
                        layer.shadowColorHex.toInt()
                    )
                }
                val depthLayout = buildStaticLayout(displayText, depthPaint, maxTextW, textAlign, layer.lineHeightMultiplier)
                for (s in steps downTo 1) {
                    canvas.save()
                    canvas.translate(s * stepDx, s * stepDy)
                    depthLayout.draw(canvas)
                    canvas.restore()
                }
            }

            // Stroke outline (guaranteed minimum stroke width when hollow outline mode is enabled)
            val effectiveStrokePx = if (layer.isHollow) max(layer.strokeWidthPx, 3.0f) else layer.strokeWidthPx
            if (effectiveStrokePx > 0.5f) {
                val strokePaint = TextPaint(fillPaint).apply {
                    style = Paint.Style.STROKE
                    strokeJoin = Paint.Join.ROUND
                    strokeCap = Paint.Cap.ROUND
                    strokeWidth = effectiveStrokePx * scaleFactor
                    color = layer.strokeColorHex.toInt()
                    alpha = alphaInt
                    if (layer.shadowEnabled && layer.depth3dPx <= 0.5f) {
                        setShadowLayer(
                            layer.shadowRadiusPx * scaleFactor,
                            layer.shadowOffsetX * scaleFactor,
                            layer.shadowOffsetY * scaleFactor,
                            layer.shadowColorHex.toInt()
                        )
                    }
                }
                buildStaticLayout(displayText, strokePaint, maxTextW, textAlign, layer.lineHeightMultiplier).draw(canvas)
            }

            if (!layer.isHollow) {
                // Fill (solid, inline two-tone highlight spans, gradient, or photo texture shader)
                applyTextFillShader(fillPaint, layer, textureBmp, 0f, 0f, layout.width.toFloat(), contentH, alphaInt)
                val fillCharSeq = if (!layer.isVertical && parsed.spans.isNotEmpty() && !layer.gradientEnabled && textureBmp == null) {
                    buildFillCharSequence(parsed, layer.highlightColorHex, alphaInt)
                } else {
                    displayText
                }
                if (effectiveStrokePx <= 0.5f && layer.shadowEnabled && layer.depth3dPx <= 0.5f) {
                    fillPaint.setShadowLayer(
                        layer.shadowRadiusPx * scaleFactor,
                        layer.shadowOffsetX * scaleFactor,
                        layer.shadowOffsetY * scaleFactor,
                        layer.shadowColorHex.toInt()
                    )
                }

                if (layer.innerShadowEnabled) {
                    val pad = max(8f, layer.innerShadowRadiusPx * 2f * scaleFactor)
                    val innerSave = canvas.saveLayer(-pad, -pad, layout.width + pad, contentH + pad, null)
                    buildStaticLayout(fillCharSeq, fillPaint, maxTextW, textAlign, layer.lineHeightMultiplier).draw(canvas)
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
                    buildStaticLayout(fillCharSeq, fillPaint, maxTextW, textAlign, layer.lineHeightMultiplier).draw(canvas)
                }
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

    private fun buildFillCharSequence(
        parsed: ParsedHighlightText,
        highlightColorHex: Long,
        alphaInt: Int
    ): CharSequence {
        if (parsed.spans.isEmpty()) return parsed.plainText
        val hColor = highlightColorHex.toInt()
        val finalAlpha = ((Color.alpha(hColor) / 255f) * (alphaInt / 255f) * 255f).roundToInt().coerceIn(0, 255)
        val tinted = (finalAlpha shl 24) or (hColor and 0x00FFFFFF)
        return SpannableString(parsed.plainText).apply {
            parsed.spans.forEach { span ->
                setSpan(
                    ForegroundColorSpan(tinted),
                    span.start,
                    span.end,
                    Spannable.SPAN_EXCLUSIVE_EXCLUSIVE
                )
            }
        }
    }

    private fun buildStaticLayout(
        text: CharSequence,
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

    /** Formats text into intentional vertical columns without splitting Telugu/Hindi combining marks. */
    private fun formatVerticalGraphemes(text: String): String {
        val boundary = java.text.BreakIterator.getCharacterInstance()
        val out = StringBuilder()
        text.split('\n').forEachIndexed { lineIdx, line ->
            if (lineIdx > 0) out.append('\n')
            boundary.setText(line)
            var start = boundary.first()
            var end = boundary.next()
            var first = true
            while (end != java.text.BreakIterator.DONE) {
                val cluster = line.substring(start, end)
                if (!first) out.append('\n')
                out.append(cluster)
                first = false
                start = end
                end = boundary.next()
            }
        }
        return out.toString()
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

    /** Fast bounded 3x3 unsharp-mask sharpen filter for clarity/detail adjustments. */
    private fun applyFastSharpen(src: Bitmap, amount: Float): Bitmap {
        val strength = amount.coerceIn(0f, 1f) * 1.15f
        val maxSide = 1280
        val scale = if (max(src.width, src.height) > maxSide) maxSide.toFloat() / max(src.width, src.height) else 1f
        val work = if (scale < 0.99f) {
            Bitmap.createScaledBitmap(src, max(16, (src.width * scale).roundToInt()), max(16, (src.height * scale).roundToInt()), true)
        } else {
            src
        }
        val w = work.width
        val h = work.height
        val srcPixels = IntArray(w * h)
        work.getPixels(srcPixels, 0, w, 0, 0, w, h)
        val outPixels = srcPixels.copyOf()
        for (y in 1 until h - 1) {
            val row = y * w
            val rowUp = (y - 1) * w
            val rowDn = (y + 1) * w
            for (x in 1 until w - 1) {
                val idx = row + x
                val c = srcPixels[idx]
                val u = srcPixels[rowUp + x]
                val d = srcPixels[rowDn + x]
                val l = srcPixels[idx - 1]
                val r = srcPixels[idx + 1]

                val cr = (c shr 16) and 0xFF
                val cg = (c shr 8) and 0xFF
                val cb = c and 0xFF
                val avgR = (((u shr 16) and 0xFF) + ((d shr 16) and 0xFF) + ((l shr 16) and 0xFF) + ((r shr 16) and 0xFF)) * 0.25f
                val avgG = (((u shr 8) and 0xFF) + ((d shr 8) and 0xFF) + ((l shr 8) and 0xFF) + ((r shr 8) and 0xFF)) * 0.25f
                val avgB = ((u and 0xFF) + (d and 0xFF) + (l and 0xFF) + (r and 0xFF)) * 0.25f

                val nr = (cr + (cr - avgR) * strength).roundToInt().coerceIn(0, 255)
                val ng = (cg + (cg - avgG) * strength).roundToInt().coerceIn(0, 255)
                val nb = (cb + (cb - avgB) * strength).roundToInt().coerceIn(0, 255)
                outPixels[idx] = (c and -0x1000000) or (nr shl 16) or (ng shl 8) or nb
            }
        }
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        out.setPixels(outPixels, 0, w, 0, 0, w, h)
        if (work !== src) work.recycle()
        return out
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
        val hasBlurCensor = layer.strokes.any { it.style == BrushStyle.CENSOR_BLUR }
        val hasSpotHeal = layer.strokes.any { it.style == BrushStyle.SPOT_HEAL }
        val hasEraser = layer.strokes.any { it.style == BrushStyle.ERASER }

        // Read backing pixels once for fast mosaic sampling instead of per-pixel JNI getPixel calls
        val snapW = backingBitmap.width
        val snapH = backingBitmap.height
        val snapshotPixels = if (hasMosaic && snapW > 0 && snapH > 0) {
            IntArray(snapW * snapH).also {
                runCatching { backingBitmap.getPixels(it, 0, snapW, 0, 0, snapW, snapH) }
            }
        } else null
        val blurredBacking = if ((hasBlurCensor || hasSpotHeal) && snapW > 0 && snapH > 0) {
            runCatching { fastDownsampleBlur(backingBitmap, 16f) }.getOrNull()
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
                val strokeAlphaMul = stroke.opacity.coerceIn(0.1f, 1f)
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
                                alpha = (alphaInt * colorAlpha * baseAlpha * strokeAlphaMul).roundToInt().coerceIn(0, 255)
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
                    BrushStyle.NEON_GLOW -> {
                        val colorInt = stroke.colorHex.toInt()
                        val colorAlpha = (Color.alpha(colorInt) / 255f) * strokeAlphaMul
                        val outerAlpha = (alphaInt * colorAlpha * 0.24f).roundToInt().coerceIn(0, 255)
                        val midAlpha = (alphaInt * colorAlpha * 0.52f).roundToInt().coerceIn(0, 255)
                        val coreAlpha = (alphaInt * colorAlpha * 0.96f).roundToInt().coerceIn(0, 255)
                        val passes = listOf(
                            Triple(sw * 2.9f, colorInt, outerAlpha),
                            Triple(sw * 1.7f, colorInt, midAlpha),
                            Triple(max(2f, sw * 0.58f), Color.WHITE, coreAlpha)
                        )
                        val path = if (stroke.points.size > 1) buildSmoothPath(stroke.points, w, h) else null
                        passes.forEach { (widthPx, c, a) ->
                            val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                                strokeCap = Paint.Cap.ROUND
                                strokeJoin = Paint.Join.ROUND
                                strokeWidth = widthPx
                                color = c
                                alpha = a
                            }
                            if (path == null) {
                                val pt = stroke.points.first()
                                p.style = Paint.Style.FILL
                                canvas.drawCircle(pt.x * w, pt.y * h, widthPx / 2f, p)
                            } else {
                                p.style = Paint.Style.STROKE
                                canvas.drawPath(path, p)
                            }
                        }
                    }
                    BrushStyle.LINE, BrushStyle.ARROW, BrushStyle.CIRCLE, BrushStyle.RECTANGLE -> {
                        val colorInt = stroke.colorHex.toInt()
                        val colorAlpha = (Color.alpha(colorInt) / 255f) * strokeAlphaMul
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
                            BrushStyle.RECTANGLE -> {
                                val rect = RectF(min(x1, x2), min(y1, y2), max(x1, x2), max(y1, y2))
                                val r = max(4f, sw * 0.9f)
                                canvas.drawRoundRect(rect, r, r, paint)
                            }
                            BrushStyle.PEN,
                            BrushStyle.HIGHLIGHTER,
                            BrushStyle.NEON_GLOW,
                            BrushStyle.ERASER,
                            BrushStyle.CENSOR_MOSAIC,
                            BrushStyle.CENSOR_BLUR,
                            BrushStyle.CENSOR_REDACT,
                            BrushStyle.SPOT_HEAL -> Unit
                        }
                    }
                    BrushStyle.CENSOR_MOSAIC -> {
                        val cell = max(10f, sw * 0.72f)
                        val blockPaint = Paint().apply { style = Paint.Style.FILL }
                        val visited = HashSet<Long>(stroke.points.size * 9)
                        val effAlpha = (alphaInt * strokeAlphaMul).roundToInt().coerceIn(0, 255)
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
                                    blockPaint.alpha = effAlpha
                                    canvas.drawRect(left, top, left + cell, top + cell, blockPaint)
                                }
                            }
                        }
                    }
                    BrushStyle.CENSOR_BLUR -> {
                        if (blurredBacking != null && !blurredBacking.isRecycled) {
                            val blurLayerId = canvas.saveLayer(0f, 0f, w, h, null)
                            val maskPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                                style = Paint.Style.STROKE
                                strokeCap = Paint.Cap.ROUND
                                strokeJoin = Paint.Join.ROUND
                                strokeWidth = sw * 2.1f
                                color = Color.WHITE
                                alpha = (alphaInt * strokeAlphaMul).roundToInt().coerceIn(0, 255)
                            }
                            if (stroke.points.size == 1) {
                                val pt = stroke.points.first()
                                maskPaint.style = Paint.Style.FILL
                                canvas.drawCircle(pt.x * w, pt.y * h, sw * 1.05f, maskPaint)
                            } else {
                                canvas.drawPath(buildSmoothPath(stroke.points, w, h), maskPaint)
                            }
                            val srcPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                                xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_IN)
                            }
                            canvas.drawBitmap(blurredBacking, null, RectF(0f, 0f, w, h), srcPaint)
                            canvas.restoreToCount(blurLayerId)
                        }
                    }
                    BrushStyle.CENSOR_REDACT -> {
                        val barColor = Color.rgb(12, 14, 20)
                        val barPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                            style = Paint.Style.FILL
                            color = barColor
                            alpha = (alphaInt * strokeAlphaMul).roundToInt().coerceIn(0, 255)
                        }
                        if (stroke.points.size == 1) {
                            val pt = stroke.points.first()
                            val halfW = sw * 1.4f
                            val halfH = sw * 0.72f
                            canvas.drawRoundRect(
                                RectF(pt.x * w - halfW, pt.y * h - halfH, pt.x * w + halfW, pt.y * h + halfH),
                                6f, 6f, barPaint
                            )
                        } else {
                            val p1 = stroke.points.first()
                            val p2 = stroke.points.last()
                            val pad = sw * 0.85f
                            val rect = RectF(
                                min(p1.x, p2.x) * w - pad,
                                min(p1.y, p2.y) * h - pad,
                                max(p1.x, p2.x) * w + pad,
                                max(p1.y, p2.y) * h + pad
                            )
                            canvas.drawRoundRect(rect, 8f, 8f, barPaint)
                        }
                    }
                    BrushStyle.SPOT_HEAL -> {
                        if (blurredBacking != null && !blurredBacking.isRecycled) {
                            val healLayerId = canvas.saveLayer(0f, 0f, w, h, null)
                            val feather = max(6f, sw * 0.45f)
                            val maskPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                                style = Paint.Style.STROKE
                                strokeCap = Paint.Cap.ROUND
                                strokeJoin = Paint.Join.ROUND
                                strokeWidth = sw * 1.9f
                                color = Color.WHITE
                                alpha = (alphaInt * strokeAlphaMul).roundToInt().coerceIn(0, 255)
                                maskFilter = BlurMaskFilter(feather, BlurMaskFilter.Blur.NORMAL)
                            }
                            if (stroke.points.size == 1) {
                                val pt = stroke.points.first()
                                maskPaint.style = Paint.Style.FILL
                                canvas.drawCircle(pt.x * w, pt.y * h, sw * 0.95f, maskPaint)
                            } else {
                                canvas.drawPath(buildSmoothPath(stroke.points, w, h), maskPaint)
                            }
                            // Offset softly from nearby clean texture so logos/dots blend seamlessly
                            val srcShift = sw * 1.15f
                            val srcPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                                xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_IN)
                            }
                            canvas.drawBitmap(blurredBacking, null, RectF(-srcShift, -srcShift, w - srcShift, h - srcShift), srcPaint)
                            canvas.restoreToCount(healLayerId)
                        }
                    }
                }
            }
        } finally {
            if (blurredBacking != null && !blurredBacking.isRecycled) {
                blurredBacking.recycle()
            }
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

    private fun drawAlphaSilhouetteOutline(
        canvas: Canvas,
        sourceBmp: Bitmap,
        destRect: RectF,
        radiusPx: Float,
        outlineColor: Int,
        alphaInt: Int,
        cacheKey: String? = null
    ) {
        var ownsTinted = false
        val tinted = if (cacheKey != null) {
            synchronized(outlineTintCache) {
                outlineTintCache.get(cacheKey)?.takeIf { !it.isRecycled }
            } ?: createTintedSilhouette(sourceBmp, outlineColor).also {
                synchronized(outlineTintCache) { outlineTintCache.put(cacheKey, it) }
            }
        } else {
            ownsTinted = true
            createTintedSilhouette(sourceBmp, outlineColor)
        }
        try {
            val drawPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                alpha = ((Color.alpha(outlineColor) / 255f) * (alphaInt / 255f) * 255f).roundToInt().coerceIn(0, 255)
            }

            // Inner ring fills gaps on thick outlines, outer ring forms smooth die-cut contour
            val steps = if (radiusPx >= 8f) 16 else 12
            val innerR = radiusPx * 0.55f
            if (radiusPx >= 5f) {
                for (i in 0 until 8) {
                    val angle = (i * 2.0 * PI) / 8.0
                    val dx = (kotlin.math.cos(angle) * innerR).toFloat()
                    val dy = (kotlin.math.sin(angle) * innerR).toFloat()
                    canvas.save()
                    canvas.translate(dx, dy)
                    canvas.drawBitmap(tinted, null, destRect, drawPaint)
                    canvas.restore()
                }
            }
            for (i in 0 until steps) {
                val angle = (i * 2.0 * PI) / steps
                val dx = (kotlin.math.cos(angle) * radiusPx).toFloat()
                val dy = (kotlin.math.sin(angle) * radiusPx).toFloat()
                canvas.save()
                canvas.translate(dx, dy)
                canvas.drawBitmap(tinted, null, destRect, drawPaint)
                canvas.restore()
            }
        } finally {
            if (ownsTinted && !tinted.isRecycled) tinted.recycle()
        }
    }

    private fun createTintedSilhouette(sourceBmp: Bitmap, outlineColor: Int): Bitmap {
        val tinted = Bitmap.createBitmap(
            sourceBmp.width.coerceAtLeast(1),
            sourceBmp.height.coerceAtLeast(1),
            Bitmap.Config.ARGB_8888
        )
        val tc = Canvas(tinted)
        val tintPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            colorFilter = android.graphics.PorterDuffColorFilter(outlineColor, PorterDuff.Mode.SRC_IN)
        }
        tc.drawBitmap(sourceBmp, 0f, 0f, tintPaint)
        return tinted
    }

    private fun buildOverlayMaskPath(rect: RectF, shape: OverlayMaskShape, cornerRadius: Float): Path {
        val path = Path()
        val cx = rect.centerX()
        val cy = rect.centerY()
        val rw = rect.width() * 0.5f
        val rh = rect.height() * 0.5f
        val rMin = min(rw, rh)
        when (shape) {
            OverlayMaskShape.ROUNDED_RECT -> {
                path.addRoundRect(rect, cornerRadius, cornerRadius, Path.Direction.CW)
            }
            OverlayMaskShape.CIRCLE -> {
                path.addCircle(cx, cy, rMin, Path.Direction.CW)
            }
            OverlayMaskShape.OVAL -> {
                path.addOval(rect, Path.Direction.CW)
            }
            OverlayMaskShape.DIAMOND -> {
                path.moveTo(cx, rect.top)
                path.lineTo(rect.right, cy)
                path.lineTo(cx, rect.bottom)
                path.lineTo(rect.left, cy)
                path.close()
            }
            OverlayMaskShape.HEXAGON -> {
                for (i in 0..5) {
                    val angle = (i * 60.0 - 30.0) * PI / 180.0
                    val px = cx + (rMin * kotlin.math.cos(angle)).toFloat()
                    val py = cy + (rMin * kotlin.math.sin(angle)).toFloat()
                    if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
                }
                path.close()
            }
            OverlayMaskShape.STAR -> {
                val innerR = rMin * 0.45f
                for (i in 0..9) {
                    val angle = (i * 36.0 - 90.0) * PI / 180.0
                    val rad = if (i % 2 == 0) rMin else innerR
                    val px = cx + (rad * kotlin.math.cos(angle)).toFloat()
                    val py = cy + (rad * kotlin.math.sin(angle)).toFloat()
                    if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
                }
                path.close()
            }
            OverlayMaskShape.HEART -> {
                val w = rMin * 2f
                val h = rMin * 2f
                val top = cy - h * 0.44f
                path.moveTo(cx, top + h * 0.88f)
                path.cubicTo(
                    cx - w * 0.56f, top + h * 0.52f,
                    cx - w * 0.54f, top + h * 0.02f,
                    cx, top + h * 0.28f
                )
                path.cubicTo(
                    cx + w * 0.54f, top + h * 0.02f,
                    cx + w * 0.56f, top + h * 0.52f,
                    cx, top + h * 0.88f
                )
                path.close()
            }
        }
        return path
    }

    private fun applyCreativeColorEffects(src: Bitmap, adj: ImageAdjustments): Bitmap {
        val w = src.width
        val h = src.height
        if (w <= 0 || h <= 0) return src
        val pixels = IntArray(w * h)
        src.getPixels(pixels, 0, w, 0, 0, w, h)

        val useDuotone = adj.duotoneEnabled
        val darkR = Color.red(adj.duotoneDarkHex.toInt())
        val darkG = Color.green(adj.duotoneDarkHex.toInt())
        val darkB = Color.blue(adj.duotoneDarkHex.toInt())
        val lightR = Color.red(adj.duotoneLightHex.toInt())
        val lightG = Color.green(adj.duotoneLightHex.toInt())
        val lightB = Color.blue(adj.duotoneLightHex.toInt())

        val useColorPop = adj.colorPopEnabled
        val targetHue = ((adj.colorPopHueDeg % 360f) + 360f) % 360f
        val tol = adj.colorPopToleranceDeg.coerceIn(10f, 90f)
        val featherBand = 16f
        val hsv = FloatArray(3)

        for (i in pixels.indices) {
            val px = pixels[i]
            val a = Color.alpha(px)
            if (a == 0) continue
            var r = Color.red(px)
            var g = Color.green(px)
            var b = Color.blue(px)

            if (useColorPop) {
                Color.RGBToHSV(r, g, b, hsv)
                val rawDiff = abs(hsv[0] - targetHue)
                val hueDiff = min(rawDiff, 360f - rawDiff)
                val keep = when {
                    hsv[1] < 0.14f -> 0f
                    hueDiff <= tol -> 1f
                    hueDiff >= tol + featherBand -> 0f
                    else -> 1f - ((hueDiff - tol) / featherBand)
                }
                if (keep < 0.99f) {
                    val gray = (0.299f * r + 0.587f * g + 0.114f * b).roundToInt()
                    r = (gray + (r - gray) * keep).roundToInt().coerceIn(0, 255)
                    g = (gray + (g - gray) * keep).roundToInt().coerceIn(0, 255)
                    b = (gray + (b - gray) * keep).roundToInt().coerceIn(0, 255)
                }
            }
            if (useDuotone) {
                val t = ((0.299f * r + 0.587f * g + 0.114f * b) / 255f).coerceIn(0f, 1f)
                r = (darkR + (lightR - darkR) * t).roundToInt().coerceIn(0, 255)
                g = (darkG + (lightG - darkG) * t).roundToInt().coerceIn(0, 255)
                b = (darkB + (lightB - darkB) * t).roundToInt().coerceIn(0, 255)
            }
            pixels[i] = Color.argb(a, r, g, b)
        }
        return Bitmap.createBitmap(pixels, w, h, Bitmap.Config.ARGB_8888)
    }

    private fun drawSafeAreaOverlay(
        canvas: Canvas,
        presetId: String,
        safePreset: SafeAreaPreset,
        w: Float,
        h: Float
    ) {
        if (safePreset == SafeAreaPreset.NONE) return
        val dangerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = Color.argb(66, 255, 86, 120)
        }
        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(230, 255, 255, 255)
            textSize = (min(w, h) * 0.032f).coerceIn(16f, 28f)
            textAlign = Paint.Align.CENTER
            isFakeBoldText = true
        }
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 3f
            color = Color.argb(195, 0, 210, 255)
        }

        when (safePreset) {
            SafeAreaPreset.IG_REEL -> {
                // Top Reel header bar (10%)
                canvas.drawRect(0f, 0f, w, h * 0.10f, dangerPaint)
                canvas.drawText("REEL HEADER", w * 0.5f, h * 0.06f, labelPaint)
                // Bottom caption & audio bar (19%)
                canvas.drawRect(0f, h * 0.81f, w, h, dangerPaint)
                canvas.drawText("CAPTION & AUDIO ZONE", w * 0.45f, h * 0.91f, labelPaint)
                // Right action rail (14%)
                canvas.drawRect(w * 0.86f, h * 0.30f, w, h * 0.81f, dangerPaint)
                canvas.save()
                canvas.rotate(-90f, w * 0.93f, h * 0.56f)
                canvas.drawText("LIKE / SHARE RAIL", w * 0.93f, h * 0.56f, labelPaint)
                canvas.restore()
                canvas.drawRect(w * 0.04f, h * 0.10f, w * 0.86f, h * 0.81f, borderPaint)
            }
            SafeAreaPreset.YOUTUBE -> {
                val canvasPreset = com.example.core.common.CanvasPresets.byId(presetId)
                val mx = w * max(0.04f, canvasPreset.safeSideFraction)
                val my = h * max(0.05f, canvasPreset.safeTopFraction)
                canvas.drawRect(mx, my, w - mx, h - my, borderPaint)
                // Bottom-right duration timestamp pill danger zone
                val tsLeft = w * 0.78f
                val tsTop = h * 0.84f
                val tsRect = RectF(tsLeft, tsTop, w * 0.97f, h * 0.96f)
                canvas.drawRoundRect(tsRect, 12f, 12f, dangerPaint)
                canvas.drawText("TIME", tsRect.centerX(), tsRect.centerY() + labelPaint.textSize * 0.32f, labelPaint)
                // Subtle center horizontal focal line
                val guidePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.argb(95, 0, 210, 255)
                    strokeWidth = 2f
                }
                canvas.drawLine(w * 0.5f, my, w * 0.5f, h - my, guidePaint)
            }
            SafeAreaPreset.WHATSAPP -> {
                // Top profile & status bar (11%)
                canvas.drawRect(0f, 0f, w, h * 0.11f, dangerPaint)
                canvas.drawText("STATUS BAR", w * 0.5f, h * 0.068f, labelPaint)
                // Bottom reply bar (15%)
                canvas.drawRect(0f, h * 0.85f, w, h, dangerPaint)
                canvas.drawText("REPLY BAR", w * 0.5f, h * 0.935f, labelPaint)
                canvas.drawRect(w * 0.05f, h * 0.11f, w * 0.95f, h * 0.85f, borderPaint)
            }
            SafeAreaPreset.NONE -> Unit
        }
    }
}
