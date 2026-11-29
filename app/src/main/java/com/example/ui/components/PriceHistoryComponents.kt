package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.ShowChart
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.FavoritesRepository
import com.example.domain.FavoriteGame
import com.example.domain.PriceHistoryPoint
import com.example.domain.SupportedCurrency
import java.text.DateFormat
import java.util.Date
import kotlin.math.abs

/**
 * Compact Canvas mini-sparkline for a game's genuine recorded price history.
 * Uses DrawScope dimensions dynamically so it adapts cleanly across all screen sizes.
 */
@Composable
fun PriceSparklineCanvas(
    points: List<PriceHistoryPoint>,
    targetPrice: Double?,
    modifier: Modifier = Modifier
) {
    if (points.size < 2) return

    val latest = points.last().price
    val first = points.first().price
    val isRising = latest > first
    val strokeColor = if (isRising) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.secondary
    }
    val targetLineColor = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.7f)

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        if (w <= 4f || h <= 4f) return@Canvas

        val prices = points.map { it.price }
        var minVal = prices.min()
        var maxVal = prices.max()
        if (targetPrice != null) {
            minVal = minOf(minVal, targetPrice)
            maxVal = maxOf(maxVal, targetPrice)
        }
        val range = (maxVal - minVal).takeIf { it > 0.001 } ?: 1.0
        val padY = h * 0.14f
        val usableH = (h - padY * 2f).coerceAtLeast(1f)

        fun yFor(value: Double): Float {
            val normalized = ((value - minVal) / range).toFloat().coerceIn(0f, 1f)
            return padY + usableH * (1f - normalized)
        }

        // Optional dashed target budget reference line
        if (targetPrice != null) {
            val ty = yFor(targetPrice)
            drawLine(
                color = targetLineColor,
                start = Offset(0f, ty),
                end = Offset(w, ty),
                strokeWidth = 1.5.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f)
            )
        }

        val stepX = w / (points.size - 1).coerceAtLeast(1)
        val linePath = Path()
        val areaPath = Path()

        points.forEachIndexed { idx, pt ->
            val x = idx * stepX
            val y = yFor(pt.price)
            if (idx == 0) {
                linePath.moveTo(x, y)
                areaPath.moveTo(x, h)
                areaPath.lineTo(x, y)
            } else {
                linePath.lineTo(x, y)
                areaPath.lineTo(x, y)
            }
        }
        areaPath.lineTo(w, h)
        areaPath.close()

        drawPath(
            path = areaPath,
            brush = Brush.verticalGradient(
                colors = listOf(strokeColor.copy(alpha = 0.28f), Color.Transparent)
            )
        )
        drawPath(
            path = linePath,
            color = strokeColor,
            style = Stroke(
                width = 2.dp.toPx(),
                cap = StrokeCap.Round,
                join = StrokeJoin.Round
            )
        )

        val endY = yFor(latest)
        drawCircle(
            color = strokeColor,
            radius = 3.2.dp.toPx(),
            center = Offset(w - 2.dp.toPx(), endY)
        )
    }
}

/**
 * Shows how close a game's live tracked price is to the user's target budget.
 */
@Composable
fun TargetBudgetProgressBar(
    currentPrice: Double,
    targetPrice: Double,
    currencyCode: String,
    modifier: Modifier = Modifier
) {
    if (currentPrice <= 0.0 || targetPrice <= 0.0) return

    val reached = currentPrice <= targetPrice
    val progress = if (reached) {
        1f
    } else {
        (targetPrice / currentPrice).toFloat().coerceIn(0.08f, 0.98f)
    }
    val diffFormatted = FavoritesRepository.formatTargetPrice(abs(currentPrice - targetPrice))
    val accent = if (reached) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.tertiary

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (reached) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(14.dp)
                    )
                }
                Text(
                    text = if (reached) {
                        if (abs(currentPrice - targetPrice) < 0.01) {
                            stringResource(R.string.favorites_budget_exact_hit)
                        } else {
                            stringResource(R.string.favorites_budget_below_label, diffFormatted, currencyCode)
                        }
                    } else {
                        stringResource(R.string.favorites_budget_remaining_label, diffFormatted, currencyCode)
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = accent
                )
            }
            Text(
                text = "${(progress * 100).toInt()}%",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier
                .fillMaxWidth()
                .height(5.dp)
                .clip(RoundedCornerShape(999.dp)),
            color = accent,
            trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
        )
    }
}

