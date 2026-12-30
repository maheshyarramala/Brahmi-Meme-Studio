package com.example.core.generator

import org.json.JSONArray
import org.json.JSONObject
import java.io.File

data class MemeFormatDraftBundle(
    val activeFormat: MemeFormatKind = MemeFormatKind.CHAT,
    val aspectRatio: FormatAspectRatio = FormatAspectRatio.SQUARE,
    val chatConfig: FakeChatConfig = FakeChatConfig(),
    val newsConfig: BreakingNewsConfig = BreakingNewsConfig(),
    val postConfig: SocialPostConfig = SocialPostConfig(),
    val quoteConfig: QuoteCardConfig = QuoteCardConfig(),
    val pollConfig: PollCardConfig = PollCardConfig(),
    val splitConfig: SplitCardConfig = SplitCardConfig()
)

data class NamedFormatPreset<T>(
    val id: String,
    val label: String,
    val lang: String,
    val config: T
)

/**
 * Pure JSON draft persistence and 1-tap regional starter presets for Meme Format Makers.
 * Stores drafts under app-private files/format_drafts.json with zero Room schema changes.
 */
object FormatDraftStore {
    const val DEFAULT_FILE_NAME = "format_drafts.json"

    fun draftFile(filesDir: File): File = File(filesDir, DEFAULT_FILE_NAME)

    fun saveDraft(file: File, bundle: MemeFormatDraftBundle) {
        runCatching {
            file.parentFile?.mkdirs()
            val root = JSONObject().apply {
                put("activeFormat", bundle.activeFormat.name)
                put("aspectRatio", bundle.aspectRatio.name)
                put("chat", encodeChat(bundle.chatConfig))
                put("news", encodeNews(bundle.newsConfig))
                put("post", encodePost(bundle.postConfig))
                put("quote", encodeQuote(bundle.quoteConfig))
                put("poll", encodePoll(bundle.pollConfig))
                put("split", encodeSplit(bundle.splitConfig))
            }
            file.writeText(root.toString())
        }
    }

    fun loadDraft(file: File): MemeFormatDraftBundle? {
        if (!file.exists()) return null
        return runCatching {
            val root = JSONObject(file.readText())
            val active = root.optString("activeFormat")
                .let { name -> MemeFormatKind.entries.firstOrNull { it.name == name } ?: MemeFormatKind.CHAT }
            val ratio = root.optString("aspectRatio")
                .let { name -> FormatAspectRatio.entries.firstOrNull { it.name == name } ?: FormatAspectRatio.SQUARE }
            val chat = root.optJSONObject("chat")?.let { decodeChat(it) } ?: FakeChatConfig()
            val news = root.optJSONObject("news")?.let { decodeNews(it) } ?: BreakingNewsConfig()
            val post = root.optJSONObject("post")?.let { decodePost(it) } ?: SocialPostConfig()
            val quote = root.optJSONObject("quote")?.let { decodeQuote(it) } ?: QuoteCardConfig()
            val poll = root.optJSONObject("poll")?.let { decodePoll(it) } ?: PollCardConfig()
            val split = root.optJSONObject("split")?.let { decodeSplit(it) } ?: SplitCardConfig()
            MemeFormatDraftBundle(active, ratio, chat, news, post, quote, poll, split)
        }.getOrNull()
    }

