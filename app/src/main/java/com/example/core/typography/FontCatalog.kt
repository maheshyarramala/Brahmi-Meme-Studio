package com.example.core.typography

import android.content.Context
import android.graphics.Typeface
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.domain.model.AppFont
import com.example.domain.model.FontCategory
import com.example.domain.model.FontScript
import java.io.File
import java.util.concurrent.ConcurrentHashMap

/**
 * Modular Font Studio catalogue and Typeface resolver.
 * Uses locally bundled static TTF Google Fonts in res/font/ plus user-imported TTF/OTF files.
 * Zero network access required.
 */
object FontCatalog {

    val bundledFonts: List<AppFont> = listOf(
        AppFont(
            id = "anton",
            displayName = "Anton",
            familyName = "Anton",
            category = FontCategory.MEME_BOLD,
            scripts = setOf(FontScript.ENGLISH),
            resName = "anton",
            supportedWeights = listOf(400, 700)
        ),
        AppFont(
            id = "bebas_neue",
            displayName = "Bebas Neue",
            familyName = "Bebas Neue",
            category = FontCategory.MEME_BOLD,
            scripts = setOf(FontScript.ENGLISH),
            resName = "bebas_neue",
            supportedWeights = listOf(400, 700)
        ),
        AppFont(
            id = "bangers",
            displayName = "Bangers",
            familyName = "Bangers",
            category = FontCategory.DECORATIVE,
            scripts = setOf(FontScript.ENGLISH),
            resName = "bangers",
            supportedWeights = listOf(400)
        ),
        AppFont(
            id = "oswald",
            displayName = "Oswald",
            familyName = "Oswald",
            category = FontCategory.DISPLAY,
            scripts = setOf(FontScript.ENGLISH),
            resName = "oswald",
            supportedWeights = listOf(400, 600, 700)
        ),
        AppFont(
            id = "plus_jakarta_sans",
            displayName = "Plus Jakarta Sans",
            familyName = "Plus Jakarta Sans",
            category = FontCategory.DISPLAY,
            scripts = setOf(FontScript.ENGLISH),
            resName = "plus_jakarta_sans",
            supportedWeights = listOf(400, 600, 700)
        ),
        AppFont(
            id = "roboto",
            displayName = "Roboto",
            familyName = "Roboto",
            category = FontCategory.SANS,
            scripts = setOf(FontScript.ENGLISH),
            resName = "roboto",
            supportedWeights = listOf(400, 500, 700),
            licenseInfo = "Apache License 2.0"
        ),
        AppFont(
            id = "open_sans",
            displayName = "Open Sans",
            familyName = "Open Sans",
            category = FontCategory.SANS,
            scripts = setOf(FontScript.ENGLISH),
            resName = "open_sans",
            supportedWeights = listOf(400, 600, 700)
        ),
        AppFont(
            id = "lato",
            displayName = "Lato",
            familyName = "Lato",
            category = FontCategory.SANS,
            scripts = setOf(FontScript.ENGLISH),
            resName = "lato",
            supportedWeights = listOf(400, 700)
        ),
        AppFont(
            id = "playfair_display",
            displayName = "Playfair Display",
            familyName = "Playfair Display",
            category = FontCategory.SERIF,
            scripts = setOf(FontScript.ENGLISH),
            resName = "playfair_display",
            supportedWeights = listOf(400, 700)
        ),
        AppFont(
            id = "pacifico",
            displayName = "Pacifico",
            familyName = "Pacifico",
            category = FontCategory.HANDWRITING,
            scripts = setOf(FontScript.ENGLISH),
            resName = "pacifico",
            supportedWeights = listOf(400)
        ),
        AppFont(
            id = "noto_sans_telugu",
            displayName = "Noto Sans Telugu",
            familyName = "Noto Sans Telugu",
            category = FontCategory.TELUGU,
            scripts = setOf(FontScript.TELUGU, FontScript.ENGLISH),
            resName = "noto_sans_telugu",
            supportedWeights = listOf(400, 600, 700)
        ),
        AppFont(
            id = "noto_sans_devanagari",
            displayName = "Noto Sans Devanagari",
            familyName = "Noto Sans Devanagari",
            category = FontCategory.HINDI,
            scripts = setOf(FontScript.HINDI, FontScript.ENGLISH),
            resName = "noto_sans_devanagari",
            supportedWeights = listOf(400, 600, 700)
        )
    )

    private val typefaceCache = ConcurrentHashMap<String, Typeface>()

