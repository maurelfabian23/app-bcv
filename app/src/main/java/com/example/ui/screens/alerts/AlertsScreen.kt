package com.example.ui.screens.alerts

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import android.widget.Toast
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import com.example.R
import androidx.compose.ui.res.stringResource
import androidx.compose.material3.Tab
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.example.data.local.AlertDirection
import com.example.data.local.AlertEntity
import com.example.data.local.RateEntity
import com.example.data.notifications.RateNotificationSetting
import com.example.ui.components.CreateAlertDialog
import com.example.ui.theme.WarningAmber

/**
 * Acciones de la pantalla de alertas. La pantalla no conoce al ViewModel: recibe estas funciones desde
 * `MainActivity`, lo que permite previsualizarla y probarla de forma aislada.
 */
@Immutable
class AlertsScreenActions(
    // Notificaciones por tasa
    val onToggleNotification: (currencyId: String) -> Unit,
    val onToggleRise: (currencyId: String) -> Unit,
    val onToggleFall: (currencyId: String) -> Unit,
    val onSetThreshold: (currencyId: String, threshold: Double) -> Unit,
    val onSendTestNotification: (currencyName: String) -> Unit,
    val onSendTestBcv: () -> Unit,
    val onSendTestUsdt: () -> Unit,
    // Permisos y programación en segundo plano
    val isIgnoringBatteryOptimizations: () -> Boolean,
    val onRequestIgnoreBatteryOptimizations: () -> Unit,
    val canScheduleExactAlarms: () -> Boolean,
    val onRequestExactAlarmPermission: () -> Unit,
    val onRescheduleAlarms: () -> Unit,
    val onRescheduleAndSyncNow: () -> Unit,
    // Alertas de precio objetivo
    val onCreateAlert: (currencyId: String, currencyName: String, targetPrice: Double, direction: AlertDirection, note: String) -> Unit,
    val onToggleAlert: (AlertEntity) -> Unit,
    val onResetAlert: (AlertEntity) -> Unit,
    val onDeleteAlert: (AlertEntity) -> Unit
)

