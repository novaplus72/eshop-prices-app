package com.example.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        CollectionGameEntity::class,
        RecentlyViewedEntity::class
    ],
    version = 6,
    exportSchema = false
)
abstract class EShopRadarDatabase : RoomDatabase() {
    abstract fun collectionGameDao(): CollectionGameDao
    abstract fun recentlyViewedDao(): RecentlyViewedDao

    companion object {
        private const val DATABASE_NAME = "eshop_radar.db"

        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE collection_games ADD COLUMN is_price_tracked INTEGER NOT NULL DEFAULT 0"
                )
                db.execSQL(
                    "ALTER TABLE collection_games ADD COLUMN price_history_json TEXT NOT NULL DEFAULT '[]'"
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
                    .addMigrations(MIGRATION_5_6)
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { db ->
                        instance = db
                    }
            }
        }
    }
}
