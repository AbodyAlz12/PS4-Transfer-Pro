package com.abody.ps4transfer

import java.util.Locale

internal object ByteSizeFormatter {
    fun format(bytes: Long): String {
        val safe = bytes.coerceAtLeast(0L)
        val value = when {
            safe < 1000L -> safe.toString() + " B"
            safe < 1_000_000L -> String.format(Locale.US, "%.1f KB", safe / 1000.0)
            safe < 1_000_000_000L -> String.format(Locale.US, "%.1f MB", safe / 1_000_000.0)
            else -> String.format(Locale.US, "%.2f GB", safe / 1_000_000_000.0)
        }
        return "\u2066$value\u2069"
    }
}
