package com.example.ui.screens.settings

import android.os.Build
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.DataUsage
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.preferences.AppSettings
import com.example.ui.theme.ThemeMode

/** Acciones de la pantalla de ajustes; las provee `MainActivity` desde `SettingsViewModel`. */
@Immutable
class SettingsActions(
    val onBack: () -> Unit,
    val onThemeMode: (ThemeMode) -> Unit,
    val onDynamicColor: (Boolean) -> Unit,
    val onLowDataMode: (Boolean) -> Unit,
    val onSyncInterval: (Int) -> Unit,
    val onBcvHour: (Int) -> Unit,
    val onUsdtStartHour: (Int) -> Unit,
    val onUsdtEndHour: (Int) -> Unit
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    settings: AppSettings,
    versionName: String,
    actions: SettingsActions,
    modifier: Modifier = Modifier
) {
    Scaffold(
        modifier = modifier.fillMaxSize().testTag("settings_screen"),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = stringResource(R.string.settings_title),
                        style = MaterialTheme.typography.titleLarge
                    )
                },
                navigationIcon = {
                    IconButton(onClick = actions.onBack, modifier = Modifier.testTag("settings_back")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.settings_back))
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 8.dp)
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            AppearanceSection(settings, actions)
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))

            SwitchRow(
                iconTint = MaterialTheme.colorScheme.primary,
                title = stringResource(R.string.settings_low_data_title),
                description = stringResource(R.string.settings_low_data_desc),
                checked = settings.lowDataMode,
                onCheckedChange = actions.onLowDataMode,
                icon = { Icon(Icons.Default.DataUsage, contentDescription = null, tint = it) }
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))

            BackgroundSection(settings, actions)
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))

            AboutSection(versionName)
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

@Composable
private fun AppearanceSection(settings: AppSettings, actions: SettingsActions) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SectionTitle(stringResource(R.string.settings_appearance))
        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            val modes = listOf(
                ThemeMode.SYSTEM to stringResource(R.string.settings_theme_system),
                ThemeMode.DARK to stringResource(R.string.settings_theme_dark),
                ThemeMode.LIGHT to stringResource(R.string.settings_theme_light)
            )
            modes.forEachIndexed { index, (mode, label) ->
                SegmentedButton(
                    shape = SegmentedButtonDefaults.itemShape(index = index, count = modes.size),
                    onClick = { actions.onThemeMode(mode) },
                    selected = settings.themeMode == mode,
                    label = {
                        Text(
                            label,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (settings.themeMode == mode) FontWeight.Bold else FontWeight.Medium
                        )
                    }
                )
            }
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            SwitchRow(
                iconTint = MaterialTheme.colorScheme.primary,
                title = stringResource(R.string.settings_dynamic_color_title),
                description = stringResource(R.string.settings_dynamic_color_desc),
                checked = settings.dynamicColor,
                onCheckedChange = actions.onDynamicColor,
                icon = { Icon(Icons.Default.Palette, contentDescription = null, tint = it) }
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BackgroundSection(settings: AppSettings, actions: SettingsActions) {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        SectionTitle(stringResource(R.string.settings_section_background))

        // Frecuencia del worker periódico (FlowRow evita recortes con texto grande)
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            RowTitle(
                stringResource(R.string.settings_sync_interval_title),
                stringResource(R.string.settings_sync_interval_desc)
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                AppSettings.SYNC_INTERVAL_OPTIONS.forEach { minutes ->
                    FilterChip(
                        selected = settings.syncIntervalMinutes == minutes,
                        onClick = { actions.onSyncInterval(minutes) },
                        label = { Text(stringResource(R.string.settings_sync_interval_option, minutes)) },
                        modifier = Modifier.testTag("sync_interval_$minutes")
                    )
                }
            }
        }

        // Hora del reporte BCV
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            RowTitle(
                stringResource(R.string.settings_bcv_hour_title),
                stringResource(R.string.settings_bcv_hour_desc)
            )
            HourStepper(
                hour = settings.bcvReportHour,
                range = AppSettings.BCV_REPORT_HOUR_RANGE,
                onChange = actions.onBcvHour,
                tag = "bcv_hour"
            )
        }

        // Ventana del reporte USDT / silencio nocturno
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            RowTitle(
                stringResource(R.string.settings_usdt_window_title),
                stringResource(R.string.settings_usdt_window_desc)
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(stringResource(R.string.settings_usdt_from), style = MaterialTheme.typography.bodyMedium)
                HourStepper(
                    hour = settings.usdtStartHour,
                    range = AppSettings.USDT_START_HOUR_RANGE,
                    onChange = actions.onUsdtStartHour,
                    tag = "usdt_start"
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(stringResource(R.string.settings_usdt_until), style = MaterialTheme.typography.bodyMedium)
                HourStepper(
                    hour = settings.usdtEndHour,
                    range = AppSettings.USDT_END_HOUR_RANGE,
                    onChange = actions.onUsdtEndHour,
                    tag = "usdt_end"
                )
            }
        }
    }
}

@Composable
private fun AboutSection(versionName: String) {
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
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Text(
                text = stringResource(R.string.settings_sources_body),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = stringResource(R.string.settings_version, versionName),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
