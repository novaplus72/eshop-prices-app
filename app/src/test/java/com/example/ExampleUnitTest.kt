package com.example

import com.example.data.FavoritesRepository
import com.example.data.RecentlyViewedRepository
import com.example.data.WatchlistBackupManager
import com.example.database.FavoriteGameDao
import com.example.database.FavoriteGameEntity
import com.example.database.NotificationHistoryDao
import com.example.database.NotificationHistoryEntity
import com.example.database.PriceHistoryDao
import com.example.database.PriceHistoryEntity
import com.example.database.RecentlyViewedDao
import com.example.database.RecentlyViewedEntity
import com.example.domain.AppPreferences
import com.example.domain.EShopPageContext
import com.example.domain.EShopSection
import com.example.domain.FavoriteCategory
import com.example.domain.PriceChangeType
import com.example.domain.PriceSyncInterval
import com.example.domain.PriceTrackingStatus
import com.example.domain.SupportedCurrency
import com.example.domain.ThemeMode
import com.example.domain.UrlSafetyValidator
import com.example.notifications.EShopPriceParser
import com.example.notifications.PriceFetchResult
import com.example.notifications.PriceFetcher
import com.example.notifications.PriceMonitorEngine
import com.example.webview.EShopSessionBridge
import com.example.webview.WebViewAdTrackerBlocker
import com.example.webview.WebViewOfflineCache
import java.io.ByteArrayInputStream
import java.nio.file.Files
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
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
    fun urlSafetyValidatorAndCanonicalPriceUrlWorkCorrectly() {
        assertTrue(UrlSafetyValidator.isTrustedEShopUrl("https://eshop-prices.com/?currency=TRY"))
        assertTrue(UrlSafetyValidator.isTrustedEShopUrl("https://www.eshop-prices.com/games/123-hades"))
        assertFalse(UrlSafetyValidator.isTrustedEShopUrl("http://eshop-prices.com/?currency=TRY"))
        assertFalse(UrlSafetyValidator.isTrustedEShopUrl("https://evil-eshop-prices.com/"))

        assertEquals(
            "https://eshop-prices.com/games/123-hades?currency=TRY",
            UrlSafetyValidator.buildCanonicalGamePriceUrl(
                "https://eshop-prices.com/games/123-hades?currency=USD",
                SupportedCurrency.TRY
            )
        )
        assertNull(
            UrlSafetyValidator.buildCanonicalGamePriceUrl(
                "https://evil.example.com/games/123-hades",
                SupportedCurrency.TRY
            )
        )
        assertNull(
            UrlSafetyValidator.buildCanonicalGamePriceUrl(
                "https://eshop-prices.com/games/on-sale?currency=TRY",
                SupportedCurrency.TRY
            )
        )

        assertTrue(UrlSafetyValidator.isValidOptionalUserUrl(""))
        assertTrue(UrlSafetyValidator.isValidOptionalUserUrl("https://eshop-prices.com/games/1-celeste"))
        assertTrue(UrlSafetyValidator.isSafeExternalUrl("https://www.nintendo.com/store/"))
        assertFalse(UrlSafetyValidator.isValidOptionalUserUrl("javascript:alert(1)"))
        assertFalse(UrlSafetyValidator.isValidOptionalUserUrl("file:///etc/passwd"))
        assertFalse(UrlSafetyValidator.isValidOptionalUserUrl("content://com.example/secret"))
        assertFalse(UrlSafetyValidator.isSafeExternalUrl("intent://scan/#Intent;end"))

        assertEquals(
            "123-hades",
            UrlSafetyValidator.extractEShopGameSlug("https://eshop-prices.com/games/123-hades?currency=TRY")
        )
        assertNull(UrlSafetyValidator.extractEShopGameSlug("https://eshop-prices.com/?currency=TRY"))
        assertNull(UrlSafetyValidator.extractEShopGameSlug("https://eshop-prices.com/games/on-sale?currency=TRY"))
        assertNull(UrlSafetyValidator.extractEShopGameSlug("https://eshop-prices.com/games/popular?currency=TRY"))

        assertEquals(EShopPageContext.HOME, UrlSafetyValidator.detectPageContext("https://eshop-prices.com/?currency=TRY"))
        assertEquals(EShopPageContext.ON_SALE, UrlSafetyValidator.detectPageContext("https://eshop-prices.com/games/on-sale?currency=TRY"))
        assertEquals(EShopPageContext.POPULAR, UrlSafetyValidator.detectPageContext("https://eshop-prices.com/games/popular?currency=TRY"))
        assertEquals(EShopPageContext.NEW_RELEASES, UrlSafetyValidator.detectPageContext("https://eshop-prices.com/games/new?currency=TRY"))
        assertEquals(EShopPageContext.ALL_PRICES, UrlSafetyValidator.detectPageContext("https://eshop-prices.com/prices?currency=TRY"))
        assertEquals(EShopPageContext.SEARCH, UrlSafetyValidator.detectPageContext("https://eshop-prices.com/games?q=Zelda&currency=TRY"))
        assertEquals(EShopPageContext.GAME_DETAIL, UrlSafetyValidator.detectPageContext("https://eshop-prices.com/games/123-hades?currency=TRY"))

        assertTrue(UrlSafetyValidator.isValidOptionalTargetPrice(""))
        assertEquals(250.5, UrlSafetyValidator.parseOptionalTargetPrice("250,5")!!, 0.001)
        assertEquals(199.0, UrlSafetyValidator.parseOptionalTargetPrice("199")!!, 0.001)
        assertFalse(UrlSafetyValidator.isValidOptionalTargetPrice("-10"))
        assertFalse(UrlSafetyValidator.isValidOptionalTargetPrice("abc"))
    }

    @Test
    fun adTrackerBlockerBlocksThirdPartyAdsWhileProtectingEShopAndNintendo() {
        // Known ad & tracker hosts and subdomains MUST be blocked
        assertTrue(WebViewAdTrackerBlocker.shouldBlockHost("securepubads.g.doubleclick.net"))
        assertTrue(WebViewAdTrackerBlocker.shouldBlockHost("pagead2.googlesyndication.com"))
        assertTrue(WebViewAdTrackerBlocker.shouldBlockHost("www.google-analytics.com"))
        assertTrue(WebViewAdTrackerBlocker.shouldBlockHost("static.criteo.net"))
        assertTrue(WebViewAdTrackerBlocker.shouldBlockHost("cdn.nitropay.com"))
        assertTrue(WebViewAdTrackerBlocker.shouldBlockHost("connect.facebook.net"))

        // First-party eShop-Prices, Nintendo artwork, and essential font/JS CDNs MUST NEVER be blocked
        assertFalse(WebViewAdTrackerBlocker.shouldBlockHost("eshop-prices.com"))
        assertFalse(WebViewAdTrackerBlocker.shouldBlockHost("www.eshop-prices.com"))
        assertFalse(WebViewAdTrackerBlocker.shouldBlockHost("cdn.eshop-prices.com"))
        assertFalse(WebViewAdTrackerBlocker.shouldBlockHost("assets.nintendo.com"))
        assertFalse(WebViewAdTrackerBlocker.shouldBlockHost("fs-prod-cdn.nintendo-europe.com"))
        assertFalse(WebViewAdTrackerBlocker.shouldBlockHost("fonts.googleapis.com"))
        assertFalse(WebViewAdTrackerBlocker.shouldBlockHost("fonts.gstatic.com"))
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
        assertTrue(normalized.contains("Android 14; Pixel 8 Build/AP1A)"))

        assertTrue(
            EShopSessionBridge.isCloudflareChallengePage(
                "https://eshop-prices.com/games/on-sale?currency=TRY",
                "Just a moment..."
            )
        )
        assertTrue(
            EShopSessionBridge.isCloudflareChallengePage(
                "https://eshop-prices.com/cdn-cgi/challenge-platform/h/b/orchestrate",
                null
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
    fun securityHardeningBlocksSpoofingPrivateHostsOversizedStreamsAndDeepJson() = runTest {
        // 1. User-info spoofing, non-443 ports, and CRLF injection blocked
        assertFalse(UrlSafetyValidator.isTrustedEShopUrl("https://evil.com@eshop-prices.com/games/1-hades"))
        assertFalse(UrlSafetyValidator.isTrustedEShopUrl("https://eshop-prices.com:8443/games/1-hades"))
        assertFalse(UrlSafetyValidator.isTrustedEShopUrl("https://eshop-prices.com/games/1-hades\r\nX-Test: 1"))
        assertFalse(UrlSafetyValidator.isSafeExternalUrl("https://trusted.com@evil.com/path"))

        // 2. Loopback, private network, and cloud metadata hosts blocked
        assertFalse(UrlSafetyValidator.isSafeExternalUrl("http://127.0.0.1/admin"))
        assertFalse(UrlSafetyValidator.isSafeExternalUrl("http://169.254.169.254/latest/meta-data/"))
        assertFalse(UrlSafetyValidator.isSafeExternalUrl("http://localhost:8080/"))
        assertFalse(UrlSafetyValidator.isSafeExternalUrl("http://192.168.1.1/router"))
        assertFalse(UrlSafetyValidator.isSafeExternalUrl("http://10.0.0.5/internal"))
        assertFalse(UrlSafetyValidator.isSafeExternalUrl("http://[::1]/"))

        // 3. Repository rejects unsafe URLs directly at the data boundary
        val repo = FavoritesRepository(FakeFavoriteGameDao())
        val rejected = runCatching {
            repo.addFavorite("Bad Link", "http://169.254.169.254/latest/meta-data/", null)
        }
        assertTrue(rejected.isFailure)

        // 4. HTTP header CRLF sanitization
        assertNull(UrlSafetyValidator.sanitizeHttpHeaderValue("\"v1\"\r\nInjected: yes"))
        assertEquals("\"v1\"", UrlSafetyValidator.sanitizeHttpHeaderValue("  \"v1\"  "))

        // 5. Bounded streaming reader rejects oversized files before full memory allocation
        val oversized = ByteArray(1024) { 'a'.code.toByte() }
        assertTrue(WatchlistBackupManager.readBoundedUtf8(ByteArrayInputStream(oversized), maxBytes = 512).isFailure)
        assertTrue(WatchlistBackupManager.readBoundedUtf8(ByteArrayInputStream(oversized), maxBytes = 2048).isSuccess)

        // 6. Deeply nested JSON-LD payload cannot crash the parser with StackOverflowError
        val deepNested = "<script type=\"application/ld+json\">" +
            "[".repeat(200) + "{\"price\":\"10.00\"}" + "]".repeat(200) +
            "</script>"
        assertNull(EShopPriceParser.parseLowestPrice(deepNested, SupportedCurrency.TRY))
    }

    @Test
    fun priceParserExtractsJsonLdMetaAndTablePricesCorrectly() {
        val jsonLdHtml = """
            <html><head>
            <script type="application/ld+json">
            {"@context":"https://schema.org","@type":"Product","name":"Hades",
             "offers":{"@type":"AggregateOffer","lowPrice":"179.99","highPrice":"499.00","priceCurrency":"TRY"}}
            </script>
            </head><body></body></html>
        """.trimIndent()
        val parsedJsonLd = EShopPriceParser.parseLowestPrice(jsonLdHtml, SupportedCurrency.TRY)
        assertNotNull(parsedJsonLd)
        assertEquals(179.99, parsedJsonLd!!.amount, 0.001)
        assertEquals("TRY", parsedJsonLd.currencyCode)

        val tableHtml = """
            <table>
              <tr><td class="price-value"><del>₺ 1.299,99</del> ₺ 649,50</td></tr>
              <tr><td class="price-value">₺ 799,00</td></tr>
            </table>
        """.trimIndent()
        val parsedTable = EShopPriceParser.parseLowestPrice(tableHtml, SupportedCurrency.TRY)
        assertNotNull(parsedTable)
        assertEquals(649.50, parsedTable!!.amount, 0.001)
        assertEquals("TRY", parsedTable.currencyCode)

        assertEquals(1299.99, EShopPriceParser.parseLocalizedNumber("1.299,99")!!, 0.001)
        assertEquals(1299.99, EShopPriceParser.parseLocalizedNumber("1,299.99")!!, 0.001)
        assertEquals(2500.0, EShopPriceParser.parseLocalizedNumber("2,500")!!, 0.001)
    }

    @Test
    fun priceMonitorEngineTracksBaselineDropsRisesCacheAndCooldowns() = runTest {
        val favoriteDao = FakeFavoriteGameDao()
        val notificationDao = FakeNotificationHistoryDao()
        val priceHistoryDao = FakePriceHistoryDao()
        val repo = FavoritesRepository(favoriteDao)

        var fakeNow = 1_000_000L
        val scriptedResults = ArrayDeque<PriceFetchResult>()
        val fakeFetcher = object : PriceFetcher {
            override suspend fun fetchGamePrice(
                gameUrl: String,
                currency: SupportedCurrency,
                previousEtag: String?,
                previousLastModified: String?
            ): PriceFetchResult = scriptedResults.removeFirst()
        }

        val engine = PriceMonitorEngine(
            favoriteGameDao = favoriteDao,
            notificationHistoryDao = notificationDao,
            priceFetcher = fakeFetcher,
            priceHistoryDao = priceHistoryDao,
            clock = { fakeNow },
            pacingDelayMs = 0L
        )

        val prefs = AppPreferences(
            currency = SupportedCurrency.TRY,
            priceAlertsEnabled = true,
            notifyOnPriceDrop = true,
            notifyOnPriceRise = true,
            syncInterval = PriceSyncInterval.EVERY_6_HOURS
        )

        // Add favorite with target price 200 TRY
        val gameId = repo.addFavorite(
            title = "Hades",
            rawUrl = "https://eshop-prices.com/games/123-hades?currency=TRY",
            rawNotes = null,
            targetPrice = 200.0,
            category = FavoriteCategory.WAITING_SALE
        )

        // 1. Initial check captures baseline (300 TRY) without firing a fake change notification
        scriptedResults.addLast(PriceFetchResult.Success(300.0, "TRY", etag = "\"v1\"", lastModified = null))
        val baselineRun = engine.runCheck(prefs, targetGameId = gameId)
        assertEquals(1, baselineRun.checkedCount)
        assertEquals(0, baselineRun.changeAlertsCount)
        assertEquals(300.0, favoriteDao.getFavoriteById(gameId)!!.lastKnownPrice!!, 0.001)
        assertEquals(PriceTrackingStatus.TRACKED.storageKey, favoriteDao.getFavoriteById(gameId)!!.trackingStatus)
        assertTrue(notificationDao.observeHistory().first().isEmpty())

        // 2. Automatic check 10 minutes later is skipped by smart cooldown (battery saver!)
        fakeNow += 10 * 60_000L
        val cooldownRun = engine.runCheck(prefs, forceRefresh = false)
        assertEquals(0, cooldownRun.checkedCount)
        assertEquals(1, cooldownRun.skippedCooldownCount)

        // 3. 4 hours later -> HTTP 304 Not Modified zero-parse cache hit
        fakeNow += 4 * 3_600_000L
        scriptedResults.addLast(PriceFetchResult.NotModified(etag = "\"v1\"", lastModified = null))
        val cacheRun = engine.runCheck(prefs)
        assertEquals(1, cacheRun.cacheHitCount)
        assertEquals(0, cacheRun.changeAlertsCount)

        // 4. Price drops to 180 TRY (below 200 TRY target!) -> TARGET_HIT alert with current price
        fakeNow += 4 * 3_600_000L
        scriptedResults.addLast(PriceFetchResult.Success(180.0, "TRY", etag = "\"v2\"", lastModified = null))
        val dropRun = engine.runCheck(prefs)
        assertEquals(1, dropRun.changeAlertsCount)
        val dropNotif = notificationDao.observeHistory().first().first()
        assertEquals(PriceChangeType.TARGET_HIT.storageKey, dropNotif.changeType)
        assertEquals(180.0, dropNotif.newPrice!!, 0.001)
        assertEquals(300.0, dropNotif.oldPrice!!, 0.001)
        assertTrue(dropNotif.message.contains("180 TRY"))

        // 5. Price rises to 260 TRY -> PRICE_RISE alert with current price
        fakeNow += 4 * 3_600_000L
        scriptedResults.addLast(PriceFetchResult.Success(260.0, "TRY", etag = "\"v3\"", lastModified = null))
        val riseRun = engine.runCheck(prefs)
        assertEquals(1, riseRun.changeAlertsCount)
        val riseNotif = notificationDao.observeHistory().first().first()
        assertEquals(PriceChangeType.PRICE_RISE.storageKey, riseNotif.changeType)
        assertEquals(260.0, riseNotif.newPrice!!, 0.001)
        assertEquals(180.0, riseNotif.oldPrice!!, 0.001)
        assertTrue(riseNotif.message.contains("260 TRY"))

        // 6. Currency switched to USD -> re-baselines cleanly without fake drop/rise notification
        fakeNow += 60_000L
        scriptedResults.addLast(PriceFetchResult.Success(9.99, "USD", etag = "\"v4\"", lastModified = null))
        val usdRun = engine.runCheck(prefs.copy(currency = SupportedCurrency.USD))
        assertEquals(1, usdRun.checkedCount)
        assertEquals(0, usdRun.changeAlertsCount)
        assertEquals(9.99, favoriteDao.getFavoriteById(gameId)!!.lastKnownPrice!!, 0.001)
        assertEquals("USD", favoriteDao.getFavoriteById(gameId)!!.lastCheckedCurrency)

        // 7. Real price history points recorded (300 TRY, 180 TRY, 260 TRY, 9.99 USD) and deduplicated within 30 min
        val historyBeforeDedup = priceHistoryDao.observeHistoryForGame(gameId).first()
        assertEquals(4, historyBeforeDedup.size)
        assertEquals(300.0, historyBeforeDedup[0].price, 0.001)
        assertEquals(180.0, historyBeforeDedup[1].price, 0.001)
        assertEquals(260.0, historyBeforeDedup[2].price, 0.001)
        assertEquals(9.99, historyBeforeDedup[3].price, 0.001)

        // Force refresh 5 minutes later with identical price should NOT spam duplicate history point
        fakeNow += 5 * 60_000L
        scriptedResults.addLast(PriceFetchResult.Success(9.99, "USD", etag = "\"v5\"", lastModified = null))
        engine.runCheck(prefs.copy(currency = SupportedCurrency.USD), forceRefresh = true)
        assertEquals(4, priceHistoryDao.observeHistoryForGame(gameId).first().size)
    }

    @Test
    fun priceMonitorEngineParallelForceRefreshChecksMultipleGames() = runTest {
        val favoriteDao = FakeFavoriteGameDao()
        val notificationDao = FakeNotificationHistoryDao()
        val priceHistoryDao = FakePriceHistoryDao()
        val repo = FavoritesRepository(favoriteDao)

        val slugsToPrices = mapOf(
            "1-hades" to 199.0,
            "2-celeste" to 129.0,
            "3-hollow-knight" to 149.0,
            "4-dead-cells" to 249.0,
            "5-stardew" to 179.0
        )
        for ((slug, _) in slugsToPrices) {
            repo.addFavorite(
                title = slug,
                rawUrl = "https://eshop-prices.com/games/$slug?currency=TRY",
                rawNotes = null
            )
        }

        val fakeFetcher = object : PriceFetcher {
            override suspend fun fetchGamePrice(
                gameUrl: String,
                currency: SupportedCurrency,
                previousEtag: String?,
                previousLastModified: String?
            ): PriceFetchResult {
                val slug = UrlSafetyValidator.extractEShopGameSlug(gameUrl)
                val price = slugsToPrices[slug] ?: return PriceFetchResult.Unavailable("missing")
                return PriceFetchResult.Success(price, currency.code, etag = "\"$slug\"", lastModified = null)
            }
        }

        val engine = PriceMonitorEngine(
            favoriteGameDao = favoriteDao,
            notificationHistoryDao = notificationDao,
            priceFetcher = fakeFetcher,
            priceHistoryDao = priceHistoryDao,
            clock = { 5_000_000L },
            pacingDelayMs = 0L
        )

        val summary = engine.runCheck(
            preferences = AppPreferences(currency = SupportedCurrency.TRY),
            forceRefresh = true
        )
        assertEquals(5, summary.checkedCount)
        assertEquals(0, summary.errorCount)
        assertFalse(summary.stoppedByCircuitBreaker)
        assertEquals(5, priceHistoryDao.observeAllHistory().first().size)
        val trackedPrices = favoriteDao.getAllFavoritesSnapshot().associate { it.gameSlug to it.lastKnownPrice }
        for ((slug, expectedPrice) in slugsToPrices) {
            assertEquals(expectedPrice, trackedPrices[slug]!!, 0.001)
        }
    }

    @Test
    fun watchlistJsonBackupRoundTripsSafelyAndSkipsDuplicatesAndUnsafeUrls() = runTest {
        val sourceDao = FakeFavoriteGameDao()
        val sourceRepo = FavoritesRepository(sourceDao)

        sourceRepo.addFavorite(
            title = "Hades",
            rawUrl = "https://eshop-prices.com/games/123-hades?currency=TRY",
            rawNotes = "Harika indirim",
            targetPrice = 200.0,
            category = FavoriteCategory.PRIORITY
        )
        sourceRepo.addFavorite(
            title = "Celeste",
            rawUrl = "https://eshop-prices.com/games/456-celeste?currency=TRY",
            rawNotes = null,
            targetPrice = 120.0,
            category = FavoriteCategory.WAITING_SALE
        )

        val backupJson = sourceRepo.buildJsonBackup(SupportedCurrency.TRY)
        assertTrue(backupJson.contains("Hades"))
        assertTrue(backupJson.contains("Celeste"))

        // Import into a target repository that already contains Hades -> skips Hades, imports Celeste
        val targetDao = FakeFavoriteGameDao()
        val targetRepo = FavoritesRepository(targetDao)
        targetRepo.addFavorite(
            title = "Hades (Existing)",
            rawUrl = "https://eshop-prices.com/games/123-hades?currency=USD",
            rawNotes = null
        )

        val summary = targetRepo.importFromJsonBackup(backupJson).getOrThrow()
        assertEquals(1, summary.importedCount)
        assertEquals(1, summary.skippedDuplicatesCount)
        assertEquals(0, summary.skippedInvalidCount)
        assertEquals(2, targetRepo.favorites.first().size)

        // Malicious/invalid backup payload rejects unsafe URL schemes and blank titles
        val hostileJson = """
            {
              "schemaVersion": 1,
              "exportedAt": 123456,
              "currencyCode": "TRY",
              "games": [
                {"title": "XSS Attempt", "url": "javascript:alert(1)"},
                {"title": "File Attempt", "url": "file:///etc/passwd"},
                {"title": "   ", "url": "https://eshop-prices.com/games/789-blank"},
                {"title": "Stardew Valley", "url": "https://eshop-prices.com/games/777-stardew", "targetPrice": 150.0}
              ]
            }
        """.trimIndent()
        val hostileSummary = targetRepo.importFromJsonBackup(hostileJson).getOrThrow()
        assertEquals(1, hostileSummary.importedCount)
        assertEquals(0, hostileSummary.skippedDuplicatesCount)
        assertEquals(3, hostileSummary.skippedInvalidCount)
        assertTrue(WatchlistBackupManager.decodeBackup("{invalid").isFailure)
    }

    @Test
    fun favoritesRepositorySupportsAddEditPinExportAndDelete() = runTest {
        val dao = FakeFavoriteGameDao()
        val repo = FavoritesRepository(dao)

        assertTrue(repo.favorites.first().isEmpty())
        assertNull(repo.buildShareableExportText(SupportedCurrency.TRY))

        val id = repo.addFavorite(
            title = "  Hollow Knight  ",
            rawUrl = "https://eshop-prices.com/games/500-hollow-knight",
            rawNotes = "İndirim bekle",
            targetPrice = 200.0,
            category = FavoriteCategory.WAITING_SALE
        )

        val saved = repo.favorites.first().single()
        assertEquals("Hollow Knight", saved.title)
        assertEquals("500-hollow-knight", saved.gameSlug)
        assertEquals(200.0, saved.targetPrice!!, 0.001)
        assertEquals(FavoriteCategory.WAITING_SALE, saved.category)
        assertFalse(saved.isPinned)

        repo.togglePinned(saved)
        val pinned = repo.pinnedFavorites.first()
        assertEquals(1, pinned.size)
        assertTrue(pinned.first().isPinned)

        repo.updateFavorite(
            existing = pinned.first(),
            title = "Hollow Knight: Voidheart",
            rawUrl = saved.url,
            rawNotes = "Öncelikli",
            targetPrice = 175.0,
            category = FavoriteCategory.PRIORITY
        )
        val updated = repo.favorites.first().single()
        assertEquals("Hollow Knight: Voidheart", updated.title)
        assertEquals(175.0, updated.targetPrice!!, 0.001)
        assertEquals(FavoriteCategory.PRIORITY, updated.category)

        val exportText = repo.buildShareableExportText(SupportedCurrency.TRY)
        assertNotNull(exportText)
        assertTrue(exportText!!.contains("Hollow Knight: Voidheart"))
        assertTrue(exportText.contains("175 TRY"))

        repo.removeFavorite(id)
        assertTrue(repo.favorites.first().isEmpty())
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

            // 1. Reject non-product listing URLs and untrusted domains
            assertFalse(
                cache.cacheProductPageHtml(
                    rawUrl = "https://eshop-prices.com/games/on-sale?currency=TRY",
                    rawTitle = "On Sale",
                    currency = SupportedCurrency.TRY,
                    html = validHtml
                )
            )
            assertFalse(
                cache.cacheProductPageHtml(
                    rawUrl = "https://evil.example.com/games/123-hades",
                    rawTitle = "Hades",
                    currency = SupportedCurrency.TRY,
                    html = validHtml
                )
            )

            // 2. Reject Cloudflare challenge HTML even on a valid product URL
            val challengeHtml = "<html><head><title>Just a moment...</title></head>" +
                "<body><div class=\"cf-turnstile\">Performing security verification</div>" +
                "padding ".repeat(30) + "</body></html>"
            assertFalse(
                cache.cacheProductPageHtml(
                    rawUrl = "https://eshop-prices.com/games/123-hades?currency=TRY",
                    rawTitle = "Just a moment...",
                    currency = SupportedCurrency.TRY,
                    html = challengeHtml
                )
            )

            // 3. Cache valid product page & verify exact and slug fallback lookup
            assertTrue(
                cache.cacheProductPageHtml(
                    rawUrl = "https://eshop-prices.com/games/123-hades?currency=TRY",
                    rawTitle = "Hades - eShop-Prices",
                    currency = SupportedCurrency.TRY,
                    html = validHtml
                )
            )
            assertTrue(cache.hasCachedPage("https://eshop-prices.com/games/123-hades?currency=TRY", SupportedCurrency.TRY))
            // Slug fallback when requesting the same game in another currency while offline
            val fallbackLookup = cache.readCachedHtml("https://eshop-prices.com/games/123-hades?currency=USD", SupportedCurrency.USD)
            assertNotNull(fallbackLookup)
            assertEquals("Hades", fallbackLookup!!.first.title)
            assertTrue(String(fallbackLookup.second, Charsets.UTF_8).contains("<h1>Hades</h1>"))
            assertTrue("123-hades" in cache.cachedSlugsFlow.value)

            // 4. LRU eviction when exceeding maxEntries = 2
            now += 10_000L
            assertTrue(
                cache.cacheProductPageHtml(
                    rawUrl = "https://eshop-prices.com/games/456-celeste?currency=TRY",
                    rawTitle = "Celeste - eShop-Prices",
                    currency = SupportedCurrency.TRY,
                    html = validHtml.replace("Hades", "Celeste")
                )
            )
            // Touch Hades so Celeste becomes the least recently accessed
            now += 10_000L
            assertNotNull(cache.readCachedHtml("https://eshop-prices.com/games/123-hades?currency=TRY", SupportedCurrency.TRY))

            now += 10_000L
            assertTrue(
                cache.cacheProductPageHtml(
                    rawUrl = "https://eshop-prices.com/games/789-hollow-knight?currency=TRY",
                    rawTitle = "Hollow Knight - eShop-Prices",
                    currency = SupportedCurrency.TRY,
                    html = validHtml.replace("Hades", "Hollow Knight")
                )
            )

            assertEquals(2, cache.cachedPagesFlow.value.size)
            assertTrue(cache.hasCachedPage("https://eshop-prices.com/games/123-hades?currency=TRY", SupportedCurrency.TRY))
            assertTrue(cache.hasCachedPage("https://eshop-prices.com/games/789-hollow-knight?currency=TRY", SupportedCurrency.TRY))
            assertFalse(cache.hasCachedPage("https://eshop-prices.com/games/456-celeste?currency=TRY", SupportedCurrency.TRY))

            // 5. Persistence across fresh instance reload from disk
            val reloaded = WebViewOfflineCache(cacheDir = tempDir, maxEntries = 2)
            assertEquals(2, reloaded.cachedPagesFlow.value.size)
            assertTrue(reloaded.hasCachedPage("https://eshop-prices.com/games/789-hollow-knight?currency=TRY"))

            // 6. Clear removes all files and resets flows
            reloaded.clearAll()
            assertTrue(reloaded.cachedPagesFlow.value.isEmpty())
            assertEquals(0L, reloaded.totalSizeBytesFlow.value)
        } finally {
            tempDir.deleteRecursively()
        }
    }

    private class FakeFavoriteGameDao : FavoriteGameDao {
        private val items = MutableStateFlow<List<FavoriteGameEntity>>(emptyList())
        private var nextId = 1L

        override fun observeAllFavorites(): Flow<List<FavoriteGameEntity>> = items

        override suspend fun getAllFavoritesSnapshot(): List<FavoriteGameEntity> = items.value

        override suspend fun getFavoriteById(id: Long): FavoriteGameEntity? =
            items.value.firstOrNull { it.id == id }

        override fun observePinnedFavorites(): Flow<List<FavoriteGameEntity>> =
            items.map { list -> list.filter { it.isPinned } }

        override fun observeFavoritesCount(): Flow<Int> = items.map { it.size }

        override suspend fun insertFavorite(entity: FavoriteGameEntity): Long {
            val assignedId = if (entity.id == 0L) nextId++ else entity.id
            val record = entity.copy(id = assignedId)
            items.value = listOf(record) + items.value.filterNot { it.id == assignedId }
            return assignedId
        }

        override suspend fun updateFavorite(entity: FavoriteGameEntity) {
            items.value = items.value.map { if (it.id == entity.id) entity else it }
        }

        override suspend fun setPinned(id: Long, pinned: Boolean) {
            items.value = items.value.map { if (it.id == id) it.copy(isPinned = pinned) else it }
        }

        override suspend fun updatePriceTracking(
            id: Long,
            lastKnownPrice: Double?,
            previousPrice: Double?,
            currencyCode: String?,
            checkedAt: Long,
            etag: String?,
            lastModifiedHeader: String?,
            trackingStatus: String
        ) {
            items.value = items.value.map {
                if (it.id == id) {
                    it.copy(
                        lastKnownPrice = lastKnownPrice,
                        previousPrice = previousPrice,
                        lastCheckedCurrency = currencyCode,
                        lastCheckedAt = checkedAt,
                        lastEtag = etag,
                        lastModifiedHeader = lastModifiedHeader,
                        trackingStatus = trackingStatus
                    )
                } else {
                    it
                }
            }
        }

        override suspend fun deleteById(id: Long) {
            items.value = items.value.filterNot { it.id == id }
        }
    }

    private class FakeNotificationHistoryDao : NotificationHistoryDao {
        private val items = MutableStateFlow<List<NotificationHistoryEntity>>(emptyList())
        private var nextId = 1L

        override fun observeHistory(): Flow<List<NotificationHistoryEntity>> = items

        override fun observeUnreadCount(): Flow<Int> = items.map { list -> list.count { !it.isRead } }

        override suspend fun insertNotification(entity: NotificationHistoryEntity): Long {
            val assignedId = if (entity.id == 0L) nextId++ else entity.id
            val record = entity.copy(id = assignedId)
            items.value = listOf(record) + items.value.filterNot { it.id == assignedId }
            return assignedId
        }

        override suspend fun markAsRead(id: Long) {
            items.value = items.value.map { if (it.id == id) it.copy(isRead = true) else it }
        }

        override suspend fun markAllAsRead() {
            items.value = items.value.map { it.copy(isRead = true) }
        }

        override suspend fun clearAll() {
            items.value = emptyList()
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

    private class FakePriceHistoryDao : PriceHistoryDao {
        private val items = MutableStateFlow<List<PriceHistoryEntity>>(emptyList())
        private var nextId = 1L

        override fun observeAllHistory(): Flow<List<PriceHistoryEntity>> =
            items.map { list -> list.sortedBy { it.recordedAt } }

        override fun observeHistoryForGame(gameId: Long): Flow<List<PriceHistoryEntity>> =
            items.map { list -> list.filter { it.gameId == gameId }.sortedBy { it.recordedAt } }

        override suspend fun getLatestPointForGame(gameId: Long): PriceHistoryEntity? =
            items.value.filter { it.gameId == gameId }.maxByOrNull { it.recordedAt }

        override suspend fun insertPoint(entity: PriceHistoryEntity): Long {
            val assignedId = if (entity.id == 0L) nextId++ else entity.id
            val record = entity.copy(id = assignedId)
            items.value = items.value + record
            return assignedId
        }

        override suspend fun pruneExcessForGame(gameId: Long, maxPoints: Int) {
            val keepIds = items.value
                .filter { it.gameId == gameId }
                .sortedByDescending { it.recordedAt }
                .take(maxPoints)
                .map { it.id }
                .toSet()
            items.value = items.value.filter { it.gameId != gameId || it.id in keepIds }
        }
    }
}
