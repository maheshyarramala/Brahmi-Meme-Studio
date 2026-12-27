package com.example.core.typography

import com.example.core.common.newId
import com.example.domain.model.TextAlignMode
import com.example.domain.model.TextLayer
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

data class TextStylePreset(
    val id: String = newId("tstyle"),
    val name: String,
    val isBuiltIn: Boolean = false,
    val fontId: String = "noto_sans_telugu",
    val fontSizePx: Float = 68f,
    val textColorHex: Long = 0xFFFFFFFFL,
    val strokeColorHex: Long = 0xFF000000L,
    val strokeWidthPx: Float = 8f,
    val backgroundColorHex: Long = 0x00000000L,
    val gradientEnabled: Boolean = false,
    val gradientEndColorHex: Long = 0xFFFFD43BL,
    val shadowEnabled: Boolean = true,
    val isAllCaps: Boolean = false,
    val isItalic: Boolean = false,
    val depth3dPx: Float = 0f,
    val depth3dColorHex: Long = 0xFF141824L,
    val curveDeg: Float = 0f,
    val reflectionEnabled: Boolean = false,
    val reflectionOpacity: Float = 0.35f,
    val innerShadowEnabled: Boolean = false,
    val innerShadowRadiusPx: Float = 4f,
    val skewX: Float = 0f,
    val skewY: Float = 0f,
    val alignment: TextAlignMode = TextAlignMode.CENTER
) {
    fun applyTo(layer: TextLayer): TextLayer = layer.copy(
        fontId = fontId,
        fontSizePx = fontSizePx,
        textColorHex = textColorHex,
        strokeColorHex = strokeColorHex,
        strokeWidthPx = strokeWidthPx,
        backgroundColorHex = backgroundColorHex,
        gradientEnabled = gradientEnabled,
        gradientEndColorHex = gradientEndColorHex,
        shadowEnabled = shadowEnabled,
        isAllCaps = isAllCaps,
        isItalic = isItalic,
        depth3dPx = depth3dPx,
        depth3dColorHex = depth3dColorHex,
        curveDeg = curveDeg,
        reflectionEnabled = reflectionEnabled,
        reflectionOpacity = reflectionOpacity,
        innerShadowEnabled = innerShadowEnabled,
        innerShadowRadiusPx = innerShadowRadiusPx,
        skewX = skewX,
        skewY = skewY,
        alignment = alignment
    )

    companion object {
        fun fromLayer(name: String, layer: TextLayer): TextStylePreset = TextStylePreset(
            id = newId("tstyle"),
            name = name.trim().ifBlank { "My Style" }.take(20),
            isBuiltIn = false,
            fontId = layer.fontId,
            fontSizePx = layer.fontSizePx,
            textColorHex = layer.textColorHex,
            strokeColorHex = layer.strokeColorHex,
            strokeWidthPx = layer.strokeWidthPx,
            backgroundColorHex = layer.backgroundColorHex,
            gradientEnabled = layer.gradientEnabled,
            gradientEndColorHex = layer.gradientEndColorHex,
            shadowEnabled = layer.shadowEnabled,
            isAllCaps = layer.isAllCaps,
            isItalic = layer.isItalic,
            depth3dPx = layer.depth3dPx,
            depth3dColorHex = layer.depth3dColorHex,
            curveDeg = layer.curveDeg,
            reflectionEnabled = layer.reflectionEnabled,
            reflectionOpacity = layer.reflectionOpacity,
            innerShadowEnabled = layer.innerShadowEnabled,
            innerShadowRadiusPx = layer.innerShadowRadiusPx,
            skewX = layer.skewX,
            skewY = layer.skewY,
            alignment = layer.alignment
        )
    }
}

/**
 * Pure JSON storage for reusable TextLayer style presets (files/text_style_presets.json).
 */
object TextStylePresetStore {
    const val DEFAULT_FILE_NAME = "text_style_presets.json"

    fun presetFile(filesDir: File): File = File(filesDir, DEFAULT_FILE_NAME)

