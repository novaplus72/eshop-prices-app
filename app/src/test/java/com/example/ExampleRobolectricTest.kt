package com.example

import android.content.Context
import android.net.Uri
import android.webkit.SslErrorHandler
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.FavoritesRepository
import com.example.data.RecentlyViewedRepository
import com.example.database.EShopRadarDatabase
import com.example.domain.SupportedCurrency
import com.example.domain.ThemeMode
import com.example.domain.UrlSafetyValidator
import com.example.domain.WebViewErrorState
import com.example.webview.EShopWebViewClient
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    private lateinit var context: Context
    private lateinit var database: EShopRadarDatabase

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        database = Room.inMemoryDatabaseBuilder(
            context,
            EShopRadarDatabase::class.java
        ).allowMainThreadQueries().build()
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun `app name matches eShop Radar`() {
        assertEquals("eShop Radar", context.getString(R.string.app_name))
    }

    @Test
    fun `default currency builds TRY eShop-Prices URL`() {
        assertEquals(
            "https://eshop-prices.com/?currency=TRY",
            SupportedCurrency.TRY.buildEShopPricesHomeUrl()
        )
        assertEquals(ThemeMode.DARK, ThemeMode.fromKey(null))
        assertEquals(SupportedCurrency.TRY, SupportedCurrency.fromCode(null))
    }

    @Test
    fun `url safety validator enforces trusted origin and blocks unsafe schemes`() {
        assertTrue(UrlSafetyValidator.isTrustedEShopUrl("https://eshop-prices.com/?currency=TRY"))
        assertTrue(UrlSafetyValidator.isTrustedEShopUrl("https://www.eshop-prices.com/games/123-hades"))
        assertFalse(UrlSafetyValidator.isTrustedEShopUrl("http://eshop-prices.com/?currency=TRY"))
        assertFalse(UrlSafetyValidator.isTrustedEShopUrl("https://evil-eshop-prices.com/"))

        assertTrue(UrlSafetyValidator.isValidOptionalUserUrl(""))
        assertTrue(UrlSafetyValidator.isValidOptionalUserUrl("https://eshop-prices.com/games/1-celeste"))
        assertFalse(UrlSafetyValidator.isValidOptionalUserUrl("javascript:alert(1)"))
        assertFalse(UrlSafetyValidator.isValidOptionalUserUrl("file:///etc/passwd"))
        assertFalse(UrlSafetyValidator.isValidOptionalUserUrl("content://com.example/secret"))

        assertEquals(
            "123-hades",
            UrlSafetyValidator.extractEShopGameSlug("https://eshop-prices.com/games/123-hades?currency=TRY")
        )
        assertNull(
            UrlSafetyValidator.extractEShopGameSlug("https://eshop-prices.com/?currency=TRY")
        )
    }

    @Test
    fun `room favorites repository adds and removes local games`() = runTest {
        val repo = FavoritesRepository(database.favoriteGameDao())
        assertTrue(repo.favorites.first().isEmpty())

        val id = repo.addFavorite(
            title = "Hollow Knight",
            rawUrl = "https://eshop-prices.com/games/500-hollow-knight",
            rawNotes = "Wait for sale"
        )

        val saved = repo.favorites.first()
        assertEquals(1, saved.size)
        assertEquals("Hollow Knight", saved.first().title)
        assertEquals("500-hollow-knight", saved.first().gameSlug)
        assertEquals("Wait for sale", saved.first().notes)

        repo.removeFavorite(id)
        assertTrue(repo.favorites.first().isEmpty())
    }

    @Test
    fun `recently viewed repository starts empty and records only game detail pages`() = runTest {
        val repo = RecentlyViewedRepository(database.recentlyViewedDao())
        assertTrue(repo.recentlyViewed.first().isEmpty())

        // Homepage should NOT pollute recently viewed games
        repo.recordPageVisit("https://eshop-prices.com/?currency=TRY", "eShop-Prices")
        assertTrue(repo.recentlyViewed.first().isEmpty())

        // Game detail page SHOULD be recorded cleanly without scraping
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
    fun `webViewClient cancels SSL errors and routes external links safely`() {
        var capturedError: WebViewErrorState = WebViewErrorState.None
        var externalUri: Uri? = null
        var blockedCount = 0

        val client = EShopWebViewClient(
            onPageStartedCallback = {},
            onPageFinishedCallback = { _, _ -> },
            onMainFrameErrorCallback = { capturedError = it },
            onExternalLinkCallback = { externalUri = it },
            onBlockedLinkCallback = { blockedCount++ }
        )

        // Trusted origin stays inside WebView (returns false)
        @Suppress("DEPRECATION")
        assertFalse(client.shouldOverrideUrlLoading(null, "https://eshop-prices.com/games/123-hades"))

        // External HTTPS link opens externally (returns true)
        @Suppress("DEPRECATION")
        assertTrue(client.shouldOverrideUrlLoading(null, "https://www.nintendo.com/store"))
        assertEquals("https://www.nintendo.com/store", externalUri.toString())

        // Unsafe scheme is blocked (returns true)
        @Suppress("DEPRECATION")
        assertTrue(client.shouldOverrideUrlLoading(null, "javascript:alert(1)"))
        assertEquals(1, blockedCount)

        // SSL errors must be reported and never proceeded
        client.onReceivedSslError(null, null as SslErrorHandler?, null)
        assertTrue(capturedError is WebViewErrorState.SslSecurityError)
    }
}
