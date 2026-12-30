package com.example.data.local

import com.example.domain.model.BubbleTailDir
import com.example.domain.model.ShapeKind
import com.example.domain.model.ShapeLayer

/**
 * One-tap comic speech bubble and meme callout badge preset.
 * Pure local vector definitions — zero network or copyrighted assets.
 */
data class BubblePreset(
    val id: String,
    val title: String,
    val category: String, // "BUBBLE" or "CALLOUT"
    val kind: ShapeKind,
    val labelText: String,
    val fillColorHex: Long,
    val strokeColorHex: Long,
    val strokeWidthPx: Float,
    val labelColorHex: Long = 0L, // 0 = auto-contrast / stroke
    val labelFontId: String = "anton",
    val widthFraction: Float = 0.42f,
    val heightFraction: Float = 0.18f,
    val tailDir: BubbleTailDir = BubbleTailDir.BOTTOM_LEFT,
    val rotationDeg: Float = 0f
) {
    fun toShapeLayer(x: Float = 0.5f, y: Float = 0.42f): ShapeLayer = ShapeLayer(
        name = title,
        kind = kind,
        x = x,
        y = y,
        rotationDeg = rotationDeg,
        widthFraction = widthFraction,
        heightFraction = heightFraction,
        fillColorHex = fillColorHex,
        strokeColorHex = strokeColorHex,
        strokeWidthPx = strokeWidthPx,
        labelText = labelText,
        tailDir = tailDir,
        labelColorHex = labelColorHex,
        labelFontId = labelFontId
    )
}

object BubblePresetCatalog {
    val comicBubbles: List<BubblePreset> = listOf(
        BubblePreset(
            id = "classic_speech",
            title = "Classic",
            category = "BUBBLE",
            kind = ShapeKind.SPEECH_ROUND,
            labelText = "WAIT WHAT?",
            fillColorHex = 0xFFFFFFFFL,
            strokeColorHex = 0xFF111520L,
            strokeWidthPx = 6f,
            labelColorHex = 0xFF111520L,
            labelFontId = "anton",
            widthFraction = 0.44f,
            heightFraction = 0.19f,
            tailDir = BubbleTailDir.BOTTOM_LEFT
        ),
        BubblePreset(
            id = "yellow_shout",
            title = "Shout",
            category = "BUBBLE",
            kind = ShapeKind.SPEECH_SHOUT,
            labelText = "WAIT!!",
            fillColorHex = 0xFFFFD43BL,
            strokeColorHex = 0xFF111520L,
            strokeWidthPx = 7f,
            labelColorHex = 0xFF111520L,
            labelFontId = "anton",
            widthFraction = 0.40f,
            heightFraction = 0.22f
        ),
        BubblePreset(
            id = "dark_quote",
            title = "Dark Box",
            category = "BUBBLE",
            kind = ShapeKind.ROUNDED_RECT,
            labelText = "MEANWHILE...",
            fillColorHex = 0xF0151A28L,
            strokeColorHex = 0xFF00D2FFL,
            strokeWidthPx = 5f,
            labelColorHex = 0xFFFFFFFFL,
            labelFontId = "oswald",
            widthFraction = 0.48f,
            heightFraction = 0.13f
        ),
        BubblePreset(
            id = "thought_cloud",
            title = "Thought",
            category = "BUBBLE",
            kind = ShapeKind.SPEECH_THOUGHT,
            labelText = "Hmm...",
            fillColorHex = 0xFFFFFFFFL,
            strokeColorHex = 0xFF2E3750L,
            strokeWidthPx = 5f,
            labelColorHex = 0xFF1B2233L,
            labelFontId = "noto_sans_telugu",
            widthFraction = 0.40f,
            heightFraction = 0.20f,
            tailDir = BubbleTailDir.BOTTOM_LEFT
        ),
        BubblePreset(
            id = "red_breaking",
            title = "Breaking",
            category = "BUBBLE",
            kind = ShapeKind.RECTANGLE,
            labelText = "BREAKING",
            fillColorHex = 0xFFE53935L,
            strokeColorHex = 0xFFFFFFFFL,
            strokeWidthPx = 5f,
            labelColorHex = 0xFFFFFFFFL,
            labelFontId = "anton",
            widthFraction = 0.44f,
            heightFraction = 0.12f
        ),
        BubblePreset(
            id = "neon_pop",
            title = "Neon Pop",
            category = "BUBBLE",
            kind = ShapeKind.SPEECH_ROUND,
            labelText = "NO WAY!",
            fillColorHex = 0xFF6C5CE7L,
            strokeColorHex = 0xFF00E5FFL,
            strokeWidthPx = 6f,
            labelColorHex = 0xFFFFFFFFL,
            labelFontId = "anton",
            widthFraction = 0.42f,
            heightFraction = 0.18f,
            tailDir = BubbleTailDir.BOTTOM_RIGHT
        ),
        BubblePreset(
            id = "telugu_dialogue",
            title = "Telugu",
            category = "BUBBLE",
            kind = ShapeKind.SPEECH_ROUND,
            labelText = "ఏంటీ ఇది?!",
            fillColorHex = 0xFFFFD43BL,
            strokeColorHex = 0xFF111520L,
            strokeWidthPx = 6f,
            labelColorHex = 0xFF111520L,
            labelFontId = "noto_sans_telugu",
            widthFraction = 0.44f,
            heightFraction = 0.19f,
            tailDir = BubbleTailDir.BOTTOM_CENTER
        )
    )

