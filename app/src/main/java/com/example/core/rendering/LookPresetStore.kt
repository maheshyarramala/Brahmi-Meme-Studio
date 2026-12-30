package com.example.core.rendering

import android.graphics.Bitmap
import android.graphics.Color
import com.example.core.common.newId
import com.example.domain.model.GradientScrimMode
import com.example.domain.model.ImageAdjustments
import com.example.domain.model.ImageFilterPreset
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import kotlin.math.max
import kotlin.math.min

/**
 * Reusable custom look preset (filter + tonal + creative color recipe).
 * Crop/transform/straighten are intentionally excluded so applying a look keeps framing intact.
 */
data class LookPreset(
    val id: String = newId("look"),
    val name: String,
    val filterPreset: ImageFilterPreset = ImageFilterPreset.NONE,
    val filterStrength: Float = 1f,
    val brightness: Float = 0f,
    val contrast: Float = 1f,
    val saturation: Float = 1f,
    val warmth: Float = 0f,
    val tint: Float = 0f,
    val highlights: Float = 0f,
    val shadows: Float = 0f,
    val sharpen: Float = 0f,
    val fade: Float = 0f,
    val vignette: Float = 0f,
    val grain: Float = 0f,
    val blurRadius: Float = 0f,
    val scrimMode: GradientScrimMode = GradientScrimMode.NONE,
    val scrimIntensity: Float = 0.65f,
    val scrimColorHex: Long = 0xFF000000L,
    val duotoneEnabled: Boolean = false,
    val duotoneDarkHex: Long = 0xFF1A0933L,
    val duotoneLightHex: Long = 0xFFFFD43BL,
    val colorPopEnabled: Boolean = false,
    val colorPopHueDeg: Float = 0f,
    val colorPopToleranceDeg: Float = 32f
) {
    fun applyTo(base: ImageAdjustments): ImageAdjustments = base.copy(
        filterPreset = filterPreset,
        filterStrength = filterStrength,
        brightness = brightness,
        contrast = contrast,
        saturation = saturation,
        warmth = warmth,
        tint = tint,
        highlights = highlights,
        shadows = shadows,
        sharpen = sharpen,
        fade = fade,
        vignette = vignette,
        grain = grain,
        blurRadius = blurRadius,
        scrimMode = scrimMode,
        scrimIntensity = scrimIntensity,
        scrimColorHex = scrimColorHex,
        duotoneEnabled = duotoneEnabled,
        duotoneDarkHex = duotoneDarkHex,
        duotoneLightHex = duotoneLightHex,
        colorPopEnabled = colorPopEnabled,
        colorPopHueDeg = colorPopHueDeg,
        colorPopToleranceDeg = colorPopToleranceDeg
    )

    companion object {
        fun fromAdjustments(name: String, adj: ImageAdjustments): LookPreset = LookPreset(
            id = newId("look"),
            name = name.trim().ifBlank { "My Look" }.take(20),
            filterPreset = adj.filterPreset,
            filterStrength = adj.filterStrength,
            brightness = adj.brightness,
            contrast = adj.contrast,
            saturation = adj.saturation,
            warmth = adj.warmth,
            tint = adj.tint,
            highlights = adj.highlights,
            shadows = adj.shadows,
            sharpen = adj.sharpen,
            fade = adj.fade,
            vignette = adj.vignette,
            grain = adj.grain,
            blurRadius = adj.blurRadius,
            scrimMode = adj.scrimMode,
            scrimIntensity = adj.scrimIntensity,
            scrimColorHex = adj.scrimColorHex,
            duotoneEnabled = adj.duotoneEnabled,
            duotoneDarkHex = adj.duotoneDarkHex,
            duotoneLightHex = adj.duotoneLightHex,
            colorPopEnabled = adj.colorPopEnabled,
            colorPopHueDeg = adj.colorPopHueDeg,
            colorPopToleranceDeg = adj.colorPopToleranceDeg
        )
    }
}

/**
 * Local JSON storage for custom "My Looks" adjustment recipes (files/look_presets.json).
 */
object LookPresetStore {
    const val DEFAULT_FILE_NAME = "look_presets.json"

