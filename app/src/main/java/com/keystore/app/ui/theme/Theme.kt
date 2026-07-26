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

private val Indigo = Color(0xFF4F6BED)
private val IndigoLight = Color(0xFF8CA0F5)

private val DarkColors = darkColorScheme(
    primary = Indigo,
    onPrimary = Color.White,
    primaryContainer = Color(0xFF23305F),
    onPrimaryContainer = Color(0xFFD9E1FF),
    secondary = Color(0xFF7C8BB5),
    background = Color(0xFF0F1115),
    onBackground = Color(0xFFE6E8EE),
    surface = Color(0xFF161922),
    onSurface = Color(0xFFE6E8EE),
    surfaceVariant = Color(0xFF232633),
    onSurfaceVariant = Color(0xFFB4B8C5),
    error = Color(0xFFFF6B6B),
    outline = Color(0xFF3A3F4D),
)

private val LightColors = lightColorScheme(
    primary = Indigo,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDDE3FF),
    onPrimaryContainer = Color(0xFF11224F),
    secondary = Color(0xFF515C7E),
    background = Color(0xFFF7F8FC),
    onBackground = Color(0xFF14161C),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF14161C),
    surfaceVariant = Color(0xFFE7E9F2),
    onSurfaceVariant = Color(0xFF484B57),
    error = Color(0xFFC2321F),
    outline = Color(0xFFC5C8D4),
)

private val AppTypography = Typography(
    titleLarge = TextStyle(fontFamily = FontFamily.Default, fontSize = 22.sp),
    bodyLarge = TextStyle(fontFamily = FontFamily.Default, fontSize = 16.sp),
)

/** Monospace style for secrets, TOTP codes, and recovery keys. */
val MonoStyle = TextStyle(fontFamily = FontFamily.Monospace, letterSpacing = 1.sp)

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