    fun chatPresets(): List<NamedFormatPreset<FakeChatConfig>> = listOf(
        NamedFormatPreset(
            id = "chat_boss_te",
            label = "Boss vs Employee",
            lang = "TE",
            config = FakeChatConfig(
                theme = ChatTheme.WHATSAPP_DARK,
                contactName = "Boss Garu",
                statusText = "typing...",
                messages = listOf(
                    ChatMessageItem(text = "రేపు ఆఫీస్‌కి వస్తున్నావా?", isOutgoing = false, timeLabel = "10:40 PM"),
                    ChatMessageItem(text = "లేదండి... WFH అని HR కి చెప్పా!", isOutgoing = true, timeLabel = "10:41 PM", readStatus = ChatReadStatus.READ),
                    ChatMessageItem(text = "సరే, కెమెరా ఆన్ చేసి 9AM కాల్‌లోకి రా.", isOutgoing = false, timeLabel = "10:42 PM")
                )
            )
        ),
        NamedFormatPreset(
            id = "chat_mom_hi",
            label = "Mom vs Son",
            lang = "HI",
            config = FakeChatConfig(
                theme = ChatTheme.WHATSAPP_LIGHT,
                contactName = "Mummy Ji",
                statusText = "online",
                messages = listOf(
                    ChatMessageItem(text = "कहाँ है? 10 बज गए!", isOutgoing = false, timeLabel = "10:01 PM"),
                    ChatMessageItem(text = "बस 5 मिनट में पहुँच रहा हूँ", isOutgoing = true, timeLabel = "10:02 PM", readStatus = ChatReadStatus.READ),
                    ChatMessageItem(text = "पिछले 45 मिनट से यही सुन रही हूँ!", isOutgoing = false, timeLabel = "10:03 PM")
                )
            )
        ),
        NamedFormatPreset(
            id = "chat_cricket_en",
            label = "Cricket Roast",
            lang = "EN",
            config = FakeChatConfig(
                theme = ChatTheme.INSTAGRAM_DM,
                contactName = "Cricket Bro",
                statusText = "Active now",
                messages = listOf(
                    ChatMessageItem(text = "Bro we need 48 off 12 balls. Easy win?", isOutgoing = false, timeLabel = "9:55 PM"),
                    ChatMessageItem(text = "Relax, calculator mode is already ON!", isOutgoing = true, timeLabel = "9:56 PM", readStatus = ChatReadStatus.READ),
                    ChatMessageItem(text = "Every single season same dialogue 😭", isOutgoing = false, timeLabel = "9:56 PM")
                )
            )
        )
    )

    fun newsPresets(): List<NamedFormatPreset<BreakingNewsConfig>> = listOf(
        NamedFormatPreset(
            id = "news_monday_en",
            label = "Monday Alert",
            lang = "EN",
            config = BreakingNewsConfig(
                theme = NewsTheme.RED_ALERT,
                channelName = "MEME TV 24×7",
                showLiveBadge = true,
                headline = "BREAKING: Weekend Plans Cancelled Due To Sudden Monday!",
                subHeadline = "Experts advise extra chai and immediate scrolling",
                tickerText = "LIVE UPDATE  •  No work mode detected across all offices  •  Stay strong everyone",
                locationTag = "HYDERABAD"
            )
        ),
        NamedFormatPreset(
            id = "news_chai_hi",
            label = "Chai Crisis",
            lang = "HI",
            config = BreakingNewsConfig(
                theme = NewsTheme.GOLD_SPECIAL,
                channelName = "CHAI NEWS LIVE",
                showLiveBadge = true,
                headline = "बड़ी खबर: शाम की चाय में बिस्कुट टूटकर गिरा!",
                subHeadline = "चम्मच से रेस्क्यू ऑपरेशन जारी, पूरे घर में सन्नाटा",
                tickerText = "SPECIAL REPORT  •  दूसरा बिस्कुट डालने की तैयारी  •  ब्रेकिंग अपडेट",
                locationTag = "DELHI"
            )
        ),
        NamedFormatPreset(
            id = "news_salary_te",
            label = "Salary Alert",
            lang = "TE",
            config = BreakingNewsConfig(
                theme = NewsTheme.BLUE_DESK,
                channelName = "TROLL NEWS 9",
                showLiveBadge = true,
                headline = "బ్రేకింగ్: శాలరీ వచ్చిన 2 గంటల్లోనే ఖాతా ఖాళీ!",
                subHeadline = "EMI మరియు ఫుడ్ యాప్స్‌పై విచారణ కొనసాగుతోంది",
                tickerText = "ALERT  •  అకౌంట్ బ్యాలెన్స్ ₹142 మాత్రమే  •  నెలాఖరు వరకు ధైర్యంగా ఉండండి",
                locationTag = "VIZAG"
            )
        )
    )

