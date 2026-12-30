package com.example.core.typography

/** Half-open character range inside stripped plain text representing a highlighted span. */
data class HighlightSpan(val start: Int, val end: Int)

/** Plain caption text with paired *...* markers removed plus their corresponding highlight ranges. */
data class ParsedHighlightText(
    val plainText: String,
    val spans: List<HighlightSpan>
)

/**
 * Pure-Kotlin parser and editor helper for inline two-tone caption highlighting.
 * Only paired `*word*` or `*multi word*` markers on the same line are highlighted, so
 * standalone leading role tags like `*Character` or `*Everyone` remain completely literal.
 */
object InlineHighlightParser {
    private val pairedPattern = Regex("\\*([^*\\n]+)\\*")

    fun parse(raw: String): ParsedHighlightText {
        val matches = pairedPattern.findAll(raw).toList()
        if (matches.isEmpty()) return ParsedHighlightText(raw, emptyList())
        val sb = StringBuilder(raw.length)
        val spans = mutableListOf<HighlightSpan>()
        var cursor = 0
        for (m in matches) {
            sb.append(raw, cursor, m.range.first)
            val spanStart = sb.length
            val inner = m.groupValues[1]
            sb.append(inner)
            if (sb.length > spanStart) {
                spans.add(HighlightSpan(spanStart, sb.length))
            }
            cursor = m.range.last + 1
        }
        sb.append(raw, cursor, raw.length)
        return ParsedHighlightText(sb.toString(), spans)
    }

    fun hasHighlights(raw: String): Boolean = pairedPattern.containsMatchIn(raw)

    /** Removes all paired `*...*` highlight markers while keeping single literal asterisks. */
    fun clearHighlights(raw: String): String = pairedPattern.replace(raw) { it.groupValues[1] }

    /**
     * Tokenizes raw caption words for quick tap-to-highlight chips.
     * Preserves each token's exact raw range so toggling stays whitespace-safe.
     */
    data class WordToken(val text: String, val start: Int, val end: Int, val isHighlighted: Boolean)

    fun tokenizeForToggle(raw: String): List<WordToken> {
        val rawRanges = pairedPattern.findAll(raw).map { it.range }.toList()
        val result = mutableListOf<WordToken>()
        var idx = 0
        while (idx < raw.length) {
            if (raw[idx].isWhitespace()) {
                idx++
            } else {
                val start = idx
                while (idx < raw.length && !raw[idx].isWhitespace()) idx++
                val tokenRaw = raw.substring(start, idx)
                val insideSpan = rawRanges.any { start >= it.first && (idx - 1) <= it.last }
                val display = clearHighlights(tokenRaw).trim('*').ifBlank { tokenRaw }
                result.add(WordToken(text = display, start = start, end = idx, isHighlighted = insideSpan))
            }
        }
        return result
    }

    /** Toggles highlight around the token at [tokenIndex]. Handles single words and unwrapping paired spans cleanly. */
    fun toggleToken(raw: String, tokenIndex: Int): String {
        val tokens = tokenizeForToggle(raw)
        if (tokenIndex !in tokens.indices) return raw
        val target = tokens[tokenIndex]
        val tokenRaw = raw.substring(target.start, target.end)

        // If directly wrapped as *word*, unwrap it cleanly
        if (tokenRaw.length >= 3 && tokenRaw.startsWith('*') && tokenRaw.endsWith('*') && tokenRaw.indexOf('*', 1) == tokenRaw.lastIndex) {
            return raw.substring(0, target.start) + tokenRaw.substring(1, tokenRaw.length - 1) + raw.substring(target.end)
        }
        // If inside a multi-word *...* span, remove the surrounding span markers cleanly
        val enclosing = pairedPattern.findAll(raw).firstOrNull { target.start >= it.range.first && (target.end - 1) <= it.range.last }
        if (enclosing != null) {
            val inner = enclosing.groupValues[1]
            return raw.substring(0, enclosing.range.first) + inner + raw.substring(enclosing.range.last + 1)
        }
        // Otherwise wrap this single word
        return raw.substring(0, target.start) + "*$tokenRaw*" + raw.substring(target.end)
    }
}
