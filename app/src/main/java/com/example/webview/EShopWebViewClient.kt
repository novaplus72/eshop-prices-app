package com.example.webview

import android.graphics.Bitmap
import android.net.Uri
import android.net.http.SslError
import android.os.Build
import android.webkit.RenderProcessGoneDetail
import android.webkit.SslErrorHandler
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.annotation.RequiresApi
import com.example.domain.UrlSafetyValidator
import com.example.domain.WebViewErrorState

/**
 * Hardened, performance-tuned WebViewClient for eShop-Prices:
 * - Preserves original eShop-Prices content without JS injection or DOM scraping.
 * - Blocks third-party ad/tracker sub-resources at the network layer when enabled (never main-frame or first-party).
 * - Signals [onPageCommitVisibleCallback] as soon as the first real visual frame paints for snappy UX.
 * - Strictly enforces HTTPS certificate validation (never calls handler.proceed()).
 * - Handles render-process termination gracefully so GPU/emulator issues never crash the app.
 * - Keeps trusted eShop-Prices origins inside WebView and routes external HTTP/HTTPS links safely
 *   to an external browser while blocking unsafe schemes.
 */
class EShopWebViewClient(
    private val onPageStartedCallback: (url: String) -> Unit,
    private val onPageFinishedCallback: (view: WebView, url: String) -> Unit,
    private val onMainFrameErrorCallback: (WebViewErrorState) -> Unit,
    private val onExternalLinkCallback: (Uri) -> Unit,
    private val onBlockedLinkCallback: (Uri?) -> Unit,
    private val onRenderProcessGoneCallback: (didCrash: Boolean) -> Unit = {},
    private val onPageCommitVisibleCallback: (view: WebView, url: String) -> Unit = { _, _ -> },
    private val isAdTrackerBlockerEnabled: () -> Boolean = { true },
    private val isSecurityVerificationActive: () -> Boolean = { false },
    private val onSubresourceBlockedCallback: () -> Unit = {},
    private val isOfflineModeProvider: () -> Boolean = { false },
    private val offlineMainFrameResponseProvider: (url: String) -> WebResourceResponse? = { null }
) : WebViewClient() {

    override fun shouldInterceptRequest(
        view: WebView?,
        request: WebResourceRequest?
    ): WebResourceResponse? {
        if (request != null) {
            val scheme = request.url?.scheme?.lowercase()
            if (scheme != null && scheme in BLOCKED_SUBRESOURCE_SCHEMES) {
                return WebViewAdTrackerBlocker.createEmptyBlockedResponse()
            }
            if (request.isForMainFrame && isOfflineModeProvider()) {
                val requestUrl = request.url?.toString()
                if (!requestUrl.isNullOrBlank()) {
                    val cachedResponse = offlineMainFrameResponseProvider(requestUrl)
                    if (cachedResponse != null) {
                        return cachedResponse
                    }
                }
            }
            if (isAdTrackerBlockerEnabled() &&
                !isSecurityVerificationActive() &&
                WebViewAdTrackerBlocker.shouldBlockSubresource(request.url, request.isForMainFrame)
            ) {
                onSubresourceBlockedCallback()
                return WebViewAdTrackerBlocker.createEmptyBlockedResponse()
            }
        }
        return super.shouldInterceptRequest(view, request)
    }

    companion object {
        private val BLOCKED_SUBRESOURCE_SCHEMES = setOf("file", "content", "javascript", "ftp")
    }

    override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
        val uri = request?.url ?: return true
        return handleUriNavigation(uri)
    }

    @Deprecated("Required for API 24 compatibility fallback")
    override fun shouldOverrideUrlLoading(view: WebView?, url: String?): Boolean {
        val uri = url?.let { runCatching { Uri.parse(it) }.getOrNull() } ?: return true
        return handleUriNavigation(uri)
    }

    private fun handleUriNavigation(uri: Uri): Boolean {
        return when {
            UrlSafetyValidator.isTrustedEShopOrigin(uri) ||
                EShopSessionBridge.isCloudflareChallengeHost(uri) -> {
                // Allow normal in-WebView navigation within eShop-Prices and Cloudflare verification.
                false
            }
            UrlSafetyValidator.isSafeExternalUri(uri) -> {
                // Route external links (such as Nintendo Store links) safely to the system browser.
                onExternalLinkCallback(uri)
                true
            }
            else -> {
                // Block unsupported or unsafe URI schemes (javascript:, file:, content:, intent:, etc.).
                onBlockedLinkCallback(uri)
                true
            }
        }
    }

    override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
        super.onPageStarted(view, url, favicon)
        if (!url.isNullOrBlank()) {
            onPageStartedCallback(url)
        }
    }

    override fun onPageCommitVisible(view: WebView?, url: String?) {
        super.onPageCommitVisible(view, url)
        if (view != null && !url.isNullOrBlank()) {
            onPageCommitVisibleCallback(view, url)
        }
    }

    override fun onPageFinished(view: WebView?, url: String?) {
        super.onPageFinished(view, url)
        if (view != null && !url.isNullOrBlank()) {
            onPageFinishedCallback(view, url)
        }
    }

    override fun onReceivedError(
        view: WebView?,
        request: WebResourceRequest?,
        error: WebResourceError?
    ) {
        super.onReceivedError(view, request, error)
        if (request?.isForMainFrame == true) {
            onMainFrameErrorCallback(
                WebViewErrorState.NetworkError(
                    errorCode = error?.errorCode ?: ERROR_UNKNOWN,
                    description = error?.description?.toString().orEmpty(),
                    failingUrl = request.url?.toString()
                )
            )
        }
    }

    override fun onReceivedSslError(
        view: WebView?,
        handler: SslErrorHandler?,
        error: SslError?
    ) {
        // Security requirement: NEVER bypass SSL certificate validation.
        handler?.cancel()
        onMainFrameErrorCallback(
            WebViewErrorState.SslSecurityError(failingUrl = error?.url)
        )
    }

    @RequiresApi(Build.VERSION_CODES.O)
    override fun onRenderProcessGone(
        view: WebView?,
        detail: RenderProcessGoneDetail?
    ): Boolean {
        // Return true so the host app survives renderer crashes (e.g., virtualized GPU/rendernode failures).
        onRenderProcessGoneCallback(detail?.didCrash() ?: true)
        return true
    }
}
