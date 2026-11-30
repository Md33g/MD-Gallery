package com.md.gallery.data.media

import android.net.Uri

data class MediaItem(
    val id: Long,
    val uri: Uri,
    val name: String,
    val isVideo: Boolean,
    val dateAddedMs: Long,
    val sizeBytes: Long,
    val width: Int = 0,
    val height: Int = 0,
    val expiresMs: Long = 0,
)
