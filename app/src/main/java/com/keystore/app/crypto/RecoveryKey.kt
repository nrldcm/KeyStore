package com.keystore.app.crypto

/**
 * Generates the app-issued "unlock key" that protects an exported vault file.
 *
 * The key is 160 bits of CSPRNG entropy encoded as groups of Base32 characters,
 * e.g. `K7Q2-9FJ3-M4RT-...`. It is shown to the user exactly once at export time
 * so they can store it somewhere safe (password manager, printed, etc.). Losing
 * it means the export can never be decrypted — which is the point.
 */
object RecoveryKey {

    private const val ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567"
    private const val ENTROPY_BYTES = 20 // 160 bits
    private const val GROUP_SIZE = 4

    fun generate(): String {
        val bytes = Crypto.randomBytes(ENTROPY_BYTES)
        val sb = StringBuilder()
        var buffer = 0
        var bitsLeft = 0
        for (b in bytes) {
            buffer = (buffer shl 8) or (b.toInt() and 0xFF)
            bitsLeft += 8
            while (bitsLeft >= 5) {
                bitsLeft -= 5
                sb.append(ALPHABET[(buffer shr bitsLeft) and 0x1F])
            }
        }
        if (bitsLeft > 0) {
            sb.append(ALPHABET[(buffer shl (5 - bitsLeft)) and 0x1F])
        }
        return sb.toString().chunked(GROUP_SIZE).joinToString("-")
    }

    /** Normalise user input (strip dashes/spaces, uppercase) before deriving a key from it. */
    fun normalize(input: String): String =
        input.trim().replace("-", "").replace(" ", "").uppercase()
}
