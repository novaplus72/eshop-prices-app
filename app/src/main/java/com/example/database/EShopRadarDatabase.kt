package com.example.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        CollectionGameEntity::class,
        RecentlyViewedEntity::class
    ],
    version = 5,
    exportSchema = false
)
abstract class EShopRadarDatabase : RoomDatabase() {
    abstract fun collectionGameDao(): CollectionGameDao
    abstract fun recentlyViewedDao(): RecentlyViewedDao

    companion object {
        private const val DATABASE_NAME = "eshop_radar.db"

        @Volatile
        private var instance: EShopRadarDatabase? = null

        fun getInstance(context: Context): EShopRadarDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    EShopRadarDatabase::class.java,
                    DATABASE_NAME
                )
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { db ->
                        instance = db
                    }
            }
        }
    }
}
