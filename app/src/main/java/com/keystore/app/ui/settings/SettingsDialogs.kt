@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.keystore.app.ui.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.keystore.app.data.model.LockType

@Composable
fun ChangeSecretDialog(onDismiss: () -> Unit, onConfirm: (String, LockType) -> Unit) {
    var lockType by remember { mutableStateOf(LockType.PIN) }
    var secret by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    val isPin = lockType == LockType.PIN

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Change PIN / password") },
        text = {
            Column {
                Row {
                    FilterChip(
                        selected = isPin,
                        onClick = { lockType = LockType.PIN },
                        label = { Text("PIN") },
                    )
                    Spacer(Modifier.width(8.dp))
                    FilterChip(
                        selected = !isPin,
                        onClick = { lockType = LockType.PASSWORD },
                        label = { Text("Password") },
                    )
                }
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = secret,
                    onValueChange = { secret = it; error = null },
                    label = { Text(if (isPin) "New PIN" else "New password") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = if (isPin) KeyboardType.NumberPassword else KeyboardType.Password),
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = confirm,
                    onValueChange = { confirm = it; error = null },
                    label = { Text("Confirm") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = if (isPin) KeyboardType.NumberPassword else KeyboardType.Password),
                    isError = error != null,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (error != null) {
                    Spacer(Modifier.height(4.dp))
                    Text(error!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val err = when {
                    isPin && secret.length < 4 -> "PIN must be at least 4 digits"
                    isPin && !secret.all { it.isDigit() } -> "PIN must be digits only"
                    !isPin && secret.length < 8 -> "Password must be at least 8 characters"
                    secret != confirm -> "Entries do not match"
                    else -> null
                }
                if (err != null) error = err else onConfirm(secret, lockType)
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

/**
 * Guards the irreversible "Reset app" action behind the user's PIN / password.
 * [onVerify] returns true when the entered secret is correct; only then is
 * [onConfirmed] invoked to actually wipe.
 */
@Composable
fun ResetAppDialog(
    lockType: LockType,
    onDismiss: () -> Unit,
    onVerify: (String) -> Boolean,
    onConfirmed: () -> Unit,
) {
    val isPin = lockType == LockType.PIN
    var secret by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Reset app?") },
        text = {
            Column {
                Text(
                    "This permanently erases your vault, security settings, and all entries on this device. It cannot be undone — make sure you have a backup or export first.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                Spacer(Modifier.height(16.dp))
                Text(
                    "Enter your ${if (isPin) "PIN" else "password"} to confirm.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = secret,
                    onValueChange = { secret = it; error = null },
                    label = { Text(if (isPin) "PIN" else "Password") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = if (isPin) KeyboardType.NumberPassword else KeyboardType.Password,
                    ),
                    isError = error != null,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (error != null) {
                    Spacer(Modifier.height(4.dp))
                    Text(error!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = secret.isNotEmpty(),
                onClick = {
                    if (onVerify(secret)) onConfirmed()
                    else error = "Wrong ${if (isPin) "PIN" else "password"}"
                },
            ) {
                Text("Erase everything", color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
fun AutoLockDialog(current: Long, onDismiss: () -> Unit, onSelect: (Long) -> Unit) {
    val options = listOf(
        0L to "Immediately",
        30_000L to "After 30 seconds",
        60_000L to "After 1 minute",
        300_000L to "After 5 minutes",
        900_000L to "After 15 minutes",
    )
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Auto-lock") },
        text = {
            Column {
                options.forEach { (millis, label) ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .selectable(selected = current == millis, onClick = { onSelect(millis) })
                            .height(48.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = current == millis, onClick = { onSelect(millis) })
                        Text(label)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Done") } },
    )
}

@Composable
fun ThemeDialog(current: String, onDismiss: () -> Unit, onSelect: (String) -> Unit) {
    val options = listOf(
        "light" to "Light",
        "dark" to "Dark",
        "system" to "Follow system",
    )
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Theme") },
        text = {
            Column {
                options.forEach { (value, label) ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .selectable(selected = current == value, onClick = { onSelect(value) })
                            .height(48.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = current == value, onClick = { onSelect(value) })
                        Text(label)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Done") } },
    )
}
