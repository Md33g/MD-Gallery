package com.md.gallery.ui.screens.search

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDateRangePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.md.gallery.data.db.FavoriteDao
import com.md.gallery.data.db.HistoryDao
import com.md.gallery.data.db.MetaDao
import com.md.gallery.data.db.SearchHistory
import com.md.gallery.data.media.MediaQuery
import com.md.gallery.data.media.TypeFilter
import com.md.gallery.data.settings.UiSettings
import com.md.gallery.ui.screens.browser.MediaBrowser
import com.md.gallery.ui.screens.viewer.ViewerRequest
import com.md.gallery.worker.Workers
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SizeOption(val label: String, val min: Long?, val max: Long?)

private val SIZES = listOf(
    SizeOption("Any size", null, null),
    SizeOption("< 1 MB", null, 1L shl 20),
    SizeOption("> 1 MB", 1L shl 20, null),
    SizeOption("> 10 MB", 10L shl 20, null),
    SizeOption("> 50 MB", 50L shl 20, null),
)

@OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
@HiltViewModel
class SearchViewModel @Inject constructor(
    private val meta: MetaDao,
    private val historyDao: HistoryDao,
    private val fav: FavoriteDao,
) : ViewModel() {
    val text = MutableStateFlow("")
    val type = MutableStateFlow(TypeFilter.ALL)
    val range = MutableStateFlow<Pair<Long?, Long?>>(null to null)
    val size = MutableStateFlow(SIZES[0])
    val favOnly = MutableStateFlow(false)

    val query: StateFlow<MediaQuery> = combine(text, type, range, size, favOnly) { t, ty, r, s, f -> arrayOf(t, ty, r, s, f) }
        .debounce(300)
        .mapLatest { a ->
            val t = (a[0] as String).trim()
            @Suppress("UNCHECKED_CAST") val r = a[2] as Pair<Long?, Long?>
            val s = a[3] as SizeOption
            MediaQuery(
                type = a[1] as TypeFilter, text = t,
                textOrIds = if (t.isBlank()) emptyList() else meta.searchIds(t),
                fromMs = r.first, toMs = r.second, minSize = s.min, maxSize = s.max,
                ids = if (a[4] as Boolean) fav.observeIds().first() else null,
            )
        }.stateIn(viewModelScope, SharingStarted.Eagerly, MediaQuery())

    val history = historyDao.observe().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val indexed = meta.observeCount().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)

    fun commit() { val t = text.value.trim(); if (t.isNotEmpty()) viewModelScope.launch { historyDao.add(SearchHistory(t, System.currentTimeMillis())) } }
    fun clearHistory() { viewModelScope.launch { historyDao.clear() } }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchScreen(
    settings: UiSettings,
    bottomPadding: Dp,
    onOpen: (ViewerRequest) -> Unit,
    onNavigate: (String) -> Unit,
    vm: SearchViewModel = hiltViewModel(),
) {
    val ctx = LocalContext.current
    val text by vm.text.collectAsStateWithLifecycle()
    val type by vm.type.collectAsStateWithLifecycle()
    val range by vm.range.collectAsStateWithLifecycle()
    val size by vm.size.collectAsStateWithLifecycle()
    val favOnly by vm.favOnly.collectAsStateWithLifecycle()
    val query by vm.query.collectAsStateWithLifecycle()
    val history by vm.history.collectAsStateWithLifecycle()
    val indexed by vm.indexed.collectAsStateWithLifecycle()
    var showDates by remember { mutableStateOf(false) }
    var sizeMenu by remember { mutableStateOf(false) }

    MediaBrowser(
        title = "Search", query = query, settings = settings, bottomPadding = bottomPadding,
        onOpen = { vm.commit(); onOpen(it) }, onNavigate = onNavigate,
        header = {
            Column(Modifier.padding(horizontal = 16.dp)) {
                OutlinedTextField(
                    value = text, onValueChange = { vm.text.value = it }, singleLine = true,
                    label = { Text("Filename, tag or text in photo") }, modifier = Modifier.fillMaxWidth(),
                )
                Row(Modifier.horizontalScroll(rememberScrollState()).padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TypeFilter.entries.forEach { t ->
                        FilterChip(type == t, { vm.type.value = t }, label = { Text(t.name.lowercase().replaceFirstChar { it.uppercase() }) })
                    }
                    FilterChip(favOnly, { vm.favOnly.value = !favOnly }, label = { Text("Favorites") })
                    FilterChip(range.first != null, { showDates = true }, label = { Text(if (range.first != null) "Date set" else "Date range") })
                    androidx.compose.foundation.layout.Box {
                        FilterChip(size.min != null || size.max != null, { sizeMenu = true }, label = { Text(size.label) })
                        DropdownMenu(sizeMenu, { sizeMenu = false }) {
                            SIZES.forEach { o -> DropdownMenuItem(text = { Text(o.label) }, onClick = { vm.size.value = o; sizeMenu = false }) }
                        }
                    }
                }
                if (text.isBlank() && history.isNotEmpty()) {
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        history.forEach { h -> FilterChip(false, { vm.text.value = h }, label = { Text(h) }) }
                        TextButton(onClick = vm::clearHistory) { Text("Clear") }
                    }
                }
                Row {
                    Text("$indexed photos indexed for tags / text / places", style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f).padding(top = 12.dp))
                    TextButton(onClick = { Workers.startScan(ctx) }) { Text("Index now") }
                }
            }
        },
    )

    if (showDates) {
        val st = rememberDateRangePickerState()
        DatePickerDialog(
            onDismissRequest = { showDates = false },
            confirmButton = {
                TextButton(onClick = {
                    vm.range.value = st.selectedStartDateMillis to st.selectedEndDateMillis?.plus(86_399_000L)
                    showDates = false
                }) { Text("Apply") }
            },
            dismissButton = { TextButton(onClick = { vm.range.value = null to null; showDates = false }) { Text("Clear") } },
        ) { DateRangePicker(st, modifier = Modifier.padding(bottom = 8.dp)) }
    }
}
