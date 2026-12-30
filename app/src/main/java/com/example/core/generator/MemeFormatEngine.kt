package com.example.core.generator

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.net.Uri
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import com.example.core.common.newId
import com.example.core.typography.FontCatalog
import com.example.domain.model.AppFont
import kotlin.math.max
import kotlin.math.min

enum class MemeFormatKind(val label: String) {
    CHAT("Fake Chat"),
    NEWS("Breaking News"),
    POST("Tweet Card"),
    QUOTE("Quote Card"),
    POLL("Poll Card"),
    SPLIT("Before/After")
}

enum class FormatAspectRatio(
    val label: String,
    val shortLabel: String,
    val previewW: Int,
    val previewH: Int,
    val exportW: Int,
    val exportH: Int
) {
    SQUARE("1:1 Feed", "1:1", 720, 720, 1080, 1080),
    PORTRAIT("4:5 IG", "4:5", 720, 900, 1080, 1350),
    STORY("9:16 Story", "9:16", 540, 960, 1080, 1920)
}

enum class ChatTheme(val label: String) {
    WHATSAPP_DARK("WA Dark"),
    WHATSAPP_LIGHT("WA Light"),
    INSTAGRAM_DM("IG DM"),
    SMS_BLUE("SMS")
}

enum class ChatReadStatus(val label: String) {
    SENT("1 tick"),
    DELIVERED("2 ticks"),
    READ("Blue")
}

enum class ChatMessageKind(val label: String) {
    TEXT("Text"),
    DATE_DIVIDER("Date"),
    TYPING("Typing…"),
    PHOTO("Photo")
}

data class ChatMessageItem(
    val id: String = newId("msg"),
    val text: String,
    val isOutgoing: Boolean,
    val timeLabel: String = "10:42 PM",
    val readStatus: ChatReadStatus = ChatReadStatus.READ,
    val kind: ChatMessageKind = ChatMessageKind.TEXT,
    val imagePath: String? = null
)

data class FakeChatConfig(
    val theme: ChatTheme = ChatTheme.WHATSAPP_DARK,
    val contactName: String = "Brahmi Anna",
    val statusText: String = "online",
    val avatarPath: String? = null,
    val messages: List<ChatMessageItem> = listOf(
        ChatMessageItem(text = "TODAY", isOutgoing = false, timeLabel = "", kind = ChatMessageKind.DATE_DIVIDER),
        ChatMessageItem(text = "రేపు ఆఫీస్‌కి వస్తున్నావా?", isOutgoing = false, timeLabel = "10:40 PM"),
        ChatMessageItem(text = "ఎందుకు రాను... WFH అని మేనేజర్‌కి చెప్పా!", isOutgoing = true, timeLabel = "10:41 PM", readStatus = ChatReadStatus.READ),
        ChatMessageItem(text = "Bro నేను మీ మేనేజర్ నే మాట్లాడుతున్నా!", isOutgoing = false, timeLabel = "10:42 PM")
    )
)

enum class NewsTheme(val label: String, val primaryHex: Int, val accentHex: Int) {
    RED_ALERT("Red Alert", 0xFFD91E2AL.toInt(), 0xFFFFD43BL.toInt()),
    BLUE_DESK("Blue Desk", 0xFF0A4EB8L.toInt(), 0xFF00D2FFL.toInt()),
    GOLD_SPECIAL("Gold Prime", 0xFF9C5D00L.toInt(), 0xFFFFE066L.toInt())
}

data class BreakingNewsConfig(
    val theme: NewsTheme = NewsTheme.RED_ALERT,
    val channelName: String = "MEME TV 24×7",
    val showLiveBadge: Boolean = true,
    val headline: String = "BREAKING: Weekend Plans Cancelled Due To Sudden Monday!",
    val subHeadline: String = "Experts advise extra chai and immediate scrolling",
    val tickerText: String = "LIVE UPDATE  •  ట్రాఫిక్ అప్డేట్: మైండ్ ఇంకా సండే లోనే ఉంది  •  No work mode detected",
    val backgroundImagePath: String? = null,
    val locationTag: String = "HYDERABAD"
)

enum class PostTheme(val label: String, val bgHex: Int, val fgHex: Int, val mutedHex: Int, val borderHex: Int) {
    DARK("Dark", 0xFF0B0E14L.toInt(), 0xFFFFFFFFL.toInt(), 0xFF8899A6L.toInt(), 0xFF222938L.toInt()),
    DIM("Dim", 0xFF15202BL.toInt(), 0xFFFFFFFFL.toInt(), 0xFF8B98A5L.toInt(), 0xFF2F3B47L.toInt()),
    LIGHT("Light", 0xFFFFFFFFL.toInt(), 0xFF0F1419L.toInt(), 0xFF536471L.toInt(), 0xFFCFD9DEL.toInt())
}

data class SocialPostConfig(
    val theme: PostTheme = PostTheme.DARK,
    val displayName: String = "Brahmi Official",
    val handle: String = "@brahmi_memes",
    val isVerified: Boolean = true,
    val avatarPath: String? = null,
    val attachedImagePath: String? = null,
    val body: String = "అందరూ సీరియస్‌గా పని చేస్తున్నారు...\nనేను మాత్రం నా కాఫీ కప్పునే చూస్తూ ఉన్నాను. 😅☕",
    val timestampLabel: String = "9:15 PM · Dec 27, 2026",
    val repliesCount: String = "4.2K",
    val repostsCount: String = "18.9K",
    val likesCount: String = "124K"
)

enum class QuoteTheme(
    val label: String,
    val bgTopHex: Int,
    val bgBottomHex: Int,
    val accentHex: Int,
    val textHex: Int,
    val mutedHex: Int,
    val borderHex: Int
) {
    DARK_GOLD("Dark Gold", 0xFF0E1118L.toInt(), 0xFF1C1726L.toInt(), 0xFFFFD43BL.toInt(), 0xFFFFFFFFL.toInt(), 0xFFB8C0D4L.toInt(), 0x55FFD43BL.toInt()),
    CREAM_PAPER("Paper", 0xFFFAF3E0L.toInt(), 0xFFF0E4C8L.toInt(), 0xFFC0392BL.toInt(), 0xFF1E1A16L.toInt(), 0xFF6B5E50L.toInt(), 0x551E1A16L.toInt()),
    CRIMSON_BOLD("Notice Red", 0xFFB71C1CL.toInt(), 0xFF4A0E17L.toInt(), 0xFFFFE066L.toInt(), 0xFFFFFFFFL.toInt(), 0xFFF5CBD0L.toInt(), 0x66FFE066L.toInt()),
    CYBER_NEON("Cyber", 0xFF090F24L.toInt(), 0xFF1F1147L.toInt(), 0xFF00E5FFL.toInt(), 0xFFFFFFFFL.toInt(), 0xFFA5B4D4L.toInt(), 0x6600E5FFL.toInt())
}

data class QuoteCardConfig(
    val theme: QuoteTheme = QuoteTheme.DARK_GOLD,
    val badgeText: String = "IMPORTANT NOTICE",
    val quoteText: String = "కష్టం వచ్చినప్పుడు భయపడకు...\nముందు కాఫీ తాగు, తర్వాత చూద్దాం.",
    val authorText: String = "Senior Philosopher",
    val footerTag: String = "@your_handle",
    val showQuoteMark: Boolean = true,
    val backgroundImagePath: String? = null
)

enum class PollTheme(
    val label: String,
    val bgTopHex: Int,
    val bgBottomHex: Int,
    val cardHex: Int,
    val textHex: Int,
    val mutedHex: Int,
    val barAHex: Int,
    val barBHex: Int,
    val trackHex: Int,
    val borderHex: Int
) {
    MIDNIGHT(
        "Midnight",
        0xFF0E1324L.toInt(), 0xFF1D1038L.toInt(), 0xFF182036L.toInt(),
        0xFFFFFFFFL.toInt(), 0xFFA4B0C8L.toInt(),
        0xFF7C4DFFL.toInt(), 0xFF00D2FFL.toInt(), 0xFF28334EL.toInt(), 0x44FFFFFF
    ),
    SUNSET(
        "Sunset",
        0xFF2B102EL.toInt(), 0xFF6E2030L.toInt(), 0xFF241125L.toInt(),
        0xFFFFFFFFL.toInt(), 0xFFE5B8C0L.toInt(),
        0xFFFF6E40L.toInt(), 0xFFFFD54FL.toInt(), 0xFF422139L.toInt(), 0x44FFD54F
    ),
    LIGHT_CARD(
        "Clean Light",
        0xFFEEF2F8L.toInt(), 0xFFDDE6F2L.toInt(), 0xFFFFFFFFL.toInt(),
        0xFF111827L.toInt(), 0xFF64748BL.toInt(),
        0xFF4F46E5L.toInt(), 0xFF0891B2L.toInt(), 0xFFE2E8F0L.toInt(), 0x220F172A
    )
}

