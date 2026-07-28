@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.keystore.app.ui.vault

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.keystore.app.data.model.EntryCategory
import com.keystore.app.data.model.VaultEntry
import com.keystore.app.ui.LogoAvatar
import com.keystore.app.ui.formatDate
import com.keystore.app.ui.rememberGraph

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VaultListScreen(
    onOpenEntry: (String) -> Unit,
    onEditEntry: (String) -> Unit,
    onAddEntry: () -> Unit,
) {
    val graph = rememberGraph()
    val vault by graph.vaultManager.vault.collectAsState()
    val unlocked by graph.vaultManager.unlocked.collectAsState()
    val entries = vault?.entries ?: emptyList()

    var query by remember { mutableStateOf("") }
    var categoryFilter by remember { mutableStateOf<EntryCategory?>(null) }
    var totpPopupFor by remember { mutableStateOf<VaultEntry?>(null) }
    var deleteTarget by remember { mutableStateOf<VaultEntry?>(null) }

    // When the vault locks (auto-lock / manual), tear down any open modal. These
    // are AlertDialogs, which live in their own window ABOVE the lock overlay —
    // if we didn't dismiss them, a TOTP code (or delete dialog) would stay
    // visible on top of the lock screen. Dropping them here closes that leak.
    LaunchedEffect(unlocked) {
        if (!unlocked) {
            totpPopupFor = null
            deleteTarget = null
        }
    }

    val filtered = remember(entries, query, categoryFilter) {
        entries
            .filter { categoryFilter == null || it.category == categoryFilter }
            .filter { e ->
                query.isBlank() ||
                    e.title.contains(query, ignoreCase = true) ||
                    e.website.contains(query, ignoreCase = true) ||
                    e.fields.any { it.label.contains(query, ignoreCase = true) }
            }
            .sortedWith(compareByDescending<VaultEntry> { it.favorite }.thenBy { it.title.lowercase() })
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("KeyStore") },
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = onAddEntry) {
                Icon(Icons.Filled.Add, contentDescription = "Add entry")
            }
        },
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                placeholder = { Text("Search") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            )

            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                item {
                    FilterChip(
                        selected = categoryFilter == null,
                        onClick = { categoryFilter = null },
                        label = { Text("All") },
                    )
                }
                items(EntryCategory.entries.toList()) { cat ->
                    val count = entries.count { it.category == cat }
                    if (count > 0) {
                        FilterChip(
                            selected = categoryFilter == cat,
                            onClick = { categoryFilter = if (categoryFilter == cat) null else cat },
                            label = { Text("${cat.label} ($count)") },
                        )
                    }
                }
            }

            Spacer(Modifier.height(8.dp))

            if (filtered.isEmpty()) {
                EmptyState(hasEntries = entries.isNotEmpty())
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(16.dp, 4.dp, 16.dp, 96.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(filtered, key = { it.id }) { entry ->
                        EntryCard(
                            entry = entry,
                            onClick = {
                                if (entry.hasTotp()) totpPopupFor = entry else onOpenEntry(entry.id)
                            },
                            onOpen = { onOpenEntry(entry.id) },
                            onEdit = { onEditEntry(entry.id) },
                            onDelete = { deleteTarget = entry },
                        )
                    }
                }
            }
        }
    }

    totpPopupFor?.let { entry ->
        TotpPopup(
            entry = entry,
            onDismiss = { totpPopupFor = null },
            onOpenDetails = { totpPopupFor = null; onOpenEntry(entry.id) },
        )
    }

    deleteTarget?.let { entry ->
        SafeDeleteDialog(
            entry = entry,
            onDismiss = { deleteTarget = null },
            onConfirmed = {
                graph.vaultManager.deleteEntry(entry.id)
                deleteTarget = null
            },
        )
    }
}

@Composable
private fun EntryCard(
    entry: VaultEntry,
    onClick: () -> Unit,
    onOpen: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    var menuOpen by remember { mutableStateOf(false) }

    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 14.dp, top = 12.dp, bottom = 12.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            LogoAvatar(entry = entry, size = 44.dp)
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        entry.title.ifBlank { "(untitled)" },
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (entry.favorite) {
                        Spacer(Modifier.width(6.dp))
                        Icon(Icons.Filled.Star, contentDescription = "Favorite", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(15.dp))
                    }
                    if (entry.hasTotp()) {
                        Spacer(Modifier.width(6.dp))
                        Icon(Icons.Filled.Timer, contentDescription = "2FA", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(15.dp))
                    }
                }
                entry.accountLine()?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                val added = formatDate(entry.createdAt)
                Text(
                    entry.category.label + if (added.isNotBlank()) " · Added $added" else "",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Box {
                IconButton(onClick = { menuOpen = true }) {
                    Icon(Icons.Filled.MoreVert, contentDescription = "Actions")
                }
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    DropdownMenuItem(text = { Text("Open") }, onClick = { menuOpen = false; onOpen() })
                    DropdownMenuItem(
                        text = { Text("Edit") },
                        leadingIcon = { Icon(Icons.Filled.Edit, contentDescription = null) },
                        onClick = { menuOpen = false; onEdit() },
                    )
                    DropdownMenuItem(
                        text = { Text("Delete", color = MaterialTheme.colorScheme.error) },
                        leadingIcon = { Icon(Icons.Filled.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
                        onClick = { menuOpen = false; onDelete() },
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptyState(hasEntries: Boolean) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(32.dp)) {
            Text(
                if (hasEntries) "No matches" else "Your vault is empty",
                style = MaterialTheme.typography.titleMedium,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                if (hasEntries) "Try a different search or filter."
                else "Tap + to add your first password, key, or note.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
