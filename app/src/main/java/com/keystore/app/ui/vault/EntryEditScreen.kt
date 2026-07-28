@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.keystore.app.ui.vault

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.clickable
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Autorenew
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.ui.platform.LocalContext
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.runtime.toMutableStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.keystore.app.crypto.OtpAuth
import com.keystore.app.crypto.PasswordGenerator
import com.keystore.app.data.model.CustomField
import com.keystore.app.data.model.EntryCategory
import com.keystore.app.data.model.FieldType
import com.keystore.app.data.model.VaultEntry
import com.keystore.app.logo.BrandCatalog
import com.keystore.app.ui.LogoAvatarCore
import com.keystore.app.ui.defaultLabel
import com.keystore.app.ui.rememberGraph
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions
import java.util.UUID

private data class EditField(
    val key: String = UUID.randomUUID().toString(),
    var id: String = UUID.randomUUID().toString(),
    var label: String,
    var value: String,
    var type: FieldType,
    var period: Int = 30,
    var digits: Int = 6,
    var algorithm: String = "SHA1",
)

private fun starterFields(category: EntryCategory): List<EditField> = when (category) {
    EntryCategory.ACCOUNT -> listOf(
        EditField(label = "Username", value = "", type = FieldType.USERNAME),
        EditField(label = "Password", value = "", type = FieldType.PASSWORD),
    )
    EntryCategory.PASSWORD -> listOf(EditField(label = "Password", value = "", type = FieldType.PASSWORD))
    EntryCategory.TWO_FACTOR -> listOf(EditField(label = "2FA secret", value = "", type = FieldType.TOTP))
    EntryCategory.RECOVERY_KEY -> listOf(EditField(label = "Recovery code", value = "", type = FieldType.RECOVERY))
    EntryCategory.CARD -> listOf(
        EditField(label = "Card number", value = "", type = FieldType.TEXT),
        EditField(label = "PIN", value = "", type = FieldType.PIN),
    )
    EntryCategory.WIFI -> listOf(EditField(label = "Password", value = "", type = FieldType.PASSWORD))
    else -> listOf(EditField(label = "Text", value = "", type = FieldType.TEXT))
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EntryEditScreen(entryId: String, onDone: () -> Unit) {
    val graph = rememberGraph()
    val vault by graph.vaultManager.vault.collectAsState()
    val existing = remember(entryId) { vault?.entries?.firstOrNull { it.id == entryId } }
    val isNew = existing == null

    val context = LocalContext.current
    var title by remember { mutableStateOf(existing?.title ?: "") }
    var website by remember { mutableStateOf(existing?.website ?: "") }
    var category by remember { mutableStateOf(existing?.category ?: EntryCategory.ACCOUNT) }
    var notes by remember { mutableStateOf(existing?.notes ?: "") }
    var favorite by remember { mutableStateOf(existing?.favorite ?: false) }
    var showServicePicker by remember { mutableStateOf(false) }
    var showWebsiteSuggestions by remember { mutableStateOf(false) }

    // If the vault locks while editing, close the (floating) service picker so it
    // can't sit on top of the lock overlay. The form fields themselves stay put —
    // they're in-window and covered by the overlay — so progress is preserved.
    val unlocked by graph.vaultManager.unlocked.collectAsState()
    LaunchedEffect(unlocked) { if (!unlocked) showServicePicker = false }

    val fields: SnapshotStateList<EditField> = remember {
        (existing?.fields?.map {
            EditField(id = it.id, label = it.label, value = it.value, type = it.type, period = it.period, digits = it.digits, algorithm = it.algorithm)
        } ?: starterFields(EntryCategory.ACCOUNT)).toMutableStateList()
    }

    fun applyOtp(raw: String) {
        val parsed = OtpAuth.parse(raw)
        if (parsed == null) {
            Toast.makeText(context, "Not a valid 2FA QR / secret", Toast.LENGTH_SHORT).show()
            return
        }
        category = EntryCategory.TWO_FACTOR
        if (title.isBlank()) title = parsed.issuer.ifBlank { "Authenticator" }
        val brand = BrandCatalog.match(parsed.issuer.ifBlank { title })
        if (website.isBlank()) website = brand?.domain ?: ""
        fields.clear()
        if (parsed.account.isNotBlank()) {
            fields.add(EditField(label = "Account", value = parsed.account, type = FieldType.USERNAME))
        }
        fields.add(
            EditField(
                label = "2FA secret",
                value = parsed.secret,
                type = FieldType.TOTP,
                period = parsed.period,
                digits = parsed.digits,
                algorithm = parsed.algorithm,
            )
        )
        Toast.makeText(context, "2FA added for ${title}", Toast.LENGTH_SHORT).show()
    }

    val scanLauncher = rememberLauncherForActivityResult(ScanContract()) { result ->
        result.contents?.let { applyOtp(it) }
    }

    fun launchScan() {
        val options = ScanOptions().apply {
            setDesiredBarcodeFormats(ScanOptions.QR_CODE)
            setPrompt("Scan the 2FA QR code")
            setBeepEnabled(false)
            setOrientationLocked(true)
            setBarcodeImageEnabled(false)
            // Use our square QR viewfinder instead of the wide barcode default.
            setCaptureActivity(com.keystore.app.scan.QrScanActivity::class.java)
        }
        scanLauncher.launch(options)
    }

    fun save() {
        val cleaned = fields
            .filter { it.value.isNotBlank() || it.label.isNotBlank() }
            .map {
                CustomField(
                    id = it.id,
                    label = it.label.ifBlank { it.type.defaultLabel() },
                    value = it.value,
                    type = it.type,
                    period = it.period,
                    digits = it.digits,
                    algorithm = it.algorithm,
                )
            }
        val entry = VaultEntry(
            id = existing?.id ?: UUID.randomUUID().toString(),
            title = title.trim(),
            category = category,
            fields = cleaned,
            notes = notes.trim(),
            favorite = favorite,
            website = website.trim(),
        )
        graph.vaultManager.saveEntry(entry)
        onDone()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (isNew) "New entry" else "Edit entry") },
                navigationIcon = {
                    IconButton(onClick = onDone) { Icon(Icons.Filled.ArrowBack, contentDescription = "Cancel") }
                },
                actions = {
                    IconButton(onClick = { favorite = !favorite }) {
                        Icon(
                            if (favorite) Icons.Filled.Star else Icons.Filled.StarBorder,
                            contentDescription = "Favorite",
                            tint = if (favorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    IconButton(onClick = { save() }, enabled = title.isNotBlank()) {
                        Icon(Icons.Filled.Check, contentDescription = "Save")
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
            // Quick actions: scan a 2FA QR, or pick a known service (auto-fills logo).
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { launchScan() }, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Filled.QrCodeScanner, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Scan 2FA")
                }
                OutlinedButton(onClick = { showServicePicker = true }, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Filled.Search, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Service")
                }
            }

            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("Title") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            OutlinedTextField(
                value = website,
                onValueChange = { website = it; showWebsiteSuggestions = it.isNotBlank() },
                label = { Text("Website (for logo)") },
                placeholder = { Text("e.g. facebook.com") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            if (showWebsiteSuggestions) {
                val suggestions = remember(website) { BrandCatalog.search(website).take(5) }
                suggestions.forEach { brand ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                website = brand.domain
                                if (title.isBlank()) title = brand.name
                                showWebsiteSuggestions = false
                            }
                            .padding(vertical = 6.dp, horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        LogoAvatarCore(domain = brand.domain, color = brand.color, initial = brand.initial, size = 30.dp)
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text(brand.name, style = MaterialTheme.typography.bodyMedium)
                            Text(brand.domain, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }

            Text("Category", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(EntryCategory.entries.toList(), key = { it.name }) { cat ->
                    FilterChip(
                        selected = category == cat,
                        onClick = {
                            category = cat
                            // If the user hasn't typed anything yet, swap in sensible starter fields.
                            if (fields.all { it.value.isBlank() }) {
                                fields.clear()
                                fields.addAll(starterFields(cat))
                            }
                        },
                        label = { Text(cat.label) },
                    )
                }
            }

            fields.forEachIndexed { index, field ->
                FieldEditor(
                    field = field,
                    onChange = { fields[index] = it },
                    onRemove = { fields.removeAt(index) },
                )
            }

            AddFieldButton(onAdd = { type ->
                fields.add(EditField(label = type.defaultLabel(), value = "", type = type))
            })

            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text("Notes") },
                modifier = Modifier.fillMaxWidth().height(120.dp),
            )
        }
    }

    if (showServicePicker) {
        ServicePickerDialog(
            onDismiss = { showServicePicker = false },
            onPick = { brand ->
                if (title.isBlank()) title = brand.name
                website = brand.domain
                showServicePicker = false
            },
        )
    }
}

@Composable
private fun FieldEditor(field: EditField, onChange: (EditField) -> Unit, onRemove: () -> Unit) {
    var revealed by remember { mutableStateOf(false) }
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(field.type.defaultLabel(), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                if (field.type == FieldType.PASSWORD) {
                    IconButton(onClick = { onChange(field.copy(value = PasswordGenerator.generate())) }) {
                        Icon(Icons.Filled.Autorenew, contentDescription = "Generate password")
                    }
                }
                IconButton(onClick = onRemove) {
                    Icon(Icons.Filled.Close, contentDescription = "Remove field")
                }
            }
            OutlinedTextField(
                value = field.label,
                onValueChange = { onChange(field.copy(label = it)) },
                label = { Text("Label") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = field.value,
                onValueChange = { onChange(field.copy(value = it)) },
                label = { Text("Value") },
                singleLine = field.type != FieldType.NOTE,
                visualTransformation = if (field.type.secret && !revealed) PasswordVisualTransformation() else VisualTransformation.None,
                trailingIcon = if (field.type.secret) {
                    { IconButton(onClick = { revealed = !revealed }) { Text(if (revealed) "Hide" else "Show", style = MaterialTheme.typography.labelSmall) } }
                } else null,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun AddFieldButton(onAdd: (FieldType) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Row {
        AssistChip(
            onClick = { expanded = true },
            label = { Text("Add field") },
            leadingIcon = { Icon(Icons.Filled.Add, contentDescription = null) },
        )
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            FieldType.entries.forEach { type ->
                DropdownMenuItem(
                    text = { Text(type.defaultLabel()) },
                    onClick = { onAdd(type); expanded = false },
                )
            }
        }
    }
}
