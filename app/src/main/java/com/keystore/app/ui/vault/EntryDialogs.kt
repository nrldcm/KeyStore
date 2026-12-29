package com.keystore.app.ui.vault

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.keystore.app.crypto.Totp
import com.keystore.app.data.model.VaultEntry
import com.keystore.app.ui.LogoAvatar
import com.keystore.app.ui.rememberGraph
import com.keystore.app.ui.secureCopy
import com.keystore.app.ui.theme.MonoStyle
import kotlinx.coroutines.delay

/**
 * The pop-out TOTP viewer. Tapping a 2FA entry surfaces the live code(s) here,
 * big and copyable, and it closes with a tap — the code never has to sit on a
 * full screen.
 */
@Composable
fun TotpPopup(entry: VaultEntry, onDismiss: () -> Unit, onOpenDetails: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val totpFields = remember(entry) { entry.fields.filter { it.type == com.keystore.app.data.model.FieldType.TOTP } }

    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = System.currentTimeMillis()
            delay(1000)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                LogoAvatar(entry = entry, size = 36.dp)
                Spacer(Modifier.width(10.dp))
                Text(entry.title.ifBlank { "Authenticator" })
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (totpFields.isEmpty()) {
                    Text("This entry has no 2FA code.")
                }
                totpFields.forEach { field ->
                    val valid = remember(field.value) { Totp.isValidSecret(field.value) }
                    val code = if (valid) {
                        Totp.generate(
                            field.value, now,
                            period = field.period, digits = field.digits,
                            algorithm = Totp.Algorithm.from(field.algorithm),
                        )
                    } else "------"
                    val remaining = Totp.secondsRemaining(now, field.period)

                    Column {
                        Text(field.label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                if (valid) code.chunked(3).joinToString(" ") else "invalid",
                                style = MonoStyle.merge(MaterialTheme.typography.headlineMedium),
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.weight(1f),
                            )
                            if (valid) {
                                Box(contentAlignment = Alignment.Center, modifier = Modifier.size(36.dp)) {
                                    CircularProgressIndicator(
                                        progress = { 1f - Totp.progress(now, field.period) },
                                        modifier = Modifier.size(36.dp),
                                        strokeWidth = 3.dp,
                                    )
                                    Text("$remaining", style = MaterialTheme.typography.labelSmall)
                                }
                                IconButton(onClick = { secureCopy(context, scope, "Code", code, clearSeconds = 30) }) {
                                    Icon(Icons.Filled.ContentCopy, contentDescription = "Copy")
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } },
        dismissButton = { TextButton(onClick = onOpenDetails) { Text("Open details") } },
    )
}

/**
 * A deliberately high-friction delete confirmation. Because a deleted entry is
 * unrecoverable, the user must re-type the account (email/username) and the
 * website exactly as stored before the delete button unlocks — so they can't
 * fat-finger away a real credential.
 */
@Composable
fun SafeDeleteDialog(entry: VaultEntry, onDismiss: () -> Unit, onConfirmed: () -> Unit) {
    val expectedAccount = entry.accountLine()?.trim().orEmpty()
    val expectedWebsite = entry.website.trim()
    val needAccount = expectedAccount.isNotBlank()
    val needWebsite = expectedWebsite.isNotBlank()
    // If neither is present, fall back to confirming the title.
    val fallbackTitle = !needAccount && !needWebsite

    var accountInput by remember { mutableStateOf("") }
    var websiteInput by remember { mutableStateOf("") }
    var titleInput by remember { mutableStateOf("") }

    val accountOk = !needAccount || accountInput.trim().equals(expectedAccount, ignoreCase = true)
    val websiteOk = !needWebsite || websiteInput.trim().equals(expectedWebsite, ignoreCase = true)
    val titleOk = !fallbackTitle || titleInput.trim().equals(entry.title.trim(), ignoreCase = true)
    val canDelete = accountOk && websiteOk && titleOk

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Filled.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
        title = { Text("Delete \"${entry.title}\"?") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "This is permanent and cannot be undone. Confirm the details below to delete.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                if (needAccount) {
                    OutlinedTextField(
                        value = accountInput,
                        onValueChange = { accountInput = it },
                        label = { Text("Type the account") },
                        placeholder = { Text(expectedAccount) },
                        singleLine = true,
                        isError = accountInput.isNotEmpty() && !accountOk,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                if (needWebsite) {
                    OutlinedTextField(
                        value = websiteInput,
                        onValueChange = { websiteInput = it },
                        label = { Text("Type the website") },
                        placeholder = { Text(expectedWebsite) },
                        singleLine = true,
                        isError = websiteInput.isNotEmpty() && !websiteOk,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                if (fallbackTitle) {
                    OutlinedTextField(
                        value = titleInput,
                        onValueChange = { titleInput = it },
                        label = { Text("Type the title to confirm") },
                        placeholder = { Text(entry.title) },
                        singleLine = true,
                        isError = titleInput.isNotEmpty() && !titleOk,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onConfirmed, enabled = canDelete) {
                Text("Delete forever", color = if (canDelete) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