data class PollCardConfig(
    val theme: PollTheme = PollTheme.MIDNIGHT,
    val badgeText: String = "LIVE POLL",
    val questionText: String = "Best cure for Monday morning blues?",
    val optionAText: String = "Extra strong chai / coffee",
    val optionBText: String = "Back to sleep immediately",
    val optionCText: String = "Pretend Wi-Fi is down",
    val optionDText: String = "Order biryani first",
    val optionCount: Int = 2,
    val optionAPercent: Int = 64,
    val optionBPercent: Int = 36,
    val optionCPercent: Int = 0,
    val optionDPercent: Int = 0,
    val authorName: String = "",
    val authorAvatarPath: String? = null,
    val totalVotesLabel: String = "14.8K votes",
    val footerTag: String = "@meme_polls"
) {
    fun normalizedPercents(): List<Int> {
        val count = optionCount.coerceIn(2, 4)
        if (count == 2) {
            val a = optionAPercent.coerceIn(0, 100)
            return listOf(a, 100 - a)
        }
        val raw = listOf(
            optionAPercent.coerceAtLeast(0),
            optionBPercent.coerceAtLeast(0),
            optionCPercent.coerceAtLeast(0),
            optionDPercent.coerceAtLeast(0)
        ).take(count)
        val sum = raw.sum()
        if (sum <= 0) {
            val base = 100 / count
            return List(count) { idx -> if (idx == 0) 100 - base * (count - 1) else base }
        }
        val scaled = raw.map { (it * 100) / sum }.toMutableList()
        val diff = 100 - scaled.sum()
        if (diff != 0) scaled[0] = (scaled[0] + diff).coerceIn(0, 100)
        return scaled
    }
}

enum class SplitOrientation(val label: String) {
    SIDE_BY_SIDE("Side / Side"),
    TOP_BOTTOM("Top / Bottom")
}

enum class SplitLabelPlacement(val label: String) {
    BOTTOM("Bottom"),
    TOP("Top"),
    CORNER("Corner")
}

data class SplitCardConfig(
    val orientation: SplitOrientation = SplitOrientation.SIDE_BY_SIDE,
    val headerText: String = "EXPECTATION vs REALITY",
    val leftLabel: String = "BEFORE",
    val rightLabel: String = "AFTER",
    val leftImagePath: String? = null,
    val rightImagePath: String? = null,
    val leftZoom: Float = 1f,
    val leftPanX: Float = 0f,
    val leftPanY: Float = 0f,
    val rightZoom: Float = 1f,
    val rightPanX: Float = 0f,
    val rightPanY: Float = 0f,
    val dividerWidthDp: Float = 14f,
    val dividerColorHex: Int = 0xFF0A0D14L.toInt(),
    val labelPlacement: SplitLabelPlacement = SplitLabelPlacement.BOTTOM,
    val accentHex: Int = 0xFFFFD43BL.toInt(),
    val footerTag: String = "@meme_studio"
)

/**
 * Pure offline Android Canvas renderer for viral social meme formats:
 * Fake WhatsApp/IG/SMS chats, Breaking News lower-thirds, and Tweet/X post cards.
 */
class MemeFormatEngine(private val context: Context) {

    fun renderChat(
        config: FakeChatConfig,
        widthPx: Int = 1080,
        heightPx: Int? = null,
        customFonts: List<AppFont> = emptyList()
    ): Bitmap {
        val w = widthPx.coerceIn(360, 2160)
        val scale = w / 1080f
        val bodyFont = FontCatalog.resolveTypeface(context, "noto_sans_telugu", config.messages.joinToString { it.text }, customFonts, bold = false, italic = false)
        val boldFont = FontCatalog.resolveTypeface(context, "noto_sans_telugu", config.contactName, customFonts, bold = true, italic = false)

        val bgHex: Int
        val headerHex: Int
        val headerFg: Int
        val inBubbleHex: Int
        val inFg: Int
        val outBubbleHex: Int
        val outFg: Int
        val timeInHex: Int
        val timeOutHex: Int
        when (config.theme) {
            ChatTheme.WHATSAPP_DARK -> {
                bgHex = 0xFF0B141AL.toInt(); headerHex = 0xFF1F2C34L.toInt(); headerFg = 0xFFE9EDEF.toInt()
                inBubbleHex = 0xFF202C33L.toInt(); inFg = 0xFFE9EDEF.toInt()
                outBubbleHex = 0xFF005C4BL.toInt(); outFg = 0xFFE9EDEF.toInt()
                timeInHex = 0xFF8696A0L.toInt(); timeOutHex = 0xFF9AC9C0L.toInt()
            }
            ChatTheme.WHATSAPP_LIGHT -> {
                bgHex = 0xFFEFEAE2L.toInt(); headerHex = 0xFF008069L.toInt(); headerFg = Color.WHITE
                inBubbleHex = Color.WHITE; inFg = 0xFF111B21L.toInt()
                outBubbleHex = 0xFFD9FDD3L.toInt(); outFg = 0xFF111B21L.toInt()
                timeInHex = 0xFF667781L.toInt(); timeOutHex = 0xFF567D59L.toInt()
            }
            ChatTheme.INSTAGRAM_DM -> {
                bgHex = 0xFF000000L.toInt(); headerHex = 0xFF0D0D0DL.toInt(); headerFg = Color.WHITE
                inBubbleHex = 0xFF262626L.toInt(); inFg = Color.WHITE
                outBubbleHex = 0xFF5E3BF5L.toInt(); outFg = Color.WHITE
                timeInHex = 0xFF8E8E8EL.toInt(); timeOutHex = 0xFFD2C8FFL.toInt()
            }
            ChatTheme.SMS_BLUE -> {
                bgHex = 0xFFF5F7FAL.toInt(); headerHex = 0xFFFFFFFFL.toInt(); headerFg = 0xFF141820L.toInt()
                inBubbleHex = 0xFFE5E7EBL.toInt(); inFg = 0xFF141820L.toInt()
                outBubbleHex = 0xFF007AFFL.toInt(); outFg = Color.WHITE
                timeInHex = 0xFF6B7280L.toInt(); timeOutHex = 0xFFD8ECFFL.toInt()
            }
        }

        val headerH = 156f * scale
        val bottomPad = 140f * scale
        val sidePad = 36f * scale
        val maxBubbleTextW = (w * 0.66f).toInt().coerceAtLeast(120)
        val photoBubbleW = (w * 0.56f)
        val photoBubbleH = (w * 0.36f)
        val msgPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = bodyFont
            textSize = 38f * scale
        }

        // Measure dynamic canvas height
        val measuredLayouts = config.messages.map { msg ->
            if (msg.kind == ChatMessageKind.TEXT || msg.kind == ChatMessageKind.PHOTO) {
                val txt = if (msg.kind == ChatMessageKind.PHOTO) msg.text.trim() else msg.text.ifBlank { " " }
                if (txt.isNotEmpty()) {
                    StaticLayout.Builder.obtain(txt, 0, txt.length, msgPaint, maxBubbleTextW)
                        .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                        .setLineSpacing(6f * scale, 1f)
                        .setIncludePad(true)
                        .build()
                } else null
            } else null
        }
        val bubbleHeights = config.messages.mapIndexed { idx, msg ->
            when (msg.kind) {
                ChatMessageKind.DATE_DIVIDER -> 54f * scale
                ChatMessageKind.TYPING -> 72f * scale
                ChatMessageKind.PHOTO -> photoBubbleH + (measuredLayouts[idx]?.height ?: 0) + 64f * scale
                ChatMessageKind.TEXT -> (measuredLayouts[idx]?.height ?: 44) + 64f * scale
            }
        }
        val totalMsgsH = bubbleHeights.sum() + (config.messages.size + 1) * 24f * scale
        val naturalH = max((headerH + totalMsgsH + bottomPad).toInt(), (w * 1.10f).toInt()).coerceAtMost(2400)
        val h = if (heightPx != null) max(naturalH, heightPx.coerceIn(480, 2400)) else naturalH

        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.drawColor(bgHex)

