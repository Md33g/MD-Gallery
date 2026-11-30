package com.md.gallery.ui.screens.browser

import android.app.PendingIntent
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.paging.PagingData
import androidx.paging.cachedIn
import androidx.paging.insertSeparators
import androidx.paging.map
import com.md.gallery.data.db.AlbumDao
import com.md.gallery.data.db.Favorite
import com.md.gallery.data.db.FavoriteDao
import com.md.gallery.data.db.VirtualAlbum
import com.md.gallery.data.db.VirtualAlbumItem
import com.md.gallery.data.media.MediaItem
import com.md.gallery.data.media.MediaQuery
import com.md.gallery.data.media.MediaRepository
import com.md.gallery.data.settings.DateStyle
import com.md.gallery.data.settings.Keys
import com.md.gallery.data.settings.SettingsRepository
import com.md.gallery.data.vault.VaultRepository
import com.md.gallery.util.formatDate
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed interface GridEntry {
    data class Header(val label: String) : GridEntry
    data class Media(val item: MediaItem) : GridEntry
}

@HiltViewModel
class BrowserViewModel @Inject constructor(
    private val repo: MediaRepository,
    private val settings: SettingsRepository,
) : ViewModel() {
    fun media(q: MediaQuery): Flow<PagingData<MediaItem>> = repo.paged(q).cachedIn(viewModelScope)

    fun entries(q: MediaQuery, style: DateStyle): Flow<PagingData<GridEntry>> =
        repo.paged(q).map { pd ->
            pd.map<MediaItem, GridEntry> { GridEntry.Media(it) }.insertSeparators { before: GridEntry?, after: GridEntry? ->
                val a = (after as? GridEntry.Media)?.item
                if (a == null) null else {
                    val lb = (before as? GridEntry.Media)?.item?.let { formatDate(it.dateAddedMs, style) }
                    val la = formatDate(a.dateAddedMs, style)
                    if (lb != la) GridEntry.Header(la) else null
                }
            }
        }.cachedIn(viewModelScope)

    fun setColumns(n: Int) { viewModelScope.launch { settings.set(Keys.GRID_COLUMNS, n) } }
    suspend fun urisFor(q: MediaQuery): List<Uri> = repo.urisFor(q)
}

@HiltViewModel
class ActionsViewModel @Inject constructor(
    private val repo: MediaRepository,
    private val fav: FavoriteDao,
    private val albums: AlbumDao,
    private val vault: VaultRepository,
) : ViewModel() {
    val favoriteIds: StateFlow<Set<Long>> =
        fav.observeIds().map { it.toSet() }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptySet())
    val virtualAlbums: StateFlow<List<VirtualAlbum>> =
        albums.observeVirtual().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun toggleFavorite(items: Collection<MediaItem>) {
        viewModelScope.launch {
            val ids = items.map { it.id }
            if (ids.isNotEmpty() && ids.all { it in favoriteIds.value }) fav.remove(ids)
            else fav.add(ids.map { Favorite(it, System.currentTimeMillis()) })
        }
    }

    fun trashIntent(items: List<MediaItem>): PendingIntent? = repo.trashRequest(items.map { it.uri }, true)
    fun restoreIntent(items: List<MediaItem>): PendingIntent? = repo.trashRequest(items.map { it.uri }, false)
    fun deleteIntent(items: List<MediaItem>): PendingIntent? = repo.deleteRequest(items.map { it.uri })
    fun deleteUrisIntent(uris: List<Uri>): PendingIntent? = repo.deleteRequest(uris)
    fun trashUrisIntent(uris: List<Uri>): PendingIntent? = repo.trashRequest(uris, true)

    /** Copies into the vault, then hands back a consent request to delete the originals. */
    fun moveToVault(items: List<MediaItem>, onDone: (copied: Int, consent: PendingIntent?) -> Unit) {
        viewModelScope.launch {
            val copied = vault.add(items)
            onDone(copied.size, repo.deleteRequest(copied))
        }
    }

    fun addToAlbum(albumId: Long, items: Collection<MediaItem>) {
        viewModelScope.launch { albums.addItems(items.map { VirtualAlbumItem(albumId, it.id) }) }
    }

    fun createAlbum(name: String, items: Collection<MediaItem>) {
        viewModelScope.launch {
            val first = items.firstOrNull()
            val id = albums.insertVirtual(VirtualAlbum(name = name, coverUri = first?.uri?.toString()))
            albums.addItems(items.map { VirtualAlbumItem(id, it.id) })
        }
    }
}
