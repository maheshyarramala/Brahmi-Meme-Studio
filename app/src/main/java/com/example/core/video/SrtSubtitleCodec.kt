package com.example.core.video

import com.example.domain.model.CaptionAnimationPreset
import com.example.domain.model.TextOverlayClip
import java.util.Locale

/**
 * Pure Kotlin, offline UTF-8 SRT subtitle parser and exporter.
 * Preserves English, Telugu, Hindi, and multiline cues with millisecond precision.
 */
object SrtSubtitleCodec {

    private val TIME_RANGE_REGEX = Regex(
        """(\d{1,2}):(\d{2}):(\d{2})[,.](\d{3})\s*-->\s*(\d{1,2}):(\d{2}):(\d{2})[,.](\d{3})"""
    )

    fun parseSrt(
        rawSrt: String,
        defaultFontId: String = "noto_sans_telugu",
        defaultColorHex: Long = 0xFFFFFFFFL
    ): List<TextOverlayClip> {
        val normalized = rawSrt.replace("\r\n", "\n").replace('\r', '\n').trim()
        if (normalized.isEmpty()) return emptyList()
        val blocks = normalized.split(Regex("""\n{2,}"""))
        val clips = mutableListOf<TextOverlayClip>()
        for (block in blocks) {
            val lines = block.lines().map { it.trimEnd() }.filter { it.isNotBlank() }
            if (lines.size < 2) continue
            val timeIdx = lines.indexOfFirst { TIME_RANGE_REGEX.containsMatchIn(it) }
            if (timeIdx < 0) continue
            val match = TIME_RANGE_REGEX.find(lines[timeIdx]) ?: continue
            val startMs = toMs(
                match.groupValues[1].toLong(),
                match.groupValues[2].toLong(),
                match.groupValues[3].toLong(),
                match.groupValues[4].toLong()
            )
            val endMs = toMs(
                match.groupValues[5].toLong(),
                match.groupValues[6].toLong(),
                match.groupValues[7].toLong(),
                match.groupValues[8].toLong()
            )
            if (endMs <= startMs) continue
            val body = lines.drop(timeIdx + 1).joinToString("\n").trim()
            if (body.isBlank()) continue
            clips.add(
                TextOverlayClip(
                    text = body,
                    isSubtitle = true,
                    timelineStartMs = startMs,
                    durationMs = (endMs - startMs).coerceAtLeast(200L),
                    y = 0.84f,
                    fontId = defaultFontId,
                    textColorHex = defaultColorHex,
                    backgroundColorHex = 0xBB0A0D16L,
                    animationPreset = CaptionAnimationPreset.FADE
                )
            )
        }
        return clips
    }

    fun exportSrt(clips: List<TextOverlayClip>): String {
        val sorted = clips
            .filter { it.text.isNotBlank() }
            .sortedBy { it.timelineStartMs }
        if (sorted.isEmpty()) return ""
        return buildString {
            sorted.forEachIndexed { idx, clip ->
                val start = clip.timelineStartMs.coerceAtLeast(0L)
                val end = (start + clip.durationMs.coerceAtLeast(200L))
                append(idx + 1).append('\n')
                append(formatTimestamp(start)).append(" --> ").append(formatTimestamp(end)).append('\n')
                append(clip.text.trim()).append("\n\n")
            }
        }.trimEnd() + "\n"
    }

    private fun toMs(hours: Long, minutes: Long, seconds: Long, millis: Long): Long =
        ((hours * 3600L) + (minutes * 60L) + seconds) * 1000L + millis

    fun formatTimestamp(ms: Long): String {
        val clamped = ms.coerceAtLeast(0L)
        val h = clamped / 3_600_000L
        val m = (clamped % 3_600_000L) / 60_000L
        val s = (clamped % 60_000L) / 1_000L
        val milli = clamped % 1_000L
        return String.format(Locale.US, "%02d:%02d:%02d,%03d", h, m, s, milli)
    }
}
