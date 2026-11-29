package com.example.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.domain.AppColorPalette
import com.example.domain.AppPreferences
import com.example.domain.SupportedCurrency
import com.example.domain.ThemeMode
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

private val Context.userPreferencesDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "eshop_radar_preferences"
)

class UserPreferencesRepository(
    private val dataStore: DataStore<Preferences>
) {
    constructor(context: Context) : this(context.applicationContext.userPreferencesDataStore)

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val COLOR_PALETTE = stringPreferencesKey("color_palette")
        val DEFAULT_CURRENCY = stringPreferencesKey("default_currency")
        val MONTHLY_GAME_BUDGET = doublePreferencesKey("monthly_game_budget")
        val RECENT_SEARCHES = stringPreferencesKey("recent_searches")
        val AD_TRACKER_BLOCKER_ENABLED = booleanPreferencesKey("ad_tracker_blocker_enabled")
        val WEBVIEW_PRELOAD_ENABLED = booleanPreferencesKey("webview_preload_enabled")
        val PREFER_CUSTOM_TABS_ESHOP = booleanPreferencesKey("prefer_custom_tabs_eshop")
    }

    val preferences: Flow<AppPreferences> = dataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { prefs ->
            val rawRecent = prefs[Keys.RECENT_SEARCHES].orEmpty()
            val recentList = if (rawRecent.isBlank()) {
                emptyList()
            } else {
                rawRecent.split(SEARCH_DELIMITER)
                    .map { it.trim() }
                    .filter { it.isNotEmpty() }
                    .take(MAX_RECENT_SEARCHES)
            }
            val budget = prefs[Keys.MONTHLY_GAME_BUDGET]?.takeIf { it.isFinite() && it > 0.0 }
            AppPreferences(
                themeMode = ThemeMode.fromKey(prefs[Keys.THEME_MODE]),
                colorPalette = AppColorPalette.fromKey(prefs[Keys.COLOR_PALETTE]),
                currency = SupportedCurrency.fromCode(prefs[Keys.DEFAULT_CURRENCY]),
                monthlyGameBudget = budget,
                recentSearches = recentList,
                adTrackerBlockerEnabled = prefs[Keys.AD_TRACKER_BLOCKER_ENABLED] ?: true,
                webviewPreloadEnabled = prefs[Keys.WEBVIEW_PRELOAD_ENABLED] ?: true,
                preferCustomTabsForEShop = prefs[Keys.PREFER_CUSTOM_TABS_ESHOP] ?: false
            )
        }

    suspend fun setThemeMode(mode: ThemeMode) {
        dataStore.edit { it[Keys.THEME_MODE] = mode.storageKey }
    }

    suspend fun setColorPalette(palette: AppColorPalette) {
        dataStore.edit { it[Keys.COLOR_PALETTE] = palette.storageKey }
    }

    suspend fun setCurrency(currency: SupportedCurrency) {
        dataStore.edit { it[Keys.DEFAULT_CURRENCY] = currency.code }
    }

    suspend fun setMonthlyGameBudget(amount: Double?) {
        dataStore.edit { prefs ->
            val safe = amount?.takeIf { it.isFinite() && it > 0.0 }
            if (safe == null) {
                prefs.remove(Keys.MONTHLY_GAME_BUDGET)
            } else {
                prefs[Keys.MONTHLY_GAME_BUDGET] = safe
            }
        }
    }

    suspend fun setAdTrackerBlockerEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.AD_TRACKER_BLOCKER_ENABLED] = enabled }
    }

    suspend fun setWebviewPreloadEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.WEBVIEW_PRELOAD_ENABLED] = enabled }
    }

    suspend fun setPreferCustomTabsForEShop(enabled: Boolean) {
        dataStore.edit { it[Keys.PREFER_CUSTOM_TABS_ESHOP] = enabled }
    }

    suspend fun addRecentSearch(query: String) {
        val clean = query.replace(SEARCH_DELIMITER, " ").trim().take(64)
        if (clean.length < 2) return
        dataStore.edit { prefs ->
            val current = prefs[Keys.RECENT_SEARCHES]
                .orEmpty()
                .split(SEARCH_DELIMITER)
                .map { it.trim() }
                .filter { it.isNotEmpty() && !it.equals(clean, ignoreCase = true) }
            val updated = (listOf(clean) + current).take(MAX_RECENT_SEARCHES)
            prefs[Keys.RECENT_SEARCHES] = updated.joinToString(SEARCH_DELIMITER)
        }
    }

    suspend fun removeRecentSearch(query: String) {
        dataStore.edit { prefs ->
            val updated = prefs[Keys.RECENT_SEARCHES]
                .orEmpty()
                .split(SEARCH_DELIMITER)
                .map { it.trim() }
                .filter { it.isNotEmpty() && !it.equals(query.trim(), ignoreCase = true) }
            prefs[Keys.RECENT_SEARCHES] = updated.joinToString(SEARCH_DELIMITER)
        }
    }

    suspend fun clearRecentSearches() {
        dataStore.edit { it.remove(Keys.RECENT_SEARCHES) }
    }

    companion object {
        private const val SEARCH_DELIMITER = "\u001F"
        private const val MAX_RECENT_SEARCHES = 6
    }
}
