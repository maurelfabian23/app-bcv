package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.OfflineBolt
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.RateEntity
import com.example.data.util.MoneyMath
import com.example.ui.theme.BinanceGold
import com.example.ui.theme.BinanceGoldDark
import com.example.ui.theme.BullishGreen
import com.example.ui.theme.BullishGreenDark
import com.example.ui.theme.EditorialIceBlue
import com.example.ui.theme.EditorialNavyMedium
import com.example.ui.theme.EuroBlue
import com.example.ui.theme.EuroBlueDark
import com.example.ui.theme.OkxBlue
import com.example.ui.theme.OkxBlueDark
import com.example.ui.theme.WarningAmber
import com.example.ui.theme.WarningAmberDark
import com.example.ui.viewmodel.ConverterState
import com.example.ui.viewmodel.RatesViewModel
import java.math.BigDecimal
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class CurrencyOption(
    val id: String,
    val name: String,
    val symbol: String,
    val color: Color
)

/** Contenedor: conecta el estado del [RatesViewModel] con la UI sin estado [ConverterContent]. */
@Composable
fun OfflineConverterScreen(
    converterState: ConverterState,
    rates: List<RateEntity>,
    viewModel: RatesViewModel,
    modifier: Modifier = Modifier
) {
    ConverterContent(
        converterState = converterState,
        rates = rates,
        onAmountChange = viewModel::setConverterInput,
        onSourceChange = viewModel::setConverterSourceCurrency,
        onTargetChange = viewModel::setConverterTargetCurrency,
        onSwap = viewModel::swapConverterCurrencies,
        onPreset = viewModel::addPresetToConverter,
        onClear = viewModel::clearConverterInput,
        modifier = modifier
    )
}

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
            CurrencyOption("USDT_BINANCE", "USDT Binance", "USDT", if (isLight) BinanceGoldDark else BinanceGold),
            CurrencyOption("USDT_OKX", "USDT OKX", "USDT", if (isLight) OkxBlueDark else OkxBlue)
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
                    SectionLabel("ENTREGAS")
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

                    SectionLabel("RECIBES")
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
                SectionLabel("COMPARATIVA SIMULTÁNEA")
                Text(
                    text = "Toca una moneda para usarla como destino.",
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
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

@Composable
private fun ConverterHeader() {
    Column {
        Surface(
            shape = RoundedCornerShape(6.dp),
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
        ) {
            Text(
                text = "CONVERTIDOR",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 1.8.sp
                ),
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "Conversión de Divisas",
            style = MaterialTheme.typography.headlineMedium.copy(
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = (-0.5).sp
            ),
            color = MaterialTheme.colorScheme.onBackground
        )
    }
}

/** Línea compacta con la frescura de las tasas: verde si hay datos guardados, ámbar si no hay ninguno. */
@Composable
private fun RatesFreshnessChip(lastUpdatedTimestamp: Long, isLight: Boolean) {
    val hasData = lastUpdatedTimestamp > 0L
    val accent = if (hasData) {
        if (isLight) BullishGreenDark else BullishGreen
    } else {
        if (isLight) WarningAmberDark else WarningAmber
    }
    val text = remember(lastUpdatedTimestamp) {
        if (hasData) {
            val formatter = SimpleDateFormat("dd/MM · hh:mm a", Locale.getDefault())
            "Tasas del ${formatter.format(Date(lastUpdatedTimestamp))} · sin conexión OK"
        } else {
            "Sin tasas guardadas · sincroniza primero"
        }
    }
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = accent.copy(alpha = 0.12f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("converter_freshness")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = if (hasData) Icons.Default.OfflineBolt else Icons.Default.Warning,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = text,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall.copy(
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = 1.2.sp
        ),
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

@Composable
private fun CurrencyChipRow(
    options: List<CurrencyOption>,
    selectedId: String,
    keyPrefix: String,
    tagPrefix: String,
    onSelect: (String) -> Unit
) {
    // Mantiene visible la moneda seleccionada (p. ej. al elegirla desde la comparativa o al invertir).
    val listState = rememberLazyListState()
    LaunchedEffect(selectedId) {
        val index = options.indexOfFirst { it.id == selectedId }
        if (index >= 0) listState.animateScrollToItem(index)
    }
    LazyRow(
        state = listState,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        items(
            items = options,
            key = { "${keyPrefix}_${it.id}" },
            contentType = { "currency_chip" }
        ) { option ->
            val isSelected = option.id == selectedId
            FilterChip(
                selected = isSelected,
                onClick = { onSelect(option.id) },
                label = {
                    Text(
                        text = option.name,
                        fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.SemiBold,
                        fontSize = 12.sp
                    )
                },
                leadingIcon = {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(option.color)
                    )
                },
                shape = RoundedCornerShape(100.dp),
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                ),
                modifier = Modifier.testTag("$tagPrefix${option.id.lowercase()}")
            )
        }
    }
}

@Composable
private fun AmountField(
    value: String,
    symbol: String,
    onValueChange: (String) -> Unit,
    onClear: () -> Unit
) {
    val focusManager = LocalFocusManager.current
    OutlinedTextField(
        value = value,
        onValueChange = { new ->
            // Solo se acepta texto ya válido (dígitos y un separador): los caracteres inválidos se ignoran.
            if (new == MoneyMath.sanitizeDecimalInput(new)) onValueChange(new)
        },
        label = { Text("Monto") },
        suffix = {
            Text(
                text = symbol,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                color = MaterialTheme.colorScheme.primary
            )
        },
        trailingIcon = {
            if (value.isNotEmpty()) {
                IconButton(onClick = onClear, modifier = Modifier.testTag("btn_clear_amount")) {
                    Icon(Icons.Default.Close, contentDescription = "Limpiar monto")
                }
            }
        },
        placeholder = { Text("0") },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
        textStyle = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("converter_input_amount")
    )
}

@Composable
private fun QuickAddRow(isVes: Boolean, onPreset: (Double) -> Unit) {
    val presets = remember(isVes) {
        if (isVes) listOf(100.0, 500.0, 1000.0, 5000.0) else listOf(10.0, 50.0, 100.0, 500.0)
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        presets.forEach { amount ->
            OutlinedButton(
                onClick = { onPreset(amount) },
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(40.dp)
                    .testTag("preset_${amount.toInt()}")
            ) {
                Text(
                    text = "+${amount.toInt()}",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.ExtraBold
                )
            }
        }
    }
}

@Composable
private fun ResultPanel(
    amount: Double,
    sourceSymbol: String,
    targetSymbol: String,
    exchangeRate: Double
) {
    val clipboard = LocalClipboardManager.current
    var copied by remember { mutableStateOf(false) }
    LaunchedEffect(copied) {
        if (copied) {
            kotlinx.coroutines.delay(1_500)
            copied = false
        }
    }

    val displayText = remember(amount) { String.format(Locale.US, "%,.2f", amount) }
    val hasRate = exchangeRate > 0.0
    // Los importes largos reducen la tipografía para no partirse en dos líneas.
    val amountSize = when {
        displayText.length > 16 -> 24.sp
        displayText.length > 12 -> 30.sp
        else -> 36.sp
    }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(start = 18.dp, end = 8.dp, top = 14.dp, bottom = 14.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "RESULTADO ESTIMADO",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 1.2.sp,
                        fontSize = 9.sp
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = {
                        // Se copia el número plano (sin separador de miles) para pegarlo en otras apps.
                        clipboard.setText(AnnotatedString(String.format(Locale.US, "%.2f", amount)))
                        copied = true
                    },
                    enabled = hasRate,
                    modifier = Modifier
                        .size(40.dp)
                        .testTag("btn_copy_result")
                ) {
                    Icon(
                        imageVector = if (copied) Icons.Default.Check else Icons.Default.ContentCopy,
                        contentDescription = if (copied) "Resultado copiado" else "Copiar resultado",
                        tint = if (copied) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(end = 10.dp)
                    .semantics { contentDescription = "Resultado: $displayText $targetSymbol" },
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                AnimatedContent(
                    targetState = displayText,
                    transitionSpec = {
                        (slideInVertically { it / 2 } + fadeIn()) togetherWith (slideOutVertically { -it / 2 } + fadeOut())
                    },
                    label = "converter_result_ticker",
                    modifier = Modifier.weight(1f, fill = false)
                ) { text ->
                    Text(
                        text = text,
                        maxLines = 1,
                        softWrap = false,
                        style = MaterialTheme.typography.headlineLarge.copy(
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = (-0.5).sp,
                            fontSize = amountSize
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.testTag("converter_result_amount")
                    )
                }
                Text(
                    text = targetSymbol,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.primary
                    ),
                    modifier = Modifier.padding(start = 8.dp, bottom = 4.dp)
                )
            }
            Text(
                text = if (hasRate) {
                    "1 $sourceSymbol = ${String.format(Locale.US, "%.4f", exchangeRate)} $targetSymbol"
                } else {
                    "Sin tasa disponible para este par"
                },
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = if (hasRate) {
                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
                } else {
                    MaterialTheme.colorScheme.error
                },
                modifier = Modifier.padding(top = 2.dp)
            )
        }
    }
}

