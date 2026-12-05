package com.example.data

import com.example.database.CollectionGameDao
import com.example.database.CollectionGameEntity
import com.example.database.RecentlyViewedDao
import com.example.database.RecentlyViewedEntity
import com.example.domain.CollectionGame
import com.example.domain.GameCollectionStatus
import com.example.domain.PriceSnapshot
import com.example.domain.RecentlyViewedItem
import com.example.domain.SupportedCurrency
import com.example.domain.UrlSafetyValidator
import java.util.Locale
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

class GameCollectionRepository(
    private val collectionGameDao: CollectionGameDao
) {
    val games: Flow<List<CollectionGame>> =
        collectionGameDao.observeAllGames().map { entities ->
            entities.map { it.toDomain() }
        }

    suspend fun addGame(
        title: String,
        rawUrl: String?,
        status: GameCollectionStatus = GameCollectionStatus.TO_BUY,
        notedPrice: Double? = null,
        targetBudget: Double? = null,
        currencyCode: String = SupportedCurrency.TRY.code,
        storeRegion: String? = null,
        rating: Int? = null,
        rawNotes: String? = null,
        isPinned: Boolean = false,
        isPriceTracked: Boolean = false,
        initialPriceHistory: List<PriceSnapshot> = emptyList()
    ): Long {
        val cleanTitle = title.trim().take(180)
        require(cleanTitle.isNotEmpty()) { "Oyun adı boş olamaz" }
        val normalizedUrl = rawUrl?.let { UrlSafetyValidator.normalizeOptionalUrl(it) }
        require(normalizedUrl == null || UrlSafetyValidator.isValidOptionalUserUrl(normalizedUrl)) {
            "Geçersiz veya güvenli olmayan URL"
        }
        val cleanNotes = rawNotes?.trim()?.take(400)?.takeIf { it.isNotEmpty() }
        val cleanRegion = storeRegion?.trim()?.take(48)?.takeIf { it.isNotEmpty() }
        val safeNotedPrice = notedPrice?.takeIf { it.isFinite() && it > 0.0 }
        val safeTargetBudget = targetBudget?.takeIf { it.isFinite() && it > 0.0 }
        val safeRating = rating?.takeIf { it in 1..5 }
        val safeCurrency = SupportedCurrency.fromCode(currencyCode).code
        val slug = UrlSafetyValidator.extractEShopGameSlug(normalizedUrl)
        val now = System.currentTimeMillis()
        val history = appendSnapshotIfChanged(
            existingHistory = initialPriceHistory,
            newPrice = safeNotedPrice,
            currencyCode = safeCurrency,
            recordedAt = now
        )

        return collectionGameDao.insertGame(
            CollectionGameEntity(
                title = cleanTitle,
                url = normalizedUrl,
                gameSlug = slug,
                status = status.storageKey,
                notedPrice = safeNotedPrice,
                targetBudget = safeTargetBudget,
                currencyCode = safeCurrency,
                storeRegion = cleanRegion,
                rating = safeRating,
                notes = cleanNotes,
                isPinned = isPinned,
                isPriceTracked = isPriceTracked,
                priceHistoryJson = CollectionGameEntity.encodePriceHistory(history),
                createdAt = now,
                updatedAt = now
            )
        )
    }

    suspend fun updateGame(
        existing: CollectionGame,
        title: String,
        rawUrl: String?,
        status: GameCollectionStatus,
        notedPrice: Double?,
        targetBudget: Double?,
        currencyCode: String,
        storeRegion: String?,
        rating: Int?,
        rawNotes: String?,
        isPriceTracked: Boolean = existing.isPriceTracked
    ) {
        val cleanTitle = title.trim().take(180)
        require(cleanTitle.isNotEmpty()) { "Oyun adı boş olamaz" }
        val normalizedUrl = rawUrl?.let { UrlSafetyValidator.normalizeOptionalUrl(it) }
        require(normalizedUrl == null || UrlSafetyValidator.isValidOptionalUserUrl(normalizedUrl)) {
            "Geçersiz veya güvenli olmayan URL"
        }
        val cleanNotes = rawNotes?.trim()?.take(400)?.takeIf { it.isNotEmpty() }
        val cleanRegion = storeRegion?.trim()?.take(48)?.takeIf { it.isNotEmpty() }
        val safeNotedPrice = notedPrice?.takeIf { it.isFinite() && it > 0.0 }
        val safeTargetBudget = targetBudget?.takeIf { it.isFinite() && it > 0.0 }
        val safeRating = rating?.takeIf { it in 1..5 }
        val safeCurrency = SupportedCurrency.fromCode(currencyCode).code
        val slug = UrlSafetyValidator.extractEShopGameSlug(normalizedUrl)
        val now = System.currentTimeMillis()
        val updatedHistory = appendSnapshotIfChanged(
            existingHistory = existing.priceHistory,
            newPrice = safeNotedPrice,
            currencyCode = safeCurrency,
            recordedAt = now
        )

        collectionGameDao.updateGame(
            CollectionGameEntity.fromDomain(
                existing.copy(
                    title = cleanTitle,
                    url = normalizedUrl,
                    gameSlug = slug,
                    status = status,
                    notedPrice = safeNotedPrice,
                    targetBudget = safeTargetBudget,
                    currencyCode = safeCurrency,
                    storeRegion = cleanRegion,
                    rating = safeRating,
                    notes = cleanNotes,
                    isPriceTracked = isPriceTracked,
                    priceHistory = updatedHistory,
                    updatedAt = now
                )
            )
        )
    }

    suspend fun updateStatus(game: CollectionGame, newStatus: GameCollectionStatus) {
        collectionGameDao.updateStatus(
            id = game.id,
            status = newStatus.storageKey,
            updatedAt = System.currentTimeMillis()
        )
    }

    suspend fun togglePinned(game: CollectionGame) {
        collectionGameDao.setPinned(
            id = game.id,
            pinned = !game.isPinned,
            updatedAt = System.currentTimeMillis()
        )
    }

    suspend fun setPriceTracked(game: CollectionGame, tracked: Boolean) {
        collectionGameDao.setPriceTracked(
            id = game.id,
            tracked = tracked,
            updatedAt = System.currentTimeMillis()
        )
    }

    suspend fun setPriceTrackedBatch(ids: Set<Long>, tracked: Boolean) {
        if (ids.isEmpty()) return
        collectionGameDao.setPriceTrackedForIds(
            ids = ids.toList(),
            tracked = tracked,
            updatedAt = System.currentTimeMillis()
        )
    }

    suspend fun updateStatusBatch(ids: Set<Long>, newStatus: GameCollectionStatus) {
        if (ids.isEmpty()) return
        collectionGameDao.updateStatusForIds(
            ids = ids.toList(),
            status = newStatus.storageKey,
            updatedAt = System.currentTimeMillis()
        )
    }

    suspend fun removeGamesBatch(ids: Set<Long>) {
        if (ids.isEmpty()) return
        collectionGameDao.deleteByIds(ids.toList())
    }

    suspend fun restoreGame(game: CollectionGame): Long {
        return collectionGameDao.insertGame(CollectionGameEntity.fromDomain(game))
    }

    suspend fun removeGame(id: Long) {
        collectionGameDao.deleteById(id)
    }

    suspend fun buildJsonBackup(currency: SupportedCurrency): String {
        val list = collectionGameDao.getAllGamesSnapshot().map { it.toDomain() }
        return CollectionBackupManager.encodeBackup(games = list, currency = currency)
    }

    suspend fun importFromJsonBackup(rawJson: String): Result<CollectionImportSummary> {
        val payload = CollectionBackupManager.decodeBackup(rawJson).getOrElse { error ->
            return Result.failure(error)
        }
        val existing = collectionGameDao.getAllGamesSnapshot().map { it.toDomain() }
        val existingSlugs = existing.mapNotNull { it.gameSlug?.lowercase(Locale.ROOT) }.toMutableSet()
        val existingTitles = existing.map { it.title.trim().lowercase(Locale.ROOT) }.toMutableSet()

        var imported = 0
        var duplicates = 0
        var invalid = 0

        for (rawItem in payload.games) {
            val clean = CollectionBackupManager.sanitizeItem(rawItem)
            if (clean == null) {
                invalid++
                continue
            }
            val slug = UrlSafetyValidator.extractEShopGameSlug(clean.url)?.lowercase(Locale.ROOT)
            val titleKey = clean.title.lowercase(Locale.ROOT)
            val isDuplicate = (slug != null && slug in existingSlugs) || titleKey in existingTitles
            if (isDuplicate) {
                duplicates++
                continue
            }

            addGame(
                title = clean.title,
                rawUrl = clean.url,
                status = GameCollectionStatus.fromKey(clean.status),
                notedPrice = clean.notedPrice,
                targetBudget = clean.targetBudget,
                currencyCode = clean.currencyCode,
                storeRegion = clean.storeRegion,
                rating = clean.rating,
                rawNotes = clean.notes,
                isPinned = clean.isPinned,
                isPriceTracked = clean.isPriceTracked,
                initialPriceHistory = clean.priceHistory
            )
            if (slug != null) existingSlugs += slug
            existingTitles += titleKey
            imported++
        }

        return Result.success(
            CollectionImportSummary(
                importedCount = imported,
                skippedDuplicatesCount = duplicates,
                skippedInvalidCount = invalid
            )
        )
    }

    suspend fun buildShareableExportText(currency: SupportedCurrency): String? {
        val list = games.first()
        if (list.isEmpty()) return null
        val sb = StringBuilder()
        sb.appendLine("eShop Radar — Oyun Koleksiyonum (${list.size})")
        sb.appendLine()
        list.forEachIndexed { index, game ->
            val statusLabel = when (game.status) {
                GameCollectionStatus.TO_BUY -> "Alınacak"
                GameCollectionStatus.WAITING_DEAL -> "İndirim Bekliyor"
                GameCollectionStatus.PLAYING -> "Oynanıyor"
                GameCollectionStatus.COMPLETED -> "Tamamlandı"
            }
            sb.append("${index + 1}. [${statusLabel}] ${game.title}")
            val cur = game.currencyCode.ifBlank { currency.code }
            game.notedPrice?.let { price ->
                sb.append(" · Fiyat: ${formatAmount(price)} $cur")
            }
            game.targetBudget?.let { budget ->
                sb.append(" (Bütçe: ${formatAmount(budget)} $cur)")
            }
            game.storeRegion?.let { region ->
                sb.append(" · Bölge: $region")
            }
            sb.appendLine()
            if (!game.url.isNullOrBlank()) {
                sb.appendLine("   ${game.url}")
            }
            if (!game.notes.isNullOrBlank()) {
                sb.appendLine("   Not: ${game.notes}")
            }
        }
        return sb.toString().trimEnd()
    }

    companion object {
        private val TR_LOCALE = Locale.forLanguageTag("tr-TR")

        fun appendSnapshotIfChanged(
            existingHistory: List<PriceSnapshot>,
            newPrice: Double?,
            currencyCode: String,
            recordedAt: Long = System.currentTimeMillis()
        ): List<PriceSnapshot> {
            val cleanHistory = existingHistory
                .filter { it.price.isFinite() && it.price > 0.0 }
                .sortedBy { it.recordedAt }
                .takeLast(30)
            if (newPrice == null || !newPrice.isFinite() || newPrice <= 0.0) {
                return cleanHistory
            }
            val safeCurrency = SupportedCurrency.fromCode(currencyCode).code
            val last = cleanHistory.lastOrNull()
            val priceUnchanged = last != null &&
                kotlin.math.abs(last.price - newPrice) < 0.005 &&
                last.currencyCode.equals(safeCurrency, ignoreCase = true)
            if (priceUnchanged) {
                return cleanHistory
            }
            return (cleanHistory + PriceSnapshot(
                price = newPrice,
                currencyCode = safeCurrency,
                recordedAt = recordedAt
            )).takeLast(30)
        }

        fun formatAmount(amount: Double): String {
            return if (amount % 1.0 == 0.0) {
                amount.toLong().toString()
            } else {
                String.format(TR_LOCALE, "%.2f", amount)
            }
        }
    }
}

class RecentlyViewedRepository(
    private val recentlyViewedDao: RecentlyViewedDao
) {
    val recentlyViewed: Flow<List<RecentlyViewedItem>> =
        recentlyViewedDao.observeRecentlyViewed().map { entities ->
            entities.map { it.toDomain() }
        }

    /**
     * Records a game detail page visited inside the live eShop-Prices WebView using only
     * standard WebView navigation metadata (URL + page title), never DOM scraping.
     */
    suspend fun recordPageVisit(url: String, pageTitle: String?) {
        if (!UrlSafetyValidator.isEShopGameDetailUrl(url)) return
        val cleanedTitle = pageTitle
            ?.replace(" - eShop-Prices", "", ignoreCase = true)
            ?.replace(" | eShop-Prices", "", ignoreCase = true)
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
            ?: UrlSafetyValidator.extractEShopGameSlug(url)
                ?.replace('-', ' ')
                ?.replaceFirstChar { it.uppercase() }
            ?: return

        recentlyViewedDao.upsertRecentlyViewed(
            RecentlyViewedEntity(
                url = url,
                title = cleanedTitle,
                viewedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun clearRecentlyViewed() {
        recentlyViewedDao.clearAll()
    }
}
