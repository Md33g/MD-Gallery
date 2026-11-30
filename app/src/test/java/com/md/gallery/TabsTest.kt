package com.md.gallery

import com.md.gallery.ui.navigation.Tab
import com.md.gallery.ui.navigation.resolveTabs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TabsTest {
    private val all = Tab.entries.map { it.name }

    @Test fun discoverOnlyWhenEnabled() {
        assertFalse(Tab.Discover in resolveTabs(all, emptySet(), showDiscover = false))
        assertTrue(Tab.Discover in resolveTabs(all, emptySet(), showDiscover = true))
    }

    @Test fun respectsCustomOrderAndAppendsMissing() {
        val tabs = resolveTabs(listOf("Search", "Photos"), emptySet(), false)
        assertEquals(listOf(Tab.Search, Tab.Photos), tabs.take(2))
        assertEquals(Tab.entries.size - 1, tabs.size)
    }

    @Test fun settingsCanNeverBeHidden() {
        assertTrue(Tab.Settings in resolveTabs(all, setOf("Settings"), true))
    }

    @Test fun hidesRequestedTabs() {
        val tabs = resolveTabs(all, setOf("Vault"), false)
        assertFalse(Tab.Vault in tabs)
    }

    @Test fun fallsBackWhenTooManyHidden() {
        val tabs = resolveTabs(all, setOf("Photos", "Albums", "Search", "Vault"), false)
        assertEquals(Tab.entries.size - 1, tabs.size)
    }

    @Test fun ignoresUnknownNames() {
        assertEquals(Tab.entries.size, resolveTabs(listOf("Nope"), emptySet(), true).size)
    }
}
