package com.md.gallery.ui.screens.tools

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.drawable.BitmapDrawable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.md.gallery.data.db.GeoRow
import com.md.gallery.data.db.MetaDao
import com.md.gallery.data.media.MediaQuery
import com.md.gallery.ui.screens.viewer.ViewerRequest
import com.md.gallery.ui.theme.OnSurface
import com.md.gallery.ui.theme.Primary
import com.md.gallery.util.Trips
import com.md.gallery.worker.Workers
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import org.osmdroid.config.Configuration
import org.osmdroid.events.MapListener
import org.osmdroid.events.ScrollEvent
import org.osmdroid.events.ZoomEvent
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.BoundingBox
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker
import java.io.File
import javax.inject.Inject

@HiltViewModel
class MapViewModel @Inject constructor(private val meta: MetaDao) : ViewModel() {
    val geo = MutableStateFlow<List<GeoRow>>(emptyList())
    val loaded = MutableStateFlow(false)
    init { viewModelScope.launch { geo.value = meta.geo(); loaded.value = true } }
}

private fun bubble(ctx: Context, count: Int): BitmapDrawable {
    val d = ctx.resources.displayMetrics.density
    val size = ((if (count > 99) 52 else 44) * d).toInt()
    val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val c = Canvas(bmp)
    c.drawCircle(size / 2f, size / 2f, size / 2f - 2 * d, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Primary.toArgb() })
    c.drawCircle(size / 2f, size / 2f, size / 2f - 2 * d, Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = OnSurface.toArgb(); style = Paint.Style.STROKE; strokeWidth = 2 * d
    })
    c.drawText(count.toString(), size / 2f, size / 2f + 5 * d, Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.WHITE; textSize = 14 * d; textAlign = Paint.Align.CENTER; isFakeBoldText = true
    })
    return BitmapDrawable(ctx.resources, bmp)
}

@Composable
fun MapScreen(onBack: () -> Unit, onOpen: (ViewerRequest) -> Unit, vm: MapViewModel = hiltViewModel()) {
    val ctx = LocalContext.current
    val geo by vm.geo.collectAsStateWithLifecycle()
    val loaded by vm.loaded.collectAsStateWithLifecycle()
    val lifecycle = LocalLifecycleOwner.current.lifecycle

    val map = remember {
        Configuration.getInstance().apply {
            userAgentValue = ctx.packageName // OSM tile policy: identify the app
            osmdroidBasePath = File(ctx.cacheDir, "osmdroid")
            osmdroidTileCache = File(ctx.cacheDir, "osmdroid/tiles")
        }
        MapView(ctx).apply {
            setTileSource(TileSourceFactory.MAPNIK)
            setMultiTouchControls(true)
            minZoomLevel = 2.0
            controller.setZoom(3.0)
        }
    }
    DisposableEffect(lifecycle) {
        val obs = LifecycleEventObserver { _, e ->
            if (e == Lifecycle.Event.ON_RESUME) map.onResume() else if (e == Lifecycle.Event.ON_PAUSE) map.onPause()
        }
        lifecycle.addObserver(obs)
        onDispose { lifecycle.removeObserver(obs); map.onDetach() }
    }

    fun render() {
        map.overlays.clear()
        Trips.mapClusters(geo, map.zoomLevelDouble).forEach { c ->
            map.overlays.add(Marker(map).apply {
                position = GeoPoint(c.lat, c.lon)
                icon = bubble(ctx, c.ids.size)
                setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                setOnMarkerClickListener { _, _ -> onOpen(ViewerRequest.Query(MediaQuery(ids = c.ids), 0)); true }
            })
        }
        map.invalidate()
    }

    LaunchedEffect(geo) {
        if (geo.isEmpty()) return@LaunchedEffect
        val pts = geo.map { GeoPoint(it.lat, it.lon) }
        if (pts.size == 1) { map.controller.setZoom(12.0); map.controller.setCenter(pts[0]) }
        else map.post { map.zoomToBoundingBox(BoundingBox.fromGeoPoints(pts), false, 120) }
        render()
    }
    DisposableEffect(geo) {
        val l = object : MapListener {
            override fun onScroll(event: ScrollEvent?): Boolean = false
            override fun onZoom(event: ZoomEvent?): Boolean { render(); return false }
        }
        map.addMapListener(l)
        onDispose { map.removeMapListener(l) }
    }

    Box(Modifier.fillMaxSize()) {
        AndroidView(factory = { map }, modifier = Modifier.fillMaxSize())
        Row(Modifier.statusBarsPadding().padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }
        }
        if (loaded && geo.isEmpty()) {
            Column(Modifier.align(Alignment.Center).padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("No geotagged photos indexed yet.", style = MaterialTheme.typography.bodyLarge)
                TextButton(onClick = { Workers.startScan(ctx) }) { Text("Index library") }
            }
        }
    }
}
