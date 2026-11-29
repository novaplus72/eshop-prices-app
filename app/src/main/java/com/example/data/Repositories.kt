package com.example.data

import com.example.database.FavoriteGameDao
import com.example.database.FavoriteGameEntity
import com.example.database.NotificationHistoryDao
import com.example.database.PriceHistoryDao
import com.example.database.RecentlyViewedDao
import com.example.database.RecentlyViewedEntity
import com.example.domain.FavoriteCategory
import com.example.domain.FavoriteGame
import com.example.domain.NotificationEntry
import com.example.domain.PriceHistoryPoint
import com.example.domain.PriceTrackingStatus
import com.example.domain.RecentlyViewedItem
import com.example.domain.SupportedCurrency
import com.example.domain.UrlSafetyValidator
import java.util.Locale
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

class FavoritesRepository(
    private val favoriteGameDao: FavoriteGameDao
) {
    val favorites: Flow<List<FavoriteGame>> =
        favoriteGameDao.observeAllFavorites().map { entities ->
            entities.map { it.toDomain() }
        }

    val pinnedFavorites: Flow<List<FavoriteGame>> =
        favoriteGameDao.observePinnedFavorites().map { entities ->
            entities.map { it.toDomain() }
        }

    val favoritesCount: Flow<Int> = favoriteGameDao.observeFavoritesCount()

    suspend fun hasTrackableFavorites(): Boolean =
        favoriteGameDao.getAllFavoritesSnapshot().any { it.toDomain().isTrackable }

    suspend fun addFavorite(
        title: String,
        rawUrl: String?,
        rawNotes: String?,
        targetPrice: Double? = null,
        category: FavoriteCategory = FavoriteCategory.WISHLIST,
        isPinned: Boolean = false
    ): Long {
        val cleanTitle = title.trim().take(180)
        require(cleanTitle.isNotEmpty()) { "Oyun adı boş olamaz" }
        val normalizedUrl = rawUrl?.let { UrlSafetyValidator.normalizeOptionalUrl(it) }
        require(normalizedUrl == null || UrlSafetyValidator.isValidOptionalUserUrl(normalizedUrl)) {
            "Geçersiz veya güvenli olmayan URL"
        }
        val cleanNotes = rawNotes?.trim()?.take(400)?.takeIf { it.isNotEmpty() }
        val safeTargetPrice = targetPrice?.takeIf { it.isFinite() && it > 0.0 }
        val slug = UrlSafetyValidator.extractEShopGameSlug(normalizedUrl)
        val initialStatus = if (slug != null && UrlSafetyValidator.isEShopGameDetailUrl(normalizedUrl)) {
            PriceTrackingStatus.PENDING
        } else {
            PriceTrackingStatus.NO_URL
        }

        return favoriteGameDao.insertFavorite(
            FavoriteGameEntity(
                title = cleanTitle,
                url = normalizedUrl,
                notes = cleanNotes,
                gameSlug = slug,
                addedAt = System.currentTimeMillis(),
                targetPrice = safeTargetPrice,
                isPinned = isPinned,
                category = category.storageKey,
                trackingStatus = initialStatus.storageKey
            )
        )
    }

    suspend fun updateFavorite(
        existing: FavoriteGame,
        title: String,
        rawUrl: String?,
        rawNotes: String?,
        targetPrice: Double?,
        category: FavoriteCategory
    ) {
        val cleanTitle = title.trim().take(180)
        require(cleanTitle.isNotEmpty()) { "Oyun adı boş olamaz" }
        val normalizedUrl = rawUrl?.let { UrlSafetyValidator.normalizeOptionalUrl(it) }
        require(normalizedUrl == null || UrlSafetyValidator.isValidOptionalUserUrl(normalizedUrl)) {
            "Geçersiz veya güvenli olmayan URL"
        }
        val cleanNotes = rawNotes?.trim()?.take(400)?.takeIf { it.isNotEmpty() }
        val safeTargetPrice = targetPrice?.takeIf { it.isFinite() && it > 0.0 }
        val slug = UrlSafetyValidator.extractEShopGameSlug(normalizedUrl)
        val urlChanged = normalizedUrl != existing.url
        val updatedStatus = when {
            slug == null || !UrlSafetyValidator.isEShopGameDetailUrl(normalizedUrl) -> PriceTrackingStatus.NO_URL
            urlChanged -> PriceTrackingStatus.PENDING
            else -> existing.trackingStatus
        }

        favoriteGameDao.updateFavorite(
            FavoriteGameEntity.fromDomain(
                existing.copy(
                    title = cleanTitle,
                    url = normalizedUrl,
                    notes = cleanNotes,
                    gameSlug = slug,
                    targetPrice = safeTargetPrice,
                    category = category,
                    lastKnownPrice = if (urlChanged) null else existing.lastKnownPrice,
                    previousPrice = if (urlChanged) null else existing.previousPrice,
                    lastEtag = if (urlChanged) null else existing.lastEtag,
                    lastModifiedHeader = if (urlChanged) null else existing.lastModifiedHeader,
                    trackingStatus = updatedStatus
                )
            )
        )
    }

    suspend fun togglePinned(game: FavoriteGame) {
        favoriteGameDao.setPinned(game.id, !game.isPinned)
    }

    suspend fun restoreFavorite(game: FavoriteGame): Long {
        return favoriteGameDao.insertFavorite(FavoriteGameEntity.fromDomain(game))
    }

    suspend fun removeFavorite(id: Long) {
        favoriteGameDao.deleteById(id)
    }

    /**
     * Builds a portable JSON backup string of all saved favorites.
     */
    suspend fun buildJsonBackup(currency: SupportedCurrency): String {
        val list = favoriteGameDao.getAllFavoritesSnapshot().map { it.toDomain() }
        return WatchlistBackupManager.encodeBackup(favorites = list, currency = currency)
    }

    /**
     * Imports favorites from a JSON backup while validating URLs and skipping duplicates
     * (matched by eShop game slug or case-insensitive title).
     */
    suspend fun importFromJsonBackup(rawJson: String): Result<WatchlistImportSummary> {
        val payload = WatchlistBackupManager.decodeBackup(rawJson).getOrElse { error ->
            return Result.failure(error)
        }
        val existing = favoriteGameDao.getAllFavoritesSnapshot().map { it.toDomain() }
        val existingSlugs = existing.mapNotNull { it.gameSlug?.lowercase() }.toMutableSet()
        val existingTitles = existing.map { it.title.trim().lowercase() }.toMutableSet()

        var imported = 0
        var duplicates = 0
        var invalid = 0

        for (rawItem in payload.games) {
            val clean = WatchlistBackupManager.sanitizeItem(rawItem)
            if (clean == null) {
                invalid++
                continue
            }
            val slug = UrlSafetyValidator.extractEShopGameSlug(clean.url)?.lowercase()
            val titleKey = clean.title.lowercase()
            val isDuplicate = (slug != null && slug in existingSlugs) || titleKey in existingTitles
            if (isDuplicate) {
                duplicates++
                continue
            }

            addFavorite(
                title = clean.title,
                rawUrl = clean.url,
                rawNotes = clean.notes,
                targetPrice = clean.targetPrice,
                category = FavoriteCategory.fromKey(clean.category),
                isPinned = clean.isPinned
            )
            if (slug != null) existingSlugs += slug
            existingTitles += titleKey
            imported++
        }

        return Result.success(
            WatchlistImportSummary(
                importedCount = imported,
                skippedDuplicatesCount = duplicates,
                skippedInvalidCount = invalid
            )
        )
    }

    /**
     * Builds a clean Turkish plain-text export summary of locally saved favorites for sharing.
     */
    suspend fun buildShareableExportText(currency: SupportedCurrency): String? {
        val list = favorites.first()
        if (list.isEmpty()) return null
        val sb = StringBuilder()
        sb.appendLine("eShop Radar — Favori Oyunlarım (${list.size})")
        sb.appendLine()
        list.forEachIndexed { index, game ->
            val pinMark = if (game.isPinned) "★ " else ""
            sb.append("${index + 1}. $pinMark${game.title}")
            game.lastKnownPrice?.let { live ->
                val cur = game.lastCheckedCurrency ?: currency.code
                sb.append(" [Güncel: ${formatTargetPrice(live)} $cur]")
            }
            game.targetPrice?.let { price ->
                val formatted = formatTargetPrice(price)
                sb.append(" (Hedef: $formatted ${currency.code})")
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
        private val TR_LOCALE = Locale("tr", "TR")

        fun formatTargetPrice(price: Double): String {
            return if (price % 1.0 == 0.0) {
                price.toLong().toString()
            } else {
                String.format(TR_LOCALE, "%.2f", price)
            }
        }
    }
}

class PriceHistoryRepository(
    private val priceHistoryDao: PriceHistoryDao
) {
    val historyByGameId: Flow<Map<Long, List<PriceHistoryPoint>>> =
        priceHistoryDao.observeAllHistory().map { entities ->
            entities.map { it.toDomain() }.groupBy { it.gameId }
        }

    fun observeHistoryForGame(gameId: Long): Flow<List<PriceHistoryPoint>> =
        priceHistoryDao.observeHistoryForGame(gameId).map { entities ->
            entities.map { it.toDomain() }
        }
}

class NotificationsRepository(
    private val notificationHistoryDao: NotificationHistoryDao
) {
    val history: Flow<List<NotificationEntry>> =
        notificationHistoryDao.observeHistory().map { entities ->
            entities.map { it.toDomain() }
        }

    val unreadCount: Flow<Int> = notificationHistoryDao.observeUnreadCount()

    suspend fun markAsRead(id: Long) {
        notificationHistoryDao.markAsRead(id)
    }

    suspend fun markAllAsRead() {
        notificationHistoryDao.markAllAsRead()
    }

    suspend fun clearHistory() {
        notificationHistoryDao.clearAll()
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
