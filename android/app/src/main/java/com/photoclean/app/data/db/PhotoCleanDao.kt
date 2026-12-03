package com.photoclean.app.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query

@Dao
interface PhotoCleanDao {

    // Photo Analysis Cache (dHash, sharpness, local favorites)
    @Query("SELECT * FROM photo_analysis")
    suspend fun getAllAnalysis(): List<PhotoAnalysisEntity>

    @Query("SELECT * FROM photo_analysis WHERE photoId = :photoId")
    suspend fun getAnalysis(photoId: Long): PhotoAnalysisEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAnalysis(entity: PhotoAnalysisEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAnalysisList(entities: List<PhotoAnalysisEntity>)

    // Yearbook Customization
    @Query("SELECT * FROM yearbook_config")
    suspend fun getAllYearbookConfigs(): List<YearbookConfigEntity>

    @Query("SELECT * FROM yearbook_config WHERE year = :year")
    suspend fun getYearbookConfig(year: Int): YearbookConfigEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertYearbookConfig(config: YearbookConfigEntity)

    // Month Cleanup Stamps & History
    @Query("SELECT * FROM month_cleanup")
    suspend fun getAllMonthCleanups(): List<MonthCleanupEntity>

    @Query("SELECT * FROM month_cleanup WHERE year = :year AND month = :month")
    suspend fun getMonthCleanup(year: Int, month: Int): MonthCleanupEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMonthCleanup(cleanup: MonthCleanupEntity)

    @Query("DELETE FROM month_cleanup")
    suspend fun clearAllMonthCleanups()

    // Custom Flipbooks
    @Query("SELECT * FROM custom_books ORDER BY createdAtMillis DESC")
    suspend fun getAllCustomBooks(): List<CustomBookEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCustomBook(book: CustomBookEntity): Long

    @Query("DELETE FROM custom_books WHERE id = :id")
    suspend fun deleteCustomBook(id: Long)

    // Demo Mode Virtual Trash (so users can safely test full delete/restore cycle)
    @Query("SELECT photoId FROM demo_trashed")
    suspend fun getDemoTrashedIds(): List<Long>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDemoTrashed(items: List<DemoTrashedEntity>)

    @Query("DELETE FROM demo_trashed")
    suspend fun clearDemoTrashed()
}
