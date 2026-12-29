package com.keystore.app.ui.transfer

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.FileProvider
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.OutlinedButton
import java.io.File
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.keystore.app.ui.rememberGraph
import com.keystore.app.ui.settings.MasterPasswordDialog

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExportScreen(onBack: () -> Unit) {
    val graph = rememberGraph()
    val cloudBackup = graph.cloudBackupManager
    val context = LocalContext.current

    var masterPwSet by remember { mutableStateOf(cloudBackup.hasMasterPassword) }
    var showMasterPw by remember { mutableStateOf(false) }
    var pendingBytes by remember { mutableStateOf<ByteArray?>(null) }
    var status by remember { mutableStateOf<String?>(null) }

    val saveLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { uri ->
        val bytes = pendingBytes
        if (uri != null && bytes != null) {
            status = try {
                context.contentResolver.openOutputStream(uri)?.use { it.write(bytes) }
                "Encrypted file saved. Restore it with your master password."
            } catch (e: Exception) {
                "Could not write the file: ${e.message}"
            }
        }
    }

    fun createAndSave() {
        val vault = graph.vaultManager.vault.value ?: return
        val bytes = cloudBackup.buildExportBytes(vault)
        if (bytes == null) {
            showMasterPw = true
            return
        }
        pendingBytes = bytes
        saveLauncher.launch("keystore-vault.ksvault")
    }

    // Reliable path to Google Drive / email: share the encrypted file via the
    // system share sheet (Drive's SAF folder support was removed by Google, so
    // sharing is the dependable way to get a backup into Drive).
    fun shareExport() {
        val vault = graph.vaultManager.vault.value ?: return
        val bytes = cloudBackup.buildExportBytes(vault)
        if (bytes == null) { showMasterPw = true; return }
        status = try {
            val dir = File(context.cacheDir, "exports").apply { mkdirs() }
            val file = File(dir, "keystore-vault.ksvault")
            file.writeBytes(bytes)
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            val send = Intent(Intent.ACTION_SEND).apply {
                type = "application/octet-stream"
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(send, "Share encrypted backup"))
            "Pick Google Drive (or email) in the share sheet. Restore with your master password."
        } catch (e: Exception) {
            "Could not share: ${e.message}"
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Export vault") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Filled.ArrowBack, contentDescription = "Back") } },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                "Export creates a single encrypted file you can store anywhere — Google Drive, email, a USB drive. It is encrypted with your master backup password and can only be restored with it.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                Column(Modifier.padding(16.dp)) {
                    Icon(Icons.Filled.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.height(8.dp))
                    Text(
                        if (masterPwSet) "Master backup password is set" else "No master backup password yet",
                        style = MaterialTheme.typography.titleSmall,
                    )
                    Text(
                        if (masterPwSet) "Your export will be encrypted with it."
                        else "You'll be asked to create one — it protects and restores every backup.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Button(onClick = { createAndSave() }, modifier = Modifier.fillMaxWidth()) {
                Text(if (masterPwSet) "Create & save to a file" else "Set password & export")
            }

            OutlinedButton(onClick = { shareExport() }, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Filled.Share, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Share to Google Drive / email")
            }

            status?.let {
                Spacer(Modifier.height(4.dp))
                Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
            }
        }
    }

    if (showMasterPw) {
        MasterPasswordDialog(
            isChange = masterPwSet,
            onDismiss = { showMasterPw = false },
            onSet = { pw ->
                cloudBackup.setMasterPassword(pw)
                masterPwSet = true
                showMasterPw = false
                // Immediately continue the export the user asked for.
                createAndSave()
            },
        )
    }
}
