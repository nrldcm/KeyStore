package com.keystore.app.crypto

import java.security.SecureRandom

/**
 * Generates strong random passwords using the platform CSPRNG. Guarantees at
 * least one character from each selected class so generated passwords satisfy
 * common site complexity rules.
 */
object PasswordGenerator {

    private const val LOWER = "abcdefghijkmnpqrstuvwxyz"
    private const val UPPER = "ABCDEFGHJKLMNPQRSTUVWXYZ"
    private const val DIGITS = "23456789"
    private const val SYMBOLS = "!@#\$%&*-_=+?"

    private val rng = SecureRandom()

    fun generate(
        length: Int = 20,
        useLower: Boolean = true,
        useUpper: Boolean = true,
        useDigits: Boolean = true,
        useSymbols: Boolean = true,
    ): String {
        val pools = buildList {
            if (useLower) add(LOWER)
            if (useUpper) add(UPPER)
            if (useDigits) add(DIGITS)
            if (useSymbols) add(SYMBOLS)
        }.ifEmpty { listOf(LOWER + UPPER + DIGITS) }

        val all = pools.joinToString("")
        val out = CharArray(length.coerceAtLeast(pools.size))

        // Seed one char from each pool so every selected class appears.
        for (i in pools.indices) {
            out[i] = pools[i][rng.nextInt(pools[i].length)]
        }
        for (i in pools.size until out.size) {
            out[i] = all[rng.nextInt(all.length)]
        }
        // Fisher-Yates shuffle so the seeded chars aren't always first.
        for (i in out.indices.reversed()) {
            val j = rng.nextInt(i + 1)
            val tmp = out[i]; out[i] = out[j]; out[j] = tmp
        }
        return String(out)
    }
}
