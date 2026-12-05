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
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.ui.graphics.toArgb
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
import com.example.data.GameCollectionRepository
import com.example.domain.CollectionGame
import com.example.domain.EShopSection
import com.example.domain.GameCollectionStatus
import com.example.domain.SupportedCurrency
import com.example.domain.ThemeMode
import com.example.domain.UrlSafetyValidator
import com.example.settings.SettingsViewModel
import com.example.ui.components.AppMotionSpecs
import com.example.ui.components.CollectionGameDialog
import com.example.ui.components.CurrencyPickerBottomSheet
import com.example.ui.components.pressScaleEffect
import com.example.ui.screens.AboutScreen
import com.example.ui.screens.CollectionScreen
import com.example.ui.screens.CollectionViewModel
import com.example.ui.screens.DiscoverScreen
import com.example.ui.screens.DiscoverViewModel
import com.example.ui.screens.PrivacyScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.EShopRadarTheme
import com.example.ui.theme.EShopRadarThemeTokens
import com.example.webview.EShopCustomTabLauncher
import com.example.webview.EShopWebViewController
import com.example.webview.EShopWebViewHost
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private data class PendingCollectionEditor(
    val title: String,
    val url: String,
    val existing: CollectionGame? = null,
    val prefilledPrice: Double? = null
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
            recentlyViewedRepository = appContainer.recentlyViewedRepository,
            gameCollectionRepository = appContainer.gameCollectionRepository
        )
    )
    val discoverViewModel: DiscoverViewModel = viewModel(
        factory = DiscoverViewModel.Factory(
            gameCollectionRepository = appContainer.gameCollectionRepository,
            recentlyViewedRepository = appContainer.recentlyViewedRepository,
            userPreferencesRepository = appContainer.userPreferencesRepository
        )
    )
    val collectionViewModel: CollectionViewModel = viewModel(
        factory = CollectionViewModel.Factory(
            gameCollectionRepository = appContainer.gameCollectionRepository,
            userPreferencesRepository = appContainer.userPreferencesRepository
        )
    )

    val preferences by settingsViewModel.preferences.collectAsStateWithLifecycle()
    val collectionState by collectionViewModel.uiState.collectAsStateWithLifecycle()
    val cachedOfflineSlugs by webViewController.cachedSlugsFlow.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    val context = LocalContext.current

    var pendingEditor by remember { mutableStateOf<PendingCollectionEditor?>(null) }
    var showQuickCurrencySheet by rememberSaveable { mutableStateOf(false) }

    fun showMessage(message: String) {
        coroutineScope.launch {
            snackbarHostState.showSnackbar(message, duration = SnackbarDuration.Short)
        }
    }

    fun showUndoRemovalSnackbar(removedGame: CollectionGame) {
        coroutineScope.launch {
            val result = snackbarHostState.showSnackbar(
                message = context.getString(
                    R.string.collection_removed_snackbar,
                    removedGame.title
                ),
                actionLabel = context.getString(R.string.collection_undo),
                duration = SnackbarDuration.Short
            )
            if (result == SnackbarResult.ActionPerformed) {
                collectionViewModel.restoreGame(removedGame)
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

    fun shareCollectionGame(game: CollectionGame, currency: SupportedCurrency) {
        val cur = game.currencyCode.ifBlank { currency.code }
        val statusLabel = when (game.status) {
            GameCollectionStatus.TO_BUY -> context.getString(R.string.collection_status_to_buy)
            GameCollectionStatus.WAITING_DEAL -> context.getString(R.string.collection_status_waiting_deal)
            GameCollectionStatus.PLAYING -> context.getString(R.string.collection_status_playing)
            GameCollectionStatus.COMPLETED -> context.getString(R.string.collection_status_completed)
        }
        val parts = buildList {
            add("${game.title} ($statusLabel)")
            game.notedPrice?.let { price ->
                add("Not Edilen Fiyat: ${GameCollectionRepository.formatAmount(price)} $cur")
            }
            game.targetBudget?.let { budget ->
                add("Hedef Bütçe: ${GameCollectionRepository.formatAmount(budget)} $cur")
            }
            game.storeRegion?.takeIf { it.isNotBlank() }?.let { region ->
                add("Mağaza Bölgesi: $region")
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

    // Background pre-warming & silent preloading: wait briefly so Discover paints smoothly first,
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

    EShopRadarTheme(
        themeMode = preferences.themeMode,
        colorPalette = preferences.colorPalette
    ) {
        val isDarkTheme = when (preferences.themeMode) {
            ThemeMode.DARK -> true
            ThemeMode.LIGHT -> false
            ThemeMode.SYSTEM -> isSystemInDarkTheme()
        }
        val customTabToolbarArgb = MaterialTheme.colorScheme.surfaceContainerLowest.toArgb()

        fun openUrlInEShopTab(url: String) {
            if (preferences.preferCustomTabsForEShop &&
                EShopCustomTabLauncher.launch(context, url, customTabToolbarArgb, isDarkTheme)
            ) {
                return
            }
            hasMountedEShopWebView = true
            webViewController.openUrl(url, preferences.currency)
            navigateToTab(EShopRoute)
        }

        fun openSectionInEShopTab(section: EShopSection) {
            if (preferences.preferCustomTabsForEShop &&
                EShopCustomTabLauncher.launch(
                    context,
                    section.buildUrl(preferences.currency),
                    customTabToolbarArgb,
                    isDarkTheme
                )
            ) {
                return
            }
            hasMountedEShopWebView = true
            webViewController.openSection(section, preferences.currency)
            navigateToTab(EShopRoute)
        }

        fun searchInEShopTab(query: String) {
            if (preferences.preferCustomTabsForEShop &&
                EShopCustomTabLauncher.launch(
                    context,
                    UrlSafetyValidator.buildEShopSearchUrl(query, preferences.currency),
                    customTabToolbarArgb,
                    isDarkTheme
                )
            ) {
                return
            }
            hasMountedEShopWebView = true
            webViewController.searchEShop(query, preferences.currency)
            navigateToTab(EShopRoute)
        }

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
                            onSelect = ::navigateToTab
                        )
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    ) {
                        // Keep the live WebView mounted once opened so switching tabs never reloads
                        // eShop-Prices or loses scroll position.
                        if (hasMountedEShopWebView) {
                            EShopWebViewHost(
                                controller = webViewController,
                                selectedCurrency = preferences.currency,
                                monthlyGameBudget = preferences.monthlyGameBudget,
                                savedCollection = collectionState.allGames,
                                isDarkTheme = isDarkTheme,
                                isVisible = isEShopActive,
                                onOpenCollectionEditor = { title, url, existing, prefilledPrice ->
                                    pendingEditor = PendingCollectionEditor(
                                        title = existing?.title ?: title,
                                        url = existing?.url ?: url,
                                        existing = existing,
                                        prefilledPrice = prefilledPrice
                                    )
                                },
                                onQuickAddToCollection = { title, url ->
                                    collectionViewModel.addGame(
                                        title = title,
                                        url = UrlSafetyValidator.normalizeOptionalUrl(url),
                                        status = GameCollectionStatus.TO_BUY,
                                        notedPrice = null,
                                        targetBudget = null,
                                        storeRegion = null,
                                        rating = null,
                                        notes = null
                                    )
                                    showMessage(context.getString(R.string.collection_added_snackbar, title))
                                },
                                onCycleGameStatus = { game ->
                                    val statuses = GameCollectionStatus.entries
                                    val nextStatus = statuses[(statuses.indexOf(game.status) + 1) % statuses.size]
                                    collectionViewModel.updateStatus(game, nextStatus)
                                    val statusLabel = when (nextStatus) {
                                        GameCollectionStatus.TO_BUY -> context.getString(R.string.collection_status_to_buy)
                                        GameCollectionStatus.WAITING_DEAL -> context.getString(R.string.collection_status_waiting_deal)
                                        GameCollectionStatus.PLAYING -> context.getString(R.string.collection_status_playing)
                                        GameCollectionStatus.COMPLETED -> context.getString(R.string.collection_status_completed)
                                    }
                                    showMessage(
                                        context.getString(
                                            R.string.collection_status_updated_snackbar,
                                            game.title,
                                            statusLabel
                                        )
                                    )
                                },
                                onCurrencyChipClick = { showQuickCurrencySheet = true },
                                onSelectCurrency = settingsViewModel::setCurrency,
                                onSearchRecorded = discoverViewModel::recordSearch,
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
                            startDestination = DiscoverRoute,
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
                            composable<DiscoverRoute> {
                                DiscoverScreen(
                                    viewModel = discoverViewModel,
                                    onOpenEShop = { navigateToTab(EShopRoute) },
                                    onOpenEShopSection = ::openSectionInEShopTab,
                                    onSearchInEShop = ::searchInEShopTab,
                                    onOpenRecentUrl = ::openUrlInEShopTab,
                                    onOpenCollection = { navigateToTab(CollectionRoute) },
                                    onSaveRecentToCollection = { title, url ->
                                        val existing = collectionState.allGames.firstOrNull {
                                            it.url == url
                                        }
                                        pendingEditor = PendingCollectionEditor(
                                            title = existing?.title ?: title,
                                            url = existing?.url ?: url,
                                            existing = existing
                                        )
                                    },
                                    cachedOfflineSlugs = cachedOfflineSlugs
                                )
                            }

                            composable<EShopRoute> {
                                Box(modifier = Modifier.fillMaxSize())
                            }

                            composable<CollectionRoute> {
                                CollectionScreen(
                                    viewModel = collectionViewModel,
                                    cachedOfflineSlugs = cachedOfflineSlugs,
                                    onOpenAddDialog = {
                                        pendingEditor = PendingCollectionEditor(title = "", url = "")
                                    },
                                    onOpenEditDialog = { existing ->
                                        pendingEditor = PendingCollectionEditor(
                                            title = existing.title,
                                            url = existing.url.orEmpty(),
                                            existing = existing
                                        )
                                    },
                                    onOpenUrlInEShop = ::openUrlInEShopTab,
                                    onShareGame = ::shareCollectionGame,
                                    onExportCollection = ::sharePlainText,
                                    onShowUndoRemoval = ::showUndoRemovalSnackbar,
                                    onStatusMessage = ::showMessage
                                )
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
                                    onExportCollection = { text ->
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
            CollectionGameDialog(
                isEditMode = existing != null,
                initialTitle = request.title,
                initialUrl = request.url,
                initialStatus = existing?.status ?: GameCollectionStatus.TO_BUY,
                initialNotedPrice = request.prefilledPrice ?: existing?.notedPrice,
                initialTargetBudget = existing?.targetBudget,
                initialIsPriceTracked = existing?.isPriceTracked ?: false,
                currency = preferences.currency,
                onDismiss = { pendingEditor = null },
                onDelete = if (existing != null) {
                    {
                        collectionViewModel.removeGame(existing)
                        pendingEditor = null
                        showUndoRemovalSnackbar(existing)
                    }
                } else null,
                onConfirm = { title, url, status, notedPrice, targetBudget, isPriceTracked ->
                    if (existing != null) {
                        collectionViewModel.updateGame(
                            existing = existing,
                            title = title,
                            url = url,
                            status = status,
                            notedPrice = notedPrice,
                            targetBudget = targetBudget,
                            storeRegion = existing.storeRegion,
                            rating = existing.rating,
                            notes = existing.notes,
                            isPriceTracked = isPriceTracked
                        )
                        showMessage(context.getString(R.string.collection_updated_snackbar, title))
                    } else {
                        collectionViewModel.addGame(
                            title = title,
                            url = url,
                            status = status,
                            notedPrice = notedPrice,
                            targetBudget = targetBudget,
                            storeRegion = null,
                            rating = null,
                            notes = null,
                            isPriceTracked = isPriceTracked
                        )
                        showMessage(context.getString(R.string.collection_added_snackbar, title))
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
 * Clean, spacious 4-tab neo-console floating pill dock respecting system navigation bar insets.
 */
@Composable
private fun EShopFloatingDockBar(
    currentDestination: androidx.navigation.NavDestination?,
    onSelect: (Any) -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.background
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 14.dp, vertical = 10.dp),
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
                        .padding(horizontal = 6.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val activePillBrush = Brush.horizontalGradient(
                        colors = listOf(
                            MaterialTheme.colorScheme.primary,
                            EShopRadarThemeTokens.accents.primaryGradientEnd
                        )
                    )
                    TopLevelDestination.entries.forEach { destination ->
                        val selected = currentDestination?.hasRoute(destination.route::class) == true
                        val label = stringResource(destination.labelRes)
                        val contentTint by animateColorAsState(
                            targetValue = if (selected) {
                                MaterialTheme.colorScheme.onPrimary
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
                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp),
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
                                            modifier = Modifier.size(21.dp)
                                        )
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
    onSelect: (Any) -> Unit
) {
    NavigationRail(
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        TopLevelDestination.entries.forEach { destination ->
            val selected = currentDestination?.hasRoute(destination.route::class) == true
            val label = stringResource(destination.labelRes)
            NavigationRailItem(
                selected = selected,
                onClick = { onSelect(destination.route) },
                icon = {
                    Icon(
                        imageVector = if (selected) destination.selectedIcon else destination.unselectedIcon,
                        contentDescription = label
                    )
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
