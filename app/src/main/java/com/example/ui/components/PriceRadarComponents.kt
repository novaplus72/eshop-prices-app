package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.TrendingDown
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AttachMoney
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.TrackChanges
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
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
import com.example.data.GameCollectionRepository
import com.example.domain.CollectionGame
import com.example.domain.PriceSnapshot
import com.example.domain.SupportedCurrency
import com.example.ui.theme.EShopRadarThemeTokens

@Composable
fun PriceRadarDashboardCard(
    trackedCount: Int,
    targetHitCount: Int,
    onOpenPicker: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(
            width = 1.2.dp,
            brush = Brush.linearGradient(
                colors = listOf(
                    MaterialTheme.colorScheme.secondary.copy(alpha = 0.55f),
                    EShopRadarThemeTokens.accents.quaternaryAccent.copy(alpha = 0.45f),
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                )
            )
        ),
        shadowElevation = 6.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("price_radar_dashboard_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(
                            Brush.linearGradient(
                                colors = listOf(
                                    MaterialTheme.colorScheme.secondary.copy(alpha = 0.25f),
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)
                                )
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.TrackChanges,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(24.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.collection_radar_hero_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = stringResource(R.string.collection_radar_hero_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatusPill(
                        label = stringResource(R.string.collection_radar_tracked_count, trackedCount),
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        leadingIcon = Icons.Rounded.TrackChanges
                    )
                    StatusPill(
                        label = stringResource(R.string.collection_radar_target_hit_count, targetHitCount),
                        containerColor = if (targetHitCount > 0) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHigh
                        },
                        contentColor = if (targetHitCount > 0) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        leadingIcon = Icons.Rounded.CheckCircle
                    )
                }

                Button(
                    onClick = onOpenPicker,
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                    modifier = Modifier.testTag("radar_manage_games_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Tune,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.collection_radar_manage_games),
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TrackedGameRadarCard(
    game: CollectionGame,
    fallbackCurrency: SupportedCurrency,
    onUpdatePrice: () -> Unit,
    onCheckInEShop: () -> Unit,
    onStopTracking: () -> Unit,
    onOpenDetails: () -> Unit,
    modifier: Modifier = Modifier
) {
    val currencyCode = game.currencyCode.ifBlank { fallbackCurrency.code }
    val snapshots = game.priceHistory.ifEmpty {
        game.notedPrice?.let { listOf(PriceSnapshot(it, currencyCode, game.updatedAt)) } ?: emptyList()
    }
    val deltaPercent = game.latestPriceDeltaPercent

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(
            width = if (game.isTargetHit) 1.6.dp else 1.dp,
            color = if (game.isTargetHit) {
                MaterialTheme.colorScheme.secondary
            } else {
                MaterialTheme.colorScheme.outlineVariant
            }
        ),
        shadowElevation = if (game.isTargetHit) 6.dp else 2.dp,
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .clickable(onClick = onOpenDetails)
            .testTag("radar_game_card_${game.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Target Hit Banner when noted price <= target budget
            if (game.isTargetHit) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.NotificationsActive,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = stringResource(R.string.collection_radar_target_hit_banner),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = game.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = stringResource(game.status.labelRes()),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                if (deltaPercent != null) {
                    val isDrop = deltaPercent < 0
                    val isRise = deltaPercent > 0
                    StatusPill(
                        label = when {
                            isDrop -> stringResource(R.string.collection_radar_delta_drop, kotlin.math.abs(deltaPercent))
                            isRise -> stringResource(R.string.collection_radar_delta_rise, deltaPercent)
                            else -> stringResource(R.string.collection_radar_delta_stable)
                        },
                        containerColor = when {
                            isDrop -> MaterialTheme.colorScheme.secondaryContainer
                            isRise -> MaterialTheme.colorScheme.errorContainer
                            else -> MaterialTheme.colorScheme.surfaceContainerHigh
                        },
                        contentColor = when {
                            isDrop -> MaterialTheme.colorScheme.onSecondaryContainer
                            isRise -> MaterialTheme.colorScheme.onErrorContainer
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        leadingIcon = when {
                            isDrop -> Icons.AutoMirrored.Rounded.TrendingDown
                            isRise -> Icons.AutoMirrored.Rounded.TrendingUp
                            else -> null
                        }
                    )
                }
            }

            // Sparkline & Min/Max stats
            if (snapshots.isNotEmpty()) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        PriceSparklineChart(
                            snapshots = snapshots,
                            targetBudget = game.targetBudget,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(64.dp)
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            game.lowestRecordedPrice?.let { low ->
                                Text(
                                    text = stringResource(
                                        R.string.collection_radar_lowest_label,
                                        GameCollectionRepository.formatAmount(low),
                                        currencyCode
                                    ),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                            }
                            game.highestRecordedPrice?.let { high ->
                                Text(
                                    text = stringResource(
                                        R.string.collection_radar_highest_label,
                                        GameCollectionRepository.formatAmount(high),
                                        currencyCode
                                    ),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = stringResource(R.string.collection_radar_snapshots_count, snapshots.size),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.tertiary
                            )
                        }
                    }
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                game.notedPrice?.let { price ->
                    StatusPill(
                        label = stringResource(
                            R.string.collection_noted_price_chip,
                            GameCollectionRepository.formatAmount(price),
                            currencyCode
                        ),
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                        contentColor = MaterialTheme.colorScheme.onSurface
                    )
                }
                game.targetBudget?.let { budget ->
                    StatusPill(
                        label = stringResource(
                            R.string.collection_target_budget_chip,
                            GameCollectionRepository.formatAmount(budget),
                            currencyCode
                        ),
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = onUpdatePrice,
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AttachMoney,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = stringResource(R.string.collection_radar_update_price),
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1
                    )
                }

                if (game.hasEShopLink) {
                    OutlinedButton(
                        onClick = onCheckInEShop,
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.secondary
                        )
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = stringResource(R.string.collection_radar_check_live),
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1
                        )
                    }
                }

                TextButton(
                    onClick = onStopTracking,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = stringResource(R.string.collection_radar_stop_tracking),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
fun PriceSparklineChart(
    snapshots: List<PriceSnapshot>,
    targetBudget: Double?,
    modifier: Modifier = Modifier
) {
    val lineColor = MaterialTheme.colorScheme.secondary
    val fillTopColor = lineColor.copy(alpha = 0.28f)
    val fillBottomColor = lineColor.copy(alpha = 0.02f)
    val targetLineColor = MaterialTheme.colorScheme.tertiary
    val dotGlowColor = MaterialTheme.colorScheme.primary

    Canvas(modifier = modifier) {
        if (snapshots.isEmpty()) return@Canvas
        val values = snapshots.map { it.price.toFloat() }
        val allY = buildList {
            addAll(values)
            if (targetBudget != null && targetBudget > 0.0) add(targetBudget.toFloat())
        }
        val minVal = allY.minOrNull() ?: 0f
        val maxVal = allY.maxOrNull() ?: 1f
        val range = (maxVal - minVal).coerceAtLeast(1f)
        val padY = 8.dp.toPx()
        val usableHeight = (size.height - padY * 2).coerceAtLeast(8f)

        fun yFor(value: Float): Float {
            val normalized = (value - minVal) / range
            return size.height - padY - (normalized * usableHeight)
        }

        // Target budget dashed threshold line
        if (targetBudget != null && targetBudget > 0.0) {
            val targetY = yFor(targetBudget.toFloat())
            drawLine(
                color = targetLineColor.copy(alpha = 0.85f),
                start = Offset(0f, targetY),
                end = Offset(size.width, targetY),
                strokeWidth = 1.6.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
            )
        }

        val points = if (values.size == 1) {
            val y = yFor(values.first())
            listOf(Offset(0f, y), Offset(size.width, y))
        } else {
            values.mapIndexed { idx, value ->
                val x = (idx.toFloat() / (values.size - 1).coerceAtLeast(1)) * size.width
                Offset(x, yFor(value))
            }
        }

        val linePath = Path().apply {
            moveTo(points.first().x, points.first().y)
            for (i in 1 until points.size) {
                lineTo(points[i].x, points[i].y)
            }
        }
        val areaPath = Path().apply {
            addPath(linePath)
            lineTo(points.last().x, size.height)
            lineTo(points.first().x, size.height)
            close()
        }

        drawPath(
            path = areaPath,
            brush = Brush.verticalGradient(colors = listOf(fillTopColor, fillBottomColor))
        )
        drawPath(
            path = linePath,
            color = lineColor,
            style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        )

        points.forEachIndexed { index, pt ->
            val isLast = index == points.lastIndex
            drawCircle(
                color = if (isLast) dotGlowColor else lineColor,
                radius = if (isLast) 4.5.dp.toPx() else 2.5.dp.toPx(),
                center = pt
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrackedGamesPickerBottomSheet(
    games: List<CollectionGame>,
    fallbackCurrency: SupportedCurrency,
    onToggleTracked: (CollectionGame, Boolean) -> Unit,
    onOpenAddGame: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = stringResource(R.string.collection_radar_picker_title),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = stringResource(R.string.collection_radar_picker_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (games.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.collection_radar_picker_empty),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Button(
                            onClick = {
                                onDismiss()
                                onOpenAddGame()
                            },
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.collection_add_game))
                        }
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(bottom = 12.dp)
                ) {
                    items(items = games, key = { "picker_${it.id}" }) { game ->
                        val cur = game.currencyCode.ifBlank { fallbackCurrency.code }
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = if (game.isPriceTracked) {
                                MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f)
                            } else {
                                MaterialTheme.colorScheme.surfaceContainer
                            },
                            border = BorderStroke(
                                width = 1.dp,
                                color = if (game.isPriceTracked) {
                                    MaterialTheme.colorScheme.secondary
                                } else {
                                    MaterialTheme.colorScheme.outlineVariant
                                }
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .clickable { onToggleTracked(game, !game.isPriceTracked) }
                                .testTag("radar_picker_row_${game.id}")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Checkbox(
                                    checked = game.isPriceTracked,
                                    onCheckedChange = { checked -> onToggleTracked(game, checked) }
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = game.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    val priceDesc = game.notedPrice?.let {
                                        "${GameCollectionRepository.formatAmount(it)} $cur"
                                    } ?: stringResource(game.status.labelRes())
                                    Text(
                                        text = priceDesc,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Icon(
                                    imageVector = Icons.Rounded.TrackChanges,
                                    contentDescription = null,
                                    tint = if (game.isPriceTracked) {
                                        MaterialTheme.colorScheme.secondary
                                    } else {
                                        Color.Transparent
                                    },
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
