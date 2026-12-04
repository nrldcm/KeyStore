package com.keystore.app.security

import com.keystore.app.crypto.Crypto
import com.keystore.app.crypto.KeystoreKeyManager
import com.keystore.app.data.AutoBackupManager
import com.keystore.app.data.ExportManager
import com.keystore.app.data.VaultStorage
import com.keystore.app.data.model.LockType
import com.keystore.app.data.model.SecurityConfig
import com.keystore.app.data.model.Vault
import com.keystore.app.data.model.VaultEntry
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.json.Json
import javax.crypto.Cipher
import javax.crypto.SecretKey

/**
 * The security brain of the app. Owns the in-memory Data Encryption Key and is
 * the ONLY place the decrypted vault exists. When locked, the DEK reference is
 * dropped and the vault state goes null, so a screenshot of memory (or the app
 * being backgrounded past the auto-lock timeout) exposes nothing usable.
 *
 * Nothing here blocks on the UI thread except cheap crypto; callers run unlock
 * and derivation off the main thread.
 */
class VaultManager(
    private val storage: VaultStorage,
    private val keystoreKeys: KeystoreKeyManager,
    private val exportManager: ExportManager,
    private val autoBackup: AutoBackupManager,
    private val clock: () -> Long,
    private val onVaultPersisted: (Vault) -> Unit = {},
    private val onWipe: () -> Unit = {},
) {

    private val json = Json { ignoreUnknownKeys = true }

    // Runtime-only secrets. Never persisted in the clear, never exposed to UI.
    private var dek: SecretKey? = null
    private var config: SecurityConfig? = null

    /** When true, every persist also refreshes the encrypted chunked backup. */
    var autoBackupEnabled: Boolean = true

    private val _vault = MutableStateFlow<Vault?>(null)
    val vault: StateFlow<Vault?> = _vault.asStateFlow()

    private val _unlocked = MutableStateFlow(false)
    val unlocked: StateFlow<Boolean> = _unlocked.asStateFlow()

    private val _initialized = MutableStateFlow(storage.hasSecurityConfig())
    /** Reactive: flips true after [setup], false after [wipeEverything]. */
    val initialized: StateFlow<Boolean> = _initialized.asStateFlow()

    fun isInitialized(): Boolean = storage.hasSecurityConfig()

    fun lockType(): LockType? = (config ?: storage.readSecurityConfig())?.lockType

    /** PIN digit count (0 when unknown or when a password is used). */
    fun pinLength(): Int = (config ?: storage.readSecurityConfig())?.pinLength ?: 0

    fun isBiometricEnabled(): Boolean =
        (config ?: storage.readSecurityConfig())?.biometricEnabled == true

    // ---- First-time setup ------------------------------------------------

    /** Create a brand-new vault protected by [secret]. Leaves the vault unlocked. */
    /**
     * Seal the password-derived DEK wrap with the hardware device key.
     * Returns the outer sealed blob and whether hardware wrapping succeeded
     * (falls back to no hardware layer if the Keystore is unavailable).
     */
    private fun sealWithDevice(inner: Crypto.Sealed): Pair<Crypto.Sealed, Boolean> = try {
        keystoreKeys.deviceEncrypt(inner.iv + inner.ct) to true
    } catch (e: Exception) {
        inner to false
    }

    /** Peel the hardware layer (if present) to recover the password-layer wrap. */
    private fun innerWrapFor(cfg: SecurityConfig): Crypto.Sealed {
        val outer = Crypto.Sealed(Crypto.unb64(cfg.passwordWrapIv), Crypto.unb64(cfg.passwordWrapCt))
        if (!cfg.hwWrapped) return outer
        val bytes = keystoreKeys.deviceDecrypt(outer)
        return Crypto.Sealed(
            bytes.copyOfRange(0, Crypto.GCM_IV_BYTES),
            bytes.copyOfRange(Crypto.GCM_IV_BYTES, bytes.size),
        )
    }

    private fun buildSecurityConfig(
        lockType: LockType,
        salt: ByteArray,
        dekBytes: ByteArray,
        secret: CharArray,
        base: SecurityConfig? = null,
    ): SecurityConfig {
        val kek = Crypto.deriveKey(secret, salt)
        val inner = Crypto.encrypt(kek, dekBytes)
        val (outer, hw) = sealWithDevice(inner)
        return (base ?: SecurityConfig(
            kdfSalt = "", kdfIterations = 0, passwordWrapIv = "", passwordWrapCt = "", createdAt = clock(),
        )).copy(
            lockType = lockType,
            pinLength = if (lockType == LockType.PIN) secret.size else 0,
            kdfSalt = Crypto.b64(salt),
            kdfIterations = Crypto.PBKDF2_ITERATIONS,
            passwordWrapIv = Crypto.b64(outer.iv),
            passwordWrapCt = Crypto.b64(outer.ct),
            hwWrapped = hw,
        )
    }

    fun setup(secret: CharArray, lockType: LockType) {
        val newDek = Crypto.randomKey()
        val salt = Crypto.randomBytes(Crypto.SALT_BYTES)
        val cfg = buildSecurityConfig(lockType, salt, newDek.encoded, secret)
        storage.writeSecurityConfig(cfg)
        config = cfg
        dek = newDek

        val empty = Vault()
        persistVault(empty)
        _vault.value = empty
        _unlocked.value = true
        _initialized.value = true
    }

    // ---- Unlock ----------------------------------------------------------

    enum class UnlockResult { SUCCESS, WRONG_SECRET, ERROR }

    fun unlockWithSecret(secret: CharArray): UnlockResult {
        val cfg = storage.readSecurityConfig() ?: return UnlockResult.ERROR
        return try {
            // Peel the hardware layer first (needs the device key + unlocked device).
            val inner = innerWrapFor(cfg)
            val kek = Crypto.deriveKey(secret, Crypto.unb64(cfg.kdfSalt), cfg.kdfIterations)
            val dekBytes = Crypto.decrypt(kek, inner)
            finishUnlock(cfg, Crypto.keyFromBytes(dekBytes))
            UnlockResult.SUCCESS
        } catch (e: javax.crypto.AEADBadTagException) {
            // Inner GCM tag mismatch == wrong PIN/password.
            UnlockResult.WRONG_SECRET
        } catch (e: Exception) {
            UnlockResult.ERROR
        }
    }

    /**
     * Verify [secret] against the stored lock WITHOUT changing state. Used to
     * gate destructive actions (e.g. resetting the app) behind the PIN/password
     * even while the vault is already unlocked.
     */
    fun verifySecret(secret: CharArray): Boolean {
        val cfg = config ?: storage.readSecurityConfig() ?: return false
        return try {
            val inner = innerWrapFor(cfg)
            val kek = Crypto.deriveKey(secret, Crypto.unb64(cfg.kdfSalt), cfg.kdfIterations)
            Crypto.decrypt(kek, inner)
            true
        } catch (e: Exception) {
            false
        }
    }

    /** Build the [Cipher] a BiometricPrompt must authorise before we can unlock. */
    fun biometricUnlockCipher(): Cipher? {
        val cfg = storage.readSecurityConfig() ?: return null
        if (!cfg.biometricEnabled || cfg.biometricWrapIv == null) return null
        return try {
            keystoreKeys.decryptCipher(Crypto.unb64(cfg.biometricWrapIv))
        } catch (e: Exception) {
            // The hardware key became unusable — typically because the user
            // changed their fingerprints or lock screen (which permanently
            // invalidates the key: KeyPermanentlyInvalidatedException), or the
            // Keystore rejected it (InvalidKeyException / KeyStoreException).
            // Initialising the Cipher throws here, BEFORE any biometric prompt,
            // so if we let it propagate the app crashes the moment the lock
            // screen auto-offers biometrics. Instead, self-heal: drop the dead
            // key and biometric config and fall back to PIN / password. The user
            // can re-enable biometric unlock from Settings, which mints a fresh key.
            runCatching { disableBiometric() }
            null
        }
    }

    /** Complete a biometric unlock once the prompt has authorised [cipher]. */
    fun completeBiometricUnlock(cipher: Cipher): UnlockResult {
        val cfg = storage.readSecurityConfig() ?: return UnlockResult.ERROR
        val wrapCt = cfg.biometricWrapCt ?: return UnlockResult.ERROR
        return try {
            val dekBytes = keystoreKeys.finishDecrypt(cipher, Crypto.unb64(wrapCt))
            finishUnlock(cfg, Crypto.keyFromBytes(dekBytes))
            UnlockResult.SUCCESS
        } catch (e: Exception) {
            UnlockResult.ERROR
        }
    }

    private fun finishUnlock(cfg: SecurityConfig, unlockedDek: SecretKey) {
        config = cfg
        dek = unlockedDek
        val blob = storage.readVaultBlob()
        val loaded = if (blob == null) {
            // The main vault file is missing (lost or corrupted). Silently rebuild
            // it from the on-device encrypted backup if one exists — this is the
            // only place that backup is ever used; there's no user-facing control.
            val recovered = runCatching {
                autoBackup.restore(unlockedDek)?.let {
                    json.decodeFromString(Vault.serializer(), it.decodeToString())
                }
            }.getOrNull()
            if (recovered != null) {
                persistVault(recovered)
                recovered
            } else {
                Vault()
            }
        } else {
            val plaintext = Crypto.decrypt(unlockedDek, blob)
            json.decodeFromString(Vault.serializer(), plaintext.decodeToString())
        }
        _vault.value = loaded
        _unlocked.value = true
    }

    fun lock() {
        dek = null
        _vault.value = null
        _unlocked.value = false
    }

    // ---- Biometric enable / disable (requires an unlocked vault) ----------

    /** Cipher to authorise before wrapping the DEK with the hardware key. */
    fun biometricEnableCipher(): Cipher {
        keystoreKeys.createKey()
        return keystoreKeys.encryptCipher()
    }

    fun completeBiometricEnable(cipher: Cipher) {
        val currentDek = dek ?: error("Vault is locked")
        val cfg = config ?: error("No config")
        val wrap = keystoreKeys.finishEncrypt(cipher, currentDek.encoded)
        val updated = cfg.copy(
            biometricEnabled = true,
            biometricWrapIv = Crypto.b64(wrap.iv),
            biometricWrapCt = Crypto.b64(wrap.ct),
        )
        storage.writeSecurityConfig(updated)
        config = updated
    }

    fun disableBiometric() {
        keystoreKeys.deleteKey()
        val cfg = config ?: storage.readSecurityConfig() ?: return
        val updated = cfg.copy(biometricEnabled = false, biometricWrapIv = null, biometricWrapCt = null)
        storage.writeSecurityConfig(updated)
        config = updated
    }

    // ---- Change PIN / password -------------------------------------------

    fun changeSecret(newSecret: CharArray, newLockType: LockType): Boolean {
        val currentDek = dek ?: return false
        val cfg = config ?: return false
        val salt = Crypto.randomBytes(Crypto.SALT_BYTES)
        val updated = buildSecurityConfig(newLockType, salt, currentDek.encoded, newSecret, base = cfg)
        storage.writeSecurityConfig(updated)
        config = updated
        return true
    }

    // ---- Vault mutations -------------------------------------------------

    fun saveEntry(entry: VaultEntry) {
        val current = _vault.value ?: return
        val now = clock()
        val stamped = if (current.entries.any { it.id == entry.id }) {
            entry.copy(updatedAt = now)
        } else {
            entry.copy(createdAt = now, updatedAt = now)
        }
        val updated = current.upsert(stamped)
        persistVault(updated)
        _vault.value = updated
    }

    fun deleteEntry(id: String) {
        val current = _vault.value ?: return
        val updated = current.delete(id)
        persistVault(updated)
        _vault.value = updated
    }

    /** Replace the whole vault (used by import / restore). Requires unlock. */
    fun replaceVault(vault: Vault) {
        if (dek == null) return
        persistVault(vault)
        _vault.value = vault
    }

    // ---- Export / import -------------------------------------------------

    fun exportCurrentVault(): ExportManager.ExportResult? {
        val current = _vault.value ?: return null
        return exportManager.export(current, clock())
    }

    fun importVault(bytes: ByteArray, recoveryKey: String): ExportManager.ImportOutcome =
        exportManager.import(bytes, recoveryKey)

    // ---- Danger zone -----------------------------------------------------

    fun wipeEverything() {
        keystoreKeys.deleteKey()
        keystoreKeys.deleteDeviceKey()
        storage.wipe()
        autoBackup.clear()
        runCatching { onWipe() }
        dek = null
        config = null
        _vault.value = null
        _unlocked.value = false
        _initialized.value = false
    }

    private fun persistVault(vault: Vault) {
        val key = dek ?: error("Vault is locked")
        val plaintext = json.encodeToString(Vault.serializer(), vault).toByteArray()
        storage.writeVaultBlob(Crypto.encrypt(key, plaintext))
        if (autoBackupEnabled) {
            runCatching { autoBackup.write(key, plaintext) }
        }
        runCatching { onVaultPersisted(vault) }
    }

    // ---- Encrypted chunked auto-backup -----------------------------------

    fun hasAutoBackup(): Boolean = autoBackup.hasBackup()

    fun setAutoBackup(enabled: Boolean) {
        autoBackupEnabled = enabled
        if (!enabled) {
            autoBackup.clear()
        } else {
            _vault.value?.let { v -> dek?.let { runCatching { autoBackup.write(it, json.encodeToString(Vault.serializer(), v).toByteArray()) } } }
        }
    }

    /** Restore the vault contents from the local encrypted chunks. Requires unlock. */
    fun restoreFromAutoBackup(): Boolean {
        val key = dek ?: return false
        val plaintext = autoBackup.restore(key) ?: return false
        return try {
            val restored = json.decodeFromString(Vault.serializer(), plaintext.decodeToString())
            persistVault(restored)
            _vault.value = restored
            true
        } catch (e: Exception) {
            false
        }
    }
}
