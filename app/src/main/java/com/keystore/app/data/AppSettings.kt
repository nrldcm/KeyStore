package com.keystore.app.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "keystore_settings")

/**
 * Non-secret user preferences (safe to store unencrypted). These are the knobs
 * behind the "super secure" behaviours: auto-lock, screenshot blocking,
 * clipboard auto-clear, and wipe-after-too-many-wrong-attempts.
 */
class AppSettings(private val context: Context) {

    private object Keys {
        val autoLockMillis = longPreferencesKey("auto_lock_millis")
        val blockScreenshots = booleanPreferencesKey("block_screenshots")
        val clipboardClearSeconds = intPreferencesKey("clipboard_clear_seconds")
        val wipeOnMaxFailures = booleanPreferencesKey("wipe_on_max_failures")
        val maxFailures = intPreferencesKey("max_failures")
        val failedAttempts = intPreferencesKey("failed_attempts")
        val fetchLogosOnline = booleanPreferencesKey("fetch_logos_online")
        val autoBackupEnabled = booleanPreferencesKey("auto_backup_enabled")
        val backupFolderUri = stringPreferencesKey("backup_folder_uri")
        val autoCloudBackup = booleanPreferencesKey("auto_cloud_backup")
        val crashReportsEnabled = booleanPreferencesKey("crash_reports_enabled")
        val telegramBotToken = stringPreferencesKey("telegram_bot_token")
        val telegramChatId = stringPreferencesKey("telegram_chat_id")
        val blockOnInsecureDevice = booleanPreferencesKey("block_on_insecure_device")
        val themeMode = stringPreferencesKey("theme_mode")
        val vaultView = stringPreferencesKey("vault_view")
    }

    data class Settings(
        val autoLockMillis: Long = 60_000L,
        val blockScreenshots: Boolean = true,
        val clipboardClearSeconds: Int = 30,
        val wipeOnMaxFailures: Boolean = false,
        val maxFailures: Int = 10,
        val failedAttempts: Int = 0,
        // Logos: when a website is entered, fetch its favicon if we don't already
        // have it, then fall back to the letter icon. On by default; can be turned
        // off in Settings for fully-offline use.
        val fetchLogosOnline: Boolean = true,
        // Auto-backup to encrypted, app-private chunks after every change.
        val autoBackupEnabled: Boolean = true,
        // Chosen backup folder (SAF tree URI) — can be Google Drive, Dropbox, local, etc.
        val backupFolderUri: String? = null,
        // Automatically write an encrypted backup to that folder after every change.
        val autoCloudBackup: Boolean = false,
        // Opt-in crash reporting: sends ONLY sanitized stack traces to a Telegram bot.
        val crashReportsEnabled: Boolean = false,
        val telegramBotToken: String = "",
        val telegramChatId: String = "",
        // Block unlocking when Developer Options / USB debugging / root / debugger
        // are detected (enforced in release builds only).
        val blockOnInsecureDevice: Boolean = true,
        // Theme: "system", "light", or "dark". Defaults to system so it follows
        // the phone's day/night mode automatically.
        val themeMode: String = "system",
        // Vault list layout: "cards" (roomy cards) or "list" (compact rows).
        val vaultView: String = "cards",
    )

    val flow: Flow<Settings> = context.dataStore.data.map { p ->
        Settings(
            autoLockMillis = p[Keys.autoLockMillis] ?: 60_000L,
            blockScreenshots = p[Keys.blockScreenshots] ?: true,
            clipboardClearSeconds = p[Keys.clipboardClearSeconds] ?: 30,
            wipeOnMaxFailures = p[Keys.wipeOnMaxFailures] ?: false,
            maxFailures = p[Keys.maxFailures] ?: 10,
            failedAttempts = p[Keys.failedAttempts] ?: 0,
            fetchLogosOnline = p[Keys.fetchLogosOnline] ?: true,
            autoBackupEnabled = p[Keys.autoBackupEnabled] ?: true,
            backupFolderUri = p[Keys.backupFolderUri],
            autoCloudBackup = p[Keys.autoCloudBackup] ?: false,
            crashReportsEnabled = p[Keys.crashReportsEnabled] ?: false,
            telegramBotToken = p[Keys.telegramBotToken] ?: "",
            telegramChatId = p[Keys.telegramChatId] ?: "",
            blockOnInsecureDevice = p[Keys.blockOnInsecureDevice] ?: true,
            themeMode = p[Keys.themeMode] ?: "system",
            vaultView = p[Keys.vaultView] ?: "cards",
        )
    }

    suspend fun setAutoLockMillis(value: Long) = edit { it[Keys.autoLockMillis] = value }
    suspend fun setBlockScreenshots(value: Boolean) = edit { it[Keys.blockScreenshots] = value }
    suspend fun setClipboardClearSeconds(value: Int) = edit { it[Keys.clipboardClearSeconds] = value }
    suspend fun setWipeOnMaxFailures(value: Boolean) = edit { it[Keys.wipeOnMaxFailures] = value }
    suspend fun setMaxFailures(value: Int) = edit { it[Keys.maxFailures] = value }

    suspend fun setFailedAttempts(value: Int) = edit { it[Keys.failedAttempts] = value }
    suspend fun setFetchLogosOnline(value: Boolean) = edit { it[Keys.fetchLogosOnline] = value }
    suspend fun setAutoBackupEnabled(value: Boolean) = edit { it[Keys.autoBackupEnabled] = value }
    suspend fun setAutoCloudBackup(value: Boolean) = edit { it[Keys.autoCloudBackup] = value }
    suspend fun setBackupFolderUri(value: String?) = edit {
        if (value == null) it.remove(Keys.backupFolderUri) else it[Keys.backupFolderUri] = value
    }
    suspend fun setCrashReportsEnabled(value: Boolean) = edit { it[Keys.crashReportsEnabled] = value }
    suspend fun setTelegramBotToken(value: String) = edit { it[Keys.telegramBotToken] = value }
    suspend fun setTelegramChatId(value: String) = edit { it[Keys.telegramChatId] = value }
    suspend fun setBlockOnInsecureDevice(value: Boolean) = edit { it[Keys.blockOnInsecureDevice] = value }
    suspend fun setThemeMode(value: String) = edit { it[Keys.themeMode] = value }
    suspend fun setVaultView(value: String) = edit { it[Keys.vaultView] = value }

    private suspend fun edit(block: suspend (androidx.datastore.preferences.core.MutablePreferences) -> Unit) {
        context.dataStore.edit(block)
    }
}
