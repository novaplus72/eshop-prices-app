package com.example.ui.screens

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.FavoritesRepository
import com.example.data.PriceHistoryRepository
import com.example.domain.FavoriteCategory
import com.example.domain.FavoriteGame
import com.example.domain.FavoriteSortOrder
import com.example.domain.PriceHistoryPoint
import com.example.domain.SupportedCurrency
import com.example.domain.UrlSafetyValidator
import com.example.notifications.PriceCheckScheduler
import com.example.settings.UserPreferencesRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface FavoritesFilter {
    data object All : FavoritesFilter
    data object Pinned : FavoritesFilter
    data object TargetReached : FavoritesFilter
    data class ByCategory(val category: FavoriteCategory) : FavoritesFilter
}

data class WatchlistBudgetSummary(
    val trackedGamesInCurrency: Int = 0,
    val totalLivePrice: Double = 0.0,
    val targetHitCount: Int = 0,
    val totalTargetBudget: Double = 0.0,
    val budgetedGamesCount: Int = 0
)

data class FavoritesUiState(
    val allFavorites: List<FavoriteGame> = emptyList(),
    val filteredFavorites: List<FavoriteGame> = emptyList(),
    val priceHistoryByGameId: Map<Long, List<PriceHistoryPoint>> = emptyMap(),
    val budgetSummary: WatchlistBudgetSummary = WatchlistBudgetSummary(),
    val searchQuery: String = "",
    val selectedFilter: FavoritesFilter = FavoritesFilter.All,
    val sortOrder: FavoriteSortOrder = FavoriteSortOrder.NEWEST,
    val activeCurrency: SupportedCurrency = SupportedCurrency.TRY
)

