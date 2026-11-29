package com.example.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.GameCollectionRepository
import com.example.domain.CollectionGame
import com.example.domain.CollectionSortOrder
import com.example.domain.CollectionSummary
import com.example.domain.GameCollectionStatus
import com.example.domain.SupportedCurrency
import com.example.domain.UrlSafetyValidator
import com.example.ui.components.AppMotionSpecs
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.MonthlyBudgetDialog
import com.example.ui.components.StatusPill
import com.example.ui.components.icon
import com.example.ui.components.labelRes
import com.example.ui.components.pressScaleEffect
import com.example.ui.theme.EShopRadarThemeTokens
import com.example.ui.theme.radarAtmosphereBackground
import java.util.Locale

@Composable
fun CollectionScreen(
    viewModel: CollectionViewModel,
    cachedOfflineSlugs: Set<String>,
    onOpenAddDialog: () -> Unit,
    onOpenEditDialog: (CollectionGame) -> Unit,
    onOpenUrlInEShop: (String) -> Unit,
    onShareGame: (CollectionGame, SupportedCurrency) -> Unit,
    onShowUndoRemoval: (CollectionGame) -> Unit,
    onStatusMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var showSortMenu by remember { mutableStateOf(false) }
    var showBudgetDialog by rememberSaveable { mutableStateOf(false) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .radarAtmosphereBackground(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp)
                .statusBarsPadding(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Header
            item(key = "collection_header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.collection_title),
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = stringResource(R.string.collection_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Box {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            IconButton(
                                onClick = { showSortMenu = true },
                                modifier = Modifier.testTag("collection_sort_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.Sort,
                                    contentDescription = stringResource(R.string.collection_sort_desc),
                                    tint = MaterialTheme.colorScheme.secondary
                                )
                            }
                        }
                        DropdownMenu(
                            expanded = showSortMenu,
                            onDismissRequest = { showSortMenu = false }
                        ) {
                            val options = listOf(
                                CollectionSortOrder.RECENTLY_UPDATED to R.string.collection_sort_updated,
                                CollectionSortOrder.TITLE_AZ to R.string.collection_sort_az,
                                CollectionSortOrder.PRICE_LOW_TO_HIGH to R.string.collection_sort_price,
                                CollectionSortOrder.BUDGET_LOW_TO_HIGH to R.string.collection_sort_budget,
                                CollectionSortOrder.RATING_HIGH_TO_LOW to R.string.collection_sort_rating
                            )
                            options.forEach { (order, labelRes) ->
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = stringResource(labelRes),
                                            color = if (state.sortOrder == order) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.onSurface
                                            }
                                        )
                                    },
                                    onClick = {
                                        viewModel.selectSortOrder(order)
                                        showSortMenu = false
                                    }
                                )
                            }
                        }
                    }
                }
            }

            // Budget & Pipeline Overview Hero Card
            item(key = "collection_dashboard") {
                CollectionOverviewCard(
                    summary = state.summary,
                    currency = state.activeCurrency,
                    monthlyBudgetLimit = state.monthlyBudgetLimit,
                    selectedStatus = state.selectedStatusFilter,
                    onSelectStatus = { clicked ->
                        val next = if (state.selectedStatusFilter == clicked) null else clicked
                        viewModel.selectStatusFilter(next)
                    },
                    onEditBudgetLimit = { showBudgetDialog = true }
                )
            }

            // Search & Filter Bar (visible once user has at least 1 game)
            if (state.allGames.isNotEmpty()) {
                item(key = "collection_search_and_filters") {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = state.searchQuery,
                            onValueChange = viewModel::updateSearchQuery,
                            placeholder = { Text(stringResource(R.string.collection_search_hint)) },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.Search,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.secondary
                                )
                            },
                            trailingIcon = {
                                if (state.searchQuery.isNotEmpty()) {
                                    IconButton(onClick = { viewModel.updateSearchQuery("") }) {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = stringResource(R.string.action_cancel)
                                        )
                                    }
                                }
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(18.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                                focusedBorderColor = MaterialTheme.colorScheme.secondary,
                                unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("collection_search_input")
                        )

                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            item(key = "filter_all") {
                                StatusFilterPill(
                                    label = "${stringResource(R.string.collection_filter_all)} (${state.summary.totalCount})",
                                    selected = state.selectedStatusFilter == null,
                                    onClick = { viewModel.selectStatusFilter(null) },
                                    testTag = "collection_filter_all"
                                )
                            }
                            items(
                                items = GameCollectionStatus.entries,
                                key = { "filter_${it.name}" }
                            ) { status ->
                                val count = when (status) {
                                    GameCollectionStatus.TO_BUY -> state.summary.toBuyCount
                                    GameCollectionStatus.WAITING_DEAL -> state.summary.waitingDealCount
                                    GameCollectionStatus.PLAYING -> state.summary.playingCount
                                    GameCollectionStatus.COMPLETED -> state.summary.completedCount
                                }
                                StatusFilterPill(
                                    label = "${stringResource(status.labelRes())} ($count)",
                                    selected = state.selectedStatusFilter == status,
                                    onClick = { viewModel.selectStatusFilter(status) },
                                    testTag = "collection_filter_${status.name.lowercase()}"
                                )
                            }
                        }
                    }
                }
            }

            // Empty States or Game List
            if (state.allGames.isEmpty()) {
                item(key = "collection_empty") {
                    EmptyStateCard(
                        icon = Icons.Rounded.Inventory2,
                        title = stringResource(R.string.collection_empty_title),
                        body = stringResource(R.string.collection_empty_body),
                        action = {
                            Button(
                                onClick = onOpenAddDialog,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.testTag("collection_empty_add_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(stringResource(R.string.collection_add_game))
                            }
                        },
                        modifier = Modifier.testTag("collection_empty_state")
                    )
                }
            } else if (state.displayedGames.isEmpty()) {
                item(key = "collection_no_matches") {
                    EmptyStateCard(
                        icon = Icons.Rounded.Search,
                        title = stringResource(R.string.collection_no_matches_title),
                        body = stringResource(R.string.collection_no_matches_body),
                        modifier = Modifier.testTag("collection_no_matches_state")
                    )
                }
            } else {
                items(
                    items = state.displayedGames,
                    key = { "collection_game_${it.id}" }
                ) { game ->
                    val slug = remember(game.url, game.gameSlug) {
                        (game.gameSlug ?: UrlSafetyValidator.extractEShopGameSlug(game.url))
                            ?.lowercase(Locale.ROOT)
                    }
                    val isOfflineReady = slug != null && slug in cachedOfflineSlugs
                    val statusUpdatedTemplate = stringResource(R.string.collection_status_updated_snackbar)

                    CollectionGameCard(
                        game = game,
                        fallbackCurrency = state.activeCurrency,
                        isOfflineReady = isOfflineReady,
                        onSelectStatus = { newStatus, statusLabel ->
                            viewModel.updateStatus(game, newStatus)
                            onStatusMessage(String.format(statusUpdatedTemplate, game.title, statusLabel))
                        },
                        onTogglePin = { viewModel.togglePinned(game) },
                        onOpenInEShop = {
                            game.url?.let(onOpenUrlInEShop)
                        },
                        onEdit = { onOpenEditDialog(game) },
                        onShare = { onShareGame(game, state.activeCurrency) },
                        onDelete = {
                            viewModel.removeGame(game)
                            onShowUndoRemoval(game)
                        },
                        modifier = Modifier.animateItem()
                    )
                }
            }
        }

        // Primary Add FAB anchored cleanly above the bottom dock
        ExtendedFloatingActionButton(
            onClick = onOpenAddDialog,
            icon = {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = null
                )
            },
            text = { Text(stringResource(R.string.collection_add_game)) },
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 20.dp, bottom = 18.dp)
                .testTag("collection_add_fab")
        )
    }

    if (showBudgetDialog) {
        val savedMsg = stringResource(R.string.budget_saved_snackbar)
        val clearedMsg = stringResource(R.string.budget_cleared_snackbar)
        MonthlyBudgetDialog(
            initialBudget = state.monthlyBudgetLimit,
            currency = state.activeCurrency,
            onDismiss = { showBudgetDialog = false },
            onSave = { limit ->
                viewModel.setMonthlyBudgetLimit(limit)
                showBudgetDialog = false
                onStatusMessage(if (limit != null) savedMsg else clearedMsg)
            }
        )
    }
}

