package com.example.core.watermark

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import com.example.core.common.newId
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max
import kotlin.math.roundToInt

enum class WatermarkStyle(val label: String) {
    SOCIAL_PILL("Social Pill"),
    ANGLED_RIBBON("Angled Ribbon"),
    MINIMAL_TAG("Minimal Tag"),
    DUAL_BAR("Creator Bar")
}

enum class SocialBadgeIcon(val label: String, val badgeColorHex: Long, val glyph: String) {
    INSTA("IG", 0xFFE1306CL, "IG"),
    YOUTUBE("YT", 0xFFFF0000L, "▶"),
    FACEBOOK("FB", 0xFF1877F2L, "f"),
    X("X", 0xFF111520L, "X"),
    THREADS("TH", 0xFF334155L, "@")
}

enum class WatermarkAnchor(val label: String, val x: Float, val y: Float) {
    TOP_LEFT("Top L", 0.19f, 0.09f),
    TOP_RIGHT("Top R", 0.81f, 0.09f),
    CENTER_LEFT("Mid L", 0.19f, 0.50f),
    CENTER_RIGHT("Mid R", 0.81f, 0.50f),
    BOTTOM_LEFT("Bot L", 0.19f, 0.91f),
    BOTTOM_RIGHT("Bot R", 0.81f, 0.91f)
}

data class WatermarkBadgeConfig(
    val id: String = newId("wm"),
    val name: String = "Default Badge",
    val handle: String = "@YourPage",
    val style: WatermarkStyle = WatermarkStyle.SOCIAL_PILL,
    val icons: List<SocialBadgeIcon> = listOf(SocialBadgeIcon.INSTA, SocialBadgeIcon.YOUTUBE),
    val bgColorHex: Long = 0xE60B0E17L,
    val accentColorHex: Long = 0xFFCC2020L,
    val textColorHex: Long = 0xFFFFFFFFL,
    val tiltDeg: Float = 0f,
    val opacity: Float = 0.92f,
    val scale: Float = 1f,
    val anchor: WatermarkAnchor = WatermarkAnchor.BOTTOM_RIGHT,
    val borderEnabled: Boolean = true
) {
    val formattedHandle: String
        get() {
            val clean = handle.trim()
            if (clean.isEmpty()) return "@YourPage"
            return if (clean.startsWith("@")) clean else "@$clean"
        }

    val layerWidthFraction: Float
        get() = (0.30f * scale).coerceIn(0.14f, 0.68f)
}

/**
 * Pure JSON storage for the creator's default watermark badge configuration and saved presets.
 */
object WatermarkBadgeStore {
    const val DEFAULT_FILE_NAME = "watermark_badge_config.json"
    const val PRESETS_FILE_NAME = "watermark_badge_presets.json"

    fun configFile(filesDir: File): File = File(filesDir, DEFAULT_FILE_NAME)
    fun presetsFile(filesDir: File): File = File(filesDir, PRESETS_FILE_NAME)

    val builtInPresets: List<WatermarkBadgeConfig> = listOf(
        WatermarkBadgeConfig(
            id = "bi_wm_social",
            name = "Social Pill",
            handle = "@YourPage",
            style = WatermarkStyle.SOCIAL_PILL,
            icons = listOf(SocialBadgeIcon.INSTA, SocialBadgeIcon.YOUTUBE),
            bgColorHex = 0xE60B0E17L,
            accentColorHex = 0xFF00D2FFL,
            textColorHex = 0xFFFFFFFFL,
            tiltDeg = 0f,
            opacity = 0.92f
        ),
        WatermarkBadgeConfig(
            id = "bi_wm_ribbon",
            name = "Angled Red",
            handle = "@YourPage",
            style = WatermarkStyle.ANGLED_RIBBON,
            icons = listOf(SocialBadgeIcon.FACEBOOK, SocialBadgeIcon.INSTA),
            bgColorHex = 0xF00B0E17L,
            accentColorHex = 0xFFCC2020L,
            textColorHex = 0xFFFFFFFFL,
            tiltDeg = -7f,
            opacity = 0.96f
        ),
        WatermarkBadgeConfig(
            id = "bi_wm_minimal",
            name = "Minimal",
            handle = "@YourPage",
            style = WatermarkStyle.MINIMAL_TAG,
            icons = emptyList(),
            bgColorHex = 0x99111827L,
            accentColorHex = 0xFFFFE02AL,
            textColorHex = 0xFFFFFFFFL,
            tiltDeg = 0f,
            opacity = 0.80f,
            borderEnabled = true
        ),
        WatermarkBadgeConfig(
            id = "bi_wm_bar",
            name = "Creator Bar",
            handle = "@YourPage",
            style = WatermarkStyle.DUAL_BAR,
            icons = listOf(SocialBadgeIcon.INSTA),
            bgColorHex = 0xEE0F172AL,
            accentColorHex = 0xFF7C4DFFL,
            textColorHex = 0xFFFFFFFFL,
            tiltDeg = 0f,
            opacity = 0.95f
        )
    )

