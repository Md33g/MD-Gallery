package com.md.gallery.data.db

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [
        Favorite::class, MediaMeta::class, AlbumMeta::class, VirtualAlbum::class,
        VirtualAlbumItem::class, VaultItem::class, SearchHistory::class,
    ],
    version = 1,
    exportSchema = false,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun favorites(): FavoriteDao
    abstract fun meta(): MetaDao
    abstract fun albums(): AlbumDao
    abstract fun vault(): VaultDao
    abstract fun history(): HistoryDao
}
