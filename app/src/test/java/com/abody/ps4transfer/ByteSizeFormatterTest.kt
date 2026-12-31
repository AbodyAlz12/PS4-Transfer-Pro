package com.abody.ps4transfer

import org.junit.Assert.assertEquals
import org.junit.Test

class ByteSizeFormatterTest {
    @Test
    fun valuesAtAndAboveOneThousandMiBUseGigabytes() {
        assertEquals("\u20661.00 GB\u2069", ByteSizeFormatter.format(1000L * 1024 * 1024))
        assertEquals("\u20660.99 GB\u2069", ByteSizeFormatter.format(1015L * 1024 * 1024))
    }

    @Test
    fun valuesBelowOneThousandMiBRemainMegabytes() {
        assertEquals("\u2066999.0 MB\u2069", ByteSizeFormatter.format(999L * 1024 * 1024))
    }

    @Test
    fun negativeSizesAreClampedToZero() {
        assertEquals("\u20660 B\u2069", ByteSizeFormatter.format(-10L))
    }
}
