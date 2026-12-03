package com.photoclean.app.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        PhotoAnalysisEntity::class,
        YearbookConfigEntity::class,
        MonthCleanupEntity::class,
        CustomBookEntity::class,
        DemoTrashedEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class PhotoCleanDatabase : RoomDatabase() {
    abstract fun dao(): PhotoCleanDao

    companion object {
        @Volatile
        private var INSTANCE: PhotoCleanDatabase? = null

        fun getInstance(context: Context): PhotoCleanDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    PhotoCleanDatabase::class.java,
                    "photoclean_local.db"
                ).fallbackToDestructiveMigration().build().also { INSTANCE = it }
            }
        }
    }
}
