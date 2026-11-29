package com.example.webview

import android.net.Uri
import android.webkit.CookieManager
import com.example.domain.UrlSafetyValidator
import java.util.Locale

/**
 * Coordinates legitimate browser session continuity for eShop-Prices inside Android WebView.
 *
 * Anti-bot compatibility guarantees:
 * - Preserves the genuine, unmodified Chromium WebView User-Agent so `User-Agent`, `Sec-CH-UA`
 *   client hints, and `navigator.userAgentData` stay 100% consistent (spoofing UA without matching
 *   Sec-CH-UA causes Cloudflare Turnstile to loop repeatedly).
 * - Never reads or exposes cookies outside trusted eShop-Prices HTTPS origins.
 * - Allows all Cloudflare Turnstile challenge hosts to complete smoothly inside the WebView.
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

    /**
     * Records the authentic WebView User-Agent without mutating it so Chromium Client Hints
     * (`Sec-CH-UA`) and the HTTP `User-Agent` header stay strictly consistent.
     */
    fun recordAuthenticWebViewUserAgent(rawUserAgent: String?): String {
        val trimmed = rawUserAgent?.trim().orEmpty()
        val authentic = trimmed.ifEmpty { FALLBACK_MOBILE_CHROME_UA }
        resolvedUserAgent = authentic
        return authentic
    }

    fun registerWebViewUserAgent(rawUserAgent: String?): String {
        val normalized = normalizeChromeUserAgent(rawUserAgent)
        resolvedUserAgent = normalized
        return normalized
    }

    fun resolveUserAgent(): String = resolvedUserAgent

    /**
     * Builds a clean desktop-mode User-Agent derived from the device's genuine Chromium version
     * when the user explicitly toggles Desktop View on eShop-Prices comparison tables.
     */
    fun buildDesktopUserAgent(rawUserAgent: String?): String {
        val chromeMatch = Regex("Chrome/[\\d.]+").find(rawUserAgent.orEmpty())?.value
            ?: "Chrome/131.0.0.0"
        return "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) $chromeMatch Safari/537.36"
    }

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
     * for eShop-Prices.
     */
    fun hasCloudflareClearanceCookie(): Boolean {
        val cookies = getTrustedEShopCookieHeader(ESHOP_ORIGIN) ?: return false
        return cookies.contains("cf_clearance=", ignoreCase = true)
    }

    /**
     * Allows Cloudflare Turnstile verification iframes and redirects to complete inside WebView
     * instead of getting booted out to an external browser.
     */
    fun isCloudflareChallengeHost(uri: Uri?): Boolean {
        if (uri == null || !uri.scheme.equals("https", ignoreCase = true)) return false
        val host = uri.host?.lowercase(Locale.ROOT)?.removeSuffix(".") ?: return false
        return host == "challenges.cloudflare.com" ||
            host.endsWith(".challenges.cloudflare.com") ||
            host == "cloudflare.com" ||
            host.endsWith(".cloudflare.com") ||
            host == "cloudflareinsights.com" ||
            host.endsWith(".cloudflareinsights.com")
    }

    /**
     * Detects Cloudflare interstitial verification screens so the app never pauses JS timers
     * or blocks subresources mid-verification, and never pollutes Recently Viewed with "Just a moment...".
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
            lowerTitle.contains("performing security") ||
            lowerTitle.contains("verify you are human") ||
            lowerTitle.contains("checking your browser")
    }
}
