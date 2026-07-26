package com.keystore.app.ui.transfer

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Description
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.keystore.app.data.ExportManager
import com.keystore.app.data.model.Vault
import com.keystore.app.ui.rememberGraph
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ImportScreen(onBack: () -> Unit) {
    val graph = rememberGraph()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var fileBytes by remember { mutableStateOf<ByteArray?>(null) }
    var fileName by remember { mutableStateOf<String?>(null) }
    var recoveryKey by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var pendingVault by remember { mutableStateOf<Vault?>(null) }
    var working by remember { mutableStateOf(false) }

    val pickLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            try {
                fileBytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                fileName = uri.lastPathSegment?.substringAfterLast('/')
                error = null
            } catch (e: Exception) {
                error = "Could not read file: ${e.message}"
            }
        }
    }

    fun restore() {
        val bytes = fileBytes ?: return
        if (working) return
        working = true
        scope.launch {
            // PBKDF2 (210k iterations) is heavy — keep it off the main thread.
            val outcome = withContext(Dispatchers.Default) {
                graph.vaultManager.importVault(bytes, recoveryKey)
            }
            working = false
            when (outcome) {
                is ExportManager.ImportOutcome.Success -> pendingVault = outcome.vault
                ExportManager.ImportOutcome.WrongKey -> error = "Wrong unlock key or the file was tampered with."
                ExportManager.ImportOutcome.BadFile -> error = "This is not a valid KeyStore export file."
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Import / restore") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Filled.ArrowBack, contentDescription = "Back") } },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                "Pick an exported .ksvault file and enter its unlock key. Restoring replaces the entries currently in this vault.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            OutlinedButton(
                onClick = { pickLauncher.launch(arrayOf("application/octet-stream", "*/*")) },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(Icons.Filled.Description, contentDescription = null)
                Spacer(Modifier.height(0.dp))
                Text(if (fileBytes == null) "  Choose export file" else "  File selected")
            }

            if (fileName != null) {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Text(
                        fileName!!,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(12.dp),
                    )
                }
            }

            if (fileBytes != null) {
                OutlinedTextField(
                    value = recoveryKey,
                    onValueChange = { recoveryKey = it; error = null },
                    label = { Text("Unlock key") },
                    modifier = Modifier.fillMaxWidth(),
                )
                Button(
                    onClick = { restore() },
                    enabled = !working && recoveryKey.isNotBlank(),
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("Restore vault") }
            }

            error?.let {
                Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }

    pendingVault?.let { vault ->
        AlertDialog(
            onDismissRequest = { pendingVault = null },
            title = { Text("Restore ${vault.entries.size} entries?") },
            text = { Text("This replaces the entries currently in your vault with the ones from the backup. Your PIN / password and biometric settings stay the same.") },
            confirmButton = {
                TextButton(onClick = {
                    graph.vaultManager.replaceVault(vault)
                    pendingVault = null
                    onBack()
                }) { Text("Restore") }
            },
            dismissButton = { TextButton(onClick = { pendingVault = null }) { Text("Cancel") } },
        )
    }
}