    fun toJson(config: WatermarkBadgeConfig): JSONObject = JSONObject().apply {
        put("id", config.id)
        put("name", config.name)
        put("handle", config.handle)
        put("style", config.style.name)
        put("icons", JSONArray(config.icons.map { it.name }))
        put("bgColorHex", config.bgColorHex)
        put("accentColorHex", config.accentColorHex)
        put("textColorHex", config.textColorHex)
        put("tiltDeg", config.tiltDeg.toDouble())
        put("opacity", config.opacity.toDouble())
        put("scale", config.scale.toDouble())
        put("anchor", config.anchor.name)
        put("borderEnabled", config.borderEnabled)
    }

    fun fromJson(o: JSONObject): WatermarkBadgeConfig {
        val style = WatermarkStyle.entries.firstOrNull { it.name == o.optString("style") }
            ?: WatermarkStyle.SOCIAL_PILL
        val anchor = WatermarkAnchor.entries.firstOrNull { it.name == o.optString("anchor") }
            ?: WatermarkAnchor.BOTTOM_RIGHT
        val icons = buildList {
            val arr = o.optJSONArray("icons")
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    val iconName = arr.optString(i)
                    SocialBadgeIcon.entries.firstOrNull { it.name == iconName }?.let { add(it) }
                }
            } else {
                add(SocialBadgeIcon.INSTA)
                add(SocialBadgeIcon.YOUTUBE)
            }
        }
        return WatermarkBadgeConfig(
            id = o.optString("id").ifBlank { newId("wm") },
            name = o.optString("name", "Default Badge"),
            handle = o.optString("handle", "@YourPage"),
            style = style,
            icons = icons,
            bgColorHex = o.optLong("bgColorHex", 0xE60B0E17L),
            accentColorHex = o.optLong("accentColorHex", 0xFFCC2020L),
            textColorHex = o.optLong("textColorHex", 0xFFFFFFFFL),
            tiltDeg = o.optDouble("tiltDeg", 0.0).toFloat().coerceIn(-20f, 20f),
            opacity = o.optDouble("opacity", 0.92).toFloat().coerceIn(0.2f, 1f),
            scale = o.optDouble("scale", 1.0).toFloat().coerceIn(0.5f, 1.8f),
            anchor = anchor,
            borderEnabled = o.optBoolean("borderEnabled", true)
        )
    }

    fun loadDefault(file: File, fallbackHandle: String = ""): WatermarkBadgeConfig {
        if (!file.exists()) {
            val seedHandle = fallbackHandle.trim().let {
                if (it.isBlank()) "@YourPage" else if (it.startsWith("@")) it else "@$it"
            }
            return WatermarkBadgeConfig(handle = seedHandle)
        }
        return runCatching {
            fromJson(JSONObject(file.readText()))
        }.getOrElse { WatermarkBadgeConfig() }
    }

    fun saveDefault(file: File, config: WatermarkBadgeConfig) {
        runCatching {
            file.parentFile?.mkdirs()
            file.writeText(toJson(config).toString())
        }
    }

    fun loadPresets(file: File): List<WatermarkBadgeConfig> {
        if (!file.exists()) return emptyList()
        return runCatching {
            val arr = JSONArray(file.readText())
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    add(fromJson(o))
                }
            }
        }.getOrDefault(emptyList())
    }

    fun savePresets(file: File, presets: List<WatermarkBadgeConfig>) {
        runCatching {
            file.parentFile?.mkdirs()
            val arr = JSONArray()
            presets.forEach { arr.put(toJson(it)) }
            file.writeText(arr.toString())
        }
    }
}

