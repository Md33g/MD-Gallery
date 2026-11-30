package com.md.gallery.ui.screens.editor

import android.app.PendingIntent
import android.graphics.Bitmap
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.RotateLeft
import androidx.compose.material.icons.automirrored.filled.RotateRight
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Flip
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import com.md.gallery.data.media.MediaRepository
import com.md.gallery.ui.components.ConfirmDialog
import com.md.gallery.ui.components.TextInputDialog
import com.md.gallery.ui.theme.Error
import com.md.gallery.ui.theme.OnSurface
import com.md.gallery.ui.theme.Primary
import com.md.gallery.util.Bitmaps
import com.md.gallery.util.rememberConsentLauncher
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject
import kotlin.math.min
import kotlin.math.roundToInt

@HiltViewModel
class EditorViewModel @Inject constructor(private val repo: MediaRepository) : ViewModel() {
    fun uri(id: Long): Uri = repo.imageUri(id)
    suspend fun saveCopy(b: Bitmap, name: String): Uri? = repo.saveBitmap(b, name)
    suspend fun overwrite(uri: Uri, b: Bitmap): Boolean = repo.overwrite(uri, b)
    fun writeRequest(uri: Uri): PendingIntent? = repo.writeRequest(listOf(uri))
}

private enum class Tool(val label: String) { CROP("Crop"), ADJUST("Adjust"), FILTERS("Filters"), DRAW("Draw"), TEXT("Text") }

// Palette-only swatches (no color picker).
private val SWATCHES = listOf(Primary, OnSurface, Error, Color.White)

private fun Bitmap.downscale(max: Int): Bitmap {
    val s = max.toFloat() / maxOf(width, height)
    return if (s >= 1f) this else Bitmap.createScaledBitmap(this, (width * s).roundToInt(), (height * s).roundToInt(), true)
}

