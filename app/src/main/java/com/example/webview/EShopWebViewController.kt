package com.example.webview

import android.annotation.SuppressLint
import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Build
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.GeolocationPermissions
import android.webkit.PermissionRequest
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import com.example.domain.SupportedCurrency
import com.example.domain.UrlSafetyValidator
import com.example.domain.WebViewErrorState
import java.util.Locale
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * Owns and manages a single retained Android WebView instance across tab switches
 * and lifecycle events so eShop-Prices does not reload unnecessarily and preserves
 * scroll position, navigation history, and session cookies.
 *
 * Performance optimizations:
 * - Third-party ad & tracker sub-resource blocking (configurable, first-party safe).
 * - Background pre-warming & silent preloading that auto-sleeps immediately once finished.
 * - Offscreen tile pre-rasterization (`offscreenPreRaster`), third-party cookie suppression,
 *   early visual completion via `onPageCommitVisible`, and smart hardware layer recovery.
 * - Isolated [progressFlow] and [isScrolledDownFlow] prevent rapid recomposition of WebView headers.
 * - Automatically pauses Chromium timers/rendering when user switches away from the eShop tab.
 * - Flushes CookieManager asynchronously on a dedicated background thread to eliminate UI-thread disk jank.
 */
class EShopWebViewController(
    private val context: Context,
    private val onGamePageVisited: (url: String, title: String?) -> Unit,
    private val onExternalLinkMessage: (isBlocked: Boolean) -> Unit
) {
    private val _uiState = MutableStateFlow(EShopWebViewUiState())
    val uiState: StateFlow<EShopWebViewUiState> = _uiState.asStateFlow()

    private val _progressFlow = MutableStateFlow(0)
    val progressFlow: StateFlow<Int> = _progressFlow.asStateFlow()

    private val _isScrolledDownFlow = MutableStateFlow(false)
    val isScrolledDownFlow: StateFlow<Boolean> = _isScrolledDownFlow.asStateFlow()

    private val _headerRevealRequestFlow = MutableStateFlow(0)
    val headerRevealRequestFlow: StateFlow<Int> = _headerRevealRequestFlow.asStateFlow()

    private val offlineCache = WebViewOfflineCache(context)
    val cachedPagesFlow: StateFlow<List<CachedProductPage>> = offlineCache.cachedPagesFlow
    val cachedSlugsFlow: StateFlow<Set<String>> = offlineCache.cachedSlugsFlow
    val offlineCacheSizeBytesFlow: StateFlow<Long> = offlineCache.totalSizeBytesFlow

    private val blockedRequestsCounter = AtomicInteger(0)
    private val _blockedRequestsCountFlow = MutableStateFlow(0)
    val blockedRequestsCountFlow: StateFlow<Int> = _blockedRequestsCountFlow.asStateFlow()

    private val connectivityManager =
        context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager

    @Volatile
    private var isOnlineCached: Boolean = queryNetworkAvailable()

    private var networkCallbackRegistered = false
    private val networkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            isOnlineCached = true
        }

        override fun onLost(network: Network) {
            isOnlineCached = queryNetworkAvailable()
        }

        override fun onCapabilitiesChanged(network: Network, capabilities: NetworkCapabilities) {
            isOnlineCached = capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        }
    }

    @Volatile
    private var adTrackerBlockerEnabled: Boolean = true

    private var webView: WebView? = null
    private var webViewBackgroundColorArgb: Int? = null
    private var hasInitializedInitialUrl = false
    private var lastLoadedCurrency: SupportedCurrency? = null
    private var consecutiveRenderCrashes = 0
    private var isActivityResumed = true
    private var isTabActive = false
    private var isBackgroundPreloading = false
    private var scrollChangedObserver: ((scrollY: Int, oldScrollY: Int) -> Unit)? = null

    init {
        runCatching {
            connectivityManager?.registerDefaultNetworkCallback(networkCallback)
            networkCallbackRegistered = connectivityManager != null
        }
    }

    fun setOnScrollChangedObserver(observer: ((scrollY: Int, oldScrollY: Int) -> Unit)?) {
        scrollChangedObserver = observer
    }

    fun setAdTrackerBlockerEnabled(enabled: Boolean) {
        adTrackerBlockerEnabled = enabled
    }

    fun setWebViewBackgroundColor(colorArgb: Int) {
        webViewBackgroundColorArgb = colorArgb
        webView?.setBackgroundColor(colorArgb)
    }

    fun showHeader() {
        _headerRevealRequestFlow.value += 1
    }

    /**
     * Silently warms up the Chromium WebView engine while the user is on the Home tab.
     * Skipped on virtualized/software GPU environments where unsolicited background WebView
     * initialization triggers DRM rendernode probes (`Failed to open rendernode`).
     * Only fires a background network load if a valid Cloudflare `cf_clearance` session cookie
     * already exists — otherwise waits until the tab is visible with real user focus.
     *
     * @return true if WebView pre-warming was started, false if deferred until user visits eShop.
     */
    fun preloadInBackground(currency: SupportedCurrency): Boolean {
        if (webView != null || !isNetworkAvailable() || isVirtualizedGpuEnvironment()) return false
        _uiState.update { it.copy(activeCurrency = currency) }
        val shouldPreloadPage = EShopSessionBridge.hasCloudflareClearanceCookie()
        isBackgroundPreloading = shouldPreloadPage
        getOrCreateWebView(currency, loadInitialUrlNow = shouldPreloadPage)
        return true
    }

    fun getOrCreateWebView(
        initialCurrency: SupportedCurrency,
        loadInitialUrlNow: Boolean = true
    ): WebView {
        val existing = webView
        if (existing != null) {
            if (loadInitialUrlNow && !hasInitializedInitialUrl) {
                loadInitialPageIfNeeded(existing, initialCurrency)
            }
            return existing
        }

        // Only force software layer after an actual renderer crash; unconditionally forcing
        // LAYER_TYPE_SOFTWARE on a full-screen Chromium WebView allocates large CPU bitmaps
        // and increases OOM/LMK renderer kills (code -1) on heavy pages.
        val useSoftwareFallback = consecutiveRenderCrashes >= 1
        val enableOffscreenPreRaster =
            !useSoftwareFallback && !isVirtualizedGpuEnvironment() && !isLowRamDevice()
        val created = WebView(context).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            if (useSoftwareFallback) {
                setLayerType(View.LAYER_TYPE_SOFTWARE, null)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                // Keep waivedWhenNotVisible = false while the app is foregrounded so switching tabs
                // does not drop the renderer to WAIVED and trigger LMK termination (code -1).
                setRendererPriorityPolicy(WebView.RENDERER_PRIORITY_IMPORTANT, false)
            }
            webViewBackgroundColorArgb?.let { setBackgroundColor(it) }
            isVerticalScrollBarEnabled = true
            isHorizontalScrollBarEnabled = false
            overScrollMode = View.OVER_SCROLL_IF_CONTENT_SCROLLS
            setOnScrollChangeListener { _, _, scrollY, _, oldScrollY ->
                val scrolledFar = scrollY > SCROLL_TOP_THRESHOLD_PX
                if (_isScrolledDownFlow.value != scrolledFar) {
                    _isScrolledDownFlow.value = scrolledFar
                }
                scrollChangedObserver?.invoke(scrollY, oldScrollY)
            }
            setFindListener { activeMatchOrdinal, numberOfMatches, _ ->
                _uiState.update { state ->
                    state.copy(
                        findActiveMatchIndex = if (numberOfMatches > 0) activeMatchOrdinal + 1 else 0,
                        findTotalMatches = numberOfMatches
                    )
                }
            }
            configureSecureSettings(this, enableOffscreenPreRaster = enableOffscreenPreRaster)
            configureClients(this)
        }
        webView = created
        syncWebViewActiveState()

        if (loadInitialUrlNow && !hasInitializedInitialUrl) {
            loadInitialPageIfNeeded(created, initialCurrency)
        }

        return created
    }

    private fun loadInitialPageIfNeeded(view: WebView, initialCurrency: SupportedCurrency) {
        if (hasInitializedInitialUrl) return
        hasInitializedInitialUrl = true
        lastLoadedCurrency = initialCurrency
        val targetUrl = _uiState.value.currentUrl.takeIf {
            UrlSafetyValidator.isTrustedEShopUrl(it)
        } ?: initialCurrency.buildEShopPricesHomeUrl()

        _progressFlow.value = 10
        _uiState.update {
            it.copy(
                currentUrl = targetUrl,
                activeCurrency = initialCurrency,
                isLoading = true,
                errorState = WebViewErrorState.None
            )
        }
        loadUrlInternal(view, targetUrl)
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun configureSecureSettings(
        view: WebView,
        enableOffscreenPreRaster: Boolean
    ) {
        // Note: No addJavascriptInterface bridges are ever registered.
        view.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            javaScriptCanOpenWindowsAutomatically = false
            setSupportMultipleWindows(false)
            allowFileAccess = false
            allowContentAccess = false
            @Suppress("DEPRECATION")
            allowFileAccessFromFileURLs = false
            @Suppress("DEPRECATION")
            allowUniversalAccessFromFileURLs = false
            mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
            useWideViewPort = true
            loadWithOverviewMode = true
            builtInZoomControls = true
            displayZoomControls = false
            cacheMode = WebSettings.LOAD_DEFAULT
            @Suppress("DEPRECATION")
            saveFormData = false
            // Engine & scroll smoothness tuning (skip offscreen GPU pre-raster on software/virtual GPUs)
            offscreenPreRaster = enableOffscreenPreRaster
            mediaPlaybackRequiresUserGesture = true
            setGeolocationEnabled(false)
            setNeedInitialFocus(false)
            textZoom = _uiState.value.textZoomPercent.coerceIn(75, 150)
            // Keep the genuine WebView User-Agent unmodified so HTTP User-Agent, Sec-CH-UA
            // client hints, and navigator.userAgentData remain 100% consistent for Cloudflare Turnstile.
            EShopSessionBridge.recordAuthenticWebViewUserAgent(userAgentString)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                safeBrowsingEnabled = true
            }
        }

        val cookieManager = CookieManager.getInstance()
        // Both first-party eShop-Prices session cookies and third-party cookies are needed
        // so Cloudflare Turnstile (challenges.cloudflare.com) can verify once and stay verified.
        cookieManager.setAcceptCookie(true)
        cookieManager.setAcceptThirdPartyCookies(view, true)
    }

    private fun configureClients(view: WebView) {
        view.webViewClient = EShopWebViewClient(
            onPageStartedCallback = { url ->
                val isChallenge = EShopSessionBridge.isCloudflareChallengePage(url, null)
                _progressFlow.value = 12
                _isScrolledDownFlow.value = false
                showHeader()
                _uiState.update {
                    it.copy(
                        currentUrl = url,
                        pageContext = UrlSafetyValidator.detectPageContext(url),
                        currentGameSlug = UrlSafetyValidator.extractEShopGameSlug(url),
                        isLoading = true,
                        isSecurityVerification = isChallenge,
                        errorState = WebViewErrorState.None
                    )
                }
            },
            onPageCommitVisibleCallback = { web, url ->
                // First real visual paint is on-screen: let the UI become responsive early
                // instead of keeping the spinner active while trailing non-critical assets finish.
                if (_progressFlow.value < 88) {
                    _progressFlow.value = 88
                }
                val isChallenge = EShopSessionBridge.isCloudflareChallengePage(url, web.title)
                if (!isChallenge) {
                    flushCookiesAsync()
                }
                _uiState.update { current ->
                    current.copy(
                        currentUrl = url,
                        pageContext = UrlSafetyValidator.detectPageContext(url),
                        currentGameSlug = UrlSafetyValidator.extractEShopGameSlug(url),
                        isSecurityVerification = isChallenge,
                        hasVerifiedSession = !isChallenge && EShopSessionBridge.hasCloudflareClearanceCookie(),
                        canGoBack = web.canGoBack(),
                        canGoForward = web.canGoForward()
                    )
                }
            },
            onPageFinishedCallback = { web, url ->
                consecutiveRenderCrashes = 0
                val title = web.title?.takeIf { it.isNotBlank() } ?: "eShop-Prices"
                val wasChallenge = _uiState.value.isSecurityVerification
                val isChallenge = EShopSessionBridge.isCloudflareChallengePage(url, title)
                val online = isNetworkAvailable()
                val cachedEntry = if (!online) {
                    offlineCache.getCachedPage(url, _uiState.value.activeCurrency)
                } else {
                    null
                }
                // Always flush cookies promptly, especially right after passing Cloudflare verification,
                // so the cf_clearance token is persisted to disk across app restarts.
                flushCookiesAsync()
                val hasClearance = !isChallenge && EShopSessionBridge.hasCloudflareClearanceCookie()
                _progressFlow.value = 100
                _uiState.update {
                    it.copy(
                        currentUrl = url,
                        pageTitle = if (title == "eShop-Prices" && cachedEntry != null) cachedEntry.title else title,
                        pageContext = UrlSafetyValidator.detectPageContext(url),
                        currentGameSlug = UrlSafetyValidator.extractEShopGameSlug(url),
                        isLoading = false,
                        isSecurityVerification = isChallenge,
                        hasVerifiedSession = hasClearance || (!isChallenge && it.hasVerifiedSession),
                        isViewingOfflineCache = !online && cachedEntry != null,
                        offlineCachedAt = if (!online) cachedEntry?.savedAt else null,
                        canGoBack = web.canGoBack(),
                        canGoForward = web.canGoForward()
                    )
                }
                if (isBackgroundPreloading && !isChallenge) {
                    isBackgroundPreloading = false
                    syncWebViewActiveState()
                } else if (wasChallenge && !isChallenge) {
                    syncWebViewActiveState()
                }
                if (!isChallenge && _uiState.value.errorState == WebViewErrorState.None) {
                    // Record visited game metadata only; avoid secondary HttpURLConnection fetches
                    // whose non-Chromium TLS fingerprint can invalidate Cloudflare cf_clearance.
                    onGamePageVisited(url, title)
                }
            },
            onMainFrameErrorCallback = { error ->
                if (isBackgroundPreloading) {
                    isBackgroundPreloading = false
                    syncWebViewActiveState()
                }
                _progressFlow.value = 100
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        isSecurityVerification = false,
                        isViewingOfflineCache = false,
                        offlineCachedAt = null,
                        errorState = error,
                        canGoBack = view.canGoBack(),
                        canGoForward = view.canGoForward()
                    )
                }
            },
            onExternalLinkCallback = { uri ->
                openExternalUri(uri)
            },
            onBlockedLinkCallback = {
                onExternalLinkMessage(true)
            },
            onRenderProcessGoneCallback = { didCrash ->
                handleRenderProcessGone(didCrash)
            },
            isAdTrackerBlockerEnabled = { adTrackerBlockerEnabled },
            isSecurityVerificationActive = { _uiState.value.isSecurityVerification },
            onSubresourceBlockedCallback = {
                _blockedRequestsCountFlow.value = blockedRequestsCounter.incrementAndGet()
            },
            isOfflineModeProvider = { !isNetworkAvailable() },
            offlineMainFrameResponseProvider = { requestUrl ->
                offlineCache.createOfflineWebResourceResponse(
                    rawUrl = requestUrl,
                    preferredCurrency = _uiState.value.activeCurrency
                )
            }
        )

        view.webChromeClient = object : WebChromeClient() {
            override fun onProgressChanged(web: WebView?, newProgress: Int) {
                val previousProgress = _progressFlow.value
                if (newProgress == 0 ||
                    newProgress == 100 ||
                    kotlin.math.abs(newProgress - previousProgress) >= 5
                ) {
                    _progressFlow.value = newProgress
                }
                val nowLoading = newProgress < 92
                val back = web?.canGoBack() ?: _uiState.value.canGoBack
                val forward = web?.canGoForward() ?: _uiState.value.canGoForward
                val current = _uiState.value
                // Only update uiState when navigation/loading booleans genuinely change
                if (current.isLoading != nowLoading ||
                    current.canGoBack != back ||
                    current.canGoForward != forward
                ) {
                    _uiState.update {
                        it.copy(
                            isLoading = nowLoading,
                            canGoBack = back,
                            canGoForward = forward
                        )
                    }
                }
            }

            override fun onReceivedTitle(web: WebView?, title: String?) {
                if (!title.isNullOrBlank()) {
                    val isChallenge = EShopSessionBridge.isCloudflareChallengePage(web?.url, title)
                    if (title != _uiState.value.pageTitle || isChallenge != _uiState.value.isSecurityVerification) {
                        _uiState.update {
                            it.copy(
                                pageTitle = title,
                                isSecurityVerification = isChallenge
                            )
                        }
                    }
                }
            }

            override fun onPermissionRequest(request: PermissionRequest?) {
                // Explicitly deny all web media/hardware permission prompts (camera, mic, MIDI, etc.)
                request?.deny()
            }

            override fun onGeolocationPermissionsShowPrompt(
                origin: String?,
                callback: GeolocationPermissions.Callback?
            ) {
                callback?.invoke(origin, false, false)
            }
        }
    }

    private fun handleRenderProcessGone(didCrash: Boolean) {
        isBackgroundPreloading = false
        val failingUrl = _uiState.value.currentUrl
        disposeWebViewInstance()
        _isScrolledDownFlow.value = false
        showHeader()

        // If Android reclaimed the renderer (didCrash == false) or the eShop tab is not visible,
        // recover silently without displaying an error wall.
        if (!didCrash || !isTabActive) {
            _progressFlow.value = 100
            _uiState.update {
                it.copy(
                    isLoading = false,
                    canGoBack = false,
                    canGoForward = false,
                    errorState = WebViewErrorState.None,
                    webViewGeneration = it.webViewGeneration + 1
                )
            }
            return
        }

        consecutiveRenderCrashes += 1
        if (consecutiveRenderCrashes == 1) {
            // Seamlessly auto-recover once using software fallback before surfacing an error screen.
            _progressFlow.value = 15
            _uiState.update {
                it.copy(
                    isLoading = true,
                    canGoBack = false,
                    canGoForward = false,
                    errorState = WebViewErrorState.None,
                    webViewGeneration = it.webViewGeneration + 1
                )
            }
            return
        }

        _progressFlow.value = 100
        _uiState.update {
            it.copy(
                isLoading = false,
                canGoBack = false,
                canGoForward = false,
                errorState = WebViewErrorState.RendererCrashed(failingUrl = failingUrl),
                webViewGeneration = it.webViewGeneration + 1
            )
        }
    }

    private fun loadUrlInternal(view: WebView, url: String) {
        if (!UrlSafetyValidator.isTrustedEShopUrl(url)) {
            isBackgroundPreloading = false
            onExternalLinkMessage(true)
            return
        }
        if (!isNetworkAvailable()) {
            isBackgroundPreloading = false
            val cached = offlineCache.getCachedPage(url, _uiState.value.activeCurrency)
            if (cached != null) {
                view.settings.cacheMode = WebSettings.LOAD_CACHE_ONLY
                _progressFlow.value = 35
                _uiState.update {
                    it.copy(
                        currentUrl = cached.url,
                        pageTitle = cached.title,
                        pageContext = UrlSafetyValidator.detectPageContext(cached.url),
                        currentGameSlug = cached.slug,
                        isLoading = true,
                        isViewingOfflineCache = true,
                        offlineCachedAt = cached.savedAt,
                        errorState = WebViewErrorState.None
                    )
                }
                view.loadUrl(cached.url)
                return
            }
            _progressFlow.value = 100
            _uiState.update {
                it.copy(
                    currentUrl = url,
                    isLoading = false,
                    isViewingOfflineCache = false,
                    offlineCachedAt = null,
                    errorState = WebViewErrorState.NetworkError(
                        errorCode = -2,
                        description = "No internet connection",
                        failingUrl = url
                    )
                )
            }
            return
        }
        view.settings.cacheMode = WebSettings.LOAD_DEFAULT
        _uiState.update {
            it.copy(
                isViewingOfflineCache = false,
                offlineCachedAt = null
            )
        }
        view.loadUrl(url)
    }

    /**
     * Syncs the user's preferred currency from Settings. Reloads eShop-Prices with the new
     * currency parameter only when the user actually changes currency, never on routine tab switches.
     */
    fun onCurrencyPreferenceChanged(currency: SupportedCurrency) {
        if (_uiState.value.activeCurrency != currency) {
            _uiState.update { it.copy(activeCurrency = currency) }
        }
        val view = webView ?: return
        if (lastLoadedCurrency != null && lastLoadedCurrency != currency) {
            lastLoadedCurrency = currency
            val url = currency.buildEShopPricesHomeUrl()
            _progressFlow.value = 10
            _uiState.update {
                it.copy(
                    currentUrl = url,
                    isLoading = true,
                    errorState = WebViewErrorState.None
                )
            }
            loadUrlInternal(view, url)
        }
    }

    /**
     * Loads a trusted eShop-Prices URL inside the WebView, or opens a safe external URL in browser.
     */
    fun openUrl(rawUrl: String, fallbackCurrency: SupportedCurrency) {
        val uri = runCatching { Uri.parse(rawUrl.trim()) }.getOrNull()
        if (UrlSafetyValidator.isTrustedEShopOrigin(uri)) {
            isBackgroundPreloading = false
            val view = getOrCreateWebView(fallbackCurrency)
            _progressFlow.value = 10
            _uiState.update {
                it.copy(
                    currentUrl = rawUrl.trim(),
                    isLoading = true,
                    errorState = WebViewErrorState.None
                )
            }
            loadUrlInternal(view, rawUrl.trim())
        } else if (UrlSafetyValidator.isSafeExternalUri(uri)) {
            openExternalUri(uri!!)
        } else {
            onExternalLinkMessage(true)
        }
    }

    fun loadEShopHome(currency: SupportedCurrency) {
        isBackgroundPreloading = false
        val view = getOrCreateWebView(currency)
        lastLoadedCurrency = currency
        val homeUrl = currency.buildEShopPricesHomeUrl()
        _progressFlow.value = 10
        _uiState.update {
            it.copy(
                currentUrl = homeUrl,
                activeCurrency = currency,
                isLoading = true,
                errorState = WebViewErrorState.None
            )
        }
        loadUrlInternal(view, homeUrl)
    }

    fun openSection(section: com.example.domain.EShopSection, currency: SupportedCurrency) {
        isBackgroundPreloading = false
        val view = getOrCreateWebView(currency)
        lastLoadedCurrency = currency
        val targetUrl = section.buildUrl(currency)
        _progressFlow.value = 10
        _uiState.update {
            it.copy(
                currentUrl = targetUrl,
                activeCurrency = currency,
                isLoading = true,
                errorState = WebViewErrorState.None
            )
        }
        loadUrlInternal(view, targetUrl)
    }

    fun searchEShop(query: String, currency: SupportedCurrency) {
        isBackgroundPreloading = false
        val view = getOrCreateWebView(currency)
        lastLoadedCurrency = currency
        val searchUrl = UrlSafetyValidator.buildEShopSearchUrl(query, currency)
        _progressFlow.value = 10
        _uiState.update {
            it.copy(
                currentUrl = searchUrl,
                activeCurrency = currency,
                isLoading = true,
                errorState = WebViewErrorState.None
            )
        }
        loadUrlInternal(view, searchUrl)
    }

    fun scrollToTop() {
        webView?.scrollTo(0, 0)
        _isScrolledDownFlow.value = false
        showHeader()
    }

    fun clearCache() {
        webView?.clearCache(true)
        offlineCache.clearAll()
    }

    fun openCachedOfflinePage(page: CachedProductPage, fallbackCurrency: SupportedCurrency) {
        showHeader()
        openUrl(page.url, fallbackCurrency)
    }

    fun reload() {
        showHeader()
        val state = _uiState.value
        val hadError = state.errorState != WebViewErrorState.None
        if (state.errorState is WebViewErrorState.RendererCrashed) {
            consecutiveRenderCrashes = 0
        }
        val current = state.currentUrl.takeIf { UrlSafetyValidator.isTrustedEShopUrl(it) }
            ?: state.activeCurrency.buildEShopPricesHomeUrl()

        if (!isNetworkAvailable()) {
            val cached = offlineCache.getCachedPage(current, state.activeCurrency)
            if (cached != null) {
                val view = getOrCreateWebView(state.activeCurrency, loadInitialUrlNow = false)
                loadUrlInternal(view, cached.url)
                return
            }
            _progressFlow.value = 100
            _uiState.update {
                it.copy(
                    isLoading = false,
                    isViewingOfflineCache = false,
                    offlineCachedAt = null,
                    errorState = WebViewErrorState.NetworkError(
                        errorCode = -2,
                        description = "No internet connection",
                        failingUrl = current
                    )
                )
            }
            return
        }

        _progressFlow.value = 10
        _uiState.update {
            it.copy(
                currentUrl = current,
                isLoading = true,
                isViewingOfflineCache = false,
                offlineCachedAt = null,
                errorState = WebViewErrorState.None
            )
        }

        val existing = webView
        if (existing == null) {
            // Recreate WebView after renderer recovery and trigger Compose remount.
            getOrCreateWebView(state.activeCurrency)
            _uiState.update { it.copy(webViewGeneration = it.webViewGeneration + 1) }
            return
        }

        existing.settings.cacheMode = WebSettings.LOAD_DEFAULT
        if (hadError || state.isViewingOfflineCache || existing.url.isNullOrBlank() || existing.url == "about:blank") {
            existing.loadUrl(current)
        } else {
            existing.reload()
        }
    }

    fun goBack(): Boolean {
        val view = webView ?: return false
        return if (view.canGoBack()) {
            _uiState.update { it.copy(errorState = WebViewErrorState.None) }
            view.goBack()
            true
        } else {
            false
        }
    }

    fun goForward() {
        val view = webView ?: return
        if (view.canGoForward()) {
            _uiState.update { it.copy(errorState = WebViewErrorState.None) }
            view.goForward()
        }
    }

    fun setTextZoomPercent(percent: Int) {
        val clamped = percent.coerceIn(75, 150)
        _uiState.update { it.copy(textZoomPercent = clamped) }
        webView?.settings?.textZoom = clamped
    }

    fun findInPage(query: String) {
        val view = webView ?: return
        val clean = query.trim()
        if (clean.isEmpty()) {
            clearFindInPage()
        } else {
            view.findAllAsync(clean)
        }
    }

    fun findNextMatch(forward: Boolean) {
        webView?.findNext(forward)
    }

    fun clearFindInPage() {
        webView?.clearMatches()
        _uiState.update {
            it.copy(findActiveMatchIndex = 0, findTotalMatches = 0)
        }
    }

    /**
     * Reads the native Chromium back/forward navigation stack for this session
     * so users can hop quickly between recently compared eShop pages.
     */
    fun getSessionHistory(maxItems: Int = 6): List<EShopSessionHistoryEntry> {
        val list = runCatching { webView?.copyBackForwardList() }.getOrNull() ?: return emptyList()
        if (list.size == 0) return emptyList()
        val currentIdx = list.currentIndex
        val seenUrls = LinkedHashSet<String>()
        val results = mutableListOf<EShopSessionHistoryEntry>()
        for (i in list.size - 1 downTo 0) {
            val item = list.getItemAtIndex(i) ?: continue
            val url = item.url?.trim().orEmpty()
            if (url.isEmpty() || !UrlSafetyValidator.isTrustedEShopUrl(url)) continue
            val rawTitle = item.title?.trim().orEmpty()
            if (EShopSessionBridge.isCloudflareChallengePage(url, rawTitle)) continue
            if (!seenUrls.add(url)) continue
            val cleanTitle = rawTitle
                .replace(" - eShop-Prices", "", ignoreCase = true)
                .replace(" | eShop-Prices", "", ignoreCase = true)
                .trim()
                .ifBlank { UrlSafetyValidator.extractEShopGameSlug(url)?.replace('-', ' ') ?: "eShop-Prices" }
            results.add(
                EShopSessionHistoryEntry(
                    title = cleanTitle,
                    url = url,
                    isCurrent = i == currentIdx
                )
            )
            if (results.size >= maxItems) break
        }
        return results
    }

    fun openCurrentInCustomTab(toolbarColorArgb: Int, isDarkTheme: Boolean): Boolean {
        val targetUrl = _uiState.value.currentUrl.takeIf {
            UrlSafetyValidator.isTrustedEShopUrl(it)
        } ?: _uiState.value.activeCurrency.buildEShopPricesHomeUrl()
        val launched = EShopCustomTabLauncher.launch(
            context = context,
            rawUrl = targetUrl,
            toolbarColor = toolbarColorArgb,
            isDarkTheme = isDarkTheme
        )
        if (!launched) {
            openCurrentInExternalBrowser()
        }
        return launched
    }

    fun openCurrentInExternalBrowser() {
        val uri = runCatching { Uri.parse(_uiState.value.currentUrl) }.getOrNull()
        if (UrlSafetyValidator.isSafeExternalUri(uri)) {
            openExternalUri(uri!!)
        } else {
            onExternalLinkMessage(true)
        }
    }

    private fun openExternalUri(uri: Uri) {
        if (!UrlSafetyValidator.isSafeExternalUri(uri)) {
            onExternalLinkMessage(true)
            return
        }
        val intent = Intent(Intent.ACTION_VIEW, uri).apply {
            addCategory(Intent.CATEGORY_BROWSABLE)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val launched = runCatching {
            context.startActivity(intent)
            true
        }.getOrDefault(false)
        onExternalLinkMessage(!launched)
    }

    /**
     * Pauses WebView rendering/timers when hidden behind another tab without destroying
     * DOM state or scroll position — saving CPU, GPU, and battery.
     * Never pauses mid-verification while Cloudflare Turnstile is completing.
     */
    fun setTabActive(active: Boolean) {
        if (active) {
            isBackgroundPreloading = false
            val existing = webView
            if (existing != null && !hasInitializedInitialUrl) {
                loadInitialPageIfNeeded(existing, _uiState.value.activeCurrency)
            }
        }
        if (isTabActive == active) {
            syncWebViewActiveState()
            return
        }
        isTabActive = active
        syncWebViewActiveState()
    }

    fun onResume() {
        isActivityResumed = true
        syncWebViewActiveState()
    }

    fun onPause() {
        isActivityResumed = false
        syncWebViewActiveState()
    }

    private fun syncWebViewActiveState() {
        val view = webView ?: return
        val keepAliveForChallenge = _uiState.value.isSecurityVerification
        val shouldRun = isActivityResumed && (isTabActive || isBackgroundPreloading || keepAliveForChallenge)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            when {
                shouldRun -> view.setRendererPriorityPolicy(WebView.RENDERER_PRIORITY_IMPORTANT, false)
                isActivityResumed -> view.setRendererPriorityPolicy(WebView.RENDERER_PRIORITY_BOUND, false)
                else -> view.setRendererPriorityPolicy(WebView.RENDERER_PRIORITY_BOUND, true)
            }
        }
        if (shouldRun) {
            view.onResume()
        } else {
            view.onPause()
        }
    }

    private fun isLowRamDevice(): Boolean {
        val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        return activityManager?.isLowRamDevice == true
    }

    private fun flushCookiesAsync() {
        cookieFlushExecutor.execute {
            runCatching { CookieManager.getInstance().flush() }
        }
    }

    private fun disposeWebViewInstance() {
        webView?.let { view ->
            runCatching { view.setOnScrollChangeListener(null) }
            (view.parent as? ViewGroup)?.removeView(view)
            runCatching { view.stopLoading() }
            runCatching { view.webViewClient = WebViewClient() }
            view.webChromeClient = null
            runCatching { view.destroy() }
        }
        webView = null
        hasInitializedInitialUrl = false
    }

    fun destroy() {
        if (networkCallbackRegistered) {
            runCatching { connectivityManager?.unregisterNetworkCallback(networkCallback) }
            networkCallbackRegistered = false
        }
        offlineCache.close()
        disposeWebViewInstance()
    }

    private fun isNetworkAvailable(): Boolean {
        return if (networkCallbackRegistered) isOnlineCached else queryNetworkAvailable()
    }

    private fun queryNetworkAvailable(): Boolean {
        val manager = connectivityManager ?: return true
        val activeNetwork = manager.activeNetwork ?: return false
        val capabilities = manager.getNetworkCapabilities(activeNetwork) ?: return false
        return capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    companion object {
        private const val SCROLL_TOP_THRESHOLD_PX = 420
        private val cookieFlushExecutor = Executors.newSingleThreadExecutor()

        internal fun isVirtualizedGpuEnvironment(): Boolean {
            val fingerprint = Build.FINGERPRINT?.lowercase(Locale.ROOT).orEmpty()
            val hardware = Build.HARDWARE?.lowercase(Locale.ROOT).orEmpty()
            val board = Build.BOARD?.lowercase(Locale.ROOT).orEmpty()
            val manufacturer = Build.MANUFACTURER?.lowercase(Locale.ROOT).orEmpty()
            val model = Build.MODEL?.lowercase(Locale.ROOT).orEmpty()
            val product = Build.PRODUCT?.lowercase(Locale.ROOT).orEmpty()
            val brand = Build.BRAND?.lowercase(Locale.ROOT).orEmpty()
            val device = Build.DEVICE?.lowercase(Locale.ROOT).orEmpty()
            return fingerprint.startsWith("generic") ||
                fingerprint.startsWith("unknown") ||
                fingerprint.contains("emulator") ||
                fingerprint.contains("cuttlefish") ||
                fingerprint.contains("vsoc") ||
                fingerprint.contains("sdk_gphone") ||
                fingerprint.contains("gce") ||
                fingerprint.contains("cf_x86") ||
                fingerprint.contains("cf_arm") ||
                hardware.contains("goldfish") ||
                hardware.contains("ranchu") ||
                hardware.contains("cuttlefish") ||
                hardware.contains("vsoc") ||
                hardware.contains("virtio") ||
                hardware.contains("crosvm") ||
                hardware.contains("gce") ||
                hardware.contains("qemu") ||
                hardware.contains("vbox") ||
                board.contains("goldfish") ||
                board.contains("ranchu") ||
                board.contains("cuttlefish") ||
                board.contains("vsoc") ||
                board.contains("crosvm") ||
                board.contains("gce") ||
                manufacturer.contains("genymotion") ||
                model.contains("emulator") ||
                model.contains("google_sdk") ||
                model.contains("android sdk built for") ||
                model.contains("cuttlefish") ||
                model.contains("sdk_gphone") ||
                model.contains("android_x86") ||
                product.contains("sdk_gphone") ||
                product.contains("google_sdk") ||
                product.contains("sdk_x86") ||
                product.contains("aosp_cf") ||
                product.contains("cf_x86") ||
                product.contains("cf_arm") ||
                product.contains("vsoc") ||
                product.contains("gce") ||
                product.contains("emulator") ||
                product.contains("simulator") ||
                device.contains("vsoc") ||
                device.contains("cf_x86") ||
                device.contains("cf_arm") ||
                device.contains("emu") ||
                (brand.startsWith("generic") && device.startsWith("generic"))
        }
    }
}
