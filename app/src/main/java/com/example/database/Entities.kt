package com.example.database

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.domain.CollectionGame
import com.example.domain.GameCollectionStatus
import com.example.domain.PriceSnapshot
import com.example.domain.RecentlyViewedItem
import com.example.domain.SupportedCurrency
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Entity(
    tableName = "collection_games",
    indices = [
        Index(value = ["is_pinned", "updated_at"], name = "index_collection_games_pinned_updated"),
        Index(value = ["status"], name = "index_collection_games_status"),
        Index(value = ["game_slug"], name = "index_collection_games_slug")
    ]
)
data class CollectionGameEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    @ColumnInfo(name = "title")
    val title: String,
    @ColumnInfo(name = "url")
    val url: String? = null,
    @ColumnInfo(name = "game_slug")
    val gameSlug: String? = null,
    @ColumnInfo(name = "status", defaultValue = "TO_BUY")
    val status: String = GameCollectionStatus.TO_BUY.storageKey,
    @ColumnInfo(name = "noted_price")
    val notedPrice: Double? = null,
    @ColumnInfo(name = "target_budget")
    val targetBudget: Double? = null,
    @ColumnInfo(name = "currency_code", defaultValue = "TRY")
    val currencyCode: String = SupportedCurrency.TRY.code,
    @ColumnInfo(name = "store_region")
    val storeRegion: String? = null,
    @ColumnInfo(name = "rating")
    val rating: Int? = null,
    @ColumnInfo(name = "notes")
    val notes: String? = null,
    @ColumnInfo(name = "is_pinned", defaultValue = "0")
    val isPinned: Boolean = false,
    @ColumnInfo(name = "is_price_tracked", defaultValue = "0")
    val isPriceTracked: Boolean = false,
    @ColumnInfo(name = "price_history_json", defaultValue = "'[]'")
    val priceHistoryJson: String = "[]",
    @ColumnInfo(name = "created_at")
    val createdAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "updated_at")
    val updatedAt: Long = System.currentTimeMillis()
) {
    fun toDomain(): CollectionGame = CollectionGame(
        id = id,
        title = title,
        url = url,
        gameSlug = gameSlug,
        status = GameCollectionStatus.fromKey(status),
        notedPrice = notedPrice,
        targetBudget = targetBudget,
        currencyCode = currencyCode,
        storeRegion = storeRegion,
        rating = rating,
        notes = notes,
        isPinned = isPinned,
        isPriceTracked = isPriceTracked,
        priceHistory = decodePriceHistory(priceHistoryJson),
        createdAt = createdAt,
        updatedAt = updatedAt
    )

    companion object {
        private val historyJson = Json {
            ignoreUnknownKeys = true
            isLenient = true
            encodeDefaults = true
        }

        fun encodePriceHistory(history: List<PriceSnapshot>): String {
            return runCatching { historyJson.encodeToString(history.takeLast(30)) }.getOrDefault("[]")
        }

        fun decodePriceHistory(raw: String?): List<PriceSnapshot> {
            if (raw.isNullOrBlank()) return emptyList()
            return runCatching { historyJson.decodeFromString<List<PriceSnapshot>>(raw) }
                .getOrDefault(emptyList())
                .filter { it.price.isFinite() && it.price > 0.0 }
                .sortedBy { it.recordedAt }
        }

        fun fromDomain(game: CollectionGame): CollectionGameEntity = CollectionGameEntity(
            id = game.id,
            title = game.title,
            url = game.url,
            gameSlug = game.gameSlug,
            status = game.status.storageKey,
            notedPrice = game.notedPrice,
            targetBudget = game.targetBudget,
            currencyCode = game.currencyCode,
            storeRegion = game.storeRegion,
            rating = game.rating,
            notes = game.notes,
            isPinned = game.isPinned,
            isPriceTracked = game.isPriceTracked,
            priceHistoryJson = encodePriceHistory(game.priceHistory),
            createdAt = game.createdAt,
            updatedAt = game.updatedAt
        )
    }
}

@Entity(
    tableName = "recently_viewed",
    indices = [
        Index(value = ["viewed_at"], name = "index_recently_viewed_viewed_at")
    ]
)
data class RecentlyViewedEntity(
    @PrimaryKey
    @ColumnInfo(name = "url")
    val url: String,
    @ColumnInfo(name = "title")
    val title: String,
    @ColumnInfo(name = "viewed_at")
    val viewedAt: Long = System.currentTimeMillis()
) {
    fun toDomain(): RecentlyViewedItem = RecentlyViewedItem(
        url = url,
        title = title,
        viewedAt = viewedAt
    )
}
