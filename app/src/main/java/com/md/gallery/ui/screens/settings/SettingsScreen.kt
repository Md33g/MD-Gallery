package com.md.gallery.ui.screens.settings

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.compose.foundation.text.KeyboardOptions
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.md.gallery.data.media.SortOrder
import com.md.gallery.data.settings.AspectMode
import com.md.gallery.data.settings.DateStyle
import com.md.gallery.data.settings.DoubleTapAction
import com.md.gallery.data.settings.HapticLevel
import com.md.gallery.data.settings.Keys
import com.md.gallery.data.settings.SlideTransition
import com.md.gallery.data.settings.ViewMode
import com.md.gallery.ui.components.ConfirmDialog
import com.md.gallery.ui.components.TextInputDialog
import com.md.gallery.ui.navigation.MIN_VISIBLE_TABS
import com.md.gallery.ui.navigation.Routes
import com.md.gallery.ui.navigation.Tab
import com.md.gallery.ui.navigation.resolveTabs
import com.md.gallery.ui.screens.viewer.ViewerActions
import com.md.gallery.util.Biometrics
import com.md.gallery.worker.Workers
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/** Edit this to point at your own repository. */
const val REPO_URL = "https://github.com/"

private enum class Dlg { HIDDEN, EXT, KEY, PIN, DECOY, RESET, LICENSES }

