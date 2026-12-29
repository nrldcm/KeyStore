package com.keystore.app.ui.vault

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.keystore.app.logo.Brand
import com.keystore.app.logo.BrandCatalog
import com.keystore.app.ui.LogoAvatarCore

@Composable
fun ServicePickerDialog(onDismiss: () -> Unit, onPick: (Brand) -> Unit) {
    var query by remember { mutableStateOf("") }
    val results = remember(query) { BrandCatalog.search(query) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Pick a service") },
        text = {
            Column {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    placeholder = { Text("Search services") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(12.dp))
                LazyColumn(modifier = Modifier.heightIn(max = 340.dp)) {
                    items(results, key = { it.domain }) { brand ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onPick(brand) }
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            LogoAvatarCore(
                                domain = brand.domain,
                                color = brand.color,
                                initial = brand.initial,
                                size = 36.dp,
                            )
                            Spacer(Modifier.width(12.dp))
                            Column {
                                Text(brand.name, style = MaterialTheme.typography.bodyLarge)
                                Text(
                                    brand.domain,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } },
    )
}