    fun presetFile(filesDir: File): File = File(filesDir, DEFAULT_FILE_NAME)

    fun loadUserPresets(file: File): List<LookPreset> {
        if (!file.exists()) return emptyList()
        return runCatching {
            val arr = JSONArray(file.readText())
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val filterPreset = o.optString("filterPreset").let { name ->
                        ImageFilterPreset.entries.firstOrNull { it.name == name } ?: ImageFilterPreset.NONE
                    }
                    val scrimMode = o.optString("scrimMode").let { name ->
                        GradientScrimMode.entries.firstOrNull { it.name == name } ?: GradientScrimMode.NONE
                    }
                    add(
                        LookPreset(
                            id = o.optString("id").ifBlank { newId("look") },
                            name = o.optString("name", "Look ${i + 1}"),
                            filterPreset = filterPreset,
                            filterStrength = o.optDouble("filterStrength", 1.0).toFloat().coerceIn(0f, 1f),
                            brightness = o.optDouble("brightness", 0.0).toFloat().coerceIn(-1f, 1f),
                            contrast = o.optDouble("contrast", 1.0).toFloat().coerceIn(0.3f, 2.2f),
                            saturation = o.optDouble("saturation", 1.0).toFloat().coerceIn(0f, 2.2f),
                            warmth = o.optDouble("warmth", 0.0).toFloat().coerceIn(-1f, 1f),
                            tint = o.optDouble("tint", 0.0).toFloat().coerceIn(-1f, 1f),
                            highlights = o.optDouble("highlights", 0.0).toFloat().coerceIn(-1f, 1f),
                            shadows = o.optDouble("shadows", 0.0).toFloat().coerceIn(-1f, 1f),
                            sharpen = o.optDouble("sharpen", 0.0).toFloat().coerceIn(0f, 1f),
                            fade = o.optDouble("fade", 0.0).toFloat().coerceIn(0f, 1f),
                            vignette = o.optDouble("vignette", 0.0).toFloat().coerceIn(0f, 1f),
                            grain = o.optDouble("grain", 0.0).toFloat().coerceIn(0f, 1f),
                            blurRadius = o.optDouble("blurRadius", 0.0).toFloat().coerceIn(0f, 25f),
                            scrimMode = scrimMode,
                            scrimIntensity = o.optDouble("scrimIntensity", 0.65).toFloat().coerceIn(0.1f, 1f),
                            scrimColorHex = o.optLong("scrimColorHex", 0xFF000000L),
                            duotoneEnabled = o.optBoolean("duotoneEnabled", false),
                            duotoneDarkHex = o.optLong("duotoneDarkHex", 0xFF1A0933L),
                            duotoneLightHex = o.optLong("duotoneLightHex", 0xFFFFD43BL),
                            colorPopEnabled = o.optBoolean("colorPopEnabled", false),
                            colorPopHueDeg = o.optDouble("colorPopHueDeg", 0.0).toFloat().coerceIn(0f, 360f),
                            colorPopToleranceDeg = o.optDouble("colorPopToleranceDeg", 32.0).toFloat().coerceIn(10f, 90f)
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    fun saveUserPresets(file: File, presets: List<LookPreset>) {
        runCatching {
            file.parentFile?.mkdirs()
            val arr = JSONArray()
            presets.forEach { p ->
                arr.put(JSONObject().apply {
                    put("id", p.id)
                    put("name", p.name)
                    put("filterPreset", p.filterPreset.name)
                    put("filterStrength", p.filterStrength.toDouble())
                    put("brightness", p.brightness.toDouble())
                    put("contrast", p.contrast.toDouble())
                    put("saturation", p.saturation.toDouble())
                    put("warmth", p.warmth.toDouble())
                    put("tint", p.tint.toDouble())
                    put("highlights", p.highlights.toDouble())
                    put("shadows", p.shadows.toDouble())
                    put("sharpen", p.sharpen.toDouble())
                    put("fade", p.fade.toDouble())
                    put("vignette", p.vignette.toDouble())
                    put("grain", p.grain.toDouble())
                    put("blurRadius", p.blurRadius.toDouble())
                    put("scrimMode", p.scrimMode.name)
                    put("scrimIntensity", p.scrimIntensity.toDouble())
                    put("scrimColorHex", p.scrimColorHex)
                    put("duotoneEnabled", p.duotoneEnabled)
                    put("duotoneDarkHex", p.duotoneDarkHex)
                    put("duotoneLightHex", p.duotoneLightHex)
                    put("colorPopEnabled", p.colorPopEnabled)
                    put("colorPopHueDeg", p.colorPopHueDeg.toDouble())
                    put("colorPopToleranceDeg", p.colorPopToleranceDeg.toDouble())
                })
            }
            file.writeText(arr.toString())
        }
    }
}

/**
 * Offline pixel-analysis Auto Enhance engine that examines luminance quantiles
 * and mean saturation on a downsampled thumbnail to compute balanced adjustments.
 */
object AutoEnhanceEngine {
    fun analyze(bitmap: Bitmap, current: ImageAdjustments): ImageAdjustments {
        val sampleSize = 96
        val thumb = if (bitmap.width > sampleSize || bitmap.height > sampleSize) {
            val scale = min(sampleSize.toFloat() / bitmap.width.coerceAtLeast(1), sampleSize.toFloat() / bitmap.height.coerceAtLeast(1))
            val tw = max(1, (bitmap.width * scale).toInt())
            val th = max(1, (bitmap.height * scale).toInt())
            Bitmap.createScaledBitmap(bitmap, tw, th, true)
        } else bitmap

        val count = thumb.width * thumb.height
        val pixels = IntArray(count)
        thumb.getPixels(pixels, 0, thumb.width, 0, 0, thumb.width, thumb.height)
        if (thumb !== bitmap) thumb.recycle()

        val hist = IntArray(256)
        var satSum = 0.0
        var lumSum = 0.0
        var validCount = 0
        val hsv = FloatArray(3)
        for (px in pixels) {
            if (Color.alpha(px) < 40) continue
            val r = Color.red(px)
            val g = Color.green(px)
            val b = Color.blue(px)
            val lum = (0.299 * r + 0.587 * g + 0.114 * b).toInt().coerceIn(0, 255)
            hist[lum]++
            lumSum += lum / 255.0
            Color.RGBToHSV(r, g, b, hsv)
            satSum += hsv[1]
            validCount++
        }
        if (validCount == 0) return current

        val p5 = percentile(hist, validCount, 0.05) / 255f
        val p95 = percentile(hist, validCount, 0.95) / 255f
        val meanLum = (lumSum / validCount).toFloat()
        val meanSat = (satSum / validCount).toFloat()

        // Lift dark images gently; tame blown-out ones mildly
        val brightness = ((0.50f - meanLum) * 0.42f).coerceIn(-0.18f, 0.24f)
        // Expand narrow dynamic range (low p95 - p5)
        val range = (p95 - p5).coerceAtLeast(0.22f)
        val contrast = (0.86f / range).coerceIn(1.04f, 1.38f)
        // Recover shadows if bottom percentile is very crushed
        val shadows = if (p5 < 0.08f) ((0.12f - p5) * 2.1f).coerceIn(0f, 0.34f) else 0f
        // Pull back harsh highlights if top percentile is clipped
        val highlights = if (p95 > 0.92f) -((p95 - 0.88f) * 1.8f).coerceIn(0f, 0.28f) else 0f
        // Boost washed-out images without oversaturating already vivid memes
        val saturation = when {
            meanSat < 0.22f -> 1.26f
            meanSat < 0.38f -> 1.16f
            meanSat > 0.62f -> 0.96f
            else -> 1.08f
        }

        return current.copy(
            brightness = brightness,
            contrast = contrast,
            saturation = saturation,
            shadows = shadows,
            highlights = highlights,
            sharpen = 0.22f,
            filterPreset = ImageFilterPreset.NONE,
            filterStrength = 1f,
            duotoneEnabled = false,
            colorPopEnabled = false
        )
    }

    private fun percentile(hist: IntArray, total: Int, fraction: Double): Int {
        val target = (total * fraction).toInt()
        var acc = 0
        for (i in hist.indices) {
            acc += hist[i]
            if (acc >= target) return i
        }
        return 255
    }
}
