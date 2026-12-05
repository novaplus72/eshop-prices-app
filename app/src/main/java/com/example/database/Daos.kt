package com.example.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface CollectionGameDao {
    @Query("SELECT * FROM collection_games ORDER BY is_pinned DESC, updated_at DESC")
    fun observeAllGames(): Flow<List<CollectionGameEntity>>

    @Query("SELECT * FROM collection_games ORDER BY is_pinned DESC, updated_at DESC")
    suspend fun getAllGamesSnapshot(): List<CollectionGameEntity>

    @Query("SELECT * FROM collection_games WHERE id = :id LIMIT 1")
    suspend fun getGameById(id: Long): CollectionGameEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertGame(entity: CollectionGameEntity): Long

    @Update
    suspend fun updateGame(entity: CollectionGameEntity)

    @Query("UPDATE collection_games SET status = :status, updated_at = :updatedAt WHERE id = :id")
    suspend fun updateStatus(id: Long, status: String, updatedAt: Long)

    @Query("UPDATE collection_games SET is_pinned = :pinned, updated_at = :updatedAt WHERE id = :id")
    suspend fun setPinned(id: Long, pinned: Boolean, updatedAt: Long)

    @Query("UPDATE collection_games SET is_price_tracked = :tracked, updated_at = :updatedAt WHERE id = :id")
    suspend fun setPriceTracked(id: Long, tracked: Boolean, updatedAt: Long)

    @Query("UPDATE collection_games SET is_price_tracked = :tracked, updated_at = :updatedAt WHERE id IN (:ids)")
    suspend fun setPriceTrackedForIds(ids: List<Long>, tracked: Boolean, updatedAt: Long)

    @Query("UPDATE collection_games SET status = :status, updated_at = :updatedAt WHERE id IN (:ids)")
    suspend fun updateStatusForIds(ids: List<Long>, status: String, updatedAt: Long)

    @Query("DELETE FROM collection_games WHERE id IN (:ids)")
    suspend fun deleteByIds(ids: List<Long>)

    @Query("DELETE FROM collection_games WHERE id = :id")
    suspend fun deleteById(id: Long)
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
