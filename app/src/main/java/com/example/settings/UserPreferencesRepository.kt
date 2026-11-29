package com.example.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.domain.AppPreferences
import com.example.domain.PriceSyncInterval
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
        val DEFAULT_CURRENCY = stringPreferencesKey("default_currency")
        val PRICE_ALERTS_ENABLED = booleanPreferencesKey("price_alerts_enabled")
        val NOTIFY_ON_PRICE_DROP = booleanPreferencesKey("notify_on_price_drop")
        val NOTIFY_ON_PRICE_RISE = booleanPreferencesKey("notify_on_price_rise")
        val SYNC_INTERVAL_HOURS = intPreferencesKey("sync_interval_hours")
        val WIFI_ONLY_SYNC = booleanPreferencesKey("wifi_only_sync")
        val BATTERY_SAVER_SMART_DEFER = booleanPreferencesKey("battery_saver_smart_defer")
        val WEEKLY_DIGEST_ENABLED = booleanPreferencesKey("weekly_digest_enabled")
        val VIBRATION_ENABLED = booleanPreferencesKey("vibration_enabled")
        val LAST_BACKGROUND_SYNC_AT = longPreferencesKey("last_background_sync_at")
        val LAST_SYNC_SUMMARY = stringPreferencesKey("last_sync_summary")
        val RECENT_SEARCHES = stringPreferencesKey("recent_searches")
        val AD_TRACKER_BLOCKER_ENABLED = booleanPreferencesKey("ad_tracker_blocker_enabled")
        val WEBVIEW_PRELOAD_ENABLED = booleanPreferencesKey("webview_preload_enabled")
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
            AppPreferences(
                themeMode = ThemeMode.fromKey(prefs[Keys.THEME_MODE]),
                currency = SupportedCurrency.fromCode(prefs[Keys.DEFAULT_CURRENCY]),
                priceAlertsEnabled = prefs[Keys.PRICE_ALERTS_ENABLED] ?: true,
                notifyOnPriceDrop = prefs[Keys.NOTIFY_ON_PRICE_DROP] ?: true,
                notifyOnPriceRise = prefs[Keys.NOTIFY_ON_PRICE_RISE] ?: true,
                syncInterval = PriceSyncInterval.fromHours(prefs[Keys.SYNC_INTERVAL_HOURS]),
                wifiOnlySync = prefs[Keys.WIFI_ONLY_SYNC] ?: false,
                batterySaverSmartDefer = prefs[Keys.BATTERY_SAVER_SMART_DEFER] ?: true,
                weeklyDigestEnabled = prefs[Keys.WEEKLY_DIGEST_ENABLED] ?: false,
                vibrationEnabled = prefs[Keys.VIBRATION_ENABLED] ?: true,
                lastBackgroundSyncAt = prefs[Keys.LAST_BACKGROUND_SYNC_AT],
                lastSyncSummary = prefs[Keys.LAST_SYNC_SUMMARY],
                recentSearches = recentList,
                adTrackerBlockerEnabled = prefs[Keys.AD_TRACKER_BLOCKER_ENABLED] ?: true,
                webviewPreloadEnabled = prefs[Keys.WEBVIEW_PRELOAD_ENABLED] ?: true
            )
        }

    suspend fun setThemeMode(mode: ThemeMode) {
        dataStore.edit { it[Keys.THEME_MODE] = mode.storageKey }
    }

    suspend fun setCurrency(currency: SupportedCurrency) {
        dataStore.edit { it[Keys.DEFAULT_CURRENCY] = currency.code }
    }

    suspend fun setPriceAlertsEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.PRICE_ALERTS_ENABLED] = enabled }
    }

    suspend fun setNotifyOnPriceDrop(enabled: Boolean) {
        dataStore.edit { it[Keys.NOTIFY_ON_PRICE_DROP] = enabled }
    }

    suspend fun setNotifyOnPriceRise(enabled: Boolean) {
        dataStore.edit { it[Keys.NOTIFY_ON_PRICE_RISE] = enabled }
    }

    suspend fun setSyncInterval(interval: PriceSyncInterval) {
        dataStore.edit { it[Keys.SYNC_INTERVAL_HOURS] = interval.hours.toInt() }
    }

    suspend fun setWifiOnlySync(enabled: Boolean) {
        dataStore.edit { it[Keys.WIFI_ONLY_SYNC] = enabled }
    }

    suspend fun setBatterySaverSmartDefer(enabled: Boolean) {
        dataStore.edit { it[Keys.BATTERY_SAVER_SMART_DEFER] = enabled }
    }

    suspend fun setWeeklyDigestEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.WEEKLY_DIGEST_ENABLED] = enabled }
    }

    suspend fun setVibrationEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.VIBRATION_ENABLED] = enabled }
    }

    suspend fun setAdTrackerBlockerEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.AD_TRACKER_BLOCKER_ENABLED] = enabled }
    }

    suspend fun setWebviewPreloadEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.WEBVIEW_PRELOAD_ENABLED] = enabled }
    }

    suspend fun recordSyncTelemetry(timestampMs: Long, summary: String) {
        dataStore.edit {
            it[Keys.LAST_BACKGROUND_SYNC_AT] = timestampMs
            it[Keys.LAST_SYNC_SUMMARY] = summary
        }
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
