package com.example.webview

import android.content.Context
import android.webkit.WebResourceResponse
import com.example.domain.SupportedCurrency
import com.example.domain.UrlSafetyValidator
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
data class CachedProductPage(
    val cacheKey: String,
    val url: String,
    val slug: String,
    val title: String,
    val currencyCode: String,
    val savedAt: Long,
    val lastAccessedAt: Long,
    val sizeBytes: Int
)

@Serializable
private data class OfflineCacheIndex(
    val schemaVersion: Int = 1,
    val entries: List<CachedProductPage> = emptyList()
)

/**
 * Disk-backed, security-hardened LRU caching layer for previously visited eShop-Prices
 * product pages so users can view them even while offline.
 *
 * Security & privacy guarantees:
 * - Stored strictly inside `context.cacheDir` (excluded from Android cloud/device backups).
 * - Only caches trusted HTTPS eShop-Prices product detail pages (`/games/<slug>`).
 * - Filenames are strictly 64-character SHA-256 hex digests (zero path traversal surface).
 * - Never caches Cloudflare security verification / Turnstile challenge pages.
 * - Enforces strict per-page (1 MB), total-size (20 MB), and entry-count (30 pages) LRU bounds.
 * - Zero DOM scraping or JS injection; caches the genuine server HTML response asynchronously.
 */
