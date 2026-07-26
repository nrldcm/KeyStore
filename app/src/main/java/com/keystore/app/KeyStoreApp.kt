package com.keystore.app

import android.app.Application
import com.keystore.app.crypto.KeystoreKeyManager
import com.keystore.app.crypto.BackupKeyStore
import com.keystore.app.data.AppSettings
import com.keystore.app.data.AutoBackupManager
import com.keystore.app.data.CloudBackupManager
import com.keystore.app.data.ExportManager
import com.keystore.app.data.VaultStorage
import com.keystore.app.logo.LogoRepository
import com.keystore.app.security.VaultManager

/**
 * Simple hand-rolled dependency graph. No DI framework needed for an app this
 * size; everything is wired here and reached through [KeyStoreApp.graph].
 */
class KeyStoreApp : Application() {

    lateinit var graph: AppGraph
        private set

    override fun onCreate() {
        super.onCreate()
        graph = AppGraph(this)
    }
}

class AppGraph(app: Application) {
    val settings = AppSettings(app)
    val logoRepository = LogoRepository(app)

    private val storage = VaultStorage(app)
    private val keystoreKeys = KeystoreKeyManager()
    private val exportManager = ExportManager()
    private val autoBackupManager = AutoBackupManager(app)
    private val backupKeyStore = BackupKeyStore(app)

    val cloudBackupManager = CloudBackupManager(
        context = app,
        settings = settings,
        exportManager = exportManager,
        backupKeyStore = backupKeyStore,
        clock = { System.currentTimeMillis() },
    )

    val vaultManager = VaultManager(
        storage = storage,
        keystoreKeys = keystoreKeys,
        exportManager = exportManager,
        autoBackup = autoBackupManager,
        clock = { System.currentTimeMillis() },
        onVaultPersisted = { vault -> cloudBackupManager.onVaultChanged(vault) },
        onWipe = { cloudBackupManager.clearMasterPassword() },
    )
}
