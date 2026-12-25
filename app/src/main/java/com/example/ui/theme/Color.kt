package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance

// Editorial Aesthetic Palette
val EditorialIceBlue = Color(0xFFD0E4FF)
val EditorialNavyDeep = Color(0xFF003258)
val EditorialNavyMedium = Color(0xFF004A77)
val EditorialLimeGreen = Color(0xFFB1C968)
val EditorialCoralRed = Color(0xFFFFB4AB)
val EditorialWarningAmber = Color(0xFFFFD566)

val BullishGreen = EditorialLimeGreen
val BearishRed = EditorialCoralRed
val WarningAmber = EditorialWarningAmber

// High-contrast accessible variants for Light Theme (WCAG AA ratio > 4.5:1)
val BullishGreenDark = Color(0xFF2E6930)
val BearishRedDark = Color(0xFFBA1A1A)
val WarningAmberDark = Color(0xFF7D5700)

val UsdtGold = Color(0xFFF3BA2F)
val EuroBlue = Color(0xFF7DD3FC)
val UsdGreen = EditorialLimeGreen
val EmeraldLight = EditorialIceBlue
val EmeraldDark = EditorialNavyMedium

// Accessible dark variants for currency badges in Light Theme
val UsdtGoldDark = Color(0xFF7D5700)
val EuroBlueDark = Color(0xFF00639B)

// Theme-aware semantic accessors (WCAG AA contrast in both Light and Dark themes)
@Composable
@ReadOnlyComposable
fun isDarkSurface(): Boolean = MaterialTheme.colorScheme.surface.luminance() < 0.5f

@Composable
@ReadOnlyComposable
fun bullishColor(): Color = if (isDarkSurface()) BullishGreen else BullishGreenDark

@Composable
@ReadOnlyComposable
fun bearishColor(): Color = if (isDarkSurface()) BearishRed else BearishRedDark

@Composable
@ReadOnlyComposable
fun warningColor(): Color = if (isDarkSurface()) WarningAmber else WarningAmberDark

@Composable
@ReadOnlyComposable
fun currencyAccentColor(currencyId: String): Color {
    val dark = isDarkSurface()
    return when (currencyId) {
        "USD_BCV" -> if (dark) EditorialIceBlue else EditorialNavyDeep
        "EUR_BCV" -> if (dark) EuroBlue else EuroBlueDark
        "USDT_P2P" -> if (dark) UsdtGold else UsdtGoldDark
        else -> MaterialTheme.colorScheme.primary
    }
}

// Dark Theme Surfaces (Editorial Theme)
val DarkBg = Color(0xFF111318)
val DarkSurface = Color(0xFF1F242C)
val DarkSurfaceElevated = Color(0xFF2A2D35)
val DarkSurfaceBorder = Color(0xFF333538)
val DarkTextPrimary = Color(0xFFE2E2E6)
val DarkTextSecondary = Color(0xFF8E9199)
val DarkTextMuted = Color(0xFF686C74)

// Light Theme Surfaces (Editorial Theme)
val LightBg = Color(0xFFF4F6FB)
val LightSurface = Color(0xFFFFFFFF)
val LightSurfaceElevated = Color(0xFFE8EDF5)
val LightSurfaceBorder = Color(0xFFD6DCE5)
val LightTextPrimary = Color(0xFF111318)
val LightTextSecondary = Color(0xFF5F6570)
val LightTextMuted = Color(0xFF8E9199)

