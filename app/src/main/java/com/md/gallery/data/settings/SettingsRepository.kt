package com.md.gallery.data.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.md.gallery.data.media.SortOrder
import com.md.gallery.ui.navigation.Tab
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "md_settings")

object Keys {
    val VIEW_MODE = stringPreferencesKey("view_mode")
    val GRID_COLUMNS = intPreferencesKey("grid_columns")
    val GRID_SPACING = intPreferencesKey("grid_spacing")
    val THUMB_CORNER = intPreferencesKey("thumb_corner")
    val ASPECT = stringPreferencesKey("aspect")
    val SHOW_FILENAMES = booleanPreferencesKey("show_filenames")
    val SHOW_FILESIZE = booleanPreferencesKey("show_filesize")
    val DATE_STYLE = stringPreferencesKey("date_style")
    val SORT = stringPreferencesKey("sort")

    val BAR_FLOATING = booleanPreferencesKey("bar_floating")
    val BAR_AUTOHIDE = booleanPreferencesKey("bar_autohide")
    val BAR_LABELS = booleanPreferencesKey("bar_labels")
    val BAR_HAPTICS = booleanPreferencesKey("bar_haptics")
    val HAPTIC_LEVEL = stringPreferencesKey("haptic_level")
    val BAR_TRANSLUCENT = booleanPreferencesKey("bar_translucent")
    val BAR_HEIGHT = intPreferencesKey("bar_height")
    val BAR_CORNER = intPreferencesKey("bar_corner")
    val DOUBLE_TAP = stringPreferencesKey("double_tap")
    val TAB_ORDER = stringPreferencesKey("tab_order")
    val HIDDEN_TABS = stringSetPreferencesKey("hidden_tabs")

    val ZOOM_TARGET = intPreferencesKey("zoom_target")
    val SWIPE_DISMISS = booleanPreferencesKey("swipe_dismiss")
    val GESTURE_ROTATION = booleanPreferencesKey("gesture_rotation")
    val VOLUME_NAV = booleanPreferencesKey("volume_nav")
    val KEEP_SCREEN_ON = booleanPreferencesKey("keep_screen_on")
    val AUTOPLAY = booleanPreferencesKey("autoplay")
    val LOOP = booleanPreferencesKey("loop")
    val PLAYBACK_SPEED = floatPreferencesKey("playback_speed")
    val SLIDESHOW_SEC = intPreferencesKey("slideshow_sec")
    val SLIDESHOW_TRANSITION = stringPreferencesKey("slideshow_transition")
    val HIDDEN_ACTIONS = stringSetPreferencesKey("hidden_actions")

    val BIOMETRIC = booleanPreferencesKey("biometric")
    val PANIC_HIDE = booleanPreferencesKey("panic_hide")
    val HIDDEN_FOLDERS = stringPreferencesKey("hidden_folders")
    val EXCLUDED_EXT = stringPreferencesKey("excluded_ext")

    val ML_TAGGING = booleanPreferencesKey("ml_tagging")
    val OCR = booleanPreferencesKey("ocr")
    val FACES = booleanPreferencesKey("faces")

    val TRASH_DAYS = intPreferencesKey("trash_days")
    val SHOW_DISCOVER = booleanPreferencesKey("show_discover")
    val UNSPLASH_KEY = stringPreferencesKey("unsplash_key")

    // Secrets: never included in backups.
    val VAULT_SALT = stringPreferencesKey("vault_salt")
    val VAULT_HASH = stringPreferencesKey("vault_hash")
    val DECOY_HASH = stringPreferencesKey("decoy_hash")
    val SECRET_NAMES = setOf("vault_salt", "vault_hash", "decoy_hash", "unsplash_key")
}

private inline fun <reified E : Enum<E>> Preferences.enumOf(k: Preferences.Key<String>, d: E): E =
    this[k]?.let { n -> enumValues<E>().firstOrNull { it.name == n } } ?: d

@Singleton
class SettingsRepository @Inject constructor(@ApplicationContext context: Context) {
    private val store = context.dataStore

    val prefs: Flow<Preferences> = store.data.catch { if (it is IOException) emit(emptyPreferences()) else throw it }

