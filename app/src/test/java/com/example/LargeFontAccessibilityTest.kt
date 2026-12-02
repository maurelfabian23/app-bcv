package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ActivityScenario
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** Con el texto del sistema al 150 % la navegación y las pantallas principales siguen siendo usables. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h900dp-xxhdpi", sdk = [36])
class LargeFontAccessibilityTest {

    @get:Rule val rule = createEmptyComposeRule()

    private lateinit var scenario: ActivityScenario<MainActivity>

    @Before
    fun setUp() {
        markOnboardingDone()
        RuntimeEnvironment.setFontScale(1.5f)
        scenario = ActivityScenario.launch(MainActivity::class.java)
        scenario.onActivity { assertEquals(1.5f, it.resources.configuration.fontScale, 0.001f) }
    }

    @After
    fun tearDown() {
        scenario.close()
    }

    @Test
    fun everyTabRendersWithLargeFonts() {
        listOf(
            "nav_rates" to "rates_dashboard_screen",
            "nav_charts" to "chart_history_screen",
            "nav_alerts" to "alerts_screen"
        ).forEach { (nav, screen) ->
            rule.onNodeWithTag(nav).assertIsDisplayed().performClick()
            rule.waitForIdle()
            rule.onNodeWithTag(screen).assertIsDisplayed()
        }
    }

    @Test
    fun freshnessBadgeIsShownOnTheDashboard() {
        rule.onNodeWithTag("rates_freshness_label").assertIsDisplayed()
    }
}