/**
 * Full-detail Material 3 ModalBottomSheet displaying a game's genuine price history chart,
 * min/max/current/target analytics, and chronological check log.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PriceHistoryBottomSheet(
    game: FavoriteGame,
    points: List<PriceHistoryPoint>,
    fallbackCurrency: SupportedCurrency,
    onOpenInEShop: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val activeCurrencyCode = game.lastCheckedCurrency ?: fallbackCurrency.code

    val sameCurrencyPoints = remember(points, activeCurrencyCode) {
        val matching = points.filter { it.currencyCode.equals(activeCurrencyCode, ignoreCase = true) }
        if (matching.isNotEmpty()) matching else points
    }
    val displayCurrency = sameCurrencyPoints.lastOrNull()?.currencyCode ?: activeCurrencyCode
    val lowestPrice = remember(sameCurrencyPoints) { sameCurrencyPoints.minOfOrNull { it.price } }
    val highestPrice = remember(sameCurrencyPoints) { sameCurrencyPoints.maxOfOrNull { it.price } }
    val dateFormatter = remember {
        DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.testTag("price_history_bottom_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    modifier = Modifier.size(40.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ShowChart,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = game.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = stringResource(
                            R.string.price_history_subtitle,
                            sameCurrencyPoints.size,
                            displayCurrency
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Summary analytics row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                HistoryStatChip(
                    label = stringResource(R.string.price_history_stat_current),
                    value = game.lastKnownPrice?.let {
                        "${FavoritesRepository.formatTargetPrice(it)} $displayCurrency"
                    } ?: "—",
                    accent = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.weight(1f)
                )
                HistoryStatChip(
                    label = stringResource(R.string.price_history_stat_lowest),
                    value = lowestPrice?.let {
                        "${FavoritesRepository.formatTargetPrice(it)} $displayCurrency"
                    } ?: "—",
                    accent = MaterialTheme.colorScheme.tertiary,
                    modifier = Modifier.weight(1f)
                )
                HistoryStatChip(
                    label = stringResource(R.string.price_history_stat_highest),
                    value = highestPrice?.let {
                        "${FavoritesRepository.formatTargetPrice(it)} $displayCurrency"
                    } ?: "—",
                    accent = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f)
                )
            }

            // Full Canvas Price Trend Chart
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                if (sameCurrencyPoints.size >= 2) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        PriceSparklineCanvas(
                            points = sameCurrencyPoints,
                            targetPrice = game.targetPrice,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(136.dp)
                        )
                        if (game.targetPrice != null) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.tertiary)
                                )
                                Text(
                                    text = stringResource(
                                        R.string.favorites_target_price_chip,
                                        FavoritesRepository.formatTargetPrice(game.targetPrice),
                                        displayCurrency
                                    ),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = stringResource(R.string.price_history_needs_more_points),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            if (sameCurrencyPoints.isNotEmpty()) {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(180.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(
                        items = sameCurrencyPoints.asReversed(),
                        key = { "hist_${it.id}_${it.recordedAt}" }
                    ) { point ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.surfaceContainerLow)
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = dateFormatter.format(Date(point.recordedAt)),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "${FavoritesRepository.formatTargetPrice(point.price)} ${point.currencyCode}",
                                style = MaterialTheme.typography.labelLarge,
                                color = if (lowestPrice != null && abs(point.price - lowestPrice) < 0.01) {
                                    MaterialTheme.colorScheme.secondary
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                }
                            )
                        }
                    }
                }
            }

            if (!game.url.isNullOrBlank()) {
                Button(
                    onClick = {
                        onDismiss()
                        onOpenInEShop(game.url)
                    },
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                    contentPadding = PaddingValues(vertical = 12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(stringResource(R.string.favorites_open_in_eshop))
                    Spacer(modifier = Modifier.width(6.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun HistoryStatChip(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                style = MaterialTheme.typography.labelLarge,
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
