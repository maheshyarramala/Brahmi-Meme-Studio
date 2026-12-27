package com.example.data.local

data class DialoguePreset(
    val id: String,
    val language: String, // "TE", "HI", "EN"
    val text: String,
    val fontId: String,
    val textColorHex: Long = 0xFFFFD43BL,
    val strokeColorHex: Long = 0xFF000000L,
    val bgHex: Long = 0x00000000L
)

/**
 * Curated offline library of iconic Telugu, Hindi, and English meme reaction lines
 * ready for one-tap insertion in both Image and Video Meme editors.
 */
object DialoguePresetCatalog {
    val all: List<DialoguePreset> = listOf(
        // Telugu (TE)
        DialoguePreset("te_1", "TE", "ఇది మామూలు కాదు!", "noto_sans_telugu", 0xFFFFD43BL),
        DialoguePreset("te_2", "TE", "అదే magic ఇక్కడ!", "noto_sans_telugu", 0xFFFFFFFFL),
        DialoguePreset("te_3", "TE", "బయటకు పో... వెంటనే పో!", "noto_sans_telugu", 0xFFFF5E7EL),
        DialoguePreset("te_4", "TE", "అమ్మ బాబోయ్!", "noto_sans_telugu", 0xFF00D2FFL),
        DialoguePreset("te_5", "TE", "మొదటి రోజు నుండే ఇదేనా?", "noto_sans_telugu", 0xFFFFFFFFL),
        DialoguePreset("te_6", "TE", "ఇంక నాకు ఓపిక లేదు!", "noto_sans_telugu", 0xFFFFD43BL),
        DialoguePreset("te_7", "TE", "సూపర్ రా అబ్బాయి!", "noto_sans_telugu", 0xFF00D6A0L),
        DialoguePreset("te_8", "TE", "ప్లాన్ అద్భుతంగా వర్కౌట్ అయింది!", "noto_sans_telugu", 0xFFFFFFFFL, bgHex = 0xBB0A0D16L),
        DialoguePreset("te_9", "TE", "ఒక్క నిమిషం... ఏం జరిగింది?", "noto_sans_telugu", 0xFFFFD43BL),
        DialoguePreset("te_10", "TE", "అంత సీన్ లేదు బ్రో", "noto_sans_telugu", 0xFF00D2FFL),
        DialoguePreset("te_11", "TE", "ఫుల్ కాన్ఫిడెన్స్!", "noto_sans_telugu", 0xFF00D6A0L),
        DialoguePreset("te_12", "TE", "మనల్ని ఆపేది ఎవరు?", "noto_sans_telugu", 0xFFFFD43BL),

        // Hindi (HI)
        DialoguePreset("hi_1", "HI", "सही पकड़े हैं भाई!", "noto_sans_devanagari", 0xFFFFD43BL),
        DialoguePreset("hi_2", "HI", "क्या बात है भाई!", "noto_sans_devanagari", 0xFF00D2FFL),
        DialoguePreset("hi_3", "HI", "ये क्या हो रहा है?!", "noto_sans_devanagari", 0xFFFF5E7EL),
        DialoguePreset("hi_4", "HI", "अरे कहना क्या चाहते हो?", "noto_sans_devanagari", 0xFFFFFFFFL),
        DialoguePreset("hi_5", "HI", "मज़ा आया!", "noto_sans_devanagari", 0xFF00D6A0L),
        DialoguePreset("hi_6", "HI", "यहाँ कुछ गड़बड़ है!", "noto_sans_devanagari", 0xFFFFD43BL),
        DialoguePreset("hi_7", "HI", "बाप रे बाप!", "noto_sans_devanagari", 0xFFFFFFFFL),
        DialoguePreset("hi_8", "HI", "बिल्कुल रिक्स नहीं लेने का!", "noto_sans_devanagari", 0xFFFFD43BL),
        DialoguePreset("hi_9", "HI", "पैसा ही पैसा होगा!", "noto_sans_devanagari", 0xFF00D6A0L),
        DialoguePreset("hi_10", "HI", "समझ रहे हो ना?", "noto_sans_devanagari", 0xFFFFFFFFL, bgHex = 0xBB0A0D16L),
        DialoguePreset("hi_11", "HI", "मेरा तो इतना लाइफ खराब हो गया!", "noto_sans_devanagari", 0xFFFF5E7EL),
        DialoguePreset("hi_12", "HI", "ख़त्म... टाटा... बाय बाय!", "noto_sans_devanagari", 0xFF00D2FFL),

        // English (EN)
        DialoguePreset("en_1", "EN", "WAIT A MINUTE...", "anton", 0xFFFFD43BL),
        DialoguePreset("en_2", "EN", "PLOT TWIST!", "anton", 0xFFFF5E7EL),
        DialoguePreset("en_3", "EN", "EMOTIONAL DAMAGE", "anton", 0xFFFFFFFFL, bgHex = 0xCC111520L),
        DialoguePreset("en_4", "EN", "NO WAY BRO", "anton", 0xFF00D2FFL),
        DialoguePreset("en_5", "EN", "EXPECTATION VS REALITY", "bebas_neue", 0xFFFFFFFFL),
        DialoguePreset("en_6", "EN", "ME PRETENDING I UNDERSTOOD", "anton", 0xFFFFFFFFL),
        DialoguePreset("en_7", "EN", "MISSION FAILED", "anton", 0xFFFF5E7EL),
        DialoguePreset("en_8", "EN", "CERTIFIED CLASSIC", "bebas_neue", 0xFF00D6A0L),
        DialoguePreset("en_9", "EN", "IT IS WHAT IT IS", "oswald", 0xFFFFFFFFL),
        DialoguePreset("en_10", "EN", "HOLD MY CHAI", "anton", 0xFFFFD43BL),
        DialoguePreset("en_11", "EN", "MONDAY MORNING VIBES", "anton", 0xFF00D2FFL),
        DialoguePreset("en_12", "EN", "SEND THIS TO THAT FRIEND", "bebas_neue", 0xFFFFD43BL, bgHex = 0xCC0A0D16L)
    )

    fun byLanguage(lang: String): List<DialoguePreset> =
        if (lang == "ALL") all else all.filter { it.language == lang }
}
