package com.md.gallery.ui.screens.vault

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import coil.compose.AsyncImage
import com.md.gallery.data.db.VaultDao
import com.md.gallery.data.db.VaultItem
import com.md.gallery.data.media.MediaItem
import com.md.gallery.data.settings.SettingsRepository
import com.md.gallery.data.vault.PinResult
import com.md.gallery.data.vault.VaultRepository
import com.md.gallery.data.vault.VaultState
import com.md.gallery.ui.components.ConfirmDialog
import com.md.gallery.ui.screens.viewer.ViewerRequest
import com.md.gallery.util.Biometrics
import com.md.gallery.util.findFragmentActivity
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File
import javax.inject.Inject

@HiltViewModel
class VaultViewModel @Inject constructor(
    private val repo: VaultRepository,
    dao: VaultDao,
    settings: SettingsRepository,
) : ViewModel() {
    val state: StateFlow<VaultState> = repo.session.state
    val hasPin = MutableStateFlow<Boolean?>(null)
    val biometric: StateFlow<Boolean> = settings.settings.map { it.biometric }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    /** Decoy sessions always see an empty vault. */
    val items: StateFlow<List<VaultItem>> = combine(dao.observe(), repo.session.state) { l, s -> if (s == VaultState.REAL) l else emptyList() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    init { viewModelScope.launch { hasPin.value = repo.hasPin() } }

    fun create(pin: String) { viewModelScope.launch { repo.setPin(pin); hasPin.value = true; repo.unlock(false) } }
    fun unlock(pin: String, onBad: () -> Unit) {
        viewModelScope.launch {
            when (repo.verify(pin)) {
                PinResult.OK -> repo.unlock(false)
                PinResult.DECOY -> repo.unlock(true)
                PinResult.BAD -> onBad()
            }
        }
    }
    fun unlockBiometric() = repo.unlock(false)
    fun lock() = repo.session.lock()
    fun file(v: VaultItem): File = repo.file(v)
    fun restore(items: List<VaultItem>, onDone: (Int) -> Unit) { viewModelScope.launch { onDone(repo.restore(items)) } }
    fun delete(items: List<VaultItem>) { viewModelScope.launch { repo.delete(items) } }
}

@Composable
fun VaultScreen(
    bottomPadding: Dp,
    onOpen: (ViewerRequest) -> Unit,
    modifier: Modifier = Modifier,
    vm: VaultViewModel = hiltViewModel(),
) {
    val hasPin by vm.hasPin.collectAsStateWithLifecycle()
    val state by vm.state.collectAsStateWithLifecycle()
    Box(modifier.fillMaxSize().statusBarsPadding()) {
        when {
            hasPin == null -> CircularProgressIndicator(Modifier.align(Alignment.Center))
            hasPin == false -> PinSetup(vm)
            state == VaultState.LOCKED -> PinEntry(vm)
            else -> VaultGrid(vm, bottomPadding, onOpen)
        }
    }
}

@Composable
private fun PinSetup(vm: VaultViewModel) {
    var pin by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    Column(Modifier.fillMaxSize().padding(32.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(Icons.Filled.Lock, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(48.dp))
        Text("Create a vault PIN", style = MaterialTheme.typography.headlineMedium, modifier = Modifier.padding(top = 16.dp))
        Text("At least 4 digits. There is no recovery if you forget it.", color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(vertical = 8.dp))
        OutlinedTextField(pin, { pin = it.filter(Char::isDigit).take(12) }, label = { Text("PIN") }, singleLine = true,
            visualTransformation = PasswordVisualTransformation(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword))
        OutlinedTextField(confirm, { confirm = it.filter(Char::isDigit).take(12) }, label = { Text("Confirm PIN") }, singleLine = true,
            visualTransformation = PasswordVisualTransformation(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
            modifier = Modifier.padding(top = 8.dp))
        Button(onClick = { vm.create(pin) }, enabled = pin.length >= 4 && pin == confirm, modifier = Modifier.padding(top = 16.dp)) { Text("Create vault") }
    }
}

@Composable
private fun PinEntry(vm: VaultViewModel) {
    val ctx = LocalContext.current
    val biometric by vm.biometric.collectAsStateWithLifecycle()
    var pin by remember { mutableStateOf("") }
    var error by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().padding(32.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(Icons.Filled.Lock, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(48.dp))
        Text("Vault locked", style = MaterialTheme.typography.headlineMedium, modifier = Modifier.padding(vertical = 16.dp))
        OutlinedTextField(
            pin, { pin = it.filter(Char::isDigit).take(12); error = false }, label = { Text("PIN") }, singleLine = true, isError = error,
            supportingText = { if (error) Text("Wrong PIN") },
            visualTransformation = PasswordVisualTransformation(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
        )
        Row(Modifier.padding(top = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Button(onClick = { vm.unlock(pin) { error = true; pin = "" } }, enabled = pin.length >= 4) { Text("Unlock") }
            if (biometric && Biometrics.available(ctx)) {
                OutlinedButton(onClick = { ctx.findFragmentActivity()?.let { Biometrics.prompt(it, "Unlock vault") { vm.unlockBiometric() } } }) {
                    Icon(Icons.Filled.Fingerprint, null)
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun VaultGrid(vm: VaultViewModel, bottomPadding: Dp, onOpen: (ViewerRequest) -> Unit) {
    val ctx = LocalContext.current
    val items by vm.items.collectAsStateWithLifecycle()
    var selected by remember { mutableStateOf(setOf<Long>()) }
    var confirmDelete by remember { mutableStateOf(false) }
    val colors = MaterialTheme.colorScheme
    val chosen = items.filter { it.id in selected }
    BackHandler(selected.isNotEmpty()) { selected = emptySet() }

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            if (selected.isNotEmpty()) {
                IconButton(onClick = { selected = emptySet() }) { Icon(Icons.Filled.Close, "Clear") }
                Text("${selected.size} selected", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                IconButton(onClick = { vm.restore(chosen) { n -> Toast.makeText(ctx, if (n > 0) "$n restored to Pictures/Restored" else "Restore needs Android 10+", Toast.LENGTH_SHORT).show() }; selected = emptySet() }) {
                    Icon(Icons.Filled.Restore, "Restore")
                }
                IconButton(onClick = { confirmDelete = true }) { Icon(Icons.Filled.DeleteForever, "Delete") }
            } else {
                Text("Vault", style = MaterialTheme.typography.headlineMedium, modifier = Modifier.weight(1f).padding(start = 8.dp))
                OutlinedButton(onClick = vm::lock) { Icon(Icons.Filled.Lock, null); Text("  Lock") }
            }
        }
        if (items.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
                Text("The vault is empty.\nSelect photos in Photos and tap the lock icon to move them here.",
                    color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodyLarge)
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(3), contentPadding = PaddingValues(start = 2.dp, end = 2.dp, bottom = bottomPadding),
                verticalArrangement = Arrangement.spacedBy(2.dp), horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                items(items, key = { it.id }) { v ->
                    val file = vm.file(v)
                    Box(
                        Modifier.aspectRatio(1f).clip(RoundedCornerShape(4.dp)).background(colors.surfaceContainerHigh)
                            .combinedClickable(
                                onClick = {
                                    if (selected.isNotEmpty()) selected = if (v.id in selected) selected - v.id else selected + v.id
                                    else onOpen(ViewerRequest.Static(items.map { toMedia(it, vm.file(it)) }, items.indexOf(v)))
                                },
                                onLongClick = { selected = selected + v.id },
                            ),
                    ) {
                        AsyncImage(model = file, contentDescription = v.displayName, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                        if (v.isVideo) Icon(Icons.Filled.PlayCircle, null, modifier = Modifier.align(Alignment.BottomStart).padding(4.dp))
                        if (v.id in selected) Icon(Icons.Filled.CheckCircle, null, tint = colors.primary, modifier = Modifier.align(Alignment.TopStart).padding(6.dp))
                    }
                }
            }
        }
    }
    if (confirmDelete) {
        ConfirmDialog("Delete from vault?", "${selected.size} item(s) will be deleted permanently.", "Delete",
            onConfirm = { vm.delete(chosen); selected = emptySet(); confirmDelete = false }, onDismiss = { confirmDelete = false })
    }
}

private fun toMedia(v: VaultItem, f: File) = MediaItem(
    id = v.id, uri = Uri.fromFile(f), name = v.displayName, isVideo = v.isVideo, dateAddedMs = v.addedAt, sizeBytes = v.sizeBytes,
)
