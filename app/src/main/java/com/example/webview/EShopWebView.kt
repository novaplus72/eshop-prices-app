package com.example.webview

import android.view.View
import android.view.ViewGroup
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.FindInPage
import androidx.compose.material.icons.rounded.GppBad
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.LocalOffer
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.NewReleases
import androidx.compose.material.icons.rounded.OpenInBrowser
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.ViewList
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.GameCollectionRepository
import com.example.domain.CollectionGame
import com.example.domain.EShopPageContext
import com.example.domain.EShopSection
import com.example.domain.SupportedCurrency
import com.example.domain.WebViewErrorState
import com.example.ui.components.AppMotionSpecs
import com.example.ui.components.StatusPill
import com.example.ui.components.icon
import com.example.ui.components.labelRes
import com.example.ui.theme.EShopRadarThemeTokens
import java.text.DateFormat
import java.util.Date
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.StateFlow

private val ESHOP_SECTIONS = listOf(
    Triple(EShopSection.HOME, R.string.discover_section_home, Icons.Rounded.Home),
    Triple(EShopSection.ON_SALE, R.string.discover_section_on_sale, Icons.Rounded.LocalOffer),
    Triple(EShopSection.POPULAR, R.string.discover_section_popular, Icons.Rounded.TrendingUp),
    Triple(EShopSection.NEW_RELEASES, R.string.discover_section_new, Icons.Rounded.NewReleases),
    Triple(EShopSection.ALL_PRICES, R.string.discover_section_all_prices, Icons.Rounded.ViewList)
)

/**
 * Integrated eShop-Prices WebView screen:
 * - Synchronized top section tabs highlighting the active site page (pure URL context).
 * - Expandable native quick-search bar right inside the eShop header.
 * - Floating context-aware Game Companion HUD integrated with the Game Collection & Budget system.
 * - Isolated progress strip & tab-hidden WebView pause for high frame rates and lower battery draw.
 * - Preserves live site content untouched with zero scraping or JS injection.
 */