private const val TAB_PRICES = 0
private const val TAB_NOTIFICATIONS = 1

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AlertsScreen(
    alerts: List<AlertEntity>,
    rates: List<RateEntity>,
    notificationSettings: List<RateNotificationSetting>,
    actions: AlertsScreenActions,
    onOpenSettings: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current

    var showCreateDialog by rememberSaveable { mutableStateOf(false) }
    var selectedTab by rememberSaveable { mutableIntStateOf(TAB_PRICES) }
    var hasPostNotificationPermission by remember {
        mutableStateOf(
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED
            } else {
                true
            }
        )
    }

    var isBatteryIgnoring by remember {
        mutableStateOf(actions.isIgnoringBatteryOptimizations())
    }

    var canScheduleExact by remember {
        mutableStateOf(actions.canScheduleExactAlarms())
    }

    // Al volver de los ajustes del sistema se releen los permisos; si se concedió la alarma exacta,
    // se reprograman las alarmas para que dejen de ser inexactas.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        isBatteryIgnoring = actions.isIgnoringBatteryOptimizations()
        val exactNow = actions.canScheduleExactAlarms()
        if (exactNow && !canScheduleExact) actions.onRescheduleAlarms()
        canScheduleExact = exactNow
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            hasPostNotificationPermission = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        hasPostNotificationPermission = isGranted
    }

    /** Ejecuta [action] si hay permiso de notificaciones; si no, lo solicita (Android 13+). */
    fun withNotificationPermission(action: () -> Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !hasPostNotificationPermission) {
            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            action()
        }
    }

    val triggeredAlerts = remember(alerts) { alerts.filter { it.isTriggered } }
    val activeAlerts = remember(alerts) { alerts.filter { !it.isTriggered && it.isActive } }
    val inactiveAlerts = remember(alerts) { alerts.filter { !it.isTriggered && !it.isActive } }

    val ratesMap = remember(rates) { rates.associateBy { it.currencyId } }

    Box(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .testTag("alerts_screen"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item(key = "alerts_header", contentType = "header") {
                AlertsHeader(onOpenSettings = onOpenSettings)
            }

            // Dos secciones separadas: alertas de precio y notificaciones/permisos
            item(key = "alerts_tabs", contentType = "tabs") {
                PrimaryTabRow(selectedTabIndex = selectedTab, modifier = Modifier.testTag("alerts_tabs")) {
                    Tab(
                        selected = selectedTab == TAB_PRICES,
                        onClick = { selectedTab = TAB_PRICES },
                        text = { Text(stringResource(R.string.alerts_tab_prices), fontWeight = FontWeight.Bold) },
                        modifier = Modifier.testTag("alerts_tab_prices")
                    )
                    Tab(
                        selected = selectedTab == TAB_NOTIFICATIONS,
                        onClick = { selectedTab = TAB_NOTIFICATIONS },
                        text = { Text(stringResource(R.string.alerts_tab_notifications), fontWeight = FontWeight.Bold) },
                        modifier = Modifier.testTag("alerts_tab_notifications")
                    )
                }
            }

            if (selectedTab == TAB_PRICES) {
                // SECTION 2: LÍMITES Y ALERTAS DE PRECIO OBJETIVO
                item(key = "section_2_header", contentType = "section_header") {
                    PriceAlertsHeader(onCreate = { showCreateDialog = true })
                }

                // Triggered alerts list
                if (triggeredAlerts.isNotEmpty()) {
                    item(key = "triggered_alerts_title", contentType = "sub_header") {
                        Text(
                            text = "DISPARADAS (${triggeredAlerts.size})",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.5.sp
                            ),
                            color = WarningAmber
                        )
                    }

                    items(
                        items = triggeredAlerts,
                        key = { it.id },
                        contentType = { "triggered_alert_card" }
                    ) { alert ->
                        TriggeredAlertCard(
                            alert = alert,
                            onReactivate = { actions.onResetAlert(alert) },
                            onDelete = { actions.onDeleteAlert(alert) },
                            modifier = Modifier.animateItem()
                        )
                    }
                }

                // Active custom alerts list
                if (activeAlerts.isNotEmpty()) {
                    item(key = "active_alerts_title", contentType = "sub_header") {
                        Text(
                            text = "ACTIVAS (${activeAlerts.size})",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 1.5.sp
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    items(
                        items = activeAlerts,
                        key = { it.id },
                        contentType = { "active_alert_card" }
                    ) { alert ->
                        ActiveAlertCard(
                            alert = alert,
                            onToggle = { actions.onToggleAlert(alert) },
                            onDelete = { actions.onDeleteAlert(alert) },
                            modifier = Modifier.animateItem()
                        )
                    }
                }

                // Inactive custom alerts list
                if (inactiveAlerts.isNotEmpty()) {
                    item(key = "inactive_alerts_title", contentType = "sub_header") {
                        Text(
                            text = "PAUSADAS (${inactiveAlerts.size})",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 1.5.sp
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    items(
                        items = inactiveAlerts,
                        key = { it.id },
                        contentType = { "inactive_alert_card" }
                    ) { alert ->
                        InactiveAlertCard(
                            alert = alert,
                            onToggle = { actions.onToggleAlert(alert) },
                            onDelete = { actions.onDeleteAlert(alert) },
                            modifier = Modifier.animateItem()
                        )
                    }
                }
            } else {
                // Notification Permission Banner if needed
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !hasPostNotificationPermission) {
                    item(key = "notification_permission_banner", contentType = "banner") {
                        NotificationPermissionBanner(
                            onRequestPermission = { permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) }
                        )
                    }
                }

                // Banner de optimización de batería
                if (!isBatteryIgnoring) {
                    item(key = "battery_optimization_banner", contentType = "banner") {
                        BatteryOptimizationBanner(
                            onAdjust = {
                                actions.onRequestIgnoreBatteryOptimizations()
                                isBatteryIgnoring = actions.isIgnoringBatteryOptimizations()
                            }
                        )
                    }
                }

                // Banner de alarmas exactas (Android 12+): sin el permiso, la hora de los avisos puede retrasarse
                if (!canScheduleExact) {
                    item(key = "exact_alarm_banner", contentType = "banner") {
                        ExactAlarmBanner(onRequest = actions.onRequestExactAlarmPermission)
                    }
                }

                // SECTION 1: NOTIFICACIONES AUTOMÁTICAS DE VARIACIÓN (ALZAS Y BAJAS)
                item(key = "section_1_header", contentType = "section_header") {
                    NotificationSectionHeader()
                }

                // Currency Subscription Cards
                items(
                    items = notificationSettings,
                    key = { it.currencyId },
                    contentType = { "currency_notification_card" }
                ) { setting ->
                    CurrencyNotificationCard(
                        setting = setting,
                        currentRate = ratesMap[setting.currencyId],
                        onToggleEnabled = { actions.onToggleNotification(setting.currencyId) },
                        onToggleRise = { actions.onToggleRise(setting.currencyId) },
                        onToggleFall = { actions.onToggleFall(setting.currencyId) },
                        onSelectThreshold = { threshold -> actions.onSetThreshold(setting.currencyId, threshold) },
                        onSendTest = {
                            withNotificationPermission { actions.onSendTestNotification(setting.currencyName) }
                        },
                        modifier = Modifier.animateItem()
                    )
                }

                // Card informativa y de prueba para ejecución en segundo plano
                item(key = "background_sync_info_card", contentType = "info_card") {
                    BackgroundSyncInfoCard(
                        onTestBcv = {
                            withNotificationPermission {
                                actions.onSendTestBcv()
                                Toast.makeText(context, "Notificación BCV 8:00 AM enviada.", Toast.LENGTH_SHORT).show()
                            }
                        },
                        onTestUsdt = {
                            withNotificationPermission {
                                actions.onSendTestUsdt()
                                Toast.makeText(context, "Notificación USDT enviada.", Toast.LENGTH_SHORT).show()
                            }
                        },
                        onSyncNow = {
                            actions.onRescheduleAndSyncNow()
                            Toast.makeText(context, "Alarmas y sincronización reprogramadas con éxito.", Toast.LENGTH_SHORT).show()
                        }
                    )
                }
            }

            item(key = "alerts_bottom_spacer", contentType = "spacer") {
                Spacer(modifier = Modifier.height(72.dp))
            }
        }

        if (selectedTab == TAB_PRICES) {
            // Floating Action Button to create custom target alert
            FloatingActionButton(
                onClick = { showCreateDialog = true },
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(24.dp)
                    .testTag("fab_create_alert"),
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                shape = RoundedCornerShape(18.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Default.Add, contentDescription = "Nuevo Límite")
                    Text("Nuevo Límite", fontWeight = FontWeight.ExtraBold)
                }
            }
        }
    }

    if (showCreateDialog) {
        CreateAlertDialog(
            initialRate = rates.firstOrNull(),
            allRates = rates,
            onDismiss = { showCreateDialog = false },
            onSaveAlert = { currencyId, currencyName, targetPrice, direction, note ->
                actions.onCreateAlert(currencyId, currencyName, targetPrice, direction, note)
            }
        )
    }
}
