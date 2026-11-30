package com.md.gallery.ui.screens.discover

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import com.md.gallery.data.settings.Keys
import com.md.gallery.data.settings.SettingsRepository
import com.md.gallery.ui.components.TextInputDialog
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import javax.inject.Inject

data class Wall(val id: String, val thumb: String, val page: String, val author: String)

/** Optional wallpapers feed using the official Unsplash API with a key the user supplies. Not needed by the core app. */
@HiltViewModel
class DiscoverViewModel @Inject constructor(
    @ApplicationContext private val ctx: Context,
    private val settings: SettingsRepository,
) : ViewModel() {
    val items = MutableStateFlow<List<Wall>>(emptyList())
    val loading = MutableStateFlow(false)
    val error = MutableStateFlow<String?>(null)
    val hasKey = MutableStateFlow(true)
    private val cache = File(ctx.cacheDir, "discover.json")

    init { load(false) }

    fun saveKey(key: String) { viewModelScope.launch { settings.set(Keys.UNSPLASH_KEY, key); load(true) } }

    fun load(force: Boolean) {
        viewModelScope.launch {
            val key = settings.settings.first().unsplashKey
            hasKey.value = key.isNotBlank()
            if (key.isBlank()) { error.value = null; return@launch }
            loading.value = true; error.value = null
            runCatching {
                withContext(Dispatchers.IO) {
                    val fresh = cache.exists() && System.currentTimeMillis() - cache.lastModified() < 6 * 3600_000L
                    val json = if (!force && fresh) cache.readText() else fetch(key).also { cache.writeText(it) }
                    parse(json)
                }
            }.onSuccess { items.value = it }.onFailure { error.value = "Couldn't load wallpapers (${it.message})" }
            loading.value = false
        }
    }

    private fun fetch(key: String): String {
        val c = URL("https://api.unsplash.com/photos/random?count=24&query=wallpaper&orientation=portrait").openConnection() as HttpURLConnection
        c.setRequestProperty("Authorization", "Client-ID $key")
        c.setRequestProperty("Accept-Version", "v1")
        c.connectTimeout = 10_000; c.readTimeout = 15_000
        try {
            if (c.responseCode != 200) error("HTTP ${c.responseCode}")
            return c.inputStream.bufferedReader().use { it.readText() }
        } finally { c.disconnect() }
    }

    private fun parse(json: String): List<Wall> {
        val a = JSONArray(json)
        return (0 until a.length()).map {
            val o = a.getJSONObject(it)
            Wall(o.getString("id"), o.getJSONObject("urls").getString("small"),
                o.getJSONObject("links").getString("html"), o.getJSONObject("user").getString("name"))
        }
    }
}

@Composable
fun DiscoverScreen(bottomPadding: Dp, modifier: Modifier = Modifier, vm: DiscoverViewModel = hiltViewModel()) {
    val ctx = LocalContext.current
    val items by vm.items.collectAsStateWithLifecycle()
    val loading by vm.loading.collectAsStateWithLifecycle()
    val error by vm.error.collectAsStateWithLifecycle()
    val hasKey by vm.hasKey.collectAsStateWithLifecycle()
    var askKey by remember { mutableStateOf(false) }

    Column(modifier.fillMaxSize().statusBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Discover", style = MaterialTheme.typography.headlineMedium, modifier = Modifier.weight(1f))
            IconButton(onClick = { vm.load(true) }) { Icon(Icons.Filled.Refresh, "Refresh") }
        }
        when {
            !hasKey -> Column(Modifier.fillMaxSize().padding(32.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Wallpapers come from Unsplash. Add a free access key (unsplash.com/developers) to enable this feed.",
                    style = MaterialTheme.typography.bodyLarge)
                Button(onClick = { askKey = true }, modifier = Modifier.padding(top = 16.dp)) { Text("Enter access key") }
            }
            loading && items.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            else -> LazyVerticalGrid(
                columns = GridCells.Fixed(2), contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = bottomPadding),
                verticalArrangement = Arrangement.spacedBy(12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                error?.let { e -> item(span = { GridItemSpan(maxLineSpan) }) { Text(e, color = MaterialTheme.colorScheme.error) } }
                items(items, key = { it.id }) { w ->
                    Column(Modifier.clickable { runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(w.page))) } }) {
                        AsyncImage(
                            model = w.thumb, contentDescription = "Photo by ${w.author}", contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxWidth().aspectRatio(0.66f).clip(RoundedCornerShape(20.dp)).background(MaterialTheme.colorScheme.surfaceContainerHigh),
                        )
                        Text(w.author, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1,
                            modifier = Modifier.padding(start = 4.dp, top = 4.dp))
                    }
                }
            }
        }
    }
    if (askKey) TextInputDialog("Unsplash access key", label = "Access key", confirmText = "Save",
        onConfirm = { vm.saveKey(it); askKey = false }, onDismiss = { askKey = false })
}
