package com.md.gallery

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.view.KeyEvent
import android.view.WindowManager
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.md.gallery.data.settings.SettingsRepository
import com.md.gallery.data.vault.VaultSession
import com.md.gallery.data.vault.VaultState
import com.md.gallery.ui.MainScreen
import com.md.gallery.ui.theme.MDGalleryTheme
import com.md.gallery.util.KeyEvents
import com.md.gallery.util.Launch
import com.md.gallery.util.Shortcuts
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

// FragmentActivity (a ComponentActivity subclass) is required by BiometricPrompt.
@AndroidEntryPoint
class MainActivity : FragmentActivity() {
    @Inject lateinit var vaultSession: VaultSession
    @Inject lateinit var settings: SettingsRepository

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        handleIntent(intent)
        // Hide the vault from screenshots / recents while it is unlocked.
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                vaultSession.state.collect {
                    if (it != VaultState.LOCKED) window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
                    else window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                }
            }
        }
        setContent { MDGalleryTheme { MainScreen() } }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        Shortcuts.routeFor(intent?.action)?.let { Launch.route.value = it }
    }

    override fun onStop() {
        super.onStop()
        lifecycleScope.launch { if (settings.settings.first().panicHide) vaultSession.lock() }
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        if (keyCode == KeyEvent.KEYCODE_VOLUME_UP || keyCode == KeyEvent.KEYCODE_VOLUME_DOWN) {
            if (KeyEvents.onVolume?.invoke(keyCode == KeyEvent.KEYCODE_VOLUME_UP) == true) return true
        }
        return super.onKeyDown(keyCode, event)
    }
}
