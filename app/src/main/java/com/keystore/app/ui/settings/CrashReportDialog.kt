@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.keystore.app.ui.settings

import android.widget.Toast
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.keystore.app.report.CrashReporter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Configure the developer's Telegram bot for crash reports. The report contains
 * only a sanitized stack trace — never vault data.
 */
@Composable
fun CrashReportDialog(
    initialToken: String,
    initialChatId: String,
    onDismiss: () -> Unit,
    onSave: (token: String, chatId: String) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var token by remember { mutableStateOf(initialToken) }
    var chatId by remember { mutableStateOf(initialChatId) }
    var testing by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Telegram crash reports") },
        text = {
            Column {
                Text(
                    "Reports contain only a sanitized stack trace (no passwords, entries, or keys). Create a bot with @BotFather, then paste its token and your chat id.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = token,
                    onValueChange = { token = it },
                    label = { Text("Bot token") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = chatId,
                    onValueChange = { chatId = it },
                    label = { Text("Chat id") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(10.dp))
                OutlinedButton(
                    onClick = {
                        testing = true
                        scope.launch {
                            val ok = withContext(Dispatchers.IO) {
                                CrashReporter.sendMessage(token.trim(), chatId.trim(), "✅ KeyStore test report — connection works.")
                            }
                            testing = false
                            Toast.makeText(
                                context,
                                if (ok) "Test report sent" else "Failed — check token/chat id",
                                Toast.LENGTH_SHORT,
                            ).show()
                        }
                    },
                    enabled = !testing && token.isNotBlank() && chatId.isNotBlank(),
                    modifier = Modifier.fillMaxWidth(),
                ) { Text(if (testing) "Sending…" else "Send test report") }
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(token.trim(), chatId.trim()) }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
