package com.keystore.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.sp

private val BrandRed = Color(0xFFE23744)
private val BrandRedDark = Color(0xFFC62F3B)

private val DarkColors = darkColorScheme(
    primary = BrandRed,
    onPrimary = Color.White,
    primaryContainer = Color(0xFF5A1F25),
    onPrimaryContainer = Color(0xFFFFD9DC),
    secondary = Color(0xFF9AA0AD),
    background = Color(0xFF0F1115),
    onBackground = Color(0xFFE6E8EE),
    surface = Color(0xFF161922),
    onSurface = Color(0xFFE6E8EE),
    surfaceVariant = Color(0xFF232633),
    onSurfaceVariant = Color(0xFFB4B8C5),
    error = Color(0xFFFF8A80),
    onError = Color(0xFF3A0A08),
    outline = Color(0xFF3A3F4D),
)

private val LightColors = lightColorScheme(
    primary = BrandRed,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFE1E3),
    onPrimaryContainer = Color(0xFF5C1218),
    secondary = Color(0xFF6B7280),
    background = Color(0xFFFFFFFF),
    onBackground = Color(0xFF16181D),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF16181D),
    surfaceVariant = Color(0xFFF1F2F6),
    onSurfaceVariant = Color(0xFF565A63),
    error = Color(0xFFC62828),
    onError = Color.White,
    outline = Color(0xFFD9DCE3),
)

private val AppTypography = Typography(
    titleLarge = TextStyle(fontFamily = FontFamily.Default, fontSize = 22.sp),
    bodyLarge = TextStyle(fontFamily = FontFamily.Default, fontSize = 16.sp),
)

/** Monospace style for secrets, TOTP codes, and recovery keys. */
val MonoStyle = TextStyle(fontFamily = FontFamily.Monospace, letterSpacing = 1.sp)

/** Resolve the stored theme preference ("system" / "light" / "dark") to a boolean. */
@Composable
fun resolveDarkTheme(mode: String): Boolean = when (mode) {
    "light" -> false
    "dark" -> true
    else -> isSystemInDarkTheme()
}

@Composable
fun KeyStoreTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = AppTypography,
        content = content,
    )
}