class WebViewOfflineCache(
    private val cacheDir: File,
    private val maxEntries: Int = DEFAULT_MAX_ENTRIES,
    private val maxTotalBytes: Long = DEFAULT_MAX_TOTAL_BYTES,
    private val clock: () -> Long = System::currentTimeMillis,
    loadAsync: Boolean = false
) {
    constructor(context: Context) : this(
        cacheDir = File(context.cacheDir, CACHE_FOLDER_NAME),
        loadAsync = true
    )

    private val lock = Any()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val inFlightUrls = ConcurrentHashMap.newKeySet<String>()
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private val _cachedPagesFlow = MutableStateFlow<List<CachedProductPage>>(emptyList())
    val cachedPagesFlow: StateFlow<List<CachedProductPage>> = _cachedPagesFlow.asStateFlow()

    private val _cachedSlugsFlow = MutableStateFlow<Set<String>>(emptySet())
    val cachedSlugsFlow: StateFlow<Set<String>> = _cachedSlugsFlow.asStateFlow()

    private val _totalSizeBytesFlow = MutableStateFlow(0L)
    val totalSizeBytesFlow: StateFlow<Long> = _totalSizeBytesFlow.asStateFlow()

    private val indexFile: File
        get() = File(cacheDir, INDEX_FILE_NAME)

    init {
        if (loadAsync) {
            scope.launch { loadIndexFromDisk() }
        } else {
            loadIndexFromDisk()
        }
    }

    /**
     * Asynchronously fetches and stores a snapshot of a visited eShop-Prices product page
     * using the existing WebView session cookies and Chrome UA so it is ready offline.
     */
    fun captureLiveProductPageAsync(
        url: String,
        pageTitle: String?,
        currency: SupportedCurrency
    ) {
        if (!UrlSafetyValidator.isEShopGameDetailUrl(url)) return
        if (EShopSessionBridge.isCloudflareChallengePage(url, pageTitle)) return

        val canonicalUrl = UrlSafetyValidator.buildCanonicalGamePriceUrl(url, currency) ?: return
        val cacheKey = sha256Hex(canonicalUrl)

        // Avoid redundant network traffic if this exact page was freshly cached recently.
        val existing = _cachedPagesFlow.value.firstOrNull { it.cacheKey == cacheKey }
        if (existing != null && (clock() - existing.savedAt) < FRESH_CAPTURE_WINDOW_MS) {
            return
        }

        if (!inFlightUrls.add(canonicalUrl)) return
        scope.launch {
            try {
                val html = fetchTrustedProductHtml(canonicalUrl) ?: return@launch
                cacheProductPageHtml(
                    rawUrl = canonicalUrl,
                    rawTitle = pageTitle,
                    currency = currency,
                    html = html
                )
            } finally {
                inFlightUrls.remove(canonicalUrl)
            }
        }
    }

    /**
     * Validates and stores an HTML snapshot for a trusted eShop-Prices product detail page.
     * Returns true if the page was accepted and written to disk, false if rejected.
     */
    fun cacheProductPageHtml(
        rawUrl: String,
        rawTitle: String?,
        currency: SupportedCurrency,
        html: String
    ): Boolean {
        if (!UrlSafetyValidator.isEShopGameDetailUrl(rawUrl)) return false
        if (EShopSessionBridge.isCloudflareChallengePage(rawUrl, rawTitle)) return false
        if (isCloudflareChallengeHtml(html)) return false

        val slug = UrlSafetyValidator.extractEShopGameSlug(rawUrl) ?: return false
        val canonicalUrl = UrlSafetyValidator.buildCanonicalGamePriceUrl(rawUrl, currency) ?: return false
        val bytes = html.toByteArray(Charsets.UTF_8)
        if (bytes.size < MIN_VALID_HTML_BYTES || bytes.size > MAX_HTML_BYTES) return false

        val cacheKey = sha256Hex(canonicalUrl)
        val cleanTitle = cleanProductTitle(rawTitle, slug)
        val now = clock()

        synchronized(lock) {
            if (!cacheDir.exists() && !cacheDir.mkdirs()) return false
            val targetFile = safePageFile(cacheKey) ?: return false
            val tmpFile = File(cacheDir, "$cacheKey.tmp")

            val written = runCatching {
                tmpFile.writeBytes(bytes)
                if (targetFile.exists()) targetFile.delete()
                if (!tmpFile.renameTo(targetFile)) {
                    targetFile.writeBytes(bytes)
                    tmpFile.delete()
                }
                true
            }.getOrDefault(false)
            if (!written) {
                runCatching { tmpFile.delete() }
                return false
            }

            val updatedEntries = _cachedPagesFlow.value
                .filterNot { it.cacheKey == cacheKey }
                .toMutableList()
            updatedEntries.add(
                CachedProductPage(
                    cacheKey = cacheKey,
                    url = canonicalUrl,
                    slug = slug,
                    title = cleanTitle,
                    currencyCode = currency.code,
                    savedAt = now,
                    lastAccessedAt = now,
                    sizeBytes = bytes.size
                )
            )

            val pruned = enforceLruBoundsLocked(updatedEntries)
            persistIndexLocked(pruned)
            publishStateLocked(pruned)
            return true
        }
    }

    /**
     * Looks up a cached product page matching either the exact canonical URL (slug + currency)
     * or falling back to the most recent cached snapshot for the same game slug.
     */
    fun getCachedPage(rawUrl: String?, preferredCurrency: SupportedCurrency? = null): CachedProductPage? {
        if (rawUrl.isNullOrBlank()) return null
        val slug = UrlSafetyValidator.extractEShopGameSlug(rawUrl) ?: return null
        val preferredCanonical = preferredCurrency?.let {
            UrlSafetyValidator.buildCanonicalGamePriceUrl(rawUrl, it)
        }
        val preferredKey = preferredCanonical?.let(::sha256Hex)
        val exactKey = sha256Hex(rawUrl.trim())

        synchronized(lock) {
            val entries = _cachedPagesFlow.value
            val match = entries.firstOrNull { it.cacheKey == exactKey }
                ?: preferredKey?.let { key -> entries.firstOrNull { it.cacheKey == key } }
                ?: entries
                    .filter { it.slug.equals(slug, ignoreCase = true) }
                    .maxByOrNull { it.savedAt }
                ?: return null

            val pageFile = safePageFile(match.cacheKey)
            if (pageFile == null || !pageFile.isFile) {
                return null
            }
            return match
        }
    }

    /**
     * Reads cached HTML bytes for a matching product page and updates its LRU access timestamp.
     */
    fun readCachedHtml(rawUrl: String?, preferredCurrency: SupportedCurrency? = null): Pair<CachedProductPage, ByteArray>? {
        val page = getCachedPage(rawUrl, preferredCurrency) ?: return null
        synchronized(lock) {
            val file = safePageFile(page.cacheKey) ?: return null
            if (!file.isFile) return null
            val bytes = runCatching { file.readBytes() }.getOrNull() ?: return null
            if (bytes.isEmpty() || bytes.size > MAX_HTML_BYTES) return null

            val now = clock()
            val touched = page.copy(lastAccessedAt = now)
            val updated = _cachedPagesFlow.value.map {
                if (it.cacheKey == touched.cacheKey) touched else it
            }
            persistIndexLocked(updated)
            publishStateLocked(updated)
            return touched to bytes
        }
    }

    /**
     * Builds an Android WebView [WebResourceResponse] serving the cached product HTML offline.
     */
    fun createOfflineWebResourceResponse(
        rawUrl: String?,
        preferredCurrency: SupportedCurrency? = null
    ): WebResourceResponse? {
        val (_, bytes) = readCachedHtml(rawUrl, preferredCurrency) ?: return null
        val headers = mapOf(
            "Cache-Control" to "public, max-age=31536000",
            "X-EShop-Radar-Offline-Cache" to "HIT"
        )
        return WebResourceResponse(
            "text/html",
            "utf-8",
            200,
            "OK",
            headers,
            ByteArrayInputStream(bytes)
        )
    }

    fun hasCachedPage(rawUrl: String?, preferredCurrency: SupportedCurrency? = null): Boolean {
        return getCachedPage(rawUrl, preferredCurrency) != null
    }

    fun clearAll() {
        synchronized(lock) {
            inFlightUrls.clear()
            runCatching {
                if (cacheDir.exists()) {
                    cacheDir.listFiles()?.forEach { it.delete() }
                }
            }
            publishStateLocked(emptyList())
        }
    }

    fun close() {
        scope.cancel()
    }

    private fun loadIndexFromDisk() {
        synchronized(lock) {
            if (!indexFile.isFile) {
                publishStateLocked(emptyList())
                return
            }
            val decoded = runCatching {
                val raw = indexFile.readText(Charsets.UTF_8)
                json.decodeFromString(OfflineCacheIndex.serializer(), raw)
            }.getOrNull()

            val validEntries = decoded?.entries.orEmpty().filter { entry ->
                isValidSha256Hex(entry.cacheKey) &&
                    UrlSafetyValidator.isEShopGameDetailUrl(entry.url) &&
                    safePageFile(entry.cacheKey)?.isFile == true
            }

            // Clean up any orphan files not tracked in index.json
            val keepNames = validEntries.map { "${it.cacheKey}.html" }.toSet() + INDEX_FILE_NAME
            runCatching {
                cacheDir.listFiles()?.forEach { file ->
                    if (file.name !in keepNames) {
                        file.delete()
                    }
                }
            }

            publishStateLocked(validEntries)
        }
    }

    private fun enforceLruBoundsLocked(entries: MutableList<CachedProductPage>): List<CachedProductPage> {
        val sortedByRecency = entries.sortedByDescending { it.lastAccessedAt }.toMutableList()
        var totalBytes = sortedByRecency.sumOf { it.sizeBytes.toLong() }

        while (sortedByRecency.size > maxEntries || (totalBytes > maxTotalBytes && sortedByRecency.size > 1)) {
            val evicted = sortedByRecency.removeAt(sortedByRecency.lastIndex)
            totalBytes -= evicted.sizeBytes.toLong()
            runCatching { safePageFile(evicted.cacheKey)?.delete() }
        }
        return sortedByRecency
    }

    private fun persistIndexLocked(entries: List<CachedProductPage>) {
        runCatching {
            if (!cacheDir.exists()) cacheDir.mkdirs()
            val payload = json.encodeToString(OfflineCacheIndex(entries = entries))
            val tmp = File(cacheDir, "$INDEX_FILE_NAME.tmp")
            tmp.writeText(payload, Charsets.UTF_8)
            if (indexFile.exists()) indexFile.delete()
            if (!tmp.renameTo(indexFile)) {
                indexFile.writeText(payload, Charsets.UTF_8)
                tmp.delete()
            }
        }
    }

    private fun publishStateLocked(entries: List<CachedProductPage>) {
        val ordered = entries.sortedByDescending { it.savedAt }
        _cachedPagesFlow.value = ordered
        _cachedSlugsFlow.value = ordered.map { it.slug.lowercase(Locale.ROOT) }.toSet()
        _totalSizeBytesFlow.value = ordered.sumOf { it.sizeBytes.toLong() }
    }

    private fun fetchTrustedProductHtml(canonicalUrl: String): String? {
        var currentUrl = canonicalUrl
        var redirects = 0
        while (redirects <= MAX_REDIRECTS) {
            if (!UrlSafetyValidator.isTrustedEShopUrl(currentUrl)) return null
            var connection: HttpURLConnection? = null
            try {
                connection = (URL(currentUrl).openConnection() as? HttpURLConnection) ?: return null
                connection.requestMethod = "GET"
                connection.instanceFollowRedirects = false
                connection.connectTimeout = CONNECT_TIMEOUT_MS
                connection.readTimeout = READ_TIMEOUT_MS
                connection.useCaches = true
                connection.setRequestProperty("User-Agent", EShopSessionBridge.resolveUserAgent())
                connection.setRequestProperty(
                    "Accept",
                    "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8"
                )
                connection.setRequestProperty("Accept-Language", "tr-TR,tr;q=0.9,en-US;q=0.8,en;q=0.7")
                EShopSessionBridge.getTrustedEShopCookieHeader(currentUrl)?.let { cookieHeader ->
                    connection.setRequestProperty("Cookie", cookieHeader)
                }

                val code = connection.responseCode
                if (code in 300..399) {
                    val location = connection.getHeaderField("Location")?.trim() ?: return null
                    val nextUrl = runCatching { URL(URL(currentUrl), location).toString() }.getOrNull()
                        ?: return null
                    if (!UrlSafetyValidator.isTrustedEShopUrl(nextUrl)) return null
                    currentUrl = nextUrl
                    redirects += 1
                    continue
                }

                if (code != HttpURLConnection.HTTP_OK) return null
                val contentType = connection.contentType?.lowercase(Locale.ROOT).orEmpty()
                if (contentType.isNotEmpty() && !contentType.contains("text/html")) return null

                return readBoundedString(connection.inputStream, MAX_HTML_BYTES)
            } catch (_: Exception) {
                return null
            } finally {
                connection?.disconnect()
            }
        }
        return null
    }

    private fun safePageFile(cacheKey: String): File? {
        if (!isValidSha256Hex(cacheKey)) return null
        val file = File(cacheDir, "$cacheKey.html")
        val canonicalDir = runCatching { cacheDir.canonicalPath }.getOrNull() ?: return null
        val canonicalTarget = runCatching { file.canonicalPath }.getOrNull() ?: return null
        if (!canonicalTarget.startsWith(canonicalDir + File.separator)) return null
        return file
    }

    private fun cleanProductTitle(rawTitle: String?, slug: String): String {
        val cleaned = rawTitle
            ?.replace(" - eShop-Prices", "", ignoreCase = true)
            ?.replace(" | eShop-Prices", "", ignoreCase = true)
            ?.trim()
            ?.take(120)
        if (!cleaned.isNullOrBlank() && !cleaned.equals("eShop-Prices", ignoreCase = true)) {
            return cleaned
        }
        return slug
            .replaceFirst(Regex("^\\d+-"), "")
            .replace('-', ' ')
            .replace('_', ' ')
            .split(' ')
            .filter { it.isNotBlank() }
            .joinToString(" ") { word ->
                word.replaceFirstChar { ch ->
                    if (ch.isLowerCase()) ch.titlecase(Locale.getDefault()) else ch.toString()
                }
            }
            .ifBlank { slug }
    }

    companion object {
        private const val CACHE_FOLDER_NAME = "eshop_offline_pages"
        private const val INDEX_FILE_NAME = "index.json"
        private const val DEFAULT_MAX_ENTRIES = 30
        private const val DEFAULT_MAX_TOTAL_BYTES = 20L * 1024L * 1024L
        private const val MAX_HTML_BYTES = 1_048_576 // 1 MB cap per HTML snapshot
        private const val MIN_VALID_HTML_BYTES = 128
        private const val FRESH_CAPTURE_WINDOW_MS = 10 * 60_000L
        private const val CONNECT_TIMEOUT_MS = 8_000
        private const val READ_TIMEOUT_MS = 10_000
        private const val MAX_REDIRECTS = 3

        fun sha256Hex(input: String): String {
            val digest = MessageDigest.getInstance("SHA-256")
                .digest(input.toByteArray(Charsets.UTF_8))
            val sb = StringBuilder(digest.size * 2)
            for (b in digest) {
                sb.append(String.format(Locale.ROOT, "%02x", b))
            }
            return sb.toString()
        }

        fun isValidSha256Hex(value: String): Boolean {
            return value.length == 64 && value.all { it in '0'..'9' || it in 'a'..'f' }
        }

        fun isCloudflareChallengeHtml(html: String): Boolean {
            if (html.isBlank()) return true
            val headSample = html.take(6_000).lowercase(Locale.ROOT)
            return headSample.contains("cf-turnstile") ||
                headSample.contains("/cdn-cgi/challenge-platform") ||
                headSample.contains("<title>just a moment") ||
                headSample.contains("attention required! | cloudflare") ||
                headSample.contains("checking your browser before accessing") ||
                headSample.contains("performing security verification")
        }

        fun formatByteSize(bytes: Long): String {
            return when {
                bytes <= 0L -> "0 KB"
                bytes < 1024L -> "$bytes B"
                bytes < 1024L * 1024L -> "${(bytes / 1024L).coerceAtLeast(1L)} KB"
                else -> String.format(Locale.getDefault(), "%.1f MB", bytes / (1024.0 * 1024.0))
            }
        }

        private fun readBoundedString(stream: java.io.InputStream, maxBytes: Int): String? {
            return stream.use { input ->
                val out = ByteArrayOutputStream()
                val buffer = ByteArray(8192)
                var total = 0
                while (true) {
                    val read = input.read(buffer)
                    if (read == -1) break
                    total += read
                    if (total > maxBytes) return null
                    out.write(buffer, 0, read)
                }
                out.toString(Charsets.UTF_8.name())
            }
        }
    }
}
