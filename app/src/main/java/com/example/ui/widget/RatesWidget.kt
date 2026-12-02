package com.example.ui.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.appWidgetBackground
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.material3.ColorProviders
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextAlign
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.example.MainActivity
import com.example.appContainer
import com.example.ui.theme.BearishRed
import com.example.ui.theme.BearishRedDark
import com.example.ui.theme.BullishGreen
import com.example.ui.theme.BullishGreenDark
import com.example.R
import androidx.glance.LocalContext
import androidx.glance.color.ColorProvider as dayNightColorProvider

/**
 * Widget de inicio con el dólar y el euro BCV y el USDT P2P.
 *
 * Solo lee de Room (la misma fuente de verdad que la app): nunca hace llamadas de red, por lo que respeta el
 * modo ahorro de datos y funciona sin conexión. Se vuelve a dibujar cuando el repositorio guarda tasas nuevas.
 */
class RatesWidget : GlanceAppWidget() {

    override val sizeMode: SizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val rates = context.appContainer.database.rateDao().getAllRatesList()
        val state = WidgetStateMapper.map(rates)
        provideContent {
            GlanceTheme {
                WidgetContent(state)
            }
        }
    }

    companion object {
        /** Redibuja todos los widgets colocados; no hace nada si no hay ninguno. */
        suspend fun refresh(context: Context) {
            RatesWidget().updateAll(context)
        }
    }
}

class RatesWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = RatesWidget()
}

// Verde/rojo con contraste suficiente sobre fondo claro y oscuro (variantes oscuras en modo claro).
private val upColor = dayNightColorProvider(day = BullishGreenDark, night = BullishGreen)
private val downColor = dayNightColorProvider(day = BearishRedDark, night = BearishRed)

@Composable
private fun WidgetContent(state: WidgetState) {
    val context = LocalContext.current
    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .appWidgetBackground()
            .background(GlanceTheme.colors.widgetBackground)
            .cornerRadius(20.dp)
            .padding(12.dp)
            .clickable(actionStartActivity(android.content.Intent(context, MainActivity::class.java))),
        verticalAlignment = Alignment.CenterVertically
    ) {
        when (state) {
            WidgetState.Empty -> {
                Text(
                    text = context.getString(R.string.widget_empty),
                    modifier = GlanceModifier.fillMaxWidth(),
                    style = TextStyle(
                        color = GlanceTheme.colors.onSurfaceVariant,
                        fontSize = 13.sp,
                        textAlign = TextAlign.Center
                    )
                )
            }
            is WidgetState.Data -> {
                state.rows.forEach { row ->
                    WidgetRow(row)
                    Spacer(GlanceModifier.height(6.dp))
                }
                Text(
                    text = context.getString(R.string.widget_updated, state.updatedLabel),
                    modifier = GlanceModifier.fillMaxWidth(),
                    style = TextStyle(color = GlanceTheme.colors.onSurfaceVariant, fontSize = 11.sp)
                )
            }
        }
    }
}

@Composable
private fun WidgetRow(row: WidgetRateRow) {
    val changeColor = when (row.trend) {
        Trend.UP -> upColor
        Trend.DOWN -> downColor
        Trend.FLAT -> GlanceTheme.colors.onSurfaceVariant
    }
    // La tendencia no depende solo del color: lleva además una flecha.
    val arrow = when (row.trend) {
        Trend.UP -> "▲"
        Trend.DOWN -> "▼"
        Trend.FLAT -> "■"
    }
    Row(modifier = GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = row.label,
            modifier = GlanceModifier.defaultWeight(),
            style = TextStyle(color = GlanceTheme.colors.onSurface, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        )
        Text(
            text = "Bs ${row.price}",
            style = TextStyle(color = GlanceTheme.colors.onSurface, fontSize = 15.sp, fontWeight = FontWeight.Bold)
        )
        Spacer(GlanceModifier.width(8.dp))
        Text(
            text = "$arrow ${row.change}",
            style = TextStyle(color = changeColor, fontSize = 12.sp, fontWeight = FontWeight.Medium)
        )
    }
}
