package com.example.ui.screens

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.GameCollectionRepository
import com.example.domain.CollectionGame
import com.example.domain.CollectionSortOrder
import com.example.domain.CollectionSummary
import com.example.domain.GameCollectionStatus
import com.example.domain.SupportedCurrency
import com.example.settings.UserPreferencesRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class CollectionUiState(
    val allGames: List<CollectionGame> = emptyList(),
    val displayedGames: List<CollectionGame> = emptyList(),
    val summary: CollectionSummary = CollectionSummary(),
    val selectedStatusFilter: GameCollectionStatus? = null, // null = All
    val searchQuery: String = "",
    val sortOrder: CollectionSortOrder = CollectionSortOrder.RECENTLY_UPDATED,
    val activeCurrency: SupportedCurrency = SupportedCurrency.TRY,
    val monthlyBudgetLimit: Double? = null
)

class CollectionViewModel(
    private val gameCollectionRepository: GameCollectionRepository,
    private val userPreferencesRepository: UserPreferencesRepository
) : ViewModel() {

    private val selectedStatusFilter = MutableStateFlow<GameCollectionStatus?>(null)
    private val searchQuery = MutableStateFlow("")
    private val sortOrder = MutableStateFlow(CollectionSortOrder.RECENTLY_UPDATED)

    val uiState: StateFlow<CollectionUiState> = combine(
        gameCollectionRepository.games,
        userPreferencesRepository.preferences,
        selectedStatusFilter,
        searchQuery,
        sortOrder
    ) { games, prefs, statusFilter, query, sort ->
        val trimmedQuery = query.trim()
        val filtered = games.filter { game ->
            val matchesStatus = statusFilter == null || game.status == statusFilter
            val matchesQuery = trimmedQuery.isEmpty() ||
                game.title.contains(trimmedQuery, ignoreCase = true) ||
                (game.storeRegion?.contains(trimmedQuery, ignoreCase = true) == true) ||
                (game.notes?.contains(trimmedQuery, ignoreCase = true) == true)
            matchesStatus && matchesQuery
        }

        val sorted = when (sort) {
            CollectionSortOrder.RECENTLY_UPDATED -> filtered.sortedWith(
                compareByDescending<CollectionGame> { it.isPinned }
                    .thenByDescending { it.updatedAt }
            )
            CollectionSortOrder.TITLE_AZ -> filtered.sortedWith(
                compareByDescending<CollectionGame> { it.isPinned }
                    .thenBy { it.title.lowercase() }
            )
            CollectionSortOrder.PRICE_LOW_TO_HIGH -> filtered.sortedWith(
                compareByDescending<CollectionGame> { it.isPinned }
                    .thenBy { it.notedPrice ?: Double.MAX_VALUE }
                    .thenBy { it.title.lowercase() }
            )
            CollectionSortOrder.BUDGET_LOW_TO_HIGH -> filtered.sortedWith(
                compareByDescending<CollectionGame> { it.isPinned }
                    .thenBy { it.targetBudget ?: Double.MAX_VALUE }
                    .thenBy { it.title.lowercase() }
            )
            CollectionSortOrder.RATING_HIGH_TO_LOW -> filtered.sortedWith(
                compareByDescending<CollectionGame> { it.isPinned }
                    .thenByDescending { it.rating ?: -1 }
                    .thenByDescending { it.updatedAt }
            )
        }

        CollectionUiState(
            allGames = games,
            displayedGames = sorted,
            summary = CollectionSummary.fromGames(games),
            selectedStatusFilter = statusFilter,
            searchQuery = query,
            sortOrder = sort,
            activeCurrency = prefs.currency,
            monthlyBudgetLimit = prefs.monthlyGameBudget
        )
    }
        .flowOn(Dispatchers.Default)
        .distinctUntilChanged()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = CollectionUiState()
        )

    fun selectStatusFilter(status: GameCollectionStatus?) {
        selectedStatusFilter.value = status
    }

    fun updateSearchQuery(query: String) {
        searchQuery.value = query
    }

    fun selectSortOrder(order: CollectionSortOrder) {
        sortOrder.value = order
    }

    fun addGame(
        title: String,
        url: String?,
        status: GameCollectionStatus,
        notedPrice: Double?,
        targetBudget: Double?,
        storeRegion: String?,
        rating: Int?,
        notes: String?
    ) {
        viewModelScope.launch {
            runCatching {
                gameCollectionRepository.addGame(
                    title = title,
                    rawUrl = url,
                    status = status,
                    notedPrice = notedPrice,
                    targetBudget = targetBudget,
                    currencyCode = uiState.value.activeCurrency.code,
                    storeRegion = storeRegion,
                    rating = rating,
                    rawNotes = notes
                )
            }
        }
    }

    fun updateGame(
        existing: CollectionGame,
        title: String,
        url: String?,
        status: GameCollectionStatus,
        notedPrice: Double?,
        targetBudget: Double?,
        storeRegion: String?,
        rating: Int?,
        notes: String?
    ) {
        viewModelScope.launch {
            runCatching {
                gameCollectionRepository.updateGame(
                    existing = existing,
                    title = title,
                    rawUrl = url,
                    status = status,
                    notedPrice = notedPrice,
                    targetBudget = targetBudget,
                    currencyCode = existing.currencyCode.ifBlank { uiState.value.activeCurrency.code },
                    storeRegion = storeRegion,
                    rating = rating,
                    rawNotes = notes
                )
            }
        }
    }

    fun updateStatus(game: CollectionGame, newStatus: GameCollectionStatus) {
        viewModelScope.launch {
            gameCollectionRepository.updateStatus(game, newStatus)
        }
    }

    fun togglePinned(game: CollectionGame) {
        viewModelScope.launch {
            gameCollectionRepository.togglePinned(game)
        }
    }

    fun removeGame(game: CollectionGame) {
        viewModelScope.launch {
            gameCollectionRepository.removeGame(game.id)
        }
    }

    fun restoreGame(game: CollectionGame) {
        viewModelScope.launch {
            gameCollectionRepository.restoreGame(game)
        }
    }

    fun setMonthlyBudgetLimit(amount: Double?) {
        viewModelScope.launch {
            userPreferencesRepository.setMonthlyGameBudget(amount)
        }
    }

    class Factory(
        private val gameCollectionRepository: GameCollectionRepository,
        private val userPreferencesRepository: UserPreferencesRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return CollectionViewModel(
                gameCollectionRepository = gameCollectionRepository,
                userPreferencesRepository = userPreferencesRepository
            ) as T
        }
    }
}
