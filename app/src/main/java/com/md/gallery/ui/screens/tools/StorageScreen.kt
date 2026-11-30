package com.md.gallery.ui.screens.tools

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.md.gallery.data.media.FolderStat
import com.md.gallery.data.media.MediaRepository
import com.md.gallery.ui.navigation.Routes
import com.md.gallery.util.formatSize
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class StorageViewModel @Inject constructor(repo: MediaRepository) : ViewModel() {
    val stats = MutableStateFlow<List<FolderStat>?>(null)
    init { viewModelScope.launch { stats.value = repo.folderStats() } }
}

@Composable
fun StorageScreen(bottomPadding: Dp, onBack: () -> Unit, onNavigate: (String) -> Unit, vm: StorageViewModel = hiltViewModel()) {
    val stats by vm.stats.collectAsStateWithLifecycle()
    val colors = MaterialTheme.colorScheme
    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        Row(Modifier.padding(start = 4.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }
            Text("Storage", style = MaterialTheme.typography.headlineMedium)
        }
        val list = stats
        if (list == null) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            return
        }
        val total = list.sumOf { it.bytes }
        val max = list.maxOfOrNull { it.bytes }?.coerceAtLeast(1) ?: 1
        Text("${formatSize(total)} in ${list.sumOf { it.count }} items", color = colors.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp))
        Row(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { onNavigate(Routes.list("large")) }) { Text("Large files") }
            OutlinedButton(onClick = { onNavigate(Routes.DUPLICATES) }) { Text("Duplicates") }
        }
        LazyColumn(contentPadding = androidx.compose.foundation.layout.PaddingValues(start = 20.dp, end = 20.dp, bottom = bottomPadding)) {
            items(list, key = { it.name }) { f ->
                Column(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                    Row {
                        Text(f.name, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f), maxLines = 1)
                        Text("${formatSize(f.bytes)} · ${f.count}", style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
                    }
                    Box(Modifier.padding(top = 6.dp).fillMaxWidth().height(8.dp).clip(RoundedCornerShape(50)).background(colors.surfaceContainerHigh)) {
                        Box(Modifier.fillMaxWidth(f.bytes.toFloat() / max).height(8.dp).clip(RoundedCornerShape(50)).background(colors.primary))
                    }
                }
            }
        }
    }
}
