package com.abody.ps4transfer

import java.util.Locale

internal object ByteSizeFormatter {
    fun format(bytes: Long): String {
        val safe = bytes.coerceAtLeast(0L)
        val value = when {
            safe < 1024L -> safe.toString() + " B"
            safe < 1024L * 1024 -> String.format(Locale.US, "%.1f KB", safe / 1024.0)
            safe < 1000L * 1024 * 1024 -> String.format(Locale.US, "%.1f MB", safe / (1024.0 * 1024.0))
            else -> String.format(Locale.US, "%.2f GB", safe / (1024.0 * 1024.0 * 1024.0))
        }
        return "\u2066$value\u2069"
    }
}