@Composable
fun EShopWebViewHost(
    controller: EShopWebViewController,
    selectedCurrency: SupportedCurrency,
    monthlyGameBudget: Double?,
    savedCollection: List<CollectionGame>,
    isDarkTheme: Boolean,
    isVisible: Boolean,
    onOpenCollectionEditor: (title: String, url: String, existing: CollectionGame?, prefilledPrice: Double?) -> Unit,
    onQuickAddToCollection: (title: String, url: String) -> Unit,
    onCycleGameStatus: (CollectionGame) -> Unit,
    onCurrencyChipClick: () -> Unit,
    onSelectCurrency: (SupportedCurrency) -> Unit,
    onSearchRecorded: (String) -> Unit,
    onSharePageClick: (title: String, url: String) -> Unit,
    onCopyLinkClick: (url: String) -> Unit,
    onCacheCleared: () -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by controller.uiState.collectAsStateWithLifecycle()
    val headerRevealRequest by controller.headerRevealRequestFlow.collectAsStateWithLifecycle()
    val blockedTrackerCount by controller.blockedRequestsCountFlow.collectAsStateWithLifecycle()
    val lifecycleOwner = LocalLifecycleOwner.current
    val backgroundColorArgb = MaterialTheme.colorScheme.background.toArgb()
    val toolbarColorArgb = MaterialTheme.colorScheme.surfaceContainerLowest.toArgb()

    var searchExpanded by rememberSaveable { mutableStateOf(false) }
    var findExpanded by rememberSaveable { mutableStateOf(false) }
    var findText by rememberSaveable { mutableStateOf("") }
    var showToolsSheet by rememberSaveable { mutableStateOf(false) }
    var showCalculatorSheet by rememberSaveable { mutableStateOf(false) }
    var measuredHeaderHeightPx by remember { mutableIntStateOf(0) }
    val headerCollapseOffsetPx = remember { mutableFloatStateOf(0f) }
    var webViewContainerRef by remember { mutableStateOf<EShopCollapsibleWebViewContainer?>(null) }

    LaunchedEffect(selectedCurrency) {
        controller.onCurrencyPreferenceChanged(selectedCurrency)
    }

    LaunchedEffect(isVisible) {
        controller.setTabActive(isVisible)
        if (!isVisible && findExpanded) {
            findExpanded = false
            findText = ""
            controller.clearFindInPage()
        }
    }

    LaunchedEffect(backgroundColorArgb, uiState.webViewGeneration) {
        controller.setWebViewBackgroundColor(backgroundColorArgb)
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> controller.onResume()
                Lifecycle.Event.ON_PAUSE -> controller.onPause()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            controller.setOnScrollChangedObserver(null)
        }
    }

    BackHandler(enabled = isVisible && (searchExpanded || findExpanded || uiState.canGoBack)) {
        when {
            findExpanded -> {
                findExpanded = false
                findText = ""
                controller.clearFindInPage()
            }
            searchExpanded -> {
                searchExpanded = false
            }
            else -> controller.goBack()
        }
    }

    // Match the currently viewed game page against Room collection via game slug or exact URL
    val matchingGame = remember(uiState.currentGameSlug, uiState.currentUrl, savedCollection) {
        val slug = uiState.currentGameSlug
        if (slug != null) {
            savedCollection.firstOrNull { it.gameSlug == slug || it.url == uiState.currentUrl }
        } else {
            null
        }
    }

    val plannedCollectionGames = remember(savedCollection) {
        savedCollection.filter { it.isPlannedPurchase }
    }

    val cleanCurrentTitle = remember(uiState.pageTitle) {
        uiState.pageTitle
            .replace(" - eShop-Prices", "", ignoreCase = true)
            .replace(" | eShop-Prices", "", ignoreCase = true)
            .trim()
            .ifBlank { "eShop-Prices" }
    }

    val showGameHud = isVisible &&
        !uiState.isSecurityVerification &&
        uiState.errorState == WebViewErrorState.None &&
        uiState.pageContext == EShopPageContext.GAME_DETAIL

    val lockHeaderVisible = searchExpanded ||
        findExpanded ||
        uiState.isSecurityVerification ||
        uiState.errorState != WebViewErrorState.None ||
        uiState.isViewingOfflineCache

    LaunchedEffect(lockHeaderVisible, webViewContainerRef) {
        val container = webViewContainerRef
        if (container != null) {
            container.setHeaderLockedVisible(lockHeaderVisible)
        } else if (lockHeaderVisible) {
            headerCollapseOffsetPx.floatValue = 0f
        }
    }

    LaunchedEffect(headerRevealRequest) {
        if (headerRevealRequest > 0) {
            webViewContainerRef?.revealHeaderAnimated()
        }
    }

    LaunchedEffect(measuredHeaderHeightPx, webViewContainerRef) {
        if (measuredHeaderHeightPx > 0) {
            webViewContainerRef?.updateHeaderHeight(measuredHeaderHeightPx)
        }
    }

    val isHeaderFullyHidden by remember {
        derivedStateOf {
            !lockHeaderVisible &&
                measuredHeaderHeightPx > 0 &&
                headerCollapseOffsetPx.floatValue >= measuredHeaderHeightPx - 4f
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Slim themed status bar strip stays anchored while the header glides smoothly for wide-screen mode
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surfaceContainerLowest)
                .statusBarsPadding()
        )

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .clipToBounds()
        ) {
            // Native finger-locked container keeps WebView at constant size (zero Chromium reflows)
            // and moves WebView.translationY 1:1 with the header in stationary touch coordinates,
            // making both slow crawls and fast flings completely smooth with zero oscillation.
            if (uiState.errorState !is WebViewErrorState.RendererCrashed) {
                androidx.compose.runtime.key(uiState.webViewGeneration) {
                    AndroidView(
                        factory = { ctx ->
                            val webView = controller.getOrCreateWebView(
                                initialCurrency = selectedCurrency,
                                loadInitialUrlNow = isVisible
                            ).also { view ->
                                view.setBackgroundColor(backgroundColorArgb)
                            }
                            EShopCollapsibleWebViewContainer(ctx).apply {
                                layoutParams = ViewGroup.LayoutParams(
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                    ViewGroup.LayoutParams.MATCH_PARENT
                                )
                                attachWebView(webView)
                                setOnCollapseOffsetChangedListener { offset ->
                                    headerCollapseOffsetPx.floatValue = offset
                                }
                                if (measuredHeaderHeightPx > 0) {
                                    updateHeaderHeight(measuredHeaderHeightPx)
                                }
                                setHeaderLockedVisible(lockHeaderVisible)
                                webViewContainerRef = this
                                controller.setOnScrollChangedObserver { scrollY, oldScrollY ->
                                    onWebViewScrollChanged(scrollY, oldScrollY)
                                }
                            }
                        },
                        update = { container ->
                            webViewContainerRef = container
                            val webView = controller.getOrCreateWebView(
                                initialCurrency = selectedCurrency,
                                loadInitialUrlNow = isVisible
                            )
                            container.attachWebView(webView)
                            val shouldShow = isVisible && uiState.errorState == WebViewErrorState.None
                            webView.visibility = if (shouldShow) View.VISIBLE else View.GONE
                            webView.isFocusable = shouldShow
                            webView.isFocusableInTouchMode = shouldShow
                            container.visibility = if (shouldShow) View.VISIBLE else View.GONE
                            if (measuredHeaderHeightPx > 0) {
                                container.updateHeaderHeight(measuredHeaderHeightPx)
                            }
                            container.setHeaderLockedVisible(lockHeaderVisible)
                        },
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("eshop_webview")
                    )
                }
            }

            // Auto-hiding collapsible top header + offline cache banner + isolated progress bar.
            // Reads headerCollapseOffsetPx only in placement & draw phases -> zero recompositions during drag!
            Column(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .onSizeChanged { size ->
                        if (size.height > 0 && size.height != measuredHeaderHeightPx) {
                            measuredHeaderHeightPx = size.height
                        }
                    }
                    .offset {
                        IntOffset(
                            x = 0,
                            y = -headerCollapseOffsetPx.floatValue.roundToInt()
                        )
                    }
                    .graphicsLayer {
                        val h = measuredHeaderHeightPx.toFloat()
                        val reveal = if (h > 0f) {
                            1f - (headerCollapseOffsetPx.floatValue / h).coerceIn(0f, 1f)
                        } else {
                            1f
                        }
                        alpha = (reveal * 1.15f).coerceIn(0f, 1f)
                    }
            ) {
                EShopIntegratedHeader(
                    uiState = uiState,
                    cleanTitle = cleanCurrentTitle,
                    selectedCurrency = selectedCurrency,
                    searchExpanded = searchExpanded,
                    findExpanded = findExpanded,
                    findText = findText,
                    onSearchExpandedChange = { expanded ->
                        if (expanded && findExpanded) {
                            findExpanded = false
                            findText = ""
                            controller.clearFindInPage()
                        }
                        searchExpanded = expanded
                        if (expanded) controller.showHeader()
                    },
                    onFindExpandedChange = { expanded ->
                        if (expanded) {
                            searchExpanded = false
                            controller.showHeader()
                        } else {
                            findText = ""
                            controller.clearFindInPage()
                        }
                        findExpanded = expanded
                    },
                    onFindQueryChange = { query ->
                        findText = query
                        controller.findInPage(query)
                    },
                    onFindNext = { forward -> controller.findNextMatch(forward) },
                    onBack = { controller.goBack() },
                    onForward = { controller.goForward() },
                    onReload = { controller.reload() },
                    onScrollToTop = { controller.scrollToTop() },
                    onSelectSection = { section -> controller.openSection(section, selectedCurrency) },
                    onSearchSubmit = { query ->
                        onSearchRecorded(query)
                        controller.searchEShop(query, selectedCurrency)
                    },
                    onCurrencyClick = onCurrencyChipClick,
                    onOpenTools = { showToolsSheet = true },
                    onOpenCalculator = { showCalculatorSheet = true },
                    onOpenInCustomTab = {
                        controller.openCurrentInCustomTab(toolbarColorArgb, isDarkTheme)
                    },
                    onSaveCurrentPage = {
                        onOpenCollectionEditor(cleanCurrentTitle, uiState.currentUrl, matchingGame, null)
                    },
                    onSharePage = { onSharePageClick(cleanCurrentTitle, uiState.currentUrl) },
                    onCopyLink = { onCopyLinkClick(uiState.currentUrl) },
                    onOpenExternal = { controller.openCurrentInExternalBrowser() },
                    onClearCache = {
                        controller.clearCache()
                        onCacheCleared()
                    }
                )

                AnimatedVisibility(
                    visible = uiState.isSecurityVerification && uiState.errorState == WebViewErrorState.None,
                    enter = fadeIn(AppMotionSpecs.standardTween(AppMotionSpecs.FAST_MS)),
                    exit = fadeOut(AppMotionSpecs.standardTween(AppMotionSpecs.FAST_MS))
                ) {
                    VerificationHelperBanner(
                        onOpenInCustomTab = {
                            controller.openCurrentInCustomTab(toolbarColorArgb, isDarkTheme)
                        }
                    )
                }

                AnimatedVisibility(
                    visible = uiState.isViewingOfflineCache && uiState.errorState == WebViewErrorState.None,
                    enter = fadeIn(AppMotionSpecs.standardTween(AppMotionSpecs.FAST_MS)),
                    exit = fadeOut(AppMotionSpecs.standardTween(AppMotionSpecs.FAST_MS))
                ) {
                    OfflineCacheBanner(
                        savedAt = uiState.offlineCachedAt,
                        onRefreshLive = { controller.reload() }
                    )
                }

                // Isolated progress bar: only this 3dp strip recomposes on WebView progress ticks
                WebViewLoadingProgressBar(
                    progressFlow = controller.progressFlow,
                    visible = uiState.isLoading && uiState.errorState == WebViewErrorState.None
                )
            }

            // Subtle wide-screen top reveal pill so users can tap or scroll up to restore the header immediately
            androidx.compose.animation.AnimatedVisibility(
                visible = isHeaderFullyHidden && isVisible && uiState.errorState == WebViewErrorState.None,
                enter = slideInVertically(
                    animationSpec = AppMotionSpecs.standardTween(AppMotionSpecs.FAST_MS),
                    initialOffsetY = { -it }
                ) + fadeIn(AppMotionSpecs.standardTween(AppMotionSpecs.FAST_MS)),
                exit = slideOutVertically(
                    animationSpec = AppMotionSpecs.standardTween(AppMotionSpecs.FAST_MS),
                    targetOffsetY = { -it }
                ) + fadeOut(AppMotionSpecs.standardTween(AppMotionSpecs.FAST_MS)),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 6.dp)
            ) {
                Surface(
                    onClick = { controller.showHeader() },
                    shape = RoundedCornerShape(999.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.92f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    shadowElevation = 6.dp,
                    modifier = Modifier.testTag("webview_reveal_header_pill")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.secondary)
                        )
                        Icon(
                            imageVector = Icons.Rounded.KeyboardArrowDown,
                            contentDescription = stringResource(R.string.webview_show_header_desc),
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            // Isolated scroll-to-top FAB: observes scroll threshold without recomposing the WebView
            WebViewScrollToTopOverlay(
                isScrolledDownFlow = controller.isScrolledDownFlow,
                visible = isVisible && uiState.errorState == WebViewErrorState.None,
                aboveHud = showGameHud,
                onScrollToTop = { controller.scrollToTop() },
                modifier = Modifier.align(Alignment.BottomEnd)
            )

            // Floating Native Game Companion HUD when viewing any eShop-Prices game detail page
            androidx.compose.animation.AnimatedVisibility(
                visible = showGameHud,
                enter = slideInVertically(
                    animationSpec = AppMotionSpecs.snappySpring(),
                    initialOffsetY = { it }
                ) + fadeIn(AppMotionSpecs.standardTween(AppMotionSpecs.FAST_MS)),
                exit = slideOutVertically(
                    animationSpec = AppMotionSpecs.standardTween(AppMotionSpecs.FAST_MS),
                    targetOffsetY = { it }
                ) + fadeOut(AppMotionSpecs.standardTween(AppMotionSpecs.FAST_MS)),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 14.dp, vertical = 12.dp)
            ) {
                FloatingGameCompanionHud(
                    matchingGame = matchingGame,
                    selectedCurrency = selectedCurrency,
                    onOpenEditor = {
                        onOpenCollectionEditor(cleanCurrentTitle, uiState.currentUrl, matchingGame, null)
                    },
                    onQuickSave = {
                        onQuickAddToCollection(cleanCurrentTitle, uiState.currentUrl)
                    },
                    onCycleStatus = {
                        matchingGame?.let { onCycleGameStatus(it) }
                    },
                    onFindRegion = {
                        searchExpanded = false
                        findExpanded = true
                        controller.showHeader()
                    },
                    onOpenCalculator = { showCalculatorSheet = true }
                )
            }

            if (uiState.errorState != WebViewErrorState.None) {
                WebViewErrorOverlay(
                    errorState = uiState.errorState,
                    cachedPagesFlow = controller.cachedPagesFlow,
                    onOpenCachedPage = { page ->
                        controller.openCachedOfflinePage(page, selectedCurrency)
                    },
                    onRetry = { controller.reload() },
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }

    if (showToolsSheet) {
        val sessionHistory = remember(showToolsSheet, uiState.currentUrl) {
            controller.getSessionHistory()
        }
        EShopQuickToolsSheet(
            uiState = uiState,
            selectedCurrency = selectedCurrency,
            plannedCollectionGames = plannedCollectionGames,
            sessionHistory = sessionHistory,
            blockedTrackerCount = blockedTrackerCount,
            onDismiss = { showToolsSheet = false },
            onOpenInCustomTab = {
                controller.openCurrentInCustomTab(toolbarColorArgb, isDarkTheme)
            },
            onOpenFindInPage = {
                searchExpanded = false
                findExpanded = true
                controller.showHeader()
            },
            onJumpToRegion = { regionQuery ->
                searchExpanded = false
                findExpanded = true
                findText = regionQuery
                controller.showHeader()
                controller.findInPage(regionQuery)
            },
            onOpenCalculator = { showCalculatorSheet = true },
            onSelectCurrency = onSelectCurrency,
            onSelectTextZoom = { zoom -> controller.setTextZoomPercent(zoom) },
            onOpenCollectionGameUrl = { url -> controller.openUrl(url, selectedCurrency) }
        )
    }

    if (showCalculatorSheet) {
        EShopDealCalculatorSheet(
            selectedCurrency = selectedCurrency,
            monthlyGameBudget = monthlyGameBudget,
            currentPageTitle = cleanCurrentTitle,
            isOnGameDetail = uiState.pageContext == EShopPageContext.GAME_DETAIL,
            onDismiss = { showCalculatorSheet = false },
            onSaveCalculatedPriceToCollection = { calculatedPrice ->
                onOpenCollectionEditor(
                    cleanCurrentTitle,
                    uiState.currentUrl,
                    matchingGame,
                    calculatedPrice
                )
            }
        )
    }
}

@Composable
private fun WebViewLoadingProgressBar(
    progressFlow: StateFlow<Int>,
    visible: Boolean,
    modifier: Modifier = Modifier
) {
    val progress by progressFlow.collectAsStateWithLifecycle()
    androidx.compose.animation.AnimatedVisibility(
        visible = visible,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = modifier
    ) {
        LinearProgressIndicator(
            progress = { (progress.coerceIn(8, 100)) / 100f },
            modifier = Modifier
                .fillMaxWidth()
                .height(3.dp)
                .testTag("webview_loading_indicator"),
            color = MaterialTheme.colorScheme.secondary,
            trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
        )
    }
}

@Composable
private fun WebViewScrollToTopOverlay(
    isScrolledDownFlow: StateFlow<Boolean>,
    visible: Boolean,
    aboveHud: Boolean,
    onScrollToTop: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isScrolledDown by isScrolledDownFlow.collectAsStateWithLifecycle()
    AnimatedVisibility(
        visible = visible && isScrolledDown,
        enter = scaleIn(
            initialScale = 0.82f,
            animationSpec = AppMotionSpecs.standardTween(AppMotionSpecs.FAST_MS)
        ) + fadeIn(AppMotionSpecs.standardTween(AppMotionSpecs.FAST_MS)),
        exit = scaleOut(
            targetScale = 0.82f,
            animationSpec = AppMotionSpecs.standardTween(AppMotionSpecs.FAST_MS)
        ) + fadeOut(AppMotionSpecs.standardTween(AppMotionSpecs.FAST_MS)),
        modifier = modifier.padding(
            end = 16.dp,
            bottom = if (aboveHud) 104.dp else 18.dp
        )
    ) {
        SmallFloatingActionButton(
            onClick = onScrollToTop,
            shape = CircleShape,
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.94f),
            contentColor = MaterialTheme.colorScheme.secondary,
            modifier = Modifier.testTag("webview_scroll_top_button")
        ) {
            Icon(
                imageVector = Icons.Rounded.KeyboardArrowUp,
                contentDescription = stringResource(R.string.webview_scroll_top_desc)
            )
        }
    }
}

