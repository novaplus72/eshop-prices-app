package com.example.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface FavoriteGameDao {
    @Query("SELECT * FROM favorite_games ORDER BY is_pinned DESC, added_at DESC")
    fun observeAllFavorites(): Flow<List<FavoriteGameEntity>>

    @Query("SELECT * FROM favorite_games ORDER BY is_pinned DESC, added_at DESC")
    suspend fun getAllFavoritesSnapshot(): List<FavoriteGameEntity>

    @Query("SELECT * FROM favorite_games WHERE id = :id LIMIT 1")
    suspend fun getFavoriteById(id: Long): FavoriteGameEntity?

    @Query("SELECT * FROM favorite_games WHERE is_pinned = 1 ORDER BY added_at DESC LIMIT 6")
    fun observePinnedFavorites(): Flow<List<FavoriteGameEntity>>

    @Query("SELECT COUNT(*) FROM favorite_games")
    fun observeFavoritesCount(): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFavorite(entity: FavoriteGameEntity): Long

    @Update
    suspend fun updateFavorite(entity: FavoriteGameEntity)

    @Query("UPDATE favorite_games SET is_pinned = :pinned WHERE id = :id")
    suspend fun setPinned(id: Long, pinned: Boolean)

    @Query(
        """
        UPDATE favorite_games
        SET last_known_price = :lastKnownPrice,
            previous_price = :previousPrice,
            last_checked_currency = :currencyCode,
            last_checked_at = :checkedAt,
            last_etag = :etag,
            last_modified_header = :lastModifiedHeader,
            tracking_status = :trackingStatus
        WHERE id = :id
        """
    )
    suspend fun updatePriceTracking(
        id: Long,
        lastKnownPrice: Double?,
        previousPrice: Double?,
        currencyCode: String?,
        checkedAt: Long,
        etag: String?,
        lastModifiedHeader: String?,
        trackingStatus: String
    )

    @Query("DELETE FROM favorite_games WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Dao
interface NotificationHistoryDao {
    @Query("SELECT * FROM notification_history ORDER BY created_at DESC")
    fun observeHistory(): Flow<List<NotificationHistoryEntity>>

    @Query("SELECT COUNT(*) FROM notification_history WHERE is_read = 0")
    fun observeUnreadCount(): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertNotification(entity: NotificationHistoryEntity): Long

    @Query("UPDATE notification_history SET is_read = 1 WHERE id = :id")
    suspend fun markAsRead(id: Long)

    @Query("UPDATE notification_history SET is_read = 1 WHERE is_read = 0")
    suspend fun markAllAsRead()

    @Query("DELETE FROM notification_history")
    suspend fun clearAll()
}

@Dao
interface RecentlyViewedDao {
    @Query("SELECT * FROM recently_viewed ORDER BY viewed_at DESC LIMIT 10")
    fun observeRecentlyViewed(): Flow<List<RecentlyViewedEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRecentlyViewed(entity: RecentlyViewedEntity)

    @Query("DELETE FROM recently_viewed")
    suspend fun clearAll()
}

@Dao
interface PriceHistoryDao {
    @Query("SELECT * FROM price_history ORDER BY recorded_at ASC")
    fun observeAllHistory(): Flow<List<PriceHistoryEntity>>

    @Query("SELECT * FROM price_history WHERE game_id = :gameId ORDER BY recorded_at ASC")
    fun observeHistoryForGame(gameId: Long): Flow<List<PriceHistoryEntity>>

    @Query("SELECT * FROM price_history WHERE game_id = :gameId ORDER BY recorded_at DESC LIMIT 1")
    suspend fun getLatestPointForGame(gameId: Long): PriceHistoryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPoint(entity: PriceHistoryEntity): Long

    @Query(
        """
        DELETE FROM price_history
        WHERE game_id = :gameId
          AND id NOT IN (
              SELECT id FROM price_history
              WHERE game_id = :gameId
              ORDER BY recorded_at DESC
              LIMIT :maxPoints
          )
        """
    )
    suspend fun pruneExcessForGame(gameId: Long, maxPoints: Int = 60)
}
