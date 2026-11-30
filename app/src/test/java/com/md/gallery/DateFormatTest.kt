package com.md.gallery

import com.md.gallery.data.settings.DateStyle
import com.md.gallery.util.formatDate
import com.md.gallery.util.formatSize
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset

class DateFormatTest {
    private val today = LocalDate.of(2026, 3, 10)
    private fun ms(y: Int, m: Int, d: Int) = LocalDate.of(y, m, d).atTime(12, 0).toInstant(ZoneOffset.UTC).toEpochMilli()

    @Test fun iso() = assertEquals("2026-03-09", formatDate(ms(2026, 3, 9), DateStyle.ISO, today, ZoneOffset.UTC))
    @Test fun relativeToday() = assertEquals("Today", formatDate(ms(2026, 3, 10), DateStyle.RELATIVE, today, ZoneOffset.UTC))
    @Test fun relativeYesterday() = assertEquals("Yesterday", formatDate(ms(2026, 3, 9), DateStyle.RELATIVE, today, ZoneOffset.UTC))
    @Test fun sizes() {
        assertEquals("512 B", formatSize(512))
        assertEquals("2.0 MB", formatSize(2L shl 20))
    }
}
