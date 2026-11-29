package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.LocalOffer
import androidx.compose.material.icons.rounded.NewReleases
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material.icons.rounded.ViewList
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.FavoritesRepository
import com.example.domain.EShopSection
import com.example.domain.FavoriteGame
import com.example.domain.RecentlyViewedItem
import com.example.domain.SupportedCurrency
import com.example.domain.UrlSafetyValidator
import com.example.notifications.NotificationsViewModel
import com.example.ui.components.AppMotionSpecs
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.PriceHistoryBottomSheet
import com.example.ui.components.RadarAppLogo
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.labelRes
import com.example.ui.components.pressScaleEffect
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.NeonMagenta
import com.example.ui.theme.radarAtmosphereBackground
import java.util.Locale

private enum class HomeRadarSection {
    DISCOVER,
    WATCHLIST,
    PRICE_ALERTS
}

@Composable
fun HomeScreen(
    homeViewModel: HomeViewModel,
    favoritesViewModel: FavoritesViewModel,
    notificationsViewModel: NotificationsViewModel,
    onOpenEShop: () -> Unit,
    onOpenEShopSection: (EShopSection) -> Unit,
    onSearchInEShop: (String) -> Unit,
    onOpenRecentUrl: (String) -> Unit,
    onOpenAddFavoriteDialog: () -> Unit,
    onOpenEditFavoriteDialog: (FavoriteGame) -> Unit,
    onSaveRecentToFavorite: (title: String, url: String) -> Unit,
    onShareFavorite: (FavoriteGame, SupportedCurrency) -> Unit,
    onShowUndoRemoval: (FavoriteGame) -> Unit,
    onSyncMessage: (String) -> Unit,
    cachedOfflineSlugs: Set<String> = emptySet(),
    modifier: Modifier = Modifier
) {
    val homeState by homeViewModel.uiState.collectAsStateWithLifecycle()
    val favoritesState by favoritesViewModel.uiState.collectAsStateWithLifecycle()
    val notificationsState by notificationsViewModel.uiState.collectAsStateWithLifecycle()

    var activeSectionKey by rememberSaveable { mutableStateOf(HomeRadarSection.DISCOVER.name) }
    val activeSection = HomeRadarSection.valueOf(activeSectionKey)

    var searchQuery by rememberSaveable { mutableStateOf("") }
    var inspectedHistoryGameId by remember { mutableStateOf<Long?>(null) }
    val keyboardController = LocalSoftwareKeyboardController.current

    fun submitSearch(queryOverride: String? = null) {
        val trimmed = (queryOverride ?: searchQuery).trim()
        if (trimmed.isNotEmpty()) {
            keyboardController?.hide()
            homeViewModel.recordSearch(trimmed)
            onSearchInEShop(trimmed)
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .radarAtmosphereBackground(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 700.dp)
                .statusBarsPadding()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 10.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                HomeCommandHeader(offlineCachedCount = cachedOfflineSlugs.size)

                // Clean 3-section Radar Switcher: Keşfet | Takip Listem | Fiyat Hareketi
                HomeRadarSegmentBar(
                    activeSection = activeSection,
                    watchlistCount = favoritesState.allFavorites.size,
                    unreadAlertsCount = notificationsState.unreadCount,
                    onSelect = { activeSectionKey = it.name }
                )
            }

            AnimatedContent(
                targetState = activeSection,
                transitionSpec = {
                    val forward = targetState.ordinal >= initialState.ordinal
                    val slideSpec = AppMotionSpecs.standardTween<androidx.compose.ui.unit.IntOffset>(250)
                    val fadeInSpec = AppMotionSpecs.standardTween<Float>(220)
                    val fadeOutSpec = AppMotionSpecs.standardTween<Float>(160)
                    if (forward) {
                        (slideInHorizontally(slideSpec) { it / 6 } + fadeIn(fadeInSpec))
                            .togetherWith(slideOutHorizontally(slideSpec) { -it / 6 } + fadeOut(fadeOutSpec))
                    } else {
                        (slideInHorizontally(slideSpec) { -it / 6 } + fadeIn(fadeInSpec))
                            .togetherWith(slideOutHorizontally(slideSpec) { it / 6 } + fadeOut(fadeOutSpec))
                    }
                },
                label = "homeRadarSection",
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) { currentSection ->
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = 20.dp,
                        end = 20.dp,
                        top = 8.dp,
                        bottom = 28.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(18.dp)
                ) {
                    when (currentSection) {
                        HomeRadarSection.DISCOVER -> {
                            // Spotlight Live Search Capsule + Recent Searches
                            item(key = "home_search") {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                placeholder = { Text(stringResource(R.string.home_search_placeholder)) },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.Search,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.secondary
                                    )
                                },
                                trailingIcon = {
                                    if (searchQuery.isNotEmpty()) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            IconButton(onClick = { searchQuery = "" }) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Close,
                                                    contentDescription = stringResource(R.string.action_cancel)
                                                )
                                            }
                                            IconButton(
                                                onClick = { submitSearch() },
                                                modifier = Modifier.testTag("home_search_submit_button")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                                    contentDescription = stringResource(R.string.home_search_action_desc),
                                                    tint = MaterialTheme.colorScheme.primary
                                                )
                                            }
                                        }
                                    }
                                },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                keyboardActions = KeyboardActions(onSearch = { submitSearch() }),
                                shape = RoundedCornerShape(20.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                                    focusedBorderColor = MaterialTheme.colorScheme.secondary,
                                    unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("home_search_input")
                            )

                            if (homeState.recentSearches.isNotEmpty()) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    LazyRow(
                                        modifier = Modifier.weight(1f),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        items(
                                            items = homeState.recentSearches,
                                            key = { "recent_search_$it" }
                                        ) { term ->
                                            AssistChip(
                                                onClick = {
                                                    searchQuery = term
                                                    submitSearch(term)
                                                },
                                                label = {
                                                    Text(
                                                        text = term,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                },
                                                leadingIcon = {
                                                    Icon(
                                                        imageVector = Icons.Rounded.History,
                                                        contentDescription = null,
                                                        modifier = Modifier.size(15.dp),
                                                        tint = MaterialTheme.colorScheme.secondary
                                                    )
                                                },
                                                modifier = Modifier
                                                    .animateItem()
                                                    .testTag("recent_search_chip")
                                            )
                                        }
                                    }
                                    TextButton(
                                        onClick = homeViewModel::clearRecentSearches,
                                        modifier = Modifier.testTag("clear_recent_searches_button")
                                    ) {
                                        Text(
                                            text = stringResource(R.string.home_recent_searches_clear),
                                            style = MaterialTheme.typography.labelSmall
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Neo-Console Hero Card with Dual Live CTAs
                    item(key = "home_hero") {
                        NeoConsoleHeroCard(
                            currency = homeState.activeCurrency,
                            onOpenEShop = onOpenEShop,
                            onOpenDeals = { onOpenEShopSection(EShopSection.ON_SALE) }
                        )
                    }

                    // Asymmetric Bento Grid for Live eShop-Prices Sections
                    item(key = "home_bento") {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            SectionHeader(title = stringResource(R.string.home_quick_discover))

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(IntrinsicSize.Min),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                FeaturedBentoDealTile(
                                    onClick = { onOpenEShopSection(EShopSection.ON_SALE) },
                                    modifier = Modifier
                                        .weight(1.08f)
                                        .fillMaxHeight()
                                        .testTag("home_section_on_sale")
                                )

                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    CompactBentoSectionTile(
                                        icon = Icons.Rounded.TrendingUp,
                                        accentColor = MaterialTheme.colorScheme.secondary,
                                        containerAccent = MaterialTheme.colorScheme.secondaryContainer,
                                        title = stringResource(R.string.home_section_popular),
                                        subtitle = stringResource(R.string.home_bento_popular_subtitle),
                                        onClick = { onOpenEShopSection(EShopSection.POPULAR) },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("home_section_popular")
                                    )
                                    CompactBentoSectionTile(
                                        icon = Icons.Rounded.NewReleases,
                                        accentColor = MaterialTheme.colorScheme.tertiary,
                                        containerAccent = MaterialTheme.colorScheme.tertiaryContainer,
                                        title = stringResource(R.string.home_section_new),
                                        subtitle = stringResource(R.string.home_bento_new_subtitle),
                                        onClick = { onOpenEShopSection(EShopSection.NEW_RELEASES) },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("home_section_new_releases")
                                    )
                                }
                            }

                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(18.dp))
                                    .clickable { onOpenEShopSection(EShopSection.ALL_PRICES) }
                                    .testTag("home_section_all_prices"),
                                shape = RoundedCornerShape(18.dp),
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.ViewList,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.secondary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Text(
                                        text = stringResource(R.string.home_section_all_prices),
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        text = homeState.activeCurrency.code,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.secondary
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }

                    // Personal Radar Quick Cards -> jump straight into Watchlist / Price Alerts sections
                    item(key = "home_personal_radar") {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            SectionHeader(title = stringResource(R.string.home_quick_access))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                PersonalRadarCard(
                                    icon = Icons.Rounded.Bookmark,
                                    accentColor = MaterialTheme.colorScheme.primary,
                                    containerAccent = MaterialTheme.colorScheme.primaryContainer,
                                    title = stringResource(R.string.home_tab_watchlist),
                                    subtitle = if (homeState.favoritesCount == 0) {
                                        stringResource(R.string.home_shortcut_favorites_empty)
                                    } else {
                                        stringResource(
                                            R.string.home_shortcut_favorites_count,
                                            homeState.favoritesCount
                                        )
                                    },
                                    badge = "${homeState.favoritesCount}",
                                    onClick = { activeSectionKey = HomeRadarSection.WATCHLIST.name },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("home_favorites_shortcut")
                                )

                                PersonalRadarCard(
                                    icon = Icons.Rounded.NotificationsActive,
                                    accentColor = MaterialTheme.colorScheme.secondary,
                                    containerAccent = MaterialTheme.colorScheme.secondaryContainer,
                                    title = stringResource(R.string.home_tab_alerts),
                                    subtitle = stringResource(R.string.home_shortcut_tracking_subtitle),
                                    badge = when {
                                        notificationsState.unreadCount > 0 -> "${notificationsState.unreadCount}"
                                        homeState.priceAlertsEnabled -> "ON"
                                        else -> null
                                    },
                                    onClick = { activeSectionKey = HomeRadarSection.PRICE_ALERTS.name },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("home_tracking_shortcut")
                                )
                            }
                        }
                    }

                    if (homeState.pinnedFavorites.isNotEmpty()) {
                        item(key = "home_pinned_strip") {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                SectionHeader(
                                    title = stringResource(R.string.home_pinned_favorites_title),
                                    actionLabel = stringResource(R.string.home_see_all),
                                    onActionClick = { activeSectionKey = HomeRadarSection.WATCHLIST.name }
                                )
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    items(
                                        items = homeState.pinnedFavorites,
                                        key = { "pinned_${it.id}" }
                                    ) { pinnedGame ->
                                        PinnedFavoritePreviewCard(
                                            game = pinnedGame,
                                            currency = homeState.activeCurrency,
                                            onClick = {
                                                if (!pinnedGame.url.isNullOrBlank()) {
                                                    onOpenRecentUrl(pinnedGame.url)
                                                } else {
                                                    activeSectionKey = HomeRadarSection.WATCHLIST.name
                                                }
                                            },
                                            modifier = Modifier.animateItem()
                                        )
                                    }
                                }
                            }
                        }
                    }

                    item(key = "home_recent_header") {
                        SectionHeader(
                            title = stringResource(R.string.home_recently_viewed_title),
                            actionLabel = if (homeState.recentlyViewed.isNotEmpty()) {
                                stringResource(R.string.home_recently_viewed_clear)
                            } else null,
                            onActionClick = if (homeState.recentlyViewed.isNotEmpty()) {
                                { homeViewModel.clearRecentlyViewed() }
                            } else null
                        )
                    }

                    if (homeState.recentlyViewed.isEmpty()) {
                        item(key = "home_recent_empty") {
                            EmptyStateCard(
                                icon = Icons.Rounded.History,
                                title = stringResource(R.string.home_recently_viewed_empty_title),
                                body = stringResource(R.string.home_recently_viewed_empty_body),
                                modifier = Modifier.testTag("home_recently_viewed_empty")
                            )
                        }
                    } else {
                        items(
                            items = homeState.recentlyViewed,
                            key = { "recent_${it.url}" }
                        ) { item ->
                            val slug = remember(item.url) {
                                UrlSafetyValidator.extractEShopGameSlug(item.url)?.lowercase(Locale.ROOT)
                            }
                            val isOfflineReady = slug != null && slug in cachedOfflineSlugs
                            RecentlyViewedRow(
                                item = item,
                                isOfflineReady = isOfflineReady,
                                onOpen = { onOpenRecentUrl(item.url) },
                                onSaveFavorite = { onSaveRecentToFavorite(item.title, item.url) },
                                modifier = Modifier.animateItem()
                            )
                        }
                    }
                }

                HomeRadarSection.WATCHLIST -> {
                    watchlistRadarItems(
                        favoritesState = favoritesState,
                        cachedOfflineSlugs = cachedOfflineSlugs,
                        isRefreshingPrices = notificationsState.isCheckingNow,
                        onRefreshPrices = {
                            notificationsViewModel.checkPricesNow { summary ->
                                onSyncMessage(summary)
                            }
                        },
                        onSearchQueryChange = favoritesViewModel::updateSearchQuery,
                        onSelectFilter = favoritesViewModel::selectFilter,
                        onSelectSortOrder = favoritesViewModel::selectSortOrder,
                        onAddClick = onOpenAddFavoriteDialog,
                        onTogglePin = favoritesViewModel::togglePinned,
                        onEdit = onOpenEditFavoriteDialog,
                        onOpenHistory = { game -> inspectedHistoryGameId = game.id },
                        onShare = onShareFavorite,
                        onOpenUrl = onOpenRecentUrl,
                        onDelete = { game ->
                            favoritesViewModel.removeFavorite(game)
                            onShowUndoRemoval(game)
                        }
                    )
                }

                HomeRadarSection.PRICE_ALERTS -> {
                    priceAlertsRadarItems(
                        notificationsState = notificationsState,
                        onCheckNow = {
                            notificationsViewModel.checkPricesNow { summary ->
                                onSyncMessage(summary)
                            }
                        },
                        onSelectFilter = notificationsViewModel::selectFilter,
                        onMarkAsRead = notificationsViewModel::markAsRead,
                        onMarkAllRead = notificationsViewModel::markAllAsRead,
                        onClearHistory = notificationsViewModel::clearHistory,
                        onOpenGameUrl = onOpenRecentUrl
                    )
                }
                    }
                }
            }
        }
    }

    val inspectedGame = remember(inspectedHistoryGameId, favoritesState.allFavorites) {
        inspectedHistoryGameId?.let { id ->
            favoritesState.allFavorites.firstOrNull { it.id == id }
        }
    }
    if (inspectedGame != null) {
        PriceHistoryBottomSheet(
            game = inspectedGame,
            points = favoritesState.priceHistoryByGameId[inspectedGame.id].orEmpty(),
            fallbackCurrency = favoritesState.activeCurrency,
            onOpenInEShop = onOpenRecentUrl,
            onDismiss = { inspectedHistoryGameId = null }
        )
    }
}

