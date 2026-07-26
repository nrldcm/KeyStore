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
import com.keystore.app.report.CrashReporter
import com.keystore.app.security.VaultManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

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

        // Capture crashes locally; ship any pending sanitized reports on launch
        // (only if the user opted in and configured their Telegram bot).
        CrashReporter.install(this)
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            runCatching {
                val s = graph.settings.flow.first()
                // In-app settings take priority; fall back to any baked-in bot
                // (TELEGRAM_* build config). If a baked bot is present, reporting
                // is on by default (the developer configured it at build time).
                val token = s.telegramBotToken.ifBlank { BuildConfig.TELEGRAM_BOT_TOKEN }
                val chatId = s.telegramChatId.ifBlank { BuildConfig.TELEGRAM_CHAT_ID }
                val baked = BuildConfig.TELEGRAM_BOT_TOKEN.isNotBlank() && BuildConfig.TELEGRAM_CHAT_ID.isNotBlank()
                CrashReporter.sendPending(
                    this@KeyStoreApp,
                    enabled = s.crashReportsEnabled || baked,
                    botToken = token,
                    chatId = chatId,
                )
            }
        }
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
