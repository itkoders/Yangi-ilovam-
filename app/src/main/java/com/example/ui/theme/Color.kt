package com.example.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance

// Primary Brand Accents — Electric Cobalt & Deep Indigo
val PrimaryBlue = Color(0xFF1E5BE0)
val PrimaryBlueDark = Color(0xFF0E2F8A)
val PrimaryBlueBright = Color(0xFF6CB2FF)
val PrimaryContainerBlue = Color(0xFFE7F0FF)
val PrimaryContainerDark = Color(0xFF172C54)
val OnPrimaryContainerBlue = Color(0xFF0A2463)

// Secondary & Tertiary Accents — Emerald Teal & Royal Violet
val SecondarySky = Color(0xFF22D3EE)
val SecondaryContainerSky = Color(0xFFE0F4FE)
val TertiaryIndigo = Color(0xFF5B4EF5)
val TertiaryContainerIndigo = Color(0xFFEDE9FE)

// Surfaces & Neutrals — Light ("Crisp Frost Alabaster")
val BackgroundFrostLight = Color(0xFFEAF2FF)
val SurfaceWhite = Color(0xFFFFFFFF)
val SurfaceElevatedLight = Color(0xFFFAFBFD)
val SurfaceSubtleLight = Color(0xFFEFF4FA)
val SurfaceBorderLight = Color(0xFFDCE5F2)
val TextPrimaryLight = Color(0xFF0F172A)
val TextSecondaryLight = Color(0xFF52627A)

// Surfaces & Neutrals — Dark ("Deep Obsidian Glass")
val BackgroundNight = Color(0xFF060F2B)
val SurfaceCardDark = Color(0xFF0C1A44)
val SurfaceElevatedDark = Color(0xFF162238)
val SurfaceSubtleDark = Color(0xFF1B2942)
val SurfaceBorderDark = Color(0xFF243554)
val TextPrimaryDark = Color(0xFFF1F5FB)
val TextSecondaryDark = Color(0xFF9FB1C9)

// Brand gradient va premium (oltin) aksentlar — mockup dizayni bo'yicha
val BrandNavy = Color(0xFF0B1F5C)
val BrandGradientStart = Color(0xFF0B1F5C)
val BrandGradientMid = Color(0xFF1E5BE0)
val BrandGradientEnd = Color(0xFF22D3EE)
val PremiumGold = Color(0xFFFBBF24)
val PremiumGoldDeep = Color(0xFFF59E0B)

// Semantic Status Tokens
val SuccessGreen = Color(0xFF0E9F6E)
val SuccessGreenLight = Color(0xFF34D399)
val SuccessContainer = Color(0xFFDFF7EE)
val SuccessContainerDark = Color(0xFF0F352A)

val WarningAmber = Color(0xFFD97706)
val WarningAmberLight = Color(0xFFFBBF24)
val WarningContainer = Color(0xFFFEF3C7)
val WarningContainerDark = Color(0xFF3B280D)

val ErrorRed = Color(0xFFDC2626)
val ErrorRedLight = Color(0xFFF87171)
val ErrorContainer = Color(0xFFFEE2E2)
val ErrorContainerDark = Color(0xFF3F161D)

// Atmospheric Rim & Ambient Highlights
val FrostRimLight = Color(0xFFFFFFFF)
val FrostRimDark = Color(0xFF283C60)
val FrostShadowBlue = Color(0xFF1E3A8A)
val FrostCyanGlow = Color(0xFF38BDF8)
val IcyBlueGlow = Color(0xFF60A5FA)
val NeuLightHighlight = Color(0xFFFFFFFF)
val NeuLightShadow = Color(0xFFCBD5E1)
val NeuDarkHighlight = Color(0xFF233554)
val NeuDarkShadow = Color(0xFF040811)

@Composable
fun isAppDarkTheme(): Boolean = androidx.compose.material3.MaterialTheme.colorScheme.background.luminance() < 0.25f

@Composable
fun adaptiveBlueAccent(lightAccent: Color = PrimaryBlue): Color =
    if (isAppDarkTheme() && lightAccent == PrimaryBlue) PrimaryBlueBright else lightAccent

@Composable
fun adaptiveSuccessColor(): Color = if (isAppDarkTheme()) SuccessGreenLight else SuccessGreen

@Composable
fun adaptiveWarningColor(): Color = if (isAppDarkTheme()) WarningAmberLight else WarningAmber
