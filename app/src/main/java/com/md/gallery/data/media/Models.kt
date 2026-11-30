package com.md.gallery.data.media

import android.net.Uri

data class AlbumInfo(
    val bucketId: Long,
    val name: String,
    val count: Int,
    val coverUri: Uri,
    val latestMs: Long,
)

data class FolderStat(val name: String, val bytes: Long, val count: Int)

data class Trip(val index: Int, val name: String, val ids: List<Long>, val startMs: Long, val endMs: Long)
