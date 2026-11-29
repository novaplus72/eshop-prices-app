package com.example.notifications

import com.example.data.FavoritesRepository
import com.example.database.FavoriteGameDao
import com.example.database.NotificationHistoryDao
import com.example.database.NotificationHistoryEntity
import com.example.database.PriceHistoryDao
import com.example.database.PriceHistoryEntity
import com.example.domain.AppPreferences
import com.example.domain.FavoriteCategory
import com.example.domain.FavoriteGame
import com.example.domain.PriceChangeType
import com.example.domain.PriceTrackingStatus
import com.example.domain.SupportedCurrency
import com.example.domain.UrlSafetyValidator
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

data class PriceAlertDispatch(
    val notificationId: Long,
    val gameTitle: String,
    val title: String,
    val message: String,
    val relatedUrl: String?,
    val changeType: PriceChangeType,
    val currentPrice: Double,
    val previousPrice: Double,
    val currencyCode: String
)

data class PriceCheckRunSummary(
    val checkedCount: Int,
    val cacheHitCount: Int,
    val changeAlertsCount: Int,
    val skippedCooldownCount: Int,
    val errorCount: Int,
    val stoppedByCircuitBreaker: Boolean,
    val summaryText: String
)

/**
 * Advanced battery-friendly price monitoring engine:
 * - Priority queue: unchecked favorites -> pinned -> priority/waiting-sale -> stalest checked
 * - Per-game smart cooldown so recently checked games don't burn radio or CPU
 * - Hard batch cap per background wakeup (MAX_GAMES_PER_WAKEUP)
 * - Gentle serial pacing in background WorkManager, bounded parallel pool (max 3) during manual foreground refresh
 * - Circuit breaker on HTTP 429/503 or consecutive network failures
 * - Conditional HTTP 304 Not Modified zero-parse fast path
 * - Currency-switch safety (re-baselines without false drop/rise notifications)
 * - Real price history snapshots recorded for genuine trend charts
 */
