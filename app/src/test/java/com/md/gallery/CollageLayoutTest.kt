package com.md.gallery

import com.md.gallery.util.CollagePreset
import com.md.gallery.util.collageRects
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CollageLayoutTest {
    @Test fun everyPresetReturnsOneRectPerImageInsideUnitSquare() {
        for (p in CollagePreset.entries) for (n in 2..9) {
            val rects = collageRects(p, n)
            assertEquals("$p $n", n, rects.size)
            rects.forEach { r ->
                assertTrue("$p $n $r", r.l >= 0f && r.t >= 0f && r.r <= 1.0001f && r.b <= 1.0001f && r.r > r.l && r.b > r.t)
            }
        }
    }

    @Test fun gridOfFourIsTwoByTwo() {
        val r = collageRects(CollagePreset.GRID, 4)
        assertEquals(0.5f, r[0].r, 0.001f)
        assertEquals(0.5f, r[0].b, 0.001f)
    }

    @Test fun gridCellsDoNotOverlapArea() {
        val area = collageRects(CollagePreset.GRID, 5).sumOf { ((it.r - it.l) * (it.b - it.t)).toDouble() }
        assertEquals(1.0, area, 0.001)
    }
}
