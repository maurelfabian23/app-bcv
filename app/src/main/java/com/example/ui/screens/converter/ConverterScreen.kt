package com.example.ui.screens.converter

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.RateEntity
import com.example.data.util.MoneyMath
import com.example.ui.theme.EditorialIceBlue
import com.example.ui.theme.EditorialNavyMedium
import com.example.ui.theme.EuroBlue
import com.example.ui.theme.EuroBlueDark
import com.example.ui.theme.UsdtGold
import com.example.ui.theme.UsdtGoldDark
import com.example.ui.viewmodel.ConverterState
import java.math.BigDecimal

data class CurrencyOption(
    val id: String,
    val name: String,
    val symbol: String,
    val color: Color
)

@Composable
fun ConverterContent(
    converterState: ConverterState,
    rates: List<RateEntity>,
    onAmountChange: (String) -> Unit,
    onSourceChange: (String) -> Unit,
    onTargetChange: (String) -> Unit,
    onSwap: () -> Unit,
    onPreset: (Double) -> Unit,
    onClear: () -> Unit,
    modifier: Modifier = Modifier
) {
    // En modo claro se usan las variantes oscuras de la paleta para mantener contraste AA.
    val isLight = MaterialTheme.colorScheme.surface.luminance() > 0.5f
    val primary = MaterialTheme.colorScheme.primary
    val currencyOptions = remember(isLight, primary) {
        listOf(
            CurrencyOption("VES", "Bolívares", "VES", primary),
            CurrencyOption("USD_BCV", "Dólar BCV", "USD", if (isLight) EditorialNavyMedium else EditorialIceBlue),
            CurrencyOption("EUR_BCV", "Euro BCV", "EUR", if (isLight) EuroBlueDark else EuroBlue),
            CurrencyOption("USDT_P2P", "USDT P2P", "USDT", if (isLight) UsdtGoldDark else UsdtGold)
        )
    }
    val optionsById = remember(currencyOptions) { currencyOptions.associateBy { it.id } }
    val sourceCurrency = optionsById[converterState.sourceCurrencyId] ?: currencyOptions[1]
    val targetCurrency = optionsById[converterState.targetCurrencyId] ?: currencyOptions[0]

    var swapAngle by remember { mutableFloatStateOf(0f) }
    val animatedRotation by animateFloatAsState(
        targetValue = swapAngle,
        animationSpec = spring(dampingRatio = 0.6f),
        label = "swap_rotate"
    )

    val ratesMap = remember(rates) { rates.associateBy { it.currencyId } }

    // Monto de entrada expresado en VES (BigDecimal; sin tasa disponible el resultado es 0, nunca 1.0)
    val baseVesAmount = remember(converterState.amountInput, converterState.sourceCurrencyId, ratesMap) {
        val input = MoneyMath.parseDecimal(converterState.amountInput) ?: BigDecimal.ZERO
        if (converterState.sourceCurrencyId == "VES") {
            input.toDouble()
        } else {
            val sourcePrice = ratesMap[converterState.sourceCurrencyId]?.priceVes
            if (MoneyMath.isValidPrice(sourcePrice)) {
                input.multiply(MoneyMath.toBigDecimal(sourcePrice!!)).toDouble()
            } else 0.0
        }
    }

    // La equivalencia con la moneda de origen es siempre 1:1, así que no se lista.
    val comparisonRates = remember(rates, converterState.sourceCurrencyId) {
        rates.filter { it.currencyId != converterState.sourceCurrencyId }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .imePadding()
            .testTag("offline_converter_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item(key = "converter_header", contentType = "header") {
            ConverterHeader()
        }

        item(key = "converter_status", contentType = "status") {
            RatesFreshnessChip(lastUpdatedTimestamp = converterState.lastUpdatedTimestamp, isLight = isLight)
        }

        item(key = "converter_calculator_card", contentType = "calculator_card") {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(28.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    SectionLabel("Entregas")
                    CurrencyChipRow(
                        options = currencyOptions,
                        selectedId = sourceCurrency.id,
                        keyPrefix = "src",
                        tagPrefix = "source_chip_",
                        onSelect = onSourceChange
                    )
                    AmountField(
                        value = converterState.amountInput,
                        symbol = sourceCurrency.symbol,
                        onValueChange = onAmountChange,
                        onClear = onClear
                    )
                    QuickAddRow(isVes = sourceCurrency.id == "VES", onPreset = onPreset)

                    // Intercambiar origen y destino
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 2.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
                            shadowElevation = 2.dp,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .clickable {
                                    swapAngle += 180f
                                    onSwap()
                                }
                                .testTag("btn_swap_converter")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.SwapVert,
                                    contentDescription = "Invertir divisas",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier
                                        .size(24.dp)
                                        .rotate(animatedRotation)
                                )
                            }
                        }
                    }

                    SectionLabel("Recibes")
                    CurrencyChipRow(
                        options = currencyOptions,
                        selectedId = targetCurrency.id,
                        keyPrefix = "target",
                        tagPrefix = "target_chip_",
                        onSelect = onTargetChange
                    )
                    ResultPanel(
                        amount = converterState.convertedAmount,
                        sourceSymbol = sourceCurrency.symbol,
                        targetSymbol = targetCurrency.symbol,
                        exchangeRate = converterState.exchangeRateUsed
                    )
                }
            }
        }

        item(key = "comparison_section_header", contentType = "section_header") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                SectionLabel("Comparativa simultánea")
                Text(
                    text = "Toca una moneda para usarla como destino.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        if (comparisonRates.isEmpty()) {
            item(key = "comparison_empty", contentType = "empty_state") {
                Text(
                    text = "Aún no hay tasas guardadas. Sincroniza desde la pantalla de tasas para ver equivalencias.",
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.testTag("comparison_empty_state")
                )
            }
        }

        items(
            items = comparisonRates,
            key = { "equiv_${it.currencyId}" },
            contentType = { "comparison_card" }
        ) { rate ->
            val equivalent = remember(baseVesAmount, rate.priceVes) {
                MoneyMath.convert(MoneyMath.toBigDecimal(baseVesAmount), 1.0, rate.priceVes)?.toDouble() ?: 0.0
            }
            ComparisonRow(
                rate = rate,
                equivalent = equivalent,
                dotColor = optionsById[rate.currencyId]?.color ?: MaterialTheme.colorScheme.primary,
                isTarget = rate.currencyId == targetCurrency.id,
                onClick = { onTargetChange(rate.currencyId) }
            )
        }

        // Equivalente en VES si el monto de entrada no está en bolívares
        if (sourceCurrency.id != "VES") {
            item(key = "ves_total_card", contentType = "summary_card") {
                VesTotalCard(baseVesAmount = baseVesAmount)
            }
        }

        item(key = "converter_bottom_spacer", contentType = "spacer") {
            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}
