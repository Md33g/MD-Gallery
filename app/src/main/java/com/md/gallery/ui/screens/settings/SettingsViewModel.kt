package com.md.gallery.ui.screens.settings

import android.content.Context
import android.net.Uri
import androidx.datastore.preferences.core.Preferences
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.md.gallery.data.db.MetaDao
import com.md.gallery.data.settings.SettingsRepository
import com.md.gallery.data.settings.UiSettings
import com.md.gallery.data.vault.PinResult
import com.md.gallery.data.vault.VaultRepository
import com.md.gallery.ui.navigation.MIN_VISIBLE_TABS
import com.md.gallery.ui.navigation.Tab
import com.md.gallery.ui.navigation.resolveTabs
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val repo: SettingsRepository,
    private val meta: MetaDao,
    private val vault: VaultRepository,
    @ApplicationContext private val ctx: Context,
) : ViewModel() {

    val settings: StateFlow<UiSettings> = repo.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), UiSettings())

    fun <T> set(key: Preferences.Key<T>, value: T) { viewModelScope.launch { repo.set(key, value) } }
    fun setEnum(key: Preferences.Key<String>, value: Enum<*>) { viewModelScope.launch { repo.setEnum(key, value) } }

    /** Turning an ML feature on invalidates cached results so the next index run fills it in. */
    fun setMl(key: Preferences.Key<Boolean>, on: Boolean) {
        viewModelScope.launch { repo.set(key, on); if (on) meta.clearMl() }
    }
    fun clearMlCache() { viewModelScope.launch { meta.clearMl() } }

    fun toggleAction(id: String, show: Boolean) {
        val hidden = settings.value.hiddenActions.toMutableSet()
        if (show) hidden.remove(id) else hidden.add(id)
        set(com.md.gallery.data.settings.Keys.HIDDEN_ACTIONS, hidden)
    }

    private fun hiddenTabs(s: UiSettings) = s.hiddenTabs.mapNotNull { n -> Tab.entries.find { it.name == n } }.toSet()
    private fun fullOrder(s: UiSettings) = resolveTabs(s.tabOrder, emptySet(), s.showDiscover)

    fun moveTab(tab: Tab, delta: Int) {
        val s = settings.value
        val list = fullOrder(s).toMutableList()
        val from = list.indexOf(tab)
        val to = (from + delta).coerceIn(0, list.lastIndex)
        if (from < 0 || from == to) return
        list.add(to, list.removeAt(from))
        viewModelScope.launch { repo.setTabLayout(list, hiddenTabs(s)) }
    }

    fun setTabVisible(tab: Tab, visible: Boolean) {
        val s = settings.value
        if (tab == Tab.Settings) return
        val hidden = hiddenTabs(s).toMutableSet()
        if (visible) hidden.remove(tab) else hidden.add(tab)
        val visibleCount = fullOrder(s).count { it !in hidden }
        if (visibleCount < MIN_VISIBLE_TABS) return
        viewModelScope.launch { repo.setTabLayout(fullOrder(s), hidden) }
    }

    fun resetAll() { viewModelScope.launch { repo.resetAll() } }

    suspend fun backupJson(): String = repo.exportJson()
    suspend fun restoreJson(text: String): Boolean = repo.importJson(text)
    suspend fun vaultIndexJson(): String = vault.indexJson()

    suspend fun readText(uri: Uri): String? = withContext(Dispatchers.IO) {
        runCatching { ctx.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() } }.getOrNull()
    }
    suspend fun writeText(uri: Uri, text: String): Boolean = withContext(Dispatchers.IO) {
        runCatching { ctx.contentResolver.openOutputStream(uri, "wt")?.bufferedWriter()?.use { it.write(text) } != null }.getOrDefault(false)
    }

    // Vault PIN management
    val hasDecoy = MutableStateFlow(false)
    init { viewModelScope.launch { hasDecoy.value = vault.hasDecoy() } }
    suspend fun changePin(current: String, new: String): Boolean {
        if (vault.verify(current) != PinResult.OK) return false
        vault.setPin(new); return true
    }
    suspend fun setDecoy(pin: String): Boolean = vault.setDecoy(pin).also { if (it) hasDecoy.value = true }
    fun clearDecoy() { viewModelScope.launch { vault.clearDecoy(); hasDecoy.value = false } }
    suspend fun hasPin() = vault.hasPin()
}

