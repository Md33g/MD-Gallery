package com.md.gallery.util

import kotlin.math.ceil
import kotlin.math.sqrt

data class RectN(val l: Float, val t: Float, val r: Float, val b: Float)

enum class CollagePreset(val label: String) {
    GRID("Grid"), ROW("Row"), COLUMN("Column"), HERO_LEFT("Hero left"), HERO_TOP("Hero top"), MOSAIC("Mosaic")
}

private fun rows(counts: List<Int>): List<RectN> {
    val out = ArrayList<RectN>()
    counts.forEachIndexed { r, c ->
        val t = r / counts.size.toFloat()
        val b = (r + 1) / counts.size.toFloat()
        for (i in 0 until c) out += RectN(i / c.toFloat(), t, (i + 1) / c.toFloat(), b)
    }
    return out
}

/** Normalized (0..1) cell rectangles for n images (2..9). Always returns exactly n rectangles. */
fun collageRects(p: CollagePreset, n: Int): List<RectN> {
    require(n >= 1)
    return when (p) {
        CollagePreset.GRID -> {
            val cols = ceil(sqrt(n.toDouble())).toInt()
            val full = n / cols
            val rem = n % cols
            rows(List(full) { cols } + if (rem > 0) listOf(rem) else emptyList())
        }
        CollagePreset.ROW -> rows(listOf(n))
        CollagePreset.COLUMN -> rows(List(n) { 1 })
        CollagePreset.HERO_LEFT -> if (n == 1) listOf(RectN(0f, 0f, 1f, 1f)) else
            listOf(RectN(0f, 0f, 0.6f, 1f)) + List(n - 1) { i -> RectN(0.6f, i / (n - 1f), 1f, (i + 1) / (n - 1f)) }
        CollagePreset.HERO_TOP -> if (n == 1) listOf(RectN(0f, 0f, 1f, 1f)) else
            listOf(RectN(0f, 0f, 1f, 0.6f)) + List(n - 1) { i -> RectN(i / (n - 1f), 0.6f, (i + 1) / (n - 1f), 1f) }
        CollagePreset.MOSAIC -> {
            val counts = ArrayList<Int>()
            var left = n
            var k = 0
            while (left > 0) { val c = minOf(if (k % 2 == 0) 2 else 1, left); counts += c; left -= c; k++ }
            rows(counts)
        }
    }
}
