package com.keystore.app.crypto

import android.os.Build
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.security.keystore.StrongBoxUnavailableException
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Manages a hardware-backed AES key held inside the Android Keystore and bound
 * to biometric authentication.
 *
 * This key is used to wrap (encrypt) the vault's Data Encryption Key so the DEK
 * can be recovered after a successful fingerprint / face unlock. The key itself:
 *  - never leaves the secure hardware (TEE or StrongBox when available),
 *  - requires user (biometric) authentication for every use,
 *  - is invalidated automatically if the device's biometric enrollment changes
 *    (e.g. someone adds a new fingerprint), and
 *  - requires the device to be unlocked.
 *
 * A [Cipher] initialised here is meant to be handed to a BiometricPrompt as a
 * CryptoObject; the crypto operation only completes after the user authenticates.
 */
class KeystoreKeyManager {

    companion object {
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val KEY_ALIAS = "keystore_biometric_dek_wrap_v1"
        private const val DEVICE_KEY_ALIAS = "keystore_device_dek_wrap_v1"
    }

    private fun keyStore(): KeyStore =
        KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }

    fun hasKey(): Boolean = keyStore().containsAlias(KEY_ALIAS)

    fun deleteKey() {
        val ks = keyStore()
        if (ks.containsAlias(KEY_ALIAS)) ks.deleteEntry(KEY_ALIAS)
    }

    /**
     * Create (or recreate) the biometric-bound key. Always deletes any previous
     * key first so a re-enable starts from a clean, uncompromised key.
     */
    fun createKey() {
        deleteKey()
        val builder = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .setUserAuthenticationRequired(true)
            .setInvalidatedByBiometricEnrollment(true)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            builder.setUnlockedDeviceRequired(true)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            // Require a strong biometric for each use, timeout 0 = per-operation auth.
            builder.setUserAuthenticationParameters(
                0,
                KeyProperties.AUTH_BIOMETRIC_STRONG
            )
        } else {
            @Suppress("DEPRECATION")
            builder.setUserAuthenticationValidityDurationSeconds(-1)
        }

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        // Prefer StrongBox (dedicated secure element) when the device has it.
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                builder.setIsStrongBoxBacked(true)
            }
            generator.init(builder.build())
            generator.generateKey()
        } catch (e: StrongBoxUnavailableException) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                builder.setIsStrongBoxBacked(false)
            }
            generator.init(builder.build())
            generator.generateKey()
        }
    }

    private fun secretKey(): SecretKey {
        val entry = keyStore().getKey(KEY_ALIAS, null)
            ?: throw IllegalStateException("Biometric key missing")
        return entry as SecretKey
    }

    /** Cipher for creating a new wrap of the DEK. Feed to BiometricPrompt, then [finishEncrypt]. */
    fun encryptCipher(): Cipher {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, secretKey())
        return cipher
    }

    /** Cipher for unwrapping the DEK. Feed to BiometricPrompt, then [finishDecrypt]. */
    fun decryptCipher(iv: ByteArray): Cipher {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, secretKey(), GCMParameterSpec(Crypto.GCM_TAG_BITS, iv))
        return cipher
    }

    fun finishEncrypt(cipher: Cipher, plaintext: ByteArray): Crypto.Sealed =
        Crypto.Sealed(cipher.iv, cipher.doFinal(plaintext))

    fun finishDecrypt(cipher: Cipher, ct: ByteArray): ByteArray = cipher.doFinal(ct)

    // ---- Device key: hardware binding for the PIN/password path -----------
    //
    // A non-exportable AES key that requires NO per-use auth (so unlock is
    // transparent) but only works while the device is unlocked. Used to add a
    // hardware layer over the password-derived DEK wrap, so a stolen
    // security.json/vault.bin can't be brute-forced off-device — the attacker
    // would also need this key, which never leaves the secure element.

    fun hasDeviceKey(): Boolean = keyStore().containsAlias(DEVICE_KEY_ALIAS)

    fun deleteDeviceKey() {
        val ks = keyStore()
        if (ks.containsAlias(DEVICE_KEY_ALIAS)) ks.deleteEntry(DEVICE_KEY_ALIAS)
    }

    private fun ensureDeviceKey(): SecretKey {
        (keyStore().getKey(DEVICE_KEY_ALIAS, null) as? SecretKey)?.let { return it }

        val builder = KeyGenParameterSpec.Builder(
            DEVICE_KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            builder.setUnlockedDeviceRequired(true)
        }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) builder.setIsStrongBoxBacked(true)
            generator.init(builder.build())
            generator.generateKey()
        } catch (e: StrongBoxUnavailableException) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) builder.setIsStrongBoxBacked(false)
            generator.init(builder.build())
            generator.generateKey()
        }
    }

    fun deviceEncrypt(plaintext: ByteArray): Crypto.Sealed {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, ensureDeviceKey())
        return Crypto.Sealed(cipher.iv, cipher.doFinal(plaintext))
    }

    fun deviceDecrypt(sealed: Crypto.Sealed): ByteArray {
        val key = keyStore().getKey(DEVICE_KEY_ALIAS, null) as SecretKey
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(Crypto.GCM_TAG_BITS, sealed.iv))
        return cipher.doFinal(sealed.ct)
    }
}
