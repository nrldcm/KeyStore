package com.keystore.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val BrandRed = Color(0xFFE23744)
private val BrandRedDark = Color(0xFFC62F3B)

/**
 * Brand tokens for the "soft, rounded, gradient" look: the signature KeyStore
 * red, plus gradients for hero cards and the primary call-to-action button.
 * White text reads well on both gradients in light and dark mode.
 */
object Brand {
    val Red = BrandRed
    val RedDeep = BrandRedDark
    val RedLight = Color(0xFFFF6E78)
    val Ink = Color(0xFF16181D)

    /** Hero card gradient (deep red → coral). */
    val cardGradient = Brush.linearGradient(listOf(Color(0xFFE23744), Color(0xFFF0454E), Color(0xFFFF7A68)))

    /** Primary pill-button gradient. */
    val buttonGradient = Brush.horizontalGradient(listOf(Color(0xFFE23744), Color(0xFFFF5A63)))
}

// Every Material 3 colour role is specified explicitly. Leaving roles unset
// makes components (NavigationBar, dialogs, menus, chips, snackbars, text
// selection…) fall back to Material's baseline palette, which on a dark
// background renders as off-brand, low-contrast text that's hard to read.
private val DarkColors = darkColorScheme(
    // The saturated brand red is too dark to read as text/icons on the app's
    // near-black surfaces (~4:1, below AA). Per Material dark-theme guidance, use
    // a LIGHTER red as `primary` with a DARK `onPrimary`. This single change makes
    // every primary-tinted foreground readable at once — section headers, accent
    // labels, text/outlined/dialog button labels and icons — while filled buttons
    // become light-red with dark text (still on-brand). The bold brand red is
    // kept for light mode and for elevation tint below.
    primary = Color(0xFFFF6E78),
    onPrimary = Color(0xFF3F0A0E),
    primaryContainer = Color(0xFF5A1F25),
    onPrimaryContainer = Color(0xFFFFD9DC),
    inversePrimary = BrandRedDark,

    secondary = Color(0xFFC3C8D4),
    onSecondary = Color(0xFF14161C),
    secondaryContainer = Color(0xFF2A2E3B),
    onSecondaryContainer = Color(0xFFE6E8EE),

    tertiary = Color(0xFFF2B8BC),
    onTertiary = Color(0xFF5C1218),
    tertiaryContainer = Color(0xFF7A2A30),
    onTertiaryContainer = Color(0xFFFFD9DC),

    background = Color(0xFF0F1115),
    onBackground = Color(0xFFE6E8EE),

    surface = Color(0xFF161922),
    onSurface = Color(0xFFE6E8EE),
    surfaceVariant = Color(0xFF232633),
    onSurfaceVariant = Color(0xFFC6CAD6),
    surfaceTint = BrandRed,

    inverseSurface = Color(0xFFE6E8EE),
    inverseOnSurface = Color(0xFF161922),

    error = Color(0xFFFF8A80),
    onError = Color(0xFF3A0A08),
    errorContainer = Color(0xFF5A1A16),
    onErrorContainer = Color(0xFFFFDAD6),

    outline = Color(0xFF3A3F4D),
    outlineVariant = Color(0xFF2A2E3B),
    scrim = Color.Black,

    surfaceBright = Color(0xFF2C303C),
    surfaceDim = Color(0xFF0B0D11),
    surfaceContainerLowest = Color(0xFF0A0C10),
    surfaceContainerLow = Color(0xFF14161C),
    surfaceContainer = Color(0xFF181B24),
    surfaceContainerHigh = Color(0xFF1E212B),
    surfaceContainerHighest = Color(0xFF262A38),
)

private val LightColors = lightColorScheme(
    primary = BrandRed,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFE1E3),
    onPrimaryContainer = Color(0xFF5C1218),
    inversePrimary = Color(0xFFFFB3B8),

    secondary = Color(0xFF5B616E),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFF1E7E8),
    onSecondaryContainer = Color(0xFF1A1C22),

    tertiary = Color(0xFF8C2F38),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFFE1E3),
    onTertiaryContainer = Color(0xFF5C1218),

    // Airy, faintly-warm canvas so the white cards float above it (the hero
    // look). Surfaces stay white; AppBackground adds soft red-tinted glows.
    background = Color(0xFFF7F3F4),
    onBackground = Color(0xFF16181D),

    surface = Color.White,
    onSurface = Color(0xFF16181D),
    surfaceVariant = Color(0xFFF2EEF0),
    onSurfaceVariant = Color(0xFF565A63),
    surfaceTint = BrandRed,

    inverseSurface = Color(0xFF2B2E36),
    inverseOnSurface = Color(0xFFF2F3F7),

    error = Color(0xFFC62828),
    onError = Color.White,
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410004),

    outline = Color(0xFFD9DCE3),
    outlineVariant = Color(0xFFEAE6E8),
    scrim = Color.Black,

    surfaceBright = Color.White,
    surfaceDim = Color(0xFFE6E0E2),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFFBF8F9),
    surfaceContainer = Color(0xFFF6F1F2),
    surfaceContainerHigh = Color(0xFFF0EAEC),
    surfaceContainerHighest = Color(0xFFEAE4E6),
)

// Bold, slightly-tight headings (like the reference app); Material defaults for
// everything else.
private val Base = Typography()
private val AppTypography = Base.copy(
    displaySmall = Base.displaySmall.copy(fontWeight = FontWeight.Bold, letterSpacing = (-0.5).sp),
    headlineLarge = Base.headlineLarge.copy(fontWeight = FontWeight.Bold, letterSpacing = (-0.5).sp),
    headlineMedium = Base.headlineMedium.copy(fontWeight = FontWeight.Bold, letterSpacing = (-0.25).sp),
    headlineSmall = Base.headlineSmall.copy(fontWeight = FontWeight.Bold),
    titleLarge = Base.titleLarge.copy(fontWeight = FontWeight.Bold),
    titleMedium = Base.titleMedium.copy(fontWeight = FontWeight.SemiBold),
    titleSmall = Base.titleSmall.copy(fontWeight = FontWeight.SemiBold),
    labelLarge = Base.labelLarge.copy(fontWeight = FontWeight.SemiBold),
)

// Generously rounded shapes — cards, sheets and fields all read as soft.
private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(36.dp),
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
        shapes = AppShapes,
        content = content,
    )
}
