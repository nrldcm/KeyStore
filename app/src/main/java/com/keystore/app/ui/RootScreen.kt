package com.keystore.app.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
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

    AnimatedContent(
        targetState = initialized to unlocked,
        transitionSpec = { fadeIn() togetherWith fadeOut() },
        label = "root",
    ) { (isInit, isUnlocked) ->
        when {
            !isInit -> SetupScreen(onComplete = {})
            !isUnlocked -> LockScreen()
            else -> AuthenticatedNav()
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
            )
        }
        composable("export") {
            ExportScreen(onBack = { navController.popBackStack() })
        }
        composable("import") {
            ImportScreen(onBack = { navController.popBackStack() })
        }
    }
}
