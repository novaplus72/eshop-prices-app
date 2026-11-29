package com.example.navigation

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.R
import com.example.data.AppContainer
import com.example.data.FavoritesRepository
import com.example.domain.EShopSection
import com.example.domain.FavoriteCategory
import com.example.domain.FavoriteGame
import com.example.domain.SupportedCurrency
import com.example.notifications.NotificationsViewModel
import com.example.settings.SettingsViewModel
import com.example.ui.components.AddFavoriteDialog
import com.example.ui.components.AppMotionSpecs
import com.example.ui.components.CurrencyPickerBottomSheet
import com.example.ui.components.pressScaleEffect
import com.example.ui.screens.AboutScreen
import com.example.ui.screens.FavoritesViewModel
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.HomeViewModel
import com.example.ui.screens.PrivacyScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.EShopRadarTheme
import com.example.ui.theme.NeonMagenta
import com.example.webview.EShopWebViewController
import com.example.webview.EShopWebViewHost
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private data class PendingFavoriteEditor(
    val title: String,
    val url: String,
    val existing: FavoriteGame? = null
)

@Composable
fun EShopRadarApp(
    appContainer: AppContainer,
    webViewController: EShopWebViewController,
    externalLinkEvents: kotlinx.coroutines.flow.SharedFlow<Boolean>,
    navController: NavHostController = rememberNavController()
) {
    val settingsViewModel: SettingsViewModel = viewModel(
        factory = SettingsViewModel.Factory(
            userPreferencesRepository = appContainer.userPreferencesRepository,
            priceCheckScheduler = appContainer.priceCheckScheduler,
            recentlyViewedRepository = appContainer.recentlyViewedRepository,
            favoritesRepository = appContainer.favoritesRepository
        )
    )
    val homeViewModel: HomeViewModel = viewModel(
        factory = HomeViewModel.Factory(
            favoritesRepository = appContainer.favoritesRepository,
            recentlyViewedRepository = appContainer.recentlyViewedRepository,
            userPreferencesRepository = appContainer.userPreferencesRepository
        )
    )
    val favoritesViewModel: FavoritesViewModel = viewModel(
        factory = FavoritesViewModel.Factory(
            favoritesRepository = appContainer.favoritesRepository,
            priceHistoryRepository = appContainer.priceHistoryRepository,
            userPreferencesRepository = appContainer.userPreferencesRepository,
            priceCheckScheduler = appContainer.priceCheckScheduler
        )
    )
    val notificationsViewModel: NotificationsViewModel = viewModel(
        factory = NotificationsViewModel.Factory(
            notificationsRepository = appContainer.notificationsRepository,
            favoritesRepository = appContainer.favoritesRepository,
            userPreferencesRepository = appContainer.userPreferencesRepository,
            priceMonitorEngine = appContainer.priceMonitorEngine,
            priceCheckScheduler = appContainer.priceCheckScheduler
        )
    )

    val preferences by settingsViewModel.preferences.collectAsStateWithLifecycle()
    val favoritesState by favoritesViewModel.uiState.collectAsStateWithLifecycle()
    val notificationsState by notificationsViewModel.uiState.collectAsStateWithLifecycle()
    val cachedOfflineSlugs by webViewController.cachedSlugsFlow.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    val context = LocalContext.current

    // Keep battery-friendly WorkManager schedule cleanly synchronized with trackable favorites & settings
    val hasTrackableFavorites = remember(favoritesState.allFavorites) {
        favoritesState.allFavorites.any { it.isTrackable }
    }
    LaunchedEffect(
        preferences.priceAlertsEnabled,
        preferences.syncInterval,
        preferences.wifiOnlySync,
        preferences.batterySaverSmartDefer,
        hasTrackableFavorites
    ) {
        appContainer.priceCheckScheduler.syncSchedule(
            preferences = preferences,
            hasTrackableFavorites = hasTrackableFavorites
        )
    }

    var pendingEditor by remember { mutableStateOf<PendingFavoriteEditor?>(null) }
    var showQuickCurrencySheet by rememberSaveable { mutableStateOf(false) }

    fun showMessage(message: String) {
        coroutineScope.launch {
            snackbarHostState.showSnackbar(message, duration = SnackbarDuration.Short)
        }
    }

    fun showUndoRemovalSnackbar(removedGame: FavoriteGame) {
        coroutineScope.launch {
            val result = snackbarHostState.showSnackbar(
                message = context.getString(
                    R.string.favorites_removed_snackbar,
                    removedGame.title
                ),
                actionLabel = context.getString(R.string.favorites_undo),
                duration = SnackbarDuration.Short
            )
            if (result == SnackbarResult.ActionPerformed) {
                favoritesViewModel.restoreFavorite(removedGame)
            }
        }
    }

    fun sharePlainText(text: String) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
        }
        val chooser = Intent.createChooser(
            intent,
            context.getString(R.string.share_chooser_title)
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(chooser) }
    }

    fun copyToClipboard(url: String) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        clipboard?.setPrimaryClip(ClipData.newPlainText("eShop-Prices", url))
        showMessage(context.getString(R.string.webview_link_copied))
    }

    fun shareFavoriteItem(game: FavoriteGame, currency: SupportedCurrency) {
        val parts = buildList {
            add(game.title)
            game.lastKnownPrice?.let { live ->
                val cur = game.lastCheckedCurrency ?: currency.code
                add("Güncel Fiyat: ${FavoritesRepository.formatTargetPrice(live)} $cur")
            }
            game.targetPrice?.let { price ->
                add("Hedef Bütçe: ${FavoritesRepository.formatTargetPrice(price)} ${currency.code}")
            }
            if (!game.url.isNullOrBlank()) add(game.url)
            if (!game.notes.isNullOrBlank()) add("Not: ${game.notes}")
        }
        sharePlainText(parts.joinToString("\n"))
    }

    LaunchedEffect(externalLinkEvents) {
        externalLinkEvents.collect { isBlocked ->
            val msg = context.getString(
                if (isBlocked) R.string.webview_external_link_blocked
                else R.string.webview_external_link_opened
            )
            snackbarHostState.showSnackbar(msg, duration = SnackbarDuration.Short)
        }
    }

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination
    val isEShopActive = currentDestination?.hasRoute<EShopRoute>() == true
    val isTopLevelScreen = currentDestination?.let { dest ->
        TopLevelDestination.entries.any { dest.hasRoute(it.route::class) }
    } ?: true

    var hasMountedEShopWebView by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(preferences.adTrackerBlockerEnabled) {
        webViewController.setAdTrackerBlockerEnabled(preferences.adTrackerBlockerEnabled)
    }

    LaunchedEffect(isEShopActive) {
        if (isEShopActive) {
            hasMountedEShopWebView = true
        }
    }

    // Background pre-warming & silent preloading: wait briefly so Home paints smoothly first,
    // then warm up Chromium and preload eShop-Prices in the background when hardware GPU supports it.
    LaunchedEffect(preferences.webviewPreloadEnabled) {
        if (preferences.webviewPreloadEnabled && !hasMountedEShopWebView) {
            delay(900L)
            if (!hasMountedEShopWebView) {
                val preloaded = webViewController.preloadInBackground(preferences.currency)
                if (preloaded) {
                    hasMountedEShopWebView = true
                }
            }
        }
    }

    fun navigateToTab(route: Any) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    fun openUrlInEShopTab(url: String) {
        hasMountedEShopWebView = true
        webViewController.openUrl(url, preferences.currency)
        navigateToTab(EShopRoute)
    }

    fun openSectionInEShopTab(section: EShopSection) {
        hasMountedEShopWebView = true
        webViewController.openSection(section, preferences.currency)
        navigateToTab(EShopRoute)
    }

    fun searchInEShopTab(query: String) {
        hasMountedEShopWebView = true
        webViewController.searchEShop(query, preferences.currency)
        navigateToTab(EShopRoute)
    }

    EShopRadarTheme(themeMode = preferences.themeMode) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useNavigationRail = maxWidth >= 600.dp

            Scaffold(
                modifier = Modifier.fillMaxSize(),
                containerColor = MaterialTheme.colorScheme.background,
                snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
                bottomBar = {
                    if (!useNavigationRail && isTopLevelScreen) {
                        EShopFloatingDockBar(
                            currentDestination = currentDestination,
                            unreadAlertsCount = notificationsState.unreadCount,
                            onSelect = ::navigateToTab
                        )
                    }
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (useNavigationRail && isTopLevelScreen) {
                        EShopNavigationRail(
                            currentDestination = currentDestination,
                            unreadAlertsCount = notificationsState.unreadCount,
                            onSelect = ::navigateToTab
                        )
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    ) {
                        // Keep the live WebView mounted once opened so switching tabs never reloads
                        // eShop-Prices or loses scroll position. Avoid wrapping AndroidView(WebView)
                        // in an offscreen graphicsLayer alpha buffer to prevent RenderNode issues.
                        if (hasMountedEShopWebView) {
                            EShopWebViewHost(
                                controller = webViewController,
                                selectedCurrency = preferences.currency,
                                savedFavorites = favoritesState.allFavorites,
                                isVisible = isEShopActive,
                                onOpenFavoriteEditor = { title, url, existing ->
                                    pendingEditor = PendingFavoriteEditor(
                                        title = existing?.title ?: title,
                                        url = existing?.url ?: url,
                                        existing = existing
                                    )
                                },
                                onCurrencyChipClick = { showQuickCurrencySheet = true },
                                onSearchRecorded = homeViewModel::recordSearch,
                                onSharePageClick = { pageTitle, pageUrl ->
                                    val shareBody = if (pageTitle.isNotBlank()) {
                                        "$pageTitle\n$pageUrl"
                                    } else {
                                        pageUrl
                                    }
                                    sharePlainText(shareBody)
                                },
                                onCopyLinkClick = ::copyToClipboard,
                                onCacheCleared = {
                                    showMessage(context.getString(R.string.webview_cache_cleared))
                                },
                                modifier = Modifier
                                    .fillMaxSize()
                                    .zIndex(if (isEShopActive) 2f else 0f)
                            )
                        }

                        NavHost(
                            navController = navController,
                            startDestination = HomeRoute,
                            enterTransition = {
                                fadeIn(AppMotionSpecs.standardTween(220)) +
                                    slideInVertically(AppMotionSpecs.standardTween(220)) { it / 28 }
                            },
                            exitTransition = {
                                fadeOut(AppMotionSpecs.standardTween(160))
                            },
                            popEnterTransition = {
                                fadeIn(AppMotionSpecs.standardTween(220)) +
                                    slideInVertically(AppMotionSpecs.standardTween(220)) { -it / 28 }
                            },
                            popExitTransition = {
                                fadeOut(AppMotionSpecs.standardTween(160))
                            },
                            modifier = Modifier
                                .fillMaxSize()
                                .zIndex(if (isEShopActive) 0f else 2f)
                        ) {
                            composable<HomeRoute> {
                                HomeScreen(
                                    homeViewModel = homeViewModel,
                                    favoritesViewModel = favoritesViewModel,
                                    notificationsViewModel = notificationsViewModel,
                                    onOpenEShop = { navigateToTab(EShopRoute) },
                                    onOpenEShopSection = ::openSectionInEShopTab,
                                    onSearchInEShop = ::searchInEShopTab,
                                    onOpenRecentUrl = ::openUrlInEShopTab,
                                    onOpenAddFavoriteDialog = {
                                        pendingEditor = PendingFavoriteEditor(title = "", url = "")
                                    },
                                    onOpenEditFavoriteDialog = { existing ->
                                        pendingEditor = PendingFavoriteEditor(
                                            title = existing.title,
                                            url = existing.url.orEmpty(),
                                            existing = existing
                                        )
                                    },
                                    onSaveRecentToFavorite = { title, url ->
                                        pendingEditor = PendingFavoriteEditor(title = title, url = url)
                                    },
                                    onShareFavorite = ::shareFavoriteItem,
                                    onShowUndoRemoval = ::showUndoRemovalSnackbar,
                                    onSyncMessage = ::showMessage,
                                    cachedOfflineSlugs = cachedOfflineSlugs
                                )
                            }

                            composable<EShopRoute> {
                                Box(modifier = Modifier.fillMaxSize())
                            }

                            composable<SettingsRoute> {
                                SettingsScreen(
                                    viewModel = settingsViewModel,
                                    blockedTrackerCountFlow = webViewController.blockedRequestsCountFlow,
                                    cachedOfflinePagesFlow = webViewController.cachedPagesFlow,
                                    offlineCacheSizeBytesFlow = webViewController.offlineCacheSizeBytesFlow,
                                    onOpenAbout = { navController.navigate(AboutRoute) },
                                    onOpenPrivacy = { navController.navigate(PrivacyRoute) },
                                    onClearWebViewCache = {
                                        webViewController.clearCache()
                                        showMessage(context.getString(R.string.webview_cache_cleared))
                                    },
                                    onRecentHistoryCleared = {
                                        showMessage(context.getString(R.string.settings_recent_cleared))
                                    },
                                    onExportFavorites = { text ->
                                        if (text.isNullOrBlank()) {
                                            showMessage(context.getString(R.string.settings_export_empty))
                                        } else {
                                            sharePlainText(text)
                                        }
                                    },
                                    onStatusMessage = ::showMessage
                                )
                            }

                            composable<AboutRoute> {
                                AboutScreen(onBack = { navController.popBackStack() })
                            }

                            composable<PrivacyRoute> {
                                PrivacyScreen(onBack = { navController.popBackStack() })
                            }
                        }
                    }
                }
            }
        }

        pendingEditor?.let { request ->
            val existing = request.existing
            AddFavoriteDialog(
                isEditMode = existing != null,
                initialTitle = request.title,
                initialUrl = request.url,
                initialNotes = existing?.notes.orEmpty(),
                initialTargetPrice = existing?.targetPrice,
                initialCategory = existing?.category ?: FavoriteCategory.WISHLIST,
                currency = preferences.currency,
                onDismiss = { pendingEditor = null },
                onDelete = if (existing != null) {
                    {
                        favoritesViewModel.removeFavorite(existing)
                        pendingEditor = null
                        showUndoRemovalSnackbar(existing)
                    }
                } else null,
                onConfirm = { title, url, notes, targetPrice, category ->
                    if (existing != null) {
                        favoritesViewModel.updateFavorite(
                            existing = existing,
                            title = title,
                            url = url,
                            notes = notes,
                            targetPrice = targetPrice,
                            category = category
                        )
                        showMessage(context.getString(R.string.favorites_updated_snackbar, title))
                    } else {
                        favoritesViewModel.addFavorite(
                            title = title,
                            url = url,
                            notes = notes,
                            targetPrice = targetPrice,
                            category = category
                        )
                        showMessage(context.getString(R.string.favorites_added_snackbar, title))
                    }
                    pendingEditor = null
                }
            )
        }

        if (showQuickCurrencySheet) {
            CurrencyPickerBottomSheet(
                selectedCurrency = preferences.currency,
                onSelectCurrency = settingsViewModel::setCurrency,
                onDismiss = { showQuickCurrencySheet = false }
            )
        }
    }
}

