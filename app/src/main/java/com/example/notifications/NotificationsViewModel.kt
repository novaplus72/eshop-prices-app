package com.example.notifications

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.FavoritesRepository
import com.example.data.NotificationsRepository
import com.example.domain.FavoriteGame
import com.example.domain.NotificationEntry
import com.example.domain.PriceChangeType
import com.example.domain.PriceSyncInterval
import com.example.domain.SupportedCurrency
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

enum class NotificationFilter {
    ALL,
    DROPS,
    RISES,
    UNREAD
}

data class NotificationsUiState(
    val history: List<NotificationEntry> = emptyList(),
    val filteredHistory: List<NotificationEntry> = emptyList(),
    val selectedFilter: NotificationFilter = NotificationFilter.ALL,
    val unreadCount: Int = 0,
    val trackedFavorites: List<FavoriteGame> = emptyList(),
    val untrackableFavoritesCount: Int = 0,
    val activeCurrency: SupportedCurrency = SupportedCurrency.TRY,
    val priceAlertsEnabled: Boolean = true,
    val notifyOnPriceDrop: Boolean = true,
    val notifyOnPriceRise: Boolean = true,
    val syncInterval: PriceSyncInterval = PriceSyncInterval.EVERY_6_HOURS,
    val wifiOnlySync: Boolean = false,
    val batterySaverSmartDefer: Boolean = true,
    val vibrationEnabled: Boolean = true,
    val lastBackgroundSyncAt: Long? = null,
    val lastSyncSummary: String? = null,
    val isCheckingNow: Boolean = false
)

class NotificationsViewModel(
    private val notificationsRepository: NotificationsRepository,
    private val favoritesRepository: FavoritesRepository,
    private val userPreferencesRepository: UserPreferencesRepository,
    private val priceMonitorEngine: PriceMonitorEngine,
    private val priceCheckScheduler: PriceCheckScheduler
) : ViewModel() {

    private val selectedFilter = MutableStateFlow(NotificationFilter.ALL)
    private val isCheckingNow = MutableStateFlow(false)

    val uiState: StateFlow<NotificationsUiState> = combine(
        notificationsRepository.history,
        favoritesRepository.favorites,
        userPreferencesRepository.preferences,
        selectedFilter,
        isCheckingNow
    ) { entries, favorites, prefs, filter, checking ->
        val filtered = when (filter) {
            NotificationFilter.ALL -> entries
            NotificationFilter.DROPS -> entries.filter {
                it.changeType == PriceChangeType.PRICE_DROP || it.changeType == PriceChangeType.TARGET_HIT
            }
            NotificationFilter.RISES -> entries.filter {
                it.changeType == PriceChangeType.PRICE_RISE
            }
            NotificationFilter.UNREAD -> entries.filter { !it.isRead }
        }
        val trackable = favorites.filter { it.isTrackable }
        val untrackableCount = favorites.size - trackable.size

        NotificationsUiState(
            history = entries,
            filteredHistory = filtered,
            selectedFilter = filter,
            unreadCount = entries.count { !it.isRead },
            trackedFavorites = trackable,
            untrackableFavoritesCount = untrackableCount,
            activeCurrency = prefs.currency,
            priceAlertsEnabled = prefs.priceAlertsEnabled,
            notifyOnPriceDrop = prefs.notifyOnPriceDrop,
            notifyOnPriceRise = prefs.notifyOnPriceRise,
            syncInterval = prefs.syncInterval,
            wifiOnlySync = prefs.wifiOnlySync,
            batterySaverSmartDefer = prefs.batterySaverSmartDefer,
            vibrationEnabled = prefs.vibrationEnabled,
            lastBackgroundSyncAt = prefs.lastBackgroundSyncAt,
            lastSyncSummary = prefs.lastSyncSummary,
            isCheckingNow = checking
        )
    }
        .flowOn(Dispatchers.Default)
        .distinctUntilChanged()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = NotificationsUiState()
        )

    fun selectFilter(filter: NotificationFilter) {
        selectedFilter.value = filter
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

    fun checkPricesNow(onCompleted: (String) -> Unit = {}) {
        if (isCheckingNow.value) return
        viewModelScope.launch {
            isCheckingNow.value = true
            try {
                val prefs = userPreferencesRepository.preferences.first()
                val summary = priceMonitorEngine.runCheck(
                    preferences = prefs,
                    forceRefresh = true
                )
                userPreferencesRepository.recordSyncTelemetry(
                    timestampMs = System.currentTimeMillis(),
                    summary = summary.summaryText
                )
                resyncWorkerSchedule()
                onCompleted(summary.summaryText)
            } finally {
                isCheckingNow.value = false
            }
        }
    }

    fun markAsRead(id: Long) {
        viewModelScope.launch {
            notificationsRepository.markAsRead(id)
        }
    }

    fun markAllAsRead() {
        viewModelScope.launch {
            notificationsRepository.markAllAsRead()
        }
    }

    fun clearHistory() {
        viewModelScope.launch {
            notificationsRepository.clearHistory()
        }
    }

    private suspend fun resyncWorkerSchedule() {
        val prefs = userPreferencesRepository.preferences.first()
        val hasTrackable = favoritesRepository.hasTrackableFavorites()
        priceCheckScheduler.syncSchedule(
            preferences = prefs,
            hasTrackableFavorites = hasTrackable
        )
    }

    class Factory(
        private val notificationsRepository: NotificationsRepository,
        private val favoritesRepository: FavoritesRepository,
        private val userPreferencesRepository: UserPreferencesRepository,
        private val priceMonitorEngine: PriceMonitorEngine,
        private val priceCheckScheduler: PriceCheckScheduler
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return NotificationsViewModel(
                notificationsRepository = notificationsRepository,
                favoritesRepository = favoritesRepository,
                userPreferencesRepository = userPreferencesRepository,
                priceMonitorEngine = priceMonitorEngine,
                priceCheckScheduler = priceCheckScheduler
            ) as T
        }
    }
}
