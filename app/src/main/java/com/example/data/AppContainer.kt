package com.example.data

import android.content.Context
import com.example.database.EShopRadarDatabase
import com.example.notifications.HttpEShopPriceFetcher
import com.example.notifications.PriceCheckScheduler
import com.example.notifications.PriceFetcher
import com.example.notifications.PriceMonitorEngine
import com.example.settings.UserPreferencesRepository

/**
 * Lightweight manual dependency injection container scoped to Application lifetime.
 */
class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val database: EShopRadarDatabase by lazy {
        EShopRadarDatabase.getInstance(appContext)
    }

    val favoritesRepository: FavoritesRepository by lazy {
        FavoritesRepository(database.favoriteGameDao())
    }

    val priceHistoryRepository: PriceHistoryRepository by lazy {
        PriceHistoryRepository(database.priceHistoryDao())
    }

    val notificationsRepository: NotificationsRepository by lazy {
        NotificationsRepository(database.notificationHistoryDao())
    }

    val recentlyViewedRepository: RecentlyViewedRepository by lazy {
        RecentlyViewedRepository(database.recentlyViewedDao())
    }

    val userPreferencesRepository: UserPreferencesRepository by lazy {
        UserPreferencesRepository(appContext)
    }

    val priceFetcher: PriceFetcher by lazy {
        HttpEShopPriceFetcher()
    }

    val priceMonitorEngine: PriceMonitorEngine by lazy {
        PriceMonitorEngine(
            favoriteGameDao = database.favoriteGameDao(),
            notificationHistoryDao = database.notificationHistoryDao(),
            priceFetcher = priceFetcher,
            priceHistoryDao = database.priceHistoryDao()
        )
    }

    val priceCheckScheduler: PriceCheckScheduler by lazy {
        PriceCheckScheduler(appContext)
    }
}
