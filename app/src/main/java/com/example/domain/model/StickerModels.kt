package com.example.domain.model

enum class StickerCategory(val label: String) {
    EMOJIS("Emojis"),
    REACTIONS("Reactions"),
    FUNNY_FACES("Funny Faces"),
    SPEECH_BUBBLES("Bubbles"),
    ARROWS("Arrows"),
    SHAPES("Shapes"),
    DECORATIVE("Decorative"),
    CELEBRATION("Celebration"),
    LOVE("Love"),
    GAMING("Gaming"),
    INDIAN("Indian")
}

enum class StickerRenderStyle {
    EMOJI_BADGE,
    SPEECH_BUBBLE,
    ARROW,
    SHAPE,
    STAMP_BADGE,
    DECORATIVE
}

data class StickerAsset(
    val id: String,
    val name: String,
    val category: StickerCategory,
    val glyphOrTag: String,
    val renderStyle: StickerRenderStyle,
    val primaryColorHex: Long,
    val secondaryColorHex: Long = 0xFFFFFFFF,
    val keywords: List<String> = emptyList()
)
