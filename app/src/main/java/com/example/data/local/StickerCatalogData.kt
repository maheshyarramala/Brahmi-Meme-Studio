package com.example.data.local

import com.example.domain.model.StickerAsset
import com.example.domain.model.StickerCategory
import com.example.domain.model.StickerRenderStyle

/**
 * 72 local, offline-ready sticker definitions across all 11 requested categories.
 * Zero network dependency, transparent background rendering via StickerArtRenderer.
 */
object StickerCatalogData {
    val allStickers: List<StickerAsset> = listOf(
        // EMOJIS (8)
        StickerAsset("em_laugh", "ROFL Laugh", StickerCategory.EMOJIS, "🤣", StickerRenderStyle.EMOJI_BADGE, 0xFFFFD43B, 0xFF00D2FF, listOf("laugh", "funny", "lol")),
        StickerAsset("em_cry", "Crying Laugh", StickerCategory.EMOJIS, "😂", StickerRenderStyle.EMOJI_BADGE, 0xFFFFD43B, 0xFF56CCF2, listOf("cry", "meme")),
        StickerAsset("em_fire", "On Fire", StickerCategory.EMOJIS, "🔥", StickerRenderStyle.EMOJI_BADGE, 0xFFFF6B35, 0xFFFFD166, listOf("lit", "hot", "fire")),
        StickerAsset("em_skull", "Dead", StickerCategory.EMOJIS, "💀", StickerRenderStyle.EMOJI_BADGE, 0xFFE8ECF4, 0xFF6C5CE7, listOf("skull", "rip")),
        StickerAsset("em_clown", "Clown Move", StickerCategory.EMOJIS, "🤡", StickerRenderStyle.EMOJI_BADGE, 0xFFFF5E7E, 0xFF00D2FF, listOf("clown", "oops")),
        StickerAsset("em_mindblown", "Mind Blown", StickerCategory.EMOJIS, "🤯", StickerRenderStyle.EMOJI_BADGE, 0xFFFF9F1C, 0xFF7B61FF, listOf("shock", "wow")),
        StickerAsset("em_shades", "Deal With It", StickerCategory.EMOJIS, "😎", StickerRenderStyle.EMOJI_BADGE, 0xFF1F2937, 0xFF00D2FF, listOf("cool", "swag")),
        StickerAsset("em_eyes", "Side Eye", StickerCategory.EMOJIS, "👀", StickerRenderStyle.EMOJI_BADGE, 0xFF334155, 0xFFFFE066, listOf("look", "sus")),

        // REACTIONS (7)
        StickerAsset("rx_bruh", "BRUH", StickerCategory.REACTIONS, "BRUH", StickerRenderStyle.STAMP_BADGE, 0xFF6C5CE7, 0xFFFFFFFF, listOf("bruh", "reaction")),
        StickerAsset("rx_oof", "OOF!", StickerCategory.REACTIONS, "OOF!", StickerRenderStyle.STAMP_BADGE, 0xFFFF4757, 0xFFFFFFFF, listOf("oof", "fail")),
        StickerAsset("rx_sus", "SUS", StickerCategory.REACTIONS, "SUS", StickerRenderStyle.STAMP_BADGE, 0xFFFF6B35, 0xFF111520, listOf("sus", "among")),
        StickerAsset("rx_cap", "NO CAP", StickerCategory.REACTIONS, "NO CAP", StickerRenderStyle.STAMP_BADGE, 0xFF00B894, 0xFFFFFFFF, listOf("real", "fax")),
        StickerAsset("rx_based", "BASED", StickerCategory.REACTIONS, "BASED", StickerRenderStyle.STAMP_BADGE, 0xFF00A8FF, 0xFFFFFFFF, listOf("based", "win")),
        StickerAsset("rx_wait", "WAIT...", StickerCategory.REACTIONS, "WAIT...", StickerRenderStyle.STAMP_BADGE, 0xFFFFC312, 0xFF111520, listOf("hold", "pause")),
        StickerAsset("rx_rip", "R.I.P.", StickerCategory.REACTIONS, "R.I.P.", StickerRenderStyle.STAMP_BADGE, 0xFF2F3542, 0xFFE2E8F0, listOf("rip", "done")),

        // FUNNY FACES (6)
        StickerAsset("ff_smirk", "Smirk", StickerCategory.FUNNY_FACES, "😏", StickerRenderStyle.EMOJI_BADGE, 0xFF7B61FF, 0xFFFFE066, listOf("smirk", "evil")),
        StickerAsset("ff_think", "Big Think", StickerCategory.FUNNY_FACES, "🤔", StickerRenderStyle.EMOJI_BADGE, 0xFFFFA502, 0xFFFFFFFF, listOf("think", "hmm")),
        StickerAsset("ff_panic", "Panic", StickerCategory.FUNNY_FACES, "😱", StickerRenderStyle.EMOJI_BADGE, 0xFF3742FA, 0xFFFF6B81, listOf("scream", "panic")),
        StickerAsset("ff_nerd", "Actually", StickerCategory.FUNNY_FACES, "🤓", StickerRenderStyle.EMOJI_BADGE, 0xFF2ED573, 0xFF111520, listOf("nerd", "well")),
        StickerAsset("ff_melt", "Melting", StickerCategory.FUNNY_FACES, "🫠", StickerRenderStyle.EMOJI_BADGE, 0xFFFFBE76, 0xFF130F40, listOf("awkward", "melt")),
        StickerAsset("ff_salute", "Respect", StickerCategory.FUNNY_FACES, "🫡", StickerRenderStyle.EMOJI_BADGE, 0xFF1E90FF, 0xFFFFFFFF, listOf("salute", "f")),

        // SPEECH BUBBLES (6)
        StickerAsset("sb_talk", "Talk Bubble", StickerCategory.SPEECH_BUBBLES, "Say it!", StickerRenderStyle.SPEECH_BUBBLE, 0xFFFFFFFF, 0xFF111520, listOf("speech", "chat")),
        StickerAsset("sb_dark", "Dark Bubble", StickerCategory.SPEECH_BUBBLES, "Plot twist", StickerRenderStyle.SPEECH_BUBBLE, 0xFF1E2438, 0xFF00D2FF, listOf("dark", "bubble")),
        StickerAsset("sb_neon", "Neon Shout", StickerCategory.SPEECH_BUBBLES, "OMG!!", StickerRenderStyle.SPEECH_BUBBLE, 0xFF6C5CE7, 0xFFFFFFFF, listOf("shout", "loud")),
        StickerAsset("sb_gold", "Gold Punchline", StickerCategory.SPEECH_BUBBLES, "Facts!", StickerRenderStyle.SPEECH_BUBBLE, 0xFFFFD43B, 0xFF111520, listOf("gold", "caption")),
        StickerAsset("sb_coral", "Roast Bubble", StickerCategory.SPEECH_BUBBLES, "Burn!", StickerRenderStyle.SPEECH_BUBBLE, 0xFFFF5E7E, 0xFFFFFFFF, listOf("roast", "reply")),
        StickerAsset("sb_mint", "Chill Bubble", StickerCategory.SPEECH_BUBBLES, "Okay bro", StickerRenderStyle.SPEECH_BUBBLE, 0xFF00D2A0, 0xFF111520, listOf("chill", "ok")),

        // ARROWS (6)
        StickerAsset("ar_right", "Red Arrow R", StickerCategory.ARROWS, "RIGHT", StickerRenderStyle.ARROW, 0xFFFF3B5C, 0xFFFFFFFF, listOf("arrow", "point")),
        StickerAsset("ar_left", "Blue Arrow L", StickerCategory.ARROWS, "LEFT", StickerRenderStyle.ARROW, 0xFF00D2FF, 0xFF111520, listOf("arrow", "left")),
        StickerAsset("ar_up", "Neon Arrow U", StickerCategory.ARROWS, "UP", StickerRenderStyle.ARROW, 0xFF2ED573, 0xFF111520, listOf("arrow", "up")),
        StickerAsset("ar_down", "Gold Arrow D", StickerCategory.ARROWS, "DOWN", StickerRenderStyle.ARROW, 0xFFFFD43B, 0xFF111520, listOf("arrow", "down")),
        StickerAsset("ar_violet", "Violet Point", StickerCategory.ARROWS, "RIGHT", StickerRenderStyle.ARROW, 0xFF7B61FF, 0xFFFFFFFF, listOf("arrow", "purple")),
        StickerAsset("ar_white", "Clean White", StickerCategory.ARROWS, "RIGHT", StickerRenderStyle.ARROW, 0xFFFFFFFF, 0xFF111520, listOf("arrow", "white")),

        // SHAPES (6)
        StickerAsset("sh_circle", "Focus Ring", StickerCategory.SHAPES, "RING", StickerRenderStyle.SHAPE, 0xFFFF3B5C, 0xFFFFFFFF, listOf("circle", "highlight")),
        StickerAsset("sh_pill", "Caption Pill", StickerCategory.SHAPES, "PILL", StickerRenderStyle.SHAPE, 0xFF6C5CE7, 0xFFFFFFFF, listOf("pill", "box")),
        StickerAsset("sh_star", "Starburst", StickerCategory.SHAPES, "STAR", StickerRenderStyle.SHAPE, 0xFFFFD43B, 0xFF111520, listOf("star", "burst")),
        StickerAsset("sh_diamond", "Diamond", StickerCategory.SHAPES, "DIAMOND", StickerRenderStyle.SHAPE, 0xFF00D2FF, 0xFF111520, listOf("diamond", "shape")),
        StickerAsset("sh_frame", "Corner Box", StickerCategory.SHAPES, "BOX", StickerRenderStyle.SHAPE, 0xFF2ED573, 0xFFFFFFFF, listOf("frame", "border")),
        StickerAsset("sh_hex", "Hex Badge", StickerCategory.SHAPES, "HEX", StickerRenderStyle.SHAPE, 0xFFFF6B35, 0xFFFFFFFF, listOf("hex", "badge")),

        // DECORATIVE (6)
        StickerAsset("dc_sparkle", "Sparkles", StickerCategory.DECORATIVE, "✨", StickerRenderStyle.DECORATIVE, 0xFFFFE066, 0xFF00D2FF, listOf("sparkle", "shine")),
        StickerAsset("dc_boom", "BOOM", StickerCategory.DECORATIVE, "BOOM", StickerRenderStyle.STAMP_BADGE, 0xFFFF6B35, 0xFFFFE066, listOf("boom", "comic")),
        StickerAsset("dc_100", "100%", StickerCategory.DECORATIVE, "💯", StickerRenderStyle.EMOJI_BADGE, 0xFFFF3B5C, 0xFFFFFFFF, listOf("100", "perfect")),
        StickerAsset("dc_crown", "King Crown", StickerCategory.DECORATIVE, "👑", StickerRenderStyle.EMOJI_BADGE, 0xFFFFD43B, 0xFF7B61FF, listOf("king", "queen", "crown")),
        StickerAsset("dc_zap", "Zap Energy", StickerCategory.DECORATIVE, "⚡", StickerRenderStyle.EMOJI_BADGE, 0xFF00D2FF, 0xFFFFE066, listOf("zap", "power")),
        StickerAsset("dc_warn", "Alert", StickerCategory.DECORATIVE, "⚠️", StickerRenderStyle.EMOJI_BADGE, 0xFFFFC312, 0xFF111520, listOf("warn", "alert")),

        // CELEBRATION (6)
        StickerAsset("cb_party", "Party Popper", StickerCategory.CELEBRATION, "🎉", StickerRenderStyle.EMOJI_BADGE, 0xFFFF5E7E, 0xFFFFD43B, listOf("party", "congrats")),
        StickerAsset("cb_cake", "Birthday Cake", StickerCategory.CELEBRATION, "🎂", StickerRenderStyle.EMOJI_BADGE, 0xFFFF9FF3, 0xFFFFFFFF, listOf("birthday", "bday")),
        StickerAsset("cb_trophy", "Champion", StickerCategory.CELEBRATION, "🏆", StickerRenderStyle.EMOJI_BADGE, 0xFFFFD43B, 0xFFFF9F1C, listOf("win", "trophy")),
        StickerAsset("cb_gift", "Gift Box", StickerCategory.CELEBRATION, "🎁", StickerRenderStyle.EMOJI_BADGE, 0xFF6C5CE7, 0xFFFFD43B, listOf("gift", "surprise")),
        StickerAsset("cb_champ", "W!", StickerCategory.CELEBRATION, "BIG W", StickerRenderStyle.STAMP_BADGE, 0xFF00D2A0, 0xFF111520, listOf("win", "w")),
        StickerAsset("cb_bday", "HBD!", StickerCategory.CELEBRATION, "HBD!", StickerRenderStyle.STAMP_BADGE, 0xFFFF5E7E, 0xFFFFFFFF, listOf("birthday", "wish")),

        // LOVE (6)
        StickerAsset("lv_heart", "Red Heart", StickerCategory.LOVE, "❤️", StickerRenderStyle.EMOJI_BADGE, 0xFFFF3B5C, 0xFFFF9FF3, listOf("love", "heart")),
        StickerAsset("lv_broken", "Heartbreak", StickerCategory.LOVE, "💔", StickerRenderStyle.EMOJI_BADGE, 0xFF9B59B6, 0xFFFF3B5C, listOf("sad", "break")),
        StickerAsset("lv_spark", "Crush", StickerCategory.LOVE, "💖", StickerRenderStyle.EMOJI_BADGE, 0xFFFF6B9D, 0xFFFFFFFF, listOf("crush", "cute")),
        StickerAsset("lv_hug", "Bestie", StickerCategory.LOVE, "BESTIE", StickerRenderStyle.STAMP_BADGE, 0xFFFF6B9D, 0xFF111520, listOf("friend", "bestie")),
        StickerAsset("lv_vibe", "Vibe", StickerCategory.LOVE, "✨ VIBE", StickerRenderStyle.STAMP_BADGE, 0xFF7B61FF, 0xFF00D2FF, listOf("vibe", "mood")),
        StickerAsset("lv_rose", "Rose", StickerCategory.LOVE, "🌹", StickerRenderStyle.EMOJI_BADGE, 0xFFD63031, 0xFF00B894, listOf("rose", "romance")),

        // GAMING (7)
        StickerAsset("gm_gg", "GG WP", StickerCategory.GAMING, "GG WP", StickerRenderStyle.STAMP_BADGE, 0xFF00D2FF, 0xFF111520, listOf("gg", "gaming")),
        StickerAsset("gm_op", "OP!", StickerCategory.GAMING, "OP!", StickerRenderStyle.STAMP_BADGE, 0xFFFF6B35, 0xFFFFFFFF, listOf("op", "power")),
        StickerAsset("gm_noob", "NOOB", StickerCategory.GAMING, "NOOB", StickerRenderStyle.STAMP_BADGE, 0xFFFF4757, 0xFFFFFFFF, listOf("noob", "fail")),
        StickerAsset("gm_clutch", "CLUTCH", StickerCategory.GAMING, "CLUTCH", StickerRenderStyle.STAMP_BADGE, 0xFF2ED573, 0xFF111520, listOf("clutch", "pro")),
        StickerAsset("gm_pad", "Gamepad", StickerCategory.GAMING, "🎮", StickerRenderStyle.EMOJI_BADGE, 0xFF6C5CE7, 0xFF00D2FF, listOf("game", "controller")),
        StickerAsset("gm_lag", "999 PING", StickerCategory.GAMING, "999 MS", StickerRenderStyle.STAMP_BADGE, 0xFFFF3B5C, 0xFFFFE066, listOf("lag", "ping")),
        StickerAsset("gm_mvp", "MVP", StickerCategory.GAMING, "MVP", StickerRenderStyle.STAMP_BADGE, 0xFFFFD43B, 0xFF111520, listOf("mvp", "rank")),

        // INDIAN (8)
        StickerAsset("in_mass", "MASS!", StickerCategory.INDIAN, "MASS!", StickerRenderStyle.STAMP_BADGE, 0xFFFF6B35, 0xFFFFFFFF, listOf("mass", "telugu", "desi")),
        StickerAsset("in_semma", "SUPER!", StickerCategory.INDIAN, "SUPER!", StickerRenderStyle.STAMP_BADGE, 0xFFFFC312, 0xFF111520, listOf("super", "indian")),
        StickerAsset("in_chai", "Chai Time", StickerCategory.INDIAN, "☕", StickerRenderStyle.EMOJI_BADGE, 0xFFFF9F1C, 0xFFFFFFFF, listOf("chai", "tea", "desi")),
        StickerAsset("in_namaste", "Namaste", StickerCategory.INDIAN, "🙏", StickerRenderStyle.EMOJI_BADGE, 0xFFFF7F50, 0xFFFFFFFF, listOf("namaste", "indian")),
        StickerAsset("in_cricket", "SIXER!", StickerCategory.INDIAN, "SIX!", StickerRenderStyle.STAMP_BADGE, 0xFF00A8FF, 0xFFFFD43B, listOf("cricket", "ipl", "six")),
        StickerAsset("in_diya", "Festive", StickerCategory.INDIAN, "🪔", StickerRenderStyle.EMOJI_BADGE, 0xFFFF9F1C, 0xFFFFD43B, listOf("diwali", "festival")),
        StickerAsset("in_telugu", "సూపర్", StickerCategory.INDIAN, "సూపర్", StickerRenderStyle.STAMP_BADGE, 0xFF00B894, 0xFFFFFFFF, listOf("telugu", "super")),
        StickerAsset("in_hindi", "ग़ज़ब!", StickerCategory.INDIAN, "ग़ज़ब!", StickerRenderStyle.STAMP_BADGE, 0xFF7B61FF, 0xFFFFE066, listOf("hindi", "desi"))
    )

    fun byId(id: String): StickerAsset? = allStickers.find { it.id == id }
}