@Composable
fun SettingsScreen(
    bottomPadding: Dp,
    onNavigate: (String) -> Unit,
    modifier: Modifier = Modifier,
    vm: SettingsViewModel = hiltViewModel(),
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val s by vm.settings.collectAsStateWithLifecycle()
    val hasDecoy by vm.hasDecoy.collectAsStateWithLifecycle()
    var dlg by remember { mutableStateOf<Dlg?>(null) }
    fun toast(m: String) = Toast.makeText(ctx, m, Toast.LENGTH_SHORT).show()

    val backupOut = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { u: Uri? ->
        if (u != null) scope.launch { toast(if (vm.writeText(u, vm.backupJson())) "Settings backed up" else "Backup failed") }
    }
    val vaultOut = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { u: Uri? ->
        if (u != null) scope.launch { toast(if (vm.writeText(u, vm.vaultIndexJson())) "Vault index exported" else "Export failed") }
    }
    val restoreIn = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { u: Uri? ->
        if (u != null) scope.launch {
            val t = vm.readText(u)
            toast(if (t != null && vm.restoreJson(t)) "Settings restored" else "Not a valid backup file")
        }
    }

    val tabs = resolveTabs(s.tabOrder, emptySet(), s.showDiscover)
    val visibleCount = tabs.count { it.name !in s.hiddenTabs || it == Tab.Settings }

    Column(modifier.fillMaxSize().statusBarsPadding().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = bottomPadding)) {
        Text("Settings", style = MaterialTheme.typography.headlineMedium, modifier = Modifier.padding(vertical = 12.dp))

        // ---------------- Appearance
        Section("Appearance")
        ChipRow("View mode", ViewMode.entries, s.viewMode, { it.label }) { vm.setEnum(Keys.VIEW_MODE, it) }
        SliderRow("Grid columns", s.gridColumns, 2..6) { vm.set(Keys.GRID_COLUMNS, it) }
        SliderRow("Grid spacing", s.gridSpacingDp, 0..12, "dp") { vm.set(Keys.GRID_SPACING, it) }
        SliderRow("Thumbnail corner radius", s.thumbCornerDp, 0..24, "dp") { vm.set(Keys.THUMB_CORNER, it) }
        ChipRow("Thumbnail aspect ratio", AspectMode.entries, s.aspect, { it.label }) { vm.setEnum(Keys.ASPECT, it) }
        ChipRow("Sort", SortOrder.entries, s.sort, { it.label }) { vm.setEnum(Keys.SORT, it) }
        ChipRow("Date format", DateStyle.entries, s.dateStyle, { it.label }) { vm.setEnum(Keys.DATE_STYLE, it) }
        SwitchRow("Show filenames", s.showFilenames) { vm.set(Keys.SHOW_FILENAMES, it) }
        SwitchRow("Show file sizes", s.showFileSize) { vm.set(Keys.SHOW_FILESIZE, it) }

        // ---------------- Bottom bar
        Section("Bottom bar")
        SwitchRow("Floating pill style", s.barFloating) { vm.set(Keys.BAR_FLOATING, it) }
        SwitchRow("Auto-hide on scroll", s.barAutoHide) { vm.set(Keys.BAR_AUTOHIDE, it) }
        SwitchRow("Show labels", s.barLabels) { vm.set(Keys.BAR_LABELS, it) }
        SwitchRow("Translucent background", s.barTranslucent) { vm.set(Keys.BAR_TRANSLUCENT, it) }
        SwitchRow("Haptic feedback", s.barHaptics) { vm.set(Keys.BAR_HAPTICS, it) }
        if (s.barHaptics) ChipRow("Haptic intensity", HapticLevel.entries, s.hapticLevel, { it.label }) { vm.setEnum(Keys.HAPTIC_LEVEL, it) }
        ChipRow("Height", listOf(56, 64, 72), s.barHeightDp, { when (it) { 56 -> "Small"; 64 -> "Medium"; else -> "Large" } }) { vm.set(Keys.BAR_HEIGHT, it) }
        SliderRow("Corner radius", s.barCornerDp, 0..32, "dp") { vm.set(Keys.BAR_CORNER, it) }
        ChipRow("Double-tap a tab", DoubleTapAction.entries, s.doubleTap, { it.label }) { vm.setEnum(Keys.DOUBLE_TAP, it) }
        Text("Tabs (min $MIN_VISIBLE_TABS visible)", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(top = 12.dp))
        tabs.forEachIndexed { index, tab ->
            val isSettings = tab == Tab.Settings
            val visible = tab.name !in s.hiddenTabs || isSettings
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Icon(tab.icon, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(tab.label, modifier = Modifier.weight(1f).padding(start = 12.dp), style = MaterialTheme.typography.bodyLarge)
                IconButton(onClick = { vm.moveTab(tab, -1) }, enabled = index > 0) { Icon(Icons.Filled.KeyboardArrowUp, "Move up") }
                IconButton(onClick = { vm.moveTab(tab, +1) }, enabled = index < tabs.lastIndex) { Icon(Icons.Filled.KeyboardArrowDown, "Move down") }
                Switch(visible, { vm.setTabVisible(tab, it) }, enabled = !isSettings && (!visible || visibleCount > MIN_VISIBLE_TABS))
            }
        }

        // ---------------- Viewer
        Section("Viewer")
        ChipRow("Double-tap zoom", listOf(2, 3, 4), s.zoomTarget, { "${it}x" }) { vm.set(Keys.ZOOM_TARGET, it) }
        SwitchRow("Swipe down to dismiss", s.swipeDismiss) { vm.set(Keys.SWIPE_DISMISS, it) }
        SwitchRow("Rotate with two fingers", s.gestureRotation) { vm.set(Keys.GESTURE_ROTATION, it) }
        SwitchRow("Volume buttons change photo", s.volumeNav) { vm.set(Keys.VOLUME_NAV, it) }
        SwitchRow("Keep screen on while viewing", s.keepScreenOn) { vm.set(Keys.KEEP_SCREEN_ON, it) }
        SwitchRow("Autoplay videos", s.autoplayVideo) { vm.set(Keys.AUTOPLAY, it) }
        SwitchRow("Loop videos", s.loopVideo) { vm.set(Keys.LOOP, it) }
        ChipRow("Default playback speed", listOf(0.5f, 1f, 1.5f, 2f), s.playbackSpeed, { "${it}x" }) { vm.set(Keys.PLAYBACK_SPEED, it) }
        SliderRow("Slideshow interval", s.slideshowSec, 1..30, "s") { vm.set(Keys.SLIDESHOW_SEC, it) }
        ChipRow("Slideshow transition", SlideTransition.entries, s.slideshowTransition, { it.label }) { vm.setEnum(Keys.SLIDESHOW_TRANSITION, it) }
        Text("Actions shown in the viewer", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(top = 12.dp))
        ViewerActions.all.forEach { a -> SwitchRow(a.label, a.id !in s.hiddenActions) { vm.toggleAction(a.id, it) } }

        // ---------------- Privacy
        Section("Privacy")
        SwitchRow("Biometric vault unlock", s.biometric, enabled = Biometrics.available(ctx)) { vm.set(Keys.BIOMETRIC, it) }
        SwitchRow("Lock vault when app goes to background", s.panicHide) { vm.set(Keys.PANIC_HIDE, it) }
        ActionRow("Change vault PIN", "Needs your current PIN") { dlg = Dlg.PIN }
        ActionRow("Decoy PIN", if (hasDecoy) "Set — opens an empty vault. Tap to replace." else "Opens an empty vault instead of your real one") { dlg = Dlg.DECOY }
        if (hasDecoy) ActionRow("Remove decoy PIN", null) { vm.clearDecoy() }
        ActionRow("Hidden folder patterns", if (s.hiddenPatternList.isEmpty()) "None" else "${s.hiddenPatternList.size} pattern(s)") { dlg = Dlg.HIDDEN }
        ActionRow("Excluded file extensions", s.excludedExtList.joinToString(", ").ifEmpty { "None" }) { dlg = Dlg.EXT }

        // ---------------- Search
        Section("Search")
        SwitchRow("Image tagging (on-device)", s.mlTagging) { vm.setMl(Keys.ML_TAGGING, it) }
        SwitchRow("Text in photos / OCR (on-device)", s.ocr) { vm.setMl(Keys.OCR, it) }
        SwitchRow("Detect faces for the \"people\" tag (on-device)", s.faces) { vm.setMl(Keys.FACES, it) }
        ActionRow("Index library now", "Also reads places and finds duplicates") { Workers.startScan(ctx); toast("Indexing started") }
        ActionRow("Clear ML cache", "Removes tags, OCR text and face counts") { vm.clearMlCache(); toast("Cleared") }

        // ---------------- Storage
        Section("Storage")
        SliderRow("Trash retention", s.trashRetentionDays, 1..30, " days") { vm.set(Keys.TRASH_DAYS, it) }
        Text("Android purges trashed items after 30 days. This setting powers “Delete older than N days” in Trash, which asks for your confirmation.",
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        ActionRow("Trash", null) { onNavigate(Routes.list("trash")) }
        ActionRow("Storage analyzer", "Space used per folder") { onNavigate(Routes.STORAGE) }
        ActionRow("Large file finder", null) { onNavigate(Routes.list("large")) }
        ActionRow("Duplicate finder", null) { onNavigate(Routes.DUPLICATES) }
        ActionRow("Map", "Photos with a location") { onNavigate(Routes.MAP) }
        ActionRow("Screenshots", null) { onNavigate(Routes.list("screenshots")) }
        ActionRow("Downloads", null) { onNavigate(Routes.list("downloads")) }

        // ---------------- Data
        Section("Data")
        ActionRow("Back up settings to JSON", "Vault PIN and keys are never included") { backupOut.launch("md-gallery-settings.json") }
        ActionRow("Restore settings", null) { restoreIn.launch(arrayOf("application/json", "text/plain", "*/*")) }
        ActionRow("Export vault index", "File names and sizes only, no photos") { vaultOut.launch("md-gallery-vault-index.json") }
        ActionRow("Reset all settings", "Keeps your vault PIN") { dlg = Dlg.RESET }

        // ---------------- About
        Section("About")
        val version = remember { runCatching { ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName }.getOrNull() ?: "?" }
        ActionRow("Version", version) {}
        ActionRow("GitHub repository", REPO_URL) { runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(REPO_URL))) } }
        ActionRow("Open-source licenses", null) { dlg = Dlg.LICENSES }
        SwitchRow("Show wallpapers feed", s.showDiscover) { vm.set(Keys.SHOW_DISCOVER, it) }
        if (s.showDiscover) ActionRow("Unsplash access key", if (s.unsplashKey.isBlank()) "Not set" else "Set") { dlg = Dlg.KEY }
    }

    when (dlg) {
        Dlg.HIDDEN -> TextInputDialog("Hidden folder patterns", s.hiddenFolderPatterns, "One pattern per line, e.g. WhatsApp*", false, "Save",
            { vm.set(Keys.HIDDEN_FOLDERS, it); dlg = null }, { dlg = null })
        Dlg.EXT -> TextInputDialog("Excluded extensions", s.excludedExtensions, "e.g. gif, webp", true, "Save",
            { vm.set(Keys.EXCLUDED_EXT, it); dlg = null }, { dlg = null })
        Dlg.KEY -> TextInputDialog("Unsplash access key", s.unsplashKey, "Access key", true, "Save",
            { vm.set(Keys.UNSPLASH_KEY, it); dlg = null }, { dlg = null })
        Dlg.PIN -> PinDialog("Change PIN", listOf("Current PIN", "New PIN"), onDismiss = { dlg = null }) { v ->
            scope.launch {
                if (!vm.hasPin()) toast("Create a PIN from the Vault tab first")
                else toast(if (v[1].length >= 4 && vm.changePin(v[0], v[1])) "PIN changed" else "Wrong current PIN or new PIN too short")
            }
            dlg = null
        }
        Dlg.DECOY -> PinDialog("Decoy PIN", listOf("Decoy PIN"), onDismiss = { dlg = null }) { v ->
            scope.launch { toast(if (v[0].length >= 4 && vm.setDecoy(v[0])) "Decoy PIN set" else "Use at least 4 digits, different from your real PIN") }
            dlg = null
        }
        Dlg.RESET -> ConfirmDialog("Reset all settings?", "Appearance, bar, viewer and privacy preferences go back to defaults.", "Reset",
            { vm.resetAll(); dlg = null }, { dlg = null })
        Dlg.LICENSES -> AlertDialog(
            onDismissRequest = { dlg = null }, title = { Text("Open-source licenses") },
            text = {
                Text("Jetpack Compose, Material 3, Navigation, Paging, Room, DataStore, WorkManager, Glance, Media3, Biometric, ExifInterface (Apache 2.0)\n\n" +
                    "Coil (Apache 2.0)\nHilt / Dagger (Apache 2.0)\nML Kit (Google APIs Terms)\nosmdroid (Apache 2.0) · map data © OpenStreetMap contributors (ODbL)")
            },
            confirmButton = { TextButton(onClick = { dlg = null }) { Text("Close") } },
        )
        null -> Unit
    }
}

