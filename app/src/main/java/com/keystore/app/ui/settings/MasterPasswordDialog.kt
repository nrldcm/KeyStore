package com.keystore.app.ui.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.keystore.app.crypto.PasswordStrength
import com.keystore.app.ui.PasswordStrengthField

/**
 * Sets or changes the master backup password used to encrypt every export and
 * folder backup. Enforces a minimum strength via the helper meter.
 */
@Composable
fun MasterPasswordDialog(
    isChange: Boolean,
    onDismiss: () -> Unit,
    onSet: (String) -> Unit,
) {
    var password by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }

    val acceptable = PasswordStrength.isAcceptable(password)
    val matches = password == confirm
    val canSave = acceptable && matches

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isChange) "Change master password" else "Set master password") },
        text = {
            Column {
                Text(
                    "This password encrypts your exports and backups. You'll need it to restore on any device — it is never stored in plain text and can't be recovered if forgotten.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(12.dp))
                PasswordStrengthField(value = password, onValueChange = { password = it })
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = confirm,
                    onValueChange = { confirm = it },
                    label = { Text("Confirm password") },
                    singleLine = true,
                    isError = confirm.isNotEmpty() && !matches,
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth(),
                )
                if (confirm.isNotEmpty() && !matches) {
                    Text("Passwords do not match", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelSmall)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onSet(password) }, enabled = canSave) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
