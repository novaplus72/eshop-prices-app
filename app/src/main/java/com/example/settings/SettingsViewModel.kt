package com.example.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.FavoritesRepository
import com.example.data.RecentlyViewedRepository
import com.example.domain.AppPreferences
import com.example.domain.PriceSyncInterval
import com.example.domain.SupportedCurrency
import com.example.domain.ThemeMode
import com.example.notifications.PriceCheckScheduler
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SettingsViewModel(
    private val userPreferencesRepository: UserPreferencesRepository,
    private val priceCheckScheduler: PriceCheckScheduler,
    private val recentlyViewedRepository: RecentlyViewedRepository,
    private val favoritesRepository: FavoritesRepository
) : ViewModel() {

    val preferences: StateFlow<AppPreferences> = userPreferencesRepository.preferences
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = AppPreferences()
        )

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch {
            userPreferencesRepository.setThemeMode(mode)
        }
    }

    fun setCurrency(currency: SupportedCurrency) {
        viewModelScope.launch {
            userPreferencesRepository.setCurrency(currency)
        }
    }

    fun setPriceAlertsEnabled(enabled: Boolean) {
        viewModelScope.launch {
            userPreferencesRepository.setPriceAlertsEnabled(enabled)
            resyncWorkerSchedule()
        }
    }

    fun setNotifyOnPriceDrop(enabled: Boolean) {
        viewModelScope.launch {
            userPreferencesRepository.setNotifyOnPriceDrop(enabled)
        }
    }

    fun setNotifyOnPriceRise(enabled: Boolean) {
        viewModelScope.launch {
            userPreferencesRepository.setNotifyOnPriceRise(enabled)
        }
    }

    fun setSyncInterval(interval: PriceSyncInterval) {
        viewModelScope.launch {
            userPreferencesRepository.setSyncInterval(interval)
            resyncWorkerSchedule()
        }
    }

    fun setWifiOnlySync(enabled: Boolean) {
        viewModelScope.launch {
            userPreferencesRepository.setWifiOnlySync(enabled)
            resyncWorkerSchedule()
        }
    }

    fun setBatterySaverSmartDefer(enabled: Boolean) {
        viewModelScope.launch {
            userPreferencesRepository.setBatterySaverSmartDefer(enabled)
            resyncWorkerSchedule()
        }
    }

    fun setVibrationEnabled(enabled: Boolean) {
        viewModelScope.launch {
            userPreferencesRepository.setVibrationEnabled(enabled)
        }
    }

    fun setAdTrackerBlockerEnabled(enabled: Boolean) {
        viewModelScope.launch {
            userPreferencesRepository.setAdTrackerBlockerEnabled(enabled)
        }
    }

    fun setWebviewPreloadEnabled(enabled: Boolean) {
        viewModelScope.launch {
            userPreferencesRepository.setWebviewPreloadEnabled(enabled)
        }
    }

    fun clearRecentlyViewed() {
        viewModelScope.launch {
            recentlyViewedRepository.clearRecentlyViewed()
        }
    }

    fun exportFavoritesText(onReady: (String?) -> Unit) {
        viewModelScope.launch {
            val text = favoritesRepository.buildShareableExportText(preferences.value.currency)
            onReady(text)
        }
    }

    fun buildJsonBackup(onReady: (String) -> Unit) {
        viewModelScope.launch {
            val json = favoritesRepository.buildJsonBackup(preferences.value.currency)
            onReady(json)
        }
    }

    fun importJsonBackup(
        rawJson: String,
        onCompleted: (Result<com.example.data.WatchlistImportSummary>) -> Unit
    ) {
        viewModelScope.launch {
            val result = favoritesRepository.importFromJsonBackup(rawJson)
            if (result.isSuccess && (result.getOrNull()?.importedCount ?: 0) > 0) {
                resyncWorkerSchedule()
            }
            onCompleted(result)
        }
    }

    private suspend fun resyncWorkerSchedule() {
        val updated = userPreferencesRepository.preferences.first()
        priceCheckScheduler.syncSchedule(
            preferences = updated,
            hasTrackableFavorites = favoritesRepository.hasTrackableFavorites()
        )
    }

    class Factory(
        private val userPreferencesRepository: UserPreferencesRepository,
        private val priceCheckScheduler: PriceCheckScheduler,
        private val recentlyViewedRepository: RecentlyViewedRepository,
        private val favoritesRepository: FavoritesRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return SettingsViewModel(
                userPreferencesRepository = userPreferencesRepository,
                priceCheckScheduler = priceCheckScheduler,
                recentlyViewedRepository = recentlyViewedRepository,
                favoritesRepository = favoritesRepository
            ) as T
        }
    }
}
