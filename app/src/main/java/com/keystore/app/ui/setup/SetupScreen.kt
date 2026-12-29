@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.keystore.app.ui.setup

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import com.keystore.app.AppGraph
import com.keystore.app.data.ExportManager
import com.keystore.app.data.model.LockType
import com.keystore.app.security.BiometricAuth
import com.keystore.app.ui.rememberGraph
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class Step { MODE, LOCK, BIOMETRIC, RESTORE, BACKUP }

/**
 * First-run wizard.
 *
 *  Step 1 — Start new OR Restore from a backup.
 *  Step 2 — Create the app lock (PIN or password) that guards this device.
 *  Step 3 — Optional biometric unlock.
 *  Step 4a (restore) — pick a backup file + master password, restore entries.
 *  Step 4b (new)     — optionally connect a backup folder (Drive, etc.) and set
 *                      the master backup password, so backups start immediately.
 */
@Composable
fun SetupScreen(onComplete: () -> Unit) {
    val graph = rememberGraph()
    val manager = graph.vaultManager
    val context = LocalContext.current
    val activity = context as? FragmentActivity
    val scope = rememberCoroutineScope()

    var step by remember { mutableStateOf(Step.MODE) }
    var restoreMode by remember { mutableStateOf(false) }
    var lockType by remember { mutableStateOf(LockType.PIN) }
    var secret by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var working by remember { mutableStateOf(false) }

    val biometricPossible = activity != null && BiometricAuth.isAvailable(activity)

    // Creates the local lock + empty vault (leaves it unlocked), then routes.
    fun createLockThen(next: () -> Unit) {
        working = true
        scope.launch {
            withContext(Dispatchers.Default) { manager.setup(secret.toCharArray(), lockType) }
            working = false
            next()
        }
    }

    fun afterBiometricDecision() {
        if (restoreMode) step = Step.RESTORE else step = Step.BACKUP
    }

    ScreenScaffold {
        Icon(
            Icons.Filled.Shield,
            contentDescription = null,
            modifier = Modifier.size(56.dp),
            tint = MaterialTheme.colorScheme.primary,
        )
        Spacer(Modifier.height(12.dp))
        Text("Welcome to KeyStore", style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(4.dp))
        Text(
            "Your private, offline vault for passwords, PINs, recovery keys and 2FA.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(24.dp))

        when (step) {
            Step.MODE -> ModeStep(
                onStartNew = { restoreMode = false; step = Step.LOCK },
                onRestore = { restoreMode = true; step = Step.LOCK },
            )

            Step.LOCK -> LockStep(
                lockType = lockType,
                secret = secret,
                confirm = confirm,
                error = error,
                working = working,
                onLockType = { lockType = it },
                onSecret = { secret = it; error = null },
                onConfirm = { confirm = it; error = null },
                onBack = { step = Step.MODE; secret = ""; confirm = "" },
                onNext = {
                    val err = validate(lockType, secret, confirm)
                    if (err != null) error = err
                    else if (biometricPossible) step = Step.BIOMETRIC
                    else createLockThen { afterBiometricDecision() }
                },
            )

            Step.BIOMETRIC -> BiometricStep(
                working = working,
                onEnable = {
                    createLockThen {
                        if (activity != null) {
                            enableBiometric(activity, graph, onDone = { afterBiometricDecision() }, onSkip = { afterBiometricDecision() })
                        } else afterBiometricDecision()
                    }
                },
                onSkip = { createLockThen { afterBiometricDecision() } },
            )

            Step.RESTORE -> RestoreStep(
                graph = graph,
                onDone = onComplete,
                onSkip = onComplete,
            )

            Step.BACKUP -> BackupStep(
                graph = graph,
                onDone = onComplete,
            )
        }
    }
}

@Composable
private fun ModeStep(onStartNew: () -> Unit, onRestore: () -> Unit) {
    BigChoiceCard(
        icon = Icons.Filled.Add,
        title = "Start new",
        subtitle = "Create a fresh, empty vault on this device",
        onClick = onStartNew,
    )
    Spacer(Modifier.height(12.dp))
    BigChoiceCard(
        icon = Icons.Filled.Restore,
        title = "Restore data",
        subtitle = "Bring back entries from a backup or export file",
        onClick = onRestore,
    )
}

@Composable
private fun BigChoiceCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
) {
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
    ) {
        Row(modifier = Modifier.fillMaxWidth().padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.size(16.dp))
            Column {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun LockStep(
    lockType: LockType,
    secret: String,
    confirm: String,
    error: String?,
    working: Boolean,
    onLockType: (LockType) -> Unit,
    onSecret: (String) -> Unit,
    onConfirm: (String) -> Unit,
    onBack: () -> Unit,
    onNext: () -> Unit,
) {
    val isPin = lockType == LockType.PIN

    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
        LockTypeChip("PIN", isPin, Modifier.weight(1f)) { onLockType(LockType.PIN) }
        LockTypeChip("Password", !isPin, Modifier.weight(1f)) { onLockType(LockType.PASSWORD) }
    }
    Spacer(Modifier.height(20.dp))

    if (isPin) {
        PinLockStep(
            secret = secret,
            confirm = confirm,
            error = error,
            working = working,
            onSecret = onSecret,
            onConfirm = onConfirm,
            onBack = onBack,
            onNext = onNext,
        )
    } else {
        OutlinedTextField(
            value = secret,
            onValueChange = onSecret,
            label = { Text("Create password") },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
            value = confirm,
            onValueChange = onConfirm,
            label = { Text("Confirm") },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            isError = error != null,
            modifier = Modifier.fillMaxWidth(),
        )
        if (error != null) {
            Spacer(Modifier.height(6.dp))
            Text(error, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }
        Spacer(Modifier.height(20.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedButton(onClick = onBack, enabled = !working, modifier = Modifier.weight(1f)) { Text("Back") }
            Button(onClick = onNext, enabled = !working, modifier = Modifier.weight(1f)) {
                if (working) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp) else Text("Continue")
            }
        }
    }
}

/**
 * PIN creation with the same keypad the lock screen uses: enter the PIN, then
 * re-enter it to confirm. Both stages use the dial pad, not the keyboard.
 */
@Composable
private fun PinLockStep(
    secret: String,
    confirm: String,
    error: String?,
    working: Boolean,
    onSecret: (String) -> Unit,
    onConfirm: (String) -> Unit,
    onBack: () -> Unit,
    onNext: () -> Unit,
) {
    // 0 = choose the PIN, 1 = confirm it.
    var phase by remember { mutableStateOf(0) }
    val current = if (phase == 0) secret else confirm
    val maxLen = 12

    Text(
        if (phase == 0) "Create a PIN" else "Confirm your PIN",
        style = MaterialTheme.typography.titleMedium,
    )
    Spacer(Modifier.height(4.dp))
    Text(
        if (phase == 0) "Pick 4 to 12 digits" else "Enter it again to confirm",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Spacer(Modifier.height(20.dp))
    com.keystore.app.ui.lock.PinDots(entered = current.length, total = 0)
    if (error != null) {
        Spacer(Modifier.height(10.dp))
        Text(error, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
    }
    Spacer(Modifier.height(24.dp))
    com.keystore.app.ui.lock.PinPad(
        onDigit = { d ->
            if (current.length < maxLen) {
                if (phase == 0) onSecret(secret + d) else onConfirm(confirm + d)
            }
        },
        onBackspace = {
            if (phase == 0) onSecret(secret.dropLast(1)) else onConfirm(confirm.dropLast(1))
        },
        onBiometric = null,
    )
    Spacer(Modifier.height(24.dp))
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        OutlinedButton(
            onClick = {
                if (phase == 1) { phase = 0; onConfirm("") } else onBack()
            },
            enabled = !working,
            modifier = Modifier.weight(1f),
        ) { Text("Back") }
        Button(
            onClick = {
                if (phase == 0) {
                    if (secret.length >= 4) phase = 1
                } else {
                    onNext()
                }
            },
            enabled = !working && (if (phase == 0) secret.length >= 4 else confirm.isNotEmpty()),
            modifier = Modifier.weight(1f),
        ) {
            if (working) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
            else Text(if (phase == 0) "Next" else "Create")
        }
    }
}

@Composable
private fun LockTypeChip(label: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Card(
        onClick = onClick,
        modifier = modifier,
        colors = CardDefaults.cardColors(
            containerColor = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
        ),
    ) {
        Row(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.Lock, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.size(8.dp))
            Text(label, style = MaterialTheme.typography.titleSmall)
        }
    }
}

@Composable
private fun BiometricStep(working: Boolean, onEnable: () -> Unit, onSkip: () -> Unit) {
    Icon(Icons.Filled.Fingerprint, contentDescription = null, modifier = Modifier.size(48.dp), tint = MaterialTheme.colorScheme.primary)
    Spacer(Modifier.height(12.dp))
    Text("Add biometric unlock?", style = MaterialTheme.typography.titleMedium)
    Spacer(Modifier.height(4.dp))
    Text(
        "Unlock with fingerprint or face. Your PIN / password still works as backup.",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Spacer(Modifier.height(24.dp))
    Button(onClick = onEnable, enabled = !working, modifier = Modifier.fillMaxWidth()) {
        if (working) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp) else Text("Enable biometric unlock")
    }
    Spacer(Modifier.height(8.dp))
    TextButton(onClick = onSkip, enabled = !working, modifier = Modifier.fillMaxWidth()) { Text("Not now") }
}

@Composable
private fun RestoreStep(graph: AppGraph, onDone: () -> Unit, onSkip: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var fileBytes by remember { mutableStateOf<ByteArray?>(null) }
    var key by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var working by remember { mutableStateOf(false) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            fileBytes = runCatching { context.contentResolver.openInputStream(uri)?.use { it.readBytes() } }.getOrNull()
            error = if (fileBytes == null) "Could not read that file" else null
        }
    }

    Text("Restore from backup", style = MaterialTheme.typography.titleMedium)
    Spacer(Modifier.height(4.dp))
    Text(
        "Pick your backup / export file and enter its master password (or one-time key).",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Spacer(Modifier.height(16.dp))
    OutlinedButton(onClick = { picker.launch(arrayOf("*/*")) }, modifier = Modifier.fillMaxWidth()) {
        Text(if (fileBytes == null) "Choose backup file" else "File selected ✓")
    }
    Spacer(Modifier.height(12.dp))
    OutlinedTextField(
        value = key,
        onValueChange = { key = it; error = null },
        label = { Text("Master password / key") },
        singleLine = true,
        visualTransformation = PasswordVisualTransformation(),
        modifier = Modifier.fillMaxWidth(),
    )
    if (error != null) {
        Spacer(Modifier.height(6.dp))
        Text(error!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
    }
    Spacer(Modifier.height(20.dp))
    Button(
        onClick = {
            val bytes = fileBytes ?: return@Button
            if (working) return@Button
            working = true
            scope.launch {
                val outcome = withContext(Dispatchers.Default) { graph.vaultManager.importVault(bytes, key) }
                when (outcome) {
                    is ExportManager.ImportOutcome.Success -> {
                        graph.vaultManager.replaceVault(outcome.vault)
                        working = false
                        onDone()
                    }
                    ExportManager.ImportOutcome.WrongKey -> { working = false; error = "Wrong password/key or tampered file" }
                    ExportManager.ImportOutcome.BadFile -> { working = false; error = "Not a valid KeyStore backup" }
                }
            }
        },
        enabled = !working && fileBytes != null && key.isNotBlank(),
        modifier = Modifier.fillMaxWidth(),
    ) {
        if (working) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp) else Text("Restore & finish")
    }
    Spacer(Modifier.height(8.dp))
    TextButton(onClick = onSkip, modifier = Modifier.fillMaxWidth()) { Text("Skip — start empty") }
}

@Composable
private fun BackupStep(graph: AppGraph, onDone: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var folderConnected by remember { mutableStateOf(false) }
    var showPassword by remember { mutableStateOf(false) }
    var passwordSet by remember { mutableStateOf(graph.cloudBackupManager.hasMasterPassword) }

    val folderPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
                )
            }
            scope.launch {
                graph.settings.setBackupFolderUri(uri.toString())
                graph.settings.setAutoCloudBackup(true)
            }
            folderConnected = true
        }
    }

    Icon(Icons.Filled.CloudUpload, contentDescription = null, modifier = Modifier.size(48.dp), tint = MaterialTheme.colorScheme.primary)
    Spacer(Modifier.height(12.dp))
    Text("Set up backup (optional)", style = MaterialTheme.typography.titleMedium)
    Spacer(Modifier.height(4.dp))
    Text(
        "Connect your trusted Google Drive (or any folder) and set a master password. KeyStore will then keep an encrypted backup automatically. You can also do this later in Settings.",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Spacer(Modifier.height(20.dp))

    OutlinedButton(onClick = { showPassword = true }, modifier = Modifier.fillMaxWidth()) {
        Text(if (passwordSet) "Master password set ✓" else "1. Set master backup password")
    }
    Spacer(Modifier.height(10.dp))
    OutlinedButton(
        onClick = { runCatching { folderPicker.launch(null) } },
        enabled = passwordSet,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(if (folderConnected) "Backup folder connected ✓" else "2. Connect backup folder (Drive)")
    }

    Spacer(Modifier.height(24.dp))
    Button(onClick = onDone, modifier = Modifier.fillMaxWidth()) {
        Text(if (folderConnected && passwordSet) "Finish" else "Finish — set up later")
    }

    if (showPassword) {
        com.keystore.app.ui.settings.MasterPasswordDialog(
            isChange = passwordSet,
            onDismiss = { showPassword = false },
            onSet = { pw ->
                graph.cloudBackupManager.setMasterPassword(pw)
                passwordSet = true
                showPassword = false
            },
        )
    }
}

private fun enableBiometric(
    activity: FragmentActivity,
    graph: AppGraph,
    onDone: () -> Unit,
    onSkip: () -> Unit,
) {
    val manager = graph.vaultManager
    val cipher = try { manager.biometricEnableCipher() } catch (e: Exception) { onSkip(); return }
    BiometricAuth.authenticate(
        activity = activity,
        cipher = cipher,
        title = "Enable biometric unlock",
        subtitle = "Confirm to link your fingerprint / face to this vault",
        onSuccess = { authorised ->
            try { manager.completeBiometricEnable(authorised) } catch (_: Exception) { manager.disableBiometric() }
            onDone()
        },
        onError = { onSkip() },
        onCancel = { onSkip() },
    )
}

private fun validate(lockType: LockType, secret: String, confirm: String): String? {
    if (lockType == LockType.PIN) {
        if (secret.length < 4) return "PIN must be at least 4 digits"
        if (!secret.all { it.isDigit() }) return "PIN must be digits only"
    } else {
        if (secret.length < 8) return "Password must be at least 8 characters"
    }
    if (secret != confirm) return "Entries do not match"
    return null
}

@Composable
private fun ScreenScaffold(content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
        content = content,
    )
}
