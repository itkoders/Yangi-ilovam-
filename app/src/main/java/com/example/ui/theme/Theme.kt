package com.example.ui.theme

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.data.local.AppThemeMode

private val LightColors = lightColorScheme(
    primary = PrimaryBlue,
    onPrimary = Color.White,
    primaryContainer = PrimaryContainerBlue,
    onPrimaryContainer = OnPrimaryContainerBlue,
    secondary = SecondarySky,
    onSecondary = Color.White,
    secondaryContainer = SecondaryContainerSky,
    onSecondaryContainer = OnPrimaryContainerBlue,
    tertiary = TertiaryIndigo,
    onTertiary = Color.White,
    tertiaryContainer = TertiaryContainerIndigo,
    onTertiaryContainer = Color(0xFF2E1065),
    background = BackgroundFrostLight,
    onBackground = TextPrimaryLight,
    surface = SurfaceWhite,
    onSurface = TextPrimaryLight,
    surfaceVariant = SurfaceSubtleLight,
    onSurfaceVariant = TextSecondaryLight,
    surfaceContainerLowest = SurfaceWhite,
    surfaceContainerLow = SurfaceElevatedLight,
    surfaceContainer = SurfaceSubtleLight,
    surfaceContainerHigh = Color(0xFFE7EEF8),
    outline = SurfaceBorderLight,
    outlineVariant = Color(0xFFE4ECF7),
    error = ErrorRed,
    onError = Color.White,
    errorContainer = ErrorContainer,
    onErrorContainer = ErrorRed
)

private val DarkColors = darkColorScheme(
    primary = PrimaryBlueBright,
    onPrimary = Color(0xFF061B44),
    primaryContainer = PrimaryContainerDark,
    onPrimaryContainer = Color(0xFFD6E6FF),
    secondary = FrostCyanGlow,
    onSecondary = Color(0xFF05243A),
    secondaryContainer = Color(0xFF0F2F4C),
    onSecondaryContainer = Color(0xFFCFF0FF),
    tertiary = Color(0xFFA78BFA),
    onTertiary = Color(0xFF1F1147),
    tertiaryContainer = Color(0xFF2A1E5C),
    onTertiaryContainer = Color(0xFFEDE9FE),
    background = BackgroundNight,
    onBackground = TextPrimaryDark,
    surface = SurfaceCardDark,
    onSurface = TextPrimaryDark,
    surfaceVariant = SurfaceSubtleDark,
    onSurfaceVariant = TextSecondaryDark,
    surfaceContainerLowest = BackgroundNight,
    surfaceContainerLow = SurfaceCardDark,
    surfaceContainer = SurfaceElevatedDark,
    surfaceContainerHigh = SurfaceSubtleDark,
    outline = SurfaceBorderDark,
    outlineVariant = Color(0xFF1D2C46),
    error = ErrorRedLight,
    onError = Color(0xFF450A0A),
    errorContainer = ErrorContainerDark,
    onErrorContainer = Color(0xFFFECACA)
)

val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun TalimNazoratiTheme(
    themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    content: @Composable () -> Unit
) {
    val darkTheme = when (themeMode) {
        AppThemeMode.LIGHT -> false
        AppThemeMode.DARK -> true
        AppThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    val colors = if (darkTheme) DarkColors else LightColors
    MaterialTheme(
        colorScheme = colors,
        typography = AppTypography,
        shapes = AppShapes,
        content = content
    )
}

/** Ilova foni: yorug' rejimda muzli ko'k gradient, tungi rejimda navy gradient (mockup uslubi). */
@Composable
fun AppBackground(content: @Composable () -> Unit) {
    val brush = if (isAppDarkTheme()) {
        Brush.verticalGradient(listOf(BrandNavy, BackgroundNight))
    } else {
        Brush.verticalGradient(
            listOf(Color(0xFFD6E6FF), Color(0xFFEAF2FF), Color(0xFFF7FAFF))
        )
    }
    Box(modifier = Modifier.fillMaxSize().background(brush)) {
        content()
    }
}
