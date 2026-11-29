package com.example.domain

/**
 * Supported application theme modes. Dark mode is the default for eShop Radar.
 */
enum class ThemeMode(val storageKey: String) {
    DARK("dark"),
    LIGHT("light"),
    SYSTEM("system");

    companion object {
        fun fromKey(key: String?): ThemeMode =
            entries.firstOrNull { it.storageKey == key } ?: DARK
    }
}

/**
 * Supported eShop-Prices currency codes with Turkish display names. TRY is the initial default.
 */
enum class SupportedCurrency(
    val code: String,
    val symbol: String,
    val displayName: String
) {
    TRY("TRY", "₺", "Türk Lirası"),
    USD("USD", "$", "ABD Doları"),
    EUR("EUR", "€", "Euro"),
    GBP("GBP", "£", "İngiliz Sterlini"),
    JPY("JPY", "¥", "Japon Yeni"),
    CAD("CAD", "CA$", "Kanada Doları"),
    AUD("AUD", "A$", "Avustralya Doları"),
    BRL("BRL", "R$", "Brezilya Reali"),
    PLN("PLN", "zł", "Polonya Zlotisi"),
    MXN("MXN", "MX$", "Meksika Pesosu");

    fun buildEShopPricesHomeUrl(): String = "https://eshop-prices.com/?currency=$code"

    companion object {
        fun fromCode(code: String?): SupportedCurrency =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: TRY
    }
}

/**
 * Public eShop-Prices navigation tabs/sections synchronized with the live WebView.
 */
enum class EShopSection(val path: String) {
    HOME(""),
    ON_SALE("/games/on-sale"),
    POPULAR("/games/popular"),
    NEW_RELEASES("/games/new"),
    ALL_PRICES("/prices");

    fun buildUrl(currency: SupportedCurrency): String =
        if (path.isEmpty()) currency.buildEShopPricesHomeUrl()
        else "https://eshop-prices.com$path?currency=${currency.code}"
}

/**
 * High-level page context inferred purely from the live WebView URL (no DOM scraping).
 */
enum class EShopPageContext {
    HOME,
    ON_SALE,
    POPULAR,
    NEW_RELEASES,
    ALL_PRICES,
    SEARCH,
    GAME_DETAIL,
    OTHER
}

/**
 * Local user-chosen category tags for organizing favorite games.
 */
enum class FavoriteCategory(val storageKey: String) {
    WISHLIST("WISHLIST"),
    WAITING_SALE("WAITING_SALE"),
    PRIORITY("PRIORITY"),
    BACKLOG("BACKLOG");

    companion object {
        fun fromKey(key: String?): FavoriteCategory =
            entries.firstOrNull { it.storageKey.equals(key, ignoreCase = true) } ?: WISHLIST
    }
}

/**
 * Sort orders available on the Watchlist section.
 */
enum class FavoriteSortOrder {
    NEWEST,
    TITLE_AZ,
    TARGET_PRICE,
    CURRENT_PRICE_ASC,
    BIGGEST_DROP
}

/**
 * Live background price monitoring status for a saved favorite game.
 */
enum class PriceTrackingStatus(val storageKey: String) {
    PENDING("PENDING"),
    TRACKED("TRACKED"),
    NO_URL("NO_URL"),
    UNAVAILABLE("UNAVAILABLE");

    companion object {
        fun fromKey(key: String?): PriceTrackingStatus =
            entries.firstOrNull { it.storageKey.equals(key, ignoreCase = true) } ?: PENDING
    }
}

/**
 * Direction/type of a recorded price notification event.
 */
enum class PriceChangeType(val storageKey: String) {
    PRICE_DROP("PRICE_DROP"),
    PRICE_RISE("PRICE_RISE"),
    TARGET_HIT("TARGET_HIT"),
    INFO("INFO");

    companion object {
        fun fromKey(key: String?): PriceChangeType =
            entries.firstOrNull { it.storageKey.equals(key, ignoreCase = true) } ?: INFO
    }
}

/**
 * Battery-friendly WorkManager periodic sync cadence with Doze-friendly flex windows.
 */
