package com.example.domain

import android.net.Uri
import java.net.URI
import java.net.URLEncoder
import java.util.Locale

/**
 * Centralizes URL validation, safe query encoding, origin boundary rules, and URL-based
 * page context detection for eShop Radar (pure URL inspection, zero DOM scraping).
 *
 * Security defenses:
 * - Rejects control characters (CR/LF/NUL) and embedded user-info authority spoofing (`user@host`).
 * - Enforces HTTPS-only standard port (443) for trusted eShop-Prices origin checks.
 * - Blocks loopback, private RFC1918, link-local, and internal hostnames in external/user URLs.
 */
object UrlSafetyValidator {

    private const val PRIMARY_HOST = "eshop-prices.com"
    private val ALLOWED_WEBVIEW_SCHEMES = setOf("https")
    private val ALLOWED_EXTERNAL_SCHEMES = setOf("https", "http")
    private val RESERVED_GAME_SEGMENTS = setOf("on-sale", "popular", "new", "upcoming", "free")
    private val IPV4_REGEX = Regex("""^(\d{1,3})\.(\d{1,3})\.(\d{1,3})\.(\d{1,3})$""")

    fun isTrustedEShopOrigin(uri: Uri?): Boolean {
        if (uri == null) return false
        return isTrustedEShopUrl(uri.toString())
    }

    fun isTrustedEShopUrl(url: String?): Boolean {
        val parsed = parseJavaUri(url) ?: return false
        val scheme = parsed.scheme?.lowercase(Locale.ROOT) ?: return false
        if (scheme !in ALLOWED_WEBVIEW_SCHEMES) return false
        if (!parsed.rawUserInfo.isNullOrEmpty()) return false
        if (parsed.port != -1 && parsed.port != 443) return false
        val host = parsed.host?.lowercase(Locale.ROOT)?.removeSuffix(".") ?: return false
        if (host.isEmpty()) return false
        return host == PRIMARY_HOST || host.endsWith(".$PRIMARY_HOST")
    }

    fun isSafeExternalUri(uri: Uri?): Boolean {
        if (uri == null) return false
        return isSafeExternalUrl(uri.toString())
    }

    fun isSafeExternalUrl(url: String?): Boolean {
        val parsed = parseJavaUri(url) ?: return false
        val scheme = parsed.scheme?.lowercase(Locale.ROOT) ?: return false
        if (scheme !in ALLOWED_EXTERNAL_SCHEMES) return false
        if (!parsed.rawUserInfo.isNullOrEmpty()) return false
        val host = parsed.host?.lowercase(Locale.ROOT)?.removeSuffix(".") ?: return false
        if (host.isBlank() || isPrivateOrLoopbackHost(host)) return false
        return true
    }

    fun isValidOptionalUserUrl(rawUrl: String): Boolean {
        val trimmed = rawUrl.trim()
        if (trimmed.isEmpty()) return true
        return isSafeExternalUrl(trimmed)
    }

    fun normalizeOptionalUrl(rawUrl: String): String? {
        val trimmed = rawUrl.trim()
        return trimmed.ifEmpty { null }
    }

    /**
     * Builds a safely URL-encoded live eShop-Prices search URL for the user's query and currency.
     */
    fun buildEShopSearchUrl(query: String, currency: SupportedCurrency): String {
        val trimmed = query.trim().take(120)
        if (trimmed.isEmpty()) return currency.buildEShopPricesHomeUrl()
        val encoded = URLEncoder.encode(trimmed, Charsets.UTF_8.name())
        return "https://eshop-prices.com/games?q=$encoded&currency=${currency.code}"
    }

    /**
     * Detects which section of eShop-Prices is currently open purely from the URL path and query.
     */
    fun detectPageContext(url: String?): EShopPageContext {
        if (!isTrustedEShopUrl(url)) return EShopPageContext.OTHER
        val parsed = parseJavaUri(url) ?: return EShopPageContext.OTHER
        val path = parsed.path?.trimEnd('/').orEmpty().lowercase(Locale.ROOT)
        val query = parsed.rawQuery.orEmpty()

        return when {
            path.isEmpty() || path == "/" -> EShopPageContext.HOME
            path == "/games/on-sale" -> EShopPageContext.ON_SALE
            path == "/games/popular" -> EShopPageContext.POPULAR
            path == "/games/new" -> EShopPageContext.NEW_RELEASES
            path == "/prices" -> EShopPageContext.ALL_PRICES
            path == "/games" && query.contains("q=", ignoreCase = true) -> EShopPageContext.SEARCH
            extractEShopGameSlug(url) != null -> EShopPageContext.GAME_DETAIL
            else -> EShopPageContext.OTHER
        }
    }

