package com.example.ui.screens

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.GameCollectionRepository
import com.example.data.RecentlyViewedRepository
import com.example.domain.CollectionSummary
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

data class DiscoverUiState(
    val collectionSummary: CollectionSummary = CollectionSummary(),
    val recentlyViewed: List<RecentlyViewedItem> = emptyList(),
    val activeCurrency: SupportedCurrency = SupportedCurrency.TRY,
    val recentSearches: List<String> = emptyList()
)

class DiscoverViewModel(
    gameCollectionRepository: GameCollectionRepository,
    private val recentlyViewedRepository: RecentlyViewedRepository,
    private val userPreferencesRepository: UserPreferencesRepository
) : ViewModel() {

    val uiState: StateFlow<DiscoverUiState> = combine(
        gameCollectionRepository.games,
        recentlyViewedRepository.recentlyViewed,
        userPreferencesRepository.preferences
    ) { games, recent, prefs ->
        DiscoverUiState(
            collectionSummary = CollectionSummary.fromGames(games),
            recentlyViewed = recent,
            activeCurrency = prefs.currency,
            recentSearches = prefs.recentSearches
        )
    }
        .flowOn(Dispatchers.Default)
        .distinctUntilChanged()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = DiscoverUiState()
        )

    fun recordSearch(query: String) {
        viewModelScope.launch {
            userPreferencesRepository.addRecentSearch(query)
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
        private val gameCollectionRepository: GameCollectionRepository,
        private val recentlyViewedRepository: RecentlyViewedRepository,
        private val userPreferencesRepository: UserPreferencesRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return DiscoverViewModel(
                gameCollectionRepository = gameCollectionRepository,
                recentlyViewedRepository = recentlyViewedRepository,
                userPreferencesRepository = userPreferencesRepository
            ) as T
        }
    }
}
