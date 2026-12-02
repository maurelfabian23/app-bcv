package com.example.ui.screens

import com.example.data.util.AppFormatters
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CompareArrows
import androidx.compose.material.icons.filled.DataUsage
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.local.AlertEntity
import com.example.data.local.RateEntity
import com.example.ui.components.CreateAlertDialog
import com.example.ui.components.RateCard
import com.example.ui.theme.BullishGreen
import com.example.ui.theme.EditorialIceBlue
import com.example.ui.theme.WarningAmber
import com.example.data.local.AlertDirection
import kotlinx.coroutines.delay

@Composable
fun RatesDashboardScreen(
    rates: List<RateEntity>,
    alerts: List<AlertEntity>,
    isRefreshing: Boolean,
    errorMessage: String?,
    lowDataMode: Boolean,
    lastUpdatedTimestamp: Long,
    onRefresh: () -> Unit,
    onDismissError: () -> Unit,
    onToggleLowDataMode: () -> Unit,
    onCreateAlert: (currencyId: String, currencyName: String, targetPrice: Double, direction: AlertDirection, note: String) -> Unit,
    onNavigateToChart: (currencyId: String) -> Unit,
    onNavigateToConverter: (currencyId: String) -> Unit,
    onNavigateToAlerts: () -> Unit,
    onOpenSettings: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    // Estado del diálogo guardable: sobrevive a rotaciones y a la recreación del proceso.
    var showCreateAlertDialog by rememberSaveable { mutableStateOf(false) }
    var selectedRateIdForAlert by rememberSaveable { mutableStateOf<String?>(null) }
    val selectedRateForAlert = remember(rates, selectedRateIdForAlert) {
        rates.firstOrNull { it.currencyId == selectedRateIdForAlert }
    }

    val triggeredAlerts = remember(alerts) { alerts.filter { it.isTriggered } }

    // El giro del botón de refrescar solo existe mientras se está sincronizando: sin animaciones infinitas en reposo.
    // Se pasa como State y se lee dentro de graphicsLayer: el giro no recompone la pantalla en cada frame.
    val rotation: State<Float> = if (isRefreshing) {
        val infiniteTransition = rememberInfiniteTransition(label = "refresh_spin")
        infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(1000, easing = LinearEasing)
            ),
            label = "rotation"
        )
    } else {
        remember { mutableFloatStateOf(0f) }
    }

    // Reloj que se renueva cada 30 s para mantener al día el texto "Actualizado hace X".
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(30_000L)
            nowMillis = System.currentTimeMillis()
        }
    }

    // Memoize spread and list filtering so it only recalculates when rates change
    val (primaryRate, otherRates, spreadPercent) = remember(rates) {
        val usdBcv = rates.find { it.currencyId == "USD_BCV" }?.priceVes ?: 0.0
        val usdtP2p = rates.find { it.currencyId == "USDT_P2P" }?.priceVes ?: 0.0
        // Sin datos de alguna de las dos tasas no hay brecha que mostrar (nunca se inventa un 0 %).
        val spread: Double? = if (usdBcv > 0 && usdtP2p > 0) {
            ((usdtP2p - usdBcv) / usdBcv) * 100.0
        } else null

        val primary = rates.find { it.currencyId == "USD_BCV" } ?: rates.firstOrNull()
        val others = rates.filter { it.currencyId != (primary?.currencyId ?: "") }
        Triple(primary, others, spread)
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("rates_dashboard_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Editorial App Header
        item(key = "rates_header", contentType = "header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val freshness = remember(lastUpdatedTimestamp, nowMillis) {
                            describeFreshness(lastUpdatedTimestamp, nowMillis)
                        }
                        val freshnessColor = if (freshness.isStale) WarningAmber else BullishGreen
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(freshnessColor)
                                )
                                Text(
                                    text = freshness.label,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.ExtraBold,
                                        letterSpacing = 1.sp
                                    ),
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.testTag("rates_freshness_label")
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Dólar BCV & Cripto",
                        style = MaterialTheme.typography.headlineMedium.copy(
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = (-0.5).sp
                        ),
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }

                // Top Action Buttons: Refresh & Settings cleanly spaced
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Refresh Button
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        border = CardDefaults.outlinedCardBorder().copy(
                            brush = androidx.compose.ui.graphics.SolidColor(MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
                        ),
                        modifier = Modifier.size(44.dp)
                    ) {
                        IconButton(
                            onClick = { onRefresh() },
                            enabled = !isRefreshing,
                            modifier = Modifier.testTag("btn_refresh_rates")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = stringResource(R.string.dashboard_refresh),
                                modifier = Modifier
                                    .size(20.dp)
                                    .graphicsLayer { rotationZ = rotation.value },
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    // Settings Button
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        border = CardDefaults.outlinedCardBorder().copy(
                            brush = androidx.compose.ui.graphics.SolidColor(MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
                        ),
                        modifier = Modifier.size(44.dp)
                    ) {
                        IconButton(
                            onClick = onOpenSettings,
                            modifier = Modifier.testTag("btn_open_settings")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Settings,
                                contentDescription = stringResource(R.string.dashboard_settings),
                                modifier = Modifier.size(20.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        // Triggered Alert Banner if any
        if (triggeredAlerts.isNotEmpty()) {
            item(key = "banner_triggered_alerts", contentType = "alert_banner") {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .clickable { onNavigateToAlerts() }
                        .testTag("banner_triggered_alerts"),
                    colors = CardDefaults.cardColors(
                        containerColor = WarningAmber.copy(alpha = 0.15f)
                    ),
                    border = CardDefaults.outlinedCardBorder().copy(
                        brush = androidx.compose.ui.graphics.SolidColor(WarningAmber.copy(alpha = 0.5f))
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(WarningAmber.copy(alpha = 0.25f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.NotificationsActive,
                                contentDescription = null,
                                tint = WarningAmber,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "¡Alerta de precio disparada!",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "${triggeredAlerts.first().currencyName} alcanzó ${AppFormatters.price(triggeredAlerts.first().targetPrice)} VES. Toca para revisar.",
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        // Offline / Error banner if present
        if (errorMessage != null) {
            item(key = "banner_error_message", contentType = "error_banner") {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = errorMessage,
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = { onDismissError() },
                            modifier = Modifier.size(24.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Cerrar",
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }

        // Estado vacío: sin datos reales guardados (nunca se muestran precios inventados)
        if (rates.isEmpty()) {
            item(key = "empty_rates_state", contentType = "empty_state") {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("empty_rates_state")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = if (isRefreshing) "Obteniendo tasas…" else "Aún no hay tasas guardadas",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Conéctate a internet y toca actualizar para descargar las tasas del BCV y P2P.",
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Hero Spotlight Card (USD BCV)
        if (primaryRate != null) {
            item(key = "hero_spotlight_${primaryRate.currencyId}", contentType = "hero_rate_card") {
                RateCard(
                    rate = primaryRate,
                    onClick = { onNavigateToChart(primaryRate.currencyId) },
                    onOpenConverter = { onNavigateToConverter(primaryRate.currencyId) },
                    onOpenChart = { onNavigateToChart(primaryRate.currencyId) },
                    onSetAlert = {
                        selectedRateIdForAlert = primaryRate.currencyId
                        showCreateAlertDialog = true
                    },
                    modifier = Modifier.animateItem(),
                    isHero = true
                )
            }
        }

        // Spread & Data Mode Status Bar (Editorial Aesthetic Cards)
        item(key = "status_and_spread_bar", contentType = "status_bar") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Spread Card
                Card(
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    ),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.CompareArrows,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Column {
                            Text(
                                text = "BRECHA OFICIAL",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.ExtraBold,
                                    letterSpacing = 1.sp,
                                    fontSize = 11.sp
                                ),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = spreadPercent?.let { AppFormatters.percent(it) } ?: "—",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }

                // Data Saving Indicator Card
                Card(
                    onClick = { onToggleLowDataMode() },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    ),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.DataUsage,
                                contentDescription = null,
                                tint = if (lowDataMode) BullishGreen else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Column {
                            Text(
                                text = "MODO DE DATOS",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.ExtraBold,
                                    letterSpacing = 1.sp,
                                    fontSize = 11.sp
                                ),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = if (lowDataMode) "Ahorro Activo" else "Estándar",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                                color = if (lowDataMode) BullishGreen else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }

        // Section Title: Otras Tasas
        if (otherRates.isNotEmpty()) {
            item(key = "title_other_rates", contentType = "section_title") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "OTRAS COTIZACIONES",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 1.5.sp
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "${otherRates.size} activas",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f)
                    )
                }
            }

            // Other Rate Cards
            items(
                items = otherRates,
                key = { it.currencyId },
                contentType = { "other_rate_card" }
            ) { rate ->
                RateCard(
                    rate = rate,
                    onClick = { onNavigateToChart(rate.currencyId) },
                    onOpenConverter = { onNavigateToConverter(rate.currencyId) },
                    onOpenChart = { onNavigateToChart(rate.currencyId) },
                    onSetAlert = {
                        selectedRateIdForAlert = rate.currencyId
                        showCreateAlertDialog = true
                    },
                    modifier = Modifier.animateItem(),
                    isHero = false
                )
            }
        }

        // Bottom spacer
        item(key = "bottom_spacer", contentType = "spacer") {
            Spacer(modifier = Modifier.height(32.dp))
        }
    }

    // Create Alert Dialog
    if (showCreateAlertDialog) {
        CreateAlertDialog(
            initialRate = selectedRateForAlert,
            allRates = rates,
            onDismiss = { showCreateAlertDialog = false },
            onSaveAlert = { currencyId, currencyName, targetPrice, direction, note ->
                onCreateAlert(currencyId, currencyName, targetPrice, direction, note)
            }
        )
    }
}


/** Texto y estado de frescura de los datos mostrados en el encabezado. */
internal data class DataFreshness(val label: String, val isStale: Boolean)

/** Pasado este tiempo sin actualizar, los datos se marcan como desactualizados. */
private const val STALE_AFTER_MS = 2L * 60 * 60 * 1000

/**
 * Describe cuán recientes son los datos: "ACTUALIZADO HACE 5 MIN". Con [lastUpdated] en 0 aún no
 * hay datos reales guardados.
 */
internal fun describeFreshness(lastUpdated: Long, now: Long): DataFreshness {
    if (lastUpdated <= 0L) return DataFreshness("SIN DATOS AÚN", isStale = true)
    val elapsed = (now - lastUpdated).coerceAtLeast(0L)
    val minutes = elapsed / 60_000L
    val label = when {
        minutes < 1L -> "ACTUALIZADO AHORA"
        minutes < 60L -> "ACTUALIZADO HACE $minutes MIN"
        minutes < 24L * 60L -> "ACTUALIZADO HACE ${minutes / 60L} H"
        else -> "ACTUALIZADO HACE ${minutes / (24L * 60L)} D"
    }
    return DataFreshness(label, isStale = elapsed >= STALE_AFTER_MS)
}
