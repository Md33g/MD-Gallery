package com.md.gallery

import com.md.gallery.util.dHash
import com.md.gallery.util.groupSimilar
import com.md.gallery.util.hamming
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DHashTest {
    @Test fun flatImageHashesToZero() = assertEquals(0L, dHash(IntArray(72) { 100 }))

    @Test fun gradientSetsAllBits() = assertEquals(-1L, dHash(IntArray(72) { 255 - (it % 9) * 20 }))

    @Test fun hammingCountsDifferingBits() {
        assertEquals(0, hamming(5L, 5L))
        assertEquals(2, hamming(0b1010L, 0b0000L))
    }

    @Test fun groupsNearDuplicatesOnly() {
        val rows = listOf(1L to 0L, 2L to 0b111L, 3L to -1L, 4L to (-1L xor 1L), 5L to 0x0F0F_0F0F_0F0F_0F0FL)
        val groups = groupSimilar(rows, 3).map { it.sorted() }.toSet()
        assertEquals(setOf(listOf(1L, 2L), listOf(3L, 4L)), groups)
    }

    @Test fun noGroupsForDistinctHashes() {
        assertTrue(groupSimilar(listOf(1L to 0L, 2L to 0x00FF_00FF_00FF_00FFL), 3).isEmpty())
    }
}
