package com.keystore.app.ui

import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.os.PersistableBundle
import android.widget.Toast
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Note
import androidx.compose.material.icons.filled.Password
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Pin
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import com.keystore.app.AppGraph
import com.keystore.app.KeyStoreApp
import com.keystore.app.data.model.EntryCategory
import com.keystore.app.data.model.FieldType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun rememberGraph(): AppGraph {
    val context = LocalContext.current
    return (context.applicationContext as KeyStoreApp).graph
}

fun EntryCategory.icon(): ImageVector = when (this) {
    EntryCategory.ACCOUNT -> Icons.Filled.AccountCircle
    EntryCategory.PASSWORD -> Icons.Filled.Password
    EntryCategory.TWO_FACTOR -> Icons.Filled.Timer
    EntryCategory.RECOVERY_KEY -> Icons.Filled.Restore
    EntryCategory.SECURE_NOTE -> Icons.Filled.Note
    EntryCategory.CARD -> Icons.Filled.CreditCard
    EntryCategory.WIFI -> Icons.Filled.Wifi
    EntryCategory.OTHER -> Icons.Filled.Shield
}

fun FieldType.icon(): ImageVector = when (this) {
    FieldType.TEXT -> Icons.Filled.Note
    FieldType.USERNAME -> Icons.Filled.Person
    FieldType.EMAIL -> Icons.Filled.Email
    FieldType.PASSWORD -> Icons.Filled.Password
    FieldType.PIN -> Icons.Filled.Pin
    FieldType.URL -> Icons.Filled.Link
    FieldType.PHONE -> Icons.Filled.Phone
    FieldType.TOTP -> Icons.Filled.Timer
    FieldType.RECOVERY -> Icons.Filled.Key
    FieldType.NOTE -> Icons.Filled.Note
}

/** Human date like "Jul 26, 2026" for the "date added" line on cards. */
fun formatDate(millis: Long): String {
    if (millis <= 0L) return ""
    return java.text.SimpleDateFormat("MMM d, yyyy", java.util.Locale.getDefault())
        .format(java.util.Date(millis))
}

fun FieldType.defaultLabel(): String = when (this) {
    FieldType.TEXT -> "Text"
    FieldType.USERNAME -> "Username"
    FieldType.EMAIL -> "Email"
    FieldType.PASSWORD -> "Password"
    FieldType.PIN -> "PIN"
    FieldType.URL -> "Website"
    FieldType.PHONE -> "Phone"
    FieldType.TOTP -> "2FA secret"
    FieldType.RECOVERY -> "Recovery code"
    FieldType.NOTE -> "Note"
}

/**
 * Copy a secret to the clipboard, flag it sensitive (so it won't show in
 * previews on Android 13+), and schedule it to be cleared after [clearSeconds]
 * so it doesn't linger for other apps to read.
 */
fun secureCopy(
    context: Context,
    scope: CoroutineScope,
    label: String,
    value: String,
    clearSeconds: Int,
) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    val clip = ClipData.newPlainText(label, value)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
        clip.description.extras = PersistableBundle().apply {
            putBoolean(ClipDescription.EXTRA_IS_SENSITIVE, true)
        }
    }
    clipboard.setPrimaryClip(clip)

    // Android 13+ shows its own "copied" confirmation; avoid a duplicate toast.
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
        Toast.makeText(context, "$label copied", Toast.LENGTH_SHORT).show()
    }

    if (clearSeconds > 0) {
        scope.launch {
            delay(clearSeconds * 1000L)
            val current = clipboard.primaryClip
            val stillOurs = current != null &&
                current.itemCount > 0 &&
                current.getItemAt(0).text?.toString() == value
            if (stillOurs) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    clipboard.clearPrimaryClip()
                } else {
                    clipboard.setPrimaryClip(ClipData.newPlainText("", ""))
                }
            }
        }
    }
}
