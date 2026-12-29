@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.keystore.app.ui.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/**
 * Credits the third-party open-source software KeyStore is built with. The app
 * itself isn't open source, but it stands on these libraries, and their licenses
 * ask that they be acknowledged.
 */
@Composable
fun LicensesScreen(onBack: () -> Unit) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Open-source licenses") },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.Filled.ArrowBack, contentDescription = "Back") }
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
        ) {
            Text(
                "KeyStore is built with these open-source libraries. Thanks to the people who make them.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(16.dp))

            Credits.forEach { c ->
                Column(modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp)) {
                    Text(c.name, style = MaterialTheme.typography.bodyLarge)
                    Text(
                        c.owner,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        c.license,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
            }

            Spacer(Modifier.height(16.dp))
            Text(
                "The Apache License 2.0 and Eclipse Public License 1.0 texts are available from apache.org/licenses/LICENSE-2.0 and eclipse.org/legal/epl-v10.html.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                "Trademarks and service logos shown for 2FA belong to their respective owners and are used only to help you identify accounts.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

private data class Credit(val name: String, val owner: String, val license: String)

private val Credits = listOf(
    Credit("Kotlin", "JetBrains", "Apache License 2.0"),
    Credit("Kotlin Coroutines", "JetBrains", "Apache License 2.0"),
    Credit("Kotlinx Serialization", "JetBrains", "Apache License 2.0"),
    Credit("Jetpack Compose", "Google (Android Open Source Project)", "Apache License 2.0"),
    Credit("Material 3 & Material Icons", "Google (Android Open Source Project)", "Apache License 2.0"),
    Credit("AndroidX Core / Activity / Lifecycle", "Google (Android Open Source Project)", "Apache License 2.0"),
    Credit("AndroidX Navigation Compose", "Google (Android Open Source Project)", "Apache License 2.0"),
    Credit("AndroidX Fragment", "Google (Android Open Source Project)", "Apache License 2.0"),
    Credit("AndroidX Biometric", "Google (Android Open Source Project)", "Apache License 2.0"),
    Credit("AndroidX DataStore", "Google (Android Open Source Project)", "Apache License 2.0"),
    Credit("AndroidX DocumentFile", "Google (Android Open Source Project)", "Apache License 2.0"),
    Credit("ZXing (\"Zebra Crossing\")", "ZXing Authors", "Apache License 2.0"),
    Credit("ZXing Android Embedded", "Journey Mobile", "Apache License 2.0"),
    Credit("JUnit (tests only)", "JUnit Team", "Eclipse Public License 1.0"),
)