    val quickCallouts: List<BubblePreset> = listOf(
        BubblePreset(
            id = "callout_pov",
            title = "POV:",
            category = "CALLOUT",
            kind = ShapeKind.ROUNDED_RECT,
            labelText = "POV:",
            fillColorHex = 0xE6101420L,
            strokeColorHex = 0xFF00E5FFL,
            strokeWidthPx = 4f,
            labelColorHex = 0xFF00E5FFL,
            labelFontId = "anton",
            widthFraction = 0.28f,
            heightFraction = 0.11f
        ),
        BubblePreset(
            id = "callout_bro",
            title = "BRO.",
            category = "CALLOUT",
            kind = ShapeKind.BADGE,
            labelText = "BRO.",
            fillColorHex = 0xFFFFD43BL,
            strokeColorHex = 0xFF111520L,
            strokeWidthPx = 5f,
            labelColorHex = 0xFF111520L,
            labelFontId = "anton",
            widthFraction = 0.26f,
            heightFraction = 0.18f
        ),
        BubblePreset(
            id = "callout_oops",
            title = "OOPS!",
            category = "CALLOUT",
            kind = ShapeKind.SPEECH_SHOUT,
            labelText = "OOPS!",
            fillColorHex = 0xFFFF4757L,
            strokeColorHex = 0xFFFFFFFFL,
            strokeWidthPx = 5f,
            labelColorHex = 0xFFFFFFFFL,
            labelFontId = "anton",
            widthFraction = 0.30f,
            heightFraction = 0.18f,
            rotationDeg = -6f
        ),
        BubblePreset(
            id = "callout_100",
            title = "100%",
            category = "CALLOUT",
            kind = ShapeKind.BADGE,
            labelText = "100%",
            fillColorHex = 0xFF00D2A0L,
            strokeColorHex = 0xFF111520L,
            strokeWidthPx = 5f,
            labelColorHex = 0xFF111520L,
            labelFontId = "anton",
            widthFraction = 0.26f,
            heightFraction = 0.18f,
            rotationDeg = 6f
        ),
        BubblePreset(
            id = "callout_twist",
            title = "Plot Twist",
            category = "CALLOUT",
            kind = ShapeKind.ROUNDED_RECT,
            labelText = "PLOT TWIST",
            fillColorHex = 0xFF7B61FFL,
            strokeColorHex = 0xFFFFFFFFL,
            strokeWidthPx = 4f,
            labelColorHex = 0xFFFFFFFFL,
            labelFontId = "anton",
            widthFraction = 0.38f,
            heightFraction = 0.11f
        ),
        BubblePreset(
            id = "callout_fail",
            title = "Epic Fail",
            category = "CALLOUT",
            kind = ShapeKind.RECTANGLE,
            labelText = "EPIC FAIL",
            fillColorHex = 0xFFFF3B5CL,
            strokeColorHex = 0xFFFFE066L,
            strokeWidthPx = 5f,
            labelColorHex = 0xFFFFE066L,
            labelFontId = "anton",
            widthFraction = 0.34f,
            heightFraction = 0.12f,
            rotationDeg = -8f
        ),
        BubblePreset(
            id = "callout_wait",
            title = "WAIT...",
            category = "CALLOUT",
            kind = ShapeKind.SPEECH_THOUGHT,
            labelText = "WAIT...",
            fillColorHex = 0xFF1E2438L,
            strokeColorHex = 0xFFFFD43BL,
            strokeWidthPx = 5f,
            labelColorHex = 0xFFFFD43BL,
            labelFontId = "oswald",
            widthFraction = 0.32f,
            heightFraction = 0.16f
        ),
        BubblePreset(
            id = "callout_next",
            title = "NEXT",
            category = "CALLOUT",
            kind = ShapeKind.ARROW_RIGHT,
            labelText = "NEXT",
            fillColorHex = 0xFF00D2FFL,
            strokeColorHex = 0xFF111520L,
            strokeWidthPx = 5f,
            labelColorHex = 0xFF111520L,
            labelFontId = "anton",
            widthFraction = 0.34f,
            heightFraction = 0.14f
        )
    )

    val allPresets: List<BubblePreset> = comicBubbles + quickCallouts

    fun byId(id: String): BubblePreset? = allPresets.firstOrNull { it.id == id }
}
