package com.keystore.app.data

import android.content.Context
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import com.keystore.app.crypto.BackupKeyStore
import com.keystore.app.data.model.Vault
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Backs the encrypted vault up to a folder the user chooses through the system
 * file picker — which can be Google Drive, Dropbox, an SD card, or local
 * storage, since all of those expose themselves as document providers.
 *
 * Every backup is encrypted with the user's master backup password (via
 * [ExportManager]) before it leaves app storage, so the destination folder only
 * ever sees ciphertext. Automatic backups reuse the keystore-wrapped password so
 * they can run unattended after a change; the "Force backup" action does the
 * same on demand. Both write to ONE fixed-name file that is overwritten every
 * time, so there is never any doubt about which backup is the latest.
 */
class CloudBackupManager(
    private val context: Context,
    private val settings: AppSettings,
    private val exportManager: ExportManager,
    private val backupKeyStore: BackupKeyStore,
    private val clock: () -> Long,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val hasMasterPassword: Boolean get() = backupKeyStore.isConfigured()

    fun setMasterPassword(password: String) = backupKeyStore.configure(password)

    fun clearMasterPassword() = backupKeyStore.clear()

    /** Build encrypted export bytes using the master password. Null if unset. */
    fun buildExportBytes(vault: Vault): ByteArray? {
        val pw = backupKeyStore.readPassphrase() ?: return null
        return exportManager.exportWithPassphrase(vault, pw, clock())
    }

    sealed interface BackupResult {
        data class Success(val fileName: String) : BackupResult
        data object NoMasterPassword : BackupResult
        data object NoFolder : BackupResult
        data class Error(val message: String) : BackupResult
    }

    /** Fire-and-forget auto backup after a vault change (respects settings). */
    fun onVaultChanged(vault: Vault) {
        scope.launch {
            val s = settings.flow.first()
            if (!s.autoCloudBackup || s.backupFolderUri == null) return@launch
            val pw = backupKeyStore.readPassphrase() ?: return@launch
            val bytes = exportManager.exportWithPassphrase(vault, pw, clock())
            runCatching { write(Uri.parse(s.backupFolderUri), BACKUP_NAME, bytes) }
        }
    }

    /** Manual "Force backup now". Overwrites the single backup file. */
    suspend fun forceBackup(vault: Vault): BackupResult {
        val s = settings.flow.first()
        val folder = s.backupFolderUri ?: return BackupResult.NoFolder
        val pw = backupKeyStore.readPassphrase() ?: return BackupResult.NoMasterPassword
        return try {
            val bytes = exportManager.exportWithPassphrase(vault, pw, clock())
            withContext(Dispatchers.IO) {
                write(Uri.parse(folder), BACKUP_NAME, bytes)
            }
            BackupResult.Success(BACKUP_NAME)
        } catch (e: Exception) {
            BackupResult.Error(e.message ?: "Backup failed")
        }
    }

    /**
     * Writes [bytes] to a single fixed-name file inside the chosen folder,
     * overwriting whatever was there before. If the file already exists we reuse
     * it (instead of letting the provider create a "name (1)" duplicate), so the
     * user always sees exactly one backup with the same name.
     */
    private fun write(treeUri: Uri, name: String, bytes: ByteArray) {
        val tree = DocumentFile.fromTreeUri(context, treeUri)
            ?: throw IllegalStateException("Backup folder is not accessible")
        val target = tree.findFile(name)
            ?: tree.createFile("application/octet-stream", name)
            ?: throw IllegalStateException("Could not create backup file")
        // "wt" truncates, so the previous contents are fully replaced.
        context.contentResolver.openOutputStream(target.uri, "wt")?.use { it.write(bytes) }
            ?: throw IllegalStateException("Could not open backup file for writing")
    }

    companion object {
        // One fixed name, no timestamp — always overwritten in place.
        private const val BACKUP_NAME = "KeyStore-backup.ksvault"
    }
}
