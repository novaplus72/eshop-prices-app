package com.example.database

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.domain.FavoriteCategory
import com.example.domain.FavoriteGame
import com.example.domain.NotificationEntry
import com.example.domain.PriceChangeType
import com.example.domain.PriceHistoryPoint
import com.example.domain.PriceTrackingStatus
import com.example.domain.RecentlyViewedItem

@Entity(
    tableName = "favorite_games",
    indices = [
        Index(value = ["is_pinned", "added_at"], name = "index_favorite_games_is_pinned_added_at"),
        Index(value = ["game_slug"], name = "index_favorite_games_game_slug")
    ]
)
data class FavoriteGameEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    @ColumnInfo(name = "title")
    val title: String,
    @ColumnInfo(name = "url")
    val url: String? = null,
    @ColumnInfo(name = "notes")
    val notes: String? = null,
    @ColumnInfo(name = "game_slug")
    val gameSlug: String? = null,
    @ColumnInfo(name = "added_at")
    val addedAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "last_checked_at")
    val lastCheckedAt: Long? = null,
    @ColumnInfo(name = "target_price")
    val targetPrice: Double? = null,
    @ColumnInfo(name = "is_pinned", defaultValue = "0")
    val isPinned: Boolean = false,
    @ColumnInfo(name = "category", defaultValue = "WISHLIST")
    val category: String = FavoriteCategory.WISHLIST.storageKey,
    @ColumnInfo(name = "last_known_price")
    val lastKnownPrice: Double? = null,
    @ColumnInfo(name = "previous_price")
    val previousPrice: Double? = null,
    @ColumnInfo(name = "last_checked_currency")
    val lastCheckedCurrency: String? = null,
    @ColumnInfo(name = "last_etag")
    val lastEtag: String? = null,
    @ColumnInfo(name = "last_modified_header")
    val lastModifiedHeader: String? = null,
    @ColumnInfo(name = "tracking_status", defaultValue = "PENDING")
    val trackingStatus: String = PriceTrackingStatus.PENDING.storageKey
) {
    fun toDomain(): FavoriteGame = FavoriteGame(
        id = id,
        title = title,
        url = url,
        notes = notes,
        gameSlug = gameSlug,
        addedAt = addedAt,
        lastCheckedAt = lastCheckedAt,
        targetPrice = targetPrice,
        isPinned = isPinned,
        category = FavoriteCategory.fromKey(category),
        lastKnownPrice = lastKnownPrice,
        previousPrice = previousPrice,
        lastCheckedCurrency = lastCheckedCurrency,
        lastEtag = lastEtag,
        lastModifiedHeader = lastModifiedHeader,
        trackingStatus = PriceTrackingStatus.fromKey(trackingStatus)
    )

    companion object {
        fun fromDomain(game: FavoriteGame): FavoriteGameEntity = FavoriteGameEntity(
            id = game.id,
            title = game.title,
            url = game.url,
            notes = game.notes,
            gameSlug = game.gameSlug,
            addedAt = game.addedAt,
            lastCheckedAt = game.lastCheckedAt,
            targetPrice = game.targetPrice,
            isPinned = game.isPinned,
            category = game.category.storageKey,
            lastKnownPrice = game.lastKnownPrice,
            previousPrice = game.previousPrice,
            lastCheckedCurrency = game.lastCheckedCurrency,
            lastEtag = game.lastEtag,
            lastModifiedHeader = game.lastModifiedHeader,
            trackingStatus = game.trackingStatus.storageKey
        )
    }
}

@Entity(
    tableName = "price_history",
    foreignKeys = [
        ForeignKey(
            entity = FavoriteGameEntity::class,
            parentColumns = ["id"],
            childColumns = ["game_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["game_id", "recorded_at"], name = "index_price_history_game_id_recorded_at")
    ]
)
data class PriceHistoryEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    @ColumnInfo(name = "game_id")
    val gameId: Long,
    @ColumnInfo(name = "price")
    val price: Double,
    @ColumnInfo(name = "currency_code")
    val currencyCode: String,
    @ColumnInfo(name = "recorded_at")
    val recordedAt: Long
) {
    fun toDomain(): PriceHistoryPoint = PriceHistoryPoint(
        id = id,
        gameId = gameId,
        price = price,
        currencyCode = currencyCode,
        recordedAt = recordedAt
    )
}

@Entity(
    tableName = "notification_history",
    indices = [
        Index(value = ["created_at"], name = "index_notification_history_created_at"),
        Index(value = ["is_read"], name = "index_notification_history_is_read")
    ]
)
data class NotificationHistoryEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    @ColumnInfo(name = "title")
    val title: String,
    @ColumnInfo(name = "message")
    val message: String,
    @ColumnInfo(name = "related_url")
    val relatedUrl: String? = null,
    @ColumnInfo(name = "created_at")
    val createdAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "is_read")
    val isRead: Boolean = false,
    @ColumnInfo(name = "change_type", defaultValue = "INFO")
    val changeType: String = PriceChangeType.INFO.storageKey,
    @ColumnInfo(name = "game_title")
    val gameTitle: String? = null,
    @ColumnInfo(name = "old_price")
    val oldPrice: Double? = null,
    @ColumnInfo(name = "new_price")
    val newPrice: Double? = null,
    @ColumnInfo(name = "currency_code")
    val currencyCode: String? = null
) {
    fun toDomain(): NotificationEntry = NotificationEntry(
        id = id,
        title = title,
        message = message,
        relatedUrl = relatedUrl,
        createdAt = createdAt,
        isRead = isRead,
        changeType = PriceChangeType.fromKey(changeType),
        gameTitle = gameTitle,
        oldPrice = oldPrice,
        newPrice = newPrice,
        currencyCode = currencyCode
    )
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