@Composable
private fun EShopIntegratedHeader(
    uiState: EShopWebViewUiState,
    cleanTitle: String,
    selectedCurrency: SupportedCurrency,
    searchExpanded: Boolean,
    findExpanded: Boolean,
    findText: String,
    onSearchExpandedChange: (Boolean) -> Unit,
    onFindExpandedChange: (Boolean) -> Unit,
    onFindQueryChange: (String) -> Unit,
    onFindNext: (Boolean) -> Unit,
    onBack: () -> Unit,
    onForward: () -> Unit,
    onReload: () -> Unit,
    onScrollToTop: () -> Unit,
    onSelectSection: (EShopSection) -> Unit,
    onSearchSubmit: (String) -> Unit,
    onCurrencyClick: () -> Unit,
    onOpenTools: () -> Unit,
    onOpenCalculator: () -> Unit,
    onOpenInCustomTab: () -> Unit,
    onSaveCurrentPage: () -> Unit,
    onSharePage: () -> Unit,
    onCopyLink: () -> Unit,
    onOpenExternal: () -> Unit,
    onClearCache: () -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }
    var searchText by rememberSaveable { mutableStateOf("") }
    val keyboardController = LocalSoftwareKeyboardController.current

    val headerMode = when {
        findExpanded -> 2
        searchExpanded -> 1
        else -> 0
    }

    val contextLabel = when {
        uiState.isSecurityVerification -> stringResource(R.string.webview_security_verification)
        uiState.isViewingOfflineCache -> stringResource(R.string.webview_context_offline_game)
        else -> when (uiState.pageContext) {
            EShopPageContext.HOME -> stringResource(R.string.webview_context_home)
            EShopPageContext.ON_SALE -> stringResource(R.string.webview_context_on_sale)
            EShopPageContext.POPULAR -> stringResource(R.string.webview_context_popular)
            EShopPageContext.NEW_RELEASES -> stringResource(R.string.webview_context_new)
            EShopPageContext.ALL_PRICES -> stringResource(R.string.webview_context_prices)
            EShopPageContext.SEARCH -> stringResource(R.string.webview_context_search)
            EShopPageContext.GAME_DETAIL -> stringResource(R.string.webview_context_game)
            EShopPageContext.OTHER -> "eshop-prices.com"
        }
    }

    val displayedTitle = if (uiState.isSecurityVerification) {
        stringResource(R.string.webview_security_verification_title)
    } else {
        cleanTitle
    }

    val statusDotColor by animateColorAsState(
        targetValue = when {
            uiState.errorState != WebViewErrorState.None -> MaterialTheme.colorScheme.error
            uiState.isViewingOfflineCache -> MaterialTheme.colorScheme.tertiary
            uiState.isSecurityVerification || uiState.isLoading -> MaterialTheme.colorScheme.tertiary
            else -> MaterialTheme.colorScheme.secondary
        },
        label = "statusDotColor"
    )

    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        tonalElevation = 2.dp
    ) {
        Column {
            AnimatedContent(
                targetState = headerMode,
                transitionSpec = {
                    (fadeIn(AppMotionSpecs.standardTween(AppMotionSpecs.FAST_MS)) +
                        scaleIn(initialScale = 0.97f, animationSpec = AppMotionSpecs.standardTween(AppMotionSpecs.FAST_MS)))
                        .togetherWith(
                            fadeOut(AppMotionSpecs.standardTween(130))
                        )
                },
                label = "headerBarMode"
            ) { mode ->
                when (mode) {
                    1 -> {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = searchText,
                                onValueChange = { searchText = it },
                                placeholder = { Text(stringResource(R.string.discover_search_placeholder)) },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.Search,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.secondary
                                    )
                                },
                                trailingIcon = {
                                    IconButton(
                                        onClick = {
                                            searchText = ""
                                            onSearchExpandedChange(false)
                                            keyboardController?.hide()
                                        }
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = stringResource(R.string.action_cancel)
                                        )
                                    }
                                },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                keyboardActions = KeyboardActions(
                                    onSearch = {
                                        if (searchText.isNotBlank()) {
                                            onSearchSubmit(searchText)
                                            onSearchExpandedChange(false)
                                            keyboardController?.hide()
                                        }
                                    }
                                ),
                                shape = RoundedCornerShape(16.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("webview_inline_search_input")
                            )
                        }
                    }

                    2 -> {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 10.dp, end = 6.dp, top = 8.dp, bottom = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                OutlinedTextField(
                                    value = findText,
                                    onValueChange = { updated ->
                                        onFindQueryChange(updated)
                                    },
                                    placeholder = { Text(stringResource(R.string.webview_find_placeholder)) },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Rounded.FindInPage,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.secondary
                                        )
                                    },
                                    trailingIcon = {
                                        if (findText.isNotBlank()) {
                                            Text(
                                                text = "${uiState.findActiveMatchIndex}/${uiState.findTotalMatches}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.secondary,
                                                modifier = Modifier.padding(end = 8.dp)
                                            )
                                        }
                                    },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                    keyboardActions = KeyboardActions(
                                        onSearch = {
                                            onFindNext(true)
                                            keyboardController?.hide()
                                        }
                                    ),
                                    shape = RoundedCornerShape(16.dp),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("webview_find_in_page_input")
                                )
                                IconButton(
                                    onClick = { onFindNext(false) },
                                    enabled = uiState.findTotalMatches > 0,
                                    modifier = Modifier.testTag("webview_find_prev_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.KeyboardArrowUp,
                                        contentDescription = stringResource(R.string.webview_find_prev_desc)
                                    )
                                }
                                IconButton(
                                    onClick = { onFindNext(true) },
                                    enabled = uiState.findTotalMatches > 0,
                                    modifier = Modifier.testTag("webview_find_next_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.KeyboardArrowDown,
                                        contentDescription = stringResource(R.string.webview_find_next_desc)
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        onFindExpandedChange(false)
                                        keyboardController?.hide()
                                    },
                                    modifier = Modifier.testTag("webview_find_close_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = stringResource(R.string.action_cancel)
                                    )
                                }
                            }
                            // 1-Tap Country Quick-Jump Chips inside Find-in-Page
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                items(
                                    items = ESHOP_QUICK_JUMP_REGIONS,
                                    key = { it.second }
                                ) { (displayLabel, englishQuery) ->
                                    val selected = findText.equals(englishQuery, ignoreCase = true)
                                    Surface(
                                        shape = RoundedCornerShape(999.dp),
                                        color = if (selected) {
                                            MaterialTheme.colorScheme.secondary
                                        } else {
                                            MaterialTheme.colorScheme.surfaceContainer
                                        },
                                        border = if (selected) null else BorderStroke(
                                            1.dp,
                                            MaterialTheme.colorScheme.outlineVariant
                                        ),
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(999.dp))
                                            .clickable {
                                                onFindQueryChange(englishQuery)
                                                keyboardController?.hide()
                                            }
                                            .testTag("webview_find_region_${englishQuery.lowercase().replace(' ', '_')}")
                                    ) {
                                        Text(
                                            text = displayLabel,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (selected) {
                                                MaterialTheme.colorScheme.onSecondary
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            },
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    else -> {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 6.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick = onBack,
                                enabled = uiState.canGoBack,
                                modifier = Modifier.testTag("webview_back_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                    contentDescription = stringResource(R.string.webview_back_desc)
                                )
                            }

                            // Live Context Pill showing current page title + live status dot
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(16.dp))
                                    .clickable { onSearchExpandedChange(true) }
                                    .testTag("webview_context_bar")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(statusDotColor)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = displayedTitle,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = contextLabel,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.secondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = MaterialTheme.colorScheme.secondaryContainer,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .clickable(onClick = onCurrencyClick)
                                            .testTag("webview_currency_chip")
                                    ) {
                                        Text(
                                            text = "${selectedCurrency.code} ${selectedCurrency.symbol}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                        )
                                    }
                                }
                            }

                            IconButton(
                                onClick = onOpenTools,
                                modifier = Modifier.testTag("webview_tools_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Tune,
                                    contentDescription = stringResource(R.string.webview_tools_button_desc),
                                    tint = if (uiState.textZoomPercent != 100) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    }
                                )
                            }

                            IconButton(
                                onClick = onReload,
                                modifier = Modifier.testTag("webview_reload_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = stringResource(R.string.webview_reload_desc)
                                )
                            }

                            Box {
                                IconButton(
                                    onClick = { menuExpanded = true },
                                    modifier = Modifier.testTag("webview_more_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.MoreVert,
                                        contentDescription = stringResource(R.string.webview_more_options_desc)
                                    )
                                }

                                DropdownMenu(
                                    expanded = menuExpanded,
                                    onDismissRequest = { menuExpanded = false }
                                ) {
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.eshop_tools_custom_tab_title)) },
                                        leadingIcon = {
                                            Icon(
                                                Icons.Rounded.OpenInBrowser,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary
                                            )
                                        },
                                        onClick = {
                                            menuExpanded = false
                                            onOpenInCustomTab()
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.eshop_tools_find_in_page)) },
                                        leadingIcon = {
                                            Icon(Icons.Rounded.FindInPage, contentDescription = null)
                                        },
                                        onClick = {
                                            menuExpanded = false
                                            onFindExpandedChange(true)
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.eshop_tools_calculator)) },
                                        leadingIcon = {
                                            Icon(
                                                Icons.Rounded.Calculate,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.tertiary
                                            )
                                        },
                                        onClick = {
                                            menuExpanded = false
                                            onOpenCalculator()
                                        }
                                    )
                                    HorizontalDivider()
                                    if (uiState.canGoForward) {
                                        DropdownMenuItem(
                                            text = { Text(stringResource(R.string.webview_forward_desc)) },
                                            leadingIcon = {
                                                Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null)
                                            },
                                            onClick = {
                                                menuExpanded = false
                                                onForward()
                                            }
                                        )
                                    }
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.webview_scroll_top_desc)) },
                                        leadingIcon = {
                                            Icon(Icons.Rounded.KeyboardArrowUp, contentDescription = null)
                                        },
                                        onClick = {
                                            menuExpanded = false
                                            onScrollToTop()
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.webview_save_collection_desc)) },
                                        leadingIcon = {
                                            Icon(
                                                Icons.Rounded.BookmarkAdd,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary
                                            )
                                        },
                                        onClick = {
                                            menuExpanded = false
                                            onSaveCurrentPage()
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.webview_share_page)) },
                                        leadingIcon = { Icon(Icons.Rounded.Share, contentDescription = null) },
                                        onClick = {
                                            menuExpanded = false
                                            onSharePage()
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.webview_copy_link)) },
                                        leadingIcon = { Icon(Icons.Rounded.ContentCopy, contentDescription = null) },
                                        onClick = {
                                            menuExpanded = false
                                            onCopyLink()
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.webview_open_external_desc)) },
                                        leadingIcon = {
                                            Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null)
                                        },
                                        onClick = {
                                            menuExpanded = false
                                            onOpenExternal()
                                        }
                                    )
                                    HorizontalDivider()
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.webview_clear_cache)) },
                                        leadingIcon = { Icon(Icons.Rounded.DeleteSweep, contentDescription = null) },
                                        onClick = {
                                            menuExpanded = false
                                            onClearCache()
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Synchronized Live Site Section Switcher (memoized list + stable keys)
            LazyRow(
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(
                    items = ESHOP_SECTIONS,
                    key = { it.first.name }
                ) { (section, labelRes, icon) ->
                    val isActive = when (section) {
                        EShopSection.HOME -> uiState.pageContext == EShopPageContext.HOME
                        EShopSection.ON_SALE -> uiState.pageContext == EShopPageContext.ON_SALE
                        EShopSection.POPULAR -> uiState.pageContext == EShopPageContext.POPULAR
                        EShopSection.NEW_RELEASES -> uiState.pageContext == EShopPageContext.NEW_RELEASES
                        EShopSection.ALL_PRICES -> uiState.pageContext == EShopPageContext.ALL_PRICES
                    }
                    SectionTabPill(
                        label = stringResource(labelRes),
                        icon = icon,
                        selected = isActive,
                        onClick = { onSelectSection(section) },
                        testTag = "webview_section_${section.name.lowercase()}"
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        }
    }
}

@Composable
private fun SectionTabPill(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    val contentColor by animateColorAsState(
        targetValue = if (selected) {
            Color.White
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        label = "sectionFg"
    )

    val pillShape = RoundedCornerShape(999.dp)
    val selectedBrush = Brush.horizontalGradient(
        colors = listOf(
            MaterialTheme.colorScheme.primary,
            EShopRadarThemeTokens.accents.primaryGradientEnd
        )
    )

    Surface(
        shape = pillShape,
        color = if (selected) Color.Transparent else MaterialTheme.colorScheme.surfaceContainer,
        border = if (selected) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shadowElevation = if (selected) 4.dp else 0.dp,
        modifier = Modifier
            .clip(pillShape)
            .then(
                if (selected) Modifier.background(selectedBrush, pillShape)
                else Modifier
            )
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 13.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = contentColor
            )
        }
    }
}