    val settings: Flow<UiSettings> = prefs.map { p ->
        val d = UiSettings()
        UiSettings(
            viewMode = p.enumOf(Keys.VIEW_MODE, d.viewMode),
            gridColumns = (p[Keys.GRID_COLUMNS] ?: d.gridColumns).coerceIn(2, 6),
            gridSpacingDp = (p[Keys.GRID_SPACING] ?: d.gridSpacingDp).coerceIn(0, 12),
            thumbCornerDp = (p[Keys.THUMB_CORNER] ?: d.thumbCornerDp).coerceIn(0, 24),
            aspect = p.enumOf(Keys.ASPECT, d.aspect),
            showFilenames = p[Keys.SHOW_FILENAMES] ?: d.showFilenames,
            showFileSize = p[Keys.SHOW_FILESIZE] ?: d.showFileSize,
            dateStyle = p.enumOf(Keys.DATE_STYLE, d.dateStyle),
            sort = p.enumOf(Keys.SORT, d.sort),
            barFloating = p[Keys.BAR_FLOATING] ?: d.barFloating,
            barAutoHide = p[Keys.BAR_AUTOHIDE] ?: d.barAutoHide,
            barLabels = p[Keys.BAR_LABELS] ?: d.barLabels,
            barHaptics = p[Keys.BAR_HAPTICS] ?: d.barHaptics,
            hapticLevel = p.enumOf(Keys.HAPTIC_LEVEL, d.hapticLevel),
            barTranslucent = p[Keys.BAR_TRANSLUCENT] ?: d.barTranslucent,
            barHeightDp = (p[Keys.BAR_HEIGHT] ?: d.barHeightDp).coerceIn(56, 72),
            barCornerDp = (p[Keys.BAR_CORNER] ?: d.barCornerDp).coerceIn(0, 32),
            doubleTap = p.enumOf(Keys.DOUBLE_TAP, d.doubleTap),
            tabOrder = p[Keys.TAB_ORDER]?.split(",")?.filter { it.isNotBlank() } ?: d.tabOrder,
            hiddenTabs = p[Keys.HIDDEN_TABS] ?: d.hiddenTabs,
            zoomTarget = (p[Keys.ZOOM_TARGET] ?: d.zoomTarget).coerceIn(2, 4),
            swipeDismiss = p[Keys.SWIPE_DISMISS] ?: d.swipeDismiss,
            gestureRotation = p[Keys.GESTURE_ROTATION] ?: d.gestureRotation,
            volumeNav = p[Keys.VOLUME_NAV] ?: d.volumeNav,
            keepScreenOn = p[Keys.KEEP_SCREEN_ON] ?: d.keepScreenOn,
            autoplayVideo = p[Keys.AUTOPLAY] ?: d.autoplayVideo,
            loopVideo = p[Keys.LOOP] ?: d.loopVideo,
            playbackSpeed = (p[Keys.PLAYBACK_SPEED] ?: d.playbackSpeed).coerceIn(0.5f, 2f),
            slideshowSec = (p[Keys.SLIDESHOW_SEC] ?: d.slideshowSec).coerceIn(1, 30),
            slideshowTransition = p.enumOf(Keys.SLIDESHOW_TRANSITION, d.slideshowTransition),
            hiddenActions = p[Keys.HIDDEN_ACTIONS] ?: d.hiddenActions,
            biometric = p[Keys.BIOMETRIC] ?: d.biometric,
            panicHide = p[Keys.PANIC_HIDE] ?: d.panicHide,
            hiddenFolderPatterns = p[Keys.HIDDEN_FOLDERS] ?: d.hiddenFolderPatterns,
            excludedExtensions = p[Keys.EXCLUDED_EXT] ?: d.excludedExtensions,
            mlTagging = p[Keys.ML_TAGGING] ?: d.mlTagging,
            ocr = p[Keys.OCR] ?: d.ocr,
            faces = p[Keys.FACES] ?: d.faces,
            trashRetentionDays = (p[Keys.TRASH_DAYS] ?: d.trashRetentionDays).coerceIn(1, 30),
            showDiscover = p[Keys.SHOW_DISCOVER] ?: d.showDiscover,
            unsplashKey = p[Keys.UNSPLASH_KEY] ?: d.unsplashKey,
        )
    }

    suspend fun <T> set(key: Preferences.Key<T>, value: T) { store.edit { it[key] = value } }
    suspend fun setEnum(key: Preferences.Key<String>, value: Enum<*>) { store.edit { it[key] = value.name } }
    suspend fun remove(key: Preferences.Key<*>) { store.edit { it.remove(key) } }
    suspend fun setTabLayout(order: List<Tab>, hidden: Set<Tab>) {
        store.edit {
            it[Keys.TAB_ORDER] = order.joinToString(",") { t -> t.name }
            it[Keys.HIDDEN_TABS] = hidden.map { t -> t.name }.toSet()
        }
    }

    /** Resets everything except vault secrets. */
    suspend fun resetAll() {
        store.edit { p ->
            p.asMap().keys.filter { it.name !in setOf("vault_salt", "vault_hash", "decoy_hash") }.forEach { p.remove(it) }
        }
    }

    suspend fun exportJson(): String {
        val out = JSONObject()
        store.data.first().asMap().forEach { (k, v) ->
            if (k.name in Keys.SECRET_NAMES) return@forEach
            val t = when (v) {
                is Boolean -> "b"; is Int -> "i"; is Long -> "l"; is Float -> "f"; is Set<*> -> "ss"; else -> "s"
            }
            val value: Any = if (v is Set<*>) JSONArray(v.toList()) else v
            out.put(k.name, JSONObject().put("t", t).put("v", value))
        }
        return JSONObject().put("app", "md-gallery").put("version", 1).put("prefs", out).toString(2)
    }

    suspend fun importJson(text: String): Boolean = runCatching {
        val prefs = JSONObject(text).getJSONObject("prefs")
        store.edit { e ->
            prefs.keys().forEach { name ->
                if (name in Keys.SECRET_NAMES) return@forEach
                val o = prefs.getJSONObject(name)
                when (o.getString("t")) {
                    "b" -> e[booleanPreferencesKey(name)] = o.getBoolean("v")
                    "i" -> e[intPreferencesKey(name)] = o.getInt("v")
                    "l" -> e[longPreferencesKey(name)] = o.getLong("v")
                    "f" -> e[floatPreferencesKey(name)] = o.getDouble("v").toFloat()
                    "ss" -> {
                        val a = o.getJSONArray("v")
                        e[stringSetPreferencesKey(name)] = (0 until a.length()).map { a.getString(it) }.toSet()
                    }
                    else -> e[stringPreferencesKey(name)] = o.getString("v")
                }
            }
        }
    }.isSuccess
}