@Composable
private fun CollectionOverviewCard(
    summary: CollectionSummary,
    currency: SupportedCurrency,
    monthlyBudgetLimit: Double?,
    selectedStatus: GameCollectionStatus?,
    onSelectStatus: (GameCollectionStatus) -> Unit,
    onEditBudgetLimit: () -> Unit
) {
    val formattedPlanned = GameCollectionRepository.formatAmount(summary.plannedSpendTotal)
    val budgetRatio = if (monthlyBudgetLimit != null && monthlyBudgetLimit > 0.0) {
        (summary.plannedSpendTotal / monthlyBudgetLimit).toFloat().coerceIn(0f, 1f)
    } else {
        0f
    }
    val animatedProgress by animateFloatAsState(
        targetValue = budgetRatio,
        animationSpec = AppMotionSpecs.standardTween(380),
        label = "budgetProgress"
    )
    val isOverBudget = monthlyBudgetLimit != null && summary.plannedSpendTotal > monthlyBudgetLimit

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(
            width = 1.2.dp,
            brush = Brush.linearGradient(
                colors = listOf(
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.45f),
                    EShopRadarThemeTokens.accents.quaternaryAccent.copy(alpha = 0.35f),
                    MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f)
                )
            )
        ),
        shadowElevation = 6.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("collection_overview_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 4-Stage Pipeline Counters (tappable quick filters)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PipelineCounterTile(
                    status = GameCollectionStatus.TO_BUY,
                    count = summary.toBuyCount,
                    accent = MaterialTheme.colorScheme.primary,
                    selected = selectedStatus == GameCollectionStatus.TO_BUY,
                    onClick = { onSelectStatus(GameCollectionStatus.TO_BUY) },
                    modifier = Modifier.weight(1f)
                )
                PipelineCounterTile(
                    status = GameCollectionStatus.WAITING_DEAL,
                    count = summary.waitingDealCount,
                    accent = MaterialTheme.colorScheme.tertiary,
                    selected = selectedStatus == GameCollectionStatus.WAITING_DEAL,
                    onClick = { onSelectStatus(GameCollectionStatus.WAITING_DEAL) },
                    modifier = Modifier.weight(1f)
                )
                PipelineCounterTile(
                    status = GameCollectionStatus.PLAYING,
                    count = summary.playingCount,
                    accent = MaterialTheme.colorScheme.secondary,
                    selected = selectedStatus == GameCollectionStatus.PLAYING,
                    onClick = { onSelectStatus(GameCollectionStatus.PLAYING) },
                    modifier = Modifier.weight(1f)
                )
                PipelineCounterTile(
                    status = GameCollectionStatus.COMPLETED,
                    count = summary.completedCount,
                    accent = EShopRadarThemeTokens.accents.quaternaryAccent,
                    selected = selectedStatus == GameCollectionStatus.COMPLETED,
                    onClick = { onSelectStatus(GameCollectionStatus.COMPLETED) },
                    modifier = Modifier.weight(1f)
                )
            }

            // Budget Planner Section
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AccountBalanceWallet,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = stringResource(R.string.collection_budget_card_title),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        TextButton(
                            onClick = onEditBudgetLimit,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            modifier = Modifier.testTag("collection_edit_budget_button")
                        ) {
                            Text(
                                text = stringResource(
                                    if (monthlyBudgetLimit == null) R.string.collection_budget_set_limit
                                    else R.string.collection_budget_edit_limit
                                ),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                    }

                    if (summary.plannedItemsWithCostCount == 0 && monthlyBudgetLimit == null) {
                        Text(
                            text = stringResource(R.string.collection_budget_no_costs_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.Bottom,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text(
                                    text = stringResource(R.string.collection_budget_planned_total),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = if (monthlyBudgetLimit != null) {
                                        stringResource(
                                            R.string.collection_budget_limit_progress,
                                            formattedPlanned,
                                            GameCollectionRepository.formatAmount(monthlyBudgetLimit),
                                            currency.code
                                        )
                                    } else {
                                        "$formattedPlanned ${currency.code}"
                                    },
                                    style = MaterialTheme.typography.titleMedium,
                                    color = if (isOverBudget) {
                                        MaterialTheme.colorScheme.error
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    }
                                )
                            }
                            if (monthlyBudgetLimit != null) {
                                val delta = kotlin.math.abs(monthlyBudgetLimit - summary.plannedSpendTotal)
                                val deltaLabel = if (isOverBudget) {
                                    stringResource(
                                        R.string.collection_budget_over_limit,
                                        GameCollectionRepository.formatAmount(delta),
                                        currency.code
                                    )
                                } else {
                                    stringResource(
                                        R.string.collection_budget_remaining_limit,
                                        GameCollectionRepository.formatAmount(delta),
                                        currency.code
                                    )
                                }
                                Text(
                                    text = deltaLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isOverBudget) {
                                        MaterialTheme.colorScheme.error
                                    } else {
                                        MaterialTheme.colorScheme.secondary
                                    }
                                )
                            }
                        }

                        if (monthlyBudgetLimit != null) {
                            LinearProgressIndicator(
                                progress = { animatedProgress },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(7.dp)
                                    .clip(RoundedCornerShape(999.dp)),
                                color = if (isOverBudget) {
                                    MaterialTheme.colorScheme.error
                                } else {
                                    MaterialTheme.colorScheme.secondary
                                },
                                trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PipelineCounterTile(
    status: GameCollectionStatus,
    count: Int,
    accent: Color,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bg by animateColorAsState(
        targetValue = if (selected) accent.copy(alpha = 0.2f) else MaterialTheme.colorScheme.surfaceContainerHigh,
        animationSpec = AppMotionSpecs.standardTween(200),
        label = "pipelineBg"
    )
    val border by animateColorAsState(
        targetValue = if (selected) accent else MaterialTheme.colorScheme.outlineVariant,
        animationSpec = AppMotionSpecs.standardTween(200),
        label = "pipelineBorder"
    )
    val interactionSource = remember { MutableInteractionSource() }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = bg,
        border = BorderStroke(if (selected) 1.5.dp else 1.dp, border),
        modifier = modifier
            .pressScaleEffect(interactionSource, pressedScale = 0.95f)
            .clip(RoundedCornerShape(16.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = androidx.compose.material3.ripple(),
                onClick = onClick
            )
            .testTag("collection_counter_${status.name.lowercase()}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Icon(
                imageVector = status.icon(),
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = count.toString(),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = stringResource(status.labelRes()),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun StatusFilterPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    val fg by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
        animationSpec = AppMotionSpecs.standardTween(180),
        label = "filterPillFg"
    )
    val shape = RoundedCornerShape(999.dp)
    val gradient = Brush.horizontalGradient(
        colors = listOf(
            MaterialTheme.colorScheme.primary,
            EShopRadarThemeTokens.accents.primaryGradientEnd
        )
    )
    Surface(
        shape = shape,
        color = if (selected) Color.Transparent else MaterialTheme.colorScheme.surfaceContainer,
        border = if (selected) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shadowElevation = if (selected) 4.dp else 0.dp,
        modifier = Modifier
            .clip(shape)
            .then(if (selected) Modifier.background(gradient, shape) else Modifier)
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = fg,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CollectionGameCard(
    game: CollectionGame,
    fallbackCurrency: SupportedCurrency,
    isOfflineReady: Boolean,
    onSelectStatus: (GameCollectionStatus, String) -> Unit,
    onTogglePin: () -> Unit,
    onOpenInEShop: () -> Unit,
    onEdit: () -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    var statusMenuExpanded by remember { mutableStateOf(false) }
    val currencyCode = game.currencyCode.ifBlank { fallbackCurrency.code }
    val statusColors = when (game.status) {
        GameCollectionStatus.TO_BUY -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
        GameCollectionStatus.WAITING_DEAL -> MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.onTertiaryContainer
        GameCollectionStatus.PLAYING -> MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
        GameCollectionStatus.COMPLETED -> EShopRadarThemeTokens.accents.quaternaryAccent.copy(alpha = 0.22f) to MaterialTheme.colorScheme.onSurface
    }

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(
            width = if (game.isPinned) 1.5.dp else 1.dp,
            color = if (game.isPinned) {
                MaterialTheme.colorScheme.secondary.copy(alpha = 0.65f)
            } else {
                MaterialTheme.colorScheme.outlineVariant
            }
        ),
        shadowElevation = if (game.isPinned) 4.dp else 1.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("collection_game_card_${game.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Top Row: Title + Pin + Quick Status Dropdown Pill
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = game.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (game.rating != null && game.rating in 1..5) {
                        Spacer(modifier = Modifier.height(3.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            repeat(game.rating) {
                                Icon(
                                    imageVector = Icons.Rounded.Star,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.tertiary,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                            Text(
                                text = "${game.rating}/5",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(start = 4.dp)
                            )
                        }
                    }
                }

                // Tappable Status Selector Pill
                Box {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = statusColors.first,
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .clickable { statusMenuExpanded = true }
                            .testTag("collection_status_pill_${game.id}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = game.status.icon(),
                                contentDescription = stringResource(R.string.collection_change_status_desc),
                                tint = statusColors.second,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = stringResource(game.status.labelRes()),
                                style = MaterialTheme.typography.labelSmall,
                                color = statusColors.second
                            )
                            Icon(
                                imageVector = Icons.Rounded.KeyboardArrowDown,
                                contentDescription = null,
                                tint = statusColors.second,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }

                    DropdownMenu(
                        expanded = statusMenuExpanded,
                        onDismissRequest = { statusMenuExpanded = false }
                    ) {
                        GameCollectionStatus.entries.forEach { option ->
                            val optionLabel = stringResource(option.labelRes())
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = optionLabel,
                                        color = if (option == game.status) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.onSurface
                                        }
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = option.icon(),
                                        contentDescription = null,
                                        tint = if (option == game.status) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        }
                                    )
                                },
                                onClick = {
                                    statusMenuExpanded = false
                                    if (option != game.status) {
                                        onSelectStatus(option, optionLabel)
                                    }
                                }
                            )
                        }
                    }
                }
            }

            // Metadata Badges (Noted Price, Target Budget, Within Budget, Region, Offline Ready)
            val hasBadges = game.notedPrice != null ||
                game.targetBudget != null ||
                !game.storeRegion.isNullOrBlank() ||
                isOfflineReady
            if (hasBadges) {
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
                    if (game.isWithinBudget) {
                        StatusPill(
                            label = stringResource(R.string.collection_within_budget_badge),
                            containerColor = MaterialTheme.colorScheme.secondary,
                            contentColor = MaterialTheme.colorScheme.onSecondary,
                            leadingIcon = Icons.Rounded.CheckCircle
                        )
                    }
                    game.storeRegion?.takeIf { it.isNotBlank() }?.let { region ->
                        StatusPill(
                            label = stringResource(R.string.collection_region_chip, region),
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            contentColor = MaterialTheme.colorScheme.secondary,
                            leadingIcon = Icons.Rounded.Public
                        )
                    }
                    if (isOfflineReady) {
                        StatusPill(
                            label = stringResource(R.string.offline_ready_badge),
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                            leadingIcon = Icons.Rounded.CloudDone
                        )
                    }
                }
            }

            // Optional Personal Note
            if (!game.notes.isNullOrBlank()) {
                Text(
                    text = game.notes,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // Action Bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                if (game.hasEShopLink) {
                    Button(
                        onClick = onOpenInEShop,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                        ),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier.testTag("collection_open_eshop_${game.id}")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.collection_open_eshop_cta),
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                } else {
                    Spacer(modifier = Modifier.width(1.dp))
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onTogglePin,
                        modifier = Modifier.testTag("collection_pin_${game.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PushPin,
                            contentDescription = stringResource(R.string.collection_pin_desc),
                            tint = if (game.isPinned) {
                                MaterialTheme.colorScheme.secondary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    IconButton(
                        onClick = onEdit,
                        modifier = Modifier.testTag("collection_edit_${game.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = stringResource(R.string.collection_edit_desc),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    IconButton(
                        onClick = onShare,
                        modifier = Modifier.testTag("collection_share_${game.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Share,
                            contentDescription = stringResource(R.string.collection_share_desc),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier.testTag("collection_delete_${game.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = stringResource(R.string.collection_delete_desc, game.title),
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}
