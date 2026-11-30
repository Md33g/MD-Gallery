package com.md.gallery.data.vault

import android.content.Context
import android.util.Base64
import androidx.datastore.preferences.core.Preferences
import com.md.gallery.data.db.VaultDao
import com.md.gallery.data.db.VaultItem
import com.md.gallery.data.media.MediaItem
import com.md.gallery.data.media.MediaRepository
import com.md.gallery.data.settings.Keys
import com.md.gallery.data.settings.SettingsRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.UUID
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec
import javax.inject.Inject
import javax.inject.Singleton

enum class VaultState { LOCKED, REAL, DECOY }
enum class PinResult { OK, DECOY, BAD }

@Singleton
class VaultSession @Inject constructor() {
    val state = MutableStateFlow(VaultState.LOCKED)
    fun lock() { state.value = VaultState.LOCKED }
}

@Singleton
class VaultRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val dao: VaultDao,
    private val settings: SettingsRepository,
    private val media: MediaRepository,
    val session: VaultSession,
) {
    val dir: File = File(context.filesDir, "vault").apply { mkdirs() }

    fun file(item: VaultItem) = File(dir, item.fileName)

    suspend fun hasPin(): Boolean = settings.prefs.first()[Keys.VAULT_HASH] != null
    suspend fun hasDecoy(): Boolean = settings.prefs.first()[Keys.DECOY_HASH] != null

    private fun pbkdf2(pin: String, salt: ByteArray): ByteArray =
        SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
            .generateSecret(PBEKeySpec(pin.toCharArray(), salt, 120_000, 256)).encoded

    private suspend fun salt(p: Preferences): ByteArray {
        p[Keys.VAULT_SALT]?.let { return Base64.decode(it, Base64.NO_WRAP) }
        val s = ByteArray(16).also { SecureRandom().nextBytes(it) }
        settings.set(Keys.VAULT_SALT, Base64.encodeToString(s, Base64.NO_WRAP))
        return s
    }

    suspend fun setPin(pin: String) = withContext(Dispatchers.Default) {
        val s = salt(settings.prefs.first())
        settings.set(Keys.VAULT_HASH, Base64.encodeToString(pbkdf2(pin, s), Base64.NO_WRAP))
    }

    /** Returns false if the decoy would equal the real PIN. */
    suspend fun setDecoy(pin: String): Boolean = withContext(Dispatchers.Default) {
        val p = settings.prefs.first()
        val s = salt(p)
        val h = Base64.encodeToString(pbkdf2(pin, s), Base64.NO_WRAP)
        if (h == p[Keys.VAULT_HASH]) return@withContext false
        settings.set(Keys.DECOY_HASH, h); true
    }

    suspend fun clearDecoy() = settings.remove(Keys.DECOY_HASH)

    suspend fun verify(pin: String): PinResult = withContext(Dispatchers.Default) {
        val p = settings.prefs.first()
        val realH = p[Keys.VAULT_HASH] ?: return@withContext PinResult.BAD
        val s = salt(p)
        val h = pbkdf2(pin, s)
        fun eq(b64: String?) = b64 != null && MessageDigest.isEqual(h, Base64.decode(b64, Base64.NO_WRAP))
        when {
            eq(realH) -> PinResult.OK
            eq(p[Keys.DECOY_HASH]) -> PinResult.DECOY
            else -> PinResult.BAD
        }
    }

    fun unlock(decoy: Boolean) { session.state.value = if (decoy) VaultState.DECOY else VaultState.REAL }

    /** Copies items into the private vault. Returns the original URIs that were copied successfully. */
    suspend fun add(items: List<MediaItem>): List<android.net.Uri> = withContext(Dispatchers.IO) {
        val ok = ArrayList<android.net.Uri>()
        for (item in items) {
            runCatching {
                val ext = item.name.substringAfterLast('.', "")
                val fn = UUID.randomUUID().toString() + if (ext.isEmpty()) "" else ".$ext"
                val f = File(dir, fn)
                context.contentResolver.openInputStream(item.uri)!!.use { i -> f.outputStream().use { o -> i.copyTo(o) } }
                dao.insert(VaultItem(fileName = fn, displayName = item.name, isVideo = item.isVideo, sizeBytes = f.length(), addedAt = System.currentTimeMillis()))
                ok += item.uri
            }
        }
        ok
    }

    suspend fun restore(items: List<VaultItem>): Int = withContext(Dispatchers.IO) {
        var n = 0
        for (v in items) {
            val f = file(v)
            if (f.exists() && media.importFile(f, v.displayName, v.isVideo, "Restored") != null) {
                f.delete(); dao.delete(listOf(v.id)); n++
            }
        }
        n
    }

    suspend fun delete(items: List<VaultItem>) = withContext(Dispatchers.IO) {
        items.forEach { file(it).delete() }
        dao.delete(items.map { it.id })
    }

    suspend fun indexJson(): String = withContext(Dispatchers.IO) {
        val arr = JSONArray()
        dao.all().forEach {
            arr.put(JSONObject().put("name", it.displayName).put("file", it.fileName)
                .put("video", it.isVideo).put("bytes", it.sizeBytes).put("addedAt", it.addedAt))
        }
        JSONObject().put("app", "md-gallery").put("items", arr).toString(2)
    }
}
