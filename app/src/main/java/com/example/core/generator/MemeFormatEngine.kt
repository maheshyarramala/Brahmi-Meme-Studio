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
    POST("Tweet Card")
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

data class ChatMessageItem(
    val id: String = newId("msg"),
    val text: String,
    val isOutgoing: Boolean,
    val timeLabel: String = "10:42 PM",
    val readStatus: ChatReadStatus = ChatReadStatus.READ
)

data class FakeChatConfig(
    val theme: ChatTheme = ChatTheme.WHATSAPP_DARK,
    val contactName: String = "Brahmi Anna",
    val statusText: String = "online",
    val avatarPath: String? = null,
    val messages: List<ChatMessageItem> = listOf(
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

/**
 * Pure offline Android Canvas renderer for viral social meme formats:
 * Fake WhatsApp/IG/SMS chats, Breaking News lower-thirds, and Tweet/X post cards.
 */
class MemeFormatEngine(private val context: Context) {

    fun renderChat(
        config: FakeChatConfig,
        widthPx: Int = 1080,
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
        val msgPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = bodyFont
            textSize = 38f * scale
        }

        // Measure dynamic canvas height
        val measuredLayouts = config.messages.map { msg ->
            val txt = msg.text.ifBlank { " " }
            StaticLayout.Builder.obtain(txt, 0, txt.length, msgPaint, maxBubbleTextW)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setLineSpacing(6f * scale, 1f)
                .setIncludePad(true)
                .build()
        }
        val bubbleHeights = measuredLayouts.map { it.height + 64f * scale }
        val totalMsgsH = bubbleHeights.sum() + (config.messages.size + 1) * 24f * scale
        val h = max((headerH + totalMsgsH + bottomPad).toInt(), (w * 1.15f).toInt()).coerceAtMost(2400)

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
            val layout = measuredLayouts[idx]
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
            canvas.drawText(msg.timeLabel, metaRight - metaW + (if (msg.isOutgoing) 0f else 0f), metaY, timePaint)
            if (msg.isOutgoing) {
                val tickColor = when (msg.readStatus) {
                    ChatReadStatus.READ -> if (config.theme == ChatTheme.INSTAGRAM_DM || config.theme == ChatTheme.SMS_BLUE) Color.WHITE else 0xFF53BDEB.toInt()
                    else -> timeOutHex
                }
                drawCheckTicks(canvas, metaRight - 22f * scale, metaY - 6f * scale, scale, msg.readStatus != ChatReadStatus.SENT, tickColor)
            }

            curY += bubbleH + 22f * scale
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
        val h = max((pad + headerH + bodyLayout.height + 28f * scale + attachedH + metaH + statsH + pad).toInt(), (w * 0.56f).toInt()).coerceAtMost(2200)

        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.drawColor(config.theme.bgHex)

        // Subtle outer card border
        canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), Paint().apply {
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
