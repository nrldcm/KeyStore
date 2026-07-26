@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.keystore.app.ui.settings

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings as AndroidSettings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.documentfile.provider.DocumentFile
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import com.keystore.app.BuildConfig
import com.keystore.app.data.AppSettings
import com.keystore.app.security.BiometricAuth
import com.keystore.app.ui.rememberGraph
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(onBack: () -> Unit, onExport: () -> Unit, onImport: () -> Unit, onAbout: () -> Unit) {
    val graph = rememberGraph()
    val manager = graph.vaultManager
    val context = LocalContext.current
    val activity = context as? FragmentActivity
    val scope = rememberCoroutineScope()
    val settings by graph.settings.flow.collectAsState(initial = AppSettings.Settings())

    val cloudBackup = graph.cloudBackupManager

    var biometricEnabled by remember { mutableStateOf(manager.isBiometricEnabled()) }
    var showChangeSecret by remember { mutableStateOf(false) }
    var showAutoLock by remember { mutableStateOf(false) }
    var confirmWipe by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var showMasterPw by remember { mutableStateOf(false) }
    var masterPwSet by remember { mutableStateOf(cloudBackup.hasMasterPassword) }
    var showCrashConfig by remember { mutableStateOf(false) }
    var showTheme by remember { mutableStateOf(false) }

    val biometricPossible = activity != null && BiometricAuth.isAvailable(activity)

    var cameraGranted by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        )
    }
    val cameraPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted -> cameraGranted = granted }

    fun openAppDetails() {
        runCatching {
            context.startActivity(
                Intent(AndroidSettings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }
    }

    val folderName = remember(settings.backupFolderUri) {
        settings.backupFolderUri?.let { uri ->
            runCatching { DocumentFile.fromTreeUri(context, Uri.parse(uri))?.name }.getOrNull()
        }
    }

    val folderPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
                )
            }
            scope.launch { graph.settings.setBackupFolderUri(uri.toString()) }
        }
    }

    fun forceBackupNow() {
        val vault = manager.vault.value ?: return
        scope.launch {
            message = when (val r = cloudBackup.forceBackup(vault)) {
                is com.keystore.app.data.CloudBackupManager.BackupResult.Success -> "Backed up as ${r.fileName}"
                com.keystore.app.data.CloudBackupManager.BackupResult.NoFolder -> "Choose a backup folder first"
                com.keystore.app.data.CloudBackupManager.BackupResult.NoMasterPassword -> "Set a master backup password first"
                is com.keystore.app.data.CloudBackupManager.BackupResult.Error -> "Backup failed: ${r.message}"
            }
        }
    }

    fun downloadCommonLogos() {
        scope.launch {
            Toast.makeText(context, "Downloading logos…", Toast.LENGTH_SHORT).show()
            var count = 0
            com.keystore.app.logo.BrandCatalog.brands.forEach { b ->
                if (graph.logoRepository.logo(b.domain, allowNetwork = true) != null) count++
            }
            message = "Downloaded $count service logos for offline use"
        }
    }

    fun toggleBiometric(enable: Boolean) {
        if (!enable) {
            manager.disableBiometric()
            biometricEnabled = false
            return
        }
        if (activity == null) return
        val cipher = try { manager.biometricEnableCipher() } catch (e: Exception) { message = "Biometric hardware unavailable"; return }
        BiometricAuth.authenticate(
            activity = activity,
            cipher = cipher,
            title = "Enable biometric unlock",
            subtitle = "Confirm to link biometrics to this vault",
            onSuccess = {
                try { manager.completeBiometricEnable(it); biometricEnabled = true }
                catch (e: Exception) { manager.disableBiometric(); message = "Could not enable biometrics" }
            },
            onError = { message = it },
            onCancel = { },
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Settings") },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.Filled.ArrowBack, contentDescription = "Back") }
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
        ) {
            SectionHeader("Security")
            SwitchRow(
                title = "Biometric unlock",
                subtitle = if (biometricPossible) "Fingerprint or face" else "No enrolled biometrics on this device",
                checked = biometricEnabled,
                enabled = biometricPossible,
                onCheckedChange = { toggleBiometric(it) },
            )
            ClickableRow(
                title = "Change PIN / password",
                subtitle = "Update the code that unlocks your vault",
                onClick = { showChangeSecret = true },
            )
            ClickableRow(
                title = "Auto-lock",
                subtitle = autoLockLabel(settings.autoLockMillis),
                onClick = { showAutoLock = true },
            )
            SwitchRow(
                title = "Block screenshots",
                subtitle = "Hide contents in screenshots & recent apps",
                checked = settings.blockScreenshots,
                onCheckedChange = { v -> scope.launch { graph.settings.setBlockScreenshots(v) } },
            )
            SwitchRow(
                title = "Block on insecure device",
                subtitle = "Refuse to unlock if Developer Options, USB debugging, root, or a debugger are detected",
                checked = settings.blockOnInsecureDevice,
                onCheckedChange = { v -> scope.launch { graph.settings.setBlockOnInsecureDevice(v) } },
            )
            ClickableRow(
                title = "Clipboard auto-clear",
                subtitle = "${settings.clipboardClearSeconds}s after copying a secret",
                onClick = {
                    scope.launch {
                        val next = when (settings.clipboardClearSeconds) {
                            15 -> 30; 30 -> 60; 60 -> 0; else -> 15
                        }
                        graph.settings.setClipboardClearSeconds(next)
                    }
                },
            )
            SwitchRow(
                title = "Wipe after too many failures",
                subtitle = "Erase the vault after ${settings.maxFailures} wrong attempts",
                checked = settings.wipeOnMaxFailures,
                onCheckedChange = { v -> scope.launch { graph.settings.setWipeOnMaxFailures(v) } },
            )

            Spacer(Modifier.height(20.dp))
            SectionHeader("2FA logos")
            SwitchRow(
                title = "Download logos online",
                subtitle = "Fetch service logos when not available offline",
                checked = settings.fetchLogosOnline,
                onCheckedChange = { v -> scope.launch { graph.settings.setFetchLogosOnline(v) } },
            )
            if (settings.fetchLogosOnline) {
                ClickableRow(
                    title = "Download common logos now",
                    subtitle = "Cache popular service logos for offline use",
                    onClick = { downloadCommonLogos() },
                )
            }

            Spacer(Modifier.height(20.dp))
            SectionHeader("Backup & restore")
            ClickableRow(
                title = "Master backup password",
                subtitle = if (masterPwSet) "Set — tap to change" else "Not set — required for backups",
                onClick = { showMasterPw = true },
            )
            ClickableRow(
                title = "Backup folder (Drive, Dropbox, local…)",
                subtitle = folderName?.let { "Saving to: $it" } ?: "Not set — choose where backups go",
                onClick = { runCatching { folderPicker.launch(null) } },
            )
            SwitchRow(
                title = "Auto-backup to folder",
                subtitle = "Encrypt & save after every change",
                checked = settings.autoCloudBackup,
                enabled = masterPwSet && settings.backupFolderUri != null,
                onCheckedChange = { v -> scope.launch { graph.settings.setAutoCloudBackup(v) } },
            )
            ClickableRow(
                title = "Force backup now",
                subtitle = "Write an encrypted backup immediately",
                onClick = { forceBackupNow() },
            )
            ClickableRow(
                title = "Export encrypted vault",
                subtitle = "Create a secure file you can save anywhere",
                onClick = onExport,
            )
            ClickableRow(
                title = "Import / restore",
                subtitle = "Restore from an exported or backup file",
                onClick = onImport,
            )

            Spacer(Modifier.height(20.dp))
            SectionHeader("On-device backup")
            SwitchRow(
                title = "Local encrypted backup",
                subtitle = "Keep an encrypted, chunked copy only this app can read",
                checked = settings.autoBackupEnabled,
                onCheckedChange = { v ->
                    scope.launch { graph.settings.setAutoBackupEnabled(v) }
                    manager.setAutoBackup(v)
                },
            )
            if (manager.hasAutoBackup()) {
                ClickableRow(
                    title = "Restore from local backup",
                    subtitle = "Recover entries from the on-device encrypted copy",
                    onClick = {
                        val ok = manager.restoreFromAutoBackup()
                        message = if (ok) "Restored from local backup" else "No local backup to restore"
                    },
                )
            }

            Spacer(Modifier.height(20.dp))
            SectionHeader("Permissions")
            ClickableRow(
                title = "Camera",
                subtitle = if (cameraGranted) "Granted — used only to scan 2FA QR codes"
                else "Not granted — tap to allow (only for scanning QR codes)",
                onClick = { if (cameraGranted) openAppDetails() else cameraPermLauncher.launch(Manifest.permission.CAMERA) },
            )
            Text(
                "KeyStore uses no storage, location, contacts, phone, or Wi-Fi permissions. Backups go through the system file picker, so no storage access is needed.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 8.dp),
            )

            Spacer(Modifier.height(20.dp))
            SectionHeader("Diagnostics")
            SwitchRow(
                title = "Send crash reports",
                subtitle = "Stack trace only — no vault data — to your Telegram bot",
                checked = settings.crashReportsEnabled,
                onCheckedChange = { v -> scope.launch { graph.settings.setCrashReportsEnabled(v) } },
            )
            ClickableRow(
                title = "Telegram bot settings",
                subtitle = if (settings.telegramBotToken.isNotBlank()) "Configured" else "Not set — tap to add bot token & chat id",
                onClick = { showCrashConfig = true },
            )

            Spacer(Modifier.height(20.dp))
            SectionHeader("Session")
            ClickableRow(title = "Lock now", subtitle = "Lock the vault immediately", onClick = { manager.lock() })
            ClickableRow(
                title = "Reset app",
                subtitle = "Permanently erase everything on this device",
                destructive = true,
                onClick = { confirmWipe = true },
            )

            Spacer(Modifier.height(20.dp))
            SectionHeader("Appearance")
            ClickableRow(
                title = "Theme",
                subtitle = when (settings.themeMode) {
                    "dark" -> "Dark"
                    "system" -> "Follow system"
                    else -> "Light"
                },
                onClick = { showTheme = true },
            )

            Spacer(Modifier.height(20.dp))
            SectionHeader("About")
            ClickableRow(
                title = "About KeyStore",
                subtitle = "Version ${BuildConfig.VERSION_NAME} · author · security summary",
                onClick = onAbout,
            )
        }
    }

    if (showChangeSecret) {
        ChangeSecretDialog(
            onDismiss = { showChangeSecret = false },
            onConfirm = { secret, lockType ->
                val ok = manager.changeSecret(secret.toCharArray(), lockType)
                message = if (ok) "PIN / password updated" else "Could not update"
                showChangeSecret = false
            },
        )
    }

    if (showMasterPw) {
        MasterPasswordDialog(
            isChange = masterPwSet,
            onDismiss = { showMasterPw = false },
            onSet = { pw ->
                cloudBackup.setMasterPassword(pw)
                masterPwSet = true
                showMasterPw = false
                message = "Master backup password saved"
            },
        )
    }

    if (showTheme) {
        ThemeDialog(
            current = settings.themeMode,
            onDismiss = { showTheme = false },
            onSelect = { mode -> scope.launch { graph.settings.setThemeMode(mode) }; showTheme = false },
        )
    }

    if (showCrashConfig) {
        CrashReportDialog(
            initialToken = settings.telegramBotToken,
            initialChatId = settings.telegramChatId,
            onDismiss = { showCrashConfig = false },
            onSave = { t, c ->
                scope.launch {
                    graph.settings.setTelegramBotToken(t)
                    graph.settings.setTelegramChatId(c)
                }
                showCrashConfig = false
            },
        )
    }

    if (showAutoLock) {
        AutoLockDialog(
            current = settings.autoLockMillis,
            onDismiss = { showAutoLock = false },
            onSelect = { millis -> scope.launch { graph.settings.setAutoLockMillis(millis) }; showAutoLock = false },
        )
    }

    if (confirmWipe) {
        AlertDialog(
            onDismissRequest = { confirmWipe = false },
            title = { Text("Reset app?") },
            text = { Text("This permanently erases your vault, security settings, and all entries on this device. It cannot be undone. Make sure you have an export first.") },
            confirmButton = {
                TextButton(onClick = { confirmWipe = false; manager.wipeEverything() }) {
                    Text("Erase everything", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { TextButton(onClick = { confirmWipe = false }) { Text("Cancel") } },
        )
    }

    message?.let {
        AlertDialog(
            onDismissRequest = { message = null },
            confirmButton = { TextButton(onClick = { message = null }) { Text("OK") } },
            text = { Text(it) },
        )
    }
}

private fun autoLockLabel(millis: Long): String = when (millis) {
    0L -> "Immediately"
    30_000L -> "After 30 seconds"
    60_000L -> "After 1 minute"
    300_000L -> "After 5 minutes"
    900_000L -> "After 15 minutes"
    else -> "After ${millis / 1000}s"
}

@Composable
private fun SectionHeader(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(vertical = 8.dp),
    )
}

@Composable
private fun SwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    enabled: Boolean = true,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange, enabled = enabled)
    }
    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
}

@Composable
private fun ClickableRow(
    title: String,
    subtitle: String,
    destructive: Boolean = false,
    onClick: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 12.dp),
    ) {
        Text(
            title,
            style = MaterialTheme.typography.bodyLarge,
            color = if (destructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
        )
        Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
}
