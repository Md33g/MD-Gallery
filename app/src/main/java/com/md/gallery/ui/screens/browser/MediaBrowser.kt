package com.md.gallery.ui.screens.browser

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.ViewModule
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.paging.LoadState
import androidx.paging.compose.LazyPagingItems
import androidx.paging.compose.collectAsLazyPagingItems
import androidx.paging.compose.itemKey
import com.md.gallery.data.media.MediaItem
import com.md.gallery.data.media.MediaQuery
import com.md.gallery.data.settings.AspectMode
import com.md.gallery.data.settings.UiSettings
import com.md.gallery.data.settings.ViewMode
import com.md.gallery.ui.components.AlbumPickerDialog
import com.md.gallery.ui.components.ConfirmDialog
import com.md.gallery.ui.components.GridItem
import com.md.gallery.ui.components.ListRow
import com.md.gallery.ui.navigation.Routes
import com.md.gallery.ui.screens.viewer.ViewerRequest
import com.md.gallery.util.ShareUtil
import com.md.gallery.util.rememberConsentLauncher
import kotlinx.coroutines.launch

/**
 * The one reusable media screen: grid / timeline / list, selection mode with batch actions,
 * pinch-to-zoom columns. Used by Photos, albums, smart albums, search results, trash and large files.
 */
@Composable
fun MediaBrowser(
    title: String,
    query: MediaQuery,
    settings: UiSettings,
    bottomPadding: Dp,
    onOpen: (ViewerRequest) -> Unit,
    onNavigate: (String) -> Unit,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    header: (@Composable () -> Unit)? = null,
    trashMode: Boolean = false,
    onPick: ((MediaItem) -> Unit)? = null,
    vm: BrowserViewModel = hiltViewModel(),
    actions: ActionsViewModel = hiltViewModel(),
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var selected by remember { mutableStateOf(emptyMap<Long, MediaItem>()) }
    val selecting = selected.isNotEmpty()
    var showAlbumPicker by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf<List<android.net.Uri>?>(null) }
    val albums by actions.virtualAlbums.collectAsStateWithLifecycle()
    val consent = rememberConsentLauncher { ok -> if (ok) selected = emptyMap() }

    BackHandler(selecting) { selected = emptyMap() }

    fun toggle(item: MediaItem) { selected = if (item.id in selected) selected - item.id else selected + (item.id to item) }
    val chosen = selected.values.toList()
    val onClick: (Int, MediaItem) -> Unit = { idx, item ->
        when {
            selecting -> toggle(item)
            onPick != null -> onPick(item)
            else -> onOpen(ViewerRequest.Query(query, idx))
        }
    }

    Column(modifier.fillMaxSize().statusBarsPadding()) {
        if (selecting) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { selected = emptyMap() }) { Icon(Icons.Filled.Close, "Clear selection") }
                Text("${chosen.size} selected", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                if (trashMode) {
                    IconButton(onClick = { consent(actions.restoreIntent(chosen)) }) { Icon(Icons.Filled.Restore, "Restore") }
                    IconButton(onClick = { consent(actions.deleteIntent(chosen)) }) { Icon(Icons.Filled.DeleteForever, "Delete forever") }
                } else {
                    IconButton(onClick = { actions.toggleFavorite(chosen); selected = emptyMap() }) { Icon(Icons.Filled.Favorite, "Favorite") }
                    IconButton(onClick = { ShareUtil.share(ctx, chosen) }) { Icon(Icons.Filled.Share, "Share") }
                    IconButton(onClick = { showAlbumPicker = true }) { Icon(Icons.AutoMirrored.Filled.PlaylistAdd, "Add to album") }
                    IconButton(onClick = {
                        actions.moveToVault(chosen) { n, pi ->
                            Toast.makeText(ctx, "$n copied to vault", Toast.LENGTH_SHORT).show()
                            if (pi != null) consent(pi)
                            else Toast.makeText(ctx, "Originals kept (removing them needs Android 11+)", Toast.LENGTH_LONG).show()
                        }
                    }) { Icon(Icons.Filled.Lock, "Move to vault") }
                    IconButton(onClick = { consent(actions.trashIntent(chosen)) }) { Icon(Icons.Filled.Delete, "Trash") }
                    val imgs = chosen.filter { !it.isVideo }
                    if (imgs.size in 2..9) {
                        IconButton(onClick = { onNavigate(Routes.collage(imgs.map { it.id })); selected = emptyMap() }) {
                            Icon(Icons.Filled.ViewModule, "Collage")
                        }
                    }
                }
            }
        } else {
            Row(
                Modifier.fillMaxWidth().padding(start = if (onBack != null) 4.dp else 20.dp, end = 12.dp, top = 8.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (onBack != null) IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }
                Text(title, style = MaterialTheme.typography.headlineMedium, modifier = Modifier.weight(1f))
            }
        }
        header?.invoke()
        if (trashMode && !selecting) {
            Row(Modifier.padding(horizontal = 16.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = {
                    scope.launch { confirmDelete = vm.urisFor(MediaQuery(trashed = true)) }
                }) { Text("Empty trash") }
                OutlinedButton(onClick = {
                    // Items are purged 30 days after trashing, so trashedAt = expires - 30d.
                    val cutoff = System.currentTimeMillis() - (settings.trashRetentionDays - 30) * 86_400_000L
                    scope.launch { confirmDelete = vm.urisFor(MediaQuery(trashed = true, expiresBeforeMs = cutoff)) }
                }) { Text("Delete older than ${settings.trashRetentionDays} d") }
            }
        }

        Box(Modifier.weight(1f).fillMaxWidth()) {
            if (settings.viewMode == ViewMode.TIMELINE) {
                val entries = remember(query, settings.dateStyle) { vm.entries(query, settings.dateStyle) }.collectAsLazyPagingItems()
                if (entries.itemCount == 0 && entries.loadState.refresh is LoadState.NotLoading) Empty()
                else TimelineGrid(entries, settings, bottomPadding, selected.keys, selecting, onClick, ::toggle) { vm.setColumns(it) }
            } else {
                val items = remember(query) { vm.media(query) }.collectAsLazyPagingItems()
                if (items.itemCount == 0 && items.loadState.refresh is LoadState.NotLoading) Empty()
                else MediaGrid(items, settings, bottomPadding, selected.keys, selecting, onClick, ::toggle) { vm.setColumns(it) }
            }
        }
    }

    if (showAlbumPicker) {
        AlbumPickerDialog(
            albums = albums,
            onPick = { actions.addToAlbum(it, chosen); showAlbumPicker = false; selected = emptyMap() },
            onCreate = { actions.createAlbum(it, chosen); showAlbumPicker = false; selected = emptyMap() },
            onDismiss = { showAlbumPicker = false },
        )
    }
    confirmDelete?.let { uris ->
        if (uris.isEmpty()) {
            Toast.makeText(ctx, "Nothing to delete", Toast.LENGTH_SHORT).show()
            confirmDelete = null
        } else ConfirmDialog(
            "Delete permanently?", "${uris.size} item(s) will be deleted forever.", "Delete",
            onConfirm = { consent(actions.deleteUrisIntent(uris)); confirmDelete = null },
            onDismiss = { confirmDelete = null },
        )
    }
}

