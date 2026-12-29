package com.keystore.app.crypto

import android.net.Uri

/**
 * Parses `otpauth://totp/...` URIs as produced by 2FA QR codes.
 *
 * Format:  otpauth://totp/Issuer:account@example.com?secret=BASE32&issuer=Issuer
 *                       &algorithm=SHA1&digits=6&period=30
 */
object OtpAuth {

    data class Parsed(
        val issuer: String,
        val account: String,
        val secret: String,
        val digits: Int,
        val period: Int,
        val algorithm: String,
    )

    fun parse(raw: String): Parsed? {
        val trimmed = raw.trim()
        if (!trimmed.startsWith("otpauth://", ignoreCase = true)) {
            // Allow a bare Base32 secret too.
            return if (Totp.isValidSecret(trimmed) && trimmed.length >= 8) {
                Parsed("", "", trimmed.replace(" ", ""), 6, 30, "SHA1")
            } else null
        }

        return try {
            val uri = Uri.parse(trimmed)
            val secret = uri.getQueryParameter("secret")?.replace(" ", "") ?: return null
            if (!Totp.isValidSecret(secret)) return null

            // Label is "Issuer:account" (URL-decoded by Uri already in the path).
            val label = uri.path?.trimStart('/').orEmpty()
            val labelIssuer = label.substringBefore(':', "").trim()
            val account = if (label.contains(':')) label.substringAfter(':').trim() else label.trim()

            val issuer = uri.getQueryParameter("issuer")?.trim()
                ?.ifBlank { labelIssuer } ?: labelIssuer

            Parsed(
                issuer = issuer,
                account = account,
                secret = secret,
                // Coerce to sane positives — a period of 0 would divide-by-zero,
                // and only 6/8 digits are meaningful.
                digits = (uri.getQueryParameter("digits")?.toIntOrNull() ?: 6).coerceIn(4, 10),
                period = (uri.getQueryParameter("period")?.toIntOrNull() ?: 30).takeIf { it > 0 } ?: 30,
                algorithm = uri.getQueryParameter("algorithm")?.uppercase() ?: "SHA1",
            )
        } catch (e: Exception) {
            null
        }
    }
}