/**
 * Clean, spacious 3-tab neo-console floating pill dock respecting system navigation bar insets.
 */
@Composable
private fun EShopFloatingDockBar(
    currentDestination: androidx.navigation.NavDestination?,
    unreadAlertsCount: Int,
    onSelect: (Any) -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.background
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 18.dp, vertical = 10.dp),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                shape = RoundedCornerShape(28.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(
                    width = 1.2.dp,
                    brush = Brush.horizontalGradient(
                        colors = listOf(
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.42f),
                            MaterialTheme.colorScheme.outlineVariant,
                            MaterialTheme.colorScheme.secondary.copy(alpha = 0.42f)
                        )
                    )
                ),
                shadowElevation = 10.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val activePillBrush = Brush.horizontalGradient(
                        colors = listOf(MaterialTheme.colorScheme.primary, NeonMagenta)
                    )
                    TopLevelDestination.entries.forEach { destination ->
                        val selected = currentDestination?.hasRoute(destination.route::class) == true
                        val showUnreadDot = destination == TopLevelDestination.HOME &&
                            unreadAlertsCount > 0
                        val label = stringResource(destination.labelRes)
                        val contentTint by animateColorAsState(
                            targetValue = if (selected) {
                                Color.White
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            animationSpec = AppMotionSpecs.standardTween(200),
                            label = "dockTint"
                        )
                        val activePillAlpha by animateFloatAsState(
                            targetValue = if (selected) 1f else 0f,
                            animationSpec = AppMotionSpecs.standardTween(220),
                            label = "dockPillAlpha"
                        )
                        val iconScale by animateFloatAsState(
                            targetValue = if (selected) 1.12f else 1f,
                            animationSpec = AppMotionSpecs.bouncySpring(),
                            label = "dockIconScale"
                        )
                        val interactionSource = remember { MutableInteractionSource() }
                        val pillShape = RoundedCornerShape(20.dp)

                        Surface(
                            shape = pillShape,
                            color = Color.Transparent,
                            shadowElevation = if (selected) 4.dp else 0.dp,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 52.dp)
                                .pressScaleEffect(interactionSource, pressedScale = 0.94f)
                                .clip(pillShape)
                                .clickable(
                                    interactionSource = interactionSource,
                                    indication = androidx.compose.material3.ripple(),
                                    onClick = { onSelect(destination.route) }
                                )
                                .testTag(destination.testTag)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Box(
                                    modifier = Modifier
                                        .matchParentSize()
                                        .graphicsLayer { alpha = activePillAlpha }
                                        .background(activePillBrush, pillShape)
                                )
                                Column(
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    Box(
                                        modifier = Modifier.graphicsLayer {
                                            scaleX = iconScale
                                            scaleY = iconScale
                                        }
                                    ) {
                                        Icon(
                                            imageVector = if (selected) destination.selectedIcon else destination.unselectedIcon,
                                            contentDescription = label,
                                            tint = contentTint,
                                            modifier = Modifier.size(22.dp)
                                        )
                                        if (showUnreadDot) {
                                            Box(
                                                modifier = Modifier
                                                    .align(Alignment.TopEnd)
                                                    .size(8.dp)
                                                    .clip(CircleShape)
                                                    .background(MaterialTheme.colorScheme.secondary)
                                            )
                                        }
                                    }
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = contentTint,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EShopNavigationRail(
    currentDestination: androidx.navigation.NavDestination?,
    unreadAlertsCount: Int,
    onSelect: (Any) -> Unit
) {
    NavigationRail(
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        TopLevelDestination.entries.forEach { destination ->
            val selected = currentDestination?.hasRoute(destination.route::class) == true
            val showUnreadDot = destination == TopLevelDestination.HOME &&
                unreadAlertsCount > 0
            val label = stringResource(destination.labelRes)
            NavigationRailItem(
                selected = selected,
                onClick = { onSelect(destination.route) },
                icon = {
                    Box {
                        Icon(
                            imageVector = if (selected) destination.selectedIcon else destination.unselectedIcon,
                            contentDescription = label
                        )
                        if (showUnreadDot) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.secondary)
                            )
                        }
                    }
                },
                label = { Text(label) },
                colors = NavigationRailItemDefaults.colors(
                    selectedIconColor = MaterialTheme.colorScheme.primary,
                    selectedTextColor = MaterialTheme.colorScheme.primary,
                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                ),
                modifier = Modifier.testTag(destination.testTag)
            )
        }
    }
}