class PriceMonitorEngine(
    private val favoriteGameDao: FavoriteGameDao,
    private val notificationHistoryDao: NotificationHistoryDao,
    private val priceFetcher: PriceFetcher,
    private val priceHistoryDao: PriceHistoryDao? = null,
    private val clock: () -> Long = { System.currentTimeMillis() },
    private val pacingDelayMs: Long = DEFAULT_PACING_DELAY_MS
) {
    suspend fun runCheck(
        preferences: AppPreferences,
        targetGameId: Long? = null,
        forceRefresh: Boolean = false,
        onAlertCreated: (PriceAlertDispatch) -> Unit = {}
    ): PriceCheckRunSummary {
        val now = clock()
        val activeCurrency = preferences.currency
        val allFavorites = if (targetGameId != null) {
            listOfNotNull(favoriteGameDao.getFavoriteById(targetGameId)).map { it.toDomain() }
        } else {
            favoriteGameDao.getAllFavoritesSnapshot().map { it.toDomain() }
        }

        // Mark favorites without a valid eShop-Prices game URL honestly as NO_URL
        val trackable = mutableListOf<FavoriteGame>()
        for (game in allFavorites) {
            if (UrlSafetyValidator.buildCanonicalGamePriceUrl(game.url, activeCurrency) == null) {
                if (game.trackingStatus != PriceTrackingStatus.NO_URL) {
                    favoriteGameDao.updatePriceTracking(
                        id = game.id,
                        lastKnownPrice = game.lastKnownPrice,
                        previousPrice = game.previousPrice,
                        currencyCode = game.lastCheckedCurrency,
                        checkedAt = game.lastCheckedAt ?: now,
                        etag = null,
                        lastModifiedHeader = null,
                        trackingStatus = PriceTrackingStatus.NO_URL.storageKey
                    )
                }
            } else {
                trackable += game
            }
        }

        if (trackable.isEmpty()) {
            return PriceCheckRunSummary(
                checkedCount = 0,
                cacheHitCount = 0,
                changeAlertsCount = 0,
                skippedCooldownCount = 0,
                errorCount = 0,
                stoppedByCircuitBreaker = false,
                summaryText = "Takip edilebilir eShop bağlantılı oyun yok"
            )
        }

        // Priority queue ordering to check the most important & stalest games first
        val prioritized = trackable.sortedWith(
            compareBy<FavoriteGame> { it.lastCheckedAt != null } // Unchecked games FIRST
                .thenByDescending { it.isPinned }
                .thenBy { categoryPriority(it.category) }
                .thenBy { it.lastCheckedAt ?: 0L }
        )

        val cooldownMs = preferences.syncInterval.cooldownMs
        var skippedCooldown = 0
        val dueGames = prioritized.filter { game ->
            val currencyChanged = game.lastCheckedCurrency != null &&
                !game.lastCheckedCurrency.equals(activeCurrency.code, ignoreCase = true)
            val isStale = game.lastCheckedAt == null || (now - game.lastCheckedAt) >= cooldownMs
            val shouldCheck = forceRefresh || targetGameId != null || currencyChanged || isStale
            if (!shouldCheck) skippedCooldown++
            shouldCheck
        }.let { list ->
            if (forceRefresh || targetGameId != null) list else list.take(MAX_GAMES_PER_WAKEUP)
        }

        val checkedCount = AtomicInteger(0)
        val cacheHitCount = AtomicInteger(0)
        val changeAlertsCount = AtomicInteger(0)
        val errorCount = AtomicInteger(0)
        val consecutiveErrors = AtomicInteger(0)
        val stoppedByCircuitBreaker = AtomicBoolean(false)

        if (forceRefresh && dueGames.size > 1) {
            // Foreground manual refresh: bounded parallel pool (max 3 concurrent HTTPS calls)
            // cuts multi-game refresh latency up to 3x while preserving circuit-breaker safety.
            val semaphore = Semaphore(MAX_PARALLEL_MANUAL_CHECKS)
            coroutineScope {
                dueGames.map { game ->
                    async {
                        semaphore.withPermit {
                            if (stoppedByCircuitBreaker.get()) return@withPermit
                            processSingleGame(
                                game = game,
                                activeCurrency = activeCurrency,
                                preferences = preferences,
                                forceRefresh = true,
                                checkedCount = checkedCount,
                                cacheHitCount = cacheHitCount,
                                changeAlertsCount = changeAlertsCount,
                                errorCount = errorCount,
                                consecutiveErrors = consecutiveErrors,
                                stoppedByCircuitBreaker = stoppedByCircuitBreaker,
                                onAlertCreated = onAlertCreated
                            )
                        }
                    }
                }.awaitAll()
            }
        } else {
            // Background WorkManager or single-game check: gentle serial pacing for battery efficiency
            for ((index, game) in dueGames.withIndex()) {
                if (stoppedByCircuitBreaker.get()) break
                if (index > 0 && pacingDelayMs > 0L) {
                    delay(pacingDelayMs)
                }
                processSingleGame(
                    game = game,
                    activeCurrency = activeCurrency,
                    preferences = preferences,
                    forceRefresh = forceRefresh,
                    checkedCount = checkedCount,
                    cacheHitCount = cacheHitCount,
                    changeAlertsCount = changeAlertsCount,
                    errorCount = errorCount,
                    consecutiveErrors = consecutiveErrors,
                    stoppedByCircuitBreaker = stoppedByCircuitBreaker,
                    onAlertCreated = onAlertCreated
                )
            }
        }

        val finalChecked = checkedCount.get()
        val finalCacheHits = cacheHitCount.get()
        val finalAlerts = changeAlertsCount.get()
        val finalErrors = errorCount.get()
        val finalCircuitTripped = stoppedByCircuitBreaker.get()

        val summaryText = buildSummaryText(
            checkedCount = finalChecked,
            cacheHitCount = finalCacheHits,
            changeAlertsCount = finalAlerts,
            skippedCooldownCount = skippedCooldown,
            stoppedByCircuitBreaker = finalCircuitTripped
        )

        return PriceCheckRunSummary(
            checkedCount = finalChecked,
            cacheHitCount = finalCacheHits,
            changeAlertsCount = finalAlerts,
            skippedCooldownCount = skippedCooldown,
            errorCount = finalErrors,
            stoppedByCircuitBreaker = finalCircuitTripped,
            summaryText = summaryText
        )
    }

    private suspend fun processSingleGame(
        game: FavoriteGame,
        activeCurrency: SupportedCurrency,
        preferences: AppPreferences,
        forceRefresh: Boolean,
        checkedCount: AtomicInteger,
        cacheHitCount: AtomicInteger,
        changeAlertsCount: AtomicInteger,
        errorCount: AtomicInteger,
        consecutiveErrors: AtomicInteger,
        stoppedByCircuitBreaker: AtomicBoolean,
        onAlertCreated: (PriceAlertDispatch) -> Unit
    ) {
        val gameUrl = game.url ?: return
        val currencyChanged = game.lastCheckedCurrency != null &&
            !game.lastCheckedCurrency.equals(activeCurrency.code, ignoreCase = true)

        // Do not send previous ETag if user switched currency or manually requested refresh
        val result = priceFetcher.fetchGamePrice(
            gameUrl = gameUrl,
            currency = activeCurrency,
            previousEtag = if (currencyChanged || forceRefresh) null else game.lastEtag,
            previousLastModified = if (currencyChanged || forceRefresh) null else game.lastModifiedHeader
        )

        val checkTime = clock()

        when (result) {
            is PriceFetchResult.NotModified -> {
                checkedCount.incrementAndGet()
                cacheHitCount.incrementAndGet()
                consecutiveErrors.set(0)
                favoriteGameDao.updatePriceTracking(
                    id = game.id,
                    lastKnownPrice = game.lastKnownPrice,
                    previousPrice = game.previousPrice,
                    currencyCode = game.lastCheckedCurrency ?: activeCurrency.code,
                    checkedAt = checkTime,
                    etag = result.etag,
                    lastModifiedHeader = result.lastModified,
                    trackingStatus = PriceTrackingStatus.TRACKED.storageKey
                )
            }

            is PriceFetchResult.Success -> {
                checkedCount.incrementAndGet()
                consecutiveErrors.set(0)

                val newPrice = result.price
                val currencyCode = result.currencyCode
                val oldPrice = if (game.lastCheckedCurrency.equals(currencyCode, ignoreCase = true)) {
                    game.lastKnownPrice
                } else {
                    null // Currency changed or first check -> establish fresh baseline safely
                }

                val hasMeaningfulChange = oldPrice != null && abs(newPrice - oldPrice) >= MIN_PRICE_DELTA

                favoriteGameDao.updatePriceTracking(
                    id = game.id,
                    lastKnownPrice = newPrice,
                    previousPrice = if (hasMeaningfulChange) oldPrice else game.previousPrice,
                    currencyCode = currencyCode,
                    checkedAt = checkTime,
                    etag = result.etag,
                    lastModifiedHeader = result.lastModified,
                    trackingStatus = PriceTrackingStatus.TRACKED.storageKey
                )

                recordPriceHistoryPoint(
                    gameId = game.id,
                    price = newPrice,
                    currencyCode = currencyCode,
                    recordedAt = checkTime,
                    forceRecord = hasMeaningfulChange
                )

                if (hasMeaningfulChange && oldPrice != null) {
                    val isDrop = newPrice < oldPrice
                    val shouldNotify = if (isDrop) {
                        preferences.notifyOnPriceDrop
                    } else {
                        preferences.notifyOnPriceRise
                    }

                    if (shouldNotify) {
                        val hitTarget = isDrop && game.targetPrice != null && newPrice <= game.targetPrice
                        val changeType = when {
                            hitTarget -> PriceChangeType.TARGET_HIT
                            isDrop -> PriceChangeType.PRICE_DROP
                            else -> PriceChangeType.PRICE_RISE
                        }

                        val formattedNew = FavoritesRepository.formatTargetPrice(newPrice)
                        val formattedOld = FavoritesRepository.formatTargetPrice(oldPrice)
                        val percentChange = if (oldPrice > 0.0) {
                            ((abs(newPrice - oldPrice) / oldPrice) * 100.0).roundToInt()
                        } else {
                            0
                        }

                        val alertTitle = when (changeType) {
                            PriceChangeType.TARGET_HIT -> "Hedef Fiyata Ulaştı: ${game.title}"
                            PriceChangeType.PRICE_DROP -> "Fiyat Düştü: ${game.title}"
                            PriceChangeType.PRICE_RISE -> "Fiyat Yükseldi: ${game.title}"
                            PriceChangeType.INFO -> game.title
                        }

                        val directionWord = if (isDrop) "düşüş" else "artış"
                        val percentPart = if (percentChange > 0) " · %$percentChange $directionWord" else ""
                        val alertMessage = "Güncel fiyat: $formattedNew $currencyCode (Önceki: $formattedOld $currencyCode$percentPart)"

                        val canonicalUrl = UrlSafetyValidator.buildCanonicalGamePriceUrl(gameUrl, activeCurrency) ?: gameUrl
                        val notificationId = notificationHistoryDao.insertNotification(
                            NotificationHistoryEntity(
                                title = alertTitle,
                                message = alertMessage,
                                relatedUrl = canonicalUrl,
                                createdAt = checkTime,
                                isRead = false,
                                changeType = changeType.storageKey,
                                gameTitle = game.title,
                                oldPrice = oldPrice,
                                newPrice = newPrice,
                                currencyCode = currencyCode
                            )
                        )
                        changeAlertsCount.incrementAndGet()
                        onAlertCreated(
                            PriceAlertDispatch(
                                notificationId = notificationId,
                                gameTitle = game.title,
                                title = alertTitle,
                                message = alertMessage,
                                relatedUrl = canonicalUrl,
                                changeType = changeType,
                                currentPrice = newPrice,
                                previousPrice = oldPrice,
                                currencyCode = currencyCode
                            )
                        )
                    }
                }
            }

            is PriceFetchResult.RateLimited -> {
                errorCount.incrementAndGet()
                stoppedByCircuitBreaker.set(true)
            }

            is PriceFetchResult.Unavailable -> {
                errorCount.incrementAndGet()
                val errs = consecutiveErrors.incrementAndGet()
                favoriteGameDao.updatePriceTracking(
                    id = game.id,
                    lastKnownPrice = game.lastKnownPrice,
                    previousPrice = game.previousPrice,
                    currencyCode = game.lastCheckedCurrency,
                    checkedAt = checkTime,
                    etag = game.lastEtag,
                    lastModifiedHeader = game.lastModifiedHeader,
                    trackingStatus = if (game.lastKnownPrice != null) {
                        PriceTrackingStatus.TRACKED.storageKey
                    } else {
                        PriceTrackingStatus.UNAVAILABLE.storageKey
                    }
                )
                if (errs >= CIRCUIT_BREAKER_THRESHOLD) {
                    stoppedByCircuitBreaker.set(true)
                }
            }
        }
    }

    private suspend fun recordPriceHistoryPoint(
        gameId: Long,
        price: Double,
        currencyCode: String,
        recordedAt: Long,
        forceRecord: Boolean
    ) {
        val dao = priceHistoryDao ?: return
        val latest = dao.getLatestPointForGame(gameId)
        val sameReadingRecently = !forceRecord &&
            latest != null &&
            latest.currencyCode.equals(currencyCode, ignoreCase = true) &&
            abs(latest.price - price) < MIN_PRICE_DELTA &&
            (recordedAt - latest.recordedAt) < HISTORY_DEDUP_WINDOW_MS

        if (sameReadingRecently) return

        dao.insertPoint(
            PriceHistoryEntity(
                gameId = gameId,
                price = price,
                currencyCode = currencyCode,
                recordedAt = recordedAt
            )
        )
        dao.pruneExcessForGame(gameId, MAX_HISTORY_POINTS_PER_GAME)
    }

    private fun categoryPriority(category: FavoriteCategory): Int = when (category) {
        FavoriteCategory.PRIORITY -> 0
        FavoriteCategory.WAITING_SALE -> 1
        FavoriteCategory.WISHLIST -> 2
        FavoriteCategory.BACKLOG -> 3
    }

    private fun buildSummaryText(
        checkedCount: Int,
        cacheHitCount: Int,
        changeAlertsCount: Int,
        skippedCooldownCount: Int,
        stoppedByCircuitBreaker: Boolean
    ): String {
        val parts = mutableListOf<String>()
        if (checkedCount > 0) {
            parts += "$checkedCount oyun kontrol edildi"
        }
        if (changeAlertsCount > 0) {
            parts += "$changeAlertsCount fiyat değişimi"
        }
        if (cacheHitCount > 0) {
            parts += "$cacheHitCount önbellek (304)"
        }
        if (checkedCount == 0 && skippedCooldownCount > 0) {
            parts += "$skippedCooldownCount oyun güncel (beklemede)"
        }
        if (stoppedByCircuitBreaker) {
            parts += "hız koruması duraklattı"
        }
        return parts.joinToString(" · ").ifEmpty { "Kontrol tamamlandı" }
    }

    companion object {
        const val MAX_GAMES_PER_WAKEUP = 12
        const val MAX_PARALLEL_MANUAL_CHECKS = 3
        const val CIRCUIT_BREAKER_THRESHOLD = 2
        const val MIN_PRICE_DELTA = 0.01
        const val DEFAULT_PACING_DELAY_MS = 600L
        const val HISTORY_DEDUP_WINDOW_MS = 30L * 60_000L
        const val MAX_HISTORY_POINTS_PER_GAME = 60
    }
}
