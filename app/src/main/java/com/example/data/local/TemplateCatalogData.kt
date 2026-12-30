package com.example.data.local

import com.example.core.common.CanvasPresets
import com.example.domain.model.BackgroundStyle
import com.example.domain.model.ImageProjectDocument
import com.example.domain.model.MemeLayer
import com.example.domain.model.MemeTemplate
import com.example.domain.model.ShapeKind
import com.example.domain.model.ShapeLayer
import com.example.domain.model.StickerLayer
import com.example.domain.model.TemplateCategory
import com.example.domain.model.TextAlignMode
import com.example.domain.model.TextLayer

/**
 * 64 original, completely editable Brahmi Meme Studio templates covering all 12 categories:
 * Reaction, Indian Comedy, Telugu, Hindi, Office, Student, Gaming,
 * Love & Friends, Cricket & Sports, Festivals, Celebration, and Social Media.
 *
 * Every template constructs a live multi-layer ImageProjectDocument with separate
 * editable captions, shapes, panels, stickers, and background styling.
 */
object TemplateCatalogData {

    private data class TemplateSpec(
        val id: String,
        val title: String,
        val category: TemplateCategory,
        val top: String,
        val bottom: String,
        val tags: List<String>,
        val lang: String = "EN",
        val fontId: String = "anton",
        val presetId: String = "ig_square",
        val primaryBg: Long,
        val secondaryBg: Long,
        val accent: Long,
        val panelColors: List<Long> = emptyList(),
        val drawable: String? = null,
        val stickerId: String? = null,
        val addBadge: String? = null
    )

