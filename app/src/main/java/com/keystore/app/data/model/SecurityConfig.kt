package com.keystore.app.data.model

import kotlinx.serialization.Serializable

enum class LockType { PIN, PASSWORD }

/**
 * Persisted (plaintext-safe) security metadata. None of these fields reveal the
 * vault contents or the DEK:
 *  - [kdfSalt] / [kdfIterations] parameterise the PBKDF2 derivation of the KEK.
 *  - The `passwordWrap*` fields are the DEK encrypted under the PIN/password KEK.
 *  - The `biometricWrap*` fields are the DEK encrypted under the hardware key.
 *
 * Stored as JSON in app-private storage.
 */
@Serializable
data class SecurityConfig(
    val version: Int = 1,
    val lockType: LockType = LockType.PIN,
    // Digit count of a PIN lock (0 for a password, or an older config). Lets the
    // lock screen auto-submit once the entered PIN reaches this length. This is
    // low-value metadata — the dots on any PIN screen already reveal the length.
    val pinLength: Int = 0,
    val kdfSalt: String,
    val kdfIterations: Int,
    // DEK wrapped by the password/PIN-derived key. When [hwWrapped] is true this
    // ciphertext is additionally sealed by a hardware Keystore device key, so the
    // wrap can't be brute-forced off-device.
    val passwordWrapIv: String,
    val passwordWrapCt: String,
    val hwWrapped: Boolean = false,
    // DEK wrapped by the biometric hardware key (present only when enabled).
    val biometricEnabled: Boolean = false,
    val biometricWrapIv: String? = null,
    val biometricWrapCt: String? = null,
    val createdAt: Long = 0L,
)

/**
 * On-disk envelope for an exported vault. This is the "super secure file" the
 * user saves to Drive / email. It is decryptable ONLY with the recovery key
 * shown at export time. Everything here except the ciphertext is public.
 */
@Serializable
data class ExportEnvelope(
    val magic: String = MAGIC,
    val format: Int = 1,
    val kdfSalt: String,
    val kdfIterations: Int,
    val iv: String,
    val ciphertext: String,
    val createdAt: Long = 0L,
) {
    companion object {
        const val MAGIC = "KEYSTORE_VAULT_EXPORT"
    }
}
