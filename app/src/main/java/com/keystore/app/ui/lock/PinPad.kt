package com.keystore.app.ui.lock

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedIconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.background

private val KeySize = 72.dp

/**
 * The numeric keypad used to enter a PIN.
 *
 *   1 2 3
 *   4 5 6
 *   7 8 9
 *   ⌫ 0 [biometric]
 *
 * The bottom-right key shows a fingerprint when [onBiometric] is provided,
 * otherwise it's left empty to keep the grid aligned.
 */
@Composable
fun PinPad(
    onDigit: (Char) -> Unit,
    onBackspace: () -> Unit,
    onBiometric: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    Box(modifier, contentAlignment = Alignment.Center) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            listOf(
                listOf('1', '2', '3'),
                listOf('4', '5', '6'),
                listOf('7', '8', '9'),
            ).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                    row.forEach { d -> DigitKey(d, onDigit) }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                IconKey(Icons.AutoMirrored.Filled.Backspace, "Delete", onBackspace)
                DigitKey('0', onDigit)
                if (onBiometric != null) {
                    IconKey(Icons.Filled.Fingerprint, "Unlock with biometrics", onBiometric)
                } else {
                    Spacer(Modifier.size(KeySize))
                }
            }
        }
    }
}

@Composable
private fun DigitKey(digit: Char, onDigit: (Char) -> Unit) {
    TextButton(
        onClick = { onDigit(digit) },
        modifier = Modifier
            .size(KeySize)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceVariant),
    ) {
        Text(
            digit.toString(),
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun IconKey(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
) {
    OutlinedIconButton(
        onClick = onClick,
        modifier = Modifier.size(KeySize),
        border = BorderStroke(0.dp, Color.Transparent),
    ) {
        Icon(icon, contentDescription = contentDescription, tint = MaterialTheme.colorScheme.primary)
    }
}

/** A row of dots showing how many PIN digits have been entered. */
@Composable
fun PinDots(entered: Int, total: Int, modifier: Modifier = Modifier) {
    // When we know the PIN length, show exactly that many slots; otherwise grow
    // with what's typed (min 4 placeholders so the row doesn't look empty).
    val slots = if (total > 0) total else maxOf(entered, 4)
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        repeat(slots) { i ->
            Box(
                Modifier
                    .size(14.dp)
                    .clip(CircleShape)
                    .background(
                        if (i < entered) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
                    )
            )
        }
    }
}
