package com.example.ui.screens

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.GameCollectionRepository
import com.example.domain.CollectionGame
import com.example.domain.CollectionSortOrder
import com.example.domain.CollectionSummary
import com.example.domain.CollectionViewMode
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

data class CollectionFilterToggles(
    val withinBudgetOnly: Boolean = false,
    val trackedOnly: Boolean = false,
    val pinnedOnly: Boolean = false,
    val hideCompleted: Boolean = false
)

data class CollectionUiState(
    val allGames: List<CollectionGame> = emptyList(),
    val displayedGames: List<CollectionGame> = emptyList(),
    val trackedGames: List<CollectionGame> = emptyList(),
    val viewMode: CollectionViewMode = CollectionViewMode.LIBRARY,
    val summary: CollectionSummary = CollectionSummary(),
    val selectedStatusFilter: GameCollectionStatus? = null, // null = All
    val searchQuery: String = "",
    val sortOrder: CollectionSortOrder = CollectionSortOrder.RECENTLY_UPDATED,
    val filterToggles: CollectionFilterToggles = CollectionFilterToggles(),
    val pinnedCount: Int = 0,
    val totalSavingsUnderBudget: Double = 0.0,
    val isSelectionMode: Boolean = false,
    val selectedIds: Set<Long> = emptySet(),
    val activeCurrency: SupportedCurrency = SupportedCurrency.TRY,
    val monthlyBudgetLimit: Double? = null
)