    fun postPresets(): List<NamedFormatPreset<SocialPostConfig>> = listOf(
        NamedFormatPreset(
            id = "post_office_te",
            label = "Office Reality",
            lang = "TE",
            config = SocialPostConfig(
                theme = PostTheme.DARK,
                displayName = "Brahmi Official",
                handle = "@brahmi_memes",
                isVerified = true,
                body = "అందరూ సీరియస్‌గా పని చేస్తున్నారు...\nనేను మాత్రం నా కాఫీ కప్పునే చూస్తూ ఉన్నాను. 😅☕",
                timestampLabel = "9:15 PM · Dec 27, 2026",
                repliesCount = "4.2K",
                repostsCount = "18.9K",
                likesCount = "124K"
            )
        ),
        NamedFormatPreset(
            id = "post_desi_hi",
            label = "Desi Mood",
            lang = "HI",
            config = SocialPostConfig(
                theme = PostTheme.DIM,
                displayName = "Meme Pandit",
                handle = "@desi_reality",
                isVerified = true,
                body = "सोचा था आज से जल्दी सोऊँगा...\nफिर मोबाइल ने कहा 'बस एक और रील देख लो' 😂",
                timestampLabel = "1:42 AM · Dec 27, 2026",
                repliesCount = "2.1K",
                repostsCount = "11.4K",
                likesCount = "89K"
            )
        ),
        NamedFormatPreset(
            id = "post_gym_en",
            label = "Monday Gym",
            lang = "EN",
            config = SocialPostConfig(
                theme = PostTheme.LIGHT,
                displayName = "Relatable Bro",
                handle = "@daily_mood",
                isVerified = false,
                body = "Me at 11 PM: Tomorrow I start gym, diet, and reading.\nMe at 8 AM: Who said that? Definitely not me.",
                timestampLabel = "8:10 AM · Dec 27, 2026",
                repliesCount = "1.8K",
                repostsCount = "9.5K",
                likesCount = "67K"
            )
        )
    )

    fun quotePresets(): List<NamedFormatPreset<QuoteCardConfig>> = listOf(
        NamedFormatPreset(
            id = "quote_coffee_te",
            label = "Chai Wisdom",
            lang = "TE",
            config = QuoteCardConfig(
                theme = QuoteTheme.DARK_GOLD,
                badgeText = "IMPORTANT NOTICE",
                quoteText = "కష్టం వచ్చినప్పుడు భయపడకు...\nముందు కాఫీ తాగు, తర్వాత చూద్దాం.",
                authorText = "Senior Philosopher",
                footerTag = "@daily_wisdom"
            )
        ),
        NamedFormatPreset(
            id = "quote_monday_hi",
            label = "Monday Truth",
            lang = "HI",
            config = QuoteCardConfig(
                theme = QuoteTheme.CRIMSON_BOLD,
                badgeText = "PUBLIC NOTICE",
                quoteText = "संडे की शाम और सोमवार की सुबह...\nदोनों ही दिल को दुख देते हैं।",
                authorText = "Office Survivors Club",
                footerTag = "@chai_mood"
            )
        ),
        NamedFormatPreset(
            id = "quote_plan_en",
            label = "Life Advice",
            lang = "EN",
            config = QuoteCardConfig(
                theme = QuoteTheme.CREAM_PAPER,
                badgeText = "REALITY CHECK",
                quoteText = "My brain has 47 tabs open.\n12 are frozen, and I have no idea where the music is coming from.",
                authorText = "Anonymous Thinker",
                footerTag = "@meme_notes"
            )
        )
    )

    fun pollPresets(): List<NamedFormatPreset<PollCardConfig>> = listOf(
        NamedFormatPreset(
            id = "poll_chai_te",
            label = "Chai vs Sleep",
            lang = "TE",
            config = PollCardConfig(
                theme = PollTheme.MIDNIGHT,
                badgeText = "LIVE POLL",
                questionText = "ఆదివారం సాయంత్రం బెస్ట్ ప్లాన్ ఏది?",
                optionAText = "వేడి చాయ్ + బజ్జీలు",
                optionBText = "బ్లాంకెట్ వేసి మళ్ళీ నిద్ర",
                optionAPercent = 68,
                totalVotesLabel = "21.4K votes",
                footerTag = "@meme_polls"
            )
        ),
        NamedFormatPreset(
            id = "poll_wfh_hi",
            label = "WFH vs Office",
            lang = "HI",
            config = PollCardConfig(
                theme = PollTheme.SUNSET,
                badgeText = "HOT DEBATE",
                questionText = "सुबह 9 बजे सबसे ज़्यादा मुश्किल क्या है?",
                optionAText = "बेड से उठना",
                optionBText = "ऑफिस कॉल जॉइन करना",
                optionAPercent = 54,
                totalVotesLabel = "32.1K votes",
                footerTag = "@desi_polls"
            )
        ),
        NamedFormatPreset(
            id = "poll_weekend_en",
            label = "Weekend Vibe",
            lang = "EN",
            config = PollCardConfig(
                theme = PollTheme.LIGHT_CARD,
                badgeText = "QUICK POLL",
                questionText = "Which weekend feels shorter?",
                optionAText = "Saturday afternoon",
                optionBText = "Sunday entire day",
                optionAPercent = 27,
                totalVotesLabel = "18.9K votes",
                footerTag = "@daily_votes"
            )
        )
    )

