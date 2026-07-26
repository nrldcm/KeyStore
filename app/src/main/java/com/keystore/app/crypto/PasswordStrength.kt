package com.keystore.app.crypto

/**
 * A lightweight password-strength estimator for the backup-password "helper".
 * Not a substitute for zxcvbn, but enough to nudge users toward long, varied
 * passphrases and to block obviously weak ones.
 */
object PasswordStrength {

    enum class Level(val label: String) {
        EMPTY("Enter a password"),
        WEAK("Weak"),
        FAIR("Fair"),
        GOOD("Good"),
        STRONG("Strong"),
    }

    data class Result(
        val level: Level,
        val score: Int,          // 0..4
        val fraction: Float,     // 0f..1f for a meter
        val suggestions: List<String>,
    )

    private val common = setOf(
        "password", "123456", "12345678", "qwerty", "111111", "123456789",
        "letmein", "admin", "welcome", "iloveyou", "abc123", "password1",
    )

    fun evaluate(password: String): Result {
        if (password.isEmpty()) {
            return Result(Level.EMPTY, 0, 0f, listOf("Use at least 12 characters"))
        }

        val suggestions = mutableListOf<String>()
        var score = 0

        val length = password.length
        when {
            length >= 16 -> score += 2
            length >= 12 -> score += 1
            else -> suggestions.add("Make it at least 12 characters")
        }

        val hasLower = password.any { it.isLowerCase() }
        val hasUpper = password.any { it.isUpperCase() }
        val hasDigit = password.any { it.isDigit() }
        val hasSymbol = password.any { !it.isLetterOrDigit() }
        val classes = listOf(hasLower, hasUpper, hasDigit, hasSymbol).count { it }
        score += when (classes) {
            4 -> 2
            3 -> 1
            else -> 0
        }
        if (!hasUpper || !hasLower) suggestions.add("Mix upper and lower case")
        if (!hasDigit) suggestions.add("Add a number")
        if (!hasSymbol) suggestions.add("Add a symbol")

        if (password.lowercase() in common) {
            score = 0
            suggestions.add(0, "This is a commonly used password")
        }
        if (password.distinctBy { it }.size <= 2) {
            score = minOf(score, 1)
            suggestions.add("Avoid repeating the same characters")
        }

        val level = when (score.coerceIn(0, 4)) {
            0 -> Level.WEAK
            1 -> Level.WEAK
            2 -> Level.FAIR
            3 -> Level.GOOD
            else -> Level.STRONG
        }
        val fraction = (score.coerceIn(0, 4)) / 4f
        return Result(level, score.coerceIn(0, 4), fraction.coerceIn(0.08f, 1f), suggestions.take(2))
    }

    /** Minimum bar to accept a backup password. */
    fun isAcceptable(password: String): Boolean =
        password.length >= 12 && evaluate(password).score >= 2
}
