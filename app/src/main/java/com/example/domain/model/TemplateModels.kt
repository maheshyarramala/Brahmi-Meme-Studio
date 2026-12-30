package com.example.domain.model

enum class TemplateCategory(val label: String) {
    CREATOR_STYLES("Creator Styles"),
    REACTION("Reaction"),
    INDIAN_COMEDY("Indian Comedy"),
    TELUGU("Telugu"),
    HINDI("Hindi"),
    OFFICE("Office"),
    STUDENT("Student"),
    GAMING("Gaming"),
    LOVE_FRIENDSHIP("Love & Friends"),
    CRICKET_SPORTS("Cricket & Sports"),
    FESTIVALS("Festivals"),
    CELEBRATION("Celebration"),
    SOCIAL_MEDIA("Social Media")
}

/**
 * Editable meme template. Unlike flattened images, every template constructs
 * a full ImageProjectDocument with separate background, panels, shapes, and text layers.
 */
data class MemeTemplate(
    val id: String,
    val title: String,
    val category: TemplateCategory,
    val tags: List<String>,
    val languageHint: String = "EN", // EN, TE, HI
    val canvasPresetId: String = "ig_square",
    val previewDrawableName: String? = null,
    val primaryBgHex: Long = 0xFF1A2238,
    val secondaryBgHex: Long = 0xFF33214E,
    val accentHex: Long = 0xFF00D2FF,
    val panelColors: List<Long> = emptyList(),
    val isUserTemplate: Boolean = false,
    val customDocumentJson: String? = null,
    val buildDocument: () -> ImageProjectDocument
)
