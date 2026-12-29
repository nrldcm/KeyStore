package com.keystore.app.crypto

import android.content.Context
import android.os.Build
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.io.File
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Securely stores the user's backup passphrase so automatic backups can run
 * without prompting for it each time.
 *
 * The passphrase is encrypted with a hardware-backed Android Keystore key that:
 *  - never leaves secure hardware and is not exportable,
 *  - requires the device to be unlocked to use (API 28+), and
 *  - does NOT require per-use biometric auth (so background/auto backup works).
 *
 * The trade-off is explicit and matches the feature the user asked for: the
 * device can re-encrypt backups on its own, while the plaintext passphrase is
 * never written to disk and an attacker with only the files (not an unlocked
 * device) cannot recover it. Restoring on another device still needs the
 * passphrase the user set.
 */
class BackupKeyStore(context: Context) {

    companion object {
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val KEY_ALIAS = "keystore_backup_pw_wrap_v1"
    }

    private val blobFile = File(context.filesDir, "backup_pw.bin")

    private fun keyStore(): KeyStore =
        KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }

    fun isConfigured(): Boolean = blobFile.exists() && keyStore().containsAlias(KEY_ALIAS)

    private fun ensureKey(): SecretKey {
        val ks = keyStore()
        (ks.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }

        val builder = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            builder.setUnlockedDeviceRequired(true)
        }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        generator.init(builder.build())
        return generator.generateKey()
    }

    fun configure(passphrase: String) {
        val key = ensureKey()
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key)
        val ct = cipher.doFinal(passphrase.toByteArray())
        blobFile.writeBytes(cipher.iv + ct)
    }

    fun readPassphrase(): String? {
        if (!isConfigured()) return null
        return try {
            val key = keyStore().getKey(KEY_ALIAS, null) as SecretKey
            val bytes = blobFile.readBytes()
            val iv = bytes.copyOfRange(0, Crypto.GCM_IV_BYTES)
            val ct = bytes.copyOfRange(Crypto.GCM_IV_BYTES, bytes.size)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(Crypto.GCM_TAG_BITS, iv))
            cipher.doFinal(ct).decodeToString()
        } catch (e: Exception) {
            null
        }
    }

    fun clear() {
        blobFile.delete()
        val ks = keyStore()
        if (ks.containsAlias(KEY_ALIAS)) ks.deleteEntry(KEY_ALIAS)
    }
}
