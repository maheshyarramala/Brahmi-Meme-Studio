package com.example.core.common

import java.util.Locale
import java.util.UUID

fun newId(prefix: String = "id"): String = "${prefix}_${UUID.randomUUID().toString().take(8)}"

/** Formats milliseconds as MM:SS.s (e.g. 01:23.4) or HH:MM:SS when >= 1 hour. */
fun formatTimeMs(ms: Long, includeTenths: Boolean = true): String {
    val safe = ms.coerceAtLeast(0L)
    val totalSeconds = safe / 1000L
    val tenths = ((safe % 1000L) / 100L).toInt()
    val seconds = (totalSeconds % 60L).toInt()
    val minutes = ((totalSeconds / 60L) % 60L).toInt()
    val hours = (totalSeconds / 3600L).toInt()
    return when {
        hours > 0 -> String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
        includeTenths -> String.format(Locale.US, "%02d:%02d.%d", minutes, seconds, tenths)
        else -> String.format(Locale.US, "%02d:%02d", minutes, seconds)
    }
}

/** Formats bytes into a human-readable size label. */
fun formatFileSize(bytes: Long): String {
    val safe = bytes.coerceAtLeast(0L).toDouble()
    return when {
        safe < 1024.0 -> "${safe.toLong()} B"
        safe < 1024.0 * 1024.0 -> String.format(Locale.US, "%.1f KB", safe / 1024.0)
        safe < 1024.0 * 1024.0 * 1024.0 -> String.format(Locale.US, "%.1f MB", safe / (1024.0 * 1024.0))
        else -> String.format(Locale.US, "%.2f GB", safe / (1024.0 * 1024.0 * 1024.0))
    }
}

/** Formats a relative timestamp label ("Just now", "5m ago", etc.). */
fun formatRelativeTime(timestampMs: Long, nowMs: Long = System.currentTimeMillis()): String {
    val diffSec = ((nowMs - timestampMs).coerceAtLeast(0L)) / 1000L
    return when {
        diffSec < 60L -> "Just now"
        diffSec < 3600L -> "${diffSec / 60L}m ago"
        diffSec < 86400L -> "${diffSec / 3600L}h ago"
        diffSec < 604800L -> "${diffSec / 86400L}d ago"
        else -> "${diffSec / 604800L}w ago"
    }
}
