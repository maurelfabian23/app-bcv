package com.example

import android.animation.AnimatorSet
import android.animation.ObjectAnimator
import android.os.Build
import android.os.Bundle
import android.view.View
import android.view.animation.AccelerateDecelerateInterpolator
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.annotation.StringRes
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.core.animation.doOnEnd
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CurrencyExchange
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.DataUsage
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.ShowChart
import androidx.compose.material.icons.outlined.Calculate
import androidx.compose.material.icons.outlined.CurrencyExchange
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.ShowChart
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.screens.alerts.AlertsScreen
import com.example.ui.screens.ChartHistoryScreen
import com.example.ui.screens.RatesDashboardScreen
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.theme.ThemeMode
import com.example.ui.viewmodel.AlertsViewModel
import com.example.ui.viewmodel.AppViewModelProvider
import com.example.ui.viewmodel.ConverterViewModel
import com.example.ui.viewmodel.RatesViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.screens.converter.ConverterContent
import com.example.ui.screens.alerts.AlertsScreenActions

enum class AppDestination(
    @StringRes val titleRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
) {
    RATES(R.string.nav_rates, Icons.Filled.CurrencyExchange, Icons.Outlined.CurrencyExchange, "nav_rates"),
    CHART(R.string.nav_charts, Icons.Filled.ShowChart, Icons.Outlined.ShowChart, "nav_charts"),
    CONVERTER(R.string.nav_converter, Icons.Filled.Calculate, Icons.Outlined.Calculate, "nav_converter"),
    ALERTS(R.string.nav_alerts, Icons.Filled.Notifications, Icons.Outlined.Notifications, "nav_alerts")
}

class MainActivity : ComponentActivity() {
    private val viewModel: RatesViewModel by viewModels { AppViewModelProvider.Factory }

