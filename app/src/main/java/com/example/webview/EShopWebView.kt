package com.example.webview

import android.view.View
import android.view.ViewGroup
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.GppBad
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.LocalOffer
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.NewReleases
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.TrendingUp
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
import androidx.compose.runtime.getValue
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
import com.example.data.FavoritesRepository
import com.example.domain.EShopPageContext
import com.example.domain.EShopSection
import com.example.domain.FavoriteGame
import com.example.domain.SupportedCurrency
import com.example.domain.WebViewErrorState
import com.example.ui.components.AppMotionSpecs
import com.example.ui.components.StatusPill
import com.example.ui.theme.NeonMagenta
import java.text.DateFormat
import java.util.Date
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.StateFlow

private val ESHOP_SECTIONS = listOf(
    Triple(EShopSection.HOME, R.string.home_section_home, Icons.Rounded.Home),
    Triple(EShopSection.ON_SALE, R.string.home_section_on_sale, Icons.Rounded.LocalOffer),
    Triple(EShopSection.POPULAR, R.string.home_section_popular, Icons.Rounded.TrendingUp),
    Triple(EShopSection.NEW_RELEASES, R.string.home_section_new, Icons.Rounded.NewReleases),
    Triple(EShopSection.ALL_PRICES, R.string.home_section_all_prices, Icons.Rounded.ViewList)
)

/**
 * Redesigned, deeply integrated eShop-Prices WebView screen:
 * - Synchronized top section tabs highlighting the active site page (pure URL context).
 * - Expandable native quick-search bar right inside the eShop header.
 * - Floating context-aware Game Companion HUD with a single "Favorilere Ekle" / "Favorilerde · Düzenle" CTA
 *   plus saved budget/price telemetry for quick comparison against the live site.
 * - Isolated progress strip & tab-hidden WebView pause for high frame rates and lower battery draw.
 * - Preserves live site content untouched with zero scraping or JS injection.
 */
