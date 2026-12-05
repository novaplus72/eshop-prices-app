package com.example.domain

import kotlinx.serialization.Serializable
import kotlin.math.roundToInt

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
 * Curated high-contrast color palettes for eShop Radar.
 */
enum class AppColorPalette(val storageKey: String) {
    CONSOLE_EMBER("console_ember"),
    CYBER_EMERALD("cyber_emerald"),
    MIDNIGHT_SAPPHIRE("midnight_sapphire"),
    SOLAR_GOLD("solar_gold");

    companion object {
        fun fromKey(key: String?): AppColorPalette =
            entries.firstOrNull { it.storageKey == key } ?: CONSOLE_EMBER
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
 * Clean 4-stage lifecycle pipeline for the Game Collection & Budget Planner system.
 */
enum class GameCollectionStatus(val storageKey: String) {
    TO_BUY("TO_BUY"),
    WAITING_DEAL("WAITING_DEAL"),
    PLAYING("PLAYING"),
    COMPLETED("COMPLETED");

    fun nextStatus(): GameCollectionStatus = when (this) {
        WAITING_DEAL -> TO_BUY
        TO_BUY -> PLAYING
        PLAYING -> COMPLETED
        COMPLETED -> TO_BUY
    }

    companion object {
        fun fromKey(key: String?): GameCollectionStatus =
            entries.firstOrNull { it.storageKey.equals(key, ignoreCase = true) } ?: TO_BUY
    }
}

/**
 * Top-level mode inside the Collection workspace.
 */
enum class CollectionViewMode {
    LIBRARY,
    PRICE_RADAR
}

/**
 * Sort orders available on the Game Collection screen.
 */
enum class CollectionSortOrder {
    RECENTLY_UPDATED,
    TITLE_AZ,
    PRICE_LOW_TO_HIGH,
    BUDGET_LOW_TO_HIGH,
    BUDGET_PROXIMITY,
    RATING_HIGH_TO_LOW
}

/**
 * Timestamped price observation logged for a game in the user's collection.
 */
@Serializable
data class PriceSnapshot(
    val price: Double,
    val currencyCode: String = SupportedCurrency.TRY.code,
    val recordedAt: Long = System.currentTimeMillis()
)

/**
 * Domain model for a game managed in the local Game Collection & Budget Planner.
 */
data class CollectionGame(
    val id: Long = 0L,
    val title: String,
    val url: String? = null,
    val gameSlug: String? = null,
    val status: GameCollectionStatus = GameCollectionStatus.TO_BUY,
    val notedPrice: Double? = null,
    val targetBudget: Double? = null,
    val currencyCode: String = SupportedCurrency.TRY.code,
    val storeRegion: String? = null,
    val rating: Int? = null,
    val notes: String? = null,
    val isPinned: Boolean = false,
    val isPriceTracked: Boolean = false,
    val priceHistory: List<PriceSnapshot> = emptyList(),
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
) {
    val isPlannedPurchase: Boolean
        get() = status == GameCollectionStatus.TO_BUY || status == GameCollectionStatus.WAITING_DEAL

    val isWithinBudget: Boolean
        get() = notedPrice != null && targetBudget != null && notedPrice <= targetBudget

    val budgetDeltaAmount: Double?
        get() = if (notedPrice != null && targetBudget != null) notedPrice - targetBudget else null

    val budgetAdvantagePercent: Int?
        get() = if (notedPrice != null && targetBudget != null && targetBudget > 0.0 && notedPrice <= targetBudget) {
            (((targetBudget - notedPrice) / targetBudget) * 100.0).toInt()
        } else {
            null
        }

    val lowestRecordedPrice: Double?
        get() {
            val all = buildList {
                priceHistory.forEach { add(it.price) }
                if (notedPrice != null) add(notedPrice)
            }
            return all.minOrNull()
        }

    val highestRecordedPrice: Double?
        get() {
            val all = buildList {
                priceHistory.forEach { add(it.price) }
                if (notedPrice != null) add(notedPrice)
            }
            return all.maxOrNull()
        }

    /**
     * Percentage change of the latest recorded price compared to the previous snapshot.
     * Negative values indicate a price drop (e.g. -20 = 20% cheaper).
     */
    val latestPriceDeltaPercent: Int?
        get() {
            if (priceHistory.size < 2) return null
            val previous = priceHistory[priceHistory.size - 2].price
            val latest = priceHistory.last().price
            if (previous <= 0.0) return null
            return (((latest - previous) / previous) * 100.0).roundToInt()
        }

    val isTargetHit: Boolean
        get() = isPriceTracked && isWithinBudget

    val effectivePlannedCost: Double?
        get() = notedPrice ?: targetBudget

    val hasEShopLink: Boolean
        get() = !url.isNullOrBlank()
}

/**
 * Aggregated metrics for the Collection overview dashboard and Discover quick summary.
 */
data class CollectionSummary(
    val totalCount: Int = 0,
    val toBuyCount: Int = 0,
    val waitingDealCount: Int = 0,
    val playingCount: Int = 0,
    val completedCount: Int = 0,
    val plannedSpendTotal: Double = 0.0,
    val plannedItemsWithCostCount: Int = 0,
    val withinBudgetCount: Int = 0,
    val trackedCount: Int = 0,
    val targetHitTrackedCount: Int = 0
) {
    companion object {
        fun fromGames(games: List<CollectionGame>): CollectionSummary {
            var toBuy = 0
            var waitingDeal = 0
            var playing = 0
            var completed = 0
            var plannedSpend = 0.0
            var plannedCostCount = 0
            var withinBudget = 0
            var tracked = 0
            var targetHitTracked = 0

            for (game in games) {
                when (game.status) {
                    GameCollectionStatus.TO_BUY -> toBuy++
                    GameCollectionStatus.WAITING_DEAL -> waitingDeal++
                    GameCollectionStatus.PLAYING -> playing++
                    GameCollectionStatus.COMPLETED -> completed++
                }
                if (game.isPlannedPurchase) {
                    val cost = game.effectivePlannedCost
                    if (cost != null && cost > 0.0) {
                        plannedSpend += cost
                        plannedCostCount++
                    }
                    if (game.isWithinBudget) {
                        withinBudget++
                    }
                }
                if (game.isPriceTracked) {
                    tracked++
                    if (game.isWithinBudget) {
                        targetHitTracked++
                    }
                }
            }

            return CollectionSummary(
                totalCount = games.size,
                toBuyCount = toBuy,
                waitingDealCount = waitingDeal,
                playingCount = playing,
                completedCount = completed,
                plannedSpendTotal = plannedSpend,
                plannedItemsWithCostCount = plannedCostCount,
                withinBudgetCount = withinBudget,
                trackedCount = tracked,
                targetHitTrackedCount = targetHitTracked
            )
        }
    }
}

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
    val colorPalette: AppColorPalette = AppColorPalette.CONSOLE_EMBER,
    val currency: SupportedCurrency = SupportedCurrency.TRY,
    val monthlyGameBudget: Double? = null,
    val recentSearches: List<String> = emptyList(),
    val adTrackerBlockerEnabled: Boolean = true,
    val webviewPreloadEnabled: Boolean = true,
    val preferCustomTabsForEShop: Boolean = false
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
