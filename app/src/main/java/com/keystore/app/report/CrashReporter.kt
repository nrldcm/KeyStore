package com.keystore.app.report

import android.content.Context
import android.os.Build
import com.keystore.app.BuildConfig
import java.io.File
import java.net.HttpURLConnection
import java.net.URLEncoder
import java.net.URL

/**
 * Opt-in crash reporting that sends ONLY a sanitized stack trace to a Telegram
 * bot — never any vault content or personal data.
 *
 * How it stays safe:
 *  - The report is built from the throwable's type and its [StackTraceElement]s
 *    (class, method, file, line) — none of which contain user secrets.
 *  - The exception *message* is included but run through [redact], which masks
 *    any long token-like run (base64/hex) that could conceivably be sensitive.
 *  - Nothing about the vault (entries, fields, keys, passwords) is ever read.
 *
 * Delivery is crash-safe: the uncaught handler only writes a small file locally
 * (the process is dying, so network is unreliable), and [sendPending] ships and
 * deletes those files on the next normal launch — but only if the user enabled
 * reporting and provided their own bot token + chat id.
 */
object CrashReporter {

    private const val DIR = "crashreports"
    private const val MAX_LEN = 3800 // Telegram message cap is 4096.

    private lateinit var dir: File

    fun install(context: Context) {
        dir = File(context.filesDir, DIR).apply { mkdirs() }
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            runCatching { writeReport(thread, throwable) }
            previous?.uncaughtException(thread, throwable)
        }
    }

    private fun writeReport(thread: Thread, throwable: Throwable) {
        val report = buildString {
            appendLine("KeyStore crash report")
            appendLine("app: ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
            appendLine("android: ${Build.VERSION.SDK_INT} · ${Build.MANUFACTURER} ${Build.MODEL}")
            appendLine("thread: ${thread.name}")
            appendLine()
            append(formatThrowable(throwable))
        }
        // Stable-ish unique name without Date/Random (avoids clashes cheaply).
        val name = "crash-${throwable.javaClass.simpleName}-${report.hashCode()}.txt"
        runCatching { File(dir, name).writeText(report.take(MAX_LEN)) }
    }

    /** Build a redacted trace: type + message + frames, following causes. */
    private fun formatThrowable(root: Throwable): String = buildString {
        var t: Throwable? = root
        var depth = 0
        while (t != null && depth < 5) {
            if (depth > 0) appendLine("Caused by:")
            appendLine("${t.javaClass.name}: ${redact(t.message ?: "")}")
            t.stackTrace.take(20).forEach { appendLine("    at $it") }
            t = t.cause
            depth++
        }
    }

    /** Mask long token-like runs that could carry secrets; keep readable text. */
    private fun redact(message: String): String =
        Regex("[A-Za-z0-9+/=_-]{16,}").replace(message, "[REDACTED]")

    fun hasPending(context: Context): Boolean =
        File(context.filesDir, DIR).listFiles()?.isNotEmpty() == true

    /**
     * Send any pending crash files to Telegram, then delete them.
     * No-op unless [enabled] and both [botToken] and [chatId] are set.
     */
    fun sendPending(context: Context, enabled: Boolean, botToken: String, chatId: String) {
        val folder = File(context.filesDir, DIR)
        val files = folder.listFiles()?.filter { it.isFile } ?: return
        if (files.isEmpty()) return
        if (!enabled || botToken.isBlank() || chatId.isBlank()) {
            // Cap retained reports so they don't accumulate forever while disabled.
            files.sortedBy { it.lastModified() }.dropLast(5).forEach { it.delete() }
            return
        }
        files.forEach { file ->
            val text = runCatching { file.readText() }.getOrNull() ?: return@forEach
            if (sendMessage(botToken, chatId, text)) file.delete()
        }
    }

    /** Send a one-off message (used by the "Send test report" button). */
    fun sendMessage(botToken: String, chatId: String, text: String): Boolean {
        return try {
            val url = URL("https://api.telegram.org/bot$botToken/sendMessage")
            val conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 10000
                readTimeout = 10000
                doOutput = true
                setRequestProperty("Content-Type", "application/x-www-form-urlencoded")
            }
            val body = "chat_id=${enc(chatId)}&disable_web_page_preview=true&text=${enc(text.take(MAX_LEN))}"
            conn.outputStream.use { it.write(body.toByteArray()) }
            val ok = conn.responseCode in 200..299
            conn.disconnect()
            ok
        } catch (e: Exception) {
            false
        }
    }

    private fun enc(s: String) = URLEncoder.encode(s, "UTF-8")
}
