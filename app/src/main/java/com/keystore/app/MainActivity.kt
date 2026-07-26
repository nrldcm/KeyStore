package com.keystore.app

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.fragment.app.FragmentActivity
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.lifecycleScope
import com.keystore.app.data.AppSettings
import com.keystore.app.ui.RootScreen
import com.keystore.app.ui.theme.KeyStoreTheme
import com.keystore.app.ui.theme.resolveDarkTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Single-activity host. Extends [FragmentActivity] because androidx.biometric's
 * BiometricPrompt requires it.
 *
 * Security responsibilities handled here:
 *  - FLAG_SECURE: blocks screenshots and hides app content in the recent-apps
 *    switcher (on by default, user-toggleable).
 *  - Auto-lock: if the app spends longer than the configured timeout in the
 *    background, the vault is locked and the DEK dropped from memory.
 */
class MainActivity : FragmentActivity() {

    private val graph get() = (application as KeyStoreApp).graph
    private var backgroundedAt: Long = 0L

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Secure by default, set synchronously before any frame is drawn — the
        // async settings read below only ever relaxes it if the user opted out.
        window.setFlags(
            WindowManager.LayoutParams.FLAG_SECURE,
            WindowManager.LayoutParams.FLAG_SECURE,
        )
        applyScreenSecurity()

        setContent {
            val settings by graph.settings.flow.collectAsState(initial = AppSettings.Settings())
            KeyStoreTheme(darkTheme = resolveDarkTheme(settings.themeMode)) {
                RootScreen()
            }
        }
    }

    private fun applyScreenSecurity() {
        lifecycleScope.launch {
            val blocked = graph.settings.flow.first().blockScreenshots
            if (blocked) {
                window.setFlags(
                    WindowManager.LayoutParams.FLAG_SECURE,
                    WindowManager.LayoutParams.FLAG_SECURE,
                )
            } else {
                window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // Re-apply in case the setting changed while we were away.
        applyScreenSecurity()

        val manager = graph.vaultManager
        if (backgroundedAt != 0L && manager.unlocked.value) {
            lifecycleScope.launch {
                val timeout = graph.settings.flow.first().autoLockMillis
                if (System.currentTimeMillis() - backgroundedAt >= timeout) {
                    manager.lock()
                }
            }
        }
        backgroundedAt = 0L
    }

    override fun onStop() {
        super.onStop()
        backgroundedAt = System.currentTimeMillis()
    }
}