    fun splitPresets(): List<NamedFormatPreset<SplitCardConfig>> = listOf(
        NamedFormatPreset(
            id = "split_expectation_en",
            label = "Expect vs Real",
            lang = "EN",
            config = SplitCardConfig(
                orientation = SplitOrientation.SIDE_BY_SIDE,
                headerText = "EXPECTATION vs REALITY",
                leftLabel = "PLAN",
                rightLabel = "REALITY",
                accentHex = 0xFFFFD43BL.toInt(),
                footerTag = "@meme_studio"
            )
        ),
        NamedFormatPreset(
            id = "split_salary_te",
            label = "Salary Day",
            lang = "TE",
            config = SplitCardConfig(
                orientation = SplitOrientation.SIDE_BY_SIDE,
                headerText = "జీతం వచ్చిన రోజు vs 5 రోజుల తర్వాత",
                leftLabel = "DAY 1",
                rightLabel = "DAY 5",
                accentHex = 0xFF00E676L.toInt(),
                footerTag = "@troll_memes"
            )
        ),
        NamedFormatPreset(
            id = "split_monday_hi",
            label = "Sun vs Mon",
            lang = "HI",
            config = SplitCardConfig(
                orientation = SplitOrientation.TOP_BOTTOM,
                headerText = "संडे मूड vs मंडे मूड",
                leftLabel = "SUNDAY",
                rightLabel = "MONDAY",
                accentHex = 0xFFFF7043L.toInt(),
                footerTag = "@chai_memes"
            )
        )
    )

    private fun encodeChat(c: FakeChatConfig): JSONObject = JSONObject().apply {
        put("theme", c.theme.name)
        put("contactName", c.contactName)
        put("statusText", c.statusText)
        put("avatarPath", c.avatarPath ?: JSONObject.NULL)
        put("messages", JSONArray().apply {
            c.messages.forEach { m ->
                put(JSONObject().apply {
                    put("id", m.id)
                    put("text", m.text)
                    put("isOutgoing", m.isOutgoing)
                    put("timeLabel", m.timeLabel)
                    put("readStatus", m.readStatus.name)
                    put("kind", m.kind.name)
                    put("imagePath", m.imagePath ?: JSONObject.NULL)
                })
            }
        })
    }

    private fun decodeChat(o: JSONObject): FakeChatConfig {
        val theme = o.optString("theme").let { n -> ChatTheme.entries.firstOrNull { it.name == n } ?: ChatTheme.WHATSAPP_DARK }
        val msgsArr = o.optJSONArray("messages")
        val msgs = mutableListOf<ChatMessageItem>()
        if (msgsArr != null) {
            for (i in 0 until msgsArr.length()) {
                val m = msgsArr.optJSONObject(i) ?: continue
                val status = m.optString("readStatus").let { n -> ChatReadStatus.entries.firstOrNull { it.name == n } ?: ChatReadStatus.READ }
                val kind = m.optString("kind").let { n -> ChatMessageKind.entries.firstOrNull { it.name == n } ?: ChatMessageKind.TEXT }
                msgs.add(
                    ChatMessageItem(
                        id = m.optString("id").ifBlank { "msg_$i" },
                        text = m.optString("text"),
                        isOutgoing = m.optBoolean("isOutgoing"),
                        timeLabel = m.optString("timeLabel", "10:42 PM"),
                        readStatus = status,
                        kind = kind,
                        imagePath = if (m.isNull("imagePath")) null else m.optString("imagePath").ifBlank { null }
                    )
                )
            }
        }
        return FakeChatConfig(
            theme = theme,
            contactName = o.optString("contactName", "Brahmi Anna"),
            statusText = o.optString("statusText", "online"),
            avatarPath = if (o.isNull("avatarPath")) null else o.optString("avatarPath").ifBlank { null },
            messages = msgs
        )
    }

    private fun encodeNews(n: BreakingNewsConfig): JSONObject = JSONObject().apply {
        put("theme", n.theme.name)
        put("channelName", n.channelName)
        put("showLiveBadge", n.showLiveBadge)
        put("headline", n.headline)
        put("subHeadline", n.subHeadline)
        put("tickerText", n.tickerText)
        put("backgroundImagePath", n.backgroundImagePath ?: JSONObject.NULL)
        put("locationTag", n.locationTag)
    }

