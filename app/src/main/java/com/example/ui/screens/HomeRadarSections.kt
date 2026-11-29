package com.example.ui.screens

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.ShowChart
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.automirrored.rounded.TrendingDown
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import com.example.R
import com.example.data.FavoritesRepository
import com.example.domain.FavoriteCategory
import com.example.domain.FavoriteGame
import com.example.domain.FavoriteSortOrder
import com.example.domain.NotificationEntry
import com.example.domain.PriceChangeType
import com.example.domain.PriceHistoryPoint
import com.example.domain.PriceSyncInterval
import com.example.domain.PriceTrackingStatus
import com.example.domain.SupportedCurrency
import com.example.notifications.NotificationFilter
import com.example.notifications.NotificationsUiState
import com.example.ui.components.AppMotionSpecs
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.PriceSparklineCanvas
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.TargetBudgetProgressBar
import com.example.ui.components.labelRes
import com.example.ui.components.pressScaleEffect
import java.text.DateFormat
import java.util.Date
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Modular LazyColumn sections rendered inside HomeScreen when the user selects
 * "Takip Listem" (Watchlist) or "Fiyat Hareketi" (Price Alerts).
 */
fun LazyListScope.watchlistRadarItems(
    favoritesState: FavoritesUiState,
    cachedOfflineSlugs: Set<String> = emptySet(),
    isRefreshingPrices: Boolean,
    onRefreshPrices: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onSelectFilter: (FavoritesFilter) -> Unit,
    onSelectSortOrder: (FavoriteSortOrder) -> Unit,
    onAddClick: () -> Unit,
    onTogglePin: (FavoriteGame) -> Unit,
    onEdit: (FavoriteGame) -> Unit,
    onOpenHistory: (FavoriteGame) -> Unit,
    onShare: (FavoriteGame, SupportedCurrency) -> Unit,
    onOpenUrl: (String) -> Unit,
    onDelete: (FavoriteGame) -> Unit
) {
    item(key = "watchlist_toolbar") {
        WatchlistHeaderToolbar(
            allFavorites = favoritesState.allFavorites,
            budgetSummary = favoritesState.budgetSummary,
            currency = favoritesState.activeCurrency,
            isRefreshingPrices = isRefreshingPrices,
            onRefreshPrices = onRefreshPrices,
            onSelectSortOrder = onSelectSortOrder,
            onAddClick = onAddClick
        )
    }

    if (favoritesState.allFavorites.isNotEmpty()) {
        item(key = "watchlist_search_and_filters") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = favoritesState.searchQuery,
                    onValueChange = onSearchQueryChange,
                    placeholder = { Text(stringResource(R.string.favorites_search_hint)) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary
                        )
                    },
                    trailingIcon = if (favoritesState.searchQuery.isNotEmpty()) {
                        {
                            IconButton(onClick = { onSearchQueryChange("") }) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = stringResource(R.string.action_cancel)
                                )
                            }
                        }
                    } else null,
                    singleLine = true,
                    shape = RoundedCornerShape(18.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("favorites_search_input")
                )

                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item(key = "filter_all") {
                        FilterChip(
                            selected = favoritesState.selectedFilter == FavoritesFilter.All,
                            onClick = { onSelectFilter(FavoritesFilter.All) },
                            label = { Text(stringResource(R.string.favorites_filter_all)) }
                        )
                    }
                    if (favoritesState.budgetSummary.targetHitCount > 0) {
                        item(key = "filter_target_hit") {
                            FilterChip(
                                selected = favoritesState.selectedFilter == FavoritesFilter.TargetReached,
                                onClick = { onSelectFilter(FavoritesFilter.TargetReached) },
                                label = {
                                    Text(
                                        "${stringResource(R.string.favorites_filter_target_hit)} (${favoritesState.budgetSummary.targetHitCount})"
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.CheckCircle,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            )
                        }
                    }
                    item(key = "filter_pinned") {
                        FilterChip(
                            selected = favoritesState.selectedFilter == FavoritesFilter.Pinned,
                            onClick = { onSelectFilter(FavoritesFilter.Pinned) },
                            label = { Text(stringResource(R.string.favorites_filter_pinned)) },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.PushPin,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        )
                    }
                    items(
                        items = FavoriteCategory.entries,
                        key = { "cat_${it.storageKey}" }
                    ) { category ->
                        FilterChip(
                            selected = favoritesState.selectedFilter == FavoritesFilter.ByCategory(category),
                            onClick = { onSelectFilter(FavoritesFilter.ByCategory(category)) },
                            label = { Text(stringResource(category.labelRes())) }
                        )
                    }
                }
            }
        }
    }

    if (favoritesState.allFavorites.isEmpty()) {
        item(key = "watchlist_empty") {
            EmptyStateCard(
                icon = Icons.Rounded.BookmarkBorder,
                title = stringResource(R.string.favorites_empty_title),
                body = stringResource(R.string.favorites_empty_body),
                modifier = Modifier.testTag("favorites_empty_state"),
                action = {
                    Button(
                        onClick = onAddClick,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.testTag("favorites_empty_add_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.favorites_add))
                    }
                }
            )
        }
    } else if (favoritesState.filteredFavorites.isEmpty()) {
        item(key = "watchlist_filter_empty") {
            EmptyStateCard(
                icon = Icons.Rounded.Search,
                title = stringResource(R.string.favorites_no_filter_matches),
                body = stringResource(R.string.favorites_subtitle)
            )
        }
    } else {
        items(
            items = favoritesState.filteredFavorites,
            key = { "fav_${it.id}" }
        ) { game ->
            val historyPoints = favoritesState.priceHistoryByGameId[game.id].orEmpty()
            val isOfflineCached = game.gameSlug?.lowercase(java.util.Locale.ROOT) in cachedOfflineSlugs
            RadarFavoriteGameCard(
                game = game,
                historyPoints = historyPoints,
                currency = favoritesState.activeCurrency,
                isOfflineCached = isOfflineCached,
                onTogglePin = { onTogglePin(game) },
                onEdit = { onEdit(game) },
                onOpenHistory = { onOpenHistory(game) },
                onShare = { onShare(game, favoritesState.activeCurrency) },
                onOpenUrl = onOpenUrl,
                onDelete = { onDelete(game) },
                modifier = Modifier.animateItem()
            )
        }
    }
}