    val builtInPresets: List<TextStylePreset> = listOf(
        TextStylePreset(
            id = "bi_classic_impact",
            name = "Classic Meme",
            isBuiltIn = true,
            fontId = "anton",
            fontSizePx = 74f,
            textColorHex = 0xFFFFFFFFL,
            strokeColorHex = 0xFF000000L,
            strokeWidthPx = 10f,
            isAllCaps = true,
            shadowEnabled = true
        ),
        TextStylePreset(
            id = "bi_mass_gold",
            name = "Mass 3D Gold",
            isBuiltIn = true,
            fontId = "noto_sans_telugu",
            fontSizePx = 72f,
            textColorHex = 0xFFFFE066L,
            gradientEnabled = true,
            gradientEndColorHex = 0xFFFF6B35L,
            strokeColorHex = 0xFF000000L,
            strokeWidthPx = 8f,
            depth3dPx = 10f,
            depth3dColorHex = 0xFF3A1200L,
            shadowEnabled = true
        ),
        TextStylePreset(
            id = "bi_neon_cyan",
            name = "Neon Badge",
            isBuiltIn = true,
            fontId = "bebas_neue",
            fontSizePx = 68f,
            textColorHex = 0xFF00D2FFL,
            strokeColorHex = 0xFF0A0F1CL,
            strokeWidthPx = 6f,
            backgroundColorHex = 0xCC0D1426L,
            innerShadowEnabled = true,
            innerShadowRadiusPx = 5f
        ),
        TextStylePreset(
            id = "bi_reel_punch",
            name = "Subtitle Box",
            isBuiltIn = true,
            fontId = "noto_sans_devanagari",
            fontSizePx = 58f,
            textColorHex = 0xFFFFD43BL,
            strokeColorHex = 0xFF000000L,
            strokeWidthPx = 3f,
            backgroundColorHex = 0xD90A0D16L,
            shadowEnabled = false
        )
    )

    fun loadUserPresets(file: File): List<TextStylePreset> {
        if (!file.exists()) return emptyList()
        return runCatching {
            val arr = JSONArray(file.readText())
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val align = o.optString("alignment").let { n ->
                        TextAlignMode.entries.firstOrNull { it.name == n } ?: TextAlignMode.CENTER
                    }
                    add(
                        TextStylePreset(
                            id = o.optString("id").ifBlank { newId("tstyle") },
                            name = o.optString("name", "Style ${i + 1}"),
                            isBuiltIn = false,
                            fontId = o.optString("fontId", "noto_sans_telugu"),
                            fontSizePx = o.optDouble("fontSizePx", 68.0).toFloat(),
                            textColorHex = o.optLong("textColorHex", 0xFFFFFFFFL),
                            strokeColorHex = o.optLong("strokeColorHex", 0xFF000000L),
                            strokeWidthPx = o.optDouble("strokeWidthPx", 8.0).toFloat(),
                            backgroundColorHex = o.optLong("backgroundColorHex", 0x00000000L),
                            gradientEnabled = o.optBoolean("gradientEnabled", false),
                            gradientEndColorHex = o.optLong("gradientEndColorHex", 0xFFFFD43BL),
                            shadowEnabled = o.optBoolean("shadowEnabled", true),
                            isAllCaps = o.optBoolean("isAllCaps", false),
                            isItalic = o.optBoolean("isItalic", false),
                            depth3dPx = o.optDouble("depth3dPx", 0.0).toFloat(),
                            depth3dColorHex = o.optLong("depth3dColorHex", 0xFF141824L),
                            curveDeg = o.optDouble("curveDeg", 0.0).toFloat(),
                            reflectionEnabled = o.optBoolean("reflectionEnabled", false),
                            reflectionOpacity = o.optDouble("reflectionOpacity", 0.35).toFloat(),
                            innerShadowEnabled = o.optBoolean("innerShadowEnabled", false),
                            innerShadowRadiusPx = o.optDouble("innerShadowRadiusPx", 4.0).toFloat(),
                            skewX = o.optDouble("skewX", 0.0).toFloat(),
                            skewY = o.optDouble("skewY", 0.0).toFloat(),
                            alignment = align
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    fun saveUserPresets(file: File, presets: List<TextStylePreset>) {
        runCatching {
            file.parentFile?.mkdirs()
            val arr = JSONArray()
            presets.filterNot { it.isBuiltIn }.forEach { p ->
                arr.put(JSONObject().apply {
                    put("id", p.id)
                    put("name", p.name)
                    put("fontId", p.fontId)
                    put("fontSizePx", p.fontSizePx.toDouble())
                    put("textColorHex", p.textColorHex)
                    put("strokeColorHex", p.strokeColorHex)
                    put("strokeWidthPx", p.strokeWidthPx.toDouble())
                    put("backgroundColorHex", p.backgroundColorHex)
                    put("gradientEnabled", p.gradientEnabled)
                    put("gradientEndColorHex", p.gradientEndColorHex)
                    put("shadowEnabled", p.shadowEnabled)
                    put("isAllCaps", p.isAllCaps)
                    put("isItalic", p.isItalic)
                    put("depth3dPx", p.depth3dPx.toDouble())
                    put("depth3dColorHex", p.depth3dColorHex)
                    put("curveDeg", p.curveDeg.toDouble())
                    put("reflectionEnabled", p.reflectionEnabled)
                    put("reflectionOpacity", p.reflectionOpacity.toDouble())
                    put("innerShadowEnabled", p.innerShadowEnabled)
                    put("innerShadowRadiusPx", p.innerShadowRadiusPx.toDouble())
                    put("skewX", p.skewX.toDouble())
                    put("skewY", p.skewY.toDouble())
                    put("alignment", p.alignment.name)
                })
            }
            file.writeText(arr.toString())
        }
    }
}
