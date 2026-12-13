package com.example.ui.theme

import android.app.Activity
import android.content.res.Configuration
import android.graphics.drawable.ColorDrawable
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFontFamilyResolver
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontSynthesis
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.font.createFontFamilyResolver
import androidx.core.view.WindowCompat

private val DarkColorScheme = darkColorScheme(
    primary = EditorialIceBlue,
    onPrimary = EditorialNavyDeep,
    primaryContainer = EditorialNavyMedium,
    onPrimaryContainer = EditorialIceBlue,
    secondary = UsdtGold,
    onSecondary = DarkBg,
    tertiary = EuroBlue,
    background = DarkBg,
    onBackground = DarkTextPrimary,
    surface = DarkSurface,
    onSurface = DarkTextPrimary,
    surfaceVariant = DarkSurfaceElevated,
    onSurfaceVariant = DarkTextSecondary,
    outline = DarkSurfaceBorder,
    error = BearishRed
)

private val LightColorScheme = lightColorScheme(
    primary = EditorialNavyMedium,
    onPrimary = LightSurface,
    primaryContainer = EditorialIceBlue,
    onPrimaryContainer = EditorialNavyDeep,
    secondary = UsdtGold,
    onSecondary = LightTextPrimary,
    tertiary = EuroBlue,
    background = LightBg,
    onBackground = LightTextPrimary,
    surface = LightSurface,
    onSurface = LightTextPrimary,
    surfaceVariant = LightSurfaceElevated,
    onSurfaceVariant = LightTextSecondary,
    outline = LightSurfaceBorder,
    error = BearishRedDark
)

enum class ThemeMode {
    SYSTEM, DARK, LIGHT
}

@Composable
fun MyApplicationTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    dynamicColor: Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S,
    content: @Composable () -> Unit,
) {
    val darkTheme = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
    }

    val context = LocalContext.current
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }

    val appFontFamilyResolver = remember(context) {
        val fontConfig = Configuration(context.resources.configuration).apply {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                fontWeightAdjustment = 0
            }
        }
        val fontContext = context.createConfigurationContext(fontConfig)
        AppFontFamilyResolver(
            delegate = createFontFamilyResolver(fontContext),
            defaultFontFamily = GoogleSansFlex
        )
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as Activity).window
            window.setBackgroundDrawable(ColorDrawable(colorScheme.background.toArgb()))
            val insetsController = WindowCompat.getInsetsController(window, view)
            insetsController.isAppearanceLightStatusBars = !darkTheme
            insetsController.isAppearanceLightNavigationBars = !darkTheme
        }
    }

    CompositionLocalProvider(LocalFontFamilyResolver provides appFontFamilyResolver) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            content = content
        )
    }
}

/**
 * Redirige cualquier fuente predeterminada (`null`, `Default`, `SansSerif`) hacia la fuente
 * empaquetada de la app para evitar que la tipografía o el ajuste de grosor del dispositivo la alteren.
 */
private class AppFontFamilyResolver(
    private val delegate: FontFamily.Resolver,
    private val defaultFontFamily: FontFamily
) : FontFamily.Resolver {
    override suspend fun preload(fontFamily: FontFamily) {
        delegate.preload(fontFamily)
    }

    override fun resolve(
        fontFamily: FontFamily?,
        fontWeight: FontWeight,
        fontStyle: FontStyle,
        fontSynthesis: FontSynthesis
    ): State<Any> {
        val targetFamily = if (
            fontFamily == null ||
            fontFamily == FontFamily.Default ||
            fontFamily == FontFamily.SansSerif
        ) {
            defaultFontFamily
        } else {
            fontFamily
        }
        return delegate.resolve(targetFamily, fontWeight, fontStyle, fontSynthesis)
    }
}
