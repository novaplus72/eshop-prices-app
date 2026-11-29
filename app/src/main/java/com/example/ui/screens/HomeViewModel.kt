package com.example.ui.screens

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.FavoritesRepository
import com.example.data.RecentlyViewedRepository
import com.example.domain.FavoriteGame
import com.example.domain.RecentlyViewedItem
import com.example.domain.SupportedCurrency
import com.example.settings.UserPreferencesRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class HomeUiState(
    val favoritesCount: Int = 0,
    val pinnedFavorites: List<FavoriteGame> = emptyList(),
    val recentlyViewed: List<RecentlyViewedItem> = emptyList(),
    val activeCurrency: SupportedCurrency = SupportedCurrency.TRY,
    val priceAlertsEnabled: Boolean = false,
    val recentSearches: List<String> = emptyList()
)

class HomeViewModel(
    favoritesRepository: FavoritesRepository,
    private val recentlyViewedRepository: RecentlyViewedRepository,
    private val userPreferencesRepository: UserPreferencesRepository
) : ViewModel() {

    val uiState: StateFlow<HomeUiState> = combine(
        favoritesRepository.favoritesCount,
        favoritesRepository.pinnedFavorites,
        recentlyViewedRepository.recentlyViewed,
        userPreferencesRepository.preferences
    ) { favCount, pinned, recent, prefs ->
        HomeUiState(
            favoritesCount = favCount,
            pinnedFavorites = pinned,
            recentlyViewed = recent,
            activeCurrency = prefs.currency,
            priceAlertsEnabled = prefs.priceAlertsEnabled,
            recentSearches = prefs.recentSearches
        )
    }
        .flowOn(Dispatchers.Default)
        .distinctUntilChanged()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = HomeUiState()
        )

    fun recordSearch(query: String) {
        viewModelScope.launch {
            userPreferencesRepository.addRecentSearch(query)
        }
    }

    fun removeRecentSearch(query: String) {
        viewModelScope.launch {
            userPreferencesRepository.removeRecentSearch(query)
        }
    }

    fun clearRecentSearches() {
        viewModelScope.launch {
            userPreferencesRepository.clearRecentSearches()
        }
    }

    fun clearRecentlyViewed() {
        viewModelScope.launch {
            recentlyViewedRepository.clearRecentlyViewed()
        }
    }

    class Factory(
        private val favoritesRepository: FavoritesRepository,
        private val recentlyViewedRepository: RecentlyViewedRepository,
        private val userPreferencesRepository: UserPreferencesRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return HomeViewModel(
                favoritesRepository = favoritesRepository,
                recentlyViewedRepository = recentlyViewedRepository,
                userPreferencesRepository = userPreferencesRepository
            ) as T
        }
    }
}
