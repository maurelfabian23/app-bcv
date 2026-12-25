package com.example.ui.screens.onboarding

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.example.R

/** Consultas y acciones de permisos que necesita la guía; las provee `MainActivity`. */
class OnboardingActions(
    val isIgnoringBatteryOptimizations: () -> Boolean,
    val onRequestIgnoreBatteryOptimizations: () -> Unit,
    val canScheduleExactAlarms: () -> Boolean,
    val onRequestExactAlarmPermission: () -> Unit,
    val onFinish: () -> Unit
)

/**
 * Guía inicial, no invasiva y siempre omitible: explica para qué sirve cada permiso y lo solicita solo
 * cuando el usuario pulsa "Permitir". Se muestra una única vez.
 */
@Composable
fun OnboardingScreen(actions: OnboardingActions, modifier: Modifier = Modifier) {
    val context = LocalContext.current

    var notificationsGranted by remember {
        mutableStateOf(
            Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var exactGranted by remember { mutableStateOf(actions.canScheduleExactAlarms()) }
    var batteryGranted by remember { mutableStateOf(actions.isIgnoringBatteryOptimizations()) }

    // Al volver de los ajustes del sistema se vuelve a leer el estado de cada permiso.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        exactGranted = actions.canScheduleExactAlarms()
        batteryGranted = actions.isIgnoringBatteryOptimizations()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notificationsGranted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        }
    }

    val notificationLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        notificationsGranted = it
    }

    Surface(modifier = modifier.fillMaxSize().testTag("onboarding_screen"), color = MaterialTheme.colorScheme.background) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Spacer(Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.onboarding_title),
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = stringResource(R.string.onboarding_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            // En Android 12 o menos las notificaciones no piden permiso: no se muestra el paso.
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                PermissionStep(
                    icon = Icons.Default.Notifications,
                    titleRes = R.string.onboarding_notifications_title,
                    descriptionRes = R.string.onboarding_notifications_desc,
                    granted = notificationsGranted,
                    tag = "onboarding_notifications",
                    onAllow = { notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) }
                )
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                PermissionStep(
                    icon = Icons.Default.Schedule,
                    titleRes = R.string.onboarding_exact_title,
                    descriptionRes = R.string.onboarding_exact_desc,
                    granted = exactGranted,
                    tag = "onboarding_exact",
                    onAllow = actions.onRequestExactAlarmPermission
                )
            }
            PermissionStep(
                icon = Icons.Default.BatteryChargingFull,
                titleRes = R.string.onboarding_battery_title,
                descriptionRes = R.string.onboarding_battery_desc,
                granted = batteryGranted,
                tag = "onboarding_battery",
                onAllow = actions.onRequestIgnoreBatteryOptimizations
            )

            Spacer(Modifier.height(8.dp))
            val allGranted = notificationsGranted && exactGranted && batteryGranted
            if (allGranted) {
                Button(
                    onClick = actions.onFinish,
                    modifier = Modifier.fillMaxWidth().testTag("onboarding_continue")
                ) { Text(stringResource(R.string.onboarding_continue)) }
            } else {
                TextButton(
                    onClick = actions.onFinish,
                    modifier = Modifier.fillMaxWidth().testTag("onboarding_skip")
                ) { Text(stringResource(R.string.onboarding_skip)) }
            }
        }
    }
}

@Composable
private fun PermissionStep(
    icon: ImageVector,
    @StringRes titleRes: Int,
    @StringRes descriptionRes: Int,
    granted: Boolean,
    tag: String,
    onAllow: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = stringResource(titleRes),
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = stringResource(descriptionRes),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (granted) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.testTag("${tag}_granted")) {
                    Icon(Icons.Default.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text(
                        text = stringResource(R.string.onboarding_granted),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            } else {
                OutlinedButton(onClick = onAllow, modifier = Modifier.testTag("${tag}_allow")) {
                    Text(stringResource(R.string.onboarding_allow))
                }
            }
        }
    }
}