@Composable
private fun HomeRadarSegmentBar(
    activeSection: HomeRadarSection,
    watchlistCount: Int,
    unreadAlertsCount: Int,
    onSelect: (HomeRadarSection) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shadowElevation = 2.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(5.dp),
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            HomeSegmentPill(
                icon = Icons.Rounded.Explore,
                label = stringResource(R.string.home_tab_discover),
                badge = null,
                selected = activeSection == HomeRadarSection.DISCOVER,
                onClick = { onSelect(HomeRadarSection.DISCOVER) },
                testTag = "home_segment_discover",
                modifier = Modifier.weight(1f)
            )
            HomeSegmentPill(
                icon = Icons.Rounded.Bookmark,
                label = stringResource(R.string.home_tab_watchlist),
                badge = if (watchlistCount > 0) "$watchlistCount" else null,
                selected = activeSection == HomeRadarSection.WATCHLIST,
                onClick = { onSelect(HomeRadarSection.WATCHLIST) },
                testTag = "home_segment_watchlist",
                modifier = Modifier.weight(1f)
            )
            HomeSegmentPill(
                icon = Icons.Rounded.NotificationsActive,
                label = stringResource(R.string.home_tab_alerts),
                badge = if (unreadAlertsCount > 0) "$unreadAlertsCount" else null,
                highlightBadge = unreadAlertsCount > 0,
                selected = activeSection == HomeRadarSection.PRICE_ALERTS,
                onClick = { onSelect(HomeRadarSection.PRICE_ALERTS) },
                testTag = "home_segment_alerts",
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun HomeSegmentPill(
    icon: ImageVector,
    label: String,
    badge: String?,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier,
    highlightBadge: Boolean = false
) {
    val fg by animateColorAsState(
        targetValue = if (selected) {
            Color.White
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        animationSpec = AppMotionSpecs.standardTween(200),
        label = "segmentFg"
    )
    val selectedAlpha by animateFloatAsState(
        targetValue = if (selected) 1f else 0f,
        animationSpec = AppMotionSpecs.standardTween(220),
        label = "segmentBgAlpha"
    )
    val interactionSource = remember { MutableInteractionSource() }
    val pillShape = RoundedCornerShape(15.dp)
    val selectedBrush = Brush.horizontalGradient(
        colors = listOf(MaterialTheme.colorScheme.primary, NeonMagenta)
    )

    Surface(
        shape = pillShape,
        color = Color.Transparent,
        shadowElevation = if (selected) 4.dp else 0.dp,
        modifier = modifier
            .pressScaleEffect(interactionSource, pressedScale = 0.96f)
            .clip(pillShape)
            .clickable(
                interactionSource = interactionSource,
                indication = androidx.compose.material3.ripple(),
                onClick = onClick
            )
            .testTag(testTag)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .graphicsLayer { alpha = selectedAlpha }
                    .background(selectedBrush, pillShape)
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = fg,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = fg,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (badge != null) {
                    Spacer(modifier = Modifier.width(4.dp))
                    Surface(
                        shape = CircleShape,
                        color = when {
                            selected -> Color.White.copy(alpha = 0.24f)
                            highlightBadge -> MaterialTheme.colorScheme.secondary
                            else -> MaterialTheme.colorScheme.surfaceContainerHighest
                        }
                    ) {
                        Text(
                            text = badge,
                            style = MaterialTheme.typography.labelSmall,
                            color = when {
                                selected -> Color.White
                                highlightBadge -> MaterialTheme.colorScheme.onSecondary
                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeCommandHeader(
    offlineCachedCount: Int
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadarAppLogo(sizeDp = 46)
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = stringResource(R.string.app_name),
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.secondary)
                )
            }
            Text(
                text = stringResource(R.string.app_tagline),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        AnimatedVisibility(
            visible = offlineCachedCount > 0,
            enter = scaleIn(
                initialScale = 0.85f,
                animationSpec = AppMotionSpecs.standardTween(AppMotionSpecs.FAST_MS)
            ) + fadeIn(AppMotionSpecs.standardTween(AppMotionSpecs.FAST_MS)),
            exit = scaleOut(
                targetScale = 0.85f,
                animationSpec = AppMotionSpecs.standardTween(AppMotionSpecs.FAST_MS)
            ) + fadeOut(AppMotionSpecs.standardTween(AppMotionSpecs.FAST_MS))
        ) {
            StatusPill(
                label = stringResource(R.string.home_offline_ready_count, offlineCachedCount),
                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                leadingIcon = Icons.Rounded.CloudDone,
                modifier = Modifier.testTag("home_offline_ready_pill")
            )
        }
    }
}

@Composable
private fun NeoConsoleHeroCard(
    currency: SupportedCurrency,
    onOpenEShop: () -> Unit,
    onOpenDeals: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .pressScaleEffect(interactionSource, pressedScale = 0.98f)
            .clip(RoundedCornerShape(28.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = androidx.compose.material3.ripple(),
                onClick = onOpenEShop
            )
            .testTag("home_hero_card"),
        shape = RoundedCornerShape(28.dp),
        border = BorderStroke(
            width = 1.5.dp,
            brush = Brush.linearGradient(
                colors = listOf(
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.7f),
                    ElectricViolet.copy(alpha = 0.55f),
                    MaterialTheme.colorScheme.secondary.copy(alpha = 0.65f)
                )
            )
        ),
        shadowElevation = 8.dp,
        color = Color(0xFF0A0C14)
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Image(
                painter = painterResource(id = R.drawable.img_console_backdrop_1795751533083),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize()
            )
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                Color(0xF50A0C14),
                                Color(0xD6121528),
                                Color(0x5A0A0C14)
                            )
                        )
                    )
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(22.dp)
            ) {
                StatusPill(
                    label = "CANLI • eshop-prices.com • ${currency.code}",
                    containerColor = Color(0xFF0A322C),
                    contentColor = Color(0xFF00F5D4),
                    leadingIcon = Icons.Rounded.Radar
                )

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = stringResource(R.string.home_hero_title),
                    style = MaterialTheme.typography.headlineMedium,
                    color = Color(0xFFF7F9FF)
                )

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = stringResource(R.string.home_hero_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color(0xFFC2CCE2)
                )

                Spacer(modifier = Modifier.height(20.dp))

                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val primaryCtaShape = RoundedCornerShape(16.dp)
                    Button(
                        onClick = onOpenEShop,
                        shape = primaryCtaShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color.Transparent,
                            contentColor = Color.White
                        ),
                        contentPadding = PaddingValues(0.dp),
                        modifier = Modifier
                            .clip(primaryCtaShape)
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(Color(0xFFFF3366), NeonMagenta)
                                ),
                                primaryCtaShape
                            )
                            .testTag("home_open_eshop_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = stringResource(R.string.home_open_eshop_cta),
                                style = MaterialTheme.typography.labelLarge
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    OutlinedButton(
                        onClick = onOpenDeals,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.2.dp, Color(0xFF00F5D4).copy(alpha = 0.7f)),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = Color(0xFF00F5D4),
                            containerColor = Color(0x780A0C14)
                        ),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.LocalOffer,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.home_section_on_sale),
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FeaturedBentoDealTile(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    Surface(
        modifier = modifier
            .pressScaleEffect(interactionSource)
            .clip(RoundedCornerShape(24.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = androidx.compose.material3.ripple(),
                onClick = onClick
            ),
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(
            1.5.dp,
            Brush.verticalGradient(
                colors = listOf(
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.72f),
                    ElectricViolet.copy(alpha = 0.45f)
                )
            )
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.26f),
                            ElectricViolet.copy(alpha = 0.16f),
                            MaterialTheme.colorScheme.surfaceContainer
                        )
                    )
                )
                .padding(18.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(RoundedCornerShape(15.dp))
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(MaterialTheme.colorScheme.primary, NeonMagenta)
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.LocalOffer,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)
                    ) {
                        Text(
                            text = stringResource(R.string.home_bento_deals_tag),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = stringResource(R.string.home_section_on_sale),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = stringResource(R.string.home_bento_deals_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun CompactBentoSectionTile(
    icon: ImageVector,
    accentColor: Color,
    containerAccent: Color,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    Surface(
        modifier = modifier
            .pressScaleEffect(interactionSource)
            .clip(RoundedCornerShape(20.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = androidx.compose.material3.ripple(),
                onClick = onClick
            ),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.35f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(
                            accentColor.copy(alpha = 0.12f),
                            Color.Transparent
                        )
                    )
                )
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = RoundedCornerShape(13.dp),
                color = containerAccent,
                modifier = Modifier.size(42.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(21.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun PersonalRadarCard(
    icon: ImageVector,
    accentColor: Color,
    containerAccent: Color,
    title: String,
    subtitle: String,
    badge: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    Surface(
        modifier = modifier
            .pressScaleEffect(interactionSource)
            .clip(RoundedCornerShape(22.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = androidx.compose.material3.ripple(),
                onClick = onClick
            ),
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.38f))
    ) {
        Column(
            modifier = Modifier
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            accentColor.copy(alpha = 0.14f),
                            Color.Transparent
                        )
                    )
                )
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(13.dp),
                    color = containerAccent,
                    modifier = Modifier.size(42.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = accentColor,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                }
                if (badge != null) {
                    StatusPill(
                        label = badge,
                        containerColor = containerAccent,
                        contentColor = accentColor
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun PinnedFavoritePreviewCard(
    game: FavoriteGame,
    currency: SupportedCurrency,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    Surface(
        modifier = modifier
            .width(220.dp)
            .pressScaleEffect(interactionSource)
            .clip(RoundedCornerShape(20.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = androidx.compose.material3.ripple(),
                onClick = onClick
            )
            .testTag("home_pinned_card"),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(
            1.2.dp,
            Brush.linearGradient(
                colors = listOf(
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.55f),
                    MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f)
                )
            )
        )
    ) {
        Column(
            modifier = Modifier
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.10f),
                            Color.Transparent
                        )
                    )
                )
                .padding(15.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.PushPin,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = stringResource(game.category.labelRes()),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = game.title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (game.lastKnownPrice != null) {
                StatusPill(
                    label = stringResource(
                        R.string.favorites_live_price_chip,
                        FavoritesRepository.formatTargetPrice(game.lastKnownPrice),
                        game.lastCheckedCurrency ?: currency.code
                    ),
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                )
            } else {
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
            }
        }
    }
}

@Composable
private fun RecentlyViewedRow(
    item: RecentlyViewedItem,
    isOfflineReady: Boolean,
    onOpen: () -> Unit,
    onSaveFavorite: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .pressScaleEffect(interactionSource, pressedScale = 0.98f)
            .clip(RoundedCornerShape(20.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = androidx.compose.material3.ripple(),
                onClick = onOpen
            )
            .testTag("recently_viewed_item"),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(
            1.dp,
            if (isOfflineReady) {
                MaterialTheme.colorScheme.secondary.copy(alpha = 0.42f)
            } else {
                MaterialTheme.colorScheme.outlineVariant
            }
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 8.dp, top = 11.dp, bottom = 11.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = RoundedCornerShape(13.dp),
                color = if (isOfflineReady) {
                    MaterialTheme.colorScheme.secondaryContainer
                } else {
                    MaterialTheme.colorScheme.surfaceContainerHigh
                },
                modifier = Modifier.size(42.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (isOfflineReady) Icons.Rounded.CloudDone else Icons.Rounded.History,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (isOfflineReady) {
                        StatusPill(
                            label = stringResource(R.string.offline_ready_badge),
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                            leadingIcon = Icons.Rounded.CloudDone
                        )
                    } else {
                        Text(
                            text = stringResource(R.string.home_recent_subtitle_live),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                modifier = Modifier.size(40.dp)
            ) {
                IconButton(onClick = onSaveFavorite) {
                    Icon(
                        imageVector = Icons.Rounded.BookmarkAdd,
                        contentDescription = stringResource(R.string.favorites_add),
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}
