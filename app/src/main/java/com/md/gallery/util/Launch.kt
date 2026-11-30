package com.md.gallery.util

import android.content.Context
import android.content.Intent
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import com.md.gallery.MainActivity
import com.md.gallery.R
import kotlinx.coroutines.flow.MutableStateFlow

/** Route requested by an app shortcut / intent; consumed by MainScreen. */
object Launch { val route = MutableStateFlow<String?>(null) }

/** Hardware volume key hook used by the viewer. Return true to consume. */
object KeyEvents { @Volatile var onVolume: ((up: Boolean) -> Boolean)? = null }

object Shortcuts {
    const val VAULT = "com.md.gallery.OPEN_VAULT"
    const val SCREENSHOTS = "com.md.gallery.OPEN_SCREENSHOTS"
    const val FAVORITES = "com.md.gallery.OPEN_FAVORITES"
    const val SEARCH = "com.md.gallery.OPEN_SEARCH"

    fun routeFor(action: String?): String? = when (action) {
        VAULT -> "vault"
        SCREENSHOTS -> "list/screenshots?pick=false"
        FAVORITES -> "list/favorites?pick=false"
        SEARCH -> "search"
        else -> null
    }

    fun publish(ctx: Context) {
        runCatching {
            val intent = Intent(ctx, MainActivity::class.java).setAction(SEARCH)
            val sc = ShortcutInfoCompat.Builder(ctx, "dyn_search")
                .setShortLabel(ctx.getString(R.string.sc_search))
                .setIcon(IconCompat.createWithResource(ctx, R.mipmap.ic_launcher))
                .setIntent(intent).build()
            ShortcutManagerCompat.setDynamicShortcuts(ctx, listOf(sc))
        }
    }
}