    fun fontResId(fontId: String): Int? = when (fontId) {
        "anton" -> R.font.anton
        "bebas_neue" -> R.font.bebas_neue
        "bangers" -> R.font.bangers
        "oswald" -> R.font.oswald
        "plus_jakarta_sans" -> R.font.plus_jakarta_sans
        "roboto" -> R.font.roboto
        "open_sans" -> R.font.open_sans
        "lato" -> R.font.lato
        "playfair_display" -> R.font.playfair_display
        "pacifico" -> R.font.pacifico
        "noto_sans_telugu" -> R.font.noto_sans_telugu
        "noto_sans_devanagari" -> R.font.noto_sans_devanagari
        else -> null
    }

    /** Returns a Compose FontFamily for bundled fonts or falls back cleanly for custom fonts. */
    fun composeFontFamily(fontId: String): FontFamily {
        val res = fontResId(fontId) ?: return FontFamily.SansSerif
        return FontFamily(Font(res, FontWeight.Normal))
    }

    /** Auto-picks a script-safe font ID if text contains Telugu or Devanagari characters, preserving custom fonts that declare support. */
    fun pickFontIdForText(preferredFontId: String, text: String, customFonts: List<AppFont> = emptyList()): String {
        val preferredCustom = customFonts.find { it.id == preferredFontId }
        val hasTelugu = text.any { it.code in 0x0C00..0x0C7F }
        if (hasTelugu && preferredFontId != "noto_sans_telugu") {
            if (preferredCustom?.scripts?.contains(FontScript.TELUGU) != true) {
                return "noto_sans_telugu"
            }
        }
        val hasDevanagari = text.any { it.code in 0x0900..0x097F }
        if (hasDevanagari && preferredFontId != "noto_sans_devanagari") {
            if (preferredCustom?.scripts?.contains(FontScript.HINDI) != true) {
                return "noto_sans_devanagari"
            }
        }
        return preferredFontId
    }

    /** Resolves an Android Typeface for native Canvas rendering (supports custom TTF/OTF files). */
    fun resolveTypeface(
        context: Context,
        fontId: String,
        textForFallback: String = "",
        customFonts: List<AppFont> = emptyList(),
        bold: Boolean = false,
        italic: Boolean = false
    ): Typeface {
        val effectiveId = pickFontIdForText(fontId, textForFallback, customFonts)
        val custom = customFonts.find { it.id == effectiveId }
        val customFile = custom?.customFilePath?.let { File(it) }?.takeIf { it.exists() }
        val isBundled = fontResId(effectiveId) != null
        val cacheKey = if (customFile != null) {
            "${effectiveId}_${customFile.absolutePath}_${customFile.lastModified()}_${bold}_${italic}"
        } else {
            "${effectiveId}_${bold}_${italic}"
        }
        if (isBundled || customFile != null) {
            typefaceCache[cacheKey]?.let { return it }
        }

        val baseTypeface = when {
            customFile != null -> {
                runCatching { Typeface.createFromFile(customFile) }
                    .getOrDefault(Typeface.DEFAULT_BOLD)
            }
            else -> {
                val res = fontResId(effectiveId) ?: R.font.anton
                runCatching { ResourcesCompat.getFont(context, res) }
                    .getOrNull() ?: Typeface.DEFAULT_BOLD
            }
        }
        val style = when {
            bold && italic -> Typeface.BOLD_ITALIC
            bold -> Typeface.BOLD
            italic -> Typeface.ITALIC
            else -> Typeface.NORMAL
        }
        val styled = Typeface.create(baseTypeface, style)
        if (isBundled || customFile != null) {
            typefaceCache[cacheKey] = styled
        }
        return styled
    }

    fun clearCache() {
        typefaceCache.clear()
    }

    /**
     * Validates that a user-imported file is a non-empty TrueType/OpenType/TTC font
     * by checking the SFNT magic header bytes and verifying Typeface.createFromFile succeeds.
     */
    fun isValidFontFile(file: File): Boolean {
        if (!file.exists() || !file.isFile || file.length() < 12L) return false
        val headerValid = runCatching {
            val header = ByteArray(4)
            file.inputStream().use { input ->
                if (input.read(header) != 4) return false
            }
            val b0 = header[0].toInt() and 0xFF
            val b1 = header[1].toInt() and 0xFF
            val b2 = header[2].toInt() and 0xFF
            val b3 = header[3].toInt() and 0xFF
            val isTrueType = b0 == 0x00 && b1 == 0x01 && b2 == 0x00 && b3 == 0x00
            val sig = String(header, Charsets.US_ASCII)
            isTrueType || sig == "OTTO" || sig == "true" || sig == "typ1" || sig == "ttcf"
        }.getOrDefault(false)
        if (!headerValid) return false
        return runCatching { Typeface.createFromFile(file) }.isSuccess
    }
}
