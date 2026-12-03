package com.example.ui.screens.converter

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.OfflineBolt
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.util.AppFormatters
import com.example.data.util.MoneyMath
import com.example.ui.theme.BullishGreen
import com.example.ui.theme.BullishGreenDark
import com.example.ui.theme.WarningAmber
import com.example.ui.theme.WarningAmberDark

@Composable
internal fun ConverterHeader() {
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
internal fun RatesFreshnessChip(lastUpdatedTimestamp: Long, isLight: Boolean) {
    val hasData = lastUpdatedTimestamp > 0L
    val accent = if (hasData) {
        if (isLight) BullishGreenDark else BullishGreen
    } else {
        if (isLight) WarningAmberDark else WarningAmber
    }
    val text = remember(lastUpdatedTimestamp) {
        if (hasData) {
            "Tasas del ${AppFormatters.dateTime(lastUpdatedTimestamp, "dd/MM · hh:mm a")} · sin conexión OK"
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
internal fun SectionLabel(text: String) {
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
internal fun CurrencyChipRow(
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
internal fun AmountField(
    value: String,
    symbol: String,
    onValueChange: (String) -> Unit,
    onClear: () -> Unit
) {
    val focusManager = LocalFocusManager.current
    val formatted = remember(value) { AppFormatters.amount(value) }
    OutlinedTextField(
        // El cursor va siempre al final porque los dígitos entran por los céntimos.
        value = TextFieldValue(text = formatted, selection = TextRange(formatted.length)),
        onValueChange = { new ->
            // Mover el cursor o escribir caracteres que no son dígitos no cambia el monto.
            val amount = MoneyMath.amountFromTypedDigits(new.text)
            if (amount != MoneyMath.amountFromTypedDigits(formatted)) {
                onValueChange(amount)
            }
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
        placeholder = { Text("0,00") },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
        textStyle = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("converter_input_amount")
    )
}

@Composable
internal fun QuickAddRow(isVes: Boolean, onPreset: (Double) -> Unit) {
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
