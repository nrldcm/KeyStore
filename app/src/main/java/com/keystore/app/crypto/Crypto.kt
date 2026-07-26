package com.keystore.app.crypto

import android.util.Base64
import java.security.SecureRandom
import java.security.spec.KeySpec
import javax.crypto.Cipher
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * Low level cryptographic primitives used across the app.
 *
 * Design choices, all aimed at "not easily hackable":
 *  - Symmetric encryption is AES-256 in GCM mode (authenticated encryption:
 *    tampering is detected, not silently decrypted to garbage).
 *  - Key derivation from a human secret (PIN / password) uses PBKDF2-HMAC-SHA512
 *    with a high, tunable iteration count and a random per-vault salt, so a
 *    stolen vault file cannot be brute forced cheaply.
 *  - All randomness comes from [SecureRandom] (the platform CSPRNG).
 *
 * The Data Encryption Key (DEK) that actually encrypts the vault is a random
 * 256-bit key. The user's PIN/password never encrypts the vault directly; it
 * only unwraps the DEK. This lets the same vault be unlocked by several
 * independent factors (password, biometric, recovery key) without re-encrypting
 * everything, and lets the user change their PIN without touching the vault.
 */
object Crypto {

    const val AES = "AES"
    private const val AES_GCM = "AES/GCM/NoPadding"
    private const val PBKDF2 = "PBKDF2WithHmacSHA512"

    const val GCM_TAG_BITS = 128
    const val GCM_IV_BYTES = 12
    const val SALT_BYTES = 16
    const val KEY_BYTES = 32 // AES-256

    /**
     * PBKDF2 iteration count. 210k for HMAC-SHA512 follows current OWASP
     * password-storage guidance. Stored alongside the salt so it can be raised
     * for future vaults without breaking old ones.
     */
    const val PBKDF2_ITERATIONS = 210_000

    private val rng = SecureRandom()

    fun randomBytes(size: Int): ByteArray = ByteArray(size).also { rng.nextBytes(it) }

    fun randomKey(): SecretKey = SecretKeySpec(randomBytes(KEY_BYTES), AES)

    fun keyFromBytes(bytes: ByteArray): SecretKey = SecretKeySpec(bytes, AES)

    /** Derive a 256-bit AES key from a user secret. [secret] is wiped by the caller. */
    fun deriveKey(secret: CharArray, salt: ByteArray, iterations: Int = PBKDF2_ITERATIONS): SecretKey {
        val spec: KeySpec = PBEKeySpec(secret, salt, iterations, KEY_BYTES * 8)
        val factory = SecretKeyFactory.getInstance(PBKDF2)
        val keyBytes = factory.generateSecret(spec).encoded
        try {
            return SecretKeySpec(keyBytes, AES)
        } finally {
            keyBytes.fill(0)
            spec.clearPassword()
        }
    }

    /** Encrypt with a fresh random IV. Result carries the IV with the ciphertext. */
    fun encrypt(key: SecretKey, plaintext: ByteArray, aad: ByteArray? = null): Sealed {
        val iv = randomBytes(GCM_IV_BYTES)
        val cipher = Cipher.getInstance(AES_GCM)
        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
        aad?.let { cipher.updateAAD(it) }
        val ct = cipher.doFinal(plaintext)
        return Sealed(iv, ct)
    }

    fun decrypt(key: SecretKey, sealed: Sealed, aad: ByteArray? = null): ByteArray {
        val cipher = Cipher.getInstance(AES_GCM)
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, sealed.iv))
        aad?.let { cipher.updateAAD(it) }
        return cipher.doFinal(sealed.ct)
    }

    fun b64(bytes: ByteArray): String = Base64.encodeToString(bytes, Base64.NO_WRAP)

    fun unb64(s: String): ByteArray = Base64.decode(s, Base64.NO_WRAP)

    /** IV + ciphertext (GCM tag is appended to ct by the provider). */
    data class Sealed(val iv: ByteArray, val ct: ByteArray) {
        override fun equals(other: Any?): Boolean {
            if (this === other) return true
            if (other !is Sealed) return false
            return iv.contentEquals(other.iv) && ct.contentEquals(other.ct)
        }

        override fun hashCode(): Int = 31 * iv.contentHashCode() + ct.contentHashCode()
    }
}
