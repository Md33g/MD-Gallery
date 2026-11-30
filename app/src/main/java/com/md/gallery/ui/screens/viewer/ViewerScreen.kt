package com.md.gallery.ui.screens.viewer

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateRotation
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Slideshow
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Wallpaper
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import androidx.paging.compose.collectAsLazyPagingItems
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.md.gallery.data.media.MediaItem
import com.md.gallery.data.settings.SlideTransition
import com.md.gallery.data.settings.UiSettings
import com.md.gallery.ui.screens.browser.ActionsViewModel
import com.md.gallery.ui.components.AlbumPickerDialog
import com.md.gallery.util.Exif
import com.md.gallery.util.KeyEvents
import com.md.gallery.util.ShareUtil
import com.md.gallery.util.formatDate
import com.md.gallery.util.formatSize
import com.md.gallery.util.rememberConsentLauncher
import com.md.gallery.data.settings.DateStyle
import com.md.gallery.util.ExifData
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.roundToInt

data class ViewerAction(val id: String, val label: String, val icon: ImageVector)

/** Every action the viewer can show; Settings lets the user hide any of them. */
object ViewerActions {
    val all = listOf(
        ViewerAction("share", "Share", Icons.Filled.Share),
        ViewerAction("favorite", "Favorite", Icons.Filled.FavoriteBorder),
        ViewerAction("info", "Info", Icons.Filled.Info),
        ViewerAction("edit", "Edit / Trim", Icons.Filled.Edit),
        ViewerAction("delete", "Delete", Icons.Filled.Delete),
        ViewerAction("wallpaper", "Set as wallpaper", Icons.Filled.Wallpaper),
        ViewerAction("album", "Add to album", Icons.AutoMirrored.Filled.PlaylistAdd),
        ViewerAction("vault", "Move to vault", Icons.Filled.Lock),
        ViewerAction("copy", "Copy to clipboard", Icons.Filled.ContentCopy),
        ViewerAction("print", "Print", Icons.Filled.Print),
        ViewerAction("compress", "Compress", Icons.Filled.Tune),
        ViewerAction("slideshow", "Slideshow", Icons.Filled.Slideshow),
    )
    private val imageOnly = setOf("wallpaper", "print", "compress")
    fun forItem(item: MediaItem, hidden: Set<String>) =
        all.filter { it.id !in hidden && !(item.isVideo && it.id in imageOnly) }
}

