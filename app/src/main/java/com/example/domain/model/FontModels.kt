package com.example.domain.model

enum class FontCategory(val label: String) {
    MEME_BOLD("Meme Bold"),
    DISPLAY("Display"),
    SANS("Clean Sans"),
    SERIF("Serif"),
    HANDWRITING("Handwriting"),
    DECORATIVE("Decorative"),
    TELUGU("Telugu"),
    HINDI("Hindi"),
    CUSTOM("Custom")
}

enum class FontScript(val label: String, val sampleText: String) {
    ENGLISH("English", "When the code compiles on the first try!"),
    TELUGU("Telugu", "ఇది మామూలు విషయం కాదు భయ్యా!"),
    HINDI("Hindi", "ये तो बिल्कुल सही पकड़े हैं भाई!")
}

/**
 * Modular font metadata descriptor. Bundled fonts reference res/font TTF assets,
 * while custom user-imported TTF/OTF fonts store a local file path inside app storage.
 */
data class AppFont(
    val id: String,
    val displayName: String,
    val familyName: String,
    val category: FontCategory,
    val scripts: Set<FontScript>,
    val resName: String? = null,
    val customFilePath: String? = null,
    val licenseInfo: String = "SIL Open Font License 1.1",
    val supportedWeights: List<Int> = listOf(400, 700),
    val isCustom: Boolean = false
) {
    val supportsTelugu: Boolean get() = FontScript.TELUGU in scripts
    val supportsHindi: Boolean get() = FontScript.HINDI in scripts
}
