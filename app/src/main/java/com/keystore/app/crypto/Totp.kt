package com.keystore.app.crypto

import java.nio.ByteBuffer
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec
import kotlin.math.pow

/**
 * RFC 6238 (TOTP) / RFC 4226 (HOTP) implementation so KeyStore can act as an
 * authenticator app for the 2FA "security keys" the user wants to store.
 *
 * The shared secret from a provider is usually a Base32 string (as found in
 * otpauth:// QR codes). We decode it locally and generate codes offline; the
 * secret itself lives only inside the encrypted vault.
 */
object Totp {

    enum class Algorithm(val mac: String) {
        SHA1("HmacSHA1"),
        SHA256("HmacSHA256"),
        SHA512("HmacSHA512");

        companion object {
            fun from(value: String?): Algorithm = when (value?.uppercase()?.removePrefix("HMAC")) {
                "SHA256" -> SHA256
                "SHA512" -> SHA512
                else -> SHA1
            }
        }
    }

    /** Generate the current code. [timeMillis] is injectable for testing. */
    fun generate(
        base32Secret: String,
        timeMillis: Long,
        period: Int = 30,
        digits: Int = 6,
        algorithm: Algorithm = Algorithm.SHA1,
    ): String {
        val p = period.coerceAtLeast(1)
        val d = digits.coerceIn(1, 10)
        val key = Base32.decode(base32Secret)
        val counter = (timeMillis / 1000L) / p
        return hotp(key, counter, d, algorithm)
    }

    /** Fraction of the current period already elapsed (0f..1f) — drives the countdown ring. */
    fun progress(timeMillis: Long, period: Int = 30): Float {
        val p = period.coerceAtLeast(1)
        val secondsInto = (timeMillis / 1000L) % p
        return secondsInto.toFloat() / p.toFloat()
    }

    fun secondsRemaining(timeMillis: Long, period: Int = 30): Int {
        val p = period.coerceAtLeast(1)
        val secondsInto = (timeMillis / 1000L) % p
        return (p - secondsInto).toInt()
    }

    fun isValidSecret(base32Secret: String): Boolean = try {
        Base32.decode(base32Secret).isNotEmpty()
    } catch (e: Exception) {
        false
    }

    private fun hotp(key: ByteArray, counter: Long, digits: Int, algorithm: Algorithm): String {
        val msg = ByteBuffer.allocate(8).putLong(counter).array()
        val mac = Mac.getInstance(algorithm.mac)
        mac.init(SecretKeySpec(key, "RAW"))
        val hash = mac.doFinal(msg)

        val offset = hash[hash.size - 1].toInt() and 0x0F
        val binary = ((hash[offset].toInt() and 0x7F) shl 24) or
            ((hash[offset + 1].toInt() and 0xFF) shl 16) or
            ((hash[offset + 2].toInt() and 0xFF) shl 8) or
            (hash[offset + 3].toInt() and 0xFF)

        val otp = binary % 10.0.pow(digits).toInt()
        return otp.toString().padStart(digits, '0')
    }
}

/** Minimal RFC 4648 Base32 decoder (no padding required, case-insensitive, ignores spaces). */
object Base32 {
    private const val ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567"

    fun decode(input: String): ByteArray {
        val clean = input.trim().replace(" ", "").replace("-", "").trimEnd('=').uppercase()
        if (clean.isEmpty()) return ByteArray(0)

        var buffer = 0
        var bitsLeft = 0
        val out = ArrayList<Byte>(clean.length * 5 / 8)
        for (c in clean) {
            val value = ALPHABET.indexOf(c)
            require(value >= 0) { "Invalid Base32 character: $c" }
            buffer = (buffer shl 5) or value
            bitsLeft += 5
            if (bitsLeft >= 8) {
                bitsLeft -= 8
                out.add(((buffer shr bitsLeft) and 0xFF).toByte())
            }
        }
        return out.toByteArray()
    }
}
