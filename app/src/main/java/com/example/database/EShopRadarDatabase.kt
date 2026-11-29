package com.example.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        FavoriteGameEntity::class,
        PriceHistoryEntity::class,
        NotificationHistoryEntity::class,
        RecentlyViewedEntity::class
    ],
    version = 4,
    exportSchema = false
)
abstract class EShopRadarDatabase : RoomDatabase() {
    abstract fun favoriteGameDao(): FavoriteGameDao
    abstract fun priceHistoryDao(): PriceHistoryDao
    abstract fun notificationHistoryDao(): NotificationHistoryDao
    abstract fun recentlyViewedDao(): RecentlyViewedDao

    companion object {
        private const val DATABASE_NAME = "eshop_radar.db"

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE favorite_games ADD COLUMN target_price REAL")
                db.execSQL("ALTER TABLE favorite_games ADD COLUMN is_pinned INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE favorite_games ADD COLUMN category TEXT NOT NULL DEFAULT 'WISHLIST'")
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE favorite_games ADD COLUMN last_known_price REAL")
                db.execSQL("ALTER TABLE favorite_games ADD COLUMN previous_price REAL")
                db.execSQL("ALTER TABLE favorite_games ADD COLUMN last_checked_currency TEXT")
                db.execSQL("ALTER TABLE favorite_games ADD COLUMN last_etag TEXT")
                db.execSQL("ALTER TABLE favorite_games ADD COLUMN last_modified_header TEXT")
                db.execSQL("ALTER TABLE favorite_games ADD COLUMN tracking_status TEXT NOT NULL DEFAULT 'PENDING'")

                db.execSQL("ALTER TABLE notification_history ADD COLUMN change_type TEXT NOT NULL DEFAULT 'INFO'")
                db.execSQL("ALTER TABLE notification_history ADD COLUMN game_title TEXT")
                db.execSQL("ALTER TABLE notification_history ADD COLUMN old_price REAL")
                db.execSQL("ALTER TABLE notification_history ADD COLUMN new_price REAL")
                db.execSQL("ALTER TABLE notification_history ADD COLUMN currency_code TEXT")
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `price_history` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `game_id` INTEGER NOT NULL,
                        `price` REAL NOT NULL,
                        `currency_code` TEXT NOT NULL,
                        `recorded_at` INTEGER NOT NULL,
                        FOREIGN KEY(`game_id`) REFERENCES `favorite_games`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_price_history_game_id_recorded_at` ON `price_history` (`game_id`, `recorded_at`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_favorite_games_is_pinned_added_at` ON `favorite_games` (`is_pinned`, `added_at`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_favorite_games_game_slug` ON `favorite_games` (`game_slug`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_notification_history_created_at` ON `notification_history` (`created_at`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_notification_history_is_read` ON `notification_history` (`is_read`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_recently_viewed_viewed_at` ON `recently_viewed` (`viewed_at`)"
                )
            }
        }

        @Volatile
        private var instance: EShopRadarDatabase? = null

        fun getInstance(context: Context): EShopRadarDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    EShopRadarDatabase::class.java,
                    DATABASE_NAME
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)
                    .build()
                    .also { db ->
                        instance = db
                    }
            }
        }
    }
}
