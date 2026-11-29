package com.example.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.CollectionImportSummary
import com.example.data.GameCollectionRepository
import com.example.data.RecentlyViewedRepository
import com.example.domain.AppColorPalette
import com.example.domain.AppPreferences
import com.example.domain.SupportedCurrency
import com.example.domain.ThemeMode
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SettingsViewModel(
    private val userPreferencesRepository: UserPreferencesRepository,
    private val recentlyViewedRepository: RecentlyViewedRepository,
    private val gameCollectionRepository: GameCollectionRepository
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

    fun setColorPalette(palette: AppColorPalette) {
        viewModelScope.launch {
            userPreferencesRepository.setColorPalette(palette)
        }
    }

    fun setCurrency(currency: SupportedCurrency) {
        viewModelScope.launch {
            userPreferencesRepository.setCurrency(currency)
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

    fun setPreferCustomTabsForEShop(enabled: Boolean) {
        viewModelScope.launch {
            userPreferencesRepository.setPreferCustomTabsForEShop(enabled)
        }
    }

    fun clearRecentlyViewed() {
        viewModelScope.launch {
            recentlyViewedRepository.clearRecentlyViewed()
        }
    }

    fun exportCollectionText(onReady: (String?) -> Unit) {
        viewModelScope.launch {
            val text = gameCollectionRepository.buildShareableExportText(preferences.value.currency)
            onReady(text)
        }
    }

    fun buildJsonBackup(onReady: (String) -> Unit) {
        viewModelScope.launch {
            val json = gameCollectionRepository.buildJsonBackup(preferences.value.currency)
            onReady(json)
        }
    }

    fun importJsonBackup(
        rawJson: String,
        onCompleted: (Result<CollectionImportSummary>) -> Unit
    ) {
        viewModelScope.launch {
            val result = gameCollectionRepository.importFromJsonBackup(rawJson)
            onCompleted(result)
        }
    }

    class Factory(
        private val userPreferencesRepository: UserPreferencesRepository,
        private val recentlyViewedRepository: RecentlyViewedRepository,
        private val gameCollectionRepository: GameCollectionRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return SettingsViewModel(
                userPreferencesRepository = userPreferencesRepository,
                recentlyViewedRepository = recentlyViewedRepository,
                gameCollectionRepository = gameCollectionRepository
            ) as T
        }
    }
}
