package com.example.core.rendering

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import com.example.domain.model.BubbleTailDir
import com.example.domain.model.ShapeKind
import com.example.domain.model.StickerAsset
import com.example.domain.model.StickerRenderStyle
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * Draws crisp vector stickers, speech bubbles, arrows, shapes, and stamp badges
 * directly onto an Android Canvas at any resolution with full alpha transparency.
 */
object StickerArtRenderer {

    fun drawSticker(
        canvas: Canvas,
        sticker: StickerAsset,
        sizePx: Float,
        alpha: Int = 255
    ) {
        val half = sizePx / 2f
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.alpha = alpha }
        val primary = sticker.primaryColorHex.toInt()
        val secondary = sticker.secondaryColorHex.toInt()

        when (sticker.renderStyle) {
            StickerRenderStyle.EMOJI_BADGE -> {
                // Soft glowing circular backing + crisp emoji glyph
                paint.color = Color.argb((alpha * 0.25f).toInt(), Color.red(primary), Color.green(primary), Color.blue(primary))
                canvas.drawCircle(0f, 0f, half * 0.96f, paint)
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = sizePx * 0.04f
                paint.color = Color.argb((alpha * 0.65f).toInt(), Color.red(secondary), Color.green(secondary), Color.blue(secondary))
                canvas.drawCircle(0f, 0f, half * 0.88f, paint)

                val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    textSize = sizePx * 0.64f
                    textAlign = Paint.Align.CENTER
                    this.alpha = alpha
                }
                val fm = textPaint.fontMetrics
                val cy = -(fm.ascent + fm.descent) / 2f
                canvas.drawText(sticker.glyphOrTag, 0f, cy, textPaint)
            }
            StickerRenderStyle.STAMP_BADGE -> {
                val rect = RectF(-half * 1.15f, -half * 0.56f, half * 1.15f, half * 0.56f)
                // Shadow offset
                paint.style = Paint.Style.FILL
                paint.color = Color.argb((alpha * 0.5f).toInt(), 0, 0, 0)
                canvas.drawRoundRect(
                    RectF(rect.left + 6f, rect.top + 8f, rect.right + 6f, rect.bottom + 8f),
                    sizePx * 0.14f, sizePx * 0.14f, paint
                )
                // Main badge
                paint.color = withAlpha(primary, alpha)
                canvas.drawRoundRect(rect, sizePx * 0.14f, sizePx * 0.14f, paint)
                // Crisp outer border
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = sizePx * 0.045f
                paint.color = withAlpha(secondary, alpha)
                canvas.drawRoundRect(rect, sizePx * 0.14f, sizePx * 0.14f, paint)

                val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = withAlpha(secondary, alpha)
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                    textAlign = Paint.Align.CENTER
                    val baseSize = if (sticker.glyphOrTag.length > 5) sizePx * 0.25f else sizePx * 0.34f
                    textSize = baseSize
                }
                val fm = textPaint.fontMetrics
                canvas.drawText(sticker.glyphOrTag, 0f, -(fm.ascent + fm.descent) / 2f, textPaint)
            }
            StickerRenderStyle.SPEECH_BUBBLE -> {
                drawShape(
                    canvas = canvas,
                    kind = ShapeKind.SPEECH_ROUND,
                    width = sizePx * 1.32f,
                    height = sizePx * 0.82f,
                    fillColor = primary,
                    strokeColor = secondary,
                    strokeWidth = sizePx * 0.04f,
                    alpha = alpha,
                    label = sticker.glyphOrTag
                )
            }
            StickerRenderStyle.ARROW -> {
                val deg = when (sticker.glyphOrTag.uppercase()) {
                    "LEFT" -> 180f
                    "UP" -> -90f
                    "DOWN" -> 90f
                    else -> 0f
                }
                canvas.save()
                canvas.rotate(deg)
                drawShape(
                    canvas = canvas,
                    kind = ShapeKind.ARROW_RIGHT,
                    width = sizePx * 1.25f,
                    height = sizePx * 0.64f,
                    fillColor = primary,
                    strokeColor = secondary,
                    strokeWidth = sizePx * 0.04f,
                    alpha = alpha
                )
                canvas.restore()
            }
            StickerRenderStyle.SHAPE -> {
                when (sticker.glyphOrTag.uppercase()) {
                    "RING" -> {
                        paint.style = Paint.Style.STROKE
                        paint.strokeWidth = sizePx * 0.09f
                        paint.color = withAlpha(primary, alpha)
                        canvas.drawCircle(0f, 0f, half * 0.82f, paint)
                    }
                    "STAR" -> drawShape(canvas, ShapeKind.STAR, sizePx, sizePx, primary, secondary, sizePx * 0.035f, alpha)
                    "DIAMOND" -> {
                        val path = Path().apply {
                            moveTo(0f, -half * 0.9f)
                            lineTo(half * 0.9f, 0f)
                            lineTo(0f, half * 0.9f)
                            lineTo(-half * 0.9f, 0f)
                            close()
                        }
                        paint.style = Paint.Style.FILL
                        paint.color = withAlpha(primary, alpha)
                        canvas.drawPath(path, paint)
                        paint.style = Paint.Style.STROKE
                        paint.strokeWidth = sizePx * 0.04f
                        paint.color = withAlpha(secondary, alpha)
                        canvas.drawPath(path, paint)
                    }
                    "HEX" -> drawPolygon(canvas, 6, half * 0.88f, primary, secondary, sizePx * 0.04f, alpha)
                    "PILL" -> drawShape(canvas, ShapeKind.ROUNDED_RECT, sizePx * 1.25f, sizePx * 0.54f, primary, secondary, sizePx * 0.04f, alpha)
                    else -> drawShape(canvas, ShapeKind.ROUNDED_RECT, sizePx, sizePx * 0.72f, primary, secondary, sizePx * 0.05f, alpha)
                }
            }
            StickerRenderStyle.DECORATIVE -> {
                val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    textSize = sizePx * 0.74f
                    textAlign = Paint.Align.CENTER
                    this.alpha = alpha
                }
                val fm = textPaint.fontMetrics
                canvas.drawText(sticker.glyphOrTag, 0f, -(fm.ascent + fm.descent) / 2f, textPaint)
            }
        }
    }

    fun drawShape(
        canvas: Canvas,
        kind: ShapeKind,
        width: Float,
        height: Float,
        fillColor: Int,
        strokeColor: Int,
        strokeWidth: Float,
        alpha: Int = 255,
        label: String = "",
        tailDir: BubbleTailDir = BubbleTailDir.BOTTOM_LEFT,
        labelTypeface: Typeface? = null,
        labelColorOverride: Int? = null
    ) {
        val hw = width / 2f
        val hh = height / 2f
        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = withAlpha(fillColor, alpha)
        }
        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            this.strokeWidth = strokeWidth
            strokeJoin = Paint.Join.ROUND
            strokeCap = Paint.Cap.ROUND
            color = withAlpha(strokeColor, alpha)
        }
        val rect = RectF(-hw, -hh, hw, hh)
        when (kind) {
            ShapeKind.RECTANGLE -> {
                canvas.drawRect(rect, fillPaint)
                if (strokeWidth > 0f) canvas.drawRect(rect, strokePaint)
            }
            ShapeKind.ROUNDED_RECT -> {
                val r = min(width, height) * 0.14f
                canvas.drawRoundRect(rect, r, r, fillPaint)
                if (strokeWidth > 0f) canvas.drawRoundRect(rect, r, r, strokePaint)
            }
            ShapeKind.CIRCLE -> {
                canvas.drawOval(rect, fillPaint)
                if (strokeWidth > 0f) canvas.drawOval(rect, strokePaint)
            }
            ShapeKind.STAR -> {
                val path = createStarPath(points = 5, outerR = min(hw, hh), innerR = min(hw, hh) * 0.48f)
                canvas.drawPath(path, fillPaint)
                if (strokeWidth > 0f) canvas.drawPath(path, strokePaint)
            }
            ShapeKind.BADGE -> {
                val path = createStarPath(points = 12, outerR = min(hw, hh), innerR = min(hw, hh) * 0.72f)
                canvas.drawPath(path, fillPaint)
                if (strokeWidth > 0f) canvas.drawPath(path, strokePaint)
            }
            ShapeKind.ARROW_RIGHT -> {
                val path = Path().apply {
                    moveTo(-hw, -hh * 0.36f)
                    lineTo(hw * 0.18f, -hh * 0.36f)
                    lineTo(hw * 0.18f, -hh)
                    lineTo(hw, 0f)
                    lineTo(hw * 0.18f, hh)
                    lineTo(hw * 0.18f, hh * 0.36f)
                    lineTo(-hw, hh * 0.36f)
                    close()
                }
                canvas.drawPath(path, fillPaint)
                if (strokeWidth > 0f) canvas.drawPath(path, strokePaint)
            }
            ShapeKind.SPEECH_ROUND -> {
                val body = if (tailDir == BubbleTailDir.TOP_LEFT) {
                    RectF(-hw, -hh * 0.72f, hw, hh)
                } else {
                    RectF(-hw, -hh, hw, hh * 0.72f)
                }
                val r = min(width, height) * 0.28f
                val path = Path().apply {
                    addRoundRect(body, r, r, Path.Direction.CW)
                    when (tailDir) {
                        BubbleTailDir.BOTTOM_LEFT -> {
                            moveTo(-hw * 0.22f, hh * 0.68f)
                            lineTo(-hw * 0.46f, hh * 1.06f)
                            lineTo(hw * 0.08f, hh * 0.68f)
                        }
                        BubbleTailDir.BOTTOM_CENTER -> {
                            moveTo(-hw * 0.14f, hh * 0.68f)
                            lineTo(0f, hh * 1.08f)
                            lineTo(hw * 0.14f, hh * 0.68f)
                        }
                        BubbleTailDir.BOTTOM_RIGHT -> {
                            moveTo(-hw * 0.08f, hh * 0.68f)
                            lineTo(hw * 0.46f, hh * 1.06f)
                            lineTo(hw * 0.22f, hh * 0.68f)
                        }
                        BubbleTailDir.TOP_LEFT -> {
                            moveTo(-hw * 0.22f, -hh * 0.68f)
                            lineTo(-hw * 0.46f, -hh * 1.06f)
                            lineTo(hw * 0.08f, -hh * 0.68f)
                        }
                    }
                    close()
                }
                val seamlessOpaque = Color.alpha(fillColor) >= 245 && strokeWidth > 0f
                if (seamlessOpaque) {
                    val outerStroke = Paint(strokePaint).apply { this.strokeWidth = strokeWidth * 2f }
                    canvas.drawPath(path, outerStroke)
                    canvas.drawPath(path, fillPaint)
                } else {
                    canvas.drawPath(path, fillPaint)
                    if (strokeWidth > 0f) canvas.drawPath(path, strokePaint)
                }
            }
            ShapeKind.SPEECH_THOUGHT -> {
                val body = if (tailDir == BubbleTailDir.TOP_LEFT) {
                    RectF(-hw, -hh * 0.72f, hw, hh)
                } else {
                    RectF(-hw, -hh, hw, hh * 0.72f)
                }
                val (cx1, cy1, cx2, cy2) = when (tailDir) {
                    BubbleTailDir.BOTTOM_LEFT -> floatArrayOf(-hw * 0.32f, hh * 0.85f, -hw * 0.46f, hh * 1.10f)
                    BubbleTailDir.BOTTOM_CENTER -> floatArrayOf(0f, hh * 0.86f, 0f, hh * 1.12f)
                    BubbleTailDir.BOTTOM_RIGHT -> floatArrayOf(hw * 0.32f, hh * 0.85f, hw * 0.46f, hh * 1.10f)
                    BubbleTailDir.TOP_LEFT -> floatArrayOf(-hw * 0.32f, -hh * 0.85f, -hw * 0.46f, -hh * 1.10f)
                }
                val r1 = min(hw, hh) * 0.18f
                val r2 = min(hw, hh) * 0.10f
                val seamlessOpaque = Color.alpha(fillColor) >= 245 && strokeWidth > 0f
                if (seamlessOpaque) {
                    val outerStroke = Paint(strokePaint).apply { this.strokeWidth = strokeWidth * 2f }
                    canvas.drawOval(body, outerStroke)
                    canvas.drawCircle(cx1, cy1, r1, outerStroke)
                    canvas.drawCircle(cx2, cy2, r2, outerStroke)
                    canvas.drawOval(body, fillPaint)
                    canvas.drawCircle(cx1, cy1, r1, fillPaint)
                    canvas.drawCircle(cx2, cy2, r2, fillPaint)
                } else {
                    canvas.drawOval(body, fillPaint)
                    if (strokeWidth > 0f) canvas.drawOval(body, strokePaint)
                    canvas.drawCircle(cx1, cy1, r1, fillPaint)
                    if (strokeWidth > 0f) canvas.drawCircle(cx1, cy1, r1, strokePaint)
                    canvas.drawCircle(cx2, cy2, r2, fillPaint)
                    if (strokeWidth > 0f) canvas.drawCircle(cx2, cy2, r2, strokePaint)
                }
            }
            ShapeKind.SPEECH_SHOUT -> {
                val path = createStarPath(points = 10, outerR = min(hw, hh) * 1.05f, innerR = min(hw, hh) * 0.62f, scaleX = hw / min(hw, hh), scaleY = hh / min(hw, hh))
                canvas.drawPath(path, fillPaint)
                if (strokeWidth > 0f) canvas.drawPath(path, strokePaint)
            }
        }
        if (label.isNotBlank()) {
            val availW = (width * if (kind == ShapeKind.ARROW_RIGHT) 0.58f else 0.78f).toInt().coerceAtLeast(32)
            val resolvedLabelColor = labelColorOverride ?: if (strokeWidth <= 0.5f || (strokeColor and 0x00FFFFFF) == (fillColor and 0x00FFFFFF)) {
                val luminance = (0.299 * Color.red(fillColor) + 0.587 * Color.green(fillColor) + 0.114 * Color.blue(fillColor)) / 255.0
                if (luminance > 0.58) Color.rgb(17, 21, 32) else Color.WHITE
            } else {
                strokeColor
            }
            val lp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = withAlpha(resolvedLabelColor, alpha)
                typeface = labelTypeface ?: Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                textSize = when {
                    label.length > 26 -> min(height * 0.22f, width * 0.12f)
                    label.length > 12 -> min(height * 0.27f, width * 0.15f)
                    else -> min(height * 0.34f, width * 0.20f)
                }.coerceAtLeast(10f)
            }
            val layout = StaticLayout.Builder.obtain(label, 0, label.length, lp, availW)
                .setAlignment(Layout.Alignment.ALIGN_CENTER)
                .setIncludePad(false)
                .build()
            val xOffset = if (kind == ShapeKind.ARROW_RIGHT) -hw * 0.16f else 0f
            val yOffset = when {
                kind == ShapeKind.SPEECH_ROUND || kind == ShapeKind.SPEECH_THOUGHT ->
                    if (tailDir == BubbleTailDir.TOP_LEFT) hh * 0.14f else -hh * 0.14f
                else -> 0f
            }
            canvas.save()
            canvas.translate(xOffset - layout.width / 2f, yOffset - layout.height / 2f)
            layout.draw(canvas)
            canvas.restore()
        }
    }

    private fun drawPolygon(
        canvas: Canvas,
        sides: Int,
        radius: Float,
        fillColor: Int,
        strokeColor: Int,
        strokeWidth: Float,
        alpha: Int
    ) {
        val path = Path()
        for (i in 0 until sides) {
            val angle = (2.0 * PI * i / sides) - PI / 2.0
            val px = (cos(angle) * radius).toFloat()
            val py = (sin(angle) * radius).toFloat()
            if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
        }
        path.close()
        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = withAlpha(fillColor, alpha)
        }
        val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            this.strokeWidth = strokeWidth
            color = withAlpha(strokeColor, alpha)
        }
        canvas.drawPath(path, fill)
        canvas.drawPath(path, stroke)
    }

    private fun createStarPath(
        points: Int,
        outerR: Float,
        innerR: Float,
        scaleX: Float = 1f,
        scaleY: Float = 1f
    ): Path {
        val path = Path()
        val total = points * 2
        for (i in 0 until total) {
            val r = if (i % 2 == 0) outerR else innerR
            val angle = (PI * i / points) - PI / 2.0
            val px = (cos(angle) * r * scaleX).toFloat()
            val py = (sin(angle) * r * scaleY).toFloat()
            if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
        }
        path.close()
        return path
    }

    private fun withAlpha(color: Int, outerAlpha: Int): Int {
        val combined = ((Color.alpha(color) / 255f) * (outerAlpha / 255f) * 255f).toInt().coerceIn(0, 255)
        return Color.argb(combined, Color.red(color), Color.green(color), Color.blue(color))
    }
}
