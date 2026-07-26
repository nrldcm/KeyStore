package com.keystore.app.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.Composable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.keystore.app.BuildConfig
import com.keystore.app.data.AppSettings
import com.keystore.app.security.SecurityGate
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.keystore.app.ui.lock.LockScreen
import com.keystore.app.ui.setup.SetupScreen
import com.keystore.app.ui.vault.EntryDetailScreen
import com.keystore.app.ui.vault.EntryEditScreen
import com.keystore.app.ui.vault.VaultListScreen
import com.keystore.app.ui.transfer.ExportScreen
import com.keystore.app.ui.transfer.ImportScreen
import com.keystore.app.ui.settings.AboutScreen
import com.keystore.app.ui.settings.SettingsScreen

/**
 * Top-level gate. The vault is only reachable through Setup (first run) then a
 * successful unlock; whenever [VaultManager.unlocked] flips to false (auto-lock,
 * manual lock) the whole authenticated graph is torn down.
 */
@Composable
fun RootScreen() {
    val graph = rememberGraph()
    val manager = graph.vaultManager

    val initialized by manager.initialized.collectAsState()
    val unlocked by manager.unlocked.collectAsState()

    // ---- Device security gate --------------------------------------------
    // Refuse to open the vault while Developer Options / USB debugging / root /
    // a debugger are present. Enforced in release builds only so the debug
    // build stays developable. Re-checks whenever the app returns to the fore.
    val context = LocalContext.current
    val settings by graph.settings.flow.collectAsState(initial = AppSettings.Settings())
    var gateStatus by remember { mutableStateOf(SecurityGate.check(context)) }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) gateStatus = SecurityGate.check(context)
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val gateEnforced = settings.blockOnInsecureDevice && !BuildConfig.DEBUG
    if (gateEnforced && gateStatus.isCompromised) {
        LaunchedEffect(gateStatus) { manager.lock() } // drop the key if it was open
        SecurityBlockScreen(status = gateStatus, onRecheck = { gateStatus = SecurityGate.check(context) })
        return
    }

    // The first-run wizard owns the screen until it signals completion — even
    // though setup() unlocks the vault mid-flow (so Restore/Backup steps can run
    // against a live vault), we must not swap to the vault list until onComplete.
    var inWizard by remember { mutableStateOf(!manager.isInitialized()) }
    LaunchedEffect(initialized) { if (!initialized) inWizard = true } // re-enter after a wipe

    if (inWizard) {
        SetupScreen(onComplete = { inWizard = false })
        return
    }

    // Keep the authenticated navigation composed at all times and draw the lock
    // screen as an OPAQUE overlay when locked. That way an in-progress entry (or
    // any screen you were on) is preserved across an auto-lock — switching apps
    // and coming back doesn't wipe your work. The DEK is still dropped on lock, so
    // no decrypted vault data is retained, and the overlay + FLAG_SECURE keep the
    // covered content from being seen.
    Box(Modifier.fillMaxSize()) {
        AuthenticatedNav()
        if (!unlocked) {
            Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                LockScreen()
            }
        }
    }
}

@Composable
private fun AuthenticatedNav() {
    val navController = rememberNavController()

    NavHost(navController = navController, startDestination = "list") {
        composable("list") {
            VaultListScreen(
                onOpenEntry = { id -> navController.navigate("detail/$id") },
                onEditEntry = { id -> navController.navigate("edit/$id") },
                onAddEntry = { navController.navigate("edit/new") },
                onOpenSettings = { navController.navigate("settings") },
            )
        }
        composable("detail/{id}") { backStack ->
            EntryDetailScreen(
                entryId = backStack.arguments?.getString("id").orEmpty(),
                onBack = { navController.popBackStack() },
                onEdit = { id -> navController.navigate("edit/$id") },
            )
        }
        composable("edit/{id}") { backStack ->
            EntryEditScreen(
                entryId = backStack.arguments?.getString("id").orEmpty(),
                onDone = { navController.popBackStack() },
            )
        }
        composable("settings") {
            SettingsScreen(
                onBack = { navController.popBackStack() },
                onExport = { navController.navigate("export") },
                onImport = { navController.navigate("import") },
                onAbout = { navController.navigate("about") },
            )
        }
        composable("about") {
            AboutScreen(onBack = { navController.popBackStack() })
        }
        composable("export") {
            ExportScreen(onBack = { navController.popBackStack() })
        }
        composable("import") {
            ImportScreen(onBack = { navController.popBackStack() })
        }
    }
}
