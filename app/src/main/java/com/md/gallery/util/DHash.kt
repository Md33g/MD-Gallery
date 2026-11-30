package com.md.gallery.util

/** 64-bit difference hash from a 9x8 grayscale grid (row-major, 72 values). */
fun dHash(gray: IntArray): Long {
    require(gray.size == 72)
    var h = 0L
    var bit = 0
    for (y in 0 until 8) for (x in 0 until 8) {
        if (gray[y * 9 + x] > gray[y * 9 + x + 1]) h = h or (1L shl bit)
        bit++
    }
    return h
}

fun hamming(a: Long, b: Long): Int = java.lang.Long.bitCount(a xor b)

/**
 * Groups ids whose hashes are within [maxDist] bits. Uses 4 x 16-bit buckets: any pair within
 * distance <= 3 shares at least one identical bucket (pigeonhole), so we avoid the O(n^2) scan.
 */
fun groupSimilar(rows: List<Pair<Long, Long>>, maxDist: Int = 3): List<List<Long>> {
    require(maxDist in 0..3)
    val n = rows.size
    val parent = IntArray(n) { it }
    fun find(x: Int): Int { var r = x; while (parent[r] != r) { parent[r] = parent[parent[r]]; r = parent[r] }; return r }
    for (chunk in 0 until 4) {
        val buckets = HashMap<Long, MutableList<Int>>()
        rows.forEachIndexed { i, r -> buckets.getOrPut((r.second ushr (chunk * 16)) and 0xFFFF) { ArrayList() }.add(i) }
        for (list in buckets.values) {
            if (list.size < 2 || list.size > 400) continue
            for (a in 0 until list.size) for (b in a + 1 until list.size) {
                if (hamming(rows[list[a]].second, rows[list[b]].second) <= maxDist) {
                    val ra = find(list[a]); val rb = find(list[b]); if (ra != rb) parent[ra] = rb
                }
            }
        }
    }
    return (0 until n).groupBy { find(it) }.values.filter { it.size > 1 }.map { g -> g.map { rows[it].first } }
}