    override fun onCreate(savedInstanceState: Bundle?) {
        val splashScreen = installSplashScreen()
        super.onCreate(savedInstanceState)

        // El splash espera a las preferencias guardadas (tema) sin bloquear el hilo principal.
        splashScreen.setKeepOnScreenCondition { !viewModel.settingsLoaded.value }

        // Custom smooth exit animation for the splash screen icon
        splashScreen.setOnExitAnimationListener { splashScreenViewProvider ->
            val iconView = splashScreenViewProvider.iconView
            val splashView = splashScreenViewProvider.view

            val scaleX = ObjectAnimator.ofFloat(iconView, View.SCALE_X, 1.0f, 1.25f)
            val scaleY = ObjectAnimator.ofFloat(iconView, View.SCALE_Y, 1.0f, 1.25f)
            val alpha = ObjectAnimator.ofFloat(splashView, View.ALPHA, 1.0f, 0.0f)

            AnimatorSet().apply {
                duration = 450L
                interpolator = AccelerateDecelerateInterpolator()
                playTogether(scaleX, scaleY, alpha)
                doOnEnd {
                    splashScreenViewProvider.remove()
                }
                start()
            }
        }

        enableEdgeToEdge()
        setContent {
            val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()
            val dynamicColor by viewModel.dynamicColor.collectAsStateWithLifecycle()

            MyApplicationTheme(
                themeMode = themeMode,
                dynamicColor = dynamicColor
            ) {
                MainAppContent(viewModel = viewModel)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainAppContent(
    viewModel: RatesViewModel,
    converterViewModel: ConverterViewModel = viewModel(factory = AppViewModelProvider.Factory),
    alertsViewModel: AlertsViewModel = viewModel(factory = AppViewModelProvider.Factory)
) {
    // Estado guardable: la pestaña y la hoja de ajustes sobreviven a rotaciones y a la recreación del proceso.
    var currentDestination by rememberSaveable { mutableStateOf(AppDestination.RATES) }
    var showSettingsSheet by rememberSaveable { mutableStateOf(false) }
    // Conserva el estado (scroll, campos) de cada pestaña al cambiar entre ellas.
    val saveableStateHolder = rememberSaveableStateHolder()

    // Atrás desde cualquier pestaña vuelve primero a "Tasas"; solo desde "Tasas" se sale de la app.
    BackHandler(enabled = currentDestination != AppDestination.RATES) {
        currentDestination = AppDestination.RATES
    }

    val rates by viewModel.ratesState.collectAsStateWithLifecycle()
    val alerts by alertsViewModel.alertsState.collectAsStateWithLifecycle()
    val isRefreshing by viewModel.isRefreshing.collectAsStateWithLifecycle()
    val errorMessage by viewModel.errorMessage.collectAsStateWithLifecycle()
    val lowDataMode by viewModel.lowDataMode.collectAsStateWithLifecycle()
    val lastRefreshTimestamp by viewModel.lastRefreshTimestamp.collectAsStateWithLifecycle()
    val selectedCurrencyId by viewModel.selectedChartCurrencyId.collectAsStateWithLifecycle()
    val selectedTimeframe by viewModel.selectedTimeframe.collectAsStateWithLifecycle()
    val historyData by viewModel.chartHistoryData.collectAsStateWithLifecycle()
    val converterState by converterViewModel.converterState.collectAsStateWithLifecycle()
    val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()
    val dynamicColor by viewModel.dynamicColor.collectAsStateWithLifecycle()
    val notificationSettings by alertsViewModel.notificationSettings.collectAsStateWithLifecycle()

    val alertsActions = remember(alertsViewModel) {
        AlertsScreenActions(
            onToggleNotification = alertsViewModel::toggleCurrencyNotification,
            onToggleRise = alertsViewModel::toggleNotifyOnRise,
            onToggleFall = alertsViewModel::toggleNotifyOnFall,
            onSetThreshold = alertsViewModel::setNotificationThreshold,
            onSendTestNotification = alertsViewModel::sendTestNotification,
            onSendTestBcv = alertsViewModel::sendTestBcvMorningNotification,
            onSendTestUsdt = alertsViewModel::sendTestUsdtScheduledNotification,
            isIgnoringBatteryOptimizations = alertsViewModel::isIgnoringBatteryOptimizations,
            onRequestIgnoreBatteryOptimizations = alertsViewModel::requestIgnoreBatteryOptimizations,
            canScheduleExactAlarms = alertsViewModel::canScheduleExactAlarms,
            onRequestExactAlarmPermission = alertsViewModel::requestExactAlarmPermission,
            onRescheduleAlarms = alertsViewModel::rescheduleAllAlarms,
            onRescheduleAndSyncNow = alertsViewModel::rescheduleAndSyncNow,
            onCreateAlert = alertsViewModel::createAlert,
            onToggleAlert = alertsViewModel::toggleAlert,
            onResetAlert = alertsViewModel::resetAlert,
            onDeleteAlert = alertsViewModel::deleteAlert
        )
    }

    val triggeredAlertsCount = alerts.count { it.isTriggered }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            NavigationBar(
                containerColor = MaterialTheme.colorScheme.surface,
                tonalElevation = 6.dp,
                modifier = Modifier.testTag("main_navigation_bar")
            ) {
                AppDestination.entries.forEach { destination ->
                    val isSelected = destination == currentDestination
                    NavigationBarItem(
                        selected = isSelected,
                        onClick = { currentDestination = destination },
                        icon = {
                            if (destination == AppDestination.ALERTS && triggeredAlertsCount > 0) {
                                BadgedBox(
                                    badge = {
                                        Badge { Text(triggeredAlertsCount.toString()) }
                                    }
                                ) {
                                    Icon(
                                        imageVector = if (isSelected) destination.selectedIcon else destination.unselectedIcon,
                                        contentDescription = stringResource(destination.titleRes)
                                    )
                                }
                            } else {
                                Icon(
                                    imageVector = if (isSelected) destination.selectedIcon else destination.unselectedIcon,
                                    contentDescription = stringResource(destination.titleRes)
                                )
                            }
                        },
                        label = {
                            Text(
                                text = stringResource(destination.titleRes),
                                fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.Bold,
                                fontSize = 11.sp
                            )
                        },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = MaterialTheme.colorScheme.primary,
                            selectedTextColor = MaterialTheme.colorScheme.primary,
                            indicatorColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
                        ),
                        modifier = Modifier.testTag(destination.testTag)
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            AnimatedContent(
                targetState = currentDestination,
                transitionSpec = {
                    val isForward = targetState.ordinal > initialState.ordinal
                    val enterTransition = slideInHorizontally(
                        initialOffsetX = { fullWidth -> if (isForward) (fullWidth * 0.20f).toInt() else -(fullWidth * 0.20f).toInt() },
                        animationSpec = spring(stiffness = Spring.StiffnessMediumLow)
                    ) + fadeIn(animationSpec = tween(280, easing = FastOutSlowInEasing))

                    val exitTransition = slideOutHorizontally(
                        targetOffsetX = { fullWidth -> if (isForward) -(fullWidth * 0.20f).toInt() else (fullWidth * 0.20f).toInt() },
                        animationSpec = spring(stiffness = Spring.StiffnessMediumLow)
                    ) + fadeOut(animationSpec = tween(200, easing = FastOutSlowInEasing))

                    enterTransition togetherWith exitTransition
                },
                label = "screen_transition"
            ) { destination ->
                saveableStateHolder.SaveableStateProvider(destination.name) {
                    when (destination) {
                        AppDestination.RATES -> RatesDashboardScreen(
                            rates = rates,
                            alerts = alerts,
                            isRefreshing = isRefreshing,
                            errorMessage = errorMessage,
                            lowDataMode = lowDataMode,
                            lastUpdatedTimestamp = lastRefreshTimestamp,
                            onRefresh = { viewModel.refreshRates() },
                            onDismissError = viewModel::clearError,
                            onToggleLowDataMode = viewModel::toggleLowDataMode,
                            onCreateAlert = alertsViewModel::createAlert,
                            onNavigateToChart = { currencyId ->
                                viewModel.selectChartCurrency(currencyId)
                                currentDestination = AppDestination.CHART
                            },
                            onNavigateToConverter = { currencyId ->
                                converterViewModel.setSourceCurrency(currencyId)
                                currentDestination = AppDestination.CONVERTER
                            },
                            onNavigateToAlerts = {
                                currentDestination = AppDestination.ALERTS
                            },
                            onOpenSettings = { showSettingsSheet = true }
                        )
                        AppDestination.CHART -> ChartHistoryScreen(
                            rates = rates,
                            selectedCurrencyId = selectedCurrencyId,
                            selectedTimeframe = selectedTimeframe,
                            historyData = historyData,
                            onSelectCurrency = viewModel::selectChartCurrency,
                            onSelectTimeframe = viewModel::selectTimeframe
                        )
                        AppDestination.CONVERTER -> ConverterContent(
                            converterState = converterState,
                            rates = rates,
                            onAmountChange = converterViewModel::setInput,
                            onSourceChange = converterViewModel::setSourceCurrency,
                            onTargetChange = converterViewModel::setTargetCurrency,
                            onSwap = converterViewModel::swapCurrencies,
                            onPreset = converterViewModel::addPreset,
                            onClear = converterViewModel::clearInput
                        )
                        AppDestination.ALERTS -> AlertsScreen(
                            alerts = alerts,
                            rates = rates,
                            notificationSettings = notificationSettings,
                            actions = alertsActions,
                            onOpenSettings = { showSettingsSheet = true }
                        )
                    }
                }
            }
        }
    }

    // Settings Modal Sheet
    if (showSettingsSheet) {
        val sheetState = rememberModalBottomSheetState()
        val scope = rememberCoroutineScope()

        ModalBottomSheet(
            onDismissRequest = { showSettingsSheet = false },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 8.dp)
                    .padding(bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.settings_title),
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    IconButton(onClick = { showSettingsSheet = false }) {
                        Icon(Icons.Default.Close, contentDescription = stringResource(R.string.settings_close))
                    }
                }

                // Theme Mode Selector
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = stringResource(R.string.settings_appearance),
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        val modes = listOf(
                            ThemeMode.SYSTEM to stringResource(R.string.settings_theme_system),
                            ThemeMode.DARK to stringResource(R.string.settings_theme_dark),
                            ThemeMode.LIGHT to stringResource(R.string.settings_theme_light)
                        )
                        modes.forEachIndexed { index, (mode, label) ->
                            SegmentedButton(
                                shape = SegmentedButtonDefaults.itemShape(index = index, count = modes.size),
                                onClick = { viewModel.setThemeMode(mode) },
                                selected = themeMode == mode,
                                label = { Text(label, fontSize = 12.sp, fontWeight = if (themeMode == mode) FontWeight.ExtraBold else FontWeight.Bold) }
                            )
                        }
                    }

                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Palette,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Column {
                                    Text(
                                        text = stringResource(R.string.settings_dynamic_color_title),
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = stringResource(R.string.settings_dynamic_color_desc),
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Switch(
                                checked = dynamicColor,
                                onCheckedChange = { checked -> viewModel.setDynamicColor(checked) }
                            )
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))

                // Low Data Mode
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.DataUsage,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Column {
                            Text(
                                text = stringResource(R.string.settings_low_data_title),
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = stringResource(R.string.settings_low_data_desc),
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Switch(
                        checked = lowDataMode,
                        onCheckedChange = { viewModel.toggleLowDataMode() }
                    )
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))

                // Information
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Info,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = stringResource(R.string.settings_sources_title),
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Text(
                            text = stringResource(R.string.settings_sources_body),
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}
