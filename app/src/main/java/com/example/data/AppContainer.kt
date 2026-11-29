package com.example.data

import android.content.Context
import com.example.database.EShopRadarDatabase
import com.example.settings.UserPreferencesRepository

/**
 * Lightweight manual dependency injection container scoped to Application lifetime.
 */
class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val database: EShopRadarDatabase by lazy {
        EShopRadarDatabase.getInstance(appContext)
    }

    val gameCollectionRepository: GameCollectionRepository by lazy {
        GameCollectionRepository(database.collectionGameDao())
    }

    val recentlyViewedRepository: RecentlyViewedRepository by lazy {
        RecentlyViewedRepository(database.recentlyViewedDao())
    }

    val userPreferencesRepository: UserPreferencesRepository by lazy {
        UserPreferencesRepository(appContext)
    }
}
