package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import com.example.ui.screens.alerts.AlertsScreen
import com.example.ui.screens.alerts.AlertsScreenActions
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.theme.ThemeMode
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Alertas separa las alertas de precio de las notificaciones y permisos. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h900dp-xxhdpi", sdk = [36])
class AlertsTabsTest {

    @get:Rule val rule = createComposeRule()

    @Test
    fun createButtonOnlyBelongsToThePriceAlertsSection() {
        rule.setContent {
            MyApplicationTheme(themeMode = ThemeMode.LIGHT, dynamicColor = false) {
                AlertsScreen(
                    alerts = emptyList(),
                    rates = emptyList(),
                    notificationSettings = emptyList(),
                    actions = AlertsScreenActions(
                        onToggleNotification = {}, onToggleRise = {}, onToggleFall = {},
                        onSetThreshold = { _, _ -> }, onSendTestNotification = {}, onSendTestBcv = {},
                        onSendTestUsdt = {}, isIgnoringBatteryOptimizations = { true },
                        onRequestIgnoreBatteryOptimizations = {}, canScheduleExactAlarms = { true },
                        onRequestExactAlarmPermission = {}, onRescheduleAlarms = {}, onRescheduleAndSyncNow = {},
                        onCreateAlert = { _, _, _, _, _ -> }, onToggleAlert = {}, onResetAlert = {}, onDeleteAlert = {}
                    )
                )
            }
        }

        rule.onNodeWithTag("fab_create_alert").assertIsDisplayed()

        rule.onNodeWithTag("alerts_tab_notifications").performClick()
        rule.waitForIdle()
        rule.onNodeWithTag("fab_create_alert").assertDoesNotExist()

        rule.onNodeWithTag("alerts_tab_prices").performClick()
        rule.waitForIdle()
        rule.onNodeWithTag("fab_create_alert").assertIsDisplayed()
    }
}
