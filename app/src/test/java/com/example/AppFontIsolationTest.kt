package com.example

import androidx.compose.ui.platform.LocalFontFamilyResolver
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

/** Verifica que las fuentes por defecto se resuelvan siempre con GoogleSansFlex de la app. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h900dp-xxhdpi", sdk = [36])
class AppFontIsolationTest {

    @get:Rule val composeTestRule = createComposeRule()

    @Test
    fun defaultAndSystemSansSerifFontsResolveToAppFont() {
        var resolvedNull: Any? = null
        var resolvedDefault: Any? = null
        var resolvedSansSerif: Any? = null
        var resolvedAppFont: Any? = null

        composeTestRule.setContent {
            MyApplicationTheme {
                val resolver = LocalFontFamilyResolver.current
                resolvedNull = resolver.resolve(null).value
                resolvedDefault = resolver.resolve(FontFamily.Default).value
                resolvedSansSerif = resolver.resolve(FontFamily.SansSerif).value
                resolvedAppFont = resolver.resolve(GoogleSansFlex).value
            }
        }

        composeTestRule.waitForIdle()
        assertEquals(resolvedAppFont, resolvedNull)
        assertEquals(resolvedAppFont, resolvedDefault)
        assertEquals(resolvedAppFont, resolvedSansSerif)
    }
}
