package com.md.gallery.ui.screens.editor

import android.content.Context
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.Transformer
import androidx.media3.ui.PlayerView
import com.md.gallery.data.media.MediaRepository
import com.md.gallery.util.Bitmaps
import com.md.gallery.util.formatDuration
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject
import androidx.media3.common.MediaItem as M3Item

@HiltViewModel
class TrimViewModel @Inject constructor(private val repo: MediaRepository, @ApplicationContext private val ctx: Context) : ViewModel() {
    fun uri(id: Long): Uri = repo.videoUri(id)

    /** Must be called on the main thread (Transformer requires a Looper). */
    @androidx.annotation.OptIn(UnstableApi::class)
    fun trim(uri: Uri, startMs: Long, endMs: Long, onDone: (File?) -> Unit) {
        val out = File(File(ctx.cacheDir, "tmp").apply { mkdirs() }, "trim_${System.currentTimeMillis()}.mp4")
        val item = M3Item.Builder().setUri(uri)
            .setClippingConfiguration(M3Item.ClippingConfiguration.Builder().setStartPositionMs(startMs).setEndPositionMs(endMs).build())
            .build()
        Transformer.Builder(ctx).addListener(object : Transformer.Listener {
            override fun onCompleted(composition: Composition, exportResult: ExportResult) = onDone(out)
            override fun onError(composition: Composition, exportResult: ExportResult, exportException: ExportException) = onDone(null)
        }).build().start(EditedMediaItem.Builder(item).build(), out.absolutePath)
    }

    suspend fun publish(file: File, name: String): Uri? = repo.importFile(file, name, true, "MD Gallery").also { file.delete() }
}

@androidx.annotation.OptIn(UnstableApi::class)
@Composable
fun TrimScreen(id: Long, onBack: () -> Unit, vm: TrimViewModel = hiltViewModel()) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val uri = remember(id) { vm.uri(id) }
    val duration by produceState(0L, id) { value = withContext(Dispatchers.IO) { Bitmaps.videoDurationMs(ctx, uri) } }
    var start by remember { mutableFloatStateOf(0f) }
    var end by remember { mutableFloatStateOf(1f) }
    var busy by remember { mutableStateOf(false) }
    val player = remember(uri) { ExoPlayer.Builder(ctx).build().apply { setMediaItem(M3Item.fromUri(uri)); prepare() } }
    DisposableEffect(player) { onDispose { player.release() } }

    val startMs = (start * duration).toLong()
    val endMs = (end * duration).toLong()

    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }
            Text("Trim video", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
            if (busy) CircularProgressIndicator(Modifier.padding(end = 12.dp)) else
                IconButton(enabled = duration > 0 && endMs - startMs >= 500, onClick = {
                    busy = true
                    vm.trim(uri, startMs, endMs) { f ->
                        scope.launch {
                            val saved = f?.let { vm.publish(it, "trim_${System.currentTimeMillis()}.mp4") }
                            busy = false
                            Toast.makeText(ctx, if (saved != null) "Saved to Movies/MD Gallery" else "Trim failed (saving needs Android 10+)", Toast.LENGTH_LONG).show()
                            if (saved != null) onBack()
                        }
                    }
                }) { Icon(Icons.Filled.Check, "Save trimmed copy") }
        }
        AndroidView(
            factory = { c -> PlayerView(c).apply { this.player = player; useController = true } },
            modifier = Modifier.weight(1f).fillMaxWidth(),
        )
        Column(Modifier.padding(16.dp)) {
            Text("Start  ${formatDuration(startMs)}", style = MaterialTheme.typography.bodyMedium)
            Slider(start, { start = it.coerceAtMost(end - 0.01f); player.seekTo((start * duration).toLong()) }, valueRange = 0f..1f)
            Text("End  ${formatDuration(endMs)}", style = MaterialTheme.typography.bodyMedium)
            Slider(end, { end = it.coerceAtLeast(start + 0.01f) }, valueRange = 0f..1f)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = {
                    player.setMediaItem(M3Item.Builder().setUri(uri).setClippingConfiguration(
                        M3Item.ClippingConfiguration.Builder().setStartPositionMs(startMs).setEndPositionMs(endMs).build()).build())
                    player.prepare(); player.play()
                }) { Text("Preview clip") }
                Text("Length ${formatDuration(endMs - startMs)}", Modifier.padding(top = 10.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
