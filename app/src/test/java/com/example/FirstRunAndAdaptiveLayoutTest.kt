package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

private class OnboardingResetRule : org.junit.rules.ExternalResource() {
    override fun before() = setOnboardingDone(false)
}

/** Primer arranque: aparece la guía de permisos y, al omitirla, la app queda usable. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h900dp-xxhdpi", sdk = [36])
class FirstRunTest {

    private val composeRule = createAndroidComposeRule<MainActivity>()

    @get:Rule val chain: RuleChain = RuleChain.outerRule(OnboardingResetRule()).around(composeRule)

    private val rule get() = composeRule

    @Test
    fun onboardingIsShownOnFirstRunAndSkipLeadsToTheApp() {
        rule.waitUntil(5_000) {
            rule.onAllNodesWithTagExists("onboarding_screen")
        }
        rule.onNodeWithTag("onboarding_screen").assertIsDisplayed()

        rule.onNodeWithTag("onboarding_skip").performClick()
        rule.waitUntil(5_000) { !rule.onAllNodesWithTagExists("onboarding_screen") }

        rule.onNodeWithTag("main_navigation_bar").assertIsDisplayed()
    }

    private fun androidx.compose.ui.test.junit4.AndroidComposeTestRule<*, *>.onAllNodesWithTagExists(tag: String) =
        onAllNodes(androidx.compose.ui.test.hasTestTag(tag)).fetchSemanticsNodes().isNotEmpty()
}

/** En pantallas anchas la navegación pasa a un rail lateral en lugar de la barra inferior. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w900dp-h600dp-xhdpi", sdk = [36])
class AdaptiveLayoutTest {

    private val composeRule = createAndroidComposeRule<MainActivity>()

    @get:Rule val chain: RuleChain = RuleChain.outerRule(OnboardingDoneRule()).around(composeRule)

    @Test
    fun wideScreenUsesNavigationRailAndStillNavigates() {
        composeRule.onNodeWithTag("main_navigation_rail").assertIsDisplayed()
        composeRule.onNodeWithTag("nav_charts").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("chart_history_screen").assertIsDisplayed()
    }
}