    private val specs: List<TemplateSpec> = listOf(
        // REACTION (6)
        TemplateSpec("tpl_rx_1", "Confused vs Mind Blown", TemplateCategory.REACTION, "BEFORE COFFEE", "AFTER FIRST SIP", listOf("split", "duo", "reaction"), drawable = "img_tpl_reaction_duo", primaryBg = 0xFFFF6B57, secondaryBg = 0xFF00B8B8, accent = 0xFFFFD43B),
        TemplateSpec("tpl_rx_2", "Expectation vs Reality", TemplateCategory.REACTION, "MY PLAN", "WHAT HAPPENED", listOf("compare", "split"), panelColors = listOf(0xFF1D3557, 0xFF9B2226), primaryBg = 0xFF1D3557, secondaryBg = 0xFF9B2226, accent = 0xFF00D2FF, stickerId = "em_clown"),
        TemplateSpec("tpl_rx_3", "Drake Style Two-Row", TemplateCategory.REACTION, "SLEEPING EARLY", "SCROLLING AT 3 AM", listOf("two-row", "choice"), panelColors = listOf(0xFF2B2D42, 0xFF6C5CE7), primaryBg = 0xFF2B2D42, secondaryBg = 0xFF6C5CE7, accent = 0xFFFFD43B, stickerId = "em_eyes"),
        TemplateSpec("tpl_rx_4", "Side-Eye Alert", TemplateCategory.REACTION, "WHEN THEY SAY", "\"IT'S A QUICK CALL\"", listOf("sus", "reaction"), primaryBg = 0xFF0F172A, secondaryBg = 0xFF312E81, accent = 0xFFFF6B35, stickerId = "em_eyes"),
        TemplateSpec("tpl_rx_5", "Brain Upgrade", TemplateCategory.REACTION, "USING 1% BRAIN", "USING 100% MEME POWER", listOf("upgrade", "mind"), panelColors = listOf(0xFF1E293B, 0xFF0F766E), primaryBg = 0xFF1E293B, secondaryBg = 0xFF0F766E, accent = 0xFF38BDF8, stickerId = "em_mindblown"),
        TemplateSpec("tpl_rx_6", "Instant Regret", TemplateCategory.REACTION, "SENDING THAT TEXT", "NO DELETE FOR EVERYONE", listOf("regret", "panic"), primaryBg = 0xFF2D142C, secondaryBg = 0xFF801336, accent = 0xFFFFD43B, stickerId = "ff_panic"),

        // INDIAN COMEDY (6)
        TemplateSpec("tpl_ic_1", "Chai First Talk Later", TemplateCategory.INDIAN_COMEDY, "PROBLEMS IN LIFE", "ONE CUTTING CHAI FIX", listOf("chai", "desi"), primaryBg = 0xFF3B2418, secondaryBg = 0xFFB85D19, accent = 0xFFFFE066, stickerId = "in_chai"),
        TemplateSpec("tpl_ic_2", "Sharma Ji Comparison", TemplateCategory.INDIAN_COMEDY, "ME: 94% MARKS", "PARENTS: WHAT ABOUT SHARMA JI?", listOf("parents", "desi"), panelColors = listOf(0xFF1F2937, 0xFF7C2D12), primaryBg = 0xFF1F2937, secondaryBg = 0xFF7C2D12, accent = 0xFFFFC312, stickerId = "em_skull"),
        TemplateSpec("tpl_ic_3", "5 Minutes Indian Time", TemplateCategory.INDIAN_COMEDY, "\"ON THE WAY, 5 MINS\"", "STILL IN BATHROOM", listOf("friends", "late"), primaryBg = 0xFF14213D, secondaryBg = 0xFF3A0CA3, accent = 0xFFFCA311, stickerId = "em_laugh"),
        TemplateSpec("tpl_ic_4", "Full Mass Entry", TemplateCategory.INDIAN_COMEDY, "WHEN THE DJ PLAYS", "THAT ONE INTRO BGM", listOf("mass", "cinema"), primaryBg = 0xFF10131F, secondaryBg = 0xFFEA580C, accent = 0xFFFFE066, stickerId = "in_mass"),
        TemplateSpec("tpl_ic_5", "Mom's Magic Search", TemplateCategory.INDIAN_COMEDY, "ME: IT'S NOT THERE", "MOM FINDS IT IN 0.4 SEC", listOf("mom", "home"), primaryBg = 0xFF1E1B4B, secondaryBg = 0xFFBE185D, accent = 0xFF00D2FF, stickerId = "em_mindblown"),
        TemplateSpec("tpl_ic_6", "Auto Meter Logic", TemplateCategory.INDIAN_COMEDY, "ASKING AUTO FOR 1 KM", "METER NOT WORKING BHAIYA", listOf("street", "desi"), primaryBg = 0xFF111827, secondaryBg = 0xFF047857, accent = 0xFFFFD43B, stickerId = "rx_bruh"),

        // TELUGU MEMES (6)
        TemplateSpec("tpl_te_1", "Mass Dialogue Punch", TemplateCategory.TELUGU, "ఇది మామూలు విషయం కాదు", "పూర్తిగా మారిపోయింది సీన్!", listOf("telugu", "mass"), lang = "TE", fontId = "noto_sans_telugu", primaryBg = 0xFF111827, secondaryBg = 0xFF7C3AED, accent = 0xFFFFD43B, stickerId = "in_telugu"),
        TemplateSpec("tpl_te_2", "Monday Telugu Mood", TemplateCategory.TELUGU, "సోమవారం ఆఫీస్ అంటే", "మనసు ఒప్పుకోదు భయ్యా", listOf("telugu", "office"), lang = "TE", fontId = "noto_sans_telugu", drawable = "img_tpl_office_chaos", primaryBg = 0xFF1E1B4B, secondaryBg = 0xFF0F172A, accent = 0xFF00D2FF),
        TemplateSpec("tpl_te_3", "Friend Trip Plan", TemplateCategory.TELUGU, "గోవా ప్లాన్ వేసినప్పుడు", "బడ్జెట్ చూసిన తర్వాత", listOf("telugu", "friends"), lang = "TE", fontId = "noto_sans_telugu", panelColors = listOf(0xFF065F46, 0xFF991B1B), primaryBg = 0xFF065F46, secondaryBg = 0xFF991B1B, accent = 0xFFFFE066, stickerId = "em_cry"),
        TemplateSpec("tpl_te_4", "Biryani Emotion", TemplateCategory.TELUGU, "సండే అంటే చాలు", "హైదరాబాద్ బిర్యానీ తప్పదు", listOf("telugu", "food"), lang = "TE", fontId = "noto_sans_telugu", primaryBg = 0xFF451A03, secondaryBg = 0xFFD97706, accent = 0xFFFFF3B0, stickerId = "em_fire"),
        TemplateSpec("tpl_te_5", "Exam Night Telugu", TemplateCategory.TELUGU, "రేపు ఎగ్జామ్ ఉంది", "సిలబస్ ఈరోజే తెరిచా!", listOf("telugu", "student"), lang = "TE", fontId = "noto_sans_telugu", primaryBg = 0xFF1E293B, secondaryBg = 0xFFBE123C, accent = 0xFF38BDF8, stickerId = "ff_panic"),
        TemplateSpec("tpl_te_6", "Super Hit Vibe", TemplateCategory.TELUGU, "మన గ్యాంగ్ కలిస్తే", "నవ్వులే నవ్వులు!", listOf("telugu", "squad"), lang = "TE", fontId = "noto_sans_telugu", primaryBg = 0xFF0E7490, secondaryBg = 0xFF4C1D95, accent = 0xFFFFD43B, stickerId = "in_mass"),

        // HINDI MEMES (6)
        TemplateSpec("tpl_hi_1", "Sahi Pakde Hain", TemplateCategory.HINDI, "जब दोस्त कहे भाई पैसा नहीं", "और अगले दिन नया फोन ले!", listOf("hindi", "comedy"), lang = "HI", fontId = "noto_sans_devanagari", primaryBg = 0xFF1E1B4B, secondaryBg = 0xFF6D28D9, accent = 0xFFFFD43B, stickerId = "in_hindi"),
        TemplateSpec("tpl_hi_2", "Monday Morning Hindi", TemplateCategory.HINDI, "सुबह 9 बजे की मीटिंग", "दिमाग अभी भी रविवार में है", listOf("hindi", "office"), lang = "HI", fontId = "noto_sans_devanagari", drawable = "img_tpl_office_chaos", primaryBg = 0xFF0F172A, secondaryBg = 0xFF312E81, accent = 0xFFFF9F1C),
        TemplateSpec("tpl_hi_3", "Exam Squad Hindi", TemplateCategory.HINDI, "पूरी किताब बाकी है भाई", "पर कॉन्फिडेंस पूरा हाई है!", listOf("hindi", "student"), lang = "HI", fontId = "noto_sans_devanagari", primaryBg = 0xFF111827, secondaryBg = 0xFF0D9488, accent = 0xFFFFE066, stickerId = "em_shades"),
        TemplateSpec("tpl_hi_4", "Chai Aur Gup", TemplateCategory.HINDI, "शाम की चाय और यारों का साथ", "सब टेंशन हो जाए गायब!", listOf("hindi", "chai"), lang = "HI", fontId = "noto_sans_devanagari", primaryBg = 0xFF431407, secondaryBg = 0xFFEA580C, accent = 0xFFFFD43B, stickerId = "in_chai"),
        TemplateSpec("tpl_hi_5", "Salary Day Gone", TemplateCategory.HINDI, "तारीख 1: करोड़पति वाइब्स", "तारीख 5: बस भाई दुआ चाहिए", listOf("hindi", "money"), lang = "HI", fontId = "noto_sans_devanagari", panelColors = listOf(0xFF047857, 0xFF9F1239), primaryBg = 0xFF047857, secondaryBg = 0xFF9F1239, accent = 0xFFFFE066, stickerId = "em_cry"),
        TemplateSpec("tpl_hi_6", "IPL Last Over", TemplateCategory.HINDI, "आखिरी ओवर और 12 रन बाकी", "दिल की धड़कन 200 पार!", listOf("hindi", "cricket"), lang = "HI", fontId = "noto_sans_devanagari", drawable = "img_tpl_cricket_hype", primaryBg = 0xFF0C1445, secondaryBg = 0xFF1D4ED8, accent = 0xFFFFD43B),

        // OFFICE (6)
        TemplateSpec("tpl_of_1", "Coffee Survival Mode", TemplateCategory.OFFICE, "9:00 AM STANDUP", "DON'T TALK BEFORE MUG #2", listOf("coffee", "work"), drawable = "img_tpl_office_chaos", primaryBg = 0xFF1B1F3B, secondaryBg = 0xFF432818, accent = 0xFFFFC312),
        TemplateSpec("tpl_of_2", "Could Be An Email", TemplateCategory.OFFICE, "60-MINUTE MEETING", "SUMMARY: \"LET'S CIRCLE BACK\"", listOf("meeting", "corporate"), primaryBg = 0xFF0F172A, secondaryBg = 0xFF1E3A8A, accent = 0xFF38BDF8, stickerId = "ff_melt"),
        TemplateSpec("tpl_of_3", "Friday 5:59 PM", TemplateCategory.OFFICE, "MANAGER: \"QUICK TASK\"", "MY LAPTOP: ALREADY SHUT", listOf("friday", "wfh"), primaryBg = 0xFF1E293B, secondaryBg = 0xFF059669, accent = 0xFFFFE066, stickerId = "em_shades"),
        TemplateSpec("tpl_of_4", "Production Deploy", TemplateCategory.OFFICE, "FIXING 1 BUG", "CREATING 14 NEW ONES", listOf("coding", "tech"), panelColors = listOf(0xFF0F172A, 0xFF7F1D1D), primaryBg = 0xFF0F172A, secondaryBg = 0xFF7F1D1D, accent = 0xFF22D3EE, stickerId = "em_fire"),
        TemplateSpec("tpl_of_5", "Camera Off Energy", TemplateCategory.OFFICE, "MIC: MUTED", "REACTING LIKE A COMEDIAN", listOf("zoom", "wfh"), primaryBg = 0xFF1E1B4B, secondaryBg = 0xFF3730A3, accent = 0xFF00D2FF, stickerId = "em_laugh"),
        TemplateSpec("tpl_of_6", "Deadline Sprint", TemplateCategory.OFFICE, "DUE IN 2 WEEKS: CHILL", "DUE IN 2 HOURS: ROCKET MODE", listOf("deadline", "work"), primaryBg = 0xFF27272A, secondaryBg = 0xFFC2410C, accent = 0xFFFFD43B, stickerId = "dc_zap"),

        // STUDENT (5)
        TemplateSpec("tpl_st_1", "Backbencher Logic", TemplateCategory.STUDENT, "FIRST BENCH: NOTES", "LAST BENCH: MEME IDEAS", listOf("college", "school"), panelColors = listOf(0xFF1E3A5F, 0xFF5B21B6), primaryBg = 0xFF1E3A5F, secondaryBg = 0xFF5B21B6, accent = 0xFFFFD43B, stickerId = "em_shades"),
        TemplateSpec("tpl_st_2", "Night Before Exam", TemplateCategory.STUDENT, "STUDYING 12 CHAPTERS", "IN 12 MINUTES FLAT", listOf("exam", "study"), primaryBg = 0xFF172554, secondaryBg = 0xFF9D174D, accent = 0xFF38BDF8, stickerId = "ff_panic"),
        TemplateSpec("tpl_st_3", "Attendance 74%", TemplateCategory.STUDENT, "ATTENDANCE: 74.9%", "HEARTBEAT: 180 BPM", listOf("college", "attendance"), primaryBg = 0xFF111827, secondaryBg = 0xFFB91C1C, accent = 0xFFFFE066, stickerId = "dc_warn"),
        TemplateSpec("tpl_st_4", "Group Project Reality", TemplateCategory.STUDENT, "4 PEOPLE IN GROUP", "1 PERSON DOING EVERYTHING", listOf("project", "team"), primaryBg = 0xFF0F172A, secondaryBg = 0xFF0E7490, accent = 0xFF00D2FF, stickerId = "em_clown"),
        TemplateSpec("tpl_st_5", "Calculator Check", TemplateCategory.STUDENT, "CHECKING 2 + 2 = 4", "THREE TIMES IN EXAM HALL", listOf("math", "exam"), primaryBg = 0xFF1E293B, secondaryBg = 0xFF4338CA, accent = 0xFFFFD43B, stickerId = "ff_think"),

        // GAMING (5)
        TemplateSpec("tpl_gm_1", "999 Ping Tragedy", TemplateCategory.GAMING, "ABOUT TO CLUTCH 1V4", "PING: 999 MS", listOf("fps", "lag"), primaryBg = 0xFF090D16, secondaryBg = 0xFF7C3AED, accent = 0xFF00D2FF, stickerId = "gm_lag"),
        TemplateSpec("tpl_gm_2", "One More Match", TemplateCategory.GAMING, "11:00 PM: LAST MATCH", "4:30 AM: ONE MORE!", listOf("night", "ranked"), primaryBg = 0xFF0B132B, secondaryBg = 0xFF1C2541, accent = 0xFF5BC0BE, stickerId = "gm_pad"),
        TemplateSpec("tpl_gm_3", "Carry The Squad", TemplateCategory.GAMING, "MY BACK AFTER", "CARRYING THE WHOLE TEAM", listOf("squad", "mvp"), primaryBg = 0xFF1A1423, secondaryBg = 0xFF6C5CE7, accent = 0xFFFFD43B, stickerId = "gm_mvp"),
        TemplateSpec("tpl_gm_4", "Instant Karma", TemplateCategory.GAMING, "EMOTING TOO EARLY", "GETTING ELIMINATED", listOf("karma", "fail"), panelColors = listOf(0xFF0F766E, 0xFF991B1B), primaryBg = 0xFF0F766E, secondaryBg = 0xFF991B1B, accent = 0xFFFFE066, stickerId = "gm_noob"),
        TemplateSpec("tpl_gm_5", "Victory Royale", TemplateCategory.GAMING, "CLEANEST CLUTCH", "GG WP EZ!", listOf("win", "clutch"), primaryBg = 0xFF022C22, secondaryBg = 0xFF059669, accent = 0xFFFFE066, stickerId = "gm_clutch"),

        // LOVE & FRIENDSHIP (5)
        TemplateSpec("tpl_lf_1", "Zero Filter Besties", TemplateCategory.LOVE_FRIENDSHIP, "NORMAL FRIENDS: NICE!", "BESTIES: ROASTS 24/7", listOf("bestie", "friends"), primaryBg = 0xFF2D1B4E, secondaryBg = 0xFFDB2777, accent = 0xFFFFE066, stickerId = "lv_hug"),
        TemplateSpec("tpl_lf_2", "Reply Speed Test", TemplateCategory.LOVE_FRIENDSHIP, "ME: REPLIED IN 0.2 SEC", "THEM: SEEN 4 HOURS AGO", listOf("crush", "chat"), panelColors = listOf(0xFF312E81, 0xFF831843), primaryBg = 0xFF312E81, secondaryBg = 0xFF831843, accent = 0xFF00D2FF, stickerId = "lv_broken"),
        TemplateSpec("tpl_lf_3", "Core Memory Vibe", TemplateCategory.LOVE_FRIENDSHIP, "THAT RANDOM LATE NIGHT", "WITH THE RIGHT PEOPLE", listOf("wholesome", "vibe"), primaryBg = 0xFF0F172A, secondaryBg = 0xFF6D28D9, accent = 0xFFFF9FF3, stickerId = "lv_spark"),
        TemplateSpec("tpl_lf_4", "Food Is Love", TemplateCategory.LOVE_FRIENDSHIP, "LOVE LANGUAGE:", "\"ORDERING EXTRA FRIES\"", listOf("food", "cute"), primaryBg = 0xFF450A0A, secondaryBg = 0xFFEA580C, accent = 0xFFFFD43B, stickerId = "lv_heart"),
        TemplateSpec("tpl_lf_5", "Forever Squad", TemplateCategory.LOVE_FRIENDSHIP, "SAME CHAOS", "EVERY SINGLE YEAR", listOf("squad", "loyalty"), primaryBg = 0xFF1E1B4B, secondaryBg = 0xFF0284C7, accent = 0xFFFFE066, stickerId = "dc_100"),

        // CRICKET & SPORTS (5)
        TemplateSpec("tpl_cs_1", "Last Ball Thriller", TemplateCategory.CRICKET_SPORTS, "1 BALL • 6 TO WIN", "WHOLE STADIUM SILENT", listOf("cricket", "clutch"), drawable = "img_tpl_cricket_hype", primaryBg = 0xFF0A1633, secondaryBg = 0xFF1E3A8A, accent = 0xFFFFD43B),
        TemplateSpec("tpl_cs_2", "Gully Cricket Rule", TemplateCategory.CRICKET_SPORTS, "HIT IT INTO UNCLE'S HOUSE", "YOU ARE OUT + BRING BALL", listOf("gully", "cricket"), primaryBg = 0xFF1E293B, secondaryBg = 0xFF0369A1, accent = 0xFFFFE066, stickerId = "in_cricket"),
        TemplateSpec("tpl_cs_3", "Coach Mode Activated", TemplateCategory.CRICKET_SPORTS, "ME FROM THE SOFA:", "\"SHOULD'VE PLAYED COVER DRIVE\"", listOf("sports", "fan"), primaryBg = 0xFF0F172A, secondaryBg = 0xFF047857, accent = 0xFF38BDF8, stickerId = "ff_nerd"),
        TemplateSpec("tpl_cs_4", "Champion Energy", TemplateCategory.CRICKET_SPORTS, "MATCH DAY VIBES", "BRING HOME THE CUP!", listOf("trophy", "win"), primaryBg = 0xFF1E1B4B, secondaryBg = 0xFFD97706, accent = 0xFFFFF3B0, stickerId = "cb_trophy"),
        TemplateSpec("tpl_cs_5", "Rain Delay Mood", TemplateCategory.CRICKET_SPORTS, "WAITING FOR COVERS OFF", "DLS MATH CONFUSION", listOf("rain", "cricket"), primaryBg = 0xFF0F172A, secondaryBg = 0xFF334155, accent = 0xFF00D2FF, stickerId = "ff_think"),

        // FESTIVALS (5)
        TemplateSpec("tpl_fe_1", "Diwali Lights & Sweets", TemplateCategory.FESTIVALS, "DIET PLAN: CANCELLED", "IT'S FESTIVAL SEASON!", listOf("diwali", "festival"), primaryBg = 0xFF2E1065, secondaryBg = 0xFFD97706, accent = 0xFFFFE066, stickerId = "in_diya"),
        TemplateSpec("tpl_fe_2", "Sankranti Kite Battle", TemplateCategory.FESTIVALS, "ROOFTOP SQUAD READY", "OH! KITE CUT!", listOf("sankranti", "kites"), primaryBg = 0xFF0C4A6E, secondaryBg = 0xFFEA580C, accent = 0xFFFFD43B, stickerId = "dc_sparkle"),
        TemplateSpec("tpl_fe_3", "Holi Color Blast", TemplateCategory.FESTIVALS, "\"JUST A TINY TIKA\"", "TWO MINUTES LATER...", listOf("holi", "color"), primaryBg = 0xFF831843, secondaryBg = 0xFF6D28D9, accent = 0xFF00D2FF, stickerId = "em_laugh"),
        TemplateSpec("tpl_fe_4", "Festival Selfie Time", TemplateCategory.FESTIVALS, "ETHNIC WEAR ON", "100 PHOTOS MINIMUM", listOf("ethnic", "party"), primaryBg = 0xFF3B0764, secondaryBg = 0xFFBE123C, accent = 0xFFFFD43B, stickerId = "dc_crown"),
        TemplateSpec("tpl_fe_5", "New Year Resolutions", TemplateCategory.FESTIVALS, "JAN 1: NEW ME", "JAN 4: SAME ME", listOf("newyear", "funny"), panelColors = listOf(0xFF1E3A8A, 0xFF701A75), primaryBg = 0xFF1E3A8A, secondaryBg = 0xFF701A75, accent = 0xFFFFE066, stickerId = "cb_party"),

        // CELEBRATION (4)
        TemplateSpec("tpl_ce_1", "Birthday Roast Card", TemplateCategory.CELEBRATION, "HAPPY BIRTHDAY LEGEND", "STILL OWING US A TREAT!", listOf("birthday", "treat"), primaryBg = 0xFF312E81, secondaryBg = 0xFFEC4899, accent = 0xFFFFE066, stickerId = "cb_bday"),
        TemplateSpec("tpl_ce_2", "Promotion Big W", TemplateCategory.CELEBRATION, "BIG NEWS ALERT", "TIME TO CELEBRATE!", listOf("promo", "win"), primaryBg = 0xFF064E3B, secondaryBg = 0xFF0284C7, accent = 0xFFFFD43B, stickerId = "cb_champ"),
        TemplateSpec("tpl_ce_3", "Surprise Cake Drop", TemplateCategory.CELEBRATION, "NO AGING ALLOWED", "ONLY LEVELING UP!", listOf("cake", "bday"), primaryBg = 0xFF4C1D95, secondaryBg = 0xFFDB2777, accent = 0xFF00D2FF, stickerId = "cb_cake"),
        TemplateSpec("tpl_ce_4", "Party Mode Activated", TemplateCategory.CELEBRATION, "TONIGHT'S AGENDA:", "100% GOOD VIBES", listOf("party", "night"), primaryBg = 0xFF10131F, secondaryBg = 0xFF6C5CE7, accent = 0xFFFFD43B, stickerId = "cb_party"),

        // SOCIAL MEDIA (5)
        TemplateSpec("tpl_sm_1", "Instagram Reel Cover", TemplateCategory.SOCIAL_MEDIA, "POV: YOU FOUND", "THE PERFECT MEME", listOf("reels", "story"), presetId = "ig_reels", primaryBg = 0xFF0B0E17, secondaryBg = 0xFF6C5CE7, accent = 0xFF00D2FF, stickerId = "dc_sparkle"),
        TemplateSpec("tpl_sm_2", "YouTube Thumbnail Hit", TemplateCategory.SOCIAL_MEDIA, "I TRIED THIS FOR 24H", "EPIC RESULTS!", listOf("youtube", "thumb"), presetId = "yt_thumb", primaryBg = 0xFF111827, secondaryBg = 0xFFDC2626, accent = 0xFFFFE066, stickerId = "em_fire"),
        TemplateSpec("tpl_sm_3", "WhatsApp Status Drop", TemplateCategory.SOCIAL_MEDIA, "DAILY MOOD", "NO CONTEXT NEEDED", listOf("whatsapp", "status"), presetId = "wa_status", primaryBg = 0xFF052E16, secondaryBg = 0xFF0F766E, accent = 0xFFFFD43B, stickerId = "rx_cap"),
        TemplateSpec("tpl_sm_4", "Twitter/X Hot Take", TemplateCategory.SOCIAL_MEDIA, "UNPOPULAR OPINION:", "ADD YOUR TAKE HERE", listOf("quote", "card"), presetId = "ig_portrait", primaryBg = 0xFF0F172A, secondaryBg = 0xFF1E293B, accent = 0xFF38BDF8, stickerId = "sb_dark"),
        TemplateSpec("tpl_sm_5", "LinkedIn Satire Card", TemplateCategory.SOCIAL_MEDIA, "WHAT EATING SAMOSA", "TAUGHT ME ABOUT B2B", listOf("linkedin", "satire"), presetId = "fb_post", primaryBg = 0xFF0A2540, secondaryBg = 0xFF1D4ED8, accent = 0xFF00D2FF, stickerId = "rx_based")
    )

