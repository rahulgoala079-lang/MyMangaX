package com.mangadost.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

const val THEME_DARK = "dark"
const val THEME_LIGHT = "light"
const val THEME_SYSTEM = "system"

/** Holds the active theme so the Settings screen can switch it live. */
object ThemeState {
    var mode: String by mutableStateOf(THEME_DARK)
}

private val DarkColors = darkColorScheme(
    primary = Crimson,
    onPrimary = Color.White,
    primaryContainer = CrimsonDeep,
    onPrimaryContainer = CrimsonSoft,
    secondary = Amber,
    onSecondary = AmberInk,
    secondaryContainer = Color(0xFF3A2A18),
    onSecondaryContainer = AmberSoft,
    tertiary = Amber,
    onTertiary = AmberInk,
    background = Charcoal,
    onBackground = Ink,
    surface = Slate,
    onSurface = Ink,
    surfaceVariant = SlateElevated,
    onSurfaceVariant = Muted,
    surfaceContainerLowest = Color(0xFF0B0D11),
    surfaceContainerLow = Color(0xFF14171D),
    surfaceContainer = Slate,
    surfaceContainerHigh = SlateElevated,
    surfaceContainerHighest = SlateHighest,
    surfaceDim = Charcoal,
    surfaceBright = SlateElevated,
    outline = SlateOutline,
    outlineVariant = SlateOutlineSoft,
    error = ErrorRed,
    onError = Color.White,
    scrim = Color.Black,
)

private val LightColors = lightColorScheme(
    primary = Crimson,
    onPrimary = Color.White,
    primaryContainer = CrimsonSoft,
    onPrimaryContainer = CrimsonInk,
    secondary = AmberDeep,
    onSecondary = Color.White,
    secondaryContainer = AmberSoft,
    onSecondaryContainer = AmberInk,
    tertiary = AmberDeep,
    onTertiary = Color.White,
    background = Paper,
    onBackground = Graphite,
    surface = PaperSurface,
    onSurface = Graphite,
    surfaceVariant = PaperVariant,
    onSurfaceVariant = GraphiteSoft,
    surfaceContainerLowest = PaperSurface,
    surfaceContainerLow = Paper,
    surfaceContainer = PaperSurface,
    surfaceContainerHigh = PaperVariant,
    surfaceContainerHighest = PaperHighest,
    surfaceDim = PaperVariant,
    surfaceBright = PaperSurface,
    outline = PaperOutline,
    outlineVariant = PaperOutlineSoft,
    error = ErrorRedLight,
    onError = Color.White,
    scrim = Color.Black,
)

private val MangaTypography = Typography(
    displaySmall = TextStyle(fontWeight = FontWeight.Bold, fontSize = 30.sp, lineHeight = 36.sp, letterSpacing = (-0.5).sp),
    headlineMedium = TextStyle(fontWeight = FontWeight.Bold, fontSize = 26.sp, lineHeight = 32.sp, letterSpacing = (-0.3).sp),
    headlineSmall = TextStyle(fontWeight = FontWeight.Bold, fontSize = 22.sp, lineHeight = 28.sp, letterSpacing = (-0.2).sp),
    titleLarge = TextStyle(fontWeight = FontWeight.Bold, fontSize = 20.sp, lineHeight = 26.sp, letterSpacing = (-0.1).sp),
    titleMedium = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 22.sp),
    titleSmall = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 14.sp, lineHeight = 20.sp),
    bodyLarge = TextStyle(fontWeight = FontWeight.Normal, fontSize = 15.sp, lineHeight = 22.sp),
    bodyMedium = TextStyle(fontWeight = FontWeight.Normal, fontSize = 14.sp, lineHeight = 20.sp),
    bodySmall = TextStyle(fontWeight = FontWeight.Normal, fontSize = 12.sp, lineHeight = 16.sp),
    labelLarge = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 14.sp, lineHeight = 18.sp),
    labelMedium = TextStyle(fontWeight = FontWeight.Medium, fontSize = 12.sp, lineHeight = 16.sp),
    labelSmall = TextStyle(fontWeight = FontWeight.Medium, fontSize = 10.sp, lineHeight = 13.sp),
)

private val MangaShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun MangaDostTheme(content: @Composable () -> Unit) {
    val dark = when (ThemeState.mode) {
        THEME_LIGHT -> false
        THEME_SYSTEM -> isSystemInDarkTheme()
        else -> true
    }
    MaterialTheme(
        colorScheme = if (dark) DarkColors else LightColors,
        typography = MangaTypography,
        shapes = MangaShapes,
        content = content,
    )
}