fun LazyListScope.priceAlertsRadarItems(
    notificationsState: NotificationsUiState,
    onCheckNow: () -> Unit,
    onSelectFilter: (NotificationFilter) -> Unit,
    onMarkAsRead: (Long) -> Unit,
    onMarkAllRead: () -> Unit,
    onClearHistory: () -> Unit,
    onOpenGameUrl: (String) -> Unit
) {
    item(key = "alerts_engine_card") {
        RadarEngineTelemetryCard(
            trackedCount = notificationsState.trackedFavorites.size,
            untrackableCount = notificationsState.untrackableFavoritesCount,
            alertsEnabled = notificationsState.priceAlertsEnabled,
            syncInterval = notificationsState.syncInterval,
            lastSyncAt = notificationsState.lastBackgroundSyncAt,
            lastSyncSummary = notificationsState.lastSyncSummary,
            isCheckingNow = notificationsState.isCheckingNow,
            onCheckNow = onCheckNow
        )
    }

    if (notificationsState.trackedFavorites.isNotEmpty()) {
        item(key = "alerts_tracked_strip") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SectionHeader(
                    title = stringResource(
                        R.string.notifications_tracked_games_header,
                        notificationsState.trackedFavorites.size
                    )
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(
                        items = notificationsState.trackedFavorites,
                        key = { "tracked_${it.id}" }
                    ) { game ->
                        TrackedGamePriceCard(
                            game = game,
                            fallbackCurrency = notificationsState.activeCurrency,
                            onClick = { game.url?.let(onOpenGameUrl) },
                            modifier = Modifier.animateItem()
                        )
                    }
                }
            }
        }
    }

    item(key = "alerts_history_header") {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = stringResource(R.string.notifications_history_header),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (notificationsState.unreadCount > 0) {
                        TextButton(
                            onClick = onMarkAllRead,
                            modifier = Modifier.testTag("notifications_mark_all_read")
                        ) {
                            Text(stringResource(R.string.notifications_mark_all_read))
                        }
                    }
                    if (notificationsState.history.isNotEmpty()) {
                        TextButton(
                            onClick = onClearHistory,
                            modifier = Modifier.testTag("notifications_clear_history")
                        ) {
                            Text(stringResource(R.string.notifications_clear_history))
                        }
                    }
                }
            }

            if (notificationsState.history.isNotEmpty()) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item(key = "notif_all") {
                        FilterChip(
                            selected = notificationsState.selectedFilter == NotificationFilter.ALL,
                            onClick = { onSelectFilter(NotificationFilter.ALL) },
                            label = { Text(stringResource(R.string.notifications_filter_all)) }
                        )
                    }
                    item(key = "notif_drops") {
                        FilterChip(
                            selected = notificationsState.selectedFilter == NotificationFilter.DROPS,
                            onClick = { onSelectFilter(NotificationFilter.DROPS) },
                            label = { Text(stringResource(R.string.notifications_filter_drops)) },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.TrendingDown,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        )
                    }
                    item(key = "notif_rises") {
                        FilterChip(
                            selected = notificationsState.selectedFilter == NotificationFilter.RISES,
                            onClick = { onSelectFilter(NotificationFilter.RISES) },
                            label = { Text(stringResource(R.string.notifications_filter_rises)) },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.TrendingUp,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        )
                    }
                    item(key = "notif_unread") {
                        FilterChip(
                            selected = notificationsState.selectedFilter == NotificationFilter.UNREAD,
                            onClick = { onSelectFilter(NotificationFilter.UNREAD) },
                            label = {
                                val suffix = if (notificationsState.unreadCount > 0) {
                                    " (${notificationsState.unreadCount})"
                                } else ""
                                Text("${stringResource(R.string.notifications_filter_unread)}$suffix")
                            }
                        )
                    }
                }
            }
        }
    }

    if (notificationsState.history.isEmpty()) {
        item(key = "alerts_empty") {
            EmptyStateCard(
                icon = Icons.Rounded.NotificationsNone,
                title = stringResource(R.string.notifications_empty_title),
                body = stringResource(R.string.notifications_empty_body),
                modifier = Modifier.testTag("notifications_empty_state")
            )
        }
    } else if (notificationsState.filteredHistory.isEmpty()) {
        item(key = "alerts_filter_empty") {
            EmptyStateCard(
                icon = Icons.Rounded.NotificationsNone,
                title = stringResource(R.string.notifications_filter_empty),
                body = stringResource(R.string.notifications_subtitle)
            )
        }
    } else {
        items(
            items = notificationsState.filteredHistory,
            key = { "alert_${it.id}" }
        ) { entry ->
            RadarPriceAlertCard(
                entry = entry,
                onClick = {
                    if (!entry.isRead) {
                        onMarkAsRead(entry.id)
                    }
                    entry.relatedUrl?.let(onOpenGameUrl)
                },
                modifier = Modifier.animateItem()
            )
        }
    }
}

