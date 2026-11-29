package com.example.webview

import android.net.Uri
import android.webkit.CookieManager
import com.example.domain.UrlSafetyValidator
import java.util.Locale

/**
 * Coordinates legitimate browser session continuity between the eShop WebView and the
 * lightweight eShop-Prices price fetcher so Cloudflare security verification stays
 * verified once completed rather than re-triggering repeatedly.
 *
 * Security guarantees:
 * - Never sends or reads cookies for any origin outside trusted eShop-Prices hosts.
 * - Preserves the genuine Android Chromium version in the User-Agent while removing only
 *   the embedded `; wv` WebView token that triggers unnecessary bot scoring.
 */
object EShopSessionBridge {

    private const val ESHOP_ORIGIN = "https://eshop-prices.com"
    private const val FALLBACK_MOBILE_CHROME_UA =
        "Mozilla/5.0 (Linux; Android 14; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"

    @Volatile
    private var resolvedUserAgent: String = FALLBACK_MOBILE_CHROME_UA

    fun normalizeChromeUserAgent(rawUserAgent: String?): String {
        val trimmed = rawUserAgent?.trim().orEmpty()
        if (trimmed.isEmpty()) return FALLBACK_MOBILE_CHROME_UA
        return trimmed
            .replace("; wv)", ")")
            .replace("; wv;", ";")
            .replace(" wv)", ")")
            .replace(Regex("\\s{2,}"), " ")
            .trim()
    }

    fun registerWebViewUserAgent(rawUserAgent: String?): String {
        val normalized = normalizeChromeUserAgent(rawUserAgent)
        resolvedUserAgent = normalized
        return normalized
    }

    fun resolveUserAgent(): String = resolvedUserAgent

    /**
     * Returns CookieManager cookies ONLY for verified eShop-Prices URLs.
     * Safe to invoke in pure JVM unit tests (returns null if Android WebView CookieManager is unavailable).
     */
    fun getTrustedEShopCookieHeader(url: String): String? {
        if (!UrlSafetyValidator.isTrustedEShopUrl(url)) return null
        return runCatching {
            CookieManager.getInstance().getCookie(url)?.takeIf { it.isNotBlank() }
        }.getOrNull()
    }

    /**
     * Checks whether the WebView already holds a Cloudflare `cf_clearance` session cookie
     * for eShop-Prices so background preloading only fires network traffic when verified.
     */
    fun hasCloudflareClearanceCookie(): Boolean {
        val cookies = getTrustedEShopCookieHeader(ESHOP_ORIGIN) ?: return false
        return cookies.contains("cf_clearance=", ignoreCase = true)
    }

    /**
     * Allows Cloudflare Turnstile verification iframes/redirects to complete inside WebView
     * instead of getting booted out to an external browser.
     */
    fun isCloudflareChallengeHost(uri: Uri?): Boolean {
        if (uri == null || !uri.scheme.equals("https", ignoreCase = true)) return false
        val host = uri.host?.lowercase(Locale.ROOT) ?: return false
        return host == "challenges.cloudflare.com"
    }

    /**
     * Detects Cloudflare interstitial verification screens so the app never pauses JS timers
     * mid-verification and never pollutes Recently Viewed with "Just a moment...".
     */
    fun isCloudflareChallengePage(url: String?, title: String?): Boolean {
        val lowerUrl = url?.lowercase(Locale.ROOT).orEmpty()
        if (lowerUrl.contains("/cdn-cgi/challenge") || lowerUrl.contains("__cf_chl_")) {
            return true
        }
        val lowerTitle = title?.trim()?.lowercase(Locale.ROOT).orEmpty()
        return lowerTitle == "just a moment..." ||
            lowerTitle.startsWith("just a moment") ||
            lowerTitle.startsWith("attention required") ||
            lowerTitle.startsWith("bir dakika") ||
            lowerTitle.contains("security verification") ||
            lowerTitle.contains("checking your browser")
    }
}
