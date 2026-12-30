package com.trinityutility.core.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.platform.Font
import androidx.compose.ui.unit.sp

/**
 * Carlito (metrycznie zgodny z Calibri, licencja SIL OFL) jest jedyną rodziną
 * czcionek używaną w interfejsie Trinity Utility.
 */
val CarlitoFontFamily = FontFamily(
    Font(resource = "fonts/Carlito-Regular.ttf", weight = FontWeight.Normal, style = FontStyle.Normal),
    Font(resource = "fonts/Carlito-Italic.ttf", weight = FontWeight.Normal, style = FontStyle.Italic),
    Font(resource = "fonts/Carlito-Bold.ttf", weight = FontWeight.Bold, style = FontStyle.Normal),
    Font(resource = "fonts/Carlito-BoldItalic.ttf", weight = FontWeight.Bold, style = FontStyle.Italic),
)

val TrinityTypography = Typography(
    displaySmall = TextStyle(
        fontFamily = CarlitoFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 34.sp,
        lineHeight = 42.sp
    ),
    headlineLarge = TextStyle(
        fontFamily = CarlitoFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 28.sp,
        lineHeight = 36.sp
    ),
    headlineMedium = TextStyle(
        fontFamily = CarlitoFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 24.sp,
        lineHeight = 31.sp
    ),
    headlineSmall = TextStyle(
        fontFamily = CarlitoFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 20.sp,
        lineHeight = 27.sp
    ),
    titleLarge = TextStyle(
        fontFamily = CarlitoFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 18.sp,
        lineHeight = 24.sp
    ),
    titleMedium = TextStyle(
        fontFamily = CarlitoFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 15.sp,
        lineHeight = 21.sp
    ),
    titleSmall = TextStyle(
        fontFamily = CarlitoFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 13.sp,
        lineHeight = 18.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = CarlitoFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 22.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = CarlitoFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    bodySmall = TextStyle(
        fontFamily = CarlitoFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 17.sp
    ),
    labelLarge = TextStyle(
        fontFamily = CarlitoFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    labelMedium = TextStyle(
        fontFamily = CarlitoFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.3.sp
    ),
    labelSmall = TextStyle(
        fontFamily = CarlitoFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 11.sp,
        lineHeight = 15.sp,
        letterSpacing = 0.3.sp
    )
)

private val DarkColors = darkColorScheme(
    primary = SiteGold,
    onPrimary = SiteInk,
    primaryContainer = Color(0xFF3A3328),
    onPrimaryContainer = Color(0xFFEFE4D0),
    secondary = SiteTaupe,
    onSecondary = SiteWhite,
    secondaryContainer = Color(0xFF2C2A25),
    onSecondaryContainer = Color(0xFFE7DCC8),
    tertiary = Color(0xFF9AA5AE),
    onTertiary = SiteInk,
    tertiaryContainer = Color(0xFF2A343C),
    onTertiaryContainer = Color(0xFFD9E2EA),
    background = SiteInk,
    onBackground = SiteMist,
    surface = Color(0xFF161A1E),
    onSurface = SiteMist,
    surfaceVariant = Color(0xFF1E2328),
    onSurfaceVariant = Color(0xFFA9AEB3),
    surfaceContainerLow = Color(0xFF14181C),
    surfaceContainer = Color(0xFF1B2025),
    surfaceContainerHigh = Color(0xFF242A30),
    surfaceContainerHighest = Color(0xFF2C333A),
    outline = SiteGraphite,
    outlineVariant = Color(0xFF2A3036),
    error = Color(0xFFF2B8B5),
    onError = Color(0xFF601410),
    errorContainer = Color(0xFF8C1D18),
    onErrorContainer = Color(0xFFF9DEDC)
)

private val LightColors = lightColorScheme(
    primary = SiteTaupe,
    onPrimary = SiteWhite,
    primaryContainer = Color(0xFFEDE6DA),
    onPrimaryContainer = Color(0xFF2B2317),
    secondary = SiteGold,
    onSecondary = SiteInk,
    secondaryContainer = Color(0xFFF0EAE0),
    onSecondaryContainer = Color(0xFF3A3020),
    tertiary = SiteGraphite,
    onTertiary = SiteWhite,
    tertiaryContainer = SiteMist,
    onTertiaryContainer = SiteInk,
    background = SitePorcelain,
    onBackground = SiteInk,
    surface = SiteWhite,
    onSurface = SiteInk,
    surfaceVariant = SiteMist,
    onSurfaceVariant = SiteGraphite,
    surfaceContainerLow = SitePorcelain,
    surfaceContainer = Color(0xFFEFEFF1),
    surfaceContainerHigh = Color(0xFFE6E6E9),
    surfaceContainerHighest = Color(0xFFDDDDE1),
    outline = Color(0xFFC7C7CC),
    outlineVariant = Color(0xFFE1E1E5),
    error = ErrorCrimson,
    onError = SiteWhite,
    errorContainer = ErrorCrimsonContainer,
    onErrorContainer = Color(0xFF410E0B)
)

val LocalTrinityDarkTheme = staticCompositionLocalOf { true }

@Composable
fun TrinityTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colors = if (darkTheme) DarkColors else LightColors
    CompositionLocalProvider(LocalTrinityDarkTheme provides darkTheme) {
        MaterialTheme(
            colorScheme = colors,
            typography = TrinityTypography,
            content = content
        )
    }
}