class CollectionViewModel(
    private val gameCollectionRepository: GameCollectionRepository,
    private val userPreferencesRepository: UserPreferencesRepository
) : ViewModel() {

    private val viewMode = MutableStateFlow(CollectionViewMode.LIBRARY)
    private val selectedStatusFilter = MutableStateFlow<GameCollectionStatus?>(null)
    private val searchQuery = MutableStateFlow("")
    private val sortOrder = MutableStateFlow(CollectionSortOrder.RECENTLY_UPDATED)
    private val filterToggles = MutableStateFlow(CollectionFilterToggles())
    private val selectionState = MutableStateFlow<Pair<Boolean, Set<Long>>>(false to emptySet())

    private val filterParamsFlow = combine(
        viewMode,
        selectedStatusFilter,
        searchQuery,
        sortOrder,
        filterToggles
    ) { mode, statusFilter, query, sort, toggles ->
        FilterParams(mode, statusFilter, query, sort, toggles)
    }

    val uiState: StateFlow<CollectionUiState> = combine(
        gameCollectionRepository.games,
        userPreferencesRepository.preferences,
        filterParamsFlow,
        selectionState
    ) { games, prefs, params, selection ->
        val trimmedQuery = params.query.trim()
        val filtered = games.filter { game ->
            val matchesStatus = params.statusFilter == null || game.status == params.statusFilter
            val matchesCompletedRule = !params.toggles.hideCompleted || game.status != GameCollectionStatus.COMPLETED
            val matchesBudgetRule = !params.toggles.withinBudgetOnly || game.isWithinBudget
            val matchesTrackedRule = !params.toggles.trackedOnly || game.isPriceTracked
            val matchesPinnedRule = !params.toggles.pinnedOnly || game.isPinned
            val matchesQuery = trimmedQuery.isEmpty() ||
                game.title.contains(trimmedQuery, ignoreCase = true) ||
                (game.storeRegion?.contains(trimmedQuery, ignoreCase = true) == true) ||
                (game.notes?.contains(trimmedQuery, ignoreCase = true) == true)
            matchesStatus &&
                matchesCompletedRule &&
                matchesBudgetRule &&
                matchesTrackedRule &&
                matchesPinnedRule &&
                matchesQuery
        }

        val sorted = when (params.sort) {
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
            CollectionSortOrder.BUDGET_PROXIMITY -> filtered.sortedWith(
                compareByDescending<CollectionGame> { it.isPinned }
                    .thenBy { game ->
                        val noted = game.notedPrice
                        val budget = game.targetBudget
                        if (noted != null && budget != null && budget > 0.0) {
                            noted / budget
                        } else {
                            Double.MAX_VALUE
                        }
                    }
                    .thenBy { it.title.lowercase() }
            )
            CollectionSortOrder.RATING_HIGH_TO_LOW -> filtered.sortedWith(
                compareByDescending<CollectionGame> { it.isPinned }
                    .thenByDescending { it.rating ?: -1 }
                    .thenByDescending { it.updatedAt }
            )
        }

        val trackedSorted = games
            .filter { it.isPriceTracked }
            .filter { game ->
                trimmedQuery.isEmpty() ||
                    game.title.contains(trimmedQuery, ignoreCase = true) ||
                    (game.storeRegion?.contains(trimmedQuery, ignoreCase = true) == true)
            }
            .sortedWith(
                compareByDescending<CollectionGame> { it.isTargetHit }
                    .thenByDescending { it.isPinned }
                    .thenBy { game ->
                        val noted = game.notedPrice
                        val budget = game.targetBudget
                        if (noted != null && budget != null && budget > 0.0) {
                            noted / budget
                        } else {
                            Double.MAX_VALUE
                        }
                    }
                    .thenByDescending { it.updatedAt }
            )

        val validIds = games.map { it.id }.toSet()
        val activeSelectedIds = selection.second.intersect(validIds)

        val pinnedCount = games.count { it.isPinned }
        val savingsTotal = games.sumOf { game ->
            val delta = game.budgetDeltaAmount
            if (game.isPlannedPurchase && delta != null && delta < 0.0) -delta else 0.0
        }

        CollectionUiState(
            allGames = games,
            displayedGames = sorted,
            trackedGames = trackedSorted,
            viewMode = params.mode,
            summary = CollectionSummary.fromGames(games),
            selectedStatusFilter = params.statusFilter,
            searchQuery = params.query,
            sortOrder = params.sort,
            filterToggles = params.toggles,
            pinnedCount = pinnedCount,
            totalSavingsUnderBudget = savingsTotal,
            isSelectionMode = selection.first,
            selectedIds = activeSelectedIds,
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

    private data class FilterParams(
        val mode: CollectionViewMode,
        val statusFilter: GameCollectionStatus?,
        val query: String,
        val sort: CollectionSortOrder,
        val toggles: CollectionFilterToggles
    )

    fun selectViewMode(mode: CollectionViewMode) {
        viewMode.value = mode
        if (mode != CollectionViewMode.LIBRARY && selectionState.value.first) {
            selectionState.value = false to emptySet()
        }
    }

    fun selectStatusFilter(status: GameCollectionStatus?) {
        selectedStatusFilter.value = status
    }

    fun updateSearchQuery(query: String) {
        searchQuery.value = query
    }

    fun selectSortOrder(order: CollectionSortOrder) {
        sortOrder.value = order
    }

    fun toggleWithinBudgetFilter() {
        filterToggles.value = filterToggles.value.copy(
            withinBudgetOnly = !filterToggles.value.withinBudgetOnly
        )
    }

    fun toggleTrackedFilter() {
        filterToggles.value = filterToggles.value.copy(
            trackedOnly = !filterToggles.value.trackedOnly
        )
    }

    fun togglePinnedFilter() {
        filterToggles.value = filterToggles.value.copy(
            pinnedOnly = !filterToggles.value.pinnedOnly
        )
    }

    fun toggleHideCompleted() {
        filterToggles.value = filterToggles.value.copy(
            hideCompleted = !filterToggles.value.hideCompleted
        )
    }

    fun clearAllFilters() {
        selectedStatusFilter.value = null
        searchQuery.value = ""
        filterToggles.value = CollectionFilterToggles()
    }

    fun enterSelectionMode(initialGameId: Long? = null) {
        val initialSet = if (initialGameId != null) setOf(initialGameId) else emptySet()
        selectionState.value = true to initialSet
    }

    fun toggleGameSelected(gameId: Long) {
        val current = selectionState.value
        val nextSet = if (gameId in current.second) {
            current.second - gameId
        } else {
            current.second + gameId
        }
        selectionState.value = true to nextSet
    }

    fun selectAllDisplayed() {
        val displayedIds = uiState.value.displayedGames.map { it.id }.toSet()
        selectionState.value = true to displayedIds
    }

    fun clearSelectionMode() {
        selectionState.value = false to emptySet()
    }

    fun applyBatchStatus(status: GameCollectionStatus) {
        val ids = uiState.value.selectedIds
        if (ids.isEmpty()) return
        viewModelScope.launch {
            gameCollectionRepository.updateStatusBatch(ids, status)
            clearSelectionMode()
        }
    }

    fun applyBatchPriceTracked(tracked: Boolean) {
        val ids = uiState.value.selectedIds
        if (ids.isEmpty()) return
        viewModelScope.launch {
            gameCollectionRepository.setPriceTrackedBatch(ids, tracked)
            clearSelectionMode()
        }
    }

    fun deleteSelectedGames() {
        val ids = uiState.value.selectedIds
        if (ids.isEmpty()) return
        viewModelScope.launch {
            gameCollectionRepository.removeGamesBatch(ids)
            clearSelectionMode()
        }
    }

    fun addGame(
        title: String,
        url: String?,
        status: GameCollectionStatus,
        notedPrice: Double?,
        targetBudget: Double?,
        storeRegion: String?,
        rating: Int?,
        notes: String?,
        isPriceTracked: Boolean = false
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
                    rawNotes = notes,
                    isPriceTracked = isPriceTracked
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
        notes: String?,
        isPriceTracked: Boolean = existing.isPriceTracked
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
                    rawNotes = notes,
                    isPriceTracked = isPriceTracked
                )
            }
        }
    }

    fun updatePriceAndBudget(
        existing: CollectionGame,
        notedPrice: Double?,
        targetBudget: Double?,
        isPriceTracked: Boolean = existing.isPriceTracked
    ) {
        viewModelScope.launch {
            runCatching {
                gameCollectionRepository.updateGame(
                    existing = existing,
                    title = existing.title,
                    rawUrl = existing.url,
                    status = existing.status,
                    notedPrice = notedPrice,
                    targetBudget = targetBudget,
                    currencyCode = existing.currencyCode.ifBlank { uiState.value.activeCurrency.code },
                    storeRegion = existing.storeRegion,
                    rating = existing.rating,
                    rawNotes = existing.notes,
                    isPriceTracked = isPriceTracked
                )
            }
        }
    }

    fun togglePriceTracked(game: CollectionGame) {
        viewModelScope.launch {
            gameCollectionRepository.setPriceTracked(game, !game.isPriceTracked)
        }
    }

    fun setPriceTracked(game: CollectionGame, tracked: Boolean) {
        viewModelScope.launch {
            gameCollectionRepository.setPriceTracked(game, tracked)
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

    suspend fun buildShareableCollectionText(): String? {
        return gameCollectionRepository.buildShareableExportText(uiState.value.activeCurrency)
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
