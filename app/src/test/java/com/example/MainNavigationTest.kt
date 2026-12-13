package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Navegación principal: la pestaña sobrevive a la rotación y Atrás vuelve primero a "Tasas". */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h900dp-xxhdpi", sdk = [36])
class MainNavigationTest {

    private val composeRule = createAndroidComposeRule<MainActivity>()

    @get:Rule val chain: RuleChain = RuleChain.outerRule(OnboardingDoneRule()).around(composeRule)

    private val rule get() = composeRule

    private fun pressBack() {
        rule.runOnUiThread { rule.activity.onBackPressedDispatcher.onBackPressed() }
        rule.waitForIdle()
    }

    @Test
    fun selectedTabSurvivesActivityRecreation() {
        rule.onNodeWithTag("nav_charts").performClick()
        rule.waitForIdle()
        rule.onNodeWithTag("chart_history_screen").assertIsDisplayed()

        rule.activityRule.scenario.recreate()
        rule.waitForIdle()

        rule.onNodeWithTag("chart_history_screen").assertIsDisplayed()
    }

    @Test
    fun backFromAnotherTabReturnsToRatesInsteadOfLeavingTheApp() {
        rule.onNodeWithTag("nav_alerts").performClick()
        rule.waitForIdle()
        rule.onNodeWithTag("alerts_screen").assertIsDisplayed()

        pressBack()

        rule.onNodeWithTag("rates_dashboard_screen").assertIsDisplayed()
        assertFalse(rule.activity.isFinishing)
    }

    @Test
    fun horizontalSwipeChangesBetweenScreens() {
        rule.onNodeWithTag("rates_dashboard_screen").assertIsDisplayed()

        rule.onNodeWithTag("main_pager").performTouchInput { swipeLeft() }
        rule.waitForIdle()
        rule.onNodeWithTag("chart_history_screen").assertIsDisplayed()

        rule.onNodeWithTag("main_pager").performTouchInput { swipeRight() }
        rule.waitForIdle()
        rule.onNodeWithTag("rates_dashboard_screen").assertIsDisplayed()
    }
}
