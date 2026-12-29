@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.keystore.app.ui.vault

import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.ViewAgenda
import androidx.compose.material.icons.filled.ViewList
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.keystore.app.data.AppSettings
import com.keystore.app.data.model.EntryCategory
import com.keystore.app.data.model.VaultEntry
import com.keystore.app.ui.LogoAvatar
import com.keystore.app.ui.components.PillChip
import com.keystore.app.ui.components.softShadow
import com.keystore.app.ui.formatDate
import com.keystore.app.ui.rememberGraph
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VaultListScreen(
    onOpenEntry: (String) -> Unit,
    onEditEntry: (String) -> Unit,
    onAddEntry: () -> Unit,
) {
    val graph = rememberGraph()
    val scope = rememberCoroutineScope()
    val vault by graph.vaultManager.vault.collectAsState()
    val unlocked by graph.vaultManager.unlocked.collectAsState()
    val settings by graph.settings.flow.collectAsState(initial = AppSettings.Settings())
    val entries = vault?.entries ?: emptyList()
    val cardsView = settings.vaultView != "list"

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

    // One pass for all category counts (instead of counting per chip per frame).
    val counts = remember(entries) { entries.groupingBy { it.category }.eachCount() }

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
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                title = { Text("KeyStore") },
                actions = {
                    IconButton(onClick = {
                        scope.launch { graph.settings.setVaultView(if (cardsView) "list" else "cards") }
                    }) {
                        Icon(
                            if (cardsView) Icons.Filled.ViewList else Icons.Filled.ViewAgenda,
                            contentDescription = if (cardsView) "Switch to list view" else "Switch to card view",
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color.Transparent,
                    scrolledContainerColor = Color.Transparent,
                ),
            )
        },
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                placeholder = { Text("Search") },
                singleLine = true,
                shape = MaterialTheme.shapes.large,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            )

            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                item {
                    PillChip(text = "All", selected = categoryFilter == null, onClick = { categoryFilter = null })
                }
                items(EntryCategory.entries.toList()) { cat ->
                    val count = counts[cat] ?: 0
                    if (count > 0) {
                        PillChip(
                            text = "${cat.label} ($count)",
                            selected = categoryFilter == cat,
                            onClick = { categoryFilter = if (categoryFilter == cat) null else cat },
                        )
                    }
                }
            }

            Spacer(Modifier.height(8.dp))

            if (filtered.isEmpty()) {
                EmptyState(hasEntries = entries.isNotEmpty())
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(16.dp, 4.dp, 16.dp, 110.dp),
                    verticalArrangement = Arrangement.spacedBy(if (cardsView) 10.dp else 4.dp),
                ) {
                    items(filtered, key = { it.id }) { entry ->
                        val onClick: () -> Unit = {
                            if (entry.hasTotp()) totpPopupFor = entry else onOpenEntry(entry.id)
                        }
                        if (cardsView) {
                            EntryCard(
                                entry = entry,
                                onClick = onClick,
                                onOpen = { onOpenEntry(entry.id) },
                                onEdit = { onEditEntry(entry.id) },
                                onDelete = { deleteTarget = entry },
                            )
                        } else {
                            EntryRow(
                                entry = entry,
                                onClick = onClick,
                                onOpen = { onOpenEntry(entry.id) },
                                onEdit = { onEditEntry(entry.id) },
                                onDelete = { deleteTarget = entry },
                            )
                        }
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

/** Roomy card: avatar, title, account line, metadata, overflow menu. */
@Composable
private fun EntryCard(
    entry: VaultEntry,
    onClick: () -> Unit,
    onOpen: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    val shape = MaterialTheme.shapes.large
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().softShadow(shape),
        shape = shape,
        color = MaterialTheme.colorScheme.surface,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 16.dp, top = 14.dp, bottom = 14.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            LogoAvatar(entry = entry, size = 46.dp)
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                TitleRow(entry)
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
            EntryMenu(onOpen = onOpen, onEdit = onEdit, onDelete = onDelete)
        }
    }
}

/** Compact row: smaller avatar, title + account line only; dense list layout. */
@Composable
private fun EntryRow(
    entry: VaultEntry,
    onClick: () -> Unit,
    onOpen: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    val shape = MaterialTheme.shapes.medium
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = shape,
        color = MaterialTheme.colorScheme.surface,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 12.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            LogoAvatar(entry = entry, size = 36.dp)
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                TitleRow(entry)
                entry.accountLine()?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            EntryMenu(onOpen = onOpen, onEdit = onEdit, onDelete = onDelete)
        }
    }
}

@Composable
private fun TitleRow(entry: VaultEntry) {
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
}

@Composable
private fun EntryMenu(onOpen: () -> Unit, onEdit: () -> Unit, onDelete: () -> Unit) {
    var menuOpen by remember { mutableStateOf(false) }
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
                else "Tap + below to add your first password, key, or note.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
