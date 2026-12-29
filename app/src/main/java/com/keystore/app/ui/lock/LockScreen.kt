package com.keystore.app.ui.lock

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import com.keystore.app.data.model.LockType
import com.keystore.app.security.BiometricAuth
import com.keystore.app.security.VaultManager
import com.keystore.app.ui.rememberGraph
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun LockScreen() {
    val graph = rememberGraph()
    val manager = graph.vaultManager
    val context = LocalContext.current
    val activity = context as? FragmentActivity
    val scope = rememberCoroutineScope()

    val lockType = remember { manager.lockType() ?: LockType.PIN }
    val pinLength = remember { manager.pinLength() }
    val biometricEnabled = remember {
        manager.isBiometricEnabled() && activity != null && BiometricAuth.isAvailable(activity)
    }

    var secret by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var working by remember { mutableStateOf(false) }
    var attemptsLeft by remember { mutableStateOf<Int?>(null) }

    fun handleWrong() {
        scope.launch {
            val s = graph.settings.flow.first()
            val newCount = s.failedAttempts + 1
            graph.settings.setFailedAttempts(newCount)
            if (s.wipeOnMaxFailures) {
                val remaining = s.maxFailures - newCount
                if (remaining <= 0) {
                    manager.wipeEverything()
                    return@launch
                }
                attemptsLeft = remaining
            }
            error = "Wrong ${if (lockType == LockType.PIN) "PIN" else "password"}"
        }
    }

    fun attemptUnlock() {
        if (secret.isEmpty() || working) return
        working = true
        scope.launch {
            val result = withContext(Dispatchers.Default) {
                manager.unlockWithSecret(secret.toCharArray())
            }
            working = false
            when (result) {
                VaultManager.UnlockResult.SUCCESS -> {
                    graph.settings.setFailedAttempts(0)
                    // unlocked flow flips → RootScreen swaps us out.
                }
                VaultManager.UnlockResult.WRONG_SECRET -> {
                    secret = ""
                    handleWrong()
                }
                VaultManager.UnlockResult.ERROR -> {
                    secret = ""
                    error = "Could not unlock. Try again."
                }
            }
        }
    }

    fun promptBiometric() {
        if (activity == null) return
        // Building the cipher touches the hardware key; never let a Keystore
        // failure crash the lock screen — just fall back to PIN / password.
        val cipher = runCatching { manager.biometricUnlockCipher() }.getOrNull() ?: return
        BiometricAuth.authenticate(
            activity = activity,
            cipher = cipher,
            title = "Unlock KeyStore",
            subtitle = "Use your fingerprint or face",
            onSuccess = { authorised ->
                val result = manager.completeBiometricUnlock(authorised)
                if (result == VaultManager.UnlockResult.SUCCESS) {
                    scope.launch { graph.settings.setFailedAttempts(0) }
                } else {
                    error = "Biometric unlock failed. Use your PIN / password."
                }
            },
            onError = { error = it },
            onCancel = { },
        )
    }

    // Biometric unlock is NOT auto-triggered on open — the user taps the
    // fingerprint key (PIN mode) or the "Unlock with biometrics" button
    // (password mode) when they want it. This keeps opening the app predictable
    // and avoids prompting the hardware key before the user asks.

    // For a PIN, submit automatically the instant the known number of digits is
    // entered — no "OK" key needed, matching a phone-style keypad.
    LaunchedEffect(secret) {
        if (lockType == LockType.PIN && pinLength > 0 && secret.length == pinLength && !working) {
            attemptUnlock()
        }
    }

    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            Icons.Filled.Shield,
            contentDescription = null,
            modifier = Modifier.height(56.dp),
            tint = MaterialTheme.colorScheme.primary,
        )
        Spacer(Modifier.height(12.dp))
        Text("KeyStore is locked", style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(6.dp))
        Text(
            if (lockType == LockType.PIN) "Enter your PIN" else "Enter your password",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(24.dp))

        if (lockType == LockType.PIN) {
            PinUnlock(
                secret = secret,
                pinLength = pinLength,
                working = working,
                biometric = if (biometricEnabled) ({ promptBiometric() }) else null,
                onDigit = { d ->
                    if (!working && (pinLength == 0 || secret.length < pinLength)) {
                        secret += d
                        error = null
                    }
                },
                onBackspace = { if (secret.isNotEmpty()) secret = secret.dropLast(1) },
            )
        } else {
            OutlinedTextField(
                value = secret,
                onValueChange = { secret = it; error = null },
                label = { Text("Password") },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                isError = error != null,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Password,
                    imeAction = ImeAction.Done,
                ),
                keyboardActions = KeyboardActions(onDone = { attemptUnlock() }),
                modifier = Modifier.fillMaxWidth(),
            )
        }

        if (error != null) {
            Spacer(Modifier.height(10.dp))
            Text(error!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }
        if (attemptsLeft != null) {
            Spacer(Modifier.height(4.dp))
            Text(
                "$attemptsLeft attempt(s) left before the vault is wiped",
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.labelMedium,
            )
        }

        // PIN with an unknown length (older vault) has no auto-submit, so give it
        // an explicit button. Known-length PINs submit on the last digit.
        val needsManualPinButton = lockType == LockType.PIN && pinLength == 0
        if (lockType == LockType.PASSWORD || needsManualPinButton) {
            Spacer(Modifier.height(20.dp))
            Button(
                onClick = { attemptUnlock() },
                enabled = !working && secret.isNotEmpty(),
                modifier = Modifier.fillMaxWidth(),
            ) {
                if (working) CircularProgressIndicator(Modifier.height(20.dp), strokeWidth = 2.dp)
                else Text("Unlock")
            }
        }

        // Password mode keeps a separate biometric button (the keypad already
        // carries a fingerprint key for PIN mode).
        if (biometricEnabled && lockType == LockType.PASSWORD) {
            Spacer(Modifier.height(12.dp))
            OutlinedButton(onClick = { promptBiometric() }, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Filled.Fingerprint, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Unlock with biometrics")
            }
        }
    }
}

@Composable
private fun PinUnlock(
    secret: String,
    pinLength: Int,
    working: Boolean,
    biometric: (() -> Unit)?,
    onDigit: (Char) -> Unit,
    onBackspace: () -> Unit,
) {
    PinDots(entered = secret.length, total = pinLength)
    Spacer(Modifier.height(28.dp))
    PinPad(
        onDigit = onDigit,
        onBackspace = onBackspace,
        onBiometric = biometric,
    )
    if (working) {
        Spacer(Modifier.height(16.dp))
        CircularProgressIndicator(Modifier.height(22.dp), strokeWidth = 2.dp)
    }
}
