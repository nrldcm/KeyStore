package com.keystore.app.logo

import androidx.compose.ui.graphics.Color

/**
 * A small, offline catalog of popular services. Powers:
 *  - the searchable "pick a service" list when adding a 2FA / account entry, and
 *  - the offline logo colour (so a monogram avatar looks on-brand without any
 *    network access).
 *
 * The [domain] is also what the optional online favicon fetch uses.
 */
data class Brand(
    val name: String,
    val domain: String,
    val color: Color,
    val keywords: List<String> = emptyList(),
) {
    val initial: String get() = name.firstOrNull()?.uppercase() ?: "?"
}

object BrandCatalog {

    val brands: List<Brand> = listOf(
        Brand("Facebook", "facebook.com", Color(0xFF1877F2), listOf("meta", "fb")),
        Brand("Instagram", "instagram.com", Color(0xFFE4405F), listOf("ig", "meta")),
        Brand("WhatsApp", "whatsapp.com", Color(0xFF25D366), listOf("meta", "chat")),
        Brand("Messenger", "messenger.com", Color(0xFF00B2FF), listOf("meta", "chat")),
        Brand("Google", "google.com", Color(0xFF4285F4), listOf("gmail", "gcp", "youtube")),
        Brand("Gmail", "mail.google.com", Color(0xFFEA4335), listOf("google", "email")),
        Brand("YouTube", "youtube.com", Color(0xFFFF0000), listOf("google", "video")),
        Brand("Microsoft", "microsoft.com", Color(0xFF5E5E5E), listOf("outlook", "office", "azure")),
        Brand("Outlook", "outlook.com", Color(0xFF0072C6), listOf("microsoft", "email", "hotmail")),
        Brand("Apple", "apple.com", Color(0xFF555555), listOf("icloud", "itunes")),
        Brand("iCloud", "icloud.com", Color(0xFF3693F3), listOf("apple")),
        Brand("Amazon", "amazon.com", Color(0xFFFF9900), listOf("aws", "prime")),
        Brand("Twitter / X", "x.com", Color(0xFF000000), listOf("twitter", "tweet")),
        Brand("GitHub", "github.com", Color(0xFF24292E), listOf("git", "code")),
        Brand("GitLab", "gitlab.com", Color(0xFFFC6D26), listOf("git", "code")),
        Brand("Discord", "discord.com", Color(0xFF5865F2), listOf("chat", "gaming")),
        Brand("Reddit", "reddit.com", Color(0xFFFF4500), listOf("forum")),
        Brand("LinkedIn", "linkedin.com", Color(0xFF0A66C2), listOf("job", "work")),
        Brand("TikTok", "tiktok.com", Color(0xFF000000), listOf("video")),
        Brand("Snapchat", "snapchat.com", Color(0xFFFFFC00), listOf("snap", "chat")),
        Brand("Netflix", "netflix.com", Color(0xFFE50914), listOf("stream", "video")),
        Brand("Spotify", "spotify.com", Color(0xFF1DB954), listOf("music")),
        Brand("Steam", "steampowered.com", Color(0xFF171A21), listOf("gaming", "valve")),
        Brand("PayPal", "paypal.com", Color(0xFF003087), listOf("payment", "money")),
        Brand("Binance", "binance.com", Color(0xFFF3BA2F), listOf("crypto", "exchange")),
        Brand("Coinbase", "coinbase.com", Color(0xFF0052FF), listOf("crypto", "exchange")),
        Brand("Dropbox", "dropbox.com", Color(0xFF0061FF), listOf("storage", "cloud")),
        Brand("Slack", "slack.com", Color(0xFF4A154B), listOf("work", "chat")),
        Brand("Twitch", "twitch.tv", Color(0xFF9146FF), listOf("stream", "gaming")),
        Brand("Epic Games", "epicgames.com", Color(0xFF2A2A2A), listOf("gaming", "fortnite")),
        Brand("Riot Games", "riotgames.com", Color(0xFFD32936), listOf("gaming", "league", "valorant")),
        Brand("Cloudflare", "cloudflare.com", Color(0xFFF38020), listOf("dns", "hosting")),
        Brand("Shopee", "shopee.com", Color(0xFFEE4D2D), listOf("shopping")),
        Brand("Lazada", "lazada.com", Color(0xFF0F146D), listOf("shopping")),
        Brand("GCash", "gcash.com", Color(0xFF0070E0), listOf("wallet", "payment")),
    )

    private val byKeyword: Map<String, Brand> = buildMap {
        brands.forEach { b ->
            put(b.name.lowercase(), b)
            put(b.domain.lowercase(), b)
            put(b.domain.substringBefore('.').lowercase(), b)
            b.keywords.forEach { put(it.lowercase(), b) }
        }
    }

    /** Best-effort brand lookup by issuer/title/website text. */
    fun match(text: String?): Brand? {
        if (text.isNullOrBlank()) return null
        val q = text.lowercase().trim()
        byKeyword[q]?.let { return it }
        // Domain-ish input: strip protocol/path.
        val domainish = q.removePrefix("https://").removePrefix("http://")
            .removePrefix("www.").substringBefore('/').substringBefore('?')
        byKeyword[domainish]?.let { return it }
        byKeyword[domainish.substringBefore('.')]?.let { return it }
        return brands.firstOrNull { b ->
            q.contains(b.name.lowercase()) || b.name.lowercase().contains(q) ||
                b.keywords.any { q.contains(it) }
        }
    }

    fun search(query: String): List<Brand> {
        if (query.isBlank()) return brands
        val q = query.lowercase().trim()
        return brands.filter { b ->
            b.name.lowercase().contains(q) ||
                b.domain.contains(q) ||
                b.keywords.any { it.contains(q) }
        }
    }

    /** Deterministic colour for services not in the catalog. */
    fun fallbackColor(seed: String): Color {
        val palette = listOf(
            0xFF5B6CF0L, 0xFF00A6A6L, 0xFFEF6C57L, 0xFFB5179EL, 0xFF3A86FFL,
            0xFF2A9D8FL, 0xFFE07A5FL, 0xFF7048E8L, 0xFFF4A261L, 0xFF457B9DL,
        )
        val idx = (seed.hashCode().toLong() and 0xFFFFFFFFL).toInt() % palette.size
        return Color(palette[if (idx < 0) idx + palette.size else idx])
    }
}