class FavoritesViewModel(
    private val favoritesRepository: FavoritesRepository,
    private val priceHistoryRepository: PriceHistoryRepository,
    private val userPreferencesRepository: UserPreferencesRepository,
    private val priceCheckScheduler: PriceCheckScheduler
) : ViewModel() {

    private val searchQuery = MutableStateFlow("")
    private val selectedFilter = MutableStateFlow<FavoritesFilter>(FavoritesFilter.All)
    private val sortOrder = MutableStateFlow(FavoriteSortOrder.NEWEST)

    private val filterParams = combine(searchQuery, selectedFilter, sortOrder) { q, f, s ->
        Triple(q, f, s)
    }

    val uiState: StateFlow<FavoritesUiState> = combine(
        favoritesRepository.favorites,
        priceHistoryRepository.historyByGameId,
        filterParams,
        userPreferencesRepository.preferences
    ) { items, historyMap, (query, filter, sort), prefs ->
        val trimmed = query.trim()
        val afterFilter = items.filter { game ->
            val matchesFilter = when (filter) {
                FavoritesFilter.All -> true
                FavoritesFilter.Pinned -> game.isPinned
                FavoritesFilter.TargetReached -> game.isTargetReached
                is FavoritesFilter.ByCategory -> game.category == filter.category
            }
            val matchesQuery = trimmed.isEmpty() ||
                game.title.contains(trimmed, ignoreCase = true) ||
                (game.notes?.contains(trimmed, ignoreCase = true) == true)
            matchesFilter && matchesQuery
        }

        val sorted = when (sort) {
            FavoriteSortOrder.NEWEST -> afterFilter.sortedWith(
                compareByDescending<FavoriteGame> { it.isPinned }.thenByDescending { it.addedAt }
            )
            FavoriteSortOrder.TITLE_AZ -> afterFilter.sortedWith(
                compareByDescending<FavoriteGame> { it.isPinned }.thenBy { it.title.lowercase() }
            )
            FavoriteSortOrder.TARGET_PRICE -> afterFilter.sortedWith(
                compareByDescending<FavoriteGame> { it.isPinned }
                    .thenBy { it.targetPrice == null }
                    .thenBy { it.targetPrice ?: Double.MAX_VALUE }
            )
            FavoriteSortOrder.CURRENT_PRICE_ASC -> afterFilter.sortedWith(
                compareByDescending<FavoriteGame> { it.isPinned }
                    .thenBy { it.lastKnownPrice == null }
                    .thenBy { it.lastKnownPrice ?: Double.MAX_VALUE }
            )
            FavoriteSortOrder.BIGGEST_DROP -> afterFilter.sortedWith(
                compareByDescending<FavoriteGame> { it.isPinned }
                    .thenByDescending { it.priceDropPercent ?: -1.0 }
                    .thenByDescending { it.addedAt }
            )
        }

        val currencyCode = prefs.currency.code
        val liveInCurrency = items.filter {
            it.lastKnownPrice != null &&
                (it.lastCheckedCurrency == null || it.lastCheckedCurrency.equals(currencyCode, ignoreCase = true))
        }
        val budgeted = items.filter { it.targetPrice != null }
        val budgetSummary = WatchlistBudgetSummary(
            trackedGamesInCurrency = liveInCurrency.size,
            totalLivePrice = liveInCurrency.sumOf { it.lastKnownPrice ?: 0.0 },
            targetHitCount = items.count { it.isTargetReached },
            totalTargetBudget = budgeted.sumOf { it.targetPrice ?: 0.0 },
            budgetedGamesCount = budgeted.size
        )

        FavoritesUiState(
            allFavorites = items,
            filteredFavorites = sorted,
            priceHistoryByGameId = historyMap,
            budgetSummary = budgetSummary,
            searchQuery = query,
            selectedFilter = filter,
            sortOrder = sort,
            activeCurrency = prefs.currency
        )
    }
        .flowOn(Dispatchers.Default)
        .distinctUntilChanged()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = FavoritesUiState()
        )

    fun updateSearchQuery(query: String) {
        searchQuery.value = query
    }

    fun selectFilter(filter: FavoritesFilter) {
        selectedFilter.value = filter
    }

    fun selectSortOrder(order: FavoriteSortOrder) {
        sortOrder.value = order
    }

    fun addFavorite(
        title: String,
        url: String?,
        notes: String?,
        targetPrice: Double? = null,
        category: FavoriteCategory = FavoriteCategory.WISHLIST
    ) {
        viewModelScope.launch {
            val newId = favoritesRepository.addFavorite(
                title = title,
                rawUrl = url,
                rawNotes = notes,
                targetPrice = targetPrice,
                category = category
            )
            val prefs = userPreferencesRepository.preferences.first()
            val isTrackable = UrlSafetyValidator.isEShopGameDetailUrl(url)
            if (isTrackable) {
                // Immediately capture baseline price for this newly favorited game
                priceCheckScheduler.scheduleSingleGameCheck(newId)
            }
            priceCheckScheduler.syncSchedule(
                preferences = prefs,
                hasTrackableFavorites = favoritesRepository.hasTrackableFavorites()
            )
        }
    }

    fun updateFavorite(
        existing: FavoriteGame,
        title: String,
        url: String?,
        notes: String?,
        targetPrice: Double?,
        category: FavoriteCategory
    ) {
        viewModelScope.launch {
            favoritesRepository.updateFavorite(
                existing = existing,
                title = title,
                rawUrl = url,
                rawNotes = notes,
                targetPrice = targetPrice,
                category = category
            )
            val prefs = userPreferencesRepository.preferences.first()
            val normalizedUrl = url?.let { UrlSafetyValidator.normalizeOptionalUrl(it) }
            if (normalizedUrl != existing.url && UrlSafetyValidator.isEShopGameDetailUrl(normalizedUrl)) {
                priceCheckScheduler.scheduleSingleGameCheck(existing.id)
            }
            priceCheckScheduler.syncSchedule(
                preferences = prefs,
                hasTrackableFavorites = favoritesRepository.hasTrackableFavorites()
            )
        }
    }

    fun togglePinned(game: FavoriteGame) {
        viewModelScope.launch {
            favoritesRepository.togglePinned(game)
        }
    }

    fun removeFavorite(game: FavoriteGame) {
        viewModelScope.launch {
            favoritesRepository.removeFavorite(game.id)
            val prefs = userPreferencesRepository.preferences.first()
            // Automatically cancels periodic WorkManager if 0 trackable favorites remain
            priceCheckScheduler.syncSchedule(
                preferences = prefs,
                hasTrackableFavorites = favoritesRepository.hasTrackableFavorites()
            )
        }
    }

    fun restoreFavorite(game: FavoriteGame) {
        viewModelScope.launch {
            val restoredId = favoritesRepository.restoreFavorite(game)
            val prefs = userPreferencesRepository.preferences.first()
            if (game.isTrackable && game.lastKnownPrice == null) {
                priceCheckScheduler.scheduleSingleGameCheck(restoredId)
            }
            priceCheckScheduler.syncSchedule(
                preferences = prefs,
                hasTrackableFavorites = favoritesRepository.hasTrackableFavorites()
            )
        }
    }

    class Factory(
        private val favoritesRepository: FavoritesRepository,
        private val priceHistoryRepository: PriceHistoryRepository,
        private val userPreferencesRepository: UserPreferencesRepository,
        private val priceCheckScheduler: PriceCheckScheduler
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return FavoritesViewModel(
                favoritesRepository = favoritesRepository,
                priceHistoryRepository = priceHistoryRepository,
                userPreferencesRepository = userPreferencesRepository,
                priceCheckScheduler = priceCheckScheduler
            ) as T
        }
    }
}
