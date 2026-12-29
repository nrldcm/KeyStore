@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.keystore.app.ui.vault

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.keystore.app.crypto.Totp
import com.keystore.app.data.model.CustomField
import com.keystore.app.data.model.FieldType
import com.keystore.app.data.model.VaultEntry
import com.keystore.app.ui.icon
import com.keystore.app.ui.rememberGraph
import com.keystore.app.ui.secureCopy
import com.keystore.app.ui.theme.MonoStyle
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EntryDetailScreen(entryId: String, onBack: () -> Unit, onEdit: (String) -> Unit) {
    val graph = rememberGraph()
    val vault by graph.vaultManager.vault.collectAsState()
    val entry = vault?.entries?.firstOrNull { it.id == entryId }

    var confirmDelete by remember { mutableStateOf(false) }

    if (entry == null) {
        LaunchedEffect(Unit) { onBack() }
        return
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(entry.title.ifBlank { "(untitled)" }, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = { onEdit(entry.id) }) {
                        Icon(Icons.Filled.Edit, contentDescription = "Edit")
                    }
                    IconButton(onClick = { confirmDelete = true }) {
                        Icon(Icons.Filled.Delete, contentDescription = "Delete")
                    }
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
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(entry.category.icon(), contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.size(8.dp))
                Text(entry.category.label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }

            entry.fields.forEach { field ->
                if (field.type == FieldType.TOTP) {
                    TotpFieldCard(field)
                } else {
                    ValueFieldCard(field)
                }
            }

            if (entry.notes.isNotBlank()) {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(Modifier.padding(16.dp)) {
                        Text("Notes", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(4.dp))
                        Text(entry.notes, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }
    }

    if (confirmDelete) {
        SafeDeleteDialog(
            entry = entry,
            onDismiss = { confirmDelete = false },
            onConfirmed = {
                graph.vaultManager.deleteEntry(entry.id)
                confirmDelete = false
                onBack()
            },
        )
    }
}

@Composable
private fun ValueFieldCard(field: CustomField) {
    val context = LocalContext.current
    val graph = rememberGraph()
    val scope = rememberCoroutineScope()
    var revealed by remember { mutableStateOf(!field.type.secret) }

    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 16.dp, top = 12.dp, bottom = 12.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(field.label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(2.dp))
                Text(
                    if (revealed) field.value else "•".repeat(field.value.length.coerceAtMost(12)),
                    style = if (field.type.secret) MonoStyle.merge(MaterialTheme.typography.bodyLarge)
                    else MaterialTheme.typography.bodyLarge,
                )
            }
            if (field.type.secret) {
                IconButton(onClick = { revealed = !revealed }) {
                    Icon(
                        if (revealed) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                        contentDescription = if (revealed) "Hide" else "Reveal",
                    )
                }
            }
            IconButton(onClick = {
                scope.launch {
                    val clearSecs = graph.settings.flow.first().clipboardClearSeconds
                    secureCopy(context, scope, field.label, field.value, if (field.type.secret) clearSecs else 0)
                }
            }) {
                Icon(Icons.Filled.ContentCopy, contentDescription = "Copy")
            }
        }
    }
}

@Composable
private fun TotpFieldCard(field: CustomField) {
    val context = LocalContext.current
    val graph = rememberGraph()
    val scope = rememberCoroutineScope()

    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = System.currentTimeMillis()
            delay(1000)
        }
    }

    val valid = remember(field.value) { Totp.isValidSecret(field.value) }
    val code = remember(now / 1000, field.value) {
        if (valid) Totp.generate(
            field.value, now,
            period = field.period, digits = field.digits,
            algorithm = Totp.Algorithm.from(field.algorithm),
        ) else "------"
    }
    val remaining = Totp.secondsRemaining(now, field.period)
    val progress by animateFloatAsState(1f - Totp.progress(now, field.period), label = "totp")

    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(field.label, style = MaterialTheme.typography.labelMedium)
                Spacer(Modifier.height(2.dp))
                Text(
                    if (valid) code.chunked(3).joinToString(" ") else "invalid secret",
                    style = MonoStyle.merge(MaterialTheme.typography.headlineSmall),
                )
            }
            if (valid) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.size(40.dp)) {
                    CircularProgressIndicator(
                        progress = { progress },
                        modifier = Modifier.size(40.dp),
                        strokeWidth = 3.dp,
                    )
                    Text("$remaining", style = MaterialTheme.typography.labelSmall)
                }
                IconButton(onClick = {
                    secureCopy(context, scope, field.label, code, clearSeconds = 30)
                }) {
                    Icon(Icons.Filled.ContentCopy, contentDescription = "Copy code")
                }
            }
        }
    }
}
