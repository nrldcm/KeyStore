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
 * same on demand and keeps a timestamped copy.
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
            runCatching { write(Uri.parse(s.backupFolderUri), LATEST_NAME, bytes, overwrite = true) }
        }
    }

    /** Manual "Force backup now". Writes a timestamped file. */
    suspend fun forceBackup(vault: Vault): BackupResult {
        val s = settings.flow.first()
        val folder = s.backupFolderUri ?: return BackupResult.NoFolder
        val pw = backupKeyStore.readPassphrase() ?: return BackupResult.NoMasterPassword
        return try {
            val now = clock()
            val bytes = exportManager.exportWithPassphrase(vault, pw, now)
            val name = "keystore-backup-${stamp(now)}.ksvault"
            withContext(Dispatchers.IO) {
                write(Uri.parse(folder), name, bytes, overwrite = false)
                // Also refresh the "latest" pointer so restore is easy.
                write(Uri.parse(folder), LATEST_NAME, bytes, overwrite = true)
            }
            BackupResult.Success(name)
        } catch (e: Exception) {
            BackupResult.Error(e.message ?: "Backup failed")
        }
    }

    private fun write(treeUri: Uri, name: String, bytes: ByteArray, overwrite: Boolean) {
        val tree = DocumentFile.fromTreeUri(context, treeUri)
            ?: throw IllegalStateException("Backup folder is not accessible")
        val existing = tree.findFile(name)
        val target = when {
            existing != null && overwrite -> existing
            existing != null -> existing // same name: overwrite content anyway
            else -> tree.createFile("application/octet-stream", name)
                ?: throw IllegalStateException("Could not create backup file")
        }
        context.contentResolver.openOutputStream(target.uri, "wt")?.use { it.write(bytes) }
            ?: throw IllegalStateException("Could not open backup file for writing")
    }

    private fun stamp(millis: Long): String =
        java.text.SimpleDateFormat("yyyyMMdd-HHmmss", java.util.Locale.US).format(java.util.Date(millis))

    companion object {
        private const val LATEST_NAME = "keystore-backup-latest.ksvault"
    }
}
