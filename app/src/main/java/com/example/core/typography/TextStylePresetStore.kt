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
    val highlightColorHex: Long = 0xFFFFE02AL,
    val strokeColorHex: Long = 0xFF000000L,
    val strokeWidthPx: Float = 8f,
    val backgroundColorHex: Long = 0x00000000L,
    val gradientEnabled: Boolean = false,
    val gradientEndColorHex: Long = 0xFFFFD43BL,
    val shadowEnabled: Boolean = true,
    val shadowColorHex: Long = 0xAA000000L,
    val shadowRadiusPx: Float = 8f,
    val shadowOffsetX: Float = 0f,
    val shadowOffsetY: Float = 4f,
    val isAllCaps: Boolean = false,
    val isItalic: Boolean = false,
    val depth3dPx: Float = 0f,
    val depth3dColorHex: Long = 0xFF141824L,
    val depth3dAngleDeg: Float = 53f,
    val curveDeg: Float = 0f,
    val reflectionEnabled: Boolean = false,
    val reflectionOpacity: Float = 0.35f,
    val innerShadowEnabled: Boolean = false,
    val innerShadowRadiusPx: Float = 4f,
    val skewX: Float = 0f,
    val skewY: Float = 0f,
    val alignment: TextAlignMode = TextAlignMode.CENTER,
    val isUnderline: Boolean = false,
    val isHollow: Boolean = false,
    val isVertical: Boolean = false
) {
    fun applyTo(layer: TextLayer): TextLayer = layer.copy(
        fontId = fontId,
        fontSizePx = fontSizePx,
        textColorHex = textColorHex,
        highlightColorHex = highlightColorHex,
        strokeColorHex = strokeColorHex,
        strokeWidthPx = strokeWidthPx,
        backgroundColorHex = backgroundColorHex,
        gradientEnabled = gradientEnabled,
        gradientEndColorHex = gradientEndColorHex,
        shadowEnabled = shadowEnabled,
        shadowColorHex = shadowColorHex,
        shadowRadiusPx = shadowRadiusPx,
        shadowOffsetX = shadowOffsetX,
        shadowOffsetY = shadowOffsetY,
        isAllCaps = isAllCaps,
        isItalic = isItalic,
        depth3dPx = depth3dPx,
        depth3dColorHex = depth3dColorHex,
        depth3dAngleDeg = depth3dAngleDeg,
        curveDeg = curveDeg,
        reflectionEnabled = reflectionEnabled,
        reflectionOpacity = reflectionOpacity,
        innerShadowEnabled = innerShadowEnabled,
        innerShadowRadiusPx = innerShadowRadiusPx,
        skewX = skewX,
        skewY = skewY,
        alignment = alignment,
        isUnderline = isUnderline,
        isHollow = isHollow,
        isVertical = isVertical
    )

    companion object {
        fun fromLayer(name: String, layer: TextLayer): TextStylePreset = TextStylePreset(
            id = newId("tstyle"),
            name = name.trim().ifBlank { "My Style" }.take(20),
            isBuiltIn = false,
            fontId = layer.fontId,
            fontSizePx = layer.fontSizePx,
            textColorHex = layer.textColorHex,
            highlightColorHex = layer.highlightColorHex,
            strokeColorHex = layer.strokeColorHex,
            strokeWidthPx = layer.strokeWidthPx,
            backgroundColorHex = layer.backgroundColorHex,
            gradientEnabled = layer.gradientEnabled,
            gradientEndColorHex = layer.gradientEndColorHex,
            shadowEnabled = layer.shadowEnabled,
            shadowColorHex = layer.shadowColorHex,
            shadowRadiusPx = layer.shadowRadiusPx,
            shadowOffsetX = layer.shadowOffsetX,
            shadowOffsetY = layer.shadowOffsetY,
            isAllCaps = layer.isAllCaps,
            isItalic = layer.isItalic,
            depth3dPx = layer.depth3dPx,
            depth3dColorHex = layer.depth3dColorHex,
            depth3dAngleDeg = layer.depth3dAngleDeg,
            curveDeg = layer.curveDeg,
            reflectionEnabled = layer.reflectionEnabled,
            reflectionOpacity = layer.reflectionOpacity,
            innerShadowEnabled = layer.innerShadowEnabled,
            innerShadowRadiusPx = layer.innerShadowRadiusPx,
            skewX = layer.skewX,
            skewY = layer.skewY,
            alignment = layer.alignment,
            isUnderline = layer.isUnderline,
            isHollow = layer.isHollow,
            isVertical = layer.isVertical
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
            id = "bi_creator_glow",
            name = "Soft Glow White",
            isBuiltIn = true,
            fontId = "plus_jakarta_sans",
            fontSizePx = 56f,
            textColorHex = 0xFFFFFFFFL,
            highlightColorHex = 0xFFFFE02AL,
            strokeColorHex = 0xFF000000L,
            strokeWidthPx = 3f,
            shadowEnabled = true,
            shadowColorHex = 0xFF000000L,
            shadowRadiusPx = 24f,
            shadowOffsetX = 0f,
            shadowOffsetY = 0f
        ),
        TextStylePreset(
            id = "bi_creator_yellow",
            name = "Telugu Glow Gold",
            isBuiltIn = true,
            fontId = "noto_sans_telugu",
            fontSizePx = 48f,
            textColorHex = 0xFFFFE02AL,
            highlightColorHex = 0xFFFFFFFFL,
            strokeColorHex = 0xFF000000L,
            strokeWidthPx = 3f,
            shadowEnabled = true,
            shadowColorHex = 0xFF000000L,
            shadowRadiusPx = 24f,
            shadowOffsetX = 0f,
            shadowOffsetY = 0f
        ),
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
        ),
        TextStylePreset(
            id = "bi_fx_neon",
            name = "Neon",
            isBuiltIn = true,
            fontId = "bebas_neue",
            fontSizePx = 76f,
            textColorHex = 0xFFE6FFFFL,
            strokeColorHex = 0xFF00E5FFL,
            strokeWidthPx = 4f,
            shadowEnabled = true,
            shadowColorHex = 0xFF00E5FFL,
            shadowRadiusPx = 28f,
            shadowOffsetX = 0f,
            shadowOffsetY = 0f
        ),
        TextStylePreset(
            id = "bi_fx_metallic",
            name = "Metallic",
            isBuiltIn = true,
            fontId = "oswald",
            fontSizePx = 74f,
            textColorHex = 0xFFF2F6FAL,
            gradientEnabled = true,
            gradientEndColorHex = 0xFF606F85L,
            strokeColorHex = 0xFF1F2937L,
            strokeWidthPx = 5f,
            innerShadowEnabled = true,
            innerShadowRadiusPx = 4f,
            depth3dPx = 5f,
            depth3dColorHex = 0xFF2B3445L,
            shadowEnabled = true
        ),
        TextStylePreset(
            id = "bi_fx_gold",
            name = "Gold",
            isBuiltIn = true,
            fontId = "playfair_display",
            fontSizePx = 72f,
            textColorHex = 0xFFFFF1A8L,
            gradientEnabled = true,
            gradientEndColorHex = 0xFFD97706L,
            strokeColorHex = 0xFF451A03L,
            strokeWidthPx = 4f,
            innerShadowEnabled = true,
            innerShadowRadiusPx = 3f,
            depth3dPx = 7f,
            depth3dColorHex = 0xFF5C2D04L,
            shadowEnabled = true
        ),
        TextStylePreset(
            id = "bi_fx_silver",
            name = "Silver",
            isBuiltIn = true,
            fontId = "anton",
            fontSizePx = 72f,
            textColorHex = 0xFFFFFFFFL,
            gradientEnabled = true,
            gradientEndColorHex = 0xFF94A3B8L,
            strokeColorHex = 0xFF0F172AL,
            strokeWidthPx = 5f,
            innerShadowEnabled = true,
            innerShadowRadiusPx = 3f,
            reflectionEnabled = true,
            reflectionOpacity = 0.28f
        ),
        TextStylePreset(
            id = "bi_fx_fire",
            name = "Fire",
            isBuiltIn = true,
            fontId = "bangers",
            fontSizePx = 80f,
            textColorHex = 0xFFFFF59DL,
            gradientEnabled = true,
            gradientEndColorHex = 0xFFFF3D00L,
            strokeColorHex = 0xFF4E0800L,
            strokeWidthPx = 7f,
            shadowEnabled = true,
            shadowColorHex = 0xFFFF6D00L,
            shadowRadiusPx = 24f,
            shadowOffsetX = 0f,
            shadowOffsetY = 0f
        ),
        TextStylePreset(
            id = "bi_fx_ice",
            name = "Ice",
            isBuiltIn = true,
            fontId = "plus_jakarta_sans",
            fontSizePx = 72f,
            textColorHex = 0xFFE0F7FAL,
            gradientEnabled = true,
            gradientEndColorHex = 0xFF29B6F6L,
            strokeColorHex = 0xFF01579BL,
            strokeWidthPx = 5f,
            innerShadowEnabled = true,
            innerShadowRadiusPx = 4f,
            shadowEnabled = true,
            shadowColorHex = 0xFF4FC3F7L,
            shadowRadiusPx = 20f
        ),
        TextStylePreset(
            id = "bi_fx_emboss",
            name = "Emboss",
            isBuiltIn = true,
            fontId = "oswald",
            fontSizePx = 72f,
            textColorHex = 0xFFCBD5E1L,
            strokeColorHex = 0xFFFFFFFFL,
            strokeWidthPx = 2f,
            innerShadowEnabled = true,
            innerShadowRadiusPx = 6f,
            shadowEnabled = true,
            shadowColorHex = 0xCC0F172AL,
            shadowRadiusPx = 5f,
            shadowOffsetX = 3f,
            shadowOffsetY = 3f
        ),
        TextStylePreset(
            id = "bi_fx_bevel",
            name = "Bevel",
            isBuiltIn = true,
            fontId = "anton",
            fontSizePx = 74f,
            textColorHex = 0xFFE2E8F0L,
            gradientEnabled = true,
            gradientEndColorHex = 0xFF64748BL,
            strokeColorHex = 0xFFF8FAFC,
            strokeWidthPx = 3f,
            innerShadowEnabled = true,
            innerShadowRadiusPx = 5f,
            depth3dPx = 6f,
            depth3dColorHex = 0xFF1E293BL,
            depth3dAngleDeg = 45f
        ),
        TextStylePreset(
            id = "bi_fx_retro",
            name = "Retro",
            isBuiltIn = true,
            fontId = "pacifico",
            fontSizePx = 70f,
            textColorHex = 0xFFFFE0B2L,
            gradientEnabled = true,
            gradientEndColorHex = 0xFFFF6E40L,
            strokeColorHex = 0xFF3E2723L,
            strokeWidthPx = 5f,
            depth3dPx = 10f,
            depth3dColorHex = 0xFF00897BL,
            depth3dAngleDeg = 135f,
            skewX = -0.10f
        ),
        TextStylePreset(
            id = "bi_fx_comic",
            name = "Comic",
            isBuiltIn = true,
            fontId = "bangers",
            fontSizePx = 80f,
            textColorHex = 0xFFFFEA00L,
            strokeColorHex = 0xFF000000L,
            strokeWidthPx = 11f,
            isAllCaps = true,
            depth3dPx = 9f,
            depth3dColorHex = 0xFFD50000L,
            depth3dAngleDeg = 45f,
            shadowEnabled = true,
            shadowColorHex = 0xFF000000L,
            shadowRadiusPx = 4f,
            shadowOffsetX = 6f,
            shadowOffsetY = 6f
        ),
        TextStylePreset(
            id = "bi_fx_glitch",
            name = "Glitch",
            isBuiltIn = true,
            fontId = "anton",
            fontSizePx = 76f,
            textColorHex = 0xFFFFFFFFL,
            strokeColorHex = 0xFF00E5FFL,
            strokeWidthPx = 4f,
            isAllCaps = true,
            depth3dPx = 6f,
            depth3dColorHex = 0xFFFF1744L,
            depth3dAngleDeg = 0f,
            shadowEnabled = true,
            shadowColorHex = 0xFF00E5FFL,
            shadowRadiusPx = 6f,
            shadowOffsetX = -5f,
            shadowOffsetY = 0f
        ),
        TextStylePreset(
            id = "bi_fx_outline",
            name = "Outline",
            isBuiltIn = true,
            fontId = "anton",
            fontSizePx = 78f,
            textColorHex = 0xFFFFFFFFL,
            strokeColorHex = 0xFF00D2FFL,
            strokeWidthPx = 6f,
            isAllCaps = true,
            isHollow = true,
            shadowEnabled = true,
            shadowColorHex = 0x8800D2FFL,
            shadowRadiusPx = 12f
        ),
        TextStylePreset(
            id = "bi_fx_gradient",
            name = "Gradient",
            isBuiltIn = true,
            fontId = "plus_jakarta_sans",
            fontSizePx = 72f,
            textColorHex = 0xFF7C4DFFL,
            gradientEnabled = true,
            gradientEndColorHex = 0xFF00E5FFL,
            strokeColorHex = 0xFF0A0D16L,
            strokeWidthPx = 4f,
            shadowEnabled = true
        ),
        TextStylePreset(
            id = "bi_fx_3d_depth",
            name = "3D Depth",
            isBuiltIn = true,
            fontId = "anton",
            fontSizePx = 78f,
            textColorHex = 0xFFFFFFFFL,
            strokeColorHex = 0xFF1E1B4BL,
            strokeWidthPx = 5f,
            depth3dPx = 14f,
            depth3dColorHex = 0xFF6C5CE7L,
            depth3dAngleDeg = 55f,
            shadowEnabled = true,
            shadowRadiusPx = 14f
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
                            highlightColorHex = o.optLong("highlightColorHex", 0xFFFFE02AL),
                            strokeColorHex = o.optLong("strokeColorHex", 0xFF000000L),
                            strokeWidthPx = o.optDouble("strokeWidthPx", 8.0).toFloat(),
                            backgroundColorHex = o.optLong("backgroundColorHex", 0x00000000L),
                            gradientEnabled = o.optBoolean("gradientEnabled", false),
                            gradientEndColorHex = o.optLong("gradientEndColorHex", 0xFFFFD43BL),
                            shadowEnabled = o.optBoolean("shadowEnabled", true),
                            shadowColorHex = o.optLong("shadowColorHex", 0xAA000000L),
                            shadowRadiusPx = o.optDouble("shadowRadiusPx", 8.0).toFloat(),
                            shadowOffsetX = o.optDouble("shadowOffsetX", 0.0).toFloat(),
                            shadowOffsetY = o.optDouble("shadowOffsetY", 4.0).toFloat(),
                            isAllCaps = o.optBoolean("isAllCaps", false),
                            isItalic = o.optBoolean("isItalic", false),
                            depth3dPx = o.optDouble("depth3dPx", 0.0).toFloat(),
                            depth3dColorHex = o.optLong("depth3dColorHex", 0xFF141824L),
                            depth3dAngleDeg = o.optDouble("depth3dAngleDeg", 53.0).toFloat(),
                            curveDeg = o.optDouble("curveDeg", 0.0).toFloat(),
                            reflectionEnabled = o.optBoolean("reflectionEnabled", false),
                            reflectionOpacity = o.optDouble("reflectionOpacity", 0.35).toFloat(),
                            innerShadowEnabled = o.optBoolean("innerShadowEnabled", false),
                            innerShadowRadiusPx = o.optDouble("innerShadowRadiusPx", 4.0).toFloat(),
                            skewX = o.optDouble("skewX", 0.0).toFloat(),
                            skewY = o.optDouble("skewY", 0.0).toFloat(),
                            alignment = align,
                            isUnderline = o.optBoolean("isUnderline", false),
                            isHollow = o.optBoolean("isHollow", false),
                            isVertical = o.optBoolean("isVertical", false)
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
                    put("highlightColorHex", p.highlightColorHex)
                    put("strokeColorHex", p.strokeColorHex)
                    put("strokeWidthPx", p.strokeWidthPx.toDouble())
                    put("backgroundColorHex", p.backgroundColorHex)
                    put("gradientEnabled", p.gradientEnabled)
                    put("gradientEndColorHex", p.gradientEndColorHex)
                    put("shadowEnabled", p.shadowEnabled)
                    put("shadowColorHex", p.shadowColorHex)
                    put("shadowRadiusPx", p.shadowRadiusPx.toDouble())
                    put("shadowOffsetX", p.shadowOffsetX.toDouble())
                    put("shadowOffsetY", p.shadowOffsetY.toDouble())
                    put("isAllCaps", p.isAllCaps)
                    put("isItalic", p.isItalic)
                    put("depth3dPx", p.depth3dPx.toDouble())
                    put("depth3dColorHex", p.depth3dColorHex)
                    put("depth3dAngleDeg", p.depth3dAngleDeg.toDouble())
                    put("curveDeg", p.curveDeg.toDouble())
                    put("reflectionEnabled", p.reflectionEnabled)
                    put("reflectionOpacity", p.reflectionOpacity.toDouble())
                    put("innerShadowEnabled", p.innerShadowEnabled)
                    put("innerShadowRadiusPx", p.innerShadowRadiusPx.toDouble())
                    put("skewX", p.skewX.toDouble())
                    put("skewY", p.skewY.toDouble())
                    put("alignment", p.alignment.name)
                    put("isUnderline", p.isUnderline)
                    put("isHollow", p.isHollow)
                    put("isVertical", p.isVertical)
                })
            }
            file.writeText(arr.toString())
        }
    }
}
