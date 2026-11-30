package com.md.gallery

import com.md.gallery.data.media.MediaQuery
import com.md.gallery.data.media.TypeFilter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MediaQueryTest {
    @Test fun defaultQueryIsImagesAndVideos() {
        val (sel, args) = MediaQuery().selection(true)
        assertEquals("media_type IN (1,3)", sel)
        assertTrue(args.isEmpty())
    }

    @Test fun emptyIdListMatchesNothing() {
        assertTrue(MediaQuery(ids = emptyList()).selection(true).first.contains("1=0"))
    }

    @Test fun textSearchUnionsTagMatches() {
        val (sel, args) = MediaQuery(text = "beach", textOrIds = listOf(4, 9)).selection(true)
        assertTrue(sel.contains("_display_name LIKE ? OR _id IN (4,9)"))
        assertEquals(listOf("%beach%"), args)
    }

    @Test fun legacyDevicesUseDataColumn() {
        val (sel, _) = MediaQuery(pathLike = "DCIM/Camera").selection(false)
        assertTrue(sel.contains("_data LIKE ?"))
        assertTrue(MediaQuery(pathLike = "x").selection(true).first.contains("relative_path LIKE ?"))
    }

    @Test fun excludesFoldersAndExtensions() {
        val (sel, args) = MediaQuery().withFilters(listOf("WhatsApp*"), listOf("gif")).selection(true)
        assertTrue(sel.contains("relative_path NOT LIKE ?"))
        assertTrue(sel.contains("_display_name NOT LIKE ?"))
        assertEquals(listOf("%WhatsApp%", "%.gif"), args)
    }

    @Test fun trashQueryIgnoresUserFilters() {
        assertEquals(emptyList<String>(), MediaQuery(trashed = true).withFilters(listOf("a"), listOf("b")).excludePaths)
    }

    @Test fun typeFilterAndRanges() {
        val (sel, args) = MediaQuery(type = TypeFilter.VIDEOS, minSize = 10, fromMs = 5000).selection(true)
        assertTrue(sel.startsWith("media_type = 3"))
        assertEquals(listOf("5", "10"), args)
    }
}