/**
 * Renders crisp transparent PNG creator watermark badges using pure Android Canvas
 * (zero copyrighted third-party logo assets — icons are crisp vector badges).
 */
object WatermarkBadgeRenderer {

    fun renderToBitmap(
        config: WatermarkBadgeConfig,
        targetHeightPx: Int = 96
    ): Bitmap {
        val h = targetHeightPx.coerceIn(48, 256)
        val scale = h / 96f
        val textSize = 36f * scale
        val padH = when (config.style) {
            WatermarkStyle.DUAL_BAR -> 26f * scale
            WatermarkStyle.MINIMAL_TAG -> 22f * scale
            else -> 24f * scale
        }
        val iconSize = 44f * scale
        val iconGap = 8f * scale
        val outerPad = 14f * scale
        val handleText = config.formattedHandle

        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = config.textColorHex.toInt()
            this.textSize = textSize
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            letterSpacing = 0.03f
        }
        val textW = textPaint.measureText(handleText)
        val icons = if (config.style == WatermarkStyle.MINIMAL_TAG) emptyList() else config.icons.take(3)
        val iconsBlockW = if (icons.isNotEmpty()) {
            icons.size * iconSize + (icons.size - 1) * iconGap + 14f * scale
        } else 0f

        val dotBlockW = if (config.style == WatermarkStyle.MINIMAL_TAG) 20f * scale else 0f
        val barAccentW = if (config.style == WatermarkStyle.DUAL_BAR) 18f * scale else 0f

        val bodyH = when (config.style) {
            WatermarkStyle.ANGLED_RIBBON -> 64f * scale
            WatermarkStyle.MINIMAL_TAG -> 56f * scale
            else -> 68f * scale
        }
        val bodyW = (barAccentW + padH * 2f + iconsBlockW + dotBlockW + textW).coerceAtLeast(180f * scale)
        val canvasW = (bodyW + outerPad * 2f + 10f * scale).roundToInt().coerceAtLeast(120)
        val canvasH = (bodyH + outerPad * 2f + 12f * scale).roundToInt().coerceAtLeast(56)

