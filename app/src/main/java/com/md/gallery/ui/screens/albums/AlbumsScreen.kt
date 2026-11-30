package com.md.gallery.ui.screens.albums

import android.net.Uri
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Flight
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Smartphone
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import coil.compose.AsyncImage
import com.md.gallery.data.db.AlbumDao
import com.md.gallery.data.db.AlbumMeta
import com.md.gallery.data.db.MetaDao
import com.md.gallery.data.db.VirtualAlbum
import com.md.gallery.data.media.AlbumInfo
import com.md.gallery.data.media.MediaRepository
import com.md.gallery.data.media.Trip
import com.md.gallery.ui.components.TextInputDialog
import com.md.gallery.ui.navigation.Routes
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class DeviceAlbum(val info: AlbumInfo, val name: String, val cover: Uri, val pinned: Boolean)
data class AlbumsUi(val device: List<DeviceAlbum> = emptyList(), val virtual: List<VirtualAlbum> = emptyList(), val trips: List<Trip> = emptyList())

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class AlbumsViewModel @Inject constructor(
    repo: MediaRepository,
    private val albums: AlbumDao,
    meta: MetaDao,
) : ViewModel() {
    val ui: StateFlow<AlbumsUi> = combine(
        repo.albumsFlow(), albums.observeMeta(), albums.observeVirtual(),
        meta.observeCount().mapLatest { repo.trips(meta.geo()) }.onStart { emit(emptyList()) },
    ) { device, metas, virtual, trips ->
        val byId = metas.associateBy { it.bucketId }
        AlbumsUi(
            device = device.map {
                val m = byId[it.bucketId]
                DeviceAlbum(it, m?.customName ?: it.name, m?.coverUri?.let(Uri::parse) ?: it.coverUri, m?.pinned == true)
            }.sortedWith(compareByDescending<DeviceAlbum> { it.pinned }.thenByDescending { it.info.latestMs }),
            virtual = virtual, trips = trips,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AlbumsUi())

    fun renameDevice(id: Long, name: String) = viewModelScope.launch {
        val m = albums.metaFor(id) ?: AlbumMeta(id)
        albums.upsertMeta(m.copy(customName = name.ifBlank { null }))
    }
    fun pinDevice(id: Long, pinned: Boolean) = viewModelScope.launch {
        val m = albums.metaFor(id) ?: AlbumMeta(id)
        albums.upsertMeta(m.copy(pinned = pinned))
    }
    fun createVirtual(name: String) = viewModelScope.launch { albums.insertVirtual(VirtualAlbum(name = name)) }
    fun renameVirtual(a: VirtualAlbum, name: String) = viewModelScope.launch { albums.upsertVirtual(a.copy(name = name)) }
    fun pinVirtual(a: VirtualAlbum) = viewModelScope.launch { albums.upsertVirtual(a.copy(pinned = !a.pinned)) }
    fun deleteVirtual(a: VirtualAlbum) = viewModelScope.launch { albums.clearVirtualItems(a.id); albums.deleteVirtual(a.id) }
}

private sealed interface Menu {
    data class Device(val a: DeviceAlbum) : Menu
    data class Virtual(val a: VirtualAlbum) : Menu
}
private sealed interface Rename {
    data class Device(val a: DeviceAlbum) : Rename
    data class Virtual(val a: VirtualAlbum) : Rename
    data object New : Rename
}

private val SMART = listOf(
    Triple("camera", "Camera", Icons.Filled.PhotoCamera),
    Triple("screenshots", "Screenshots", Icons.Filled.Smartphone),
    Triple("downloads", "Downloads", Icons.Filled.Download),
    Triple("videos", "Videos", Icons.Filled.Videocam),
    Triple("favorites", "Favorites", Icons.Filled.Favorite),
    Triple("recent", "Recently added", Icons.Filled.Schedule),
    Triple("onthisday", "On this day", Icons.Filled.Event),
)

@Composable
fun AlbumsScreen(
    bottomPadding: Dp,
    onNavigate: (String) -> Unit,
    modifier: Modifier = Modifier,
    vm: AlbumsViewModel = hiltViewModel(),
) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    var menu by remember { mutableStateOf<Menu?>(null) }
    var rename by remember { mutableStateOf<Rename?>(null) }

    LazyVerticalGrid(
        columns = GridCells.Fixed(2),
        modifier = modifier.fillMaxSize().statusBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = bottomPadding),
        verticalArrangement = Arrangement.spacedBy(12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Albums", style = MaterialTheme.typography.headlineMedium, modifier = Modifier.weight(1f))
                IconButton(onClick = { rename = Rename.New }) { Icon(Icons.Filled.Add, "New album") }
            }
        }
        item(span = { GridItemSpan(maxLineSpan) }) { Section("Smart albums") }
        items(SMART) { (kind, label, icon) -> Tile(label, null, null, icon, false, { onNavigate(Routes.list(kind)) }, {}) }

        if (ui.trips.isNotEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }) { Section("Trips") }
            items(ui.trips) { t -> Tile(t.name, "${t.ids.size} photos", null, Icons.Filled.Flight, false, { onNavigate(Routes.list("trip_${t.index}")) }, {}) }
        }
        if (ui.virtual.isNotEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }) { Section("My albums") }
            items(ui.virtual, key = { "v${it.id}" }) { a ->
                Tile(a.name, null, a.coverUri?.let(Uri::parse), Icons.Filled.Folder, a.pinned,
                    { onNavigate(Routes.list("virtual_${a.id}")) }, { menu = Menu.Virtual(a) })
            }
        }
        item(span = { GridItemSpan(maxLineSpan) }) { Section("On device") }
        items(ui.device, key = { "d${it.info.bucketId}" }) { a ->
            Tile(a.name, "${a.info.count}", a.cover, Icons.Filled.Folder, a.pinned,
                { onNavigate(Routes.list("bucket_${a.info.bucketId}")) }, { menu = Menu.Device(a) })
        }
    }

    menu?.let { m ->
        AlertDialog(
            onDismissRequest = { menu = null },
            title = { Text(when (m) { is Menu.Device -> m.a.name; is Menu.Virtual -> m.a.name }) },
            text = {
                Column {
                    @Composable fun opt(label: String, onClick: () -> Unit) =
                        Text(label, style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).combinedClickable(onClick = { menu = null; onClick() }).padding(vertical = 12.dp))
                    when (m) {
                        is Menu.Device -> {
                            opt("Rename") { rename = Rename.Device(m.a) }
                            opt(if (m.a.pinned) "Unpin" else "Pin to top") { vm.pinDevice(m.a.info.bucketId, !m.a.pinned) }
                            opt("Choose cover") { onNavigate(Routes.list("bucket_${m.a.info.bucketId}", pick = true)) }
                        }
                        is Menu.Virtual -> {
                            opt("Rename") { rename = Rename.Virtual(m.a) }
                            opt(if (m.a.pinned) "Unpin" else "Pin to top") { vm.pinVirtual(m.a) }
                            opt("Choose cover") { onNavigate(Routes.list("virtual_${m.a.id}", pick = true)) }
                            opt("Delete album") { vm.deleteVirtual(m.a) }
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = { menu = null }) { Text("Close") } },
        )
    }
    rename?.let { r ->
        TextInputDialog(
            title = if (r is Rename.New) "New album" else "Rename",
            initial = when (r) { is Rename.Device -> r.a.name; is Rename.Virtual -> r.a.name; Rename.New -> "" },
            label = "Name", confirmText = "Save",
            onConfirm = { n ->
                when (r) {
                    is Rename.Device -> vm.renameDevice(r.a.info.bucketId, n)
                    is Rename.Virtual -> vm.renameVirtual(r.a, n)
                    Rename.New -> vm.createVirtual(n)
                }
                rename = null
            },
            onDismiss = { rename = null },
        )
    }
}

@Composable
private fun Section(title: String) {
    Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 12.dp))
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Tile(
    title: String, subtitle: String?, cover: Uri?, icon: ImageVector, pinned: Boolean,
    onClick: () -> Unit, onLongClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Column(Modifier.clip(RoundedCornerShape(20.dp)).combinedClickable(onClick = onClick, onLongClick = onLongClick)) {
        Box(Modifier.fillMaxWidth().aspectRatio(1.2f).clip(RoundedCornerShape(20.dp)).background(colors.surfaceContainerHigh)) {
            if (cover != null) AsyncImage(model = cover, contentDescription = title, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            else Icon(icon, null, tint = colors.primary, modifier = Modifier.align(Alignment.Center))
            if (pinned) Icon(Icons.Filled.PushPin, "Pinned", tint = colors.primary, modifier = Modifier.align(Alignment.TopEnd).padding(8.dp))
        }
        Text(title, style = MaterialTheme.typography.titleMedium, maxLines = 1, modifier = Modifier.padding(start = 4.dp, top = 6.dp))
        if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant, modifier = Modifier.padding(start = 4.dp))
    }
}