    /**
     * Extracts an individual game slug (e.g. /games/123-hades -> 123-hades), excluding listing paths
     * like /games/on-sale, /games/popular, and /games/new.
     */
    fun extractEShopGameSlug(url: String?): String? {
        if (!isTrustedEShopUrl(url)) return null
        val parsed = parseJavaUri(url) ?: return null
        val segments = parsed.path
            ?.split('/')
            ?.filter { it.isNotBlank() }
            .orEmpty()
        val gamesIndex = segments.indexOf("games")
        if (gamesIndex >= 0 && gamesIndex + 1 < segments.size) {
            val candidate = segments[gamesIndex + 1]
            if (candidate.isNotBlank() &&
                candidate.length <= 160 &&
                candidate.lowercase(Locale.ROOT) !in RESERVED_GAME_SEGMENTS
            ) {
                return candidate
            }
        }
        return null
    }

    fun isEShopGameDetailUrl(url: String?): Boolean = extractEShopGameSlug(url) != null

    /**
     * Builds a strictly validated HTTPS game URL for background price checking in the user's currency.
     * Rejects non-eShop hosts and non-game URLs to prevent SSRF or wasted requests.
     */
    fun buildCanonicalGamePriceUrl(rawUrl: String?, currency: SupportedCurrency): String? {
        val slug = extractEShopGameSlug(rawUrl) ?: return null
        if (!slug.all { it.isLetterOrDigit() || it == '-' || it == '_' }) return null
        return "https://$PRIMARY_HOST/games/$slug?currency=${currency.code}"
    }

    /**
     * Parses an optional user target price string (supports comma or dot decimal separators).
     */
    fun parseOptionalTargetPrice(raw: String): Double? {
        val normalized = raw.trim().replace(',', '.')
        if (normalized.isEmpty()) return null
        val parsed = normalized.toDoubleOrNull() ?: return null
        return parsed.takeIf { it > 0.0 && it.isFinite() }
    }

    fun isValidOptionalTargetPrice(raw: String): Boolean {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return true
        return parseOptionalTargetPrice(trimmed) != null
    }

    fun isPrivateOrLoopbackHost(rawHost: String): Boolean {
        val host = rawHost.trim().lowercase(Locale.ROOT).removePrefix("[").removeSuffix("]")
        if (host.isEmpty()) return true
        if (host == "localhost" ||
            host.endsWith(".localhost") ||
            host.endsWith(".local") ||
            host.endsWith(".internal") ||
            host == "0.0.0.0" ||
            host == "::" ||
            host == "::1" ||
            host.startsWith("fe80:") ||
            host.startsWith("fc") && host.contains(':') ||
            host.startsWith("fd") && host.contains(':') ||
            host.startsWith("::ffff:")
        ) {
            return true
        }
        val ipv4Match = IPV4_REGEX.matchEntire(host)
        if (ipv4Match != null) {
            val o1 = ipv4Match.groupValues[1].toIntOrNull() ?: return true
            val o2 = ipv4Match.groupValues[2].toIntOrNull() ?: return true
            val o3 = ipv4Match.groupValues[3].toIntOrNull() ?: return true
            val o4 = ipv4Match.groupValues[4].toIntOrNull() ?: return true
            if (o1 > 255 || o2 > 255 || o3 > 255 || o4 > 255) return true
            return o1 == 0 ||
                o1 == 10 ||
                o1 == 127 ||
                (o1 == 169 && o2 == 254) ||
                (o1 == 172 && o2 in 16..31) ||
                (o1 == 192 && o2 == 168) ||
                (o1 == 100 && o2 in 64..127)
        }
        return false
    }

    fun sanitizeHttpHeaderValue(value: String?): String? {
        if (value.isNullOrBlank()) return null
        val trimmed = value.trim()
        if (trimmed.length > 512) return null
        if (trimmed.any { it == '\r' || it == '\n' || it == '\u0000' || it.code < 0x20 }) {
            return null
        }
        return trimmed
    }

    private fun parseJavaUri(raw: String?): URI? {
        if (raw.isNullOrBlank()) return null
        val trimmed = raw.trim()
        if (trimmed.length > 2048) return null
        if (trimmed.any { it.code < 0x20 || it.code == 0x7F }) return null
        return runCatching { URI(trimmed) }.getOrNull()
    }
}