enum class PriceSyncInterval(
    val hours: Long,
    val flexMinutes: Long,
    val cooldownMs: Long
) {
    EVERY_3_HOURS(hours = 3L, flexMinutes = 45L, cooldownMs = 90L * 60_000L),
    EVERY_6_HOURS(hours = 6L, flexMinutes = 90L, cooldownMs = 3L * 3_600_000L),
    EVERY_12_HOURS(hours = 12L, flexMinutes = 120L, cooldownMs = 6L * 3_600_000L),
    EVERY_24_HOURS(hours = 24L, flexMinutes = 180L, cooldownMs = 12L * 3_600_000L);

    companion object {
        fun fromHours(hours: Int?): PriceSyncInterval =
            entries.firstOrNull { it.hours.toInt() == hours } ?: EVERY_6_HOURS
    }
}

/**
 * Domain representation of a locally saved favorite game with live price tracking telemetry.
 */
data class FavoriteGame(
    val id: Long = 0L,
    val title: String,
    val url: String? = null,
    val notes: String? = null,
    val gameSlug: String? = null,
    val addedAt: Long = System.currentTimeMillis(),
    val lastCheckedAt: Long? = null,
    val targetPrice: Double? = null,
    val isPinned: Boolean = false,
    val category: FavoriteCategory = FavoriteCategory.WISHLIST,
    val lastKnownPrice: Double? = null,
    val previousPrice: Double? = null,
    val lastCheckedCurrency: String? = null,
    val lastEtag: String? = null,
    val lastModifiedHeader: String? = null,
    val trackingStatus: PriceTrackingStatus = PriceTrackingStatus.PENDING
) {
    val isTrackable: Boolean
        get() = !gameSlug.isNullOrBlank() && UrlSafetyValidator.isEShopGameDetailUrl(url)

    val isTargetReached: Boolean
        get() = lastKnownPrice != null && targetPrice != null && lastKnownPrice <= targetPrice

    val priceDropPercent: Double?
        get() {
            val current = lastKnownPrice ?: return null
            val prev = previousPrice ?: return null
            if (prev <= 0.0 || current >= prev) return null
            return ((prev - current) / prev) * 100.0
        }
}

/**
 * A single real timestamped price observation recorded by the background or manual price engine.
 */
data class PriceHistoryPoint(
    val id: Long = 0L,
    val gameId: Long,
    val price: Double,
    val currencyCode: String,
    val recordedAt: Long
)

/**
 * Domain representation of a locally stored price change notification record.
 */
data class NotificationEntry(
    val id: Long = 0L,
    val title: String,
    val message: String,
    val relatedUrl: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val isRead: Boolean = false,
    val changeType: PriceChangeType = PriceChangeType.INFO,
    val gameTitle: String? = null,
    val oldPrice: Double? = null,
    val newPrice: Double? = null,
    val currencyCode: String? = null
)

/**
 * Domain representation of a game page visited by the user inside the live eShop WebView.
 */
data class RecentlyViewedItem(
    val url: String,
    val title: String,
    val viewedAt: Long = System.currentTimeMillis()
)

/**
 * Aggregated user preferences persisted in Jetpack DataStore.
 */
data class AppPreferences(
    val themeMode: ThemeMode = ThemeMode.DARK,
    val currency: SupportedCurrency = SupportedCurrency.TRY,
    val priceAlertsEnabled: Boolean = true,
    val notifyOnPriceDrop: Boolean = true,
    val notifyOnPriceRise: Boolean = true,
    val syncInterval: PriceSyncInterval = PriceSyncInterval.EVERY_6_HOURS,
    val wifiOnlySync: Boolean = false,
    val batterySaverSmartDefer: Boolean = true,
    val weeklyDigestEnabled: Boolean = false,
    val vibrationEnabled: Boolean = true,
    val lastBackgroundSyncAt: Long? = null,
    val lastSyncSummary: String? = null,
    val recentSearches: List<String> = emptyList(),
    val adTrackerBlockerEnabled: Boolean = true,
    val webviewPreloadEnabled: Boolean = true
)

/**
 * Represents the live state of the eShop-Prices WebView screen.
 */
sealed interface WebViewErrorState {
    data object None : WebViewErrorState
    data class NetworkError(
        val errorCode: Int,
        val description: String,
        val failingUrl: String?
    ) : WebViewErrorState

    data class SslSecurityError(
        val failingUrl: String?
    ) : WebViewErrorState

    data class RendererCrashed(
        val failingUrl: String?
    ) : WebViewErrorState
}