        // Subtle wallpaper dots on WhatsApp themes
        if (config.theme == ChatTheme.WHATSAPP_DARK || config.theme == ChatTheme.WHATSAPP_LIGHT) {
            val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (config.theme == ChatTheme.WHATSAPP_DARK) 0x10FFFFFF else 0x10000000
            }
            val step = 64f * scale
            var y = headerH + step * 0.5f
            while (y < h - bottomPad) {
                var x = step * 0.5f
                while (x < w) {
                    canvas.drawCircle(x, y, 4f * scale, dotPaint)
                    x += step
                }
                y += step
            }
        }

        // Header bar
        canvas.drawRect(0f, 0f, w.toFloat(), headerH, Paint().apply { color = headerHex })
        val avatarSize = 86f * scale
        val avatarCx = 104f * scale
        val avatarCy = headerH * 0.52f
        drawCircularAvatar(canvas, config.avatarPath, avatarCx, avatarCy, avatarSize / 2f, config.contactName.take(1).uppercase(), 0xFF7B61FFL.toInt())

        // Back chevron in header
        val chevPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = headerFg
            style = Paint.Style.STROKE
            strokeWidth = 6f * scale
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        val backPath = Path().apply {
            moveTo(48f * scale, avatarCy - 18f * scale)
            lineTo(30f * scale, avatarCy)
            lineTo(48f * scale, avatarCy + 18f * scale)
        }
        canvas.drawPath(backPath, chevPaint)

        val namePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = boldFont
            textSize = 40f * scale
            color = headerFg
        }
        canvas.drawText(config.contactName.take(26), avatarCx + avatarSize * 0.68f, avatarCy - 4f * scale, namePaint)
        val statusPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = bodyFont
            textSize = 26f * scale
            color = if (config.theme == ChatTheme.WHATSAPP_LIGHT) 0xFFD9FDD3L.toInt() else (headerFg and 0x00FFFFFF) or 0xAA000000.toInt()
        }
        canvas.drawText(config.statusText.take(28), avatarCx + avatarSize * 0.68f, avatarCy + 30f * scale, statusPaint)

        // Messages
        var curY = headerH + 34f * scale
        val timePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = bodyFont
            textSize = 22f * scale
        }
        config.messages.forEachIndexed { idx, msg ->
            when (msg.kind) {
                ChatMessageKind.DATE_DIVIDER -> {
                    val label = msg.text.ifBlank { "TODAY" }.uppercase()
                    val dpPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        typeface = boldFont
                        textSize = 23f * scale
                        color = if (config.theme == ChatTheme.WHATSAPP_LIGHT || config.theme == ChatTheme.SMS_BLUE) 0xFF475569L.toInt() else 0xFFB0BCC5L.toInt()
                        textAlign = Paint.Align.CENTER
                        letterSpacing = 0.06f
                    }
                    val pillW = (dpPaint.measureText(label) + 46f * scale).coerceAtLeast(110f * scale)
                    val pillH = 44f * scale
                    val pillRect = RectF(w / 2f - pillW / 2f, curY + 5f * scale, w / 2f + pillW / 2f, curY + 5f * scale + pillH)
                    val pillBg = if (config.theme == ChatTheme.WHATSAPP_LIGHT || config.theme == ChatTheme.SMS_BLUE) 0xFFE2E8F0L.toInt() else 0xFF182229L.toInt()
                    canvas.drawRoundRect(pillRect, 14f * scale, 14f * scale, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = pillBg })
                    canvas.drawText(label, pillRect.centerX(), pillRect.centerY() + 8f * scale, dpPaint)
                    curY += bubbleHeights[idx] + 18f * scale
                }
                ChatMessageKind.TYPING -> {
                    val bubbleW = 148f * scale
                    val bubbleH = bubbleHeights[idx]
                    val left = sidePad
                    val rect = RectF(left, curY, left + bubbleW, curY + bubbleH)
                    canvas.drawRoundRect(rect, 28f * scale, 28f * scale, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = inBubbleHex })
                    val dotColor = if (config.theme == ChatTheme.WHATSAPP_LIGHT || config.theme == ChatTheme.SMS_BLUE) 0xFF64748BL.toInt() else 0xFF9FB0BCL.toInt()
                    val cy = rect.centerY()
                    val alphas = listOf(120, 190, 255)
                    alphas.forEachIndexed { dIdx, alpha ->
                        canvas.drawCircle(
                            rect.left + 44f * scale + dIdx * 30f * scale,
                            cy + (if (dIdx == 1) -4f * scale else 0f),
                            9.5f * scale,
                            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = dotColor; this.alpha = alpha }
                        )
                    }
                    curY += bubbleH + 22f * scale
                }
                ChatMessageKind.PHOTO -> {
                    val layout = measuredLayouts[idx]
                    val bubbleW = photoBubbleW + 24f * scale
                    val bubbleH = bubbleHeights[idx]
                    val left = if (msg.isOutgoing) w - sidePad - bubbleW else sidePad
                    val right = left + bubbleW
                    val rect = RectF(left, curY, right, curY + bubbleH)
                    val bPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = if (msg.isOutgoing) outBubbleHex else inBubbleHex
                        setShadowLayer(4f * scale, 0f, 2f * scale, 0x22000000)
                    }
                    canvas.drawRoundRect(rect, 26f * scale, 26f * scale, bPaint)

                    val imgRect = RectF(left + 12f * scale, curY + 12f * scale, right - 12f * scale, curY + 12f * scale + photoBubbleH)
                    canvas.save()
                    val clip = Path().apply { addRoundRect(imgRect, 18f * scale, 18f * scale, Path.Direction.CW) }
                    canvas.clipPath(clip)
                    val photo = msg.imagePath?.let { decodeBounded(it, imgRect.width().toInt().coerceAtLeast(100), imgRect.height().toInt().coerceAtLeast(100)) }
                    if (photo != null) {
                        try {
                            drawBitmapCover(canvas, photo, imgRect)
                        } finally {
                            photo.recycle()
                        }
                    } else {
                        canvas.drawRect(imgRect, Paint().apply { color = 0xFF283344L.toInt() })
                        val hint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                            color = 0xAAFFFFFF.toInt()
                            typeface = boldFont
                            textSize = 28f * scale
                            textAlign = Paint.Align.CENTER
                        }
                        canvas.drawText("Photo Attachment", imgRect.centerX(), imgRect.centerY() + 10f * scale, hint)
                    }
                    canvas.restore()

                    if (layout != null) {
                        msgPaint.color = if (msg.isOutgoing) outFg else inFg
                        canvas.save()
                        canvas.translate(left + 22f * scale, imgRect.bottom + 10f * scale)
                        layout.draw(canvas)
                        canvas.restore()
                    }
                    timePaint.color = if (msg.isOutgoing) timeOutHex else timeInHex
                    val timeMeta = if (msg.isOutgoing) "${msg.timeLabel}  " else msg.timeLabel
                    val ticksW = if (msg.isOutgoing) 36f * scale else 0f
                    val metaW = timePaint.measureText(timeMeta) + ticksW
                    val metaRight = right - 22f * scale
                    val metaY = rect.bottom - 14f * scale
                    canvas.drawText(msg.timeLabel, metaRight - metaW, metaY, timePaint)
                    if (msg.isOutgoing) {
                        val tickColor = when (msg.readStatus) {
                            ChatReadStatus.READ -> if (config.theme == ChatTheme.INSTAGRAM_DM || config.theme == ChatTheme.SMS_BLUE) Color.WHITE else 0xFF53BDEB.toInt()
                            else -> timeOutHex
                        }
                        drawCheckTicks(canvas, metaRight - 22f * scale, metaY - 6f * scale, scale, msg.readStatus != ChatReadStatus.SENT, tickColor)
                    }
                    curY += bubbleH + 22f * scale
                }
                ChatMessageKind.TEXT -> {
                    val layout = measuredLayouts[idx] ?: return@forEachIndexed
                    val textW = (0 until layout.lineCount).maxOfOrNull { layout.getLineWidth(it) } ?: 80f
                    val timeMeta = if (msg.isOutgoing) "${msg.timeLabel}  " else msg.timeLabel
                    val ticksW = if (msg.isOutgoing) 36f * scale else 0f
                    val metaW = timePaint.measureText(timeMeta) + ticksW
                    val bubbleW = max(textW + 52f * scale, metaW + 52f * scale).coerceAtMost(w * 0.78f)
                    val bubbleH = bubbleHeights[idx]
                    val left = if (msg.isOutgoing) w - sidePad - bubbleW else sidePad
                    val right = left + bubbleW
                    val rect = RectF(left, curY, right, curY + bubbleH)

                    val bPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = if (msg.isOutgoing) outBubbleHex else inBubbleHex
                        setShadowLayer(4f * scale, 0f, 2f * scale, 0x22000000)
                    }
                    val radius = 26f * scale
                    canvas.drawRoundRect(rect, radius, radius, bPaint)

                    // Draw bubble text
                    msgPaint.color = if (msg.isOutgoing) outFg else inFg
                    canvas.save()
                    canvas.translate(left + 26f * scale, curY + 18f * scale)
                    layout.draw(canvas)
                    canvas.restore()

                    // Time + ticks
                    timePaint.color = if (msg.isOutgoing) timeOutHex else timeInHex
                    val metaRight = right - 22f * scale
                    val metaY = rect.bottom - 16f * scale
                    canvas.drawText(msg.timeLabel, metaRight - metaW, metaY, timePaint)
                    if (msg.isOutgoing) {
                        val tickColor = when (msg.readStatus) {
                            ChatReadStatus.READ -> if (config.theme == ChatTheme.INSTAGRAM_DM || config.theme == ChatTheme.SMS_BLUE) Color.WHITE else 0xFF53BDEB.toInt()
                            else -> timeOutHex
                        }
                        drawCheckTicks(canvas, metaRight - 22f * scale, metaY - 6f * scale, scale, msg.readStatus != ChatReadStatus.SENT, tickColor)
                    }

                    curY += bubbleH + 22f * scale
                }
            }
        }

        // Bottom input pill mockup
        val barRect = RectF(28f * scale, h - 110f * scale, w - 134f * scale, h - 30f * scale)
        val barPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (config.theme == ChatTheme.WHATSAPP_LIGHT || config.theme == ChatTheme.SMS_BLUE) Color.WHITE else 0xFF1F2C34L.toInt()
        }
        canvas.drawRoundRect(barRect, 44f * scale, 44f * scale, barPaint)
        val hintPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = bodyFont
            textSize = 32f * scale
            color = timeInHex
        }
        canvas.drawText("Message", barRect.left + 44f * scale, barRect.centerY() + 11f * scale, hintPaint)

        // Mic circle
        val micPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = when (config.theme) {
                ChatTheme.INSTAGRAM_DM -> 0xFF5E3BF5L.toInt()
                ChatTheme.SMS_BLUE -> 0xFF007AFFL.toInt()
                else -> 0xFF00A884L.toInt()
            }
        }
        canvas.drawCircle(w - 72f * scale, barRect.centerY(), 40f * scale, micPaint)
        val dotIcon = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
        canvas.drawRoundRect(RectF(w - 82f * scale, barRect.centerY() - 16f * scale, w - 62f * scale, barRect.centerY() + 6f * scale), 10f * scale, 10f * scale, dotIcon)
        return bmp
    }

    fun renderBreakingNews(
        config: BreakingNewsConfig,
        widthPx: Int = 1080,
        heightPx: Int = 1080,
        customFonts: List<AppFont> = emptyList()
    ): Bitmap {
        val w = widthPx.coerceIn(360, 2160)
        val h = heightPx.coerceIn(360, 2160)
        val scale = w / 1080f
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)

        val boldFont = FontCatalog.resolveTypeface(context, "anton", config.headline + config.channelName, customFonts, bold = true, italic = false)
        val bodyFont = FontCatalog.resolveTypeface(context, "noto_sans_telugu", config.subHeadline + config.tickerText, customFonts, bold = true, italic = false)

        // 1. Background image or dramatic newsroom gradient
        val bgBmp = config.backgroundImagePath?.let { decodeBounded(it, w, h) }
        if (bgBmp != null) {
            val sc = max(w.toFloat() / bgBmp.width, h.toFloat() / bgBmp.height)
            val dw = bgBmp.width * sc
            val dh = bgBmp.height * sc
            canvas.drawBitmap(bgBmp, null, RectF((w - dw) / 2f, (h - dh) / 2f, (w + dw) / 2f, (h + dh) / 2f), Paint(Paint.FILTER_BITMAP_FLAG))
            bgBmp.recycle()
        } else {
            val bgGrad = LinearGradient(0f, 0f, w.toFloat(), h.toFloat(), 0xFF10192EL.toInt(), 0xFF070A12L.toInt(), Shader.TileMode.CLAMP)
            canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), Paint().apply { shader = bgGrad })
            val stripePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = (config.theme.primaryHex and 0x00FFFFFF) or 0x26000000 }
            canvas.drawCircle(w * 0.85f, h * 0.25f, w * 0.45f, stripePaint)
        }

        // Bottom readability vignette
        val vig = LinearGradient(0f, h * 0.45f, 0f, h.toFloat(), Color.TRANSPARENT, 0xEE05070DL.toInt(), Shader.TileMode.CLAMP)
        canvas.drawRect(0f, h * 0.45f, w.toFloat(), h.toFloat(), Paint().apply { shader = vig })

        // 2. Top-left LIVE badge + location
        var topX = 44f * scale
        val topY = 44f * scale
        if (config.showLiveBadge) {
            val liveRect = RectF(topX, topY, topX + 168f * scale, topY + 62f * scale)
            canvas.drawRoundRect(liveRect, 10f * scale, 10f * scale, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = config.theme.primaryHex })
            canvas.drawCircle(liveRect.left + 30f * scale, liveRect.centerY(), 10f * scale, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })
            val liveTxt = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = Typeface.create(boldFont, Typeface.BOLD)
                textSize = 32f * scale
                color = Color.WHITE
            }
            canvas.drawText("LIVE", liveRect.left + 52f * scale, liveRect.centerY() + 11f * scale, liveTxt)
            topX += 184f * scale
        }
        if (config.locationTag.isNotBlank()) {
            val locTxt = config.locationTag.uppercase().take(16)
            val locPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = bodyFont
                textSize = 26f * scale
                color = Color.WHITE
            }
            val lw = locPaint.measureText(locTxt) + 40f * scale
            val locRect = RectF(topX, topY, topX + lw, topY + 62f * scale)
            canvas.drawRoundRect(locRect, 10f * scale, 10f * scale, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xCC0C111DL.toInt() })
            canvas.drawText(locTxt, locRect.left + 20f * scale, locRect.centerY() + 9f * scale, locPaint)
        }

        // 3. Top-right Channel Bug
        val bugPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = boldFont
            textSize = 32f * scale
            color = config.theme.accentHex
        }
        val chText = config.channelName.ifBlank { "MEME TV" }.take(18)
        val chW = bugPaint.measureText(chText) + 44f * scale
        val bugRect = RectF(w - 44f * scale - chW, topY, w - 44f * scale, topY + 66f * scale)
        canvas.drawRoundRect(bugRect, 12f * scale, 12f * scale, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xDD0B0E17L.toInt() })
        canvas.drawRoundRect(bugRect, 12f * scale, 12f * scale, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 3f * scale
            color = config.theme.accentHex
        })
        canvas.drawText(chText, bugRect.left + 22f * scale, bugRect.centerY() + 11f * scale, bugPaint)

        // 4. Lower-Third News Banner
        val tickerH = 74f * scale
        val tickerTop = h - tickerH
        val bandH = 228f * scale
        val bandTop = tickerTop - bandH
        val tabH = 62f * scale
        val tabTop = bandTop - tabH

        // "BREAKING NEWS" tab
        val tabPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = config.theme.primaryHex }
        val tabPath = Path().apply {
            moveTo(0f, bandTop)
            lineTo(0f, tabTop)
            lineTo(420f * scale, tabTop)
            lineTo(458f * scale, bandTop)
            close()
        }
        canvas.drawPath(tabPath, tabPaint)
        val tabTxt = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = boldFont
            textSize = 34f * scale
            color = Color.WHITE
            letterSpacing = 0.06f
        }
        canvas.drawText("BREAKING NEWS", 34f * scale, tabTop + 43f * scale, tabTxt)

        // Main headline box
        canvas.drawRect(0f, bandTop, w.toFloat(), tickerTop, Paint().apply { color = 0xF5FFFFFFL.toInt() })
        // Left accent stripe
        canvas.drawRect(0f, bandTop, 18f * scale, tickerTop, Paint().apply { color = config.theme.accentHex })

        val headPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = boldFont
            textSize = 48f * scale
            color = 0xFF0A0D14L.toInt()
        }
        val headLayout = StaticLayout.Builder.obtain(
            config.headline.ifBlank { "BREAKING UPDATE" },
            0, config.headline.ifBlank { "BREAKING UPDATE" }.length,
            headPaint, (w - 86f * scale).toInt()
        ).setMaxLines(2).build()
        canvas.save()
        canvas.translate(42f * scale, bandTop + 26f * scale)
        headLayout.draw(canvas)
        canvas.restore()

        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = bodyFont
            textSize = 30f * scale
            color = config.theme.primaryHex
        }
        canvas.drawText(config.subHeadline.take(54), 42f * scale, tickerTop - 26f * scale, subPaint)

        // Bottom ticker strip
        canvas.drawRect(0f, tickerTop, w.toFloat(), h.toFloat(), Paint().apply { color = config.theme.primaryHex })
        val tickPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = bodyFont
            textSize = 30f * scale
            color = config.theme.accentHex
        }
        canvas.drawText(config.tickerText.ifBlank { "LIVE UPDATES" }, 34f * scale, tickerTop + 48f * scale, tickPaint)

        return bmp
    }

    fun renderSocialPost(
        config: SocialPostConfig,
        widthPx: Int = 1080,
        heightPx: Int? = null,
        customFonts: List<AppFont> = emptyList()
    ): Bitmap {
        val w = widthPx.coerceIn(360, 2160)
        val scale = w / 1080f
        val pad = 56f * scale
        val contentW = (w - pad * 2f).toInt()
        val bodyFont = FontCatalog.resolveTypeface(context, "noto_sans_telugu", config.body, customFonts, bold = false, italic = false)
        val boldFont = FontCatalog.resolveTypeface(context, "noto_sans_telugu", config.displayName, customFonts, bold = true, italic = false)

        val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = bodyFont
            textSize = 46f * scale
            color = config.theme.fgHex
        }
        val safeBody = config.body.ifBlank { " " }
        val bodyLayout = StaticLayout.Builder.obtain(safeBody, 0, safeBody.length, bodyPaint, contentW)
            .setLineSpacing(10f * scale, 1f)
            .setIncludePad(true)
            .build()

        val attachedBmp = config.attachedImagePath?.let { decodeBounded(it, contentW, 720) }
        val attachedH = if (attachedBmp != null) {
            val ratio = (attachedBmp.height.toFloat() / attachedBmp.width.coerceAtLeast(1)).coerceIn(0.45f, 1.05f)
            (contentW * ratio) + 32f * scale
        } else 0f

        val headerH = 152f * scale
        val metaH = 82f * scale
        val statsH = 92f * scale
        val cardH = max((pad + headerH + bodyLayout.height + 28f * scale + attachedH + metaH + statsH + pad).toInt(), (w * 0.56f).toInt()).coerceAtMost(2200)
        val h = if (heightPx != null) max(cardH, heightPx.coerceIn(480, 2400)) else cardH

        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val backdropColor = when (config.theme) {
            PostTheme.LIGHT -> 0xFFE5EAF2L.toInt()
            PostTheme.DIM -> 0xFF0C1219L.toInt()
            PostTheme.DARK -> 0xFF05070BL.toInt()
        }
        canvas.drawColor(if (h > cardH) backdropColor else config.theme.bgHex)
        val offsetY = if (h > cardH) ((h - cardH) / 2f) else 0f
        if (offsetY > 0f) {
            canvas.save()
            canvas.translate(0f, offsetY)
            canvas.drawRect(0f, 0f, w.toFloat(), cardH.toFloat(), Paint().apply { color = config.theme.bgHex })
        }

        // Subtle outer card border
        canvas.drawRect(0f, 0f, w.toFloat(), cardH.toFloat(), Paint().apply {
            style = Paint.Style.STROKE
            strokeWidth = 4f * scale
            color = config.theme.borderHex
        })

        // Avatar + Name + Handle
        val avatarR = 54f * scale
        val avCx = pad + avatarR
        val avCy = pad + avatarR
        drawCircularAvatar(canvas, config.avatarPath, avCx, avCy, avatarR, config.displayName.take(1).uppercase(), 0xFF00D2FFL.toInt())

        val namePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = boldFont
            textSize = 40f * scale
            color = config.theme.fgHex
        }
        val nameText = config.displayName.take(26)
        val nameX = avCx + avatarR + 26f * scale
        canvas.drawText(nameText, nameX, avCy - 6f * scale, namePaint)

        if (config.isVerified) {
            val badgeX = nameX + namePaint.measureText(nameText) + 28f * scale
            val badgeY = avCy - 18f * scale
            canvas.drawCircle(badgeX, badgeY, 17f * scale, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF1D9BF0L.toInt() })
            val chk = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                style = Paint.Style.STROKE
                strokeWidth = 4.5f * scale
                strokeCap = Paint.Cap.ROUND
                strokeJoin = Paint.Join.ROUND
            }
            val cp = Path().apply {
                moveTo(badgeX - 7f * scale, badgeY)
                lineTo(badgeX - 1f * scale, badgeY + 6f * scale)
                lineTo(badgeX + 8f * scale, badgeY - 6f * scale)
            }
            canvas.drawPath(cp, chk)
        }

        val handlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = bodyFont
            textSize = 32f * scale
            color = config.theme.mutedHex
        }
        canvas.drawText(config.handle.take(30), nameX, avCy + 34f * scale, handlePaint)

        // Post Body
        var curY = pad + headerH
        canvas.save()
        canvas.translate(pad, curY)
        bodyLayout.draw(canvas)
        canvas.restore()
        curY += bodyLayout.height + 28f * scale

        // Optional attached photo
        if (attachedBmp != null) {
            val imgH = attachedH - 32f * scale
            val dest = RectF(pad, curY, w - pad, curY + imgH)
            val clip = Path().apply { addRoundRect(dest, 26f * scale, 26f * scale, Path.Direction.CW) }
            canvas.save()
            canvas.clipPath(clip)
            val sc = max(dest.width() / attachedBmp.width, dest.height() / attachedBmp.height)
            val dw = attachedBmp.width * sc
            val dh = attachedBmp.height * sc
            canvas.drawBitmap(
                attachedBmp,
                Rect(0, 0, attachedBmp.width, attachedBmp.height),
                RectF(dest.centerX() - dw / 2f, dest.centerY() - dh / 2f, dest.centerX() + dw / 2f, dest.centerY() + dh / 2f),
                Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
            )
            canvas.restore()
            canvas.drawRoundRect(dest, 26f * scale, 26f * scale, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 2f * scale
                color = config.theme.borderHex
            })
            attachedBmp.recycle()
            curY += attachedH
        }

        // Timestamp + divider
        val tsPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = bodyFont
            textSize = 30f * scale
            color = config.theme.mutedHex
        }
        canvas.drawText(config.timestampLabel, pad, curY + 38f * scale, tsPaint)
        val divY = curY + metaH - 12f * scale
        canvas.drawLine(pad, divY, w - pad, divY, Paint().apply { color = config.theme.borderHex; strokeWidth = 2f * scale })

        // Engagement stats row
        val statY = divY + 56f * scale
        val numPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = boldFont
            textSize = 32f * scale
            color = config.theme.fgHex
        }
        val lblPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = bodyFont
            textSize = 30f * scale
            color = config.theme.mutedHex
        }
        var sx = pad
        listOf(
            config.repliesCount to " Replies",
            config.repostsCount to " Reposts",
            config.likesCount to " Likes"
        ).forEach { (num, lbl) ->
            canvas.drawText(num, sx, statY, numPaint)
            sx += numPaint.measureText(num)
            canvas.drawText(lbl, sx, statY, lblPaint)
            sx += lblPaint.measureText(lbl) + 46f * scale
        }

        if (offsetY > 0f) canvas.restore()
        return bmp
    }

    private fun drawCircularAvatar(
        canvas: Canvas,
        avatarPath: String?,
        cx: Float,
        cy: Float,
        radius: Float,
        initial: String,
        fallbackColor: Int
    ) {
        val avBmp = avatarPath?.let { decodeBounded(it, (radius * 2.5f).toInt(), (radius * 2.5f).toInt()) }
        if (avBmp != null) {
            val clip = Path().apply { addCircle(cx, cy, radius, Path.Direction.CW) }
            canvas.save()
            canvas.clipPath(clip)
            val sc = max((radius * 2f) / avBmp.width, (radius * 2f) / avBmp.height)
            val dw = avBmp.width * sc
            val dh = avBmp.height * sc
            canvas.drawBitmap(avBmp, null, RectF(cx - dw / 2f, cy - dh / 2f, cx + dw / 2f, cy + dh / 2f), Paint(Paint.FILTER_BITMAP_FLAG))
            canvas.restore()
            avBmp.recycle()
        } else {
            canvas.drawCircle(cx, cy, radius, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = fallbackColor })
            val initPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = radius * 0.95f
                typeface = Typeface.DEFAULT_BOLD
                textAlign = Paint.Align.CENTER
            }
            val y = cy - (initPaint.descent() + initPaint.ascent()) / 2f
            canvas.drawText(initial.ifBlank { "M" }, cx, y, initPaint)
        }
    }

    fun renderQuoteCard(
        config: QuoteCardConfig,
        widthPx: Int = 1080,
        heightPx: Int = 1080,
        customFonts: List<AppFont> = emptyList()
    ): Bitmap {
        val w = widthPx.coerceIn(360, 2160)
        val h = heightPx.coerceIn(360, 2160)
        val scale = w / 1080f
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val theme = config.theme

        // 1. Background gradient or cover-cropped photo with contrast scrim
        val bgGrad = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(0f, 0f, w.toFloat(), h.toFloat(), theme.bgTopHex, theme.bgBottomHex, Shader.TileMode.CLAMP)
        }
        canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), bgGrad)

        config.backgroundImagePath?.takeIf { it.isNotBlank() }?.let { path ->
            val bgBmp = decodeBounded(path, w, h)
            if (bgBmp != null) {
                val srcAspect = bgBmp.width.toFloat() / bgBmp.height.coerceAtLeast(1)
                val dstAspect = w.toFloat() / h.coerceAtLeast(1)
                val srcRect = if (srcAspect > dstAspect) {
                    val cropW = (bgBmp.height * dstAspect).toInt().coerceAtLeast(1)
                    val left = (bgBmp.width - cropW) / 2
                    Rect(left, 0, left + cropW, bgBmp.height)
                } else {
                    val cropH = (bgBmp.width / dstAspect).toInt().coerceAtLeast(1)
                    val top = (bgBmp.height - cropH) / 2
                    Rect(0, top, bgBmp.width, top + cropH)
                }
                canvas.drawBitmap(bgBmp, srcRect, RectF(0f, 0f, w.toFloat(), h.toFloat()), Paint(Paint.FILTER_BITMAP_FLAG))
                bgBmp.recycle()
                val scrimColor = if (theme == QuoteTheme.CREAM_PAPER) 0xD8FAF3E0L.toInt() else 0xC4090C14L.toInt()
                canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), Paint().apply { color = scrimColor })
            }
        }

        // 2. Crisp editorial border frame + corner accent ticks
        val inset = 56f * scale
        val frameRect = RectF(inset, inset, w - inset, h - inset)
        canvas.drawRoundRect(
            frameRect,
            24f * scale,
            24f * scale,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 3f * scale
                color = theme.borderHex
            }
        )
        val accentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = theme.accentHex
            style = Paint.Style.STROKE
            strokeWidth = 7f * scale
            strokeCap = Paint.Cap.ROUND
        }
        val tick = 44f * scale
        // Top-left & bottom-right corner brackets
        canvas.drawLine(inset + 24f * scale, inset, inset + 24f * scale + tick, inset, accentPaint)
        canvas.drawLine(w - inset - 24f * scale - tick, h - inset, w - inset - 24f * scale, h - inset, accentPaint)

        val boldFont = FontCatalog.resolveTypeface(
            context, "noto_sans_telugu", config.quoteText + config.badgeText + config.authorText, customFonts, bold = true, italic = false
        )
        val bodyFont = FontCatalog.resolveTypeface(
            context, "noto_sans_telugu", config.quoteText, customFonts, bold = true, italic = false
        )

        // 3. Top pill badge
        val badgeLabel = config.badgeText.trim()
        if (badgeLabel.isNotBlank()) {
            val bp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = theme.bgTopHex
                typeface = boldFont
                textSize = 28f * scale
                letterSpacing = 0.08f
                textAlign = Paint.Align.CENTER
            }
            val bw = (bp.measureText(badgeLabel) + 64f * scale).coerceAtMost(w * 0.78f)
            val bh = 62f * scale
            val by = inset + 72f * scale
            val badgeRect = RectF((w - bw) / 2f, by, (w + bw) / 2f, by + bh)
            canvas.drawRoundRect(badgeRect, bh / 2f, bh / 2f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = theme.accentHex })
            val textColor = if (theme == QuoteTheme.CRIMSON_BOLD || theme == QuoteTheme.DARK_GOLD || theme == QuoteTheme.CYBER_NEON) {
                0xFF111520L.toInt()
            } else {
                Color.WHITE
            }
            bp.color = textColor
            val baseline = badgeRect.centerY() - (bp.descent() + bp.ascent()) / 2f
            canvas.drawText(badgeLabel, w / 2f, baseline, bp)
        }

        // 4. Giant decorative opening quote mark
        if (config.showQuoteMark) {
            val qp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(66, Color.red(theme.accentHex), Color.green(theme.accentHex), Color.blue(theme.accentHex))
                textSize = 240f * scale
                typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
            }
            canvas.drawText("“", w / 2f, h * 0.34f, qp)
        }

        // 5. Auto-sized centered quote body
        val safeQuote = config.quoteText.trim().ifBlank { "Write your quote here" }
        val textW = (w - 190f * scale).toInt().coerceAtLeast(160)
        val quoteSize = when {
            safeQuote.length > 140 -> 44f
            safeQuote.length > 90 -> 52f
            safeQuote.length > 50 -> 60f
            else -> 70f
        } * scale
        val tp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = theme.textHex
            typeface = bodyFont
            textSize = quoteSize
        }
        val layout = StaticLayout.Builder.obtain(safeQuote, 0, safeQuote.length, tp, textW)
            .setAlignment(Layout.Alignment.ALIGN_CENTER)
            .setLineSpacing(12f * scale, 1.15f)
            .setIncludePad(false)
            .build()
        val bodyCenterY = h * 0.50f
        canvas.save()
        canvas.translate((w - layout.width) / 2f, bodyCenterY - layout.height / 2f)
        layout.draw(canvas)
        canvas.restore()

        // 6. Divider rule + Author line
        val dividerY = (bodyCenterY + layout.height / 2f + 56f * scale).coerceAtMost(h * 0.80f)
        canvas.drawLine(
            w * 0.38f, dividerY, w * 0.62f, dividerY,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = theme.accentHex
                strokeWidth = 5f * scale
                strokeCap = Paint.Cap.ROUND
            }
        )
        val author = config.authorText.trim()
        if (author.isNotBlank()) {
            val ap = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = theme.accentHex
                typeface = boldFont
                textSize = 36f * scale
                textAlign = Paint.Align.CENTER
            }
            canvas.drawText("— $author", w / 2f, dividerY + 62f * scale, ap)
        }

        // 7. Subtle footer creator handle
        val footer = config.footerTag.trim()
        if (footer.isNotBlank()) {
            val fp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = theme.mutedHex
                typeface = FontCatalog.resolveTypeface(context, "oswald", footer, customFonts, bold = false, italic = false)
                textSize = 28f * scale
                textAlign = Paint.Align.CENTER
            }
            canvas.drawText(footer, w / 2f, h - inset - 44f * scale, fp)
        }
        return bmp
    }

    fun renderPollCard(
        config: PollCardConfig,
        widthPx: Int = 1080,
        heightPx: Int = 1080,
        customFonts: List<AppFont> = emptyList()
    ): Bitmap {
        val w = widthPx.coerceAtLeast(480)
        val h = heightPx.coerceAtLeast(480)
        val scale = w / 1080f
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val theme = config.theme

        // 1. Gradient backdrop
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, w.toFloat(), h.toFloat(),
                theme.bgTopHex, theme.bgBottomHex, Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), bgPaint)

        // Subtle ambient accent orbs
        canvas.drawCircle(
            w * 0.14f, h * 0.16f, 240f * scale,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = theme.barAHex; alpha = 34 }
        )
        canvas.drawCircle(
            w * 0.88f, h * 0.84f, 280f * scale,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = theme.barBHex; alpha = 28 }
        )

        // 2. Elevated central poll card
        val outerPad = 68f * scale
        val cardRect = RectF(outerPad, h * 0.11f, w - outerPad, h * 0.89f)
        val cardRadius = 46f * scale
        canvas.drawRoundRect(
            cardRect, cardRadius, cardRadius,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = theme.cardHex }
        )
        canvas.drawRoundRect(
            cardRect, cardRadius, cardRadius,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = theme.borderHex
                style = Paint.Style.STROKE
                strokeWidth = 3f * scale
            }
        )

        val innerX = cardRect.left + 64f * scale
        val innerW = cardRect.width() - 128f * scale
        val boldFont = FontCatalog.resolveTypeface(context, "noto_sans_telugu", config.questionText, customFonts, bold = true, italic = false)

        // 3. Top profile header (avatar + author name) or badge pill
        var curY = cardRect.top + 56f * scale
        val hasAuthor = config.authorName.isNotBlank() || config.authorAvatarPath != null
        if (hasAuthor) {
            val avR = 32f * scale
            drawCircularAvatar(
                canvas,
                config.authorAvatarPath,
                innerX + avR,
                curY + avR,
                avR,
                config.authorName.ifBlank { "P" }.take(1).uppercase(),
                theme.barAHex
            )
            val aPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = theme.textHex
                typeface = boldFont
                textSize = 31f * scale
            }
            canvas.drawText(config.authorName.ifBlank { "Poll Creator" }.take(24), innerX + avR * 2f + 18f * scale, curY + avR + 4f * scale, aPaint)
            if (config.footerTag.isNotBlank()) {
                canvas.drawText(
                    config.footerTag.take(22),
                    innerX + avR * 2f + 18f * scale,
                    curY + avR + 30f * scale,
                    Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = theme.mutedHex
                        typeface = boldFont
                        textSize = 22f * scale
                    }
                )
            }
            curY += avR * 2f + 26f * scale
        }

        val badge = config.badgeText.trim().uppercase()
        if (badge.isNotBlank()) {
            val bp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = theme.barBHex
                typeface = FontCatalog.resolveTypeface(context, "oswald", badge, customFonts, bold = true, italic = false)
                textSize = 26f * scale
                letterSpacing = 0.08f
                textAlign = Paint.Align.CENTER
            }
            val bw = bp.measureText(badge) + 50f * scale
            val bh = 48f * scale
            val bRect = RectF(cardRect.centerX() - bw / 2f, curY, cardRect.centerX() + bw / 2f, curY + bh)
            canvas.drawRoundRect(
                bRect, bh / 2f, bh / 2f,
                Paint(Paint.ANTI_ALIAS_FLAG).apply { color = theme.barBHex; alpha = 36 }
            )
            canvas.drawRoundRect(
                bRect, bh / 2f, bh / 2f,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = theme.barBHex
                    alpha = 180
                    style = Paint.Style.STROKE
                    strokeWidth = 2.5f * scale
                }
            )
            canvas.drawText(badge, bRect.centerX(), bRect.centerY() + 9f * scale, bp)
            curY += bh + 38f * scale
        }

        // 4. Question text
        val qText = config.questionText.ifBlank { "Cast your vote!" }
        val qSize = when {
            qText.length > 90 -> 40f
            qText.length > 52 -> 48f
            else -> 58f
        } * scale
        val qPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = theme.textHex
            typeface = boldFont
            textSize = qSize
        }
        val qLayout = StaticLayout.Builder.obtain(qText, 0, qText.length, qPaint, innerW.toInt().coerceAtLeast(100))
            .setAlignment(Layout.Alignment.ALIGN_CENTER)
            .setLineSpacing(8f * scale, 1.12f)
            .setIncludePad(false)
            .build()
        canvas.save()
        canvas.translate(innerX, curY)
        qLayout.draw(canvas)
        canvas.restore()
        curY += qLayout.height + 42f * scale

        // 5. Option A..D vote bars with winner crown badge
        val activeCount = config.optionCount.coerceIn(2, 4)
        val percents = config.normalizedPercents()
        val labels = listOf(config.optionAText, config.optionBText, config.optionCText, config.optionDText).take(activeCount)
        val palette = listOf(theme.barAHex, theme.barBHex, 0xFF00C896L.toInt(), 0xFFFF6E6EL.toInt())
        val winnerPct = percents.maxOrNull() ?: 0
        val winnerIdx = percents.indexOfFirst { it == winnerPct }

        val barH = when (activeCount) {
            4 -> 84f * scale
            3 -> 102f * scale
            else -> 124f * scale
        }
        val barGap = if (activeCount >= 4) 18f * scale else 26f * scale
        val barsTotalH = barH * activeCount + barGap * (activeCount - 1)
        val maxBarsTop = cardRect.bottom - 110f * scale - barsTotalH
        curY = min(curY, maxBarsTop).coerceAtLeast(cardRect.top + 140f * scale)

        fun drawCrownBadge(cx: Float, cy: Float, r: Float) {
            canvas.drawCircle(cx, cy, r, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFFD43BL.toInt() })
            val cp = Path().apply {
                moveTo(cx - r * 0.48f, cy + r * 0.30f)
                lineTo(cx - r * 0.56f, cy - r * 0.22f)
                lineTo(cx - r * 0.18f, cy + r * 0.04f)
                lineTo(cx, cy - r * 0.42f)
                lineTo(cx + r * 0.18f, cy + r * 0.04f)
                lineTo(cx + r * 0.56f, cy - r * 0.22f)
                lineTo(cx + r * 0.48f, cy + r * 0.30f)
                close()
            }
            canvas.drawPath(cp, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF1A1400L.toInt() })
        }

        fun drawPollBar(top: Float, label: String, pct: Int, fillHex: Int, isWinner: Boolean) {
            val rect = RectF(innerX, top, innerX + innerW, top + barH)
            val rad = (barH * 0.24f).coerceAtMost(28f * scale)
            canvas.drawRoundRect(
                rect, rad, rad,
                Paint(Paint.ANTI_ALIAS_FLAG).apply { color = theme.trackHex }
            )
            // Filled progress clipped inside rounded bar
            canvas.save()
            val clipPath = Path().apply { addRoundRect(rect, rad, rad, Path.Direction.CW) }
            canvas.clipPath(clipPath)
            val fillW = (innerW * (pct / 100f)).coerceAtLeast(if (pct > 0) 20f * scale else 0f)
            if (fillW > 0f) {
                canvas.drawRect(rect.left, rect.top, rect.left + fillW, rect.bottom, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = fillHex
                    alpha = if (isWinner) 225 else 150
                })
            }
            canvas.restore()

            if (isWinner) {
                canvas.drawRoundRect(
                    rect, rad, rad,
                    Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = 0xFFFFD43BL.toInt()
                        style = Paint.Style.STROKE
                        strokeWidth = 3.5f * scale
                    }
                )
            }

            val pctText = "$pct%"
            val pctPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (theme == PollTheme.LIGHT_CARD && pct < 80) theme.textHex else Color.WHITE
                typeface = boldFont
                textSize = (if (activeCount >= 4) 34f else 42f) * scale
                textAlign = Paint.Align.RIGHT
            }
            canvas.drawText(pctText, rect.right - 28f * scale, rect.centerY() + (if (activeCount >= 4) 11f else 14f) * scale, pctPaint)

            if (isWinner) {
                val badgeR = (if (activeCount >= 4) 16f else 20f) * scale
                drawCrownBadge(rect.right - pctPaint.measureText(pctText) - 56f * scale, rect.centerY(), badgeR)
            }

            val availLabelW = (innerW - (if (isWinner) 235f else 175f) * scale).toInt().coerceAtLeast(80)
            val safeLabel = label.ifBlank { "Option" }
            val lp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (theme == PollTheme.LIGHT_CARD && pct < 35) theme.textHex else Color.WHITE
                typeface = FontCatalog.resolveTypeface(context, "noto_sans_telugu", safeLabel, customFonts, bold = true, italic = false)
                textSize = when {
                    activeCount >= 4 -> 28f
                    safeLabel.length > 26 -> 30f
                    else -> 35f
                } * scale
            }
            val lLayout = StaticLayout.Builder.obtain(safeLabel, 0, safeLabel.length, lp, availLabelW)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setMaxLines(if (activeCount >= 4) 1 else 2)
                .setIncludePad(false)
                .build()
            canvas.save()
            canvas.translate(rect.left + 28f * scale, rect.centerY() - lLayout.height / 2f)
            lLayout.draw(canvas)
            canvas.restore()
        }

        labels.forEachIndexed { idx, label ->
            drawPollBar(
                top = curY + idx * (barH + barGap),
                label = label,
                pct = percents[idx],
                fillHex = palette[idx],
                isWinner = idx == winnerIdx
            )
        }

        // 6. Footer meta row
        val footY = cardRect.bottom - 52f * scale
        val votes = config.totalVotesLabel.trim()
        if (votes.isNotBlank()) {
            canvas.drawText(
                votes,
                innerX,
                footY,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = theme.mutedHex
                    typeface = boldFont
                    textSize = 30f * scale
                }
            )
        }
        val footer = config.footerTag.trim()
        if (footer.isNotBlank()) {
            canvas.drawText(
                footer,
                innerX + innerW,
                footY,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = theme.mutedHex
                    typeface = FontCatalog.resolveTypeface(context, "oswald", footer, customFonts, bold = false, italic = false)
                    textSize = 30f * scale
                    textAlign = Paint.Align.RIGHT
                }
            )
        }
        return bmp
    }

    fun renderSplitCard(
        config: SplitCardConfig,
        widthPx: Int = 1080,
        heightPx: Int = 1080,
        customFonts: List<AppFont> = emptyList()
    ): Bitmap {
        val w = widthPx.coerceAtLeast(480)
        val h = heightPx.coerceAtLeast(480)
        val scale = w / 1080f
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)

        canvas.drawColor(config.dividerColorHex)

        val headerText = config.headerText.trim()
        val hasHeader = headerText.isNotBlank()
        val footerText = config.footerTag.trim()
        val hasFooter = footerText.isNotBlank()

        val headerH = if (hasHeader) 128f * scale else 24f * scale
        val footerH = if (hasFooter) 72f * scale else 24f * scale
        val sidePad = 24f * scale
        val gap = config.dividerWidthDp.coerceIn(0f, 44f) * scale

        val contentTop = headerH
        val contentBottom = h - footerH
        val contentLeft = sidePad
        val contentRight = w - sidePad

        val rectA: RectF
        val rectB: RectF
        if (config.orientation == SplitOrientation.SIDE_BY_SIDE) {
            val midX = (contentLeft + contentRight) / 2f
            rectA = RectF(contentLeft, contentTop, midX - gap / 2f, contentBottom)
            rectB = RectF(midX + gap / 2f, contentTop, contentRight, contentBottom)
        } else {
            val midY = (contentTop + contentBottom) / 2f
            rectA = RectF(contentLeft, contentTop, contentRight, midY - gap / 2f)
            rectB = RectF(contentLeft, midY + gap / 2f, contentRight, contentBottom)
        }

        // Top header bar
        val headerFg = if (Color.luminance(config.dividerColorHex) > 0.5f) 0xFF0A0D14L.toInt() else Color.WHITE
        if (hasHeader) {
            val hp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = headerFg
                typeface = FontCatalog.resolveTypeface(context, "oswald", headerText, customFonts, bold = true, italic = false)
                textSize = if (headerText.length > 26) 44f * scale else 56f * scale
                textAlign = Paint.Align.CENTER
                letterSpacing = 0.04f
            }
            canvas.drawText(headerText, w / 2f, headerH * 0.68f, hp)
        }

        fun drawPanel(
            rect: RectF,
            path: String?,
            label: String,
            zoom: Float,
            panX: Float,
            panY: Float,
            isFirst: Boolean,
            placeholderTop: Int,
            placeholderBottom: Int,
            badgeColor: Int
        ) {
            val radius = 26f * scale
            canvas.save()
            val clip = Path().apply { addRoundRect(rect, radius, radius, Path.Direction.CW) }
            canvas.clipPath(clip)

            val photo = path?.let { decodeBounded(it, rect.width().toInt().coerceAtLeast(100), rect.height().toInt().coerceAtLeast(100)) }
            if (photo != null) {
                try {
                    drawBitmapCover(canvas, photo, rect, zoom = zoom, panX = panX, panY = panY)
                } finally {
                    photo.recycle()
                }
            } else {
                canvas.drawRect(
                    rect,
                    Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        shader = LinearGradient(
                            rect.left, rect.top, rect.right, rect.bottom,
                            placeholderTop, placeholderBottom, Shader.TileMode.CLAMP
                        )
                    }
                )
                val hintP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = 0xAAFFFFFF.toInt()
                    typeface = FontCatalog.resolveTypeface(context, "noto_sans_telugu", "Photo", customFonts, bold = false, italic = false)
                    textSize = 34f * scale
                    textAlign = Paint.Align.CENTER
                }
                canvas.drawText("Add Photo", rect.centerX(), rect.centerY() + 12f * scale, hintP)
            }

            // Readability scrim matching label placement
            val scrimH = 112f * scale
            if (config.labelPlacement == SplitLabelPlacement.TOP) {
                canvas.drawRect(
                    rect.left, rect.top, rect.right, rect.top + scrimH,
                    Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        shader = LinearGradient(
                            0f, rect.top, 0f, rect.top + scrimH,
                            0xBB000000.toInt(), Color.TRANSPARENT, Shader.TileMode.CLAMP
                        )
                    }
                )
            } else {
                canvas.drawRect(
                    rect.left, rect.bottom - scrimH, rect.right, rect.bottom,
                    Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        shader = LinearGradient(
                            0f, rect.bottom - scrimH, 0f, rect.bottom,
                            Color.TRANSPARENT, 0xCC000000.toInt(), Shader.TileMode.CLAMP
                        )
                    }
                )
            }
            canvas.restore()

            // Crisp border
            canvas.drawRoundRect(
                rect, radius, radius,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = 0x33FFFFFF
                    style = Paint.Style.STROKE
                    strokeWidth = 2.5f * scale
                }
            )

            // Label pill
            val cleanLabel = label.trim().uppercase()
            if (cleanLabel.isNotBlank()) {
                val lp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = 0xFF0A0D14L.toInt()
                    typeface = FontCatalog.resolveTypeface(context, "oswald", cleanLabel, customFonts, bold = true, italic = false)
                    textSize = 34f * scale
                    textAlign = Paint.Align.CENTER
                    letterSpacing = 0.05f
                }
                val lw = (lp.measureText(cleanLabel) + 46f * scale).coerceAtMost(rect.width() - 32f * scale)
                val lh = 56f * scale
                val padEdge = 22f * scale
                val lRect = when (config.labelPlacement) {
                    SplitLabelPlacement.TOP -> RectF(rect.centerX() - lw / 2f, rect.top + padEdge, rect.centerX() + lw / 2f, rect.top + padEdge + lh)
                    SplitLabelPlacement.CORNER -> if (isFirst) {
                        RectF(rect.left + padEdge, rect.top + padEdge, rect.left + padEdge + lw, rect.top + padEdge + lh)
                    } else {
                        RectF(rect.right - padEdge - lw, rect.top + padEdge, rect.right - padEdge, rect.top + padEdge + lh)
                    }
                    SplitLabelPlacement.BOTTOM -> RectF(rect.centerX() - lw / 2f, rect.bottom - lh - padEdge, rect.centerX() + lw / 2f, rect.bottom - padEdge)
                }
                canvas.drawRoundRect(lRect, 14f * scale, 14f * scale, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = badgeColor })
                canvas.drawText(cleanLabel, lRect.centerX(), lRect.centerY() + 12f * scale, lp)
            }
        }

        drawPanel(rectA, config.leftImagePath, config.leftLabel, config.leftZoom, config.leftPanX, config.leftPanY, true, 0xFF1F2A48L.toInt(), 0xFF121829L.toInt(), config.accentHex)
        drawPanel(rectB, config.rightImagePath, config.rightLabel, config.rightZoom, config.rightPanX, config.rightPanY, false, 0xFF3A1A3DL.toInt(), 0xFF1A1026L.toInt(), 0xFF00E5FFL.toInt())

        // Centered VS badge on the divider
        val cx = (contentLeft + contentRight) / 2f
        val cy = (contentTop + contentBottom) / 2f
        val vsRadius = 46f * scale
        canvas.drawCircle(cx, cy, vsRadius + 6f * scale, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = config.dividerColorHex })
        canvas.drawCircle(cx, cy, vsRadius, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = config.accentHex })
        canvas.drawText(
            "VS",
            cx,
            cy + 14f * scale,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0xFF0A0D14L.toInt()
                typeface = FontCatalog.resolveTypeface(context, "oswald", "VS", customFonts, bold = true, italic = false)
                textSize = 40f * scale
                textAlign = Paint.Align.CENTER
            }
        )

        if (hasFooter) {
            canvas.drawText(
                footerText,
                w / 2f,
                h - 26f * scale,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = if (Color.luminance(config.dividerColorHex) > 0.5f) 0xFF475569L.toInt() else 0xFF8C97B2L.toInt()
                    typeface = FontCatalog.resolveTypeface(context, "oswald", footerText, customFonts, bold = false, italic = false)
                    textSize = 26f * scale
                    textAlign = Paint.Align.CENTER
                }
            )
        }
        return bmp
    }

    private fun drawBitmapCover(
        canvas: Canvas,
        bmp: Bitmap,
        dst: RectF,
        zoom: Float = 1f,
        panX: Float = 0f,
        panY: Float = 0f
    ) {
        val bw = bmp.width.toFloat().coerceAtLeast(1f)
        val bh = bmp.height.toFloat().coerceAtLeast(1f)
        val z = zoom.coerceIn(1f, 4f)
        val dstAspect = dst.width() / dst.height().coerceAtLeast(1f)
        val bmpAspect = bw / bh
        val baseCropW: Float
        val baseCropH: Float
        if (bmpAspect > dstAspect) {
            baseCropH = bh
            baseCropW = bh * dstAspect
        } else {
            baseCropW = bw
            baseCropH = bw / dstAspect
        }
        val cropW = (baseCropW / z).coerceIn(1f, bw)
        val cropH = (baseCropH / z).coerceIn(1f, bh)
        val maxShiftX = (bw - cropW) / 2f
        val maxShiftY = (bh - cropH) / 2f
        val cx = bw / 2f - panX.coerceIn(-1f, 1f) * maxShiftX
        val cy = bh / 2f - panY.coerceIn(-1f, 1f) * maxShiftY
        val left = (cx - cropW / 2f).coerceIn(0f, bw - cropW).toInt()
        val top = (cy - cropH / 2f).coerceIn(0f, bh - cropH).toInt()
        val src = Rect(left, top, (left + cropW).toInt().coerceAtMost(bmp.width), (top + cropH).toInt().coerceAtMost(bmp.height))
        canvas.drawBitmap(bmp, src, dst, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
    }

    private fun drawCheckTicks(canvas: Canvas, rightX: Float, baseY: Float, scale: Float, doubleTick: Boolean, color: Int) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color
            style = Paint.Style.STROKE
            strokeWidth = 3.2f * scale
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        val first = Path().apply {
            moveTo(rightX - 10f * scale, baseY - 2f * scale)
            lineTo(rightX - 4f * scale, baseY + 5f * scale)
            lineTo(rightX + 8f * scale, baseY - 9f * scale)
        }
        canvas.drawPath(first, p)
        if (doubleTick) {
            val second = Path().apply {
                moveTo(rightX - 18f * scale, baseY - 2f * scale)
                lineTo(rightX - 12f * scale, baseY + 5f * scale)
                lineTo(rightX, baseY - 9f * scale)
            }
            canvas.drawPath(second, p)
        }
    }

    private fun decodeBounded(pathOrUri: String, reqW: Int, reqH: Int): Bitmap? {
        return runCatching {
            val isContent = pathOrUri.startsWith("content://")
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            if (isContent) {
                context.contentResolver.openInputStream(Uri.parse(pathOrUri))?.use {
                    BitmapFactory.decodeStream(it, null, bounds)
                }
            } else {
                BitmapFactory.decodeFile(pathOrUri, bounds)
            }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
            var sample = 1
            while ((bounds.outHeight / 2) / sample >= reqH && (bounds.outWidth / 2) / sample >= reqW) {
                sample *= 2
            }
            val opts = BitmapFactory.Options().apply { inSampleSize = sample.coerceAtLeast(1) }
            if (isContent) {
                context.contentResolver.openInputStream(Uri.parse(pathOrUri))?.use {
                    BitmapFactory.decodeStream(it, null, opts)
                }
            } else {
                BitmapFactory.decodeFile(pathOrUri, opts)
            }
        }.getOrNull()
    }
}
