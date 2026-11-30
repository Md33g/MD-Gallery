package com.md.gallery.data.media

import android.content.ContentResolver
import android.content.ContentUris
import android.database.ContentObserver
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import androidx.paging.PagingSource
import androidx.paging.PagingState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.random.Random

/**
 * Offset/limit paging straight from MediaStore with placeholders (exact item count),
 * so deep scrolling and the viewer pager can jump to any index.
 */
class MediaPagingSource(
    private val resolver: ContentResolver,
    private val q: MediaQuery,
    private val sort: SortOrder,
) : PagingSource<Int, MediaItem>() {

    private val uri = MediaStore.Files.getContentUri("external")
    private val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
        override fun onChange(selfChange: Boolean) = invalidate()
    }
    private var randomIds: List<Long>? = null

    init {
        resolver.registerContentObserver(uri, true, observer)
        registerInvalidatedCallback { resolver.unregisterContentObserver(observer) }
    }

    override fun getRefreshKey(state: PagingState<Int, MediaItem>): Int? =
        state.anchorPosition?.let { (it - state.config.initialLoadSize / 2).coerceAtLeast(0) }

    override suspend fun load(params: LoadParams<Int>): LoadResult<Int, MediaItem> {
        val key = params.key ?: 0
        val (offset, limit) = when (params) {
            is LoadParams.Prepend -> {
                val s = (key - params.loadSize).coerceAtLeast(0)
                s to (key - s)
            }
            else -> key to params.loadSize
        }
        return try {
            withContext(Dispatchers.IO) {
                val total = if (params is LoadParams.Refresh) count() else -1
                val items = if (sort == SortOrder.RANDOM) randomPage(offset, limit) else query(offset, limit)
                LoadResult.Page(
                    data = items,
                    prevKey = if (offset > 0) offset else null,
                    nextKey = if (items.size < limit) null else offset + items.size,
                    itemsBefore = if (total >= 0) offset else LoadResult.Page.COUNT_UNDEFINED,
                    itemsAfter = if (total >= 0) (total - offset - items.size).coerceAtLeast(0) else LoadResult.Page.COUNT_UNDEFINED,
                )
            }
        } catch (e: Exception) {
            LoadResult.Error(e)
        }
    }

    private fun baseArgs(): Bundle {
        val (sel, args) = q.selection(Build.VERSION.SDK_INT >= 29)
        return Bundle().apply {
            putString(ContentResolver.QUERY_ARG_SQL_SELECTION, sel)
            putStringArray(ContentResolver.QUERY_ARG_SQL_SELECTION_ARGS, args.toTypedArray())
            if (q.trashed && Build.VERSION.SDK_INT >= 30) {
                putInt(MediaStore.QUERY_ARG_MATCH_TRASHED, MediaStore.MATCH_ONLY)
            }
        }
    }

    private fun count(): Int {
        if (sort == SortOrder.RANDOM) return allIds().size
        return resolver.query(uri, arrayOf("_id"), baseArgs(), null)?.use { it.count } ?: 0
    }

    private fun allIds(): List<Long> = randomIds ?: run {
        val out = ArrayList<Long>()
        resolver.query(uri, arrayOf("_id"), baseArgs(), null)?.use { c -> while (c.moveToNext()) out += c.getLong(0) }
        out.shuffle(Random(q.seed))
        randomIds = out
        out
    }

    private fun randomPage(offset: Int, limit: Int): List<MediaItem> {
        val ids = allIds().drop(offset).take(limit)
        if (ids.isEmpty()) return emptyList()
        val byId = query(0, ids.size, extraSelection = "_id IN (${ids.joinToString(",")})").associateBy { it.id }
        return ids.mapNotNull { byId[it] }
    }

    private fun query(offset: Int, limit: Int, extraSelection: String? = null): List<MediaItem> {
        val trashed = q.trashed && Build.VERSION.SDK_INT >= 30
        val projection = buildList {
            addAll(listOf("_id", "_display_name", "media_type", "date_added", "_size", "width", "height"))
            if (trashed) add("date_expires")
        }.toTypedArray()
        val args = baseArgs().apply {
            if (extraSelection != null) {
                putString(
                    ContentResolver.QUERY_ARG_SQL_SELECTION,
                    "${getString(ContentResolver.QUERY_ARG_SQL_SELECTION)} AND $extraSelection",
                )
            }
            val (cols, desc) = when (sort) {
                SortOrder.NEWEST, SortOrder.RANDOM -> arrayOf("date_added", "_id") to true
                SortOrder.OLDEST -> arrayOf("date_added", "_id") to false
                SortOrder.LARGEST -> arrayOf("_size", "_id") to true
                SortOrder.SMALLEST -> arrayOf("_size", "_id") to false
                SortOrder.MODIFIED -> arrayOf("date_modified", "_id") to true
                SortOrder.NAME -> arrayOf("_display_name", "_id") to false
            }
            putStringArray(ContentResolver.QUERY_ARG_SORT_COLUMNS, cols)
            putInt(
                ContentResolver.QUERY_ARG_SORT_DIRECTION,
                if (desc) ContentResolver.QUERY_SORT_DIRECTION_DESCENDING else ContentResolver.QUERY_SORT_DIRECTION_ASCENDING,
            )
            putInt(ContentResolver.QUERY_ARG_LIMIT, limit)
            putInt(ContentResolver.QUERY_ARG_OFFSET, offset)
        }
        val out = ArrayList<MediaItem>(limit)
        resolver.query(uri, projection, args, null)?.use { c ->
            val iId = c.getColumnIndexOrThrow("_id")
            val iName = c.getColumnIndexOrThrow("_display_name")
            val iType = c.getColumnIndexOrThrow("media_type")
            val iDate = c.getColumnIndexOrThrow("date_added")
            val iSize = c.getColumnIndexOrThrow("_size")
            val iW = c.getColumnIndexOrThrow("width")
            val iH = c.getColumnIndexOrThrow("height")
            val iExp = if (trashed) c.getColumnIndexOrThrow("date_expires") else -1
            while (c.moveToNext()) {
                val id = c.getLong(iId)
                val video = c.getInt(iType) == MediaStore.Files.FileColumns.MEDIA_TYPE_VIDEO
                val base = if (video) MediaStore.Video.Media.EXTERNAL_CONTENT_URI else MediaStore.Images.Media.EXTERNAL_CONTENT_URI
                out += MediaItem(
                    id = id,
                    uri = ContentUris.withAppendedId(base, id),
                    name = c.getString(iName).orEmpty(),
                    isVideo = video,
                    dateAddedMs = c.getLong(iDate) * 1000L,
                    sizeBytes = c.getLong(iSize),
                    width = c.getInt(iW),
                    height = c.getInt(iH),
                    expiresMs = if (iExp >= 0) c.getLong(iExp) * 1000L else 0L,
                )
            }
        }
        return out
    }
}
