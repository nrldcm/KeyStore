package com.keystore.app.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.keystore.app.crypto.PasswordStrength

/**
 * A password field with a live strength meter + a short "how to improve it"
 * helper. This is the helper the user asked for behind the master backup
 * password.
 */
@Composable
fun PasswordStrengthField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String = "Master backup password",
    modifier: Modifier = Modifier,
) {
    var visible by remember { mutableStateOf(false) }
    val result = remember(value) { PasswordStrength.evaluate(value) }

    val targetColor = when (result.level) {
        PasswordStrength.Level.STRONG -> Color(0xFF2ECC71)
        PasswordStrength.Level.GOOD -> Color(0xFF7BC043)
        PasswordStrength.Level.FAIR -> Color(0xFFF4A261)
        PasswordStrength.Level.WEAK -> Color(0xFFE24C4B)
        PasswordStrength.Level.EMPTY -> MaterialTheme.colorScheme.outline
    }
    val color by animateColorAsState(targetColor, label = "strengthColor")
    val fraction by animateFloatAsState(if (value.isEmpty()) 0f else result.fraction, label = "strengthFrac")

    Column(modifier = modifier) {
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            label = { Text(label) },
            singleLine = true,
            visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
            trailingIcon = {
                IconButton(onClick = { visible = !visible }) {
                    Icon(
                        if (visible) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                        contentDescription = if (visible) "Hide" else "Show",
                    )
                }
            },
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(6.dp))
        LinearProgressIndicator(
            progress = { fraction },
            color = color,
            trackColor = MaterialTheme.colorScheme.surfaceVariant,
            modifier = Modifier.fillMaxWidth().height(6.dp),
        )
        Spacer(Modifier.height(4.dp))
        Row(modifier = Modifier.fillMaxWidth()) {
            Text(result.level.label, style = MaterialTheme.typography.labelMedium, color = color)
            if (result.suggestions.isNotEmpty()) {
                Text(
                    " · " + result.suggestions.joinToString(" · "),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 2.dp),
                )
            }
        }
    }
}