    private fun decodeNews(o: JSONObject): BreakingNewsConfig {
        val theme = o.optString("theme").let { n -> NewsTheme.entries.firstOrNull { it.name == n } ?: NewsTheme.RED_ALERT }
        return BreakingNewsConfig(
            theme = theme,
            channelName = o.optString("channelName", "MEME TV 24×7"),
            showLiveBadge = o.optBoolean("showLiveBadge", true),
            headline = o.optString("headline"),
            subHeadline = o.optString("subHeadline"),
            tickerText = o.optString("tickerText"),
            backgroundImagePath = if (o.isNull("backgroundImagePath")) null else o.optString("backgroundImagePath").ifBlank { null },
            locationTag = o.optString("locationTag", "HYDERABAD")
        )
    }

    private fun encodePost(p: SocialPostConfig): JSONObject = JSONObject().apply {
        put("theme", p.theme.name)
        put("displayName", p.displayName)
        put("handle", p.handle)
        put("isVerified", p.isVerified)
        put("avatarPath", p.avatarPath ?: JSONObject.NULL)
        put("attachedImagePath", p.attachedImagePath ?: JSONObject.NULL)
        put("body", p.body)
        put("timestampLabel", p.timestampLabel)
        put("repliesCount", p.repliesCount)
        put("repostsCount", p.repostsCount)
        put("likesCount", p.likesCount)
    }

    private fun decodePost(o: JSONObject): SocialPostConfig {
        val theme = o.optString("theme").let { n -> PostTheme.entries.firstOrNull { it.name == n } ?: PostTheme.DARK }
        return SocialPostConfig(
            theme = theme,
            displayName = o.optString("displayName", "Brahmi Official"),
            handle = o.optString("handle", "@brahmi_memes"),
            isVerified = o.optBoolean("isVerified", true),
            avatarPath = if (o.isNull("avatarPath")) null else o.optString("avatarPath").ifBlank { null },
            attachedImagePath = if (o.isNull("attachedImagePath")) null else o.optString("attachedImagePath").ifBlank { null },
            body = o.optString("body"),
            timestampLabel = o.optString("timestampLabel"),
            repliesCount = o.optString("repliesCount", "4.2K"),
            repostsCount = o.optString("repostsCount", "18.9K"),
            likesCount = o.optString("likesCount", "124K")
        )
    }

    private fun encodeQuote(q: QuoteCardConfig): JSONObject = JSONObject().apply {
        put("theme", q.theme.name)
        put("badgeText", q.badgeText)
        put("quoteText", q.quoteText)
        put("authorText", q.authorText)
        put("footerTag", q.footerTag)
        put("showQuoteMark", q.showQuoteMark)
        put("backgroundImagePath", q.backgroundImagePath ?: JSONObject.NULL)
    }

    private fun decodeQuote(o: JSONObject): QuoteCardConfig {
        val theme = o.optString("theme").let { n -> QuoteTheme.entries.firstOrNull { it.name == n } ?: QuoteTheme.DARK_GOLD }
        return QuoteCardConfig(
            theme = theme,
            badgeText = o.optString("badgeText", "IMPORTANT NOTICE"),
            quoteText = o.optString("quoteText"),
            authorText = o.optString("authorText"),
            footerTag = o.optString("footerTag"),
            showQuoteMark = o.optBoolean("showQuoteMark", true),
            backgroundImagePath = if (o.isNull("backgroundImagePath")) null else o.optString("backgroundImagePath").ifBlank { null }
        )
    }

    private fun encodePoll(p: PollCardConfig): JSONObject = JSONObject().apply {
        put("theme", p.theme.name)
        put("badgeText", p.badgeText)
        put("questionText", p.questionText)
        put("optionAText", p.optionAText)
        put("optionBText", p.optionBText)
        put("optionCText", p.optionCText)
        put("optionDText", p.optionDText)
        put("optionCount", p.optionCount.coerceIn(2, 4))
        put("optionAPercent", p.optionAPercent.coerceIn(0, 100))
        put("optionBPercent", p.optionBPercent.coerceIn(0, 100))
        put("optionCPercent", p.optionCPercent.coerceIn(0, 100))
        put("optionDPercent", p.optionDPercent.coerceIn(0, 100))
        put("authorName", p.authorName)
        put("authorAvatarPath", p.authorAvatarPath ?: JSONObject.NULL)
        put("totalVotesLabel", p.totalVotesLabel)
        put("footerTag", p.footerTag)
    }

