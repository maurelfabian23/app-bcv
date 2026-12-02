package com.example.ui.components

import com.example.data.util.AppFormatters
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.HistoricalRateEntity
import com.example.ui.theme.BearishRed
import com.example.ui.theme.BullishGreen
import kotlin.math.abs

@Composable
fun InteractiveRateChart(
    dataPoints: List<HistoricalRateEntity>,
    modifier: Modifier = Modifier,
    chartColor: Color = BullishGreen,
    currencySymbol: String = "Bs"
) {
    if (dataPoints.isEmpty()) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .height(220.dp)
                .background(
                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    RoundedCornerShape(16.dp)
                ),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "Sin datos históricos suficientes",
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        return
    }

    // Animation progress for smooth entry
    val animProgress = remember(dataPoints) { Animatable(0f) }
    LaunchedEffect(dataPoints) {
        animProgress.snapTo(0f)
        animProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 600, easing = FastOutSlowInEasing)
        )
    }

    var selectedIndex by remember(dataPoints) { mutableStateOf<Int?>(null) }
    val isTouching = selectedIndex != null

    val prices = remember(dataPoints) { dataPoints.map { it.priceVes } }
    val minPrice = remember(prices) { prices.minOrNull() ?: 0.0 }
    val maxPrice = remember(prices) { prices.maxOrNull() ?: 1.0 }
    val priceRange = remember(minPrice, maxPrice) { if (maxPrice - minPrice == 0.0) 1.0 else maxPrice - minPrice }

    val startPrice = remember(prices) { prices.firstOrNull() ?: 0.0 }
    val currentDisplayIndex = selectedIndex ?: (dataPoints.size - 1)
    val currentSelectedPoint = dataPoints.getOrNull(currentDisplayIndex) ?: dataPoints.last()
    val activePrice = currentSelectedPoint.priceVes
    val diffFromStart = activePrice - startPrice
    val pctFromStart = if (startPrice > 0) (diffFromStart / startPrice) * 100.0 else 0.0

    val effectiveColor = if (diffFromStart >= 0) BullishGreen else BearishRed

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("interactive_rate_chart")
    ) {
        // Active scrubbed readout header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = if (isTouching) "Punto seleccionado (${currentSelectedPoint.dateFormatted})" else "Precio Actual",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "${AppFormatters.price(activePrice)} ${currencySymbol}",
                        style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.ExtraBold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = (if (diffFromStart >= 0) BullishGreen else BearishRed).copy(alpha = 0.15f),
                        modifier = Modifier.padding(bottom = 4.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .semantics(mergeDescendants = true) {
                                    contentDescription = AppFormatters.trendDescription(pctFromStart) + " en el período"
                                }
                                .padding(horizontal = 6.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (diffFromStart >= 0) Icons.Default.ArrowUpward else Icons.Default.ArrowDownward,
                                contentDescription = null,
                                modifier = Modifier.size(12.dp),
                                tint = if (diffFromStart >= 0) BullishGreen else BearishRed
                            )
                            Spacer(modifier = Modifier.width(2.dp))
                            Text(
                                text = AppFormatters.percent(pctFromStart),
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                                color = if (diffFromStart >= 0) BullishGreen else BearishRed
                            )
                        }
                    }
                }
            }

            // High / Low stats badge
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = "Máx: ${AppFormatters.price(maxPrice)}",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "Mín: ${AppFormatters.price(minPrice)}",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Chart Canvas
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(200.dp)
                .background(
                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                    RoundedCornerShape(16.dp)
                )
                .padding(vertical = 12.dp, horizontal = 12.dp)
        ) {
            val gridColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)
            val textColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)

            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(dataPoints) {
                        detectTapGestures(
                            onPress = { offset ->
                                val stepX = size.width / (dataPoints.size - 1).coerceAtLeast(1)
                                val index = (offset.x / stepX).toInt().coerceIn(0, dataPoints.size - 1)
                                selectedIndex = index
                                tryAwaitRelease()
                                selectedIndex = null
                            }
                        )
                    }
                    .pointerInput(dataPoints) {
                        detectDragGestures(
                            onDragStart = { offset ->
                                val stepX = size.width / (dataPoints.size - 1).coerceAtLeast(1)
                                val index = (offset.x / stepX).toInt().coerceIn(0, dataPoints.size - 1)
                                selectedIndex = index
                            },
                            onDragEnd = { selectedIndex = null },
                            onDragCancel = { selectedIndex = null },
                            onDrag = { change, _ ->
                                change.consume()
                                val stepX = size.width / (dataPoints.size - 1).coerceAtLeast(1)
                                val index = (change.position.x / stepX).toInt().coerceIn(0, dataPoints.size - 1)
                                selectedIndex = index
                            }
                        )
                    }
            ) {
                val canvasWidth = size.width
                val canvasHeight = size.height
                val progress = animProgress.value

                if (dataPoints.size < 2) return@Canvas

                val topPadding = 16f
                val bottomPadding = 16f
                val usableHeight = canvasHeight - topPadding - bottomPadding
                val stepX = canvasWidth / (dataPoints.size - 1).toFloat()

                // Draw horizontal guide lines (Top, Middle, Bottom)
                val dashedEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 10f), 0f)
                val linesY = listOf(topPadding, topPadding + usableHeight / 2f, topPadding + usableHeight)
                for (y in linesY) {
                    drawLine(
                        color = gridColor,
                        start = Offset(0f, y),
                        end = Offset(canvasWidth, y),
                        strokeWidth = 1.dp.toPx(),
                        pathEffect = dashedEffect
                    )
                }

                // Compute point coordinates
                val points = dataPoints.mapIndexed { idx, item ->
                    val normY = ((item.priceVes - minPrice) / priceRange).toFloat()
                    val x = idx * stepX
                    val y = topPadding + usableHeight * (1f - normY)
                    Offset(x, y)
                }

                // Construct smooth curve path
                val linePath = Path()
                val fillPath = Path()

                points.forEachIndexed { i, pt ->
                    val animatedY = topPadding + (pt.y - topPadding) * progress + (usableHeight * (1f - progress))
                    val animPoint = Offset(pt.x, animatedY)

                    if (i == 0) {
                        linePath.moveTo(animPoint.x, animPoint.y)
                        fillPath.moveTo(animPoint.x, canvasHeight)
                        fillPath.lineTo(animPoint.x, animPoint.y)
                    } else {
                        val prev = points[i - 1]
                        val prevAnimY = topPadding + (prev.y - topPadding) * progress + (usableHeight * (1f - progress))
                        val cx = (prev.x + animPoint.x) / 2f
                        linePath.cubicTo(cx, prevAnimY, cx, animPoint.y, animPoint.x, animPoint.y)
                        fillPath.cubicTo(cx, prevAnimY, cx, animPoint.y, animPoint.x, animPoint.y)
                    }

                    if (i == points.lastIndex) {
                        fillPath.lineTo(animPoint.x, canvasHeight)
                        fillPath.close()
                    }
                }

                // Draw area gradient under curve
                val gradientBrush = Brush.verticalGradient(
                    colors = listOf(
                        effectiveColor.copy(alpha = 0.35f * progress),
                        effectiveColor.copy(alpha = 0.02f)
                    ),
                    startY = topPadding,
                    endY = canvasHeight
                )
                drawPath(path = fillPath, brush = gradientBrush)

                // Draw main curve stroke
                drawPath(
                    path = linePath,
                    color = effectiveColor,
                    style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
                )

                // Draw scrub indicator if touching
                selectedIndex?.let { index ->
                    if (index in points.indices) {
                        val selectedPt = points[index]
                        val scrubX = selectedPt.x
                        val scrubY = topPadding + (selectedPt.y - topPadding) * progress

                        // Vertical guide line
                        drawLine(
                            color = effectiveColor.copy(alpha = 0.6f),
                            start = Offset(scrubX, 0f),
                            end = Offset(scrubX, canvasHeight),
                            strokeWidth = 1.5.dp.toPx(),
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f)
                        )

                        // Outer glowing aura
                        drawCircle(
                            color = effectiveColor.copy(alpha = 0.25f),
                            radius = 12.dp.toPx(),
                            center = Offset(scrubX, scrubY)
                        )

                        // Center solid dot
                        drawCircle(
                            color = Color.White,
                            radius = 5.dp.toPx(),
                            center = Offset(scrubX, scrubY)
                        )
                        drawCircle(
                            color = effectiveColor,
                            radius = 3.5.dp.toPx(),
                            center = Offset(scrubX, scrubY)
                        )
                    }
                }
            }
        }

        // Etiquetas de fecha del eje X: inicio, mitad y fin del período
        val midDate = remember(dataPoints) { dataPoints.getOrNull(dataPoints.size / 2)?.dateFormatted.orEmpty() }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 4.dp)
                .testTag("chart_x_axis_labels"),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = dataPoints.firstOrNull()?.dateFormatted ?: "",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (dataPoints.size > 2) {
                Text(
                    text = midDate,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                text = dataPoints.lastOrNull()?.dateFormatted ?: "",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Text(
            text = "Desliza para ver detalles",
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp),
            textAlign = androidx.compose.ui.text.style.TextAlign.Center
        )
    }
}
