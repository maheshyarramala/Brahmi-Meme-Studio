package com.example.core.rendering

import android.graphics.Bitmap
import android.graphics.Color
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Offline Clone Stamp brush engine.
 * Samples pixels from a user-selected source anchor `(sourceXNorm, sourceYNorm)` and paints
 * them along normalized stroke points with configurable radius, hardness (soft feathering),
 * opacity, and dab spacing. Samples from an immutable snapshot of the source bitmap so
 * dragging across previously painted pixels never causes recursive smearing within a stroke.
 */
object CloneStampEngine {

    data class CloneParams(
        val sourceXNorm: Float,
        val sourceYNorm: Float,
        val radiusFraction: Float = 0.06f,   // relative to min(width, height)
        val hardness: Float = 0.5f,          // 0f (very soft) .. 1f (crisp edge)
        val opacity: Float = 0.9f,           // 0.05f .. 1f
        val spacingFraction: Float = 0.25f   // dab spacing relative to radius
    )

    /**
     * Applies one clone stroke to [base] and returns a new ARGB_8888 bitmap.
     * Never mutates [base]. Returns a copy unchanged if fewer than 1 stroke point.
     */
    fun applyCloneStroke(
        base: Bitmap,
        strokePointsNorm: List<Pair<Float, Float>>,
        params: CloneParams
    ): Bitmap {
        val w = base.width
        val h = base.height
        val result = base.copy(Bitmap.Config.ARGB_8888, true)
        if (strokePointsNorm.isEmpty() || w <= 0 || h <= 0) return result

        val sourceSnapshot = base.copy(Bitmap.Config.ARGB_8888, false)
        try {
            val srcPixels = IntArray(w * h)
            val dstPixels = IntArray(w * h)
            sourceSnapshot.getPixels(srcPixels, 0, w, 0, 0, w, h)
            result.getPixels(dstPixels, 0, w, 0, 0, w, h)

            val radiusPx = (params.radiusFraction.coerceIn(0.01f, 0.28f) * min(w, h)).coerceAtLeast(2f)
            val radiusCeil = ceil(radiusPx).toInt()
            val hardness = params.hardness.coerceIn(0f, 1f)
            val brushOpacity = params.opacity.coerceIn(0.05f, 1f)
            val spacingPx = (params.spacingFraction.coerceIn(0.10f, 1.0f) * radiusPx).coerceAtLeast(1.5f)

            val firstDstX = strokePointsNorm.first().first.coerceIn(0f, 1f) * w
            val firstDstY = strokePointsNorm.first().second.coerceIn(0f, 1f) * h
            val anchorSrcX = params.sourceXNorm.coerceIn(0f, 1f) * w
            val anchorSrcY = params.sourceYNorm.coerceIn(0f, 1f) * h
            val offsetX = anchorSrcX - firstDstX
            val offsetY = anchorSrcY - firstDstY

            // Interpolate dab positions along the polyline using spacingPx
            val dabs = mutableListOf<Pair<Float, Float>>()
            dabs.add(firstDstX to firstDstY)
            for (i in 1 until strokePointsNorm.size) {
                val prevX = strokePointsNorm[i - 1].first.coerceIn(0f, 1f) * w
                val prevY = strokePointsNorm[i - 1].second.coerceIn(0f, 1f) * h
                val curX = strokePointsNorm[i].first.coerceIn(0f, 1f) * w
                val curY = strokePointsNorm[i].second.coerceIn(0f, 1f) * h
                val dist = hypot(curX - prevX, curY - prevY)
                if (dist < 0.5f) continue
                val steps = max(1, floor(dist / spacingPx).toInt())
                for (s in 1..steps) {
                    val t = s.toFloat() / steps
                    dabs.add((prevX + (curX - prevX) * t) to (prevY + (curY - prevY) * t))
                }
            }

            // Track maximum dab alpha applied per pixel so overlapping dabs blend smoothly without harsh buildup
            val dabMask = FloatArray(w * h)
            val innerFrac = (hardness * 0.92f).coerceIn(0f, 0.96f)
            val featherSpan = (1f - innerFrac).coerceAtLeast(0.04f)

            for ((cx, cy) in dabs) {
                val x0 = max(0, cx.toInt() - radiusCeil)
                val x1 = min(w - 1, cx.toInt() + radiusCeil)
                val y0 = max(0, cy.toInt() - radiusCeil)
                val y1 = min(h - 1, cy.toInt() + radiusCeil)
                for (py in y0..y1) {
                    val dy = py - cy
                    for (px in x0..x1) {
                        val dx = px - cx
                        val normDist = hypot(dx, dy) / radiusPx
                        if (normDist >= 1f) continue
                        val edgeFalloff = if (normDist <= innerFrac) {
                            1f
                        } else {
                            val t = ((normDist - innerFrac) / featherSpan).coerceIn(0f, 1f)
                            // Smoothstep feather
                            1f - t * t * (3f - 2f * t)
                        }
                        val weight = edgeFalloff * brushOpacity
                        val idx = py * w + px
                        if (weight > dabMask[idx]) dabMask[idx] = weight
                    }
                }
            }

            // Composite sampled pixels onto dstPixels using dabMask
            val dstStartX = 0
            val dstStartY = 0
            for (py in dstStartY until h) {
                val sy = (py + offsetY).roundToInt().coerceIn(0, h - 1)
                val rowOff = py * w
                val srcRowOff = sy * w
                for (px in dstStartX until w) {
                    val alpha = dabMask[rowOff + px]
                    if (alpha <= 0.001f) continue
                    val sx = (px + offsetX).roundToInt().coerceIn(0, w - 1)
                    val sPx = srcPixels[srcRowOff + sx]
                    val sA = Color.alpha(sPx) / 255f
                    if (sA <= 0.001f) continue

                    val dPx = dstPixels[rowOff + px]
                    val dA = Color.alpha(dPx) / 255f
                    val effA = (alpha * sA).coerceIn(0f, 1f)
                    val outA = effA + dA * (1f - effA)
                    if (outA <= 0.001f) continue

                    val outR = ((Color.red(sPx) * effA + Color.red(dPx) * dA * (1f - effA)) / outA).roundToInt().coerceIn(0, 255)
                    val outG = ((Color.green(sPx) * effA + Color.green(dPx) * dA * (1f - effA)) / outA).roundToInt().coerceIn(0, 255)
                    val outB = ((Color.blue(sPx) * effA + Color.blue(dPx) * dA * (1f - effA)) / outA).roundToInt().coerceIn(0, 255)
                    dstPixels[rowOff + px] = Color.argb((outA * 255f).roundToInt().coerceIn(0, 255), outR, outG, outB)
                }
            }

            result.setPixels(dstPixels, 0, w, 0, 0, w, h)
        } finally {
            sourceSnapshot.recycle()
        }
        return result
    }
}
