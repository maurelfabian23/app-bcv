package com.example.ui.components

import com.example.data.util.AppFormatters
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddAlert
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.ShowChart
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.RateEntity
import com.example.ui.theme.BearishRed
import com.example.ui.theme.BearishRedDark
import com.example.ui.theme.UsdtGold
import com.example.ui.theme.UsdtGoldDark
import com.example.ui.theme.BullishGreen
import com.example.ui.theme.BullishGreenDark
import com.example.ui.theme.EditorialIceBlue
import com.example.ui.theme.EditorialNavyDeep
import com.example.ui.theme.EuroBlue
import com.example.ui.theme.EuroBlueDark

@Composable
fun RateCard(
    rate: RateEntity,
    onClick: () -> Unit,
    onOpenConverter: () -> Unit,
    onOpenChart: () -> Unit,
    onSetAlert: () -> Unit,
    modifier: Modifier = Modifier,
    isHero: Boolean = false
) {
    val isDarkTheme = MaterialTheme.colorScheme.surface.luminance() < 0.5f

    val isPositive = rate.changePercent >= 0
    val trendColor = if (isDarkTheme) {
        if (isPositive) BullishGreen else BearishRed
    } else {
        if (isPositive) BullishGreenDark else BearishRedDark
    }

    val badgeContentColor = when (rate.currencyId) {
        "USD_BCV" -> if (isDarkTheme) EditorialIceBlue else EditorialNavyDeep
        "EUR_BCV" -> if (isDarkTheme) EuroBlue else EuroBlueDark
        "USDT_P2P" -> if (isDarkTheme) UsdtGold else UsdtGoldDark
        else -> MaterialTheme.colorScheme.primary
    }

    val badgeContainerColor = when (rate.currencyId) {
        "USD_BCV" -> if (isDarkTheme) EditorialIceBlue.copy(alpha = 0.15f) else EditorialIceBlue.copy(alpha = 0.35f)
        "EUR_BCV" -> if (isDarkTheme) EuroBlue.copy(alpha = 0.15f) else EuroBlue.copy(alpha = 0.2f)
        "USDT_P2P" -> if (isDarkTheme) UsdtGold.copy(alpha = 0.15f) else UsdtGold.copy(alpha = 0.2f)
        else -> MaterialTheme.colorScheme.surfaceVariant
    }

    val badgeBorderColor = when (rate.currencyId) {
        "USD_BCV", "EUR_BCV", "USDT_P2P" ->
            badgeContentColor.copy(alpha = if (isDarkTheme) 0.3f else 0.25f)
        else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)
    }

    val lastUpdatedStr = remember(rate.lastUpdated) {
        AppFormatters.dateTime(rate.lastUpdated, "hh:mm a · dd MMM")
    }

    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val cardScale by animateFloatAsState(
        targetValue = if (isPressed) 0.985f else 1.0f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "card_scale"
    )

    if (isHero) {
        // Hero card container color: adapts to Material You dynamic theming and dark mode,
        // while preserving EditorialIceBlue in static light mode.
        val isDynamicLight = !isDarkTheme && MaterialTheme.colorScheme.primaryContainer != EditorialIceBlue
        val heroContainerColor = if (isDarkTheme || isDynamicLight) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            EditorialIceBlue
        }
        val heroContentColor = MaterialTheme.colorScheme.onPrimaryContainer

        val isHeroContainerDark = heroContainerColor.luminance() < 0.5f
        val heroNegativeColor = if (isHeroContainerDark) {
            MaterialTheme.colorScheme.error
        } else {
            BearishRedDark
        }
        val heroPillBgColor = if (isPositive) {
            heroContentColor.copy(alpha = 0.12f)
        } else {
            heroNegativeColor.copy(alpha = 0.12f)
        }
        val heroPillContentColor = if (isPositive) heroContentColor else heroNegativeColor

        // Editorial Hero Spotlight Card
        Card(
            onClick = onClick,
            interactionSource = interactionSource,
            modifier = modifier
                .fillMaxWidth()
                .graphicsLayer {
                    scaleX = cardScale
                    scaleY = cardScale
                }
                .testTag("rate_card_${rate.currencyId.lowercase()}"),
            shape = RoundedCornerShape(28.dp),
            colors = CardDefaults.cardColors(
                containerColor = heroContainerColor
            )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(22.dp)
            ) {
                // Header: Source tracking label + Badge
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "TASA OFICIAL DESTACADA",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 2.sp
                            ),
                            color = heroContentColor.copy(alpha = 0.7f)
                        )
                        Text(
                            text = rate.name,
                            style = MaterialTheme.typography.headlineSmall.copy(
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = (-0.3).sp
                            ),
                            color = heroContentColor
                        )
                    }

                    // Change pill on hero
                    Surface(
                        shape = RoundedCornerShape(100.dp),
                        color = heroPillBgColor
                    ) {
                        Row(
                            modifier = Modifier
                                .semantics(mergeDescendants = true) {
                                    contentDescription = AppFormatters.trendDescription(rate.changePercent)
                                }
                                .padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (isPositive) Icons.Default.ArrowUpward else Icons.Default.ArrowDownward,
                                contentDescription = null,
                                modifier = Modifier.size(13.dp),
                                tint = heroPillContentColor
                            )
                            Spacer(modifier = Modifier.width(3.dp))
                            AnimatedContent(
                                targetState = rate.changePercent,
                                transitionSpec = {
                                    (slideInVertically { it / 2 } + fadeIn()) togetherWith (slideOutVertically { -it / 2 } + fadeOut())
                                },
                                label = "hero_change_ticker"
                            ) { change ->
                                Text(
                                    text = AppFormatters.percent(change),
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                                    color = heroPillContentColor
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))

                // Big Price
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom
                ) {
                    Column {
                        Text(
                            text = "1 ${rate.symbol} =",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = heroContentColor.copy(alpha = 0.85f)
                        )
                        Row(
                            verticalAlignment = Alignment.Bottom,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            AnimatedContent(
                                targetState = rate.priceVes,
                                transitionSpec = {
                                    if (targetState >= initialState) {
                                        (slideInVertically { it / 2 } + fadeIn()) togetherWith (slideOutVertically { -it / 2 } + fadeOut())
                                    } else {
                                        (slideInVertically { -it / 2 } + fadeIn()) togetherWith (slideOutVertically { it / 2 } + fadeOut())
                                    }
                                },
                                label = "hero_price_ticker"
                            ) { price ->
                                Text(
                                    text = AppFormatters.price(price),
                                    style = MaterialTheme.typography.displayLarge.copy(
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 44.sp,
                                        letterSpacing = (-1).sp
                                    ),
                                    color = heroContentColor
                                )
                            }
                            Text(
                                text = "VES",
                                style = MaterialTheme.typography.titleLarge.copy(
                                    fontWeight = FontWeight.ExtraBold,
                                    color = heroContentColor.copy(alpha = 0.9f)
                                ),
                                modifier = Modifier.padding(bottom = 6.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Actions bar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Act: $lastUpdatedStr",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = heroContentColor.copy(alpha = 0.8f)
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Surface(
                            shape = CircleShape,
                            color = heroContentColor.copy(alpha = 0.1f),
                            modifier = Modifier.size(36.dp)
                        ) {
                            IconButton(
                                onClick = onOpenConverter,
                                modifier = Modifier.testTag("btn_convert_${rate.currencyId.lowercase()}")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Calculate,
                                    contentDescription = "Convertir",
                                    tint = heroContentColor,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }

                        Surface(
                            shape = CircleShape,
                            color = heroContentColor.copy(alpha = 0.1f),
                            modifier = Modifier.size(36.dp)
                        ) {
                            IconButton(
                                onClick = onOpenChart,
                                modifier = Modifier.testTag("btn_chart_${rate.currencyId.lowercase()}")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.ShowChart,
                                    contentDescription = "Gráfico",
                                    tint = heroContentColor,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }

                        Surface(
                            shape = CircleShape,
                            color = heroContentColor.copy(alpha = 0.1f),
                            modifier = Modifier.size(36.dp)
                        ) {
                            IconButton(
                                onClick = onSetAlert,
                                modifier = Modifier.testTag("btn_alert_${rate.currencyId.lowercase()}")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.AddAlert,
                                    contentDescription = "Crear Alerta",
                                    tint = heroContentColor,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    } else {
        // Standard Editorial Card
        Card(
            onClick = onClick,
            interactionSource = interactionSource,
            modifier = modifier
                .fillMaxWidth()
                .graphicsLayer {
                    scaleX = cardScale
                    scaleY = cardScale
                }
                .testTag("rate_card_${rate.currencyId.lowercase()}"),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surface
            ),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp)
            ) {
                // Header: Currency badge, Name, Source & Change Pill
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(badgeContainerColor)
                                .border(1.dp, badgeBorderColor, RoundedCornerShape(12.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = when (rate.currencyId) {
                                    "USD_BCV" -> "$"
                                    "EUR_BCV" -> "€"
                                    "USDT_P2P" -> "₮"
                                    else -> "Bs"
                                },
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 18.sp
                                ),
                                color = badgeContentColor
                            )
                        }

                        Column {
                            Text(
                                text = rate.name,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = rate.source.uppercase(),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.ExtraBold,
                                    letterSpacing = 1.sp,
                                    fontSize = 11.sp
                                ),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    // Change pill
                    Surface(
                        shape = RoundedCornerShape(100.dp),
                        color = trendColor.copy(alpha = 0.12f),
                        border = CardDefaults.outlinedCardBorder().copy(
                            brush = androidx.compose.ui.graphics.SolidColor(trendColor.copy(alpha = 0.3f))
                        )
                    ) {
                        Row(
                            modifier = Modifier
                                .semantics(mergeDescendants = true) {
                                    contentDescription = AppFormatters.trendDescription(rate.changePercent)
                                }
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (isPositive) Icons.Default.ArrowUpward else Icons.Default.ArrowDownward,
                                contentDescription = null,
                                modifier = Modifier.size(12.dp),
                                tint = trendColor
                            )
                            Spacer(modifier = Modifier.width(2.dp))
                            AnimatedContent(
                                targetState = rate.changePercent,
                                transitionSpec = {
                                    (slideInVertically { it / 2 } + fadeIn()) togetherWith (slideOutVertically { -it / 2 } + fadeOut())
                                },
                                label = "card_change_ticker"
                            ) { change ->
                                Text(
                                    text = AppFormatters.percent(change),
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                                    color = trendColor
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Price Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom
                ) {
                    Column {
                        Text(
                            text = "1 ${rate.symbol} =",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            verticalAlignment = Alignment.Bottom,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            AnimatedContent(
                                targetState = rate.priceVes,
                                transitionSpec = {
                                    if (targetState >= initialState) {
                                        (slideInVertically { it / 2 } + fadeIn()) togetherWith (slideOutVertically { -it / 2 } + fadeOut())
                                    } else {
                                        (slideInVertically { -it / 2 } + fadeIn()) togetherWith (slideOutVertically { it / 2 } + fadeOut())
                                    }
                                },
                                label = "card_price_ticker"
                            ) { price ->
                                Text(
                                    text = AppFormatters.price(price),
                                    style = MaterialTheme.typography.headlineLarge.copy(
                                        fontWeight = FontWeight.ExtraBold,
                                        letterSpacing = (-0.5).sp
                                    ),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Text(
                                text = "VES",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.ExtraBold,
                                    color = MaterialTheme.colorScheme.primary
                                ),
                                modifier = Modifier.padding(bottom = 4.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Footer row: Actions & Last updated
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Act: $lastUpdatedStr",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        IconButton(
                            onClick = onOpenConverter,
                            modifier = Modifier
                                .size(34.dp)
                                .testTag("btn_convert_${rate.currencyId.lowercase()}")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Calculate,
                                contentDescription = "Convertir",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                        }

                        IconButton(
                            onClick = onOpenChart,
                            modifier = Modifier
                                .size(34.dp)
                                .testTag("btn_chart_${rate.currencyId.lowercase()}")
                        ) {
                            Icon(
                                imageVector = Icons.Default.ShowChart,
                                contentDescription = "Gráfico",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                        }

                        IconButton(
                            onClick = onSetAlert,
                            modifier = Modifier
                                .size(34.dp)
                                .testTag("btn_alert_${rate.currencyId.lowercase()}")
                        ) {
                            Icon(
                                imageVector = Icons.Default.AddAlert,
                                contentDescription = "Crear Alerta",
                                tint = if (isDarkTheme) UsdtGold else UsdtGoldDark,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

