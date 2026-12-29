package com.keystore.app.data

import android.content.Context
import com.keystore.app.crypto.Crypto
import com.keystore.app.data.model.SecurityConfig
import kotlinx.serialization.json.Json
import java.io.File

/**
 * Raw persistence for the two on-disk artefacts, both in app-private internal
 * storage (other apps cannot read them; backups are disabled in the manifest):
 *
 *  - `security.json` — the [SecurityConfig] (salt + wrapped DEK). Safe as plaintext.
 *  - `vault.bin`     — the encrypted vault blob: `[12-byte IV][GCM ciphertext]`.
 *
 * This class knows nothing about encryption keys; it only moves bytes.
 */
class VaultStorage(context: Context) {

    private val json = Json { prettyPrint = false; ignoreUnknownKeys = true }
    private val dir: File = context.filesDir
    private val securityFile = File(dir, "security.json")
    private val vaultFile = File(dir, "vault.bin")

    fun hasSecurityConfig(): Boolean = securityFile.exists()

    fun readSecurityConfig(): SecurityConfig? {
        if (!securityFile.exists()) return null
        return json.decodeFromString(SecurityConfig.serializer(), securityFile.readText())
    }

    fun writeSecurityConfig(config: SecurityConfig) {
        writeAtomically(securityFile, json.encodeToString(SecurityConfig.serializer(), config).toByteArray())
    }

    fun hasVault(): Boolean = vaultFile.exists()

    fun readVaultBlob(): Crypto.Sealed? {
        if (!vaultFile.exists()) return null
        val bytes = vaultFile.readBytes()
        if (bytes.size <= Crypto.GCM_IV_BYTES) return null
        val iv = bytes.copyOfRange(0, Crypto.GCM_IV_BYTES)
        val ct = bytes.copyOfRange(Crypto.GCM_IV_BYTES, bytes.size)
        return Crypto.Sealed(iv, ct)
    }

    fun writeVaultBlob(sealed: Crypto.Sealed) {
        writeAtomically(vaultFile, sealed.iv + sealed.ct)
    }

    /** Delete everything — used by the "reset app" / wrong-attempt wipe path. */
    fun wipe() {
        securityFile.delete()
        vaultFile.delete()
    }

    /** Write to a temp file then rename so a crash mid-write never corrupts the vault. */
    private fun writeAtomically(target: File, bytes: ByteArray) {
        val tmp = File(target.parentFile, target.name + ".tmp")
        tmp.writeBytes(bytes)
        if (!tmp.renameTo(target)) {
            target.writeBytes(bytes)
            tmp.delete()
        }
    }
}