@Composable
fun EditorScreen(id: Long, onBack: () -> Unit, vm: EditorViewModel = hiltViewModel()) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val uri = remember(id) { vm.uri(id) }
    val src by produceState<Bitmap?>(null, id) { value = withContext(Dispatchers.IO) { Bitmaps.decode(ctx, uri, 2048) } }
    val small = remember(src) { src?.downscale(1280) }
    var st by remember { mutableStateOf(EditState()) }
    var tool by remember { mutableStateOf(Tool.CROP) }
    val preview by produceState<Bitmap?>(null, small, st) {
        value = small?.let { b -> withContext(Dispatchers.Default) { EditEngine.render(b, st) } }
    }
    var color by remember { mutableStateOf(Primary) }
    var strokeWidth by remember { mutableStateOf(0.012f) }
    var textSize by remember { mutableStateOf(0.08f) }
    var current by remember { mutableStateOf<List<Offset>>(emptyList()) }
    var pendingText by remember { mutableStateOf<Offset?>(null) }
    var showSave by remember { mutableStateOf(false) }
    var confirmOverwrite by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }

    suspend fun fullRender(): Bitmap? = withContext(Dispatchers.Default) {
        Bitmaps.decode(ctx, uri, 4096)?.let { EditEngine.render(it, st) }
    }
    val writeConsent = rememberConsentLauncher { ok ->
        if (ok) scope.launch {
            busy = true
            val b = fullRender()
            val done = b != null && vm.overwrite(uri, b)
            busy = false
            Toast.makeText(ctx, if (done) "Saved" else "Could not overwrite", Toast.LENGTH_SHORT).show()
            if (done) onBack()
        }
    }

    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Close editor") }
            Text("Edit", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
            IconButton(
                onClick = { st = if (st.texts.isNotEmpty() && (st.strokes.isEmpty() || tool == Tool.TEXT)) st.copy(texts = st.texts.dropLast(1)) else st.copy(strokes = st.strokes.dropLast(1)) },
                enabled = st.canUndo,
            ) { Icon(Icons.AutoMirrored.Filled.Undo, "Undo overlay") }
            IconButton(onClick = { showSave = true }, enabled = src != null && !busy) { Icon(Icons.Filled.Check, "Save") }
        }

        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            val p = preview
            if (p == null || busy) CircularProgressIndicator()
            else BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                val ar = p.width.toFloat() / p.height
                val bw = if (maxWidth / maxHeight > ar) maxHeight * ar else maxWidth
                Box(
                    Modifier.size(bw, bw / ar)
                        .pointerInput(tool, color, strokeWidth, textSize) {
                            fun norm(o: Offset) = Offset((o.x / size.width).coerceIn(0f, 1f), (o.y / size.height).coerceIn(0f, 1f))
                            when (tool) {
                                Tool.DRAW -> detectDragGestures(
                                    onDragStart = { current = listOf(norm(it)) },
                                    onDrag = { ch, _ -> ch.consume(); current = current + norm(ch.position) },
                                    onDragEnd = {
                                        if (current.isNotEmpty()) st = st.copy(strokes = st.strokes + DrawStroke(color.toArgb(), strokeWidth, current))
                                        current = emptyList()
                                    },
                                    onDragCancel = { current = emptyList() },
                                )
                                Tool.TEXT -> detectTapGestures { pendingText = norm(it) }
                                else -> Unit
                            }
                        },
                ) {
                    Image(p.asImageBitmap(), "Preview", contentScale = ContentScale.FillBounds, modifier = Modifier.fillMaxSize())
                    Canvas(Modifier.fillMaxSize()) {
                        if (current.size > 1) {
                            val path = Path()
                            current.forEachIndexed { i, o -> if (i == 0) path.moveTo(o.x * size.width, o.y * size.height) else path.lineTo(o.x * size.width, o.y * size.height) }
                            drawPath(path, color, style = Stroke(width = strokeWidth * min(size.width, size.height), cap = androidx.compose.ui.graphics.StrokeCap.Round))
                        }
                    }
                }
            }
        }

        // Tool panel
        Column(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceContainerHigh).padding(vertical = 8.dp)) {
            when (tool) {
                Tool.CROP -> {
                    Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        CropAspect.entries.forEach { a -> FilterChip(st.cropAspect == a, { st = st.copy(cropAspect = a) }, label = { Text(a.label) }) }
                        IconButton(onClick = { st = st.copy(rotation90 = (st.rotation90 + 3) % 4) }) { Icon(Icons.AutoMirrored.Filled.RotateLeft, "Rotate left") }
                        IconButton(onClick = { st = st.copy(rotation90 = (st.rotation90 + 1) % 4) }) { Icon(Icons.AutoMirrored.Filled.RotateRight, "Rotate right") }
                        FilterChip(st.flipH, { st = st.copy(flipH = !st.flipH) }, label = { Text("Flip H") }, leadingIcon = { Icon(Icons.Filled.Flip, null) })
                        FilterChip(st.flipV, { st = st.copy(flipV = !st.flipV) }, label = { Text("Flip V") })
                    }
                    Labeled("Zoom", st.cropZoom, 1f..3f) { st = st.copy(cropZoom = it) }
                    Labeled("Straighten", st.straighten, -15f..15f) { st = st.copy(straighten = it) }
                }
                Tool.ADJUST -> {
                    Labeled("Brightness", st.brightness, -0.5f..0.5f) { st = st.copy(brightness = it) }
                    Labeled("Contrast", st.contrast, 0.5f..1.5f) { st = st.copy(contrast = it) }
                    Labeled("Saturation", st.saturation, 0f..2f) { st = st.copy(saturation = it) }
                }
                Tool.FILTERS -> Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterPreset.entries.forEach { f -> FilterChip(st.filter == f, { st = st.copy(filter = f) }, label = { Text(f.label) }) }
                }
                Tool.DRAW -> {
                    Swatches(color) { color = it }
                    Labeled("Brush", strokeWidth, 0.004f..0.04f) { strokeWidth = it }
                }
                Tool.TEXT -> {
                    Text("Tap the photo to place text", Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Swatches(color) { color = it }
                    Labeled("Size", textSize, 0.03f..0.2f) { textSize = it }
                }
            }
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Tool.entries.forEach { t -> FilterChip(tool == t, { tool = t }, label = { Text(t.label) }) }
            }
        }
    }

    pendingText?.let { pos ->
        TextInputDialog("Add text", label = "Text", confirmText = "Add",
            onConfirm = { t -> st = st.copy(texts = st.texts + TextLayer(t, pos.x, pos.y, color.toArgb(), textSize)); pendingText = null },
            onDismiss = { pendingText = null })
    }
    if (showSave) {
        AlertDialog(
            onDismissRequest = { showSave = false },
            title = { Text("Save edits") },
            text = { Text("Save as a new copy, or replace the original photo?") },
            confirmButton = {
                TextButton(onClick = {
                    showSave = false
                    scope.launch {
                        busy = true
                        val b = fullRender()
                        val u = b?.let { vm.saveCopy(it, "edit_${System.currentTimeMillis()}") }
                        busy = false
                        Toast.makeText(ctx, if (u != null) "Saved copy to Pictures/MD Gallery" else "Could not save (needs Android 10+)", Toast.LENGTH_SHORT).show()
                        if (u != null) onBack()
                    }
                }) { Text("Save copy") }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = { showSave = false; confirmOverwrite = true }) { Text("Overwrite", color = MaterialTheme.colorScheme.error) }
                    TextButton(onClick = { showSave = false }) { Text("Cancel") }
                }
            },
        )
    }
    if (confirmOverwrite) {
        ConfirmDialog("Overwrite original?", "The original photo will be replaced. This can't be undone.", "Overwrite",
            onConfirm = { confirmOverwrite = false; writeConsent(vm.writeRequest(uri)) }, onDismiss = { confirmOverwrite = false })
    }
}

@Composable
private fun Labeled(label: String, value: Float, range: ClosedFloatingPointRange<Float>, onChange: (Float) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(end = 12.dp).size(width = 84.dp, height = 20.dp))
        Slider(value, onChange, valueRange = range, modifier = Modifier.weight(1f))
    }
}

@Composable
private fun Swatches(selected: Color, onPick: (Color) -> Unit) {
    Row(Modifier.padding(horizontal = 16.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        SWATCHES.forEach { c ->
            Box(
                Modifier.size(32.dp).background(c, CircleShape)
                    .border(2.dp, if (c == selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outline, CircleShape)
                    .clickable { onPick(c) },
            )
        }
    }
}
