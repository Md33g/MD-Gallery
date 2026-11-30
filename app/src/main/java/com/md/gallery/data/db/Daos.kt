package com.md.gallery.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface FavoriteDao {
    @Query("SELECT id FROM favorites ORDER BY addedAt DESC") fun observeIds(): Flow<List<Long>>
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun add(items: List<Favorite>)
    @Query("DELETE FROM favorites WHERE id IN (:ids)") suspend fun remove(ids: List<Long>)
}

@Dao
interface MetaDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun upsert(m: MediaMeta)
    @Query("SELECT * FROM media_meta WHERE id = :id") suspend fun get(id: Long): MediaMeta?
    @Query("SELECT id FROM media_meta") suspend fun scannedIds(): List<Long>
    @Query("SELECT id FROM media_meta WHERE mlDone = 0") suspend fun mlPendingIds(): List<Long>
    @Query("SELECT COUNT(*) FROM media_meta") fun observeCount(): Flow<Int>
    @Query("SELECT id FROM media_meta WHERE labels LIKE '%' || :q || '%' OR ocr LIKE '%' || :q || '%'")
    suspend fun searchIds(q: String): List<Long>
    @Query("SELECT id, dhash FROM media_meta WHERE dhash IS NOT NULL") suspend fun hashes(): List<HashRow>
    @Query("SELECT id, lat, lon, dateMs FROM media_meta WHERE lat IS NOT NULL AND lon IS NOT NULL ORDER BY dateMs")
    suspend fun geo(): List<GeoRow>
    @Query("UPDATE media_meta SET labels = '', ocr = '', faces = 0, mlDone = 0") suspend fun clearMl()
}

@Dao
interface AlbumDao {
    @Query("SELECT * FROM album_meta") fun observeMeta(): Flow<List<AlbumMeta>>
    @Query("SELECT * FROM album_meta WHERE bucketId = :id") suspend fun metaFor(id: Long): AlbumMeta?
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun upsertMeta(m: AlbumMeta)

    @Query("SELECT * FROM virtual_albums ORDER BY pinned DESC, name") fun observeVirtual(): Flow<List<VirtualAlbum>>
    @Query("SELECT * FROM virtual_albums WHERE id = :id") fun observeVirtualOne(id: Long): Flow<VirtualAlbum?>
    @Query("SELECT * FROM virtual_albums WHERE id = :id") suspend fun virtualOne(id: Long): VirtualAlbum?
    @Insert suspend fun insertVirtual(a: VirtualAlbum): Long
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun upsertVirtual(a: VirtualAlbum)
    @Query("DELETE FROM virtual_albums WHERE id = :id") suspend fun deleteVirtual(id: Long)
    @Query("DELETE FROM virtual_album_items WHERE albumId = :id") suspend fun clearVirtualItems(id: Long)
    @Query("SELECT mediaId FROM virtual_album_items WHERE albumId = :id") fun observeVirtualItems(id: Long): Flow<List<Long>>
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun addItems(items: List<VirtualAlbumItem>)
    @Query("DELETE FROM virtual_album_items WHERE albumId = :albumId AND mediaId IN (:ids)")
    suspend fun removeItems(albumId: Long, ids: List<Long>)
}

@Dao
interface VaultDao {
    @Query("SELECT * FROM vault_items ORDER BY addedAt DESC") fun observe(): Flow<List<VaultItem>>
    @Query("SELECT * FROM vault_items") suspend fun all(): List<VaultItem>
    @Insert suspend fun insert(item: VaultItem): Long
    @Query("DELETE FROM vault_items WHERE id IN (:ids)") suspend fun delete(ids: List<Long>)
}

@Dao
interface HistoryDao {
    @Query("SELECT text FROM search_history ORDER BY ts DESC LIMIT 12") fun observe(): Flow<List<String>>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun add(h: SearchHistory)
    @Query("DELETE FROM search_history") suspend fun clear()
}
