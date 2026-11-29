package com.example.notifications

import com.example.domain.SupportedCurrency
import com.example.domain.UrlSafetyValidator
import com.example.webview.EShopSessionBridge
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.zip.GZIPInputStream
import javax.net.ssl.HttpsURLConnection
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

sealed interface PriceFetchResult {
    data class Success(
        val price: Double,
        val currencyCode: String,
        val etag: String?,
        val lastModified: String?
    ) : PriceFetchResult

    data class NotModified(
        val etag: String?,
        val lastModified: String?
    ) : PriceFetchResult

    data class RateLimited(
        val retryAfterSeconds: Int?
    ) : PriceFetchResult

    data class Unavailable(
        val reason: String
    ) : PriceFetchResult
}

interface PriceFetcher {
    suspend fun fetchGamePrice(
        gameUrl: String,
        currency: SupportedCurrency,
        previousEtag: String?,
        previousLastModified: String?
    ): PriceFetchResult
}

/**
 * Lightweight, zero-WebView HTTPS price fetcher with conditional ETag / Last-Modified caching,
 * GZIP decompression, strict byte cap, tight timeouts, and trusted-origin redirect validation.
 */
class HttpEShopPriceFetcher : PriceFetcher {

    override suspend fun fetchGamePrice(
        gameUrl: String,
        currency: SupportedCurrency,
        previousEtag: String?,
        previousLastModified: String?
    ): PriceFetchResult = withContext(Dispatchers.IO) {
        val canonicalUrl = UrlSafetyValidator.buildCanonicalGamePriceUrl(gameUrl, currency)
            ?: return@withContext PriceFetchResult.Unavailable("Geçersiz eShop-Prices bağlantısı")

        var currentUrl = canonicalUrl
        var redirects = 0

        while (redirects <= MAX_REDIRECTS) {
            var connection: HttpsURLConnection? = null
            try {
                val parsedUrl = URL(currentUrl)
                val opened = parsedUrl.openConnection()
                if (opened !is HttpsURLConnection) {
                    return@withContext PriceFetchResult.Unavailable("Yalnızca HTTPS desteklenir")
                }
                connection = opened.apply {
                    requestMethod = "GET"
                    instanceFollowRedirects = false
                    connectTimeout = CONNECT_TIMEOUT_MS
                    readTimeout = READ_TIMEOUT_MS
                    useCaches = true
                    setRequestProperty("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
                    setRequestProperty("Accept-Encoding", "gzip")
                    setRequestProperty("Accept-Language", "tr-TR,tr;q=0.9,en-US;q=0.8,en;q=0.7")
                    setRequestProperty("Connection", "keep-alive")
                    setRequestProperty("User-Agent", EShopSessionBridge.resolveUserAgent())
                    EShopSessionBridge.getTrustedEShopCookieHeader(currentUrl)
                        ?.takeIf { it.length <= 4096 && it.none { ch -> ch == '\r' || ch == '\n' || ch == '\u0000' } }
                        ?.let { cookieHeader ->
                            setRequestProperty("Cookie", cookieHeader)
                        }
                    UrlSafetyValidator.sanitizeHttpHeaderValue(previousEtag)?.let { safeEtag ->
                        setRequestProperty("If-None-Match", safeEtag)
                    }
                    UrlSafetyValidator.sanitizeHttpHeaderValue(previousLastModified)?.let { safeLastMod ->
                        setRequestProperty("If-Modified-Since", safeLastMod)
                    }
                }

                val status = connection.responseCode
                val responseEtag = connection.getHeaderField("ETag")
                val responseLastModified = connection.getHeaderField("Last-Modified")

                when (status) {
                    HttpURLConnection.HTTP_NOT_MODIFIED -> {
                        return@withContext PriceFetchResult.NotModified(
                            etag = responseEtag ?: previousEtag,
                            lastModified = responseLastModified ?: previousLastModified
                        )
                    }
                    HttpURLConnection.HTTP_MOVED_PERM,
                    HttpURLConnection.HTTP_MOVED_TEMP,
                    HttpURLConnection.HTTP_SEE_OTHER,
                    307,
                    308 -> {
                        val location = connection.getHeaderField("Location")
                            ?: return@withContext PriceFetchResult.Unavailable("Yönlendirme adresi eksik")
                        val resolved = URL(parsedUrl, location).toString()
                        if (!UrlSafetyValidator.isTrustedEShopUrl(resolved)) {
                            return@withContext PriceFetchResult.Unavailable("Güvenli olmayan yönlendirme engellendi")
                        }
                        currentUrl = resolved
                        redirects++
                    }
                    HttpURLConnection.HTTP_FORBIDDEN,
                    429,
                    HttpURLConnection.HTTP_UNAVAILABLE -> {
                        // Trip circuit breaker immediately on Cloudflare 403 / 429 / 503
                        // instead of sending additional requests that worsen IP reputation.
                        val retryAfter = connection.getHeaderField("Retry-After")?.toIntOrNull()
                        return@withContext PriceFetchResult.RateLimited(retryAfter)
                    }
                    HttpURLConnection.HTTP_OK -> {
                        val html = readCappedBody(connection)
                        if (html.contains("cf-turnstile", ignoreCase = true) ||
                            html.contains("Just a moment...", ignoreCase = true)
                        ) {
                            return@withContext PriceFetchResult.RateLimited(null)
                        }
                        val parsed = EShopPriceParser.parseLowestPrice(html, currency)
                            ?: return@withContext PriceFetchResult.Unavailable("Fiyat etiketi okunamadı")
                        return@withContext PriceFetchResult.Success(
                            price = parsed.amount,
                            currencyCode = parsed.currencyCode,
                            etag = responseEtag,
                            lastModified = responseLastModified
                        )
                    }
                    else -> {
                        return@withContext PriceFetchResult.Unavailable("HTTP $status")
                    }
                }
            } catch (e: Exception) {
                return@withContext PriceFetchResult.Unavailable(e.javaClass.simpleName)
            } finally {
                connection?.disconnect()
            }
        }

        PriceFetchResult.Unavailable("Çok fazla yönlendirme")
    }

    private fun readCappedBody(connection: HttpsURLConnection): String {
        val rawStream = BufferedInputStream(connection.inputStream, 16 * 1024)
        val inputStream = if ("gzip".equals(connection.contentEncoding, ignoreCase = true)) {
            GZIPInputStream(rawStream, 16 * 1024)
        } else {
            rawStream
        }
        inputStream.use { stream ->
            val buffer = ByteArray(16 * 1024)
            val initialCapacity = connection.contentLength.takeIf { it in 1..MAX_RESPONSE_BYTES } ?: (32 * 1024)
            val output = ByteArrayOutputStream(initialCapacity)
            var totalRead = 0
            while (totalRead < MAX_RESPONSE_BYTES) {
                val remaining = MAX_RESPONSE_BYTES - totalRead
                val count = stream.read(buffer, 0, minOf(buffer.size, remaining))
                if (count == -1) break
                output.write(buffer, 0, count)
                totalRead += count
            }
            return output.toString(Charsets.UTF_8.name())
        }
    }

    companion object {
        private const val CONNECT_TIMEOUT_MS = 8_000
        private const val READ_TIMEOUT_MS = 10_000
        private const val MAX_RESPONSE_BYTES = 512 * 1024 // 512 KB cap to keep RAM & radio minimal
        private const val MAX_REDIRECTS = 3
    }
}
