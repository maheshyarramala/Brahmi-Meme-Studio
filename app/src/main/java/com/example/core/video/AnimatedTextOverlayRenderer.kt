package com.example.core.video

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.RectF
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.BitmapOverlay
import com.example.core.typography.FontCatalog
import com.example.domain.model.AppFont
import com.example.domain.model.TextOverlayClip
import kotlin.math.roundToInt

/**
 * Frame-accurate Media3 BitmapOverlay for animated captions, subtitles, and keyframes.
 *
 * Uses the EXACT SAME KeyframeEngine interpolation and CaptionAnimationPreset curves
 * as VideoEditorScreen preview, guaranteeing frame-level parity between preview and MP4 export.
 * Reuses a single ARGB_8888 Bitmap buffer to avoid per-frame GC allocation churn.
 */
@UnstableApi
class AnimatedTextOverlayRenderer(
    private val context: Context,
    private val width: Int,
    private val height: Int,
    private val textClips: List<TextOverlayClip>,
    private val customFonts: List<AppFont>,
    private val targetFps: Int = 30
) : BitmapOverlay() {

    private val frameBitmap: Bitmap = Bitmap.createBitmap(
        width.coerceIn(64, 3840),
        height.coerceIn(64, 3840),
        Bitmap.Config.ARGB_8888
    )
    private val frameCanvas = Canvas(frameBitmap)
    private val scaleFactor = width / 1080f
    private var lastRenderedKey: String = ""

    override fun getBitmap(presentationTimeUs: Long): Bitmap {
        val timeMs = (presentationTimeUs / 1000L).coerceAtLeast(0L)
        val active = textClips.filter { timeMs >= it.timelineStartMs && timeMs <= it.timelineEndMs }

        // Avoid redundant redraws when no text is visible and buffer is already clear
        if (active.isEmpty()) {
            if (lastRenderedKey != "EMPTY") {
                frameCanvas.drawColor(Color.TRANSPARENT, PorterDuff.Mode.CLEAR)
                lastRenderedKey = "EMPTY"
            }
            return frameBitmap
        }

        // Quantize to export fps bucket so identical timestamps reuse the rasterized frame without downgrading 60fps exports
        val bucketMs = (1000L / targetFps.coerceIn(15, 60)).coerceAtLeast(16L)
        val frameBucket = timeMs / bucketMs
        val key = "${frameBucket}_${active.joinToString(",") { it.id }}"
        if (key == lastRenderedKey) return frameBitmap
        lastRenderedKey = key

        frameCanvas.drawColor(Color.TRANSPARENT, PorterDuff.Mode.CLEAR)

        active.forEach { tc ->
            if (tc.text.isBlank()) return@forEach
            val offsetMs = (timeMs - tc.timelineStartMs).coerceAtLeast(0L)
            val anim = KeyframeEngine.evaluateCaptionPreset(tc.animationPreset, offsetMs, tc.durationMs)
            val kf = KeyframeEngine.interpolate(
                keyframes = tc.keyframes,
                timeOffsetMs = offsetMs,
                fallbackX = tc.x,
                fallbackY = tc.y,
                fallbackScale = tc.scale,
                fallbackRotation = tc.rotationDeg,
                fallbackOpacity = tc.opacity
            )

            val shownText = KeyframeEngine.resolveAnimatedText(tc.text, anim)

            val finalAlpha = (kf.opacity * anim.opacity).coerceIn(0f, 1f)
            if (finalAlpha <= 0.01f) return@forEach

            val finalScale = (kf.scale * anim.scale).coerceIn(0.1f, 5f)
            val finalRotation = kf.rotationDeg + anim.rotationDeg
            val cx = (kf.x + anim.translateXFraction) * width
            val cy = (kf.y + anim.translateYFraction) * height

            drawCaption(tc, shownText, cx, cy, finalScale, finalRotation, finalAlpha)
        }
        return frameBitmap
    }

    private fun drawCaption(
        tc: TextOverlayClip,
        text: String,
        cx: Float,
        cy: Float,
        scale: Float,
        rotationDeg: Float,
        alpha: Float
    ) {
        val alphaInt = (alpha * 255f).roundToInt().coerceIn(0, 255)
        val typeface = FontCatalog.resolveTypeface(context, tc.fontId, text, customFonts, bold = true)
        val fillPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            this.typeface = typeface
            textSize = tc.fontSizeSp * 2.2f * scaleFactor
            color = tc.textColorHex.toInt()
            this.alpha = alphaInt
            if (tc.shadowEnabled && tc.strokeWidthPx <= 0.5f) {
                setShadowLayer(8f * scaleFactor, 0f, 4f * scaleFactor, Color.argb(alphaInt, 0, 0, 0))
            }
        }
        val maxW = (width * 0.88f).toInt().coerceAtLeast(100)
        val layout = StaticLayout.Builder.obtain(text, 0, text.length, fillPaint, maxW)
            .setAlignment(Layout.Alignment.ALIGN_CENTER)
            .setIncludePad(true)
            .build()

        frameCanvas.save()
        frameCanvas.translate(cx, cy)
        frameCanvas.rotate(rotationDeg)
        frameCanvas.scale(scale, scale)
        frameCanvas.translate(-layout.width / 2f, -layout.height / 2f)

        val bg = tc.backgroundColorHex.toInt()
        if (Color.alpha(bg) > 0) {
            val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = bg
                this.alpha = ((Color.alpha(bg) / 255f) * alpha * 255f).roundToInt()
            }
            val pad = 18f * scaleFactor
            frameCanvas.drawRoundRect(
                RectF(-pad, -pad * 0.6f, layout.width + pad, layout.height + pad * 0.6f),
                16f * scaleFactor, 16f * scaleFactor, bgPaint
            )
        }

        if (tc.strokeWidthPx > 0.5f) {
            val strokePaint = TextPaint(fillPaint).apply {
                style = Paint.Style.STROKE
                strokeJoin = Paint.Join.ROUND
                strokeCap = Paint.Cap.ROUND
                strokeWidth = tc.strokeWidthPx * 1.4f * scaleFactor
                color = tc.strokeColorHex.toInt()
                this.alpha = alphaInt
                if (tc.shadowEnabled) {
                    setShadowLayer(8f * scaleFactor, 0f, 4f * scaleFactor, Color.argb(alphaInt, 0, 0, 0))
                }
            }
            StaticLayout.Builder.obtain(text, 0, text.length, strokePaint, maxW)
                .setAlignment(Layout.Alignment.ALIGN_CENTER)
                .setIncludePad(true)
                .build()
                .draw(frameCanvas)
        }
        layout.draw(frameCanvas)
        frameCanvas.restore()
    }

    override fun release() {
        super.release()
        if (!frameBitmap.isRecycled) frameBitmap.recycle()
    }
}
