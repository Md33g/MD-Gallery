package com.md.gallery.data.media

enum class SortOrder(val label: String) {
    NEWEST("Newest"), OLDEST("Oldest"), LARGEST("Largest"), SMALLEST("Smallest"),
    MODIFIED("Recently modified"), NAME("Filename A–Z"), RANDOM("Random")
}

enum class TypeFilter { ALL, IMAGES, VIDEOS }

data class MediaQuery(
    val bucketId: Long? = null,
    val ids: List<Long>? = null,
    val type: TypeFilter = TypeFilter.ALL,
    val text: String = "",
    val textOrIds: List<Long> = emptyList(),
    val fromMs: Long? = null,
    val toMs: Long? = null,
    val minSize: Long? = null,
    val maxSize: Long? = null,
    val pathLike: String? = null,
    val addedAfterMs: Long? = null,
    val trashed: Boolean = false,
    val expiresBeforeMs: Long? = null,
    val sort: SortOrder? = null,
    val excludePaths: List<String> = emptyList(),
    val excludeExt: List<String> = emptyList(),
    val seed: Long = 1L,
) {
    fun withFilters(paths: List<String>, exts: List<String>): MediaQuery =
        if (trashed) this else copy(excludePaths = (excludePaths + paths).distinct(), excludeExt = (excludeExt + exts).distinct())

    /** Returns SQL selection + args. [relativePath] true on Android 10+, else the legacy _data column. */
    fun selection(relativePath: Boolean): Pair<String, List<String>> {
        val c = ArrayList<String>()
        val a = ArrayList<String>()
        val pathCol = if (relativePath) "relative_path" else "_data"
        when (type) {
            TypeFilter.ALL -> c += "media_type IN (1,3)"
            TypeFilter.IMAGES -> c += "media_type = 1"
            TypeFilter.VIDEOS -> c += "media_type = 3"
        }
        bucketId?.let { c += "bucket_id = ?"; a += it.toString() }
        ids?.let { c += if (it.isEmpty()) "1=0" else "_id IN (${it.joinToString(",")})" }
        if (text.isNotBlank()) {
            val or = if (textOrIds.isEmpty()) "" else " OR _id IN (${textOrIds.joinToString(",")})"
            c += "(_display_name LIKE ?$or)"
            a += "%${text.trim()}%"
        }
        fromMs?.let { c += "date_added >= ?"; a += (it / 1000).toString() }
        toMs?.let { c += "date_added <= ?"; a += (it / 1000).toString() }
        addedAfterMs?.let { c += "date_added >= ?"; a += (it / 1000).toString() }
        minSize?.let { c += "_size >= ?"; a += it.toString() }
        maxSize?.let { c += "_size <= ?"; a += it.toString() }
        expiresBeforeMs?.let { c += "date_expires < ?"; a += (it / 1000).toString() }
        pathLike?.let { c += "$pathCol LIKE ?"; a += "%$it%" }
        excludePaths.forEach { g ->
            c += "($pathCol IS NULL OR $pathCol NOT LIKE ?)"
            a += "%" + g.replace('*', '%').replace('?', '_') + "%"
        }
        excludeExt.forEach { e -> c += "_display_name NOT LIKE ?"; a += "%.$e" }
        return c.joinToString(" AND ") to a
    }
}
