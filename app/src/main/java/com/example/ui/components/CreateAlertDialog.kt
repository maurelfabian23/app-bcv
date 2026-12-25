package com.example.ui.components

import com.example.data.util.AppFormatters
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.AlertDirection
import com.example.data.local.RateEntity
import com.example.data.util.MoneyMath
import com.example.ui.theme.bearishColor
import com.example.ui.theme.bullishColor

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreateAlertDialog(
    initialRate: RateEntity?,
    allRates: List<RateEntity>,
    onDismiss: () -> Unit,
    onSaveAlert: (currencyId: String, currencyName: String, targetPrice: Double, direction: AlertDirection, note: String) -> Unit
) {
    var selectedRate by remember { mutableStateOf(initialRate ?: allRates.firstOrNull()) }
    val currentPrice = selectedRate?.priceVes ?: 40.0
    var targetPriceText by remember(selectedRate) {
        mutableStateOf(AppFormatters.input(currentPrice * 1.02))
    }
    var selectedDirection by rememberSaveable { mutableStateOf(AlertDirection.ABOVE) }
    var noteText by rememberSaveable { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(24.dp),
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.NotificationsActive,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "Crear alerta de precio",
                    style = MaterialTheme.typography.titleLarge
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Selecciona la divisa y el precio umbral para notificarte.",
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                // Currency selector chips
                Text(
                    text = "Divisa a monitorear",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(
                        items = allRates,
                        key = { it.currencyId },
                        contentType = { "currency_chip" }
                    ) { rate ->
                        val isSelected = selectedRate?.currencyId == rate.currencyId
                        FilterChip(
                            selected = isSelected,
                            onClick = {
                                selectedRate = rate
                                targetPriceText = AppFormatters.input(if (selectedDirection == AlertDirection.ABOVE) rate.priceVes * 1.02 else rate.priceVes * 0.98)
                            },
                            shape = RoundedCornerShape(100.dp),
                            label = { Text(rate.symbol, style = MaterialTheme.typography.labelMedium, fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                            ),
                            modifier = Modifier.testTag("chip_${rate.currencyId.lowercase()}")
                        )
                    }
                }

                // Current Price reference
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Precio actual de referencia",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "${AppFormatters.price(currentPrice)} VES",
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontWeight = FontWeight.Bold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                // Condition Direction toggle (Suba / Baje)
                Text(
                    text = "Condición de disparo",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                val bullish = bullishColor()
                val bearish = bearishColor()
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    SegmentedButton(
                        selected = selectedDirection == AlertDirection.ABOVE,
                        onClick = {
                            selectedDirection = AlertDirection.ABOVE
                            targetPriceText = AppFormatters.input(currentPrice * 1.02)
                        },
                        shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                        icon = {
                            Icon(
                                imageVector = Icons.Default.ArrowUpward,
                                contentDescription = null,
                                tint = if (selectedDirection == AlertDirection.ABOVE) bullish else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        label = { Text("Suba a", style = MaterialTheme.typography.labelMedium) }
                    )
                    SegmentedButton(
                        selected = selectedDirection == AlertDirection.BELOW,
                        onClick = {
                            selectedDirection = AlertDirection.BELOW
                            targetPriceText = AppFormatters.input(currentPrice * 0.98)
                        },
                        shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                        icon = {
                            Icon(
                                imageVector = Icons.Default.ArrowDownward,
                                contentDescription = null,
                                tint = if (selectedDirection == AlertDirection.BELOW) bearish else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        label = { Text("Baje a", style = MaterialTheme.typography.labelMedium) }
                    )
                }

                // Target Price Input
                OutlinedTextField(
                    value = targetPriceText,
                    onValueChange = {
                        targetPriceText = MoneyMath.sanitizeDecimalInput(it)
                        errorMessage = null
                    },
                    label = { Text("Precio objetivo (VES)", fontWeight = FontWeight.SemiBold) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_target_price"),
                    isError = errorMessage != null,
                    supportingText = errorMessage?.let { { Text(it, color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.SemiBold) } }
                )

                // Quick percentage shortcuts
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val multiplier = if (selectedDirection == AlertDirection.ABOVE) 1.0 else -1.0
                    listOf(0.01, 0.02, 0.05, 0.10).forEach { pct ->
                        val target = currentPrice * (1.0 + (pct * multiplier))
                        OutlinedButton(
                            onClick = {
                                targetPriceText = AppFormatters.input(target)
                            },
                            shape = RoundedCornerShape(100.dp),
                            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = "${if (multiplier > 0) "+" else "-"}${(pct * 100).toInt()}%",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontFeatureSettings = "tnum"
                                )
                            )
                        }
                    }
                }

                // Optional Note
                OutlinedTextField(
                    value = noteText,
                    onValueChange = { noteText = it },
                    label = { Text("Nota opcional (ej: Comprar insumos)", fontWeight = FontWeight.SemiBold) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_alert_note")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val targetVal = MoneyMath.parseDecimal(targetPriceText)?.toDouble()
                    if (targetVal == null || targetVal <= 0.0) {
                        errorMessage = "Ingresa un precio válido mayor a 0"
                        return@Button
                    }
                    selectedRate?.let { rate ->
                        onSaveAlert(
                            rate.currencyId,
                            rate.name,
                            targetVal,
                            selectedDirection,
                            noteText.trim()
                        )
                        onDismiss()
                    }
                },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.testTag("btn_save_alert")
            ) {
                Text("Crear alerta", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                shape = RoundedCornerShape(12.dp)
            ) {
                Text("Cancelar", fontWeight = FontWeight.Bold)
            }
        }
    )
}