@Composable
private fun Empty() {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text("Nothing here yet.", color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Two-finger pinch changes the column count without blocking one-finger scroll. */
private fun Modifier.pinchColumns(columns: Int, onChange: (Int) -> Unit): Modifier = pointerInput(columns) {
    awaitEachGesture {
        awaitFirstDown(requireUnconsumed = false)
        var acc = 1f
        var done = false
        do {
            val ev = awaitPointerEvent(PointerEventPass.Initial)
            if (ev.changes.count { it.pressed } >= 2 && !done) {
                acc *= ev.calculateZoom()
                if (acc > 1.3f) { onChange((columns - 1).coerceAtLeast(2)); done = true }
                else if (acc < 0.77f) { onChange((columns + 1).coerceAtMost(6)); done = true }
                ev.changes.forEach { it.consume() }
            }
        } while (ev.changes.any { it.pressed })
    }
}

@Composable
private fun MediaGrid(
    items: LazyPagingItems<MediaItem>, s: UiSettings, bottomPadding: Dp, selected: Set<Long>, selecting: Boolean,
    onClick: (Int, MediaItem) -> Unit, onLongClick: (MediaItem) -> Unit, onColumns: (Int) -> Unit,
) {
    val gap = s.gridSpacingDp.dp
    val pad = PaddingValues(start = gap, end = gap, bottom = bottomPadding)
    val mod = Modifier.fillMaxSize().pinchColumns(s.gridColumns, onColumns)
    when {
        s.viewMode == ViewMode.LIST -> LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = bottomPadding)) {
            items(items.itemCount, key = items.itemKey { it.uri.toString() }) { i ->
                val m = items[i]
                ListRow(m, m != null && m.id in selected, selecting, s.showFileSize, s.dateStyle, s.thumbCornerDp,
                    onClick = { if (m != null) onClick(i, m) }, onLongClick = { if (m != null) onLongClick(m) })
            }
        }
        s.aspect == AspectMode.ORIGINAL -> LazyVerticalStaggeredGrid(
            columns = StaggeredGridCells.Fixed(s.gridColumns), modifier = mod, contentPadding = pad,
            verticalItemSpacing = gap, horizontalArrangement = Arrangement.spacedBy(gap),
        ) {
            items(items.itemCount, key = items.itemKey { it.uri.toString() }) { i ->
                val m = items[i]
                val r = if (m != null && m.width > 0 && m.height > 0) (m.width.toFloat() / m.height).coerceIn(0.5f, 2f) else 1f
                GridItem(m, s.thumbCornerDp, s.showFilenames, s.showFileSize, m != null && m.id in selected, selecting, r,
                    onClick = { if (m != null) onClick(i, m) }, onLongClick = { if (m != null) onLongClick(m) })
            }
        }
        else -> LazyVerticalGrid(
            columns = GridCells.Fixed(s.gridColumns), modifier = mod, contentPadding = pad,
            verticalArrangement = Arrangement.spacedBy(gap), horizontalArrangement = Arrangement.spacedBy(gap),
        ) {
            items(items.itemCount, key = items.itemKey { it.uri.toString() }) { i ->
                val m = items[i]
                GridItem(m, s.thumbCornerDp, s.showFilenames, s.showFileSize, m != null && m.id in selected, selecting, s.aspect.ratio ?: 1f,
                    onClick = { if (m != null) onClick(i, m) }, onLongClick = { if (m != null) onLongClick(m) })
            }
        }
    }
}

