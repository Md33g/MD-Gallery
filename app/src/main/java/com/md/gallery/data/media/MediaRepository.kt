package com.md.gallery.data.media

import android.app.PendingIntent
import android.content.ContentResolver
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.database.ContentObserver
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.webkit.MimeTypeMap
import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingData
import com.md.gallery.data.settings.SettingsRepository
import com.md.gallery.util.Trips
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.File
import java.time.Instant
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class MediaRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val settings: SettingsRepository,
) {
    private val resolver: ContentResolver get() = context.contentResolver
    private val filesUri: Uri = MediaStore.Files.getContentUri("external")

    // ---------- paging ----------
    @OptIn(ExperimentalCoroutinesApi::class)
    fun paged(q: MediaQuery, startIndex: Int = 0): Flow<PagingData<MediaItem>> =
        settings.settings
            .map { Triple(it.sort, it.hiddenPatternList, it.excludedExtList) }
            .distinctUntilChanged()
            .flatMapLatest { (sort, patterns, exts) ->
                Pager(
                    config = PagingConfig(pageSize = 120, initialLoadSize = 240, prefetchDistance = 120, enablePlaceholders = true),
                    initialKey = startIndex,
                    pagingSourceFactory = { MediaPagingSource(resolver, q.withFilters(patterns, exts), q.sort ?: sort) },
                ).flow
            }

    @OptIn(kotlinx.coroutines.FlowPreview::class)
    private fun changes(): Flow<Unit> = callbackFlow {
        val obs = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) { trySend(Unit) }
        }
        resolver.registerContentObserver(filesUri, true, obs)
        trySend(Unit)
        awaitClose { resolver.unregisterContentObserver(obs) }
    }.conflate().debounce(400)

    private suspend fun filtered(base: MediaQuery = MediaQuery()): MediaQuery {
        val s = settings.settings.first()
        return base.withFilters(s.hiddenPatternList, s.excludedExtList)
    }

    private fun cursorArgs(q: MediaQuery, sortCol: String? = null, desc: Boolean = true): Bundle {
        val (sel, args) = q.selection(Build.VERSION.SDK_INT >= 29)
        return Bundle().apply {
            putString(ContentResolver.QUERY_ARG_SQL_SELECTION, sel)
            putStringArray(ContentResolver.QUERY_ARG_SQL_SELECTION_ARGS, args.toTypedArray())
            if (sortCol != null) {
                putStringArray(ContentResolver.QUERY_ARG_SORT_COLUMNS, arrayOf(sortCol))
                putInt(
                    ContentResolver.QUERY_ARG_SORT_DIRECTION,
                    if (desc) ContentResolver.QUERY_SORT_DIRECTION_DESCENDING else ContentResolver.QUERY_SORT_DIRECTION_ASCENDING,
                )
            }
            if (q.trashed && Build.VERSION.SDK_INT >= 30) putInt(MediaStore.QUERY_ARG_MATCH_TRASHED, MediaStore.MATCH_ONLY)
        }
    }

    // ---------- albums ----------
    fun albumsFlow(): Flow<List<AlbumInfo>> = changes().map { loadAlbums() }

    private suspend fun loadAlbums(): List<AlbumInfo> = withContext(Dispatchers.IO) {
        val q = filtered()
        val map = LinkedHashMap<Long, AlbumInfo>()
        resolver.query(
            filesUri, arrayOf("_id", "bucket_id", "bucket_display_name", "media_type", "date_added"),
            cursorArgs(q, "date_added", true), null,
        )?.use { c ->
            while (c.moveToNext()) {
                val bucket = c.getLong(1)
                val video = c.getInt(3) == MediaStore.Files.FileColumns.MEDIA_TYPE_VIDEO
                val prev = map[bucket]
                if (prev == null) {
                    val base = if (video) MediaStore.Video.Media.EXTERNAL_CONTENT_URI else MediaStore.Images.Media.EXTERNAL_CONTENT_URI
                    map[bucket] = AlbumInfo(bucket, c.getString(2).orEmpty().ifBlank { "Unknown" }, 1,
                        ContentUris.withAppendedId(base, c.getLong(0)), c.getLong(4) * 1000L)
                } else map[bucket] = prev.copy(count = prev.count + 1)
            }
        }
        map.values.toList()
    }

    suspend fun bucketName(bucketId: Long): String = withContext(Dispatchers.IO) {
        resolver.query(filesUri, arrayOf("bucket_display_name"), "bucket_id = ?", arrayOf(bucketId.toString()), null)
            ?.use { if (it.moveToFirst()) it.getString(0) else null } ?: "Album"
    }

    // ---------- id helpers ----------
    suspend fun idsFor(q: MediaQuery): List<Long> = withContext(Dispatchers.IO) {
        val out = ArrayList<Long>()
        resolver.query(filesUri, arrayOf("_id"), cursorArgs(q), null)?.use { while (it.moveToNext()) out += it.getLong(0) }
        out
    }

    suspend fun urisFor(q: MediaQuery): List<Uri> = withContext(Dispatchers.IO) {
        val out = ArrayList<Uri>()
        resolver.query(filesUri, arrayOf("_id", "media_type"), cursorArgs(q), null)?.use {
            while (it.moveToNext()) {
                val v = it.getInt(1) == MediaStore.Files.FileColumns.MEDIA_TYPE_VIDEO
                val base = if (v) MediaStore.Video.Media.EXTERNAL_CONTENT_URI else MediaStore.Images.Media.EXTERNAL_CONTENT_URI
                out += ContentUris.withAppendedId(base, it.getLong(0))
            }
        }
        out
    }

    suspend fun onThisDayIds(): List<Long> = withContext(Dispatchers.IO) {
        val today = java.time.LocalDate.now()
        val zone = ZoneId.systemDefault()
        val out = ArrayList<Long>()
        resolver.query(filesUri, arrayOf("_id", "date_added"), cursorArgs(filtered(), "date_added", true), null)?.use {
            while (it.moveToNext()) {
                val d = Instant.ofEpochSecond(it.getLong(1)).atZone(zone).toLocalDate()
                if (d.monthValue == today.monthValue && d.dayOfMonth == today.dayOfMonth && d.year < today.year) out += it.getLong(0)
            }
        }
        out
    }

    suspend fun trips(geo: List<com.md.gallery.data.db.GeoRow>): List<Trip> =
        withContext(Dispatchers.Default) { Trips.cluster(geo) }

    // ---------- storage analysis ----------
    suspend fun folderStats(): List<FolderStat> = withContext(Dispatchers.IO) {
        val sizes = HashMap<String, LongArray>()
        resolver.query(filesUri, arrayOf("bucket_display_name", "_size"), cursorArgs(MediaQuery()), null)?.use {
            while (it.moveToNext()) {
                val a = sizes.getOrPut(it.getString(0).orEmpty().ifBlank { "Unknown" }) { LongArray(2) }
                a[0] += it.getLong(1); a[1]++
            }
        }
        sizes.map { FolderStat(it.key, it.value[0], it.value[1].toInt()) }.sortedByDescending { it.bytes }
    }

    suspend fun totalCount(q: MediaQuery = MediaQuery()): Int = withContext(Dispatchers.IO) {
        resolver.query(filesUri, arrayOf("_id"), cursorArgs(q), null)?.use { it.count } ?: 0
    }

    suspend fun imageIdsNewestFirst(): List<Long> = withContext(Dispatchers.IO) {
        idsFor(MediaQuery(type = TypeFilter.IMAGES))
    }

    // ---------- consent requests (Android 11+) ----------
    fun trashRequest(uris: List<Uri>, trash: Boolean): PendingIntent? =
        if (Build.VERSION.SDK_INT >= 30 && uris.isNotEmpty()) MediaStore.createTrashRequest(resolver, uris, trash) else null

    fun deleteRequest(uris: List<Uri>): PendingIntent? =
        if (Build.VERSION.SDK_INT >= 30 && uris.isNotEmpty()) MediaStore.createDeleteRequest(resolver, uris) else null

    fun writeRequest(uris: List<Uri>): PendingIntent? =
        if (Build.VERSION.SDK_INT >= 30 && uris.isNotEmpty()) MediaStore.createWriteRequest(resolver, uris) else null

    // ---------- writing ----------
    /** Saves a bitmap as a new JPEG in Pictures/MD Gallery. Needs Android 10+. */
    suspend fun saveBitmap(bitmap: Bitmap, baseName: String, quality: Int = 95): Uri? = withContext(Dispatchers.IO) {
        if (Build.VERSION.SDK_INT < 29) return@withContext null
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, "$baseName.jpg")
            put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
            put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/MD Gallery")
            put(MediaStore.Images.Media.IS_PENDING, 1)
        }
        val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return@withContext null
        resolver.openOutputStream(uri)?.use { bitmap.compress(Bitmap.CompressFormat.JPEG, quality, it) }
        values.clear(); values.put(MediaStore.Images.Media.IS_PENDING, 0)
        resolver.update(uri, values, null, null)
        uri
    }

    suspend fun overwrite(uri: Uri, bitmap: Bitmap, quality: Int = 95): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            resolver.openOutputStream(uri, "wt")?.use { bitmap.compress(Bitmap.CompressFormat.JPEG, quality, it) } != null
        }.getOrDefault(false)
    }

    /** Copies a private file into MediaStore (used by Vault restore and video trim). */
    suspend fun importFile(file: File, displayName: String, isVideo: Boolean, folder: String): Uri? = withContext(Dispatchers.IO) {
        if (Build.VERSION.SDK_INT < 29) return@withContext null
        val ext = displayName.substringAfterLast('.', "")
        val mime = MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext.lowercase()) ?: if (isVideo) "video/mp4" else "image/jpeg"
        val collection = if (isVideo) MediaStore.Video.Media.EXTERNAL_CONTENT_URI else MediaStore.Images.Media.EXTERNAL_CONTENT_URI
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, displayName)
            put(MediaStore.MediaColumns.MIME_TYPE, mime)
            put(MediaStore.MediaColumns.RELATIVE_PATH, (if (isVideo) "Movies/" else "Pictures/") + folder)
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
        val uri = resolver.insert(collection, values) ?: return@withContext null
        resolver.openOutputStream(uri)?.use { out -> file.inputStream().use { it.copyTo(out) } }
        values.clear(); values.put(MediaStore.MediaColumns.IS_PENDING, 0)
        resolver.update(uri, values, null, null)
        uri
    }

    fun imageUri(id: Long): Uri = ContentUris.withAppendedId(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, id)
    fun videoUri(id: Long): Uri = ContentUris.withAppendedId(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, id)
}
