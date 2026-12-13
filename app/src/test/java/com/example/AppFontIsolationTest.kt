package com.example

import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.text.font.FontFamily
import com.example.ui.theme.GoogleSansFlex
import com.example.ui.theme.MyApplicationTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Verifica que toda la tipografía del tema use siempre GoogleSansFlex de la app. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h900dp-xxhdpi", sdk = [36])
class AppFontIsolationTest {

    @get:Rule val composeTestRule = createComposeRule()

    @Test
    fun themeTypographyAndDefaultTextStyleUseAppFont() {
        val resolvedFamilies = mutableListOf<FontFamily?>()

        composeTestRule.setContent {
            MyApplicationTheme {
                val t = MaterialTheme.typography
                resolvedFamilies.addAll(
                    listOf(
                        LocalTextStyle.current.fontFamily,
                        t.displayLarge.fontFamily,
                        t.displayMedium.fontFamily,
                        t.displaySmall.fontFamily,
                        t.headlineLarge.fontFamily,
                        t.headlineMedium.fontFamily,
                        t.headlineSmall.fontFamily,
                        t.titleLarge.fontFamily,
                        t.titleMedium.fontFamily,
                        t.titleSmall.fontFamily,
                        t.bodyLarge.fontFamily,
                        t.bodyMedium.fontFamily,
                        t.bodySmall.fontFamily,
                        t.labelLarge.fontFamily,
                        t.labelMedium.fontFamily,
                        t.labelSmall.fontFamily
                    )
                )
            }
        }

        composeTestRule.waitForIdle()
        resolvedFamilies.forEach { family ->
            assertEquals(GoogleSansFlex, family)
        }
    }
}
