package com.example

import com.example.data.CollectionBackupManager
import com.example.data.GameCollectionRepository
import com.example.data.RecentlyViewedRepository
import com.example.database.CollectionGameDao
import com.example.database.CollectionGameEntity
import com.example.database.RecentlyViewedDao
import com.example.database.RecentlyViewedEntity
import com.example.domain.CollectionSummary
import com.example.domain.EShopPageContext
import com.example.domain.EShopSection
import com.example.domain.GameCollectionStatus
import com.example.domain.SupportedCurrency
import com.example.domain.ThemeMode
import com.example.domain.UrlSafetyValidator
import com.example.webview.EShopSessionBridge
import com.example.webview.WebViewAdTrackerBlocker
import com.example.webview.WebViewOfflineCache
import java.io.ByteArrayInputStream
import java.nio.file.Files
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {

    @Test
    fun defaultCurrencySectionsAndThemeMatchRequirements() {
        assertEquals(ThemeMode.DARK, ThemeMode.fromKey(null))
        assertEquals(ThemeMode.LIGHT, ThemeMode.fromKey("light"))
        assertEquals(ThemeMode.SYSTEM, ThemeMode.fromKey("system"))

        assertEquals(SupportedCurrency.TRY, SupportedCurrency.fromCode(null))
        assertEquals("Türk Lirası", SupportedCurrency.TRY.displayName)
        assertEquals(
            "https://eshop-prices.com/?currency=TRY",
            SupportedCurrency.TRY.buildEShopPricesHomeUrl()
        )
        assertEquals(
            "https://eshop-prices.com/?currency=TRY",
            EShopSection.HOME.buildUrl(SupportedCurrency.TRY)
        )
        assertEquals(
            "https://eshop-prices.com/games/on-sale?currency=TRY",
            EShopSection.ON_SALE.buildUrl(SupportedCurrency.TRY)
        )
        assertEquals(
            "https://eshop-prices.com/games?q=Hollow+Knight&currency=TRY",
            UrlSafetyValidator.buildEShopSearchUrl("Hollow Knight", SupportedCurrency.TRY)
        )
    }

    @Test
    fun urlSafetyValidatorAndSecurityHardeningWorkCorrectly() = runTest {
        assertTrue(UrlSafetyValidator.isTrustedEShopUrl("https://eshop-prices.com/?currency=TRY"))
        assertTrue(UrlSafetyValidator.isTrustedEShopUrl("https://www.eshop-prices.com/games/123-hades"))
        assertFalse(UrlSafetyValidator.isTrustedEShopUrl("http://eshop-prices.com/?currency=TRY"))
        assertFalse(UrlSafetyValidator.isTrustedEShopUrl("https://evil-eshop-prices.com/"))
        assertFalse(UrlSafetyValidator.isTrustedEShopUrl("https://evil.com@eshop-prices.com/games/1-hades"))
        assertFalse(UrlSafetyValidator.isTrustedEShopUrl("https://eshop-prices.com:8443/games/1-hades"))
        assertFalse(UrlSafetyValidator.isTrustedEShopUrl("https://eshop-prices.com/games/1-hades\r\nX-Test: 1"))

        assertTrue(UrlSafetyValidator.isValidOptionalUserUrl(""))
        assertTrue(UrlSafetyValidator.isValidOptionalUserUrl("https://eshop-prices.com/games/1-celeste"))
        assertTrue(UrlSafetyValidator.isSafeExternalUrl("https://www.nintendo.com/store/"))
        assertFalse(UrlSafetyValidator.isValidOptionalUserUrl("javascript:alert(1)"))
        assertFalse(UrlSafetyValidator.isValidOptionalUserUrl("file:///etc/passwd"))
        assertFalse(UrlSafetyValidator.isValidOptionalUserUrl("content://com.example/secret"))
        assertFalse(UrlSafetyValidator.isSafeExternalUrl("intent://scan/#Intent;end"))
        assertFalse(UrlSafetyValidator.isSafeExternalUrl("http://127.0.0.1/admin"))
        assertFalse(UrlSafetyValidator.isSafeExternalUrl("http://169.254.169.254/latest/meta-data/"))
        assertFalse(UrlSafetyValidator.isSafeExternalUrl("http://localhost:8080/"))

        assertEquals(
            "123-hades",
            UrlSafetyValidator.extractEShopGameSlug("https://eshop-prices.com/games/123-hades?currency=TRY")
        )
        assertNull(UrlSafetyValidator.extractEShopGameSlug("https://eshop-prices.com/?currency=TRY"))
        assertNull(UrlSafetyValidator.extractEShopGameSlug("https://eshop-prices.com/games/on-sale?currency=TRY"))

        assertEquals(EShopPageContext.HOME, UrlSafetyValidator.detectPageContext("https://eshop-prices.com/?currency=TRY"))
        assertEquals(EShopPageContext.ON_SALE, UrlSafetyValidator.detectPageContext("https://eshop-prices.com/games/on-sale?currency=TRY"))
        assertEquals(EShopPageContext.POPULAR, UrlSafetyValidator.detectPageContext("https://eshop-prices.com/games/popular?currency=TRY"))
        assertEquals(EShopPageContext.NEW_RELEASES, UrlSafetyValidator.detectPageContext("https://eshop-prices.com/games/new?currency=TRY"))
        assertEquals(EShopPageContext.ALL_PRICES, UrlSafetyValidator.detectPageContext("https://eshop-prices.com/prices?currency=TRY"))
        assertEquals(EShopPageContext.SEARCH, UrlSafetyValidator.detectPageContext("https://eshop-prices.com/games?q=Zelda&currency=TRY"))
        assertEquals(EShopPageContext.GAME_DETAIL, UrlSafetyValidator.detectPageContext("https://eshop-prices.com/games/123-hades?currency=TRY"))

        // Repository rejects unsafe URLs at data boundary
        val repo = GameCollectionRepository(FakeCollectionGameDao())
        val rejected = runCatching {
            repo.addGame(title = "Bad Link", rawUrl = "http://169.254.169.254/latest/meta-data/")
        }
        assertTrue(rejected.isFailure)

        // Bounded streaming reader rejects oversized backup streams
        val oversized = ByteArray(1024) { 'a'.code.toByte() }
        assertTrue(CollectionBackupManager.readBoundedUtf8(ByteArrayInputStream(oversized), maxBytes = 512).isFailure)
        assertTrue(CollectionBackupManager.readBoundedUtf8(ByteArrayInputStream(oversized), maxBytes = 2048).isSuccess)
    }

    @Test
    fun adTrackerBlockerBlocksThirdPartyAdsWhileProtectingEShopAndNintendo() {
        assertTrue(WebViewAdTrackerBlocker.shouldBlockHost("securepubads.g.doubleclick.net"))
        assertTrue(WebViewAdTrackerBlocker.shouldBlockHost("pagead2.googlesyndication.com"))
        assertTrue(WebViewAdTrackerBlocker.shouldBlockHost("www.google-analytics.com"))
        assertTrue(WebViewAdTrackerBlocker.shouldBlockHost("static.criteo.net"))
        assertTrue(WebViewAdTrackerBlocker.shouldBlockHost("cdn.nitropay.com"))
        assertTrue(WebViewAdTrackerBlocker.shouldBlockHost("connect.facebook.net"))

        assertFalse(WebViewAdTrackerBlocker.shouldBlockHost("eshop-prices.com"))
        assertFalse(WebViewAdTrackerBlocker.shouldBlockHost("www.eshop-prices.com"))
        assertFalse(WebViewAdTrackerBlocker.shouldBlockHost("assets.nintendo.com"))
        assertFalse(WebViewAdTrackerBlocker.shouldBlockHost("challenges.cloudflare.com"))
        assertFalse(WebViewAdTrackerBlocker.shouldBlockHost(null))
        assertFalse(WebViewAdTrackerBlocker.shouldBlockHost(""))
    }

    @Test
    fun sessionBridgeNormalizesWebViewUserAgentAndDetectsCloudflareChallenge() {
        val rawWebViewUa =
            "Mozilla/5.0 (Linux; Android 14; Pixel 8 Build/AP1A; wv) AppleWebKit/537.36 (KHTML, like Gecko) Version/4.0 Chrome/131.0.6778.135 Mobile Safari/537.36"
        val normalized = EShopSessionBridge.normalizeChromeUserAgent(rawWebViewUa)
        assertFalse(normalized.contains("; wv"))
        assertTrue(normalized.contains("Chrome/131.0.6778.135"))

        assertTrue(
            EShopSessionBridge.isCloudflareChallengePage(
                "https://eshop-prices.com/games/on-sale?currency=TRY",
                "Just a moment..."
            )
        )
        assertFalse(
            EShopSessionBridge.isCloudflareChallengePage(
                "https://eshop-prices.com/games/123-hades?currency=TRY",
                "Hades - eShop-Prices"
            )
        )
    }

    @Test
    fun gameCollectionRepositoryManagesLifecycleBudgetSummaryAndShareExport() = runTest {
        val dao = FakeCollectionGameDao()
        val repo = GameCollectionRepository(dao)

        assertTrue(repo.games.first().isEmpty())
        assertNull(repo.buildShareableExportText(SupportedCurrency.TRY))

        val hadesId = repo.addGame(
            title = "  Hades  ",
            rawUrl = "https://eshop-prices.com/games/123-hades?currency=TRY",
            status = GameCollectionStatus.TO_BUY,
            notedPrice = 180.0,
            targetBudget = 200.0,
            currencyCode = "TRY",
            storeRegion = "Japonya",
            rating = 5,
            rawNotes = "İndirimde al"
        )
        val celesteId = repo.addGame(
            title = "Celeste",
            rawUrl = "https://eshop-prices.com/games/456-celeste?currency=TRY",
            status = GameCollectionStatus.WAITING_DEAL,
            notedPrice = null,
            targetBudget = 120.0,
            currencyCode = "TRY",
            storeRegion = "Polonya"
        )
        repo.addGame(
            title = "Zelda: Tears of the Kingdom",
            rawUrl = null,
            status = GameCollectionStatus.PLAYING,
            notedPrice = 1800.0,
            targetBudget = null,
            currencyCode = "TRY"
        )

        val allGames = repo.games.first()
        assertEquals(3, allGames.size)

        val summary = CollectionSummary.fromGames(allGames)
        assertEquals(3, summary.totalCount)
        assertEquals(1, summary.toBuyCount)
        assertEquals(1, summary.waitingDealCount)
        assertEquals(1, summary.playingCount)
        assertEquals(0, summary.completedCount)
        // Planned spend sums TO_BUY (180) + WAITING_DEAL (120 target budget fallback) = 300; PLAYING excluded
        assertEquals(300.0, summary.plannedSpendTotal, 0.001)
        assertEquals(2, summary.plannedItemsWithCostCount)
        assertEquals(1, summary.withinBudgetCount)

        val hades = allGames.first { it.id == hadesId }
        assertEquals("Hades", hades.title)
        assertEquals("123-hades", hades.gameSlug)
        assertTrue(hades.isWithinBudget)
        assertEquals("Japonya", hades.storeRegion)

        // Status transition TO_BUY -> COMPLETED reduces planned spend
        repo.updateStatus(hades, GameCollectionStatus.COMPLETED)
        val afterComplete = CollectionSummary.fromGames(repo.games.first())
        assertEquals(1, afterComplete.completedCount)
        assertEquals(120.0, afterComplete.plannedSpendTotal, 0.001)

        // Pin & share text export
        val celeste = repo.games.first().first { it.id == celesteId }
        repo.togglePinned(celeste)
        assertTrue(repo.games.first().first { it.id == celesteId }.isPinned)

        val shareText = repo.buildShareableExportText(SupportedCurrency.TRY)
        assertNotNull(shareText)
        assertTrue(shareText!!.contains("Oyun Koleksiyonum"))
        assertTrue(shareText.contains("Hades"))
        assertTrue(shareText.contains("Polonya"))

        repo.removeGame(hadesId)
        assertEquals(2, repo.games.first().size)
    }

    @Test
    fun collectionJsonBackupRoundTripsSafelyAndRejectsUnsafeUrls() = runTest {
        val sourceRepo = GameCollectionRepository(FakeCollectionGameDao())
        sourceRepo.addGame(
            title = "Hades",
            rawUrl = "https://eshop-prices.com/games/123-hades?currency=TRY",
            status = GameCollectionStatus.TO_BUY,
            notedPrice = 199.0,
            targetBudget = 220.0,
            storeRegion = "Japonya",
            rating = 5,
            rawNotes = "Harika"
        )
        sourceRepo.addGame(
            title = "Hollow Knight",
            rawUrl = "https://eshop-prices.com/games/500-hollow-knight?currency=TRY",
            status = GameCollectionStatus.PLAYING,
            notedPrice = 149.0
        )

        val backupJson = sourceRepo.buildJsonBackup(SupportedCurrency.TRY)
        assertTrue(backupJson.contains("Hades"))
        assertTrue(backupJson.contains("Hollow Knight"))

        val targetRepo = GameCollectionRepository(FakeCollectionGameDao())
        targetRepo.addGame(
            title = "Hades (Existing)",
            rawUrl = "https://eshop-prices.com/games/123-hades?currency=USD"
        )

        val importSummary = targetRepo.importFromJsonBackup(backupJson).getOrThrow()
        assertEquals(1, importSummary.importedCount)
        assertEquals(1, importSummary.skippedDuplicatesCount)
        assertEquals(0, importSummary.skippedInvalidCount)
        assertEquals(2, targetRepo.games.first().size)

        val hostileJson = """
            {
              "schemaVersion": 2,
              "exportedAt": 123456,
              "currencyCode": "TRY",
              "games": [
                {"title": "XSS Attempt", "url": "javascript:alert(1)"},
                {"title": "File Attempt", "url": "file:///etc/passwd"},
                {"title": "   ", "url": "https://eshop-prices.com/games/789-blank"},
                {"title": "Stardew Valley", "url": "https://eshop-prices.com/games/777-stardew", "status": "COMPLETED", "rating": 5}
              ]
            }
        """.trimIndent()
        val hostileSummary = targetRepo.importFromJsonBackup(hostileJson).getOrThrow()
        assertEquals(1, hostileSummary.importedCount)
        assertEquals(0, hostileSummary.skippedDuplicatesCount)
        assertEquals(3, hostileSummary.skippedInvalidCount)
        assertTrue(CollectionBackupManager.decodeBackup("{invalid").isFailure)
    }

    @Test
    fun recentlyViewedRepositoryStartsEmptyAndOnlyRecordsGamePages() = runTest {
        val dao = FakeRecentlyViewedDao()
        val repo = RecentlyViewedRepository(dao)

        assertTrue(repo.recentlyViewed.first().isEmpty())

        repo.recordPageVisit("https://eshop-prices.com/?currency=TRY", "eShop-Prices")
        assertTrue(repo.recentlyViewed.first().isEmpty())

        repo.recordPageVisit(
            "https://eshop-prices.com/games/123-hades?currency=TRY",
            "Hades - eShop-Prices"
        )
        val recent = repo.recentlyViewed.first()
        assertEquals(1, recent.size)
        assertEquals("Hades", recent.first().title)

        repo.clearRecentlyViewed()
        assertTrue(repo.recentlyViewed.first().isEmpty())
    }

    @Test
    fun webViewOfflineCacheStoresRetrievesEvictsAndRejectsInvalidOrChallengePages() {
        val tempDir = Files.createTempDirectory("eshop_offline_cache_test").toFile()
        try {
            var now = 1_000_000L
            val cache = WebViewOfflineCache(
                cacheDir = tempDir,
                maxEntries = 2,
                maxTotalBytes = 1024 * 1024L,
                clock = { now }
            )

            val validHtml = "<html><head><title>Hades - eShop-Prices</title></head>" +
                "<body><h1>Hades</h1><p>" + "Price comparison data ".repeat(20) + "</p></body></html>"

            assertFalse(
                cache.cacheProductPageHtml(
                    rawUrl = "https://eshop-prices.com/games/on-sale?currency=TRY",
                    rawTitle = "On Sale",
                    currency = SupportedCurrency.TRY,
                    html = validHtml
                )
            )
            assertTrue(
                cache.cacheProductPageHtml(
                    rawUrl = "https://eshop-prices.com/games/123-hades?currency=TRY",
                    rawTitle = "Hades - eShop-Prices",
                    currency = SupportedCurrency.TRY,
                    html = validHtml
                )
            )
            assertTrue(cache.hasCachedPage("https://eshop-prices.com/games/123-hades?currency=TRY", SupportedCurrency.TRY))
            val fallbackLookup = cache.readCachedHtml("https://eshop-prices.com/games/123-hades?currency=USD", SupportedCurrency.USD)
            assertNotNull(fallbackLookup)
            assertEquals("Hades", fallbackLookup!!.first.title)

            now += 10_000L
            assertTrue(
                cache.cacheProductPageHtml(
                    rawUrl = "https://eshop-prices.com/games/456-celeste?currency=TRY",
                    rawTitle = "Celeste - eShop-Prices",
                    currency = SupportedCurrency.TRY,
                    html = validHtml.replace("Hades", "Celeste")
                )
            )
            cache.clearAll()
            assertTrue(cache.cachedPagesFlow.value.isEmpty())
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun optInPriceTrackingRecordsHistorySnapshotsAndBatchOperations() = runTest {
        val dao = FakeCollectionGameDao()
        val repo = GameCollectionRepository(dao)

        val hadesId = repo.addGame(
            title = "Hades",
            rawUrl = "https://eshop-prices.com/games/123-hades?currency=TRY",
            status = GameCollectionStatus.WAITING_DEAL,
            notedPrice = 200.0,
            targetBudget = 160.0,
            isPriceTracked = true
        )
        val celesteId = repo.addGame(
            title = "Celeste",
            rawUrl = "https://eshop-prices.com/games/456-celeste?currency=TRY",
            status = GameCollectionStatus.TO_BUY,
            notedPrice = 120.0,
            targetBudget = 100.0,
            isPriceTracked = false
        )

        var hades = repo.games.first().first { it.id == hadesId }
        assertTrue(hades.isPriceTracked)
        assertEquals(1, hades.priceHistory.size)
        assertFalse(hades.isTargetHit)

        // Update price down from 200 -> 150 (under 160 budget)
        repo.updateGame(
            existing = hades,
            title = hades.title,
            rawUrl = hades.url,
            status = hades.status,
            notedPrice = 150.0,
            targetBudget = hades.targetBudget,
            currencyCode = hades.currencyCode,
            storeRegion = hades.storeRegion,
            rating = hades.rating,
            rawNotes = hades.notes
        )
        hades = repo.games.first().first { it.id == hadesId }
        assertEquals(2, hades.priceHistory.size)
        assertEquals(150.0, hades.lowestRecordedPrice ?: 0.0, 0.001)
        assertEquals(200.0, hades.highestRecordedPrice ?: 0.0, 0.001)
        assertEquals(-25, hades.latestPriceDeltaPercent)
        assertTrue(hades.isTargetHit)

        // Duplicate identical price should not add redundant snapshot
        repo.updateGame(
            existing = hades,
            title = hades.title,
            rawUrl = hades.url,
            status = hades.status,
            notedPrice = 150.0,
            targetBudget = hades.targetBudget,
            currencyCode = hades.currencyCode,
            storeRegion = hades.storeRegion,
            rating = hades.rating,
            rawNotes = hades.notes
        )
        assertEquals(2, repo.games.first().first { it.id == hadesId }.priceHistory.size)

        val summary = CollectionSummary.fromGames(repo.games.first())
        assertEquals(1, summary.trackedCount)
        assertEquals(1, summary.targetHitTrackedCount)

        // Batch track + batch status + batch delete
        repo.setPriceTrackedBatch(setOf(celesteId), true)
        assertTrue(repo.games.first().first { it.id == celesteId }.isPriceTracked)

        repo.updateStatusBatch(setOf(hadesId, celesteId), GameCollectionStatus.PLAYING)
        assertTrue(repo.games.first().all { it.status == GameCollectionStatus.PLAYING })

        repo.removeGamesBatch(setOf(celesteId))
        assertEquals(1, repo.games.first().size)
    }

    private class FakeCollectionGameDao : CollectionGameDao {
        private val items = MutableStateFlow<List<CollectionGameEntity>>(emptyList())
        private var nextId = 1L

        override fun observeAllGames(): Flow<List<CollectionGameEntity>> = items

        override suspend fun getAllGamesSnapshot(): List<CollectionGameEntity> = items.value

        override suspend fun getGameById(id: Long): CollectionGameEntity? =
            items.value.firstOrNull { it.id == id }

        override suspend fun insertGame(entity: CollectionGameEntity): Long {
            val assignedId = if (entity.id == 0L) nextId++ else entity.id
            val record = entity.copy(id = assignedId)
            items.value = listOf(record) + items.value.filterNot { it.id == assignedId }
            return assignedId
        }

        override suspend fun updateGame(entity: CollectionGameEntity) {
            items.value = items.value.map { if (it.id == entity.id) entity else it }
        }

        override suspend fun updateStatus(id: Long, status: String, updatedAt: Long) {
            items.value = items.value.map {
                if (it.id == id) it.copy(status = status, updatedAt = updatedAt) else it
            }
        }

        override suspend fun setPinned(id: Long, pinned: Boolean, updatedAt: Long) {
            items.value = items.value.map {
                if (it.id == id) it.copy(isPinned = pinned, updatedAt = updatedAt) else it
            }
        }

        override suspend fun setPriceTracked(id: Long, tracked: Boolean, updatedAt: Long) {
            items.value = items.value.map {
                if (it.id == id) it.copy(isPriceTracked = tracked, updatedAt = updatedAt) else it
            }
        }

        override suspend fun setPriceTrackedForIds(ids: List<Long>, tracked: Boolean, updatedAt: Long) {
            val idSet = ids.toSet()
            items.value = items.value.map {
                if (it.id in idSet) it.copy(isPriceTracked = tracked, updatedAt = updatedAt) else it
            }
        }

        override suspend fun updateStatusForIds(ids: List<Long>, status: String, updatedAt: Long) {
            val idSet = ids.toSet()
            items.value = items.value.map {
                if (it.id in idSet) it.copy(status = status, updatedAt = updatedAt) else it
            }
        }

        override suspend fun deleteByIds(ids: List<Long>) {
            val idSet = ids.toSet()
            items.value = items.value.filterNot { it.id in idSet }
        }

        override suspend fun deleteById(id: Long) {
            items.value = items.value.filterNot { it.id == id }
        }
    }

    private class FakeRecentlyViewedDao : RecentlyViewedDao {
        private val items = MutableStateFlow<List<RecentlyViewedEntity>>(emptyList())

        override fun observeRecentlyViewed(): Flow<List<RecentlyViewedEntity>> = items

        override suspend fun upsertRecentlyViewed(entity: RecentlyViewedEntity) {
            items.value = listOf(entity) + items.value.filterNot { it.url == entity.url }
        }

        override suspend fun clearAll() {
            items.value = emptyList()
        }
    }
}
