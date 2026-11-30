package com.md.gallery.ui.screens.editor

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import com.md.gallery.data.media.MediaRepository
import com.md.gallery.ui.theme.Background
import com.md.gallery.util.Bitmaps
import com.md.gallery.util.CollagePreset
import com.md.gallery.util.collageRects
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject
import kotlin.math.max

@HiltViewModel
class CollageViewModel @Inject constructor(private val repo: MediaRepository) : ViewModel() {
    fun uri(id: Long): Uri = repo.imageUri(id)
    suspend fun save(b: Bitmap): Uri? = repo.saveBitmap(b, "collage_${System.currentTimeMillis()}")
}

/** Center-crops each bitmap into its cell on a black canvas. */
fun renderCollage(bitmaps: List<Bitmap>, preset: CollagePreset, size: Int, gap: Int): Bitmap {
    val out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val c = Canvas(out)
    c.drawColor(Background.toArgb())
    val paint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
    collageRects(preset, bitmaps.size).forEachIndexed { i, r ->
        val dst = RectF(r.l * size + gap, r.t * size + gap, r.r * size - gap, r.b * size - gap)
        val b = bitmaps[i]
        val ar = dst.width() / dst.height()
        val srcAr = b.width.toFloat() / b.height
        val src = if (srcAr > ar) {
            val w = (b.height * ar).toInt(); Rect((b.width - w) / 2, 0, (b.width + w) / 2, b.height)
        } else {
            val h = (b.width / ar).toInt(); Rect(0, (b.height - h) / 2, b.width, (b.height + h) / 2)
        }
        c.drawBitmap(b, src, dst, paint)
    }
    return out
}

@Composable
fun CollageScreen(ids: List<Long>, onBack: () -> Unit, vm: CollageViewModel = hiltViewModel()) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var preset by remember { mutableStateOf(CollagePreset.GRID) }
    var saving by remember { mutableStateOf(false) }
    val bitmaps by produceState<List<Bitmap>>(emptyList(), ids) {
        value = withContext(Dispatchers.IO) { ids.take(9).mapNotNull { Bitmaps.decode(ctx, vm.uri(it), 1280) } }
    }
    val preview by produceState<Bitmap?>(null, bitmaps, preset) {
        value = if (bitmaps.size < 2) null else withContext(Dispatchers.Default) { renderCollage(bitmaps, preset, 1024, 4) }
    }

    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }
            Text("Collage", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
            IconButton(enabled = bitmaps.size >= 2 && !saving, onClick = {
                scope.launch {
                    saving = true
                    val u = withContext(Dispatchers.Default) { renderCollage(bitmaps, preset, 2048, 8) }.let { vm.save(it) }
                    saving = false
                    Toast.makeText(ctx, if (u != null) "Saved to Pictures/MD Gallery" else "Could not save (needs Android 10+)", Toast.LENGTH_SHORT).show()
                    if (u != null) onBack()
                }
            }) { Icon(Icons.Filled.Check, "Save") }
        }
        Box(Modifier.weight(1f).fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
            val p = preview
            if (p == null) CircularProgressIndicator()
            else Image(p.asImageBitmap(), "Collage preview", modifier = Modifier.fillMaxWidth().aspectRatio(1f))
        }
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            CollagePreset.entries.forEach { p -> FilterChip(preset == p, { preset = p }, label = { Text(p.label) }) }
        }
    }
}
