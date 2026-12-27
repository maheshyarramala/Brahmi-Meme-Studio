package com.example.core.generator

import org.json.JSONArray
import org.json.JSONObject
import java.io.File

data class MemeFormatDraftBundle(
    val activeFormat: MemeFormatKind = MemeFormatKind.CHAT,
    val chatConfig: FakeChatConfig = FakeChatConfig(),
    val newsConfig: BreakingNewsConfig = BreakingNewsConfig(),
    val postConfig: SocialPostConfig = SocialPostConfig()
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
                put("chat", encodeChat(bundle.chatConfig))
                put("news", encodeNews(bundle.newsConfig))
                put("post", encodePost(bundle.postConfig))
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
            val chat = root.optJSONObject("chat")?.let { decodeChat(it) } ?: FakeChatConfig()
            val news = root.optJSONObject("news")?.let { decodeNews(it) } ?: BreakingNewsConfig()
            val post = root.optJSONObject("post")?.let { decodePost(it) } ?: SocialPostConfig()
            MemeFormatDraftBundle(active, chat, news, post)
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
                msgs.add(
                    ChatMessageItem(
                        id = m.optString("id").ifBlank { "msg_$i" },
                        text = m.optString("text"),
                        isOutgoing = m.optBoolean("isOutgoing"),
                        timeLabel = m.optString("timeLabel", "10:42 PM"),
                        readStatus = status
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
}
