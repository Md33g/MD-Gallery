package com.md.gallery.ui.screens.tools

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import coil.compose.AsyncImage
import com.md.gallery.data.db.MetaDao
import com.md.gallery.data.media.MediaRepository
import com.md.gallery.ui.screens.browser.ActionsViewModel
import com.md.gallery.util.groupSimilar
import com.md.gallery.util.rememberConsentLauncher
import com.md.gallery.worker.Workers
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class DuplicatesViewModel @Inject constructor(private val meta: MetaDao, private val repo: MediaRepository) : ViewModel() {
    val groups = MutableStateFlow<List<List<Long>>?>(null)
    val indexed = MutableStateFlow(0)
    init { load() }
    fun load() {
        viewModelScope.launch(Dispatchers.Default) {
            groups.value = null
            val rows = meta.hashes()
            indexed.value = rows.size
            groups.value = groupSimilar(rows.map { it.id to it.dhash }, maxDist = 3)
        }
    }
    fun uri(id: Long) = repo.imageUri(id)
}

@Composable
fun DuplicatesScreen(
    bottomPadding: Dp, onBack: () -> Unit,
    vm: DuplicatesViewModel = hiltViewModel(), actions: ActionsViewModel = hiltViewModel(),
) {
    val ctx: Context = LocalContext.current
    val groups by vm.groups.collectAsStateWithLifecycle()
    val indexed by vm.indexed.collectAsStateWithLifecycle()
    val colors = MaterialTheme.colorScheme
    // Default: keep the first photo of each group, mark the rest for trashing.
    var marked by remember(groups) { mutableStateOf(groups.orEmpty().flatMap { it.drop(1) }.toSet()) }
    val consent = rememberConsentLauncher { ok -> if (ok) vm.load() }

    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        Row(Modifier.padding(start = 4.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }
            Text("Duplicates", style = MaterialTheme.typography.headlineMedium)
        }
        val g = groups
        when {
            g == null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            g.isEmpty() -> Column(Modifier.fillMaxSize().padding(32.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                Text("No similar photos found among $indexed indexed photos.", color = colors.onSurfaceVariant)
                TextButton(onClick = { Workers.startScan(ctx) }) { Text("Index library") }
            }
            else -> {
                Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("${g.size} groups · ${marked.size} marked", modifier = Modifier.weight(1f), color = colors.onSurfaceVariant)
                    Button(onClick = { consent(actions.trashUrisIntent(marked.map { vm.uri(it) })) }, enabled = marked.isNotEmpty()) { Text("Trash marked") }
                }
                LazyColumn(contentPadding = PaddingValues(bottom = bottomPadding)) {
                    items(g) { group ->
                        LazyRow(Modifier.padding(vertical = 6.dp), contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(group) { id ->
                                val on = id in marked
                                Box(
                                    Modifier.size(112.dp).clip(RoundedCornerShape(12.dp)).background(colors.surfaceContainerHigh)
                                        .clickable { marked = if (on) marked - id else marked + id },
                                ) {
                                    AsyncImage(vm.uri(id), null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                                    Icon(if (on) Icons.Filled.CheckCircle else Icons.Filled.RadioButtonUnchecked, if (on) "Marked" else "Keep",
                                        tint = if (on) colors.error else colors.onSurface, modifier = Modifier.align(Alignment.TopEnd).padding(6.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
