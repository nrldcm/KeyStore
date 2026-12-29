package com.keystore.app.logo

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/**
 * Fetches and caches service favicons — but ONLY when the user has explicitly
 * enabled online logos in Settings. Everything is cached to app-private storage
 * so a logo is fetched at most once per service, and never re-requested.
 *
 * Network is touched exclusively here; every call is gated by [allowNetwork],
 * which the caller wires to the `fetchLogosOnline` setting. With it off, this
 * class only ever returns already-cached bitmaps.
 */
class LogoRepository(context: Context) {

    private val cacheDir = File(context.filesDir, "logos").apply { mkdirs() }
    private val memory = HashMap<String, Bitmap?>()

    private fun fileFor(domain: String) = File(cacheDir, domain.replace('/', '_') + ".png")

    /** Reduce anything (a full URL, "www.", a path) to a bare registrable host. */
    private fun normalizeHost(raw: String): String? {
        val host = raw.trim().lowercase()
            .removePrefix("https://").removePrefix("http://").removePrefix("www.")
            .substringBefore('/').substringBefore('?').substringBefore(':')
        return host.takeIf { it.isNotBlank() && it.contains('.') }
    }

    suspend fun logo(rawDomain: String?, allowNetwork: Boolean): Bitmap? {
        if (rawDomain.isNullOrBlank()) return null
        val domain = normalizeHost(rawDomain) ?: return null
        memory[domain]?.let { return it }

        val cached = fileFor(domain)
        if (cached.exists()) {
            val bmp = runCatching { BitmapFactory.decodeFile(cached.absolutePath) }.getOrNull()
            memory[domain] = bmp
            return bmp
        }
        if (!allowNetwork) return null

        val fetched = withContext(Dispatchers.IO) { download(domain) }
        if (fetched != null) {
            runCatching {
                cached.outputStream().use { fetched.compress(Bitmap.CompressFormat.PNG, 100, it) }
            }
            memory[domain] = fetched
        }
        return fetched
    }

    private fun download(domain: String): Bitmap? {
        val sources = listOf(
            "https://icons.duckduckgo.com/ip3/$domain.ico",
            "https://www.google.com/s2/favicons?sz=128&domain=$domain",
        )
        for (src in sources) {
            val bmp = runCatching { httpBitmap(src) }.getOrNull()
            if (bmp != null && bmp.width > 8) return bmp
        }
        return null
    }

    private fun httpBitmap(urlStr: String): Bitmap? {
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            connectTimeout = 8000
            readTimeout = 8000
            requestMethod = "GET"
            instanceFollowRedirects = true
        }
        return try {
            if (conn.responseCode != 200) return null
            conn.inputStream.use { BitmapFactory.decodeStream(it) }
        } finally {
            conn.disconnect()
        }
    }
}