@Composable
private fun PinDialog(title: String, labels: List<String>, onDismiss: () -> Unit, onConfirm: (List<String>) -> Unit) {
    var values by remember { mutableStateOf(List(labels.size) { "" }) }
    AlertDialog(
        onDismissRequest = onDismiss, title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                labels.forEachIndexed { i, l ->
                    OutlinedTextField(values[i], { v -> values = values.toMutableList().also { it[i] = v.filter(Char::isDigit).take(12) } },
                        label = { Text(l) }, singleLine = true, visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword))
                }
            }
        },
        confirmButton = { TextButton(onClick = { onConfirm(values) }, enabled = values.all { it.length >= 4 }) { Text("Save") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun Section(title: String) {
    Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 24.dp, bottom = 8.dp))
}

@Composable
private fun SwitchRow(label: String, checked: Boolean, enabled: Boolean = true, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f).padding(end = 12.dp))
        Switch(checked, onChange, enabled = enabled)
    }
}

@Composable
private fun ActionRow(label: String, sub: String?, onClick: () -> Unit) {
    Column(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 10.dp)) {
        Text(label, style = MaterialTheme.typography.bodyLarge)
        if (sub != null) Text(sub, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun <T> ChipRow(label: String, options: List<T>, selected: T, text: (T) -> String, onSelect: (T) -> Unit) {
    Column(Modifier.padding(vertical = 4.dp)) {
        Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(top = 4.dp))
        Row(Modifier.horizontalScroll(rememberScrollState()).padding(vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            options.forEach { o -> FilterChip(o == selected, { onSelect(o) }, label = { Text(text(o)) }) }
        }
    }
}

@Composable
private fun SliderRow(label: String, value: Int, range: IntRange, unit: String = "", onChange: (Int) -> Unit) {
    var local by remember(value) { mutableFloatStateOf(value.toFloat()) }
    Column(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Row {
            Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
            Text("${local.roundToInt()}$unit", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Slider(
            value = local,
            onValueChange = { local = it; val r = it.roundToInt(); if (r != value) onChange(r) },
            valueRange = range.first.toFloat()..range.last.toFloat(),
            steps = (range.last - range.first - 1).coerceAtLeast(0),
        )
    }
}
