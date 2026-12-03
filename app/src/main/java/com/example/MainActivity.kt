package com.example

import android.animation.AnimatorSet
import android.animation.ObjectAnimator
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
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExitTransition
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
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.CurrencyExchange
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.ShowChart
import androidx.compose.material.icons.outlined.Calculate
import androidx.compose.material.icons.outlined.CurrencyExchange
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.ShowChart
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.screens.alerts.AlertsScreen
import com.example.ui.screens.ChartHistoryScreen
import com.example.ui.screens.RatesDashboardScreen
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.viewmodel.AlertsViewModel
import com.example.ui.viewmodel.AppViewModelProvider
import com.example.ui.viewmodel.ConverterViewModel
import com.example.ui.viewmodel.RatesViewModel
import com.example.ui.viewmodel.SettingsViewModel
import com.example.ui.screens.settings.SettingsActions
import com.example.ui.screens.settings.SettingsScreen
import com.example.ui.screens.onboarding.OnboardingActions
import com.example.ui.screens.onboarding.OnboardingScreen
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.platform.LocalConfiguration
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
    settingsViewModel: SettingsViewModel = viewModel(factory = AppViewModelProvider.Factory),
    converterViewModel: ConverterViewModel = viewModel(factory = AppViewModelProvider.Factory),
    alertsViewModel: AlertsViewModel = viewModel(factory = AppViewModelProvider.Factory)
) {
    // Estado guardable: la pestaña y la pantalla de ajustes sobreviven a rotaciones y a la recreación del proceso.
    var currentDestination by rememberSaveable { mutableStateOf(AppDestination.RATES) }
    var showSettings by rememberSaveable { mutableStateOf(false) }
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
    val settingsState by settingsViewModel.settings.collectAsStateWithLifecycle()
    val onboardingDone by viewModel.onboardingDone.collectAsStateWithLifecycle()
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
    // En pantallas anchas (tablet o móvil en horizontal) la navegación pasa a un rail lateral.
    val isWide = LocalConfiguration.current.screenWidthDp >= WIDE_LAYOUT_MIN_WIDTH_DP

    val settingsActions = remember(settingsViewModel) {
        SettingsActions(
            onBack = { showSettings = false },
            onThemeMode = settingsViewModel::setThemeMode,
            onDynamicColor = settingsViewModel::setDynamicColor,
            onLowDataMode = settingsViewModel::setLowDataMode,
            onSyncInterval = settingsViewModel::setSyncInterval,
            onBcvHour = settingsViewModel::setBcvReportHour,
            onUsdtStartHour = settingsViewModel::setUsdtStartHour,
            onUsdtEndHour = settingsViewModel::setUsdtEndHour
        )
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background,
            bottomBar = {
                if (!isWide) {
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
                                icon = { DestinationIcon(destination, isSelected, triggeredAlertsCount) },
                                label = { DestinationLabel(destination, isSelected) },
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
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (isWide) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.testTag("main_navigation_rail")
                    ) {
                        Spacer(modifier = Modifier.weight(1f))
                        AppDestination.entries.forEach { destination ->
                            val isSelected = destination == currentDestination
                            NavigationRailItem(
                                selected = isSelected,
                                onClick = { currentDestination = destination },
                                icon = { DestinationIcon(destination, isSelected, triggeredAlertsCount) },
                                label = { DestinationLabel(destination, isSelected) },
                                modifier = Modifier.testTag(destination.testTag)
                            )
                        }
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    Box(modifier = Modifier.widthIn(max = MAX_CONTENT_WIDTH_DP.dp).fillMaxSize()) {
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
                                    onOpenSettings = { showSettings = true }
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
                                    onOpenSettings = { showSettings = true }
                                )
                            }
                        }
                    }
                    }
                }
            }
        }

        // Ajustes: pantalla propia sobre la navegación; Atrás la cierra.
        if (showSettings) {
            BackHandler { showSettings = false }
        }
        // Solo se anima la entrada (deslizamiento desde la derecha + fundido); el cierre es inmediato.
        AnimatedVisibility(
            visible = showSettings,
            enter = slideInHorizontally(
                initialOffsetX = { fullWidth -> fullWidth },
                animationSpec = tween(320, easing = FastOutSlowInEasing)
            ) + fadeIn(animationSpec = tween(320, easing = FastOutSlowInEasing)),
            exit = ExitTransition.None
        ) {
            SettingsScreen(
                settings = settingsState,
                versionName = BuildConfig.VERSION_NAME,
                actions = settingsActions
            )
        }

        // Guía inicial de permisos: solo la primera vez y siempre omitible.
        if (!onboardingDone) {
            OnboardingScreen(
                actions = OnboardingActions(
                    isIgnoringBatteryOptimizations = alertsViewModel::isIgnoringBatteryOptimizations,
                    onRequestIgnoreBatteryOptimizations = alertsViewModel::requestIgnoreBatteryOptimizations,
                    canScheduleExactAlarms = alertsViewModel::canScheduleExactAlarms,
                    onRequestExactAlarmPermission = alertsViewModel::requestExactAlarmPermission,
                    onFinish = settingsViewModel::completeOnboarding
                )
            )
        }
    }
}

@Composable
private fun DestinationIcon(destination: AppDestination, isSelected: Boolean, triggeredAlertsCount: Int) {
    val icon = if (isSelected) destination.selectedIcon else destination.unselectedIcon
    if (destination == AppDestination.ALERTS && triggeredAlertsCount > 0) {
        BadgedBox(badge = { Badge { Text(triggeredAlertsCount.toString()) } }) {
            Icon(imageVector = icon, contentDescription = stringResource(destination.titleRes))
        }
    } else {
        Icon(imageVector = icon, contentDescription = stringResource(destination.titleRes))
    }
}

@Composable
private fun DestinationLabel(destination: AppDestination, isSelected: Boolean) {
    Text(
        text = stringResource(destination.titleRes),
        style = MaterialTheme.typography.labelSmall,
        fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.Bold
    )
}

/** Ancho mínimo (dp) a partir del cual se usa el rail lateral en vez de la barra inferior. */
private const val WIDE_LAYOUT_MIN_WIDTH_DP = 600

/** Ancho máximo (dp) del contenido para que no se estire en tablets. */
private const val MAX_CONTENT_WIDTH_DP = 840