@Composable
fun ViewerScreen(
    request: ViewerRequest,
    settings: UiSettings,
    onClose: () -> Unit,
    onEdit: (Long) -> Unit,
    onTrim: (Long) -> Unit,
    vm: ViewerViewModel = hiltViewModel(),
) {
    when (request) {
        is ViewerRequest.Query -> {
            val items = remember(request) { vm.flow(request.query, request.index) }.collectAsLazyPagingItems()
            ViewerContent(items.itemCount, { items[it] }, request.index, false, settings, onClose, onEdit, onTrim, vm)
        }
        is ViewerRequest.Static ->
            ViewerContent(request.items.size, { request.items.getOrNull(it) }, request.index, true, settings, onClose, onEdit, onTrim, vm)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ViewerContent(
    count: Int,
    itemAt: (Int) -> MediaItem?,
    start: Int,
    readOnly: Boolean,
    settings: UiSettings,
    onClose: () -> Unit,
    onEdit: (Long) -> Unit,
    onTrim: (Long) -> Unit,
    vm: ViewerViewModel,
    actions: ActionsViewModel = hiltViewModel(),
) {
    val ctx = LocalContext.current
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val pager = rememberPagerState(initialPage = start.coerceIn(0, (count - 1).coerceAtLeast(0))) { count }
    var chrome by remember { mutableStateOf(true) }
    var zoomed by remember { mutableStateOf(false) }
    var slideshow by remember { mutableStateOf(false) }
    var showInfo by remember { mutableStateOf(false) }
    var showCompress by remember { mutableStateOf(false) }
    var showAlbum by remember { mutableStateOf(false) }
    var menu by remember { mutableStateOf(false) }
    var dragY by remember { mutableFloatStateOf(0f) }
    val favs by actions.favoriteIds.collectAsStateWithLifecycle()
    val albums by actions.virtualAlbums.collectAsStateWithLifecycle()
    val current = itemAt(pager.currentPage)
    val consent = rememberConsentLauncher { ok -> if (ok) onClose() }

    BackHandler { if (slideshow) slideshow = false else onClose() }
    DisposableEffect(settings.keepScreenOn) {
        view.keepScreenOn = settings.keepScreenOn
        onDispose { view.keepScreenOn = false }
    }
    DisposableEffect(settings.volumeNav, count) {
        if (settings.volumeNav) {
            KeyEvents.onVolume = { up ->
                scope.launch { pager.animateScrollToPage((pager.currentPage + if (up) -1 else 1).coerceIn(0, (count - 1).coerceAtLeast(0))) }
                true
            }
        }
        onDispose { KeyEvents.onVolume = null }
    }
    LaunchedEffect(pager.currentPage) { zoomed = false }
    LaunchedEffect(slideshow, settings.slideshowSec, settings.slideshowTransition, count) {
        while (slideshow && count > 0) {
            delay(settings.slideshowSec * 1000L)
            val next = (pager.currentPage + 1) % count
            if (settings.slideshowTransition == SlideTransition.SLIDE) pager.animateScrollToPage(next) else pager.scrollToPage(next)
        }
    }

    fun run(id: String, item: MediaItem) {
        when (id) {
            "share" -> ShareUtil.share(ctx, listOf(item))
            "favorite" -> actions.toggleFavorite(listOf(item))
            "info" -> showInfo = true
            "edit" -> if (item.isVideo) onTrim(item.id) else onEdit(item.id)
            "delete" -> consent(actions.trashIntent(listOf(item)))
            "wallpaper" -> ShareUtil.wallpaper(ctx, item)
            "album" -> showAlbum = true
            "vault" -> actions.moveToVault(listOf(item)) { _, pi -> if (pi != null) consent(pi) }
            "copy" -> ShareUtil.copy(ctx, item)
            "print" -> ShareUtil.print(ctx, item)
            "compress" -> showCompress = true
            "slideshow" -> { slideshow = true; chrome = false }
        }
    }

    Box(
        Modifier.fillMaxSize()
            .background(MaterialTheme.colorScheme.background.copy(alpha = (1f - abs(dragY) / 1200f).coerceIn(0f, 1f)))
            .pointerInput(settings.swipeDismiss, zoomed) {
                if (settings.swipeDismiss && !zoomed) {
                    detectVerticalDragGestures(
                        onDragEnd = { if (abs(dragY) > 300f) onClose() else dragY = 0f },
                        onDragCancel = { dragY = 0f },
                    ) { _, dy -> dragY += dy }
                }
            },
    ) {
        HorizontalPager(
            state = pager,
            userScrollEnabled = !zoomed && !slideshow,
            beyondViewportPageCount = 1,
            key = { itemAt(it)?.uri?.toString() ?: "p$it" },
            modifier = Modifier.fillMaxSize().graphicsLayer { translationY = dragY },
        ) { page ->
            val item = itemAt(page)
            val isCurrent = page == pager.currentPage
            when {
                item == null -> Box(Modifier.fillMaxSize())
                item.isVideo -> VideoPage(item, isCurrent, settings)
                else -> ImagePage(
                    item, isCurrent, settings, slideshow,
                    onTap = { if (slideshow) slideshow = false else chrome = !chrome },
                    onZoom = { if (isCurrent) zoomed = it },
                )
            }
        }

        AnimatedVisibility(chrome && !slideshow, Modifier.align(Alignment.TopStart), enter = fadeIn(), exit = fadeOut()) {
            Row(
                Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.background.copy(alpha = 0.6f)).statusBarsPadding().padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onClose) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Close") }
                Text("${pager.currentPage + 1} / $count", style = MaterialTheme.typography.titleMedium)
                Text(current?.name.orEmpty(), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1, modifier = Modifier.padding(start = 12.dp).weight(1f))
            }
        }

        if (!readOnly && current != null) {
            AnimatedVisibility(chrome && !slideshow, Modifier.align(Alignment.BottomCenter), enter = fadeIn(), exit = fadeOut()) {
                val visible = ViewerActions.forItem(current, settings.hiddenActions)
                val bar = visible.take(5)
                val rest = visible.drop(5)
                Row(
                    Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.background.copy(alpha = 0.6f)).navigationBarsPadding().padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    bar.forEach { a ->
                        IconButton(onClick = { run(a.id, current) }, modifier = Modifier.weight(1f)) {
                            val isFav = a.id == "favorite" && current.id in favs
                            Icon(if (isFav) Icons.Filled.Favorite else a.icon, a.label, tint = if (isFav) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface)
                        }
                    }
                    if (rest.isNotEmpty()) {
                        Box(Modifier.weight(1f)) {
                            IconButton(onClick = { menu = true }, modifier = Modifier.align(Alignment.Center)) { Icon(Icons.Filled.MoreVert, "More") }
                            DropdownMenu(menu, { menu = false }) {
                                rest.forEach { a ->
                                    DropdownMenuItem(text = { Text(a.label) }, leadingIcon = { Icon(a.icon, null) },
                                        onClick = { menu = false; run(a.id, current) })
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showInfo && current != null) {
        ModalBottomSheet(onDismissRequest = { showInfo = false }, containerColor = MaterialTheme.colorScheme.surfaceContainerHigh) {
            InfoSheet(current, settings.dateStyle)
        }
    }
    if (showAlbum && current != null) {
        AlbumPickerDialog(albums,
            onPick = { actions.addToAlbum(it, listOf(current)); showAlbum = false },
            onCreate = { actions.createAlbum(it, listOf(current)); showAlbum = false },
            onDismiss = { showAlbum = false })
    }
    if (showCompress && current != null) {
        var q by remember { mutableFloatStateOf(70f) }
        AlertDialog(
            onDismissRequest = { showCompress = false },
            title = { Text("Compress image") },
            text = {
                Column {
                    Text("JPEG quality: ${q.roundToInt()}")
                    Slider(q, { q = it }, valueRange = 10f..100f)
                    Text("Saves a smaller copy. You can then move the original to Trash.", style = MaterialTheme.typography.bodyMedium)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    showCompress = false
                    scope.launch {
                        val uri = vm.compress(current, q.roundToInt())
                        if (uri == null) Toast.makeText(ctx, "Could not save (needs Android 10+)", Toast.LENGTH_SHORT).show()
                        else {
                            Toast.makeText(ctx, "Compressed copy saved", Toast.LENGTH_SHORT).show()
                            consent(actions.trashIntent(listOf(current)))
                        }
                    }
                }) { Text("Save copy") }
            },
            dismissButton = { TextButton(onClick = { showCompress = false }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun InfoSheet(item: MediaItem, style: DateStyle) {
    val ctx = LocalContext.current
    val exif by produceState<ExifData?>(null, item.uri) { value = withContext(Dispatchers.IO) { Exif.read(ctx, item.uri) } }
    @Composable fun row(k: String, v: String?) {
        if (v.isNullOrBlank()) return
        Row(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
            Text(k, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(0.4f))
            Text(v, modifier = Modifier.weight(0.6f))
        }
    }
    Column(Modifier.padding(horizontal = 24.dp).padding(bottom = 32.dp).navigationBarsPadding()) {
        Text("Details", style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(bottom = 8.dp))
        row("Name", item.name)
        val w = if (item.width > 0) item.width else exif?.width ?: 0
        val h = if (item.height > 0) item.height else exif?.height ?: 0
        if (w > 0 && h > 0) row("Resolution", "$w × $h")
        row("Size", formatSize(item.sizeBytes))
        row("Added", formatDate(item.dateAddedMs, style))
        row("Taken", exif?.dateTaken)
        row("Camera", listOfNotNull(exif?.make, exif?.model).joinToString(" "))
        row("ISO", exif?.iso)
        row("Shutter", exif?.shutter)
        row("Aperture", exif?.aperture)
        row("Focal length", exif?.focal)
        val lat = exif?.lat
        val lon = exif?.lon
        if (lat != null && lon != null) {
            row("Location", "%.5f, %.5f".format(lat, lon))
            OutlinedButton(onClick = { ShareUtil.openMap(ctx, lat, lon) }, modifier = Modifier.padding(top = 8.dp)) { Text("Open in Maps") }
        }
    }
}

// ---------------------------------------------------------------- images

private suspend fun PointerInputScope.detectZoomPan(
    isZoomed: () -> Boolean,
    onGesture: (centroid: Offset, pan: Offset, zoom: Float, rotation: Float) -> Unit,
    onEnd: () -> Unit,
) {
    awaitEachGesture {
        awaitFirstDown(requireUnconsumed = false)
        do {
            val ev = awaitPointerEvent()
            if (ev.changes.count { it.pressed } >= 2 || isZoomed()) {
                onGesture(ev.calculateCentroid(useCurrent = false), ev.calculatePan(), ev.calculateZoom(), ev.calculateRotation())
                ev.changes.forEach { if (it.positionChanged()) it.consume() }
            }
        } while (ev.changes.any { it.pressed })
        onEnd()
    }
}

@Composable
private fun ImagePage(
    item: MediaItem, isCurrent: Boolean, settings: UiSettings, slideshow: Boolean,
    onTap: () -> Unit, onZoom: (Boolean) -> Unit,
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    var rotation by remember { mutableFloatStateOf(0f) }
    var box by remember { mutableStateOf(IntSize.Zero) }
    val appear = remember { Animatable(1f) }

    LaunchedEffect(scale) { onZoom(scale > 1.02f) }
    LaunchedEffect(isCurrent) { if (!isCurrent) { scale = 1f; offset = Offset.Zero; rotation = 0f } }
    LaunchedEffect(isCurrent, slideshow) {
        if (isCurrent && slideshow) { appear.snapTo(0f); appear.animateTo(1f, tween(600)) } else appear.snapTo(1f)
    }

    fun clamp(o: Offset, s: Float): Offset {
        val mx = (box.width * (s - 1f) / 2f).coerceAtLeast(0f)
        val my = (box.height * (s - 1f) / 2f).coerceAtLeast(0f)
        return Offset(o.x.coerceIn(-mx, mx), o.y.coerceIn(-my, my))
    }

    suspend fun animateTo(s1: Float, o1: Offset, r1: Float) {
        val s0 = scale; val o0 = offset; val r0 = rotation
        Animatable(0f).animateTo(1f, spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessMedium)) {
            scale = lerp(s0, s1, value); offset = lerp(o0, o1, value); rotation = lerp(r0, r1, value)
        }
    }

    Box(
        Modifier.fillMaxSize()
            .graphicsLayer {
                when (settings.slideshowTransition) {
                    SlideTransition.FADE -> alpha = appear.value
                    SlideTransition.ZOOM -> { val z = 0.8f + 0.2f * appear.value; scaleX = z; scaleY = z; alpha = appear.value }
                    SlideTransition.SLIDE -> Unit
                }
            }
            .onSizeChanged { box = it }
            .pointerInput(settings.zoomTarget) {
                detectTapGestures(
                    onTap = { onTap() },
                    onDoubleTap = { tap ->
                        scope.launch {
                            if (scale > 1.05f) animateTo(1f, Offset.Zero, 0f)
                            else {
                                val t = settings.zoomTarget.toFloat()
                                val center = Offset(box.width / 2f, box.height / 2f)
                                animateTo(t, clamp((center - tap) * (t - 1f), t), 0f)
                            }
                        }
                    },
                )
            }
            .pointerInput(settings.gestureRotation) {
                detectZoomPan(
                    isZoomed = { scale > 1.02f },
                    onGesture = { c, pan, zoom, rot ->
                        val center = Offset(box.width / 2f, box.height / 2f)
                        val ns = (scale * zoom).coerceIn(0.7f, 6f)
                        val z = ns / scale
                        val rel = c - center
                        offset = clamp(rel + pan - (rel - offset) * z, ns)
                        scale = ns
                        if (settings.gestureRotation) rotation += rot
                    },
                    onEnd = { if (scale <= 1.02f) scope.launch { animateTo(1f, Offset.Zero, 0f) } },
                )
            },
    ) {
        AsyncImage(
            model = ImageRequest.Builder(ctx).data(item.uri).size(2048).build(),
            contentDescription = item.name,
            contentScale = ContentScale.Fit,
            modifier = Modifier.fillMaxSize().graphicsLayer {
                scaleX = scale; scaleY = scale
                translationX = offset.x; translationY = offset.y
                rotationZ = rotation
            },
        )
    }
}

// ---------------------------------------------------------------- video

@Composable
private fun VideoPage(item: MediaItem, isCurrent: Boolean, settings: UiSettings) {
    if (!isCurrent) {
        AsyncImage(
            model = ImageRequest.Builder(LocalContext.current).data(item.uri).size(1080).build(),
            contentDescription = item.name, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize(),
        )
    } else LivePlayer(item, settings)
}

@OptIn(UnstableApi::class, ExperimentalMaterial3Api::class)
@Composable
private fun LivePlayer(item: MediaItem, settings: UiSettings) {
    val ctx = LocalContext.current
    var speed by remember(item.uri) { mutableFloatStateOf(settings.playbackSpeed) }
    val player = remember(item.uri) {
        ExoPlayer.Builder(ctx).build().apply {
            setMediaItem(androidx.media3.common.MediaItem.fromUri(item.uri))
            prepare()
        }
    }
    DisposableEffect(player) { onDispose { player.release() } }
    LaunchedEffect(player, settings.autoplayVideo) { player.playWhenReady = settings.autoplayVideo }
    LaunchedEffect(player, settings.loopVideo) {
        player.repeatMode = if (settings.loopVideo) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
    }
    LaunchedEffect(player, speed) { player.setPlaybackSpeed(speed) }

    Box(Modifier.fillMaxSize()) {
        AndroidView(
            factory = { c -> PlayerView(c).apply { this.player = player; useController = true } },
            update = { it.player = player },
            modifier = Modifier.fillMaxSize().padding(bottom = 80.dp),
        )
        Surface(
            onClick = {
                val steps = listOf(0.5f, 1f, 1.5f, 2f)
                speed = steps[(steps.indexOf(speed).let { if (it < 0) 1 else it } + 1) % steps.size]
            },
            color = MaterialTheme.colorScheme.surfaceContainerHigh, shape = androidx.compose.foundation.shape.RoundedCornerShape(50),
            modifier = Modifier.align(Alignment.TopEnd).statusBarsPadding().padding(top = 56.dp, end = 12.dp),
        ) { Text("${speed}x", style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)) }
    }
}
