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
        preset: ImageFilterPreset = ImageFilterPreset.NONE
    ): ColorMatrix {
        val result = ColorMatrix()

        // 1. Saturation
        val satMatrix = ColorMatrix().apply { setSaturation(saturation.coerceIn(0f, 3f)) }
        result.postConcat(satMatrix)

        // 2. Contrast + Brightness
        val c = contrast.coerceIn(0.2f, 3f)
        val b = brightness.coerceIn(-1f, 1f) * 255f
        val translate = (-0.5f * c + 0.5f) * 255f + b
        val bcMatrix = ColorMatrix(
            floatArrayOf(
                c, 0f, 0f, 0f, translate,
                0f, c, 0f, 0f, translate,
                0f, 0f, c, 0f, translate,
                0f, 0f, 0f, 1f, 0f
            )
        )
        result.postConcat(bcMatrix)

        // 3. Preset tint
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
        }
        if (presetMatrix != null) {
            result.postConcat(presetMatrix)
        }
        return result
    }

    fun fromAdjustments(adj: ImageAdjustments): ColorMatrixColorFilter =
        ColorMatrixColorFilter(
            buildMatrix(adj.brightness, adj.contrast, adj.saturation, adj.filterPreset)
        )
}
