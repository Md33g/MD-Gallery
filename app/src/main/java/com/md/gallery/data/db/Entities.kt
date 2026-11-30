package com.md.gallery.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "favorites")
data class Favorite(@PrimaryKey val id: Long, val addedAt: Long)

/** Per-image analysis cache: perceptual hash, GPS, ML Kit tags and OCR text. */
@Entity(tableName = "media_meta")
data class MediaMeta(
    @PrimaryKey val id: Long,
    val labels: String = "",
    val ocr: String = "",
    val faces: Int = 0,
    val dhash: Long? = null,
    val lat: Double? = null,
    val lon: Double? = null,
    val dateMs: Long = 0,
    val mlDone: Boolean = false,
)

@Entity(tableName = "album_meta")
data class AlbumMeta(
    @PrimaryKey val bucketId: Long,
    val customName: String? = null,
    val pinned: Boolean = false,
    val coverUri: String? = null,
)

@Entity(tableName = "virtual_albums")
data class VirtualAlbum(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val coverUri: String? = null,
    val pinned: Boolean = false,
)

@Entity(tableName = "virtual_album_items", primaryKeys = ["albumId", "mediaId"])
data class VirtualAlbumItem(val albumId: Long, val mediaId: Long)

@Entity(tableName = "vault_items")
data class VaultItem(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val fileName: String,
    val displayName: String,
    val isVideo: Boolean,
    val sizeBytes: Long,
    val addedAt: Long,
)

@Entity(tableName = "search_history")
data class SearchHistory(@PrimaryKey val text: String, val ts: Long)

data class HashRow(val id: Long, val dhash: Long)
data class GeoRow(val id: Long, val lat: Double, val lon: Double, val dateMs: Long)