    val builtInTemplates: List<MemeTemplate> = CreatorStyleTemplates.templates + specs.map { spec ->
        MemeTemplate(
            id = spec.id,
            title = spec.title,
            category = spec.category,
            tags = spec.tags,
            languageHint = spec.lang,
            canvasPresetId = spec.presetId,
            previewDrawableName = spec.drawable,
            primaryBgHex = spec.primaryBg,
            secondaryBgHex = spec.secondaryBg,
            accentHex = spec.accent,
            panelColors = spec.panelColors,
            buildDocument = {
                val preset = CanvasPresets.byId(spec.presetId)
                val layers = mutableListOf<MemeLayer>()
                if (spec.stickerId != null) {
                    layers.add(
                        StickerLayer(
                            name = "Sticker",
                            stickerId = spec.stickerId,
                            x = 0.5f,
                            y = 0.5f,
                            scale = 1.25f,
                            baseSizeFraction = 0.24f
                        )
                    )
                }
                if (spec.drawable == null && spec.panelColors.isEmpty()) {
                    layers.add(
                        ShapeLayer(
                            name = "Accent Frame",
                            kind = ShapeKind.ROUNDED_RECT,
                            x = 0.5f,
                            y = 0.5f,
                            widthFraction = 0.88f,
                            heightFraction = 0.84f,
                            fillColorHex = 0x22000000,
                            strokeColorHex = spec.accent,
                            strokeWidthPx = 6f
                        )
                    )
                }
                layers.add(
                    TextLayer(
                        name = "Top Caption",
                        text = spec.top,
                        x = 0.5f,
                        y = if (preset.heightPx > preset.widthPx) 0.16f else 0.14f,
                        fontId = spec.fontId,
                        fontSizePx = if (spec.lang == "EN") 68f else 56f,
                        isAllCaps = spec.lang == "EN",
                        textColorHex = 0xFFFFFFFF,
                        strokeColorHex = 0xFF0A0D14,
                        strokeWidthPx = 10f,
                        shadowEnabled = true,
                        alignment = TextAlignMode.CENTER
                    )
                )
                layers.add(
                    TextLayer(
                        name = "Bottom Caption",
                        text = spec.bottom,
                        x = 0.5f,
                        y = if (preset.heightPx > preset.widthPx) 0.84f else 0.86f,
                        fontId = spec.fontId,
                        fontSizePx = if (spec.lang == "EN") 66f else 54f,
                        isAllCaps = spec.lang == "EN",
                        textColorHex = spec.accent,
                        strokeColorHex = 0xFF0A0D14,
                        strokeWidthPx = 10f,
                        shadowEnabled = true,
                        alignment = TextAlignMode.CENTER
                    )
                )
                ImageProjectDocument(
                    title = spec.title,
                    canvasPresetId = preset.id,
                    canvasWidthPx = preset.widthPx,
                    canvasHeightPx = preset.heightPx,
                    backgroundStyle = BackgroundStyle.GRADIENT_LINEAR,
                    backgroundColorHex = spec.primaryBg,
                    backgroundEndColorHex = spec.secondaryBg,
                    baseDrawableName = spec.drawable,
                    basePanelSplitColors = spec.panelColors,
                    layers = layers
                )
            }
        )
    }
}
