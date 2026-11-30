package com.md.gallery.ui.screens.list

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.md.gallery.data.db.AlbumDao
import com.md.gallery.data.db.AlbumMeta
import com.md.gallery.data.db.FavoriteDao
import com.md.gallery.data.db.MetaDao
import com.md.gallery.data.media.MediaItem
import com.md.gallery.data.media.MediaQuery
import com.md.gallery.data.media.MediaRepository
import com.md.gallery.data.media.SortOrder
import com.md.gallery.data.media.TypeFilter
import com.md.gallery.data.settings.UiSettings
import com.md.gallery.ui.screens.browser.MediaBrowser
import com.md.gallery.ui.screens.viewer.ViewerRequest
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import javax.inject.Inject

data class Resolved(val title: String, val query: MediaQuery, val trash: Boolean = false)

/** Turns a list "kind" string (see Routes.list) into a title + MediaQuery. */
@HiltViewModel
class ListViewModel @Inject constructor(
    private val repo: MediaRepository,
    private val fav: FavoriteDao,
    private val albums: AlbumDao,
    private val meta: MetaDao,
) : ViewModel() {

    fun resolve(kind: String): Flow<Resolved> = when {
        kind == "camera" -> flowOf(Resolved("Camera", MediaQuery(pathLike = "DCIM/Camera")))
        kind == "screenshots" -> flowOf(Resolved("Screenshots", MediaQuery(pathLike = "Screenshots")))
        kind == "downloads" -> flowOf(Resolved("Downloads", MediaQuery(pathLike = "Download")))
        kind == "videos" -> flowOf(Resolved("Videos", MediaQuery(type = TypeFilter.VIDEOS)))
        kind == "favorites" -> fav.observeIds().map { Resolved("Favorites", MediaQuery(ids = it)) }
        kind == "recent" -> flowOf(Resolved("Recently added", MediaQuery(addedAfterMs = System.currentTimeMillis() - 7 * 86_400_000L)))
        kind == "onthisday" -> flow { emit(Resolved("On this day", MediaQuery(ids = repo.onThisDayIds()))) }
        kind == "large" -> flowOf(Resolved("Large files", MediaQuery(minSize = 20L * 1024 * 1024, sort = SortOrder.LARGEST)))
        kind == "trash" -> flowOf(Resolved("Trash", MediaQuery(trashed = true), trash = true))
        kind.startsWith("bucket_") -> {
            val id = kind.removePrefix("bucket_").toLong()
            flow {
                val m = albums.metaFor(id)
                emit(Resolved(m?.customName ?: repo.bucketName(id), MediaQuery(bucketId = id)))
            }
        }
        kind.startsWith("virtual_") -> {
            val id = kind.removePrefix("virtual_").toLong()
            combine(albums.observeVirtualOne(id), albums.observeVirtualItems(id)) { a, ids ->
                Resolved(a?.name ?: "Album", MediaQuery(ids = ids))
            }
        }
        kind.startsWith("trip_") -> {
            val idx = kind.removePrefix("trip_").toInt()
            flow {
                val t = repo.trips(meta.geo()).getOrNull(idx)
                emit(Resolved(t?.name ?: "Trip", MediaQuery(ids = t?.ids ?: emptyList())))
            }
        }
        else -> flowOf(Resolved("Photos", MediaQuery()))
    }

    fun setCover(kind: String, item: MediaItem) {
        viewModelScope.launch {
            when {
                kind.startsWith("bucket_") -> {
                    val id = kind.removePrefix("bucket_").toLong()
                    val m = albums.metaFor(id) ?: AlbumMeta(id)
                    albums.upsertMeta(m.copy(coverUri = item.uri.toString()))
                }
                kind.startsWith("virtual_") -> {
                    val a = albums.virtualOne(kind.removePrefix("virtual_").toLong()) ?: return@launch
                    albums.upsertVirtual(a.copy(coverUri = item.uri.toString()))
                }
            }
        }
    }
}

@Composable
fun ListScreen(
    kind: String,
    pick: Boolean,
    settings: UiSettings,
    bottomPadding: Dp,
    onBack: () -> Unit,
    onOpen: (ViewerRequest) -> Unit,
    onNavigate: (String) -> Unit,
    vm: ListViewModel = hiltViewModel(),
) {
    val resolved by remember(kind) { vm.resolve(kind) }.collectAsStateWithLifecycle(initialValue = null)
    val r = resolved
    if (r == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        return
    }
    MediaBrowser(
        title = if (pick) "Pick a cover" else r.title,
        query = r.query, settings = settings, bottomPadding = bottomPadding,
        onOpen = onOpen, onNavigate = onNavigate, onBack = onBack, trashMode = r.trash,
        onPick = if (pick) { item -> vm.setCover(kind, item); onBack() } else null,
    )
}
