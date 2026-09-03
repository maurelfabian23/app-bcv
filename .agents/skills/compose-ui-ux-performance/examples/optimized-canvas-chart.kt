package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp

/**
 * Patrón de dibujo en Canvas optimizado para alta tasa de refresco (60-120 FPS).
 * Reutiliza las instancias de Path en lugar de alocarlas en cada frame de dibujo.
 */
@Composable
fun OptimizedCanvasLineChart(
    prices: List<Double>,
    lineColor: Color,
    onPointSelected: (index: Int, price: Double) -> Unit,
    modifier: Modifier = Modifier
) {
    if (prices.size < 2) return

    val minPrice = remember(prices) { prices.minOrNull() ?: 0.0 }
    val maxPrice = remember(prices) { prices.maxOrNull() ?: 1.0 }
    val range = remember(minPrice, maxPrice) { if (maxPrice - minPrice == 0.0) 1.0 else maxPrice - minPrice }

    var touchX by remember { mutableStateOf<Float?>(null) }
    val strokePath = remember { Path() }
    val fillPath = remember { Path() }

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(200.dp)
            .pointerInput(prices) {
                detectTapGestures(
                    onPress = { offset ->
                        touchX = offset.x
                        val index = ((offset.x / size.width) * (prices.size - 1))
                            .toInt()
                            .coerceIn(0, prices.size - 1)
                        onPointSelected(index, prices[index])
                    }
                )
            }
            .pointerInput(prices) {
                detectDragGestures(
                    onDrag = { change, _ ->
                        touchX = change.position.x
                        val index = ((change.position.x / size.width) * (prices.size - 1))
                            .toInt()
                            .coerceIn(0, prices.size - 1)
                        onPointSelected(index, prices[index])
                    },
                    onDragEnd = { touchX = null },
                    onDragCancel = { touchX = null }
                )
            }
    ) {
        val width = size.width
        val height = size.height
        val stepX = width / (prices.size - 1).toFloat()

        strokePath.reset()
        fillPath.reset()

        val points = prices.mapIndexed { index, price ->
            val normY = 1f - ((price - minPrice) / range).toFloat()
            Offset(x = index * stepX, y = normY * (height * 0.8f) + (height * 0.1f))
        }

        strokePath.moveTo(points.first().x, points.first().y)
        fillPath.moveTo(points.first().x, height)
        fillPath.lineTo(points.first().x, points.first().y)

        for (i in 0 until points.size - 1) {
            val p0 = points[i]
            val p1 = points[i + 1]
            val cx = (p0.x + p1.x) / 2f
            strokePath.cubicTo(cx, p0.y, cx, p1.y, p1.x, p1.y)
            fillPath.cubicTo(cx, p0.y, cx, p1.y, p1.x, p1.y)
        }

        fillPath.lineTo(points.last().x, height)
        fillPath.close()

        // 1. Relleno suave degradado
        drawPath(
            path = fillPath,
            brush = Brush.verticalGradient(
                colors = listOf(lineColor.copy(alpha = 0.25f), Color.Transparent),
                startY = 0f,
                endY = height
            )
        )

        // 2. Trazo principal
        drawPath(
            path = strokePath,
            color = lineColor,
            style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round)
        )

        // 3. Indicador vertical táctil si el usuario está interactuando
        touchX?.let { xPos ->
            val clampedX = xPos.coerceIn(0f, width)
            drawLine(
                color = lineColor.copy(alpha = 0.5f),
                start = Offset(clampedX, 0f),
                end = Offset(clampedX, height),
                strokeWidth = 1.5.dp.toPx()
            )
        }
    }
}