        val bmp = Bitmap.createBitmap(canvasW, canvasH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val left = (canvasW - bodyW) / 2f
        val top = (canvasH - bodyH) / 2f
        val bodyRect = RectF(left, top, left + bodyW, top + bodyH)

        when (config.style) {
            WatermarkStyle.SOCIAL_PILL -> {
                val radius = bodyH / 2f
                drawShadow(canvas, bodyRect, radius, scale)
                val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.FILL
                    color = config.bgColorHex.toInt()
                }
                canvas.drawRoundRect(bodyRect, radius, radius, bgPaint)
                if (config.borderEnabled) {
                    val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        style = Paint.Style.STROKE
                        strokeWidth = max(1.5f, 2.5f * scale)
                        color = applyAlpha(config.accentColorHex.toInt(), 210)
                    }
                    canvas.drawRoundRect(bodyRect, radius, radius, strokePaint)
                }
            }
            WatermarkStyle.ANGLED_RIBBON -> {
                val radius = 12f * scale
                // Signature offset accent stripe peeking behind the dark badge
                val accentRect = RectF(
                    bodyRect.left - 6f * scale,
                    bodyRect.top + 6f * scale,
                    bodyRect.right + 6f * scale,
                    bodyRect.bottom + 6f * scale
                )
                drawShadow(canvas, accentRect, radius, scale)
                val accentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.FILL
                    color = config.accentColorHex.toInt()
                }
                canvas.drawRoundRect(accentRect, radius, radius, accentPaint)
                val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.FILL
                    color = config.bgColorHex.toInt()
                }
                canvas.drawRoundRect(bodyRect, radius, radius, bgPaint)
                if (config.borderEnabled) {
                    val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        style = Paint.Style.STROKE
                        strokeWidth = max(1.5f, 2f * scale)
                        color = Color.argb(120, 255, 255, 255)
                    }
                    canvas.drawRoundRect(bodyRect, radius, radius, strokePaint)
                }
            }
            WatermarkStyle.MINIMAL_TAG -> {
                val radius = bodyH / 2f
                val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.FILL
                    color = config.bgColorHex.toInt()
                }
                canvas.drawRoundRect(bodyRect, radius, radius, bgPaint)
                if (config.borderEnabled) {
                    val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        style = Paint.Style.STROKE
                        strokeWidth = max(1f, 2f * scale)
                        color = Color.argb(140, 255, 255, 255)
                    }
                    canvas.drawRoundRect(bodyRect, radius, radius, strokePaint)
                }
            }
            WatermarkStyle.DUAL_BAR -> {
                val radius = 12f * scale
                drawShadow(canvas, bodyRect, radius, scale)
                canvas.save()
                val clipPath = android.graphics.Path().apply {
                    addRoundRect(bodyRect, radius, radius, android.graphics.Path.Direction.CW)
                }
                canvas.clipPath(clipPath)
                val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.FILL
                    color = config.bgColorHex.toInt()
                }
                canvas.drawRect(bodyRect, bgPaint)
                val accentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.FILL
                    color = config.accentColorHex.toInt()
                }
                canvas.drawRect(bodyRect.left, bodyRect.top, bodyRect.left + barAccentW, bodyRect.bottom, accentPaint)
                canvas.restore()
                if (config.borderEnabled) {
                    val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        style = Paint.Style.STROKE
                        strokeWidth = max(1.5f, 2f * scale)
                        color = applyAlpha(config.accentColorHex.toInt(), 200)
                    }
                    canvas.drawRoundRect(bodyRect, radius, radius, strokePaint)
                }
            }
        }

        // Draw crisp vector social icon pills or minimal dot
        var cursorX = bodyRect.left + barAccentW + padH
        val cy = bodyRect.centerY()
        if (config.style == WatermarkStyle.MINIMAL_TAG) {
            val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.FILL
                color = config.accentColorHex.toInt()
            }
            canvas.drawCircle(cursorX + 6f * scale, cy, 6f * scale, dotPaint)
            cursorX += dotBlockW
        } else {
            val badgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
            val badgeStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = max(1f, 1.8f * scale)
                color = Color.argb(140, 255, 255, 255)
            }
            val glyphPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textAlign = Paint.Align.CENTER
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
            icons.forEach { icon ->
                val ir = RectF(cursorX, cy - iconSize / 2f, cursorX + iconSize, cy + iconSize / 2f)
                badgePaint.color = icon.badgeColorHex.toInt()
                val cr = if (icon == SocialBadgeIcon.YOUTUBE) 10f * scale else iconSize / 2f
                canvas.drawRoundRect(ir, cr, cr, badgePaint)
                if (icon == SocialBadgeIcon.X || icon == SocialBadgeIcon.THREADS) {
                    canvas.drawRoundRect(ir, cr, cr, badgeStroke)
                }
                glyphPaint.textSize = when (icon.glyph.length) {
                    1 -> 24f * scale
                    else -> 18f * scale
                }
                val gfm = glyphPaint.fontMetrics
                canvas.drawText(icon.glyph, ir.centerX(), ir.centerY() - (gfm.ascent + gfm.descent) / 2f, glyphPaint)
                cursorX += iconSize + iconGap
            }
            if (icons.isNotEmpty()) {
                cursorX += 6f * scale
            }
        }

        // Draw handle text centered vertically
        val fm = textPaint.fontMetrics
        val baseline = cy - (fm.ascent + fm.descent) / 2f
        canvas.drawText(handleText, cursorX, baseline, textPaint)

        return bmp
    }

    fun renderToPngFile(config: WatermarkBadgeConfig, outFile: File, targetHeightPx: Int = 112): File {
        outFile.parentFile?.mkdirs()
        val bmp = renderToBitmap(config, targetHeightPx = targetHeightPx)
        try {
            FileOutputStream(outFile).use { fos ->
                bmp.compress(Bitmap.CompressFormat.PNG, 100, fos)
            }
        } finally {
            bmp.recycle()
        }
        return outFile
    }

    private fun drawShadow(canvas: Canvas, rect: RectF, radius: Float, scale: Float) {
        val shadowRect = RectF(rect.left, rect.top + 3f * scale, rect.right, rect.bottom + 5f * scale)
        val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = Color.argb(90, 0, 0, 0)
        }
        canvas.drawRoundRect(shadowRect, radius, radius, shadowPaint)
    }

    private fun applyAlpha(color: Int, alpha: Int): Int {
        return Color.argb(alpha.coerceIn(0, 255), Color.red(color), Color.green(color), Color.blue(color))
    }
}
