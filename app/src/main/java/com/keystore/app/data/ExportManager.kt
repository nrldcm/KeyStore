package com.keystore.app.data

import com.keystore.app.crypto.Crypto
import com.keystore.app.crypto.RecoveryKey
import com.keystore.app.data.model.ExportEnvelope
import com.keystore.app.data.model.Vault
import kotlinx.serialization.json.Json

/**
 * Turns a decrypted [Vault] into the "super secure" export file and back.
 *
 * The export is independent of the device: it is encrypted with a fresh key
 * derived from a newly generated recovery key (not from the user's PIN and not
 * from any hardware key), so it can be restored on a brand-new install as long
 * as the user still has that recovery key. Only the holder of the recovery key
 * can decrypt it.
 */
class ExportManager {

    private val json = Json { ignoreUnknownKeys = true }

    /** Result of an export: the file bytes to save + the one-time recovery key to show. */
    data class ExportResult(val bytes: ByteArray, val recoveryKey: String)

    /** Export protected by an app-generated one-time recovery key. */
    fun export(vault: Vault, nowMillis: Long): ExportResult {
        val recoveryKey = RecoveryKey.generate()
        val bytes = encryptVault(vault, RecoveryKey.normalize(recoveryKey), nowMillis)
        return ExportResult(bytes, recoveryKey)
    }

    /** Export protected by a passphrase the user chose. The user must remember it. */
    fun exportWithPassphrase(vault: Vault, passphrase: String, nowMillis: Long): ByteArray =
        encryptVault(vault, passphrase, nowMillis)

    private fun encryptVault(vault: Vault, secret: String, nowMillis: Long): ByteArray {
        val salt = Crypto.randomBytes(Crypto.SALT_BYTES)
        val kek = Crypto.deriveKey(secret.toCharArray(), salt)

        val plaintext = json.encodeToString(Vault.serializer(), vault).toByteArray()
        val sealed = Crypto.encrypt(kek, plaintext, aad = ExportEnvelope.MAGIC.toByteArray())

        val envelope = ExportEnvelope(
            kdfSalt = Crypto.b64(salt),
            kdfIterations = Crypto.PBKDF2_ITERATIONS,
            iv = Crypto.b64(sealed.iv),
            ciphertext = Crypto.b64(sealed.ct),
            createdAt = nowMillis,
        )
        return json.encodeToString(ExportEnvelope.serializer(), envelope).toByteArray()
    }

    sealed interface ImportOutcome {
        data class Success(val vault: Vault) : ImportOutcome
        data object BadFile : ImportOutcome
        data object WrongKey : ImportOutcome
    }

    fun import(fileBytes: ByteArray, recoveryKeyInput: String): ImportOutcome {
        val envelope = try {
            json.decodeFromString(ExportEnvelope.serializer(), fileBytes.decodeToString())
        } catch (e: Exception) {
            return ImportOutcome.BadFile
        }
        if (envelope.magic != ExportEnvelope.MAGIC) return ImportOutcome.BadFile

        val salt = Crypto.unb64(envelope.kdfSalt)
        val sealed = Crypto.Sealed(Crypto.unb64(envelope.iv), Crypto.unb64(envelope.ciphertext))
        val aad = ExportEnvelope.MAGIC.toByteArray()

        // The secret may be a user passphrase (used verbatim) or an app-generated
        // recovery key (normalised: dashes/spaces stripped, upper-cased). Try both.
        val candidates = listOf(recoveryKeyInput, RecoveryKey.normalize(recoveryKeyInput)).distinct()
        for (candidate in candidates) {
            try {
                val kek = Crypto.deriveKey(candidate.toCharArray(), salt, envelope.kdfIterations)
                val plaintext = Crypto.decrypt(kek, sealed, aad = aad)
                val vault = json.decodeFromString(Vault.serializer(), plaintext.decodeToString())
                return ImportOutcome.Success(vault)
            } catch (e: Exception) {
                // Try the next candidate; if all fail we report WrongKey below.
            }
        }
        return ImportOutcome.WrongKey
    }
}
