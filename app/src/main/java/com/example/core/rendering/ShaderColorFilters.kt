package com.example.core.rendering

import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import com.example.domain.model.ImageAdjustments
import com.example.domain.model.ImageFilterPreset

/**
 * Builds Android ColorMatrixColorFilter instances for non-destructive
 * brightness, contrast, saturation, and preset meme/photo filters.
 */
object ShaderColorFilters {

    fun buildMatrix(
        brightness: Float = 0f,     // -1..1
        contrast: Float = 1f,       // 0.3..2.2
        saturation: Float = 1f,     // 0..2.2
        preset: ImageFilterPreset = ImageFilterPreset.NONE,
        warmth: Float = 0f,         // -1..1 (cool..warm)
        filterStrength: Float = 1f, // 0..1
        tint: Float = 0f,           // -1..1 (green..magenta)
        highlights: Float = 0f,     // -1..1
        shadows: Float = 0f,        // -1..1
        fade: Float = 0f            // 0..1 (matte black lift)
    ): ColorMatrix {
        val result = ColorMatrix()

        // 1. Saturation
        val satMatrix = ColorMatrix().apply { setSaturation(saturation.coerceIn(0f, 3f)) }
        result.postConcat(satMatrix)

        // 2. Contrast + Brightness + Highlights / Shadows tonal balance
        val hl = highlights.coerceIn(-1f, 1f)
        val sh = shadows.coerceIn(-1f, 1f)
        val toneContrast = (contrast + hl * 0.18f - sh * 0.14f).coerceIn(0.2f, 3f)
        val toneBright = (brightness + sh * 0.16f + hl * 0.10f).coerceIn(-1f, 1f) * 255f
        val shadowLift = if (sh > 0f) sh * 22f else sh * 10f
        val translate = (-0.5f * toneContrast + 0.5f) * 255f + toneBright + shadowLift
        val bcMatrix = ColorMatrix(
            floatArrayOf(
                toneContrast, 0f, 0f, 0f, translate,
                0f, toneContrast, 0f, 0f, translate,
                0f, 0f, toneContrast, 0f, translate,
                0f, 0f, 0f, 1f, 0f
            )
        )
        result.postConcat(bcMatrix)

        // 2b. Warmth / Temperature shift (-1 cool blue .. +1 warm amber)
        val w = warmth.coerceIn(-1f, 1f)
        if (kotlin.math.abs(w) > 0.005f) {
            val rScale = (1f + w * 0.16f).coerceIn(0.75f, 1.3f)
            val gScale = (1f + w * 0.04f).coerceIn(0.85f, 1.15f)
            val bScale = (1f - w * 0.18f).coerceIn(0.72f, 1.3f)
            val rOff = w * 18f
            val bOff = -w * 18f
            result.postConcat(
                ColorMatrix(
                    floatArrayOf(
                        rScale, 0f, 0f, 0f, rOff,
                        0f, gScale, 0f, 0f, 0f,
                        0f, 0f, bScale, 0f, bOff,
                        0f, 0f, 0f, 1f, 0f
                    )
                )
            )
        }

        // 2c. Tint shift (-1 green .. +1 magenta)
        val t = tint.coerceIn(-1f, 1f)
        if (kotlin.math.abs(t) > 0.005f) {
            val rScale = (1f + t * 0.09f).coerceIn(0.82f, 1.2f)
            val gScale = (1f - t * 0.16f).coerceIn(0.76f, 1.24f)
            val bScale = (1f + t * 0.09f).coerceIn(0.82f, 1.2f)
            result.postConcat(
                ColorMatrix(
                    floatArrayOf(
                        rScale, 0f, 0f, 0f, t * 9f,
                        0f, gScale, 0f, 0f, -t * 14f,
                        0f, 0f, bScale, 0f, t * 9f,
                        0f, 0f, 0f, 1f, 0f
                    )
                )
            )
        }

        // 3. Preset tint blended by filterStrength (0..1)
        val presetMatrix = when (preset) {
            ImageFilterPreset.NONE -> null
            ImageFilterPreset.GRAYSCALE -> ColorMatrix().apply { setSaturation(0f) }
            ImageFilterPreset.WARM -> ColorMatrix(
                floatArrayOf(
                    1.12f, 0f, 0f, 0f, 14f,
                    0f, 1.02f, 0f, 0f, 6f,
                    0f, 0f, 0.88f, 0f, -10f,
                    0f, 0f, 0f, 1f, 0f
                )
            )
            ImageFilterPreset.COOL -> ColorMatrix(
                floatArrayOf(
                    0.90f, 0f, 0f, 0f, -8f,
                    0f, 1.00f, 0f, 0f, 4f,
                    0f, 0f, 1.16f, 0f, 16f,
                    0f, 0f, 0f, 1f, 0f
                )
            )
            ImageFilterPreset.DRAMATIC -> ColorMatrix(
                floatArrayOf(
                    1.32f, 0f, 0f, 0f, -24f,
                    0f, 1.28f, 0f, 0f, -24f,
                    0f, 0f, 1.28f, 0f, -18f,
                    0f, 0f, 0f, 1f, 0f
                )
            )
            ImageFilterPreset.VINTAGE -> ColorMatrix(
                floatArrayOf(
                    0.85f, 0.35f, 0.12f, 0f, 10f,
                    0.22f, 0.82f, 0.10f, 0f, 8f,
                    0.12f, 0.24f, 0.62f, 0f, 4f,
                    0f, 0f, 0f, 1f, 0f
                )
            )
            ImageFilterPreset.VIVID -> ColorMatrix().apply { setSaturation(1.65f) }
            ImageFilterPreset.NOIR -> {
                val m = ColorMatrix().apply { setSaturation(0f) }
                m.postConcat(
                    ColorMatrix(
                        floatArrayOf(
                            1.45f, 0f, 0f, 0f, -45f,
                            0f, 1.45f, 0f, 0f, -45f,
                            0f, 0f, 1.45f, 0f, -45f,
                            0f, 0f, 0f, 1f, 0f
                        )
                    )
                )
                m
            }
            ImageFilterPreset.DEEP_FRIED -> {
                val m = ColorMatrix().apply { setSaturation(2.15f) }
                m.postConcat(
                    ColorMatrix(
                        floatArrayOf(
                            1.85f, 0f, 0f, 0f, -36f,
                            0f, 1.45f, 0f, 0f, -30f,
                            0f, 0f, 0.85f, 0f, -20f,
                            0f, 0f, 0f, 1f, 0f
                        )
                    )
                )
                m
            }
            ImageFilterPreset.RED_RAGE -> ColorMatrix(
                floatArrayOf(
                    1.75f, 0.20f, 0.10f, 0f, 22f,
                    0.05f, 0.52f, 0.05f, 0f, -18f,
                    0.05f, 0.05f, 0.48f, 0f, -24f,
                    0f, 0f, 0f, 1f, 0f
                )
            )
            ImageFilterPreset.TEAL_ORANGE -> ColorMatrix(
                floatArrayOf(
                    1.22f, 0.08f, -0.10f, 0f, 10f,
                    0.0f, 1.04f, 0.06f, 0f, 0f,
                    -0.14f, 0.10f, 1.24f, 0f, 14f,
                    0f, 0f, 0f, 1f, 0f
                )
            )
            ImageFilterPreset.SEPIA_GOLD -> ColorMatrix(
                floatArrayOf(
                    0.42f, 0.78f, 0.22f, 0f, 8f,
                    0.35f, 0.68f, 0.18f, 0f, 4f,
                    0.22f, 0.48f, 0.14f, 0f, -8f,
                    0f, 0f, 0f, 1f, 0f
                )
            )
            ImageFilterPreset.INVERT -> ColorMatrix(
                floatArrayOf(
                    -1f, 0f, 0f, 0f, 255f,
                    0f, -1f, 0f, 0f, 255f,
                    0f, 0f, -1f, 0f, 255f,
                    0f, 0f, 0f, 1f, 0f
                )
            )
        }
        val strength = filterStrength.coerceIn(0f, 1f)
        if (presetMatrix != null && strength > 0.005f) {
            if (strength >= 0.995f) {
                result.postConcat(presetMatrix)
            } else {
                val identity = floatArrayOf(
                    1f, 0f, 0f, 0f, 0f,
                    0f, 1f, 0f, 0f, 0f,
                    0f, 0f, 1f, 0f, 0f,
                    0f, 0f, 0f, 1f, 0f
                )
                val target = presetMatrix.array
                val blended = FloatArray(20) { i ->
                    identity[i] + (target[i] - identity[i]) * strength
                }
                result.postConcat(ColorMatrix(blended))
            }
        }

        // 4. Matte Fade lift (compress blacks smoothly upward for filmic look)
        val f = fade.coerceIn(0f, 1f)
        if (f > 0.005f) {
            val fScale = 1f - f * 0.22f
            val fLift = f * 38f
            result.postConcat(
                ColorMatrix(
                    floatArrayOf(
                        fScale, 0f, 0f, 0f, fLift,
                        0f, fScale, 0f, 0f, fLift,
                        0f, 0f, fScale, 0f, fLift,
                        0f, 0f, 0f, 1f, 0f
                    )
                )
            )
        }
        return result
    }

    fun fromAdjustments(adj: ImageAdjustments): ColorMatrixColorFilter =
        ColorMatrixColorFilter(
            buildMatrix(
                brightness = adj.brightness,
                contrast = adj.contrast,
                saturation = adj.saturation,
                preset = adj.filterPreset,
                warmth = adj.warmth,
                filterStrength = adj.filterStrength,
                tint = adj.tint,
                highlights = adj.highlights,
                shadows = adj.shadows,
                fade = adj.fade
            )
        )
}
