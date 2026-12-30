package com.example.core.common

/**
 * Social media and custom canvas preset specification.
 * Safe areas are expressed as normalized fractions of width/height.
 */
data class CanvasPreset(
    val id: String,
    val name: String,
    val shortLabel: String,
    val platform: String,
    val widthPx: Int,
    val heightPx: Int,
    val safeTopFraction: Float = 0.08f,
    val safeBottomFraction: Float = 0.12f,
    val safeSideFraction: Float = 0.06f,
    val isCustom: Boolean = false
) {
    val aspectRatio: Float
        get() = if (heightPx > 0) widthPx.toFloat() / heightPx.toFloat() else 1f

    val ratioLabel: String
        get() {
            val g = gcd(widthPx.coerceAtLeast(1), heightPx.coerceAtLeast(1))
            val rw = widthPx / g
            val rh = heightPx / g
            return if (rw <= 32 && rh <= 32) "$rw:$rh" else "${widthPx}×${heightPx}"
        }

    private fun gcd(a: Int, b: Int): Int = if (b == 0) a else gcd(b, a % b)
}

object CanvasPresets {
    val INSTAGRAM_SQUARE = CanvasPreset(
        id = "ig_square",
        name = "Instagram Square",
        shortLabel = "1:1",
        platform = "Instagram",
        widthPx = 1080,
        heightPx = 1080,
        safeTopFraction = 0.06f,
        safeBottomFraction = 0.06f,
        safeSideFraction = 0.06f
    )
    val INSTAGRAM_PORTRAIT = CanvasPreset(
        id = "ig_portrait",
        name = "Instagram Portrait",
        shortLabel = "4:5",
        platform = "Instagram",
        widthPx = 1080,
        heightPx = 1350,
        safeTopFraction = 0.07f,
        safeBottomFraction = 0.08f,
        safeSideFraction = 0.06f
    )
    val INSTAGRAM_REELS = CanvasPreset(
        id = "ig_reels",
        name = "Instagram Story / Reels",
        shortLabel = "9:16",
        platform = "Instagram",
        widthPx = 1080,
        heightPx = 1920,
        safeTopFraction = 0.12f,
        safeBottomFraction = 0.18f,
        safeSideFraction = 0.06f
    )
    val YOUTUBE_SHORTS = CanvasPreset(
        id = "yt_shorts",
        name = "YouTube Shorts",
        shortLabel = "9:16",
        platform = "YouTube",
        widthPx = 1080,
        heightPx = 1920,
        safeTopFraction = 0.10f,
        safeBottomFraction = 0.20f,
        safeSideFraction = 0.08f
    )
    val YOUTUBE_THUMBNAIL = CanvasPreset(
        id = "yt_thumb",
        name = "YouTube Thumbnail",
        shortLabel = "16:9",
        platform = "YouTube",
        widthPx = 1280,
        heightPx = 720,
        safeTopFraction = 0.06f,
        safeBottomFraction = 0.10f,
        safeSideFraction = 0.05f
    )
    val FACEBOOK_POST = CanvasPreset(
        id = "fb_post",
        name = "Facebook Post",
        shortLabel = "1.9:1",
        platform = "Facebook",
        widthPx = 1200,
        heightPx = 630,
        safeTopFraction = 0.07f,
        safeBottomFraction = 0.07f,
        safeSideFraction = 0.05f
    )
    val WHATSAPP_STATUS = CanvasPreset(
        id = "wa_status",
        name = "WhatsApp Status",
        shortLabel = "9:16",
        platform = "WhatsApp",
        widthPx = 1080,
        heightPx = 1920,
        safeTopFraction = 0.12f,
        safeBottomFraction = 0.16f,
        safeSideFraction = 0.06f
    )

    val PORTRAIT_3_4 = CanvasPreset(
        id = "portrait_3_4",
        name = "Portrait 3:4",
        shortLabel = "3:4",
        platform = "Poster",
        widthPx = 1080,
        heightPx = 1440,
        safeTopFraction = 0.06f,
        safeBottomFraction = 0.06f,
        safeSideFraction = 0.05f
    )

    val all: List<CanvasPreset> = listOf(
        INSTAGRAM_SQUARE,
        INSTAGRAM_PORTRAIT,
        PORTRAIT_3_4,
        INSTAGRAM_REELS,
        YOUTUBE_SHORTS,
        YOUTUBE_THUMBNAIL,
        FACEBOOK_POST,
        WHATSAPP_STATUS
    )

    fun custom(widthPx: Int, heightPx: Int): CanvasPreset {
        val w = widthPx.coerceIn(256, 4096)
        val h = heightPx.coerceIn(256, 4096)
        return CanvasPreset(
            id = "custom_${w}x${h}",
            name = "Custom ($w×$h)",
            shortLabel = "${w}×${h}",
            platform = "Custom",
            widthPx = w,
            heightPx = h,
            isCustom = true
        )
    }

    fun byId(id: String): CanvasPreset = all.find { it.id == id } ?: INSTAGRAM_SQUARE
}