    private fun decodePoll(o: JSONObject): PollCardConfig {
        val theme = o.optString("theme").let { n -> PollTheme.entries.firstOrNull { it.name == n } ?: PollTheme.MIDNIGHT }
        val pctA = o.optInt("optionAPercent", 64).coerceIn(0, 100)
        return PollCardConfig(
            theme = theme,
            badgeText = o.optString("badgeText", "LIVE POLL"),
            questionText = o.optString("questionText"),
            optionAText = o.optString("optionAText"),
            optionBText = o.optString("optionBText"),
            optionCText = o.optString("optionCText", "Pretend Wi-Fi is down"),
            optionDText = o.optString("optionDText", "Order biryani first"),
            optionCount = o.optInt("optionCount", 2).coerceIn(2, 4),
            optionAPercent = pctA,
            optionBPercent = o.optInt("optionBPercent", 100 - pctA).coerceIn(0, 100),
            optionCPercent = o.optInt("optionCPercent", 0).coerceIn(0, 100),
            optionDPercent = o.optInt("optionDPercent", 0).coerceIn(0, 100),
            authorName = o.optString("authorName", ""),
            authorAvatarPath = if (o.isNull("authorAvatarPath")) null else o.optString("authorAvatarPath").ifBlank { null },
            totalVotesLabel = o.optString("totalVotesLabel", "14.8K votes"),
            footerTag = o.optString("footerTag", "@meme_polls")
        )
    }

    private fun encodeSplit(s: SplitCardConfig): JSONObject = JSONObject().apply {
        put("orientation", s.orientation.name)
        put("headerText", s.headerText)
        put("leftLabel", s.leftLabel)
        put("rightLabel", s.rightLabel)
        put("leftImagePath", s.leftImagePath ?: JSONObject.NULL)
        put("rightImagePath", s.rightImagePath ?: JSONObject.NULL)
        put("leftZoom", s.leftZoom.toDouble())
        put("leftPanX", s.leftPanX.toDouble())
        put("leftPanY", s.leftPanY.toDouble())
        put("rightZoom", s.rightZoom.toDouble())
        put("rightPanX", s.rightPanX.toDouble())
        put("rightPanY", s.rightPanY.toDouble())
        put("dividerWidthDp", s.dividerWidthDp.toDouble())
        put("dividerColorHex", s.dividerColorHex)
        put("labelPlacement", s.labelPlacement.name)
        put("accentHex", s.accentHex)
        put("footerTag", s.footerTag)
    }

    private fun decodeSplit(o: JSONObject): SplitCardConfig {
        val orientation = o.optString("orientation").let { n ->
            SplitOrientation.entries.firstOrNull { it.name == n } ?: SplitOrientation.SIDE_BY_SIDE
        }
        val labelPlacement = o.optString("labelPlacement").let { n ->
            SplitLabelPlacement.entries.firstOrNull { it.name == n } ?: SplitLabelPlacement.BOTTOM
        }
        return SplitCardConfig(
            orientation = orientation,
            headerText = o.optString("headerText", "EXPECTATION vs REALITY"),
            leftLabel = o.optString("leftLabel", "BEFORE"),
            rightLabel = o.optString("rightLabel", "AFTER"),
            leftImagePath = if (o.isNull("leftImagePath")) null else o.optString("leftImagePath").ifBlank { null },
            rightImagePath = if (o.isNull("rightImagePath")) null else o.optString("rightImagePath").ifBlank { null },
            leftZoom = o.optDouble("leftZoom", 1.0).toFloat().coerceIn(1f, 4f),
            leftPanX = o.optDouble("leftPanX", 0.0).toFloat().coerceIn(-1f, 1f),
            leftPanY = o.optDouble("leftPanY", 0.0).toFloat().coerceIn(-1f, 1f),
            rightZoom = o.optDouble("rightZoom", 1.0).toFloat().coerceIn(1f, 4f),
            rightPanX = o.optDouble("rightPanX", 0.0).toFloat().coerceIn(-1f, 1f),
            rightPanY = o.optDouble("rightPanY", 0.0).toFloat().coerceIn(-1f, 1f),
            dividerWidthDp = o.optDouble("dividerWidthDp", 14.0).toFloat().coerceIn(0f, 44f),
            dividerColorHex = o.optInt("dividerColorHex", 0xFF0A0D14L.toInt()),
            labelPlacement = labelPlacement,
            accentHex = o.optInt("accentHex", 0xFFFFD43BL.toInt()),
            footerTag = o.optString("footerTag", "@meme_studio")
        )
    }
}