@Composable
fun EShopWebViewHost(
    controller: EShopWebViewController,
    selectedCurrency: SupportedCurrency,
    savedFavorites: List<FavoriteGame>,
    isVisible: Boolean,
    onOpenFavoriteEditor: (title: String, url: String, existing: FavoriteGame?) -> Unit,
    onCurrencyChipClick: () -> Unit,
    onSearchRecorded: (String) -> Unit,
    onSharePageClick: (title: String, url: String) -> Unit,
    onCopyLinkClick: (url: String) -> Unit,
    onCacheCleared: () -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by controller.uiState.collectAsStateWithLifecycle()
    val isHeaderVisible by controller.isHeaderVisibleFlow.collectAsStateWithLifecycle()
    val lifecycleOwner = LocalLifecycleOwner.current
    val backgroundColorArgb = MaterialTheme.colorScheme.background.toArgb()

    var searchExpanded by rememberSaveable { mutableStateOf(false) }
    var measuredHeaderHeightPx by remember { mutableIntStateOf(0) }

    LaunchedEffect(selectedCurrency) {
        controller.onCurrencyPreferenceChanged(selectedCurrency)
    }

    LaunchedEffect(isVisible) {
        controller.setTabActive(isVisible)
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
        }
    }

    BackHandler(enabled = isVisible && (searchExpanded || uiState.canGoBack)) {
        if (searchExpanded) {
            searchExpanded = false
        } else {
            controller.goBack()
        }
    }

    // Match the currently viewed game page against Room favorites via game slug or exact URL
    val matchingFavorite = remember(uiState.currentGameSlug, uiState.currentUrl, savedFavorites) {
        val slug = uiState.currentGameSlug
        if (slug != null) {
            savedFavorites.firstOrNull { it.gameSlug == slug || it.url == uiState.currentUrl }
        } else {
            null
        }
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

    val showHeader = isHeaderVisible ||
        searchExpanded ||
        uiState.isSecurityVerification ||
        uiState.errorState != WebViewErrorState.None ||
        uiState.isViewingOfflineCache

    val headerRevealProgress by animateFloatAsState(
        targetValue = if (showHeader) 1f else 0f,
        animationSpec = AppMotionSpecs.standardTween(240),
        label = "headerRevealProgress"
    )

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
            // Constant fillMaxSize() WebView placed via placement-only IntOffset in lockstep with
            // the header: zero Chromium resize/CSS reflows, exact touch hit-testing, and no extra
            // offscreen RenderNode layer on AndroidView.
            if (uiState.errorState !is WebViewErrorState.RendererCrashed) {
                androidx.compose.runtime.key(uiState.webViewGeneration) {
                    AndroidView(
                        factory = {
                            controller.getOrCreateWebView(
                                initialCurrency = selectedCurrency,
                                loadInitialUrlNow = isVisible
                            ).also { view ->
                                (view.parent as? ViewGroup)?.removeView(view)
                                view.setBackgroundColor(backgroundColorArgb)
                            }
                        },
                        update = { view ->
                            val shouldShow = isVisible && uiState.errorState == WebViewErrorState.None
                            view.visibility = if (shouldShow) View.VISIBLE else View.GONE
                            view.isFocusable = shouldShow
                            view.isFocusableInTouchMode = shouldShow
                        },
                        modifier = Modifier
                            .fillMaxSize()
                            .offset {
                                IntOffset(
                                    x = 0,
                                    y = (measuredHeaderHeightPx * headerRevealProgress).roundToInt()
                                )
                            }
                            .testTag("eshop_webview")
                    )
                }
            }

            // Auto-hiding collapsible top header + offline cache banner + isolated progress bar
            Column(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .onSizeChanged { size ->
                        if (size.height > 0) {
                            measuredHeaderHeightPx = size.height
                        }
                    }
                    .offset {
                        IntOffset(
                            x = 0,
                            y = (-measuredHeaderHeightPx * (1f - headerRevealProgress)).roundToInt()
                        )
                    }
                    .graphicsLayer {
                        alpha = (headerRevealProgress * 1.15f).coerceIn(0f, 1f)
                    }
            ) {
                EShopIntegratedHeader(
                    uiState = uiState,
                    cleanTitle = cleanCurrentTitle,
                    selectedCurrency = selectedCurrency,
                    searchExpanded = searchExpanded,
                    onSearchExpandedChange = { expanded ->
                        searchExpanded = expanded
                        if (expanded) controller.showHeader()
                    },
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
                    onSaveCurrentPage = {
                        onOpenFavoriteEditor(cleanCurrentTitle, uiState.currentUrl, matchingFavorite)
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
                visible = !showHeader && isVisible && uiState.errorState == WebViewErrorState.None,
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
                    matchingFavorite = matchingFavorite,
                    selectedCurrency = selectedCurrency,
                    onOpenEditor = {
                        onOpenFavoriteEditor(cleanCurrentTitle, uiState.currentUrl, matchingFavorite)
                    },
                    onShare = { onSharePageClick(cleanCurrentTitle, uiState.currentUrl) }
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
    onSearchExpandedChange: (Boolean) -> Unit,
    onBack: () -> Unit,
    onForward: () -> Unit,
    onReload: () -> Unit,
    onScrollToTop: () -> Unit,
    onSelectSection: (EShopSection) -> Unit,
    onSearchSubmit: (String) -> Unit,
    onCurrencyClick: () -> Unit,
    onSaveCurrentPage: () -> Unit,
    onSharePage: () -> Unit,
    onCopyLink: () -> Unit,
    onOpenExternal: () -> Unit,
    onClearCache: () -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }
    var searchText by rememberSaveable { mutableStateOf("") }
    val keyboardController = LocalSoftwareKeyboardController.current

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
                targetState = searchExpanded,
                transitionSpec = {
                    (fadeIn(AppMotionSpecs.standardTween(AppMotionSpecs.FAST_MS)) +
                        scaleIn(initialScale = 0.97f, animationSpec = AppMotionSpecs.standardTween(AppMotionSpecs.FAST_MS)))
                        .togetherWith(
                            fadeOut(AppMotionSpecs.standardTween(130))
                        )
                },
                label = "headerSearchMode"
            ) { isSearchMode ->
                if (isSearchMode) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = searchText,
                            onValueChange = { searchText = it },
                            placeholder = { Text(stringResource(R.string.home_search_placeholder)) },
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
                } else {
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
                        onClick = { onSearchExpandedChange(true) },
                        modifier = Modifier.testTag("webview_search_toggle_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = stringResource(R.string.webview_search_toggle_desc)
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
                                text = { Text(stringResource(R.string.webview_save_favorite_desc)) },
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
        colors = listOf(MaterialTheme.colorScheme.primary, NeonMagenta)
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
    matchingFavorite: FavoriteGame?,
    selectedCurrency: SupportedCurrency,
    onOpenEditor: () -> Unit,
    onShare: () -> Unit
) {
    val isFavorited = matchingFavorite != null
    val hasSavedTelemetry = matchingFavorite != null &&
        (matchingFavorite.targetPrice != null || matchingFavorite.lastKnownPrice != null)

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.97f),
        border = BorderStroke(
            width = 1.5.dp,
            brush = Brush.horizontalGradient(
                colors = if (isFavorited) {
                    listOf(
                        MaterialTheme.colorScheme.secondary.copy(alpha = 0.85f),
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
                    )
                } else {
                    listOf(
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.85f),
                        NeonMagenta.copy(alpha = 0.75f)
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
            if (hasSavedTelemetry && matchingFavorite != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    matchingFavorite.lastKnownPrice?.let { live ->
                        val cur = matchingFavorite.lastCheckedCurrency ?: selectedCurrency.code
                        StatusPill(
                            label = stringResource(
                                R.string.favorites_live_price_chip,
                                FavoritesRepository.formatTargetPrice(live),
                                cur
                            ),
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                    matchingFavorite.targetPrice?.let { target ->
                        StatusPill(
                            label = stringResource(
                                R.string.favorites_target_price_chip,
                                FavoritesRepository.formatTargetPrice(target),
                                selectedCurrency.code
                            ),
                            containerColor = if (matchingFavorite.isTargetReached) {
                                MaterialTheme.colorScheme.secondary
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHighest
                            },
                            contentColor = if (matchingFavorite.isTargetReached) {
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
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Single clean primary CTA: "Favorilere Ekle" (or "Favorilerde · Düzenle")
                Button(
                    onClick = onOpenEditor,
                    shape = RoundedCornerShape(15.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isFavorited) {
                            MaterialTheme.colorScheme.secondary
                        } else {
                            MaterialTheme.colorScheme.primary
                        },
                        contentColor = if (isFavorited) {
                            MaterialTheme.colorScheme.onSecondary
                        } else {
                            MaterialTheme.colorScheme.onPrimary
                        }
                    ),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("webview_hud_add_favorite_button")
                ) {
                    Icon(
                        imageVector = if (isFavorited) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkAdd,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(
                            if (isFavorited) R.string.webview_hud_edit_saved
                            else R.string.webview_hud_add_to_favorites
                        ),
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                IconButton(
                    onClick = onShare,
                    modifier = Modifier.testTag("webview_hud_share_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Share,
                        contentDescription = stringResource(R.string.webview_share_page),
                        tint = MaterialTheme.colorScheme.onSurface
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