@Composable
private fun TimelineGrid(
    entries: LazyPagingItems<GridEntry>, s: UiSettings, bottomPadding: Dp, selected: Set<Long>, selecting: Boolean,
    onClick: (Int, MediaItem) -> Unit, onLongClick: (MediaItem) -> Unit, onColumns: (Int) -> Unit,
) {
    val gap = s.gridSpacingDp.dp
    val state = rememberLazyGridState()
    // Sticky date label: nearest header at or above the first visible row.
    val label by remember {
        derivedStateOf {
            var i = state.firstVisibleItemIndex
            var found: String? = null
            while (i >= 0 && found == null && i > state.firstVisibleItemIndex - 300) {
                (entries.peek(i) as? GridEntry.Header)?.let { found = it.label }
                i--
            }
            found
        }
    }
    Box(Modifier.fillMaxSize()) {
        LazyVerticalGrid(
            state = state,
            columns = GridCells.Fixed(s.gridColumns),
            modifier = Modifier.fillMaxSize().pinchColumns(s.gridColumns, onColumns),
            contentPadding = PaddingValues(start = gap, end = gap, bottom = bottomPadding),
            verticalArrangement = Arrangement.spacedBy(gap), horizontalArrangement = Arrangement.spacedBy(gap),
        ) {
            items(
                count = entries.itemCount,
                key = entries.itemKey { e -> if (e is GridEntry.Media) e.item.uri.toString() else (e as GridEntry.Header).label + "#h" },
                span = { i -> if (entries.peek(i) is GridEntry.Header) GridItemSpan(maxLineSpan) else GridItemSpan(1) },
            ) { i ->
                when (val e = entries[i]) {
                    is GridEntry.Header -> Text(e.label, style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(start = 8.dp, top = 16.dp, bottom = 4.dp))
                    is GridEntry.Media -> {
                        val idx = (0 until i).count { entries.peek(it) is GridEntry.Media }
                        GridItem(e.item, s.thumbCornerDp, s.showFilenames, s.showFileSize, e.item.id in selected, selecting, s.aspect.ratio ?: 1f,
                            onClick = { onClick(idx, e.item) }, onLongClick = { onLongClick(e.item) })
                    }
                    null -> Unit
                }
            }
        }
        label?.let {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.92f), shape = RoundedCornerShape(50),
                modifier = Modifier.align(Alignment.TopStart).padding(12.dp),
            ) { Text(it, style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)) }
        }
    }
}