@Composable
private fun WatchlistHeaderToolbar(
    allFavorites: List<FavoriteGame>,
    budgetSummary: WatchlistBudgetSummary,
    currency: SupportedCurrency,
    isRefreshingPrices: Boolean,
    onRefreshPrices: () -> Unit,
    onSelectSortOrder: (FavoriteSortOrder) -> Unit,
    onAddClick: () -> Unit
) {
    var sortMenuExpanded by remember { mutableStateOf(false) }
    val pinnedCount = remember(allFavorites) { allFavorites.count { it.isPinned } }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = onAddClick,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                modifier = Modifier
                    .weight(1f)
                    .height(46.dp)
                    .testTag("favorites_add_fab")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(stringResource(R.string.favorites_add))
            }

            if (allFavorites.isNotEmpty()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    IconButton(
                        onClick = onRefreshPrices,
                        enabled = !isRefreshingPrices,
                        modifier = Modifier.testTag("favorites_refresh_prices_button")
                    ) {
                        if (isRefreshingPrices) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = stringResource(R.string.favorites_refresh_prices_desc),
                                tint = MaterialTheme.colorScheme.secondary
                            )
                        }
                    }
                }

                Box {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        IconButton(
                            onClick = { sortMenuExpanded = true },
                            modifier = Modifier.testTag("favorites_sort_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Sort,
                                contentDescription = stringResource(R.string.favorites_sort_desc),
                                tint = MaterialTheme.colorScheme.secondary
                            )
                        }
                    }
                    DropdownMenu(
                        expanded = sortMenuExpanded,
                        onDismissRequest = { sortMenuExpanded = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.favorites_sort_newest)) },
                            onClick = {
                                onSelectSortOrder(FavoriteSortOrder.NEWEST)
                                sortMenuExpanded = false
                            }
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.favorites_sort_current_price)) },
                            onClick = {
                                onSelectSortOrder(FavoriteSortOrder.CURRENT_PRICE_ASC)
                                sortMenuExpanded = false
                            }
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.favorites_sort_biggest_drop)) },
                            onClick = {
                                onSelectSortOrder(FavoriteSortOrder.BIGGEST_DROP)
                                sortMenuExpanded = false
                            }
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.favorites_sort_target_price)) },
                            onClick = {
                                onSelectSortOrder(FavoriteSortOrder.TARGET_PRICE)
                                sortMenuExpanded = false
                            }
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.favorites_sort_az)) },
                            onClick = {
                                onSelectSortOrder(FavoriteSortOrder.TITLE_AZ)
                                sortMenuExpanded = false
                            }
                        )
                    }
                }
            }
        }

        if (allFavorites.isNotEmpty()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                RadarStatTile(
                    value = "${allFavorites.size}",
                    label = stringResource(R.string.favorites_stat_total),
                    accent = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f)
                )
                RadarStatTile(
                    value = "$pinnedCount",
                    label = stringResource(R.string.favorites_stat_pinned),
                    accent = MaterialTheme.colorScheme.tertiary,
                    modifier = Modifier.weight(1f)
                )
                RadarStatTile(
                    value = "${budgetSummary.budgetedGamesCount}",
                    label = stringResource(R.string.favorites_stat_budget),
                    accent = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.weight(1f)
                )
            }

            if (budgetSummary.trackedGamesInCurrency > 0 || budgetSummary.budgetedGamesCount > 0) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            if (budgetSummary.trackedGamesInCurrency > 0) {
                                Text(
                                    text = stringResource(
                                        R.string.favorites_budget_summary_live,
                                        FavoritesRepository.formatTargetPrice(budgetSummary.totalLivePrice),
                                        currency.code,
                                        budgetSummary.trackedGamesInCurrency
                                    ),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                            }
                            if (budgetSummary.budgetedGamesCount > 0) {
                                Text(
                                    text = stringResource(
                                        R.string.favorites_budget_summary_target,
                                        FavoritesRepository.formatTargetPrice(budgetSummary.totalTargetBudget),
                                        currency.code
                                    ),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        if (budgetSummary.targetHitCount > 0) {
                            StatusPill(
                                label = "${budgetSummary.targetHitCount} ${stringResource(R.string.favorites_filter_target_hit)}",
                                containerColor = MaterialTheme.colorScheme.secondary,
                                contentColor = MaterialTheme.colorScheme.onSecondary
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RadarStatTile(
    value: String,
    label: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f))
    ) {
        Column(
            modifier = Modifier
                .background(
                    Brush.verticalGradient(
                        colors = listOf(accent.copy(alpha = 0.14f), Color.Transparent)
                    )
                )
                .padding(horizontal = 14.dp, vertical = 11.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                color = accent
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun RadarFavoriteGameCard(
    game: FavoriteGame,
    historyPoints: List<PriceHistoryPoint>,
    currency: SupportedCurrency,
    isOfflineCached: Boolean,
    onTogglePin: () -> Unit,
    onEdit: () -> Unit,
    onOpenHistory: () -> Unit,
    onShare: () -> Unit,
    onOpenUrl: (String) -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val categoryAccent = when (game.category) {
        FavoriteCategory.PRIORITY -> MaterialTheme.colorScheme.primary
        FavoriteCategory.WAITING_SALE -> MaterialTheme.colorScheme.secondary
        FavoriteCategory.WISHLIST -> MaterialTheme.colorScheme.tertiary
        FavoriteCategory.BACKLOG -> MaterialTheme.colorScheme.outline
    }
    val liveCurrency = game.lastCheckedCurrency ?: currency.code
    val currencyHistory = remember(historyPoints, liveCurrency) {
        val same = historyPoints.filter { it.currencyCode.equals(liveCurrency, ignoreCase = true) }
        if (same.isNotEmpty()) same else historyPoints
    }
    val lowestSeen = remember(currencyHistory) {
        if (currencyHistory.size >= 2) currencyHistory.minOfOrNull { it.price } else null
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .animateContentSize(animationSpec = AppMotionSpecs.snappySpring())
            .testTag("favorite_game_card"),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(
            width = 1.dp,
            color = if (game.isPinned) {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
            } else {
                MaterialTheme.colorScheme.outlineVariant
            }
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
        ) {
            Box(
                modifier = Modifier
                    .width(5.dp)
                    .fillMaxHeight()
                    .background(categoryAccent)
            )

            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    StatusPill(
                        label = stringResource(game.category.labelRes()),
                        containerColor = categoryAccent.copy(alpha = 0.16f),
                        contentColor = categoryAccent
                    )

                    game.targetPrice?.let { price ->
                        StatusPill(
                            label = stringResource(
                                R.string.favorites_target_price_chip,
                                FavoritesRepository.formatTargetPrice(price),
                                currency.code
                            ),
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }

                    if (isOfflineCached) {
                        StatusPill(
                            label = stringResource(R.string.offline_ready_badge),
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                            leadingIcon = Icons.Rounded.CloudDone
                        )
                    }

                    Spacer(modifier = Modifier.weight(1f))

                    IconButton(
                        onClick = onTogglePin,
                        modifier = Modifier.testTag("pin_favorite_button")
                    ) {
                        Icon(
                            imageVector = if (game.isPinned) Icons.Rounded.PushPin else Icons.Outlined.PushPin,
                            contentDescription = stringResource(R.string.favorites_pin_desc),
                            tint = if (game.isPinned) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                }

                Column(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = game.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (!game.notes.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = game.notes,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    when {
                        game.lastKnownPrice != null -> {
                            val prev = game.previousPrice
                            val deltaArrow = when {
                                prev != null && game.lastKnownPrice < prev -> " ↓"
                                prev != null && game.lastKnownPrice > prev -> " ↑"
                                else -> ""
                            }
                            StatusPill(
                                label = stringResource(
                                    R.string.favorites_live_price_chip,
                                    FavoritesRepository.formatTargetPrice(game.lastKnownPrice),
                                    "$liveCurrency$deltaArrow"
                                ),
                                containerColor = if (prev != null && game.lastKnownPrice > prev) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.secondaryContainer
                                },
                                contentColor = if (prev != null && game.lastKnownPrice > prev) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSecondaryContainer
                                }
                            )
                            if (game.isTargetReached) {
                                StatusPill(
                                    label = stringResource(R.string.favorites_target_hit_chip),
                                    containerColor = MaterialTheme.colorScheme.secondary,
                                    contentColor = MaterialTheme.colorScheme.onSecondary
                                )
                            } else if (lowestSeen != null) {
                                StatusPill(
                                    label = stringResource(
                                        R.string.favorites_lowest_seen_badge,
                                        FavoritesRepository.formatTargetPrice(lowestSeen),
                                        liveCurrency
                                    ),
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        !game.isTrackable || game.trackingStatus == PriceTrackingStatus.NO_URL -> {
                            Text(
                                text = stringResource(R.string.favorites_tracking_no_url),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        game.trackingStatus == PriceTrackingStatus.UNAVAILABLE -> {
                            Text(
                                text = stringResource(R.string.favorites_tracking_unavailable),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.tertiary
                            )
                        }
                        else -> {
                            Text(
                                text = stringResource(R.string.favorites_tracking_pending),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                    }
                }

                // Target budget proximity indicator when both live price and target budget exist
                if (game.lastKnownPrice != null && game.targetPrice != null) {
                    TargetBudgetProgressBar(
                        currentPrice = game.lastKnownPrice,
                        targetPrice = game.targetPrice,
                        currencyCode = liveCurrency
                    )
                }

                // Inline real price trend sparkline when 2+ observations exist
                if (currencyHistory.size >= 2) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(onClick = onOpenHistory)
                            .testTag("favorite_sparkline_card")
                    ) {
                        PriceSparklineCanvas(
                            points = currencyHistory,
                            targetPrice = game.targetPrice,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(46.dp)
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }

                if (!game.url.isNullOrBlank()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Link,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = game.url,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    if (!game.url.isNullOrBlank()) {
                        FilledTonalButton(
                            onClick = { onOpenUrl(game.url) },
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier.testTag("open_favorite_url_button")
                        ) {
                            Text(
                                text = stringResource(R.string.favorites_open_in_eshop),
                                style = MaterialTheme.typography.labelMedium
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                contentDescription = null,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    } else {
                        Spacer(modifier = Modifier.width(1.dp))
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (game.lastKnownPrice != null || currencyHistory.isNotEmpty()) {
                            IconButton(
                                onClick = onOpenHistory,
                                modifier = Modifier.testTag("history_favorite_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ShowChart,
                                    contentDescription = stringResource(R.string.favorites_history_button_desc),
                                    tint = MaterialTheme.colorScheme.secondary
                                )
                            }
                        }
                        IconButton(
                            onClick = onEdit,
                            modifier = Modifier.testTag("edit_favorite_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Edit,
                                contentDescription = stringResource(R.string.favorites_edit_desc),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(
                            onClick = onShare,
                            modifier = Modifier.testTag("share_favorite_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Share,
                                contentDescription = stringResource(R.string.favorites_share_desc),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(
                            onClick = onDelete,
                            modifier = Modifier.testTag("delete_favorite_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = stringResource(R.string.favorites_delete_desc, game.title),
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RadarEngineTelemetryCard(
    trackedCount: Int,
    untrackableCount: Int,
    alertsEnabled: Boolean,
    syncInterval: PriceSyncInterval,
    lastSyncAt: Long?,
    lastSyncSummary: String?,
    isCheckingNow: Boolean,
    onCheckNow: () -> Unit
) {
    val formattedLastSync = remember(lastSyncAt) {
        lastSyncAt?.let {
            DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(it))
        }
    }

    val statusText = when {
        !alertsEnabled -> stringResource(R.string.notifications_engine_paused)
        trackedCount == 0 -> stringResource(R.string.notifications_engine_no_games)
        else -> stringResource(
            R.string.notifications_engine_active,
            trackedCount,
            syncInterval.hours.toInt()
        )
    }

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(
            1.dp,
            if (alertsEnabled && trackedCount > 0) {
                MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f)
            } else {
                MaterialTheme.colorScheme.outlineVariant
            }
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .animateContentSize(animationSpec = AppMotionSpecs.snappySpring())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    modifier = Modifier.size(44.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Radar,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.notifications_engine_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (formattedLastSync != null || !lastSyncSummary.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        if (formattedLastSync != null) {
                            Text(
                                text = stringResource(R.string.notifications_last_sync, formattedLastSync),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                        if (!lastSyncSummary.isNullOrBlank()) {
                            Text(
                                text = lastSyncSummary,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            if (untrackableCount > 0) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.BatteryChargingFull,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = stringResource(R.string.notifications_engine_untrackable_hint, untrackableCount),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.tertiary
                    )
                }
            }

            Button(
                onClick = onCheckNow,
                enabled = !isCheckingNow && trackedCount > 0,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("notifications_check_now_button")
            ) {
                if (isCheckingNow) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.notifications_checking_now))
                } else {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.notifications_check_now))
                }
            }
        }
    }
}

@Composable
private fun TrackedGamePriceCard(
    game: FavoriteGame,
    fallbackCurrency: SupportedCurrency,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val currencyCode = game.lastCheckedCurrency ?: fallbackCurrency.code
    val interactionSource = remember { MutableInteractionSource() }
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(
            1.dp,
            if (game.isTargetReached) {
                MaterialTheme.colorScheme.secondary
            } else {
                MaterialTheme.colorScheme.outlineVariant
            }
        ),
        modifier = modifier
            .width(172.dp)
            .pressScaleEffect(interactionSource)
            .clip(RoundedCornerShape(16.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = androidx.compose.material3.ripple(),
                onClick = onClick
            )
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = game.title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (game.lastKnownPrice != null) {
                Text(
                    text = "${FavoritesRepository.formatTargetPrice(game.lastKnownPrice)} $currencyCode",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.secondary
                )
            } else {
                Text(
                    text = stringResource(R.string.favorites_tracking_pending),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (game.isTargetReached) {
                StatusPill(
                    label = stringResource(R.string.favorites_target_hit_chip),
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                )
            } else if (game.targetPrice != null) {
                Text(
                    text = stringResource(
                        R.string.favorites_target_price_chip,
                        FavoritesRepository.formatTargetPrice(game.targetPrice),
                        fallbackCurrency.code
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun RadarPriceAlertCard(
    entry: NotificationEntry,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val formattedDate = remember(entry.createdAt) {
        DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT)
            .format(Date(entry.createdAt))
    }

    val isDrop = entry.changeType == PriceChangeType.PRICE_DROP ||
        entry.changeType == PriceChangeType.TARGET_HIT
    val isRise = entry.changeType == PriceChangeType.PRICE_RISE

    val accentColor = when {
        isDrop -> MaterialTheme.colorScheme.secondary
        isRise -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.tertiary
    }

    val badgeIcon = when {
        entry.changeType == PriceChangeType.TARGET_HIT -> Icons.Rounded.CheckCircle
        isDrop -> Icons.AutoMirrored.Rounded.TrendingDown
        isRise -> Icons.AutoMirrored.Rounded.TrendingUp
        else -> Icons.Rounded.Radar
    }

    val percentDelta = remember(entry.oldPrice, entry.newPrice) {
        val oldP = entry.oldPrice
        val newP = entry.newPrice
        if (oldP != null && newP != null && oldP > 0.0) {
            val pct = ((abs(newP - oldP) / oldP) * 100.0).roundToInt()
            if (pct > 0) {
                if (newP < oldP) "-%$pct" else "+%$pct"
            } else null
        } else null
    }
    val interactionSource = remember { MutableInteractionSource() }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .pressScaleEffect(interactionSource, pressedScale = 0.98f)
            .clip(RoundedCornerShape(20.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = androidx.compose.material3.ripple(),
                onClick = onClick
            )
            .testTag("notification_history_card"),
        shape = RoundedCornerShape(20.dp),
        color = if (entry.isRead) {
            MaterialTheme.colorScheme.surfaceContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        },
        border = BorderStroke(
            width = 1.dp,
            color = if (!entry.isRead) {
                accentColor.copy(alpha = 0.55f)
            } else {
                MaterialTheme.colorScheme.outlineVariant
            }
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
        ) {
            Box(
                modifier = Modifier
                    .width(5.dp)
                    .fillMaxHeight()
                    .background(accentColor)
            )

            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = badgeIcon,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = entry.title,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (!entry.isRead) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(accentColor)
                        )
                    }
                }

                if (entry.newPrice != null && !entry.currencyCode.isNullOrBlank()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        StatusPill(
                            label = stringResource(
                                R.string.notifications_current_price_badge,
                                FavoritesRepository.formatTargetPrice(entry.newPrice),
                                entry.currencyCode
                            ),
                            containerColor = accentColor.copy(alpha = 0.18f),
                            contentColor = accentColor
                        )
                        if (percentDelta != null) {
                            StatusPill(
                                label = percentDelta,
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                                contentColor = accentColor
                            )
                        }
                        if (entry.oldPrice != null) {
                            Text(
                                text = stringResource(
                                    R.string.notifications_previous_price_label,
                                    FavoritesRepository.formatTargetPrice(entry.oldPrice),
                                    entry.currencyCode
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                Text(
                    text = entry.message,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = formattedDate,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (!entry.relatedUrl.isNullOrBlank()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.favorites_open_in_eshop),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.secondary
                            )
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(13.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
