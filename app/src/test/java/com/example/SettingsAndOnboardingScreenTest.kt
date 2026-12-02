package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import com.example.data.preferences.AppSettings
import com.example.ui.screens.onboarding.OnboardingActions
import com.example.ui.screens.onboarding.OnboardingScreen
import com.example.ui.screens.settings.SettingsActions
import com.example.ui.screens.settings.SettingsScreen
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.theme.ThemeMode
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Pantallas de ajustes y guía inicial, probadas de forma aislada (sin ViewModel). */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h900dp-xxhdpi", sdk = [36])
class SettingsAndOnboardingScreenTest {

    @get:Rule val rule = createComposeRule()

    private class Recorder {
        var interval: Int? = null
        var bcvHour: Int? = null
        var usdtStart: Int? = null
        var usdtEnd: Int? = null
        var backCount = 0

        fun actions() = SettingsActions(
            onBack = { backCount++ },
            onThemeMode = { _: ThemeMode -> },
            onDynamicColor = {},
            onLowDataMode = {},
            onSyncInterval = { interval = it },
            onBcvHour = { bcvHour = it },
            onUsdtStartHour = { usdtStart = it },
            onUsdtEndHour = { usdtEnd = it }
        )
    }

    private fun showSettings(recorder: Recorder, settings: AppSettings = AppSettings()) {
        rule.setContent {
            MyApplicationTheme(themeMode = ThemeMode.LIGHT, dynamicColor = false) {
                SettingsScreen(settings = settings, versionName = "9.9", actions = recorder.actions())
            }
        }
    }

    @Test
    fun syncIntervalAndHourControlsEmitTheChosenValue() {
        val recorder = Recorder()
        showSettings(recorder)

        rule.onNodeWithTag("sync_interval_60").performClick()
        rule.onNodeWithTag("bcv_hour_plus").performClick()
        rule.onNodeWithTag("usdt_start_minus").performClick()
        rule.onNodeWithTag("usdt_end_plus").performClick()
        rule.onNodeWithTag("settings_back").performClick()

        assertEquals(60, recorder.interval)
        assertEquals(9, recorder.bcvHour)
        assertEquals(7, recorder.usdtStart)
        assertEquals(23, recorder.usdtEnd)
        assertEquals(1, recorder.backCount)
    }

    @Test
    fun hourSteppersStopAtTheirLimits() {
        showSettings(
            Recorder(),
            AppSettings(bcvReportHour = 12, usdtStartHour = 5)
        )

        rule.onNodeWithTag("bcv_hour_value").assertTextEquals("12:00")
        rule.onNodeWithTag("bcv_hour_plus").assertIsNotEnabled()
        rule.onNodeWithTag("usdt_start_minus").assertIsNotEnabled()
    }

    @Test
    fun onboardingCanBeSkippedAndFinishesOnce() {
        var finished = 0
        rule.setContent {
            MyApplicationTheme(themeMode = ThemeMode.LIGHT, dynamicColor = false) {
                OnboardingScreen(
                    OnboardingActions(
                        isIgnoringBatteryOptimizations = { false },
                        onRequestIgnoreBatteryOptimizations = {},
                        canScheduleExactAlarms = { false },
                        onRequestExactAlarmPermission = {},
                        onFinish = { finished++ }
                    )
                )
            }
        }

        rule.onNodeWithTag("onboarding_screen").assertIsDisplayed()
        rule.onNodeWithTag("onboarding_battery_allow").assertIsDisplayed()
        rule.onNodeWithTag("onboarding_skip").performClick()

        assertEquals(1, finished)
    }
}