@Composable
private fun ComparisonRow(
    rate: RateEntity,
    equivalent: Double,
    dotColor: Color,
    isTarget: Boolean,
    onClick: () -> Unit
) {
    val borderColor = if (isTarget) {
        MaterialTheme.colorScheme.primary.copy(alpha = 0.7f)
    } else {
        MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
    }
    Card(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("comparison_${rate.currencyId.lowercase()}"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isTarget) {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.3f)
            } else {
                MaterialTheme.colorScheme.surface
            }
        ),
        border = BorderStroke(if (isTarget) 1.5.dp else 1.dp, borderColor)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(dotColor)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = rate.name,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "@ ${String.format(Locale.US, "%.2f", rate.priceVes)} Bs / ${rate.symbol}",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = String.format(Locale.US, "%,.2f %s", equivalent, rate.symbol),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (isTarget) {
                    Text(
                        text = "DESTINO",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 1.sp,
                            fontSize = 9.sp
                        ),
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }
}

@Composable
private fun VesTotalCard(baseVesAmount: Double) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Total en Bolívares (VES)",
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.ExtraBold),
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
                Text(
                    text = "Base de cálculo equivalente",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                )
            }
            Text(
                text = String.format(Locale.US, "%,.2f Bs", baseVesAmount),
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )
        }
    }
}