@Composable
private fun OfflineCacheBanner(
    savedAt: Long?,
    onRefreshLive: () -> Unit
) {
    val formattedDate = remember(savedAt) {
        savedAt?.let {
            DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(it))
        }
    }
    Surface(
        color = MaterialTheme.colorScheme.tertiaryContainer,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("webview_offline_cache_banner")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.CloudDone,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.tertiary,
                modifier = Modifier.size(18.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.webview_offline_cache_badge),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onTertiaryContainer
                )
                if (formattedDate != null) {
                    Text(
                        text = stringResource(R.string.webview_offline_cache_saved_at, formattedDate),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.8f)
                    )
                }
            }
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.tertiary,
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(onClick = onRefreshLive)
                    .testTag("webview_offline_refresh_live_button")
            ) {
                Text(
                    text = stringResource(R.string.webview_offline_cache_refresh_live),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onTertiary,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }
        }
    }
}

@Composable
private fun FloatingGameCompanionHud(
    matchingGame: CollectionGame?,
    selectedCurrency: SupportedCurrency,
    onOpenEditor: () -> Unit,
    onQuickSave: () -> Unit,
    onCycleStatus: () -> Unit,
    onFindRegion: () -> Unit,
    onOpenCalculator: () -> Unit
) {
    val isInCollection = matchingGame != null
    val hasSavedDetails = matchingGame != null &&
        (matchingGame.notedPrice != null || matchingGame.targetBudget != null)

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.97f),
        border = BorderStroke(
            width = 1.5.dp,
            brush = Brush.horizontalGradient(
                colors = if (isInCollection) {
                    listOf(
                        MaterialTheme.colorScheme.secondary.copy(alpha = 0.85f),
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
                    )
                } else {
                    listOf(
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.85f),
                        EShopRadarThemeTokens.accents.primaryGradientEnd.copy(alpha = 0.78f)
                    )
                }
            )
        ),
        shadowElevation = 12.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("webview_game_companion_hud")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (hasSavedDetails && matchingGame != null) {
                val cur = matchingGame.currencyCode.ifBlank { selectedCurrency.code }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    matchingGame.notedPrice?.let { price ->
                        StatusPill(
                            label = stringResource(
                                R.string.collection_noted_price_chip,
                                GameCollectionRepository.formatAmount(price),
                                cur
                            ),
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                    matchingGame.targetBudget?.let { budget ->
                        StatusPill(
                            label = stringResource(
                                R.string.collection_target_budget_chip,
                                GameCollectionRepository.formatAmount(budget),
                                cur
                            ),
                            containerColor = if (matchingGame.isWithinBudget) {
                                MaterialTheme.colorScheme.secondary
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHighest
                            },
                            contentColor = if (matchingGame.isWithinBudget) {
                                MaterialTheme.colorScheme.onSecondary
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            }
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Button(
                    onClick = onOpenEditor,
                    shape = RoundedCornerShape(15.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isInCollection) {
                            MaterialTheme.colorScheme.secondary
                        } else {
                            MaterialTheme.colorScheme.primary
                        },
                        contentColor = if (isInCollection) {
                            MaterialTheme.colorScheme.onSecondary
                        } else {
                            MaterialTheme.colorScheme.onPrimary
                        }
                    ),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("webview_hud_add_collection_button")
                ) {
                    Icon(
                        imageVector = matchingGame?.status?.icon() ?: Icons.Rounded.BookmarkAdd,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (matchingGame != null) {
                            stringResource(
                                R.string.webview_hud_in_collection_edit,
                                stringResource(matchingGame.status.labelRes())
                            )
                        } else {
                            stringResource(R.string.webview_hud_add_to_collection)
                        },
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (isInCollection) {
                    IconButton(
                        onClick = onCycleStatus,
                        modifier = Modifier.testTag("webview_hud_cycle_status_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SwapHoriz,
                            contentDescription = stringResource(R.string.webview_hud_cycle_status_desc),
                            tint = MaterialTheme.colorScheme.secondary
                        )
                    }
                } else {
                    IconButton(
                        onClick = onQuickSave,
                        modifier = Modifier.testTag("webview_hud_quick_save_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Bolt,
                            contentDescription = stringResource(R.string.webview_hud_quick_save_desc),
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                IconButton(
                    onClick = onFindRegion,
                    modifier = Modifier.testTag("webview_hud_find_region_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FindInPage,
                        contentDescription = stringResource(R.string.webview_hud_find_region_desc),
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }

                IconButton(
                    onClick = onOpenCalculator,
                    modifier = Modifier.testTag("webview_hud_calculator_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Calculate,
                        contentDescription = stringResource(R.string.webview_hud_calculator_desc),
                        tint = MaterialTheme.colorScheme.tertiary
                    )
                }
            }
        }
    }
}

@Composable
private fun WebViewErrorOverlay(
    errorState: WebViewErrorState,
    cachedPagesFlow: StateFlow<List<CachedProductPage>>,
    onOpenCachedPage: (CachedProductPage) -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    val cachedPages by cachedPagesFlow.collectAsStateWithLifecycle()
    val isSslError = errorState is WebViewErrorState.SslSecurityError
    val isRendererCrash = errorState is WebViewErrorState.RendererCrashed
    val isNetworkOffline = errorState is WebViewErrorState.NetworkError
    val icon = when {
        isSslError -> Icons.Rounded.GppBad
        isRendererCrash -> Icons.Rounded.Refresh
        else -> Icons.Rounded.WifiOff
    }
    val titleRes = when {
        isSslError -> R.string.webview_error_ssl_title
        isRendererCrash -> R.string.webview_error_renderer_title
        else -> R.string.webview_error_title
    }
    val bodyRes = when {
        isSslError -> R.string.webview_error_ssl_body
        isRendererCrash -> R.string.webview_error_renderer_body
        else -> R.string.webview_error_offline
    }

    Surface(
        modifier = modifier.testTag("webview_error_screen"),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = if (isNetworkOffline && cachedPages.isNotEmpty()) {
                Arrangement.Top
            } else {
                Arrangement.Center
            }
        ) {
            Box(
                modifier = Modifier
                    .size(80.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(
                        if (isSslError) {
                            Brush.linearGradient(
                                listOf(
                                    MaterialTheme.colorScheme.errorContainer,
                                    MaterialTheme.colorScheme.errorContainer
                                )
                            )
                        } else {
                            Brush.linearGradient(
                                listOf(
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.22f),
                                    MaterialTheme.colorScheme.secondary.copy(alpha = 0.20f)
                                )
                            )
                        }
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (isSslError) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.primary
                    },
                    modifier = Modifier.size(38.dp)
                )
            }

            Spacer(modifier = Modifier.height(20.dp))

            Text(
                text = stringResource(titleRes),
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = stringResource(bodyRes),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(22.dp))

            Button(
                onClick = onRetry,
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary
                ),
                modifier = Modifier
                    .height(50.dp)
                    .testTag("webview_retry_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.webview_retry),
                    style = MaterialTheme.typography.labelLarge
                )
            }

            if (isNetworkOffline && cachedPages.isNotEmpty()) {
                Spacer(modifier = Modifier.height(28.dp))
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(
                        1.dp,
                        MaterialTheme.colorScheme.secondary.copy(alpha = 0.35f)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("webview_offline_cached_list")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CloudDone,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = stringResource(
                                    R.string.webview_offline_cached_pages_title,
                                    cachedPages.size
                                ),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Text(
                            text = stringResource(R.string.webview_offline_cached_pages_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        cachedPages.take(12).forEach { page ->
                            val savedLabel = remember(page.savedAt) {
                                DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT)
                                    .format(Date(page.savedAt))
                            }
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { onOpenCachedPage(page) }
                                    .testTag("webview_offline_cached_page_item")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = page.title,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${page.currencyCode} · $savedLabel",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.secondary
                                        )
                                    }
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.secondary,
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
}
