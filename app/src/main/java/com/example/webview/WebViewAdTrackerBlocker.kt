package com.example.webview

import android.net.Uri
import android.webkit.WebResourceResponse
import com.example.domain.UrlSafetyValidator
import java.io.ByteArrayInputStream
import java.util.Locale

/**
 * Lightweight, O(domain-labels) third-party ad and tracker network blocker for the eShop WebView.
 *
 * Guarantees:
 * - Never blocks main-frame navigations.
 * - Never blocks first-party eShop-Prices hosts, Nintendo artwork CDNs, or core static CDNs.
 * - Zero regex allocation per sub-resource request.
 * - Returns an immediate empty 200 response so Chromium never stalls on slow ad scripts.
 */
object WebViewAdTrackerBlocker {

    private val EMPTY_BYTES = ByteArray(0)

    private val PROTECTED_HOST_SUFFIXES: Set<String> = hashSetOf(
        "eshop-prices.com",
        "nintendo.com",
        "nintendo.net",
        "nintendo.co.uk",
        "nintendo.co.jp",
        "nintendo.eu",
        "cloudfront.net",
        "cloudflare.com",
        "challenges.cloudflare.com",
        "cloudflare.net",
        "cdnjs.cloudflare.com",
        "hcaptcha.com",
        "recaptcha.net",
        "gstatic.com",
        "fonts.googleapis.com",
        "fonts.gstatic.com",
        "jsdelivr.net",
        "unpkg.com"
    )

    private val BLOCKED_AD_TRACKER_DOMAINS: Set<String> = hashSetOf(
        // Google Ads, DoubleClick & Analytics
        "doubleclick.net",
        "googlesyndication.com",
        "googleadservices.com",
        "adservice.google.com",
        "google-analytics.com",
        "googletagmanager.com",
        "googletagservices.com",
        "fundingchoicesmessages.google.com",
        "imasdk.googleapis.com",
        // Programmatic ad networks & header bidding
        "amazon-adsystem.com",
        "criteo.com",
        "criteo.net",
        "pubmatic.com",
        "rubiconproject.com",
        "openx.net",
        "adnxs.com",
        "casalemedia.com",
        "indexww.com",
        "taboola.com",
        "outbrain.com",
        "mediavine.com",
        "adthrive.com",
        "ezoic.net",
        "ezojs.com",
        "ezodn.com",
        "nitropay.com",
        "ncag.net",
        "playwire.com",
        "intergient.com",
        "btloader.com",
        "bidswitch.net",
        "sharethrough.com",
        "33across.com",
        "triplelift.com",
        "smartadserver.com",
        "yieldmo.com",
        "lijit.com",
        "gumgum.com",
        "sonobi.com",
        "spotxchange.com",
        "springserve.com",
        "teads.tv",
        "mgid.com",
        "revcontent.com",
        "adform.net",
        "adroll.com",
        "serving-sys.com",
        "flashtalking.com",
        "zemanta.com",
        "onetag-sys.com",
        "prebid.org",
        "adsrvr.org",
        "simpli.fi",
        "dotomi.com",
        "turn.com",
        "tapad.com",
        "media.net",
        "contextweb.com",
        "pulsepoint.com",
        "undertone.com",
        "kargo.com",
        "inmobi.com",
        "vungle.com",
        "applovin.com",
        "unityads.unity3d.com",
        // Trackers, behavioral analytics, pixels & telemetry
        "adsafeprotected.com",
        "moatads.com",
        "quantserve.com",
        "scorecardresearch.com",
        "hotjar.com",
        "clarity.ms",
        "segment.io",
        "segment.com",
        "mixpanel.com",
        "amplitude.com",
        "facebook.net",
        "ads-twitter.com",
        "analytics.tiktok.com",
        "snap.licdn.com",
        "rlcdn.com",
        "id5-sync.com",
        "crwdcntrl.net",
        "demdex.net",
        "omtrdc.net",
        "bluekai.com",
        "krxd.net",
        "confiant-integrations.net",
        "geoedge.be",
        "newrelic.com",
        "nr-data.net",
        "bugsnag.com",
        "sentry.io",
        "fullstory.com",
        "mouseflow.com",
        "crazyegg.com",
        "chartbeat.com",
        "chartbeat.net",
        "parsely.com",
        "branch.io",
        "appsflyer.com",
        "adjust.com",
        "kochava.com"
    )

    /**
     * Pure JVM helper for determining whether a sub-resource host belongs to a blocked
     * third-party ad or tracker domain. Never blocks first-party eShop-Prices or protected CDNs.
     */
    fun shouldBlockHost(rawHost: String?): Boolean {
        val host = rawHost?.trim()?.lowercase(Locale.ROOT)?.removeSuffix(".") ?: return false
        if (host.isEmpty()) return false
        if (matchesSuffixSet(host, PROTECTED_HOST_SUFFIXES)) return false
        return matchesSuffixSet(host, BLOCKED_AD_TRACKER_DOMAINS)
    }

    fun shouldBlockSubresource(uri: Uri?, isMainFrame: Boolean): Boolean {
        if (isMainFrame || uri == null) return false
        if (UrlSafetyValidator.isTrustedEShopOrigin(uri)) return false
        return shouldBlockHost(uri.host)
    }

    fun createEmptyBlockedResponse(): WebResourceResponse = WebResourceResponse(
        "text/plain",
        "utf-8",
        ByteArrayInputStream(EMPTY_BYTES)
    )

    private fun matchesSuffixSet(host: String, domainSet: Set<String>): Boolean {
        if (host in domainSet) return true
        var dotIndex = host.indexOf('.')
        while (dotIndex != -1 && dotIndex + 1 < host.length) {
            val suffix = host.substring(dotIndex + 1)
            if (suffix in domainSet) return true
            dotIndex = host.indexOf('.', dotIndex + 1)
        }
        return false
    }
}
