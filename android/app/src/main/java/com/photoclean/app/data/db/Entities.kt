package com.photoclean.app.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "photo_analysis")
data class PhotoAnalysisEntity(
    @PrimaryKey val photoId: Long,
    val dHash: Long,
    val sharpness: Float,
    val isFavorite: Boolean = false,
    val cityName: String? = null,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val lastModifiedMillis: Long
)

@Entity(tableName = "yearbook_config")
data class YearbookConfigEntity(
    @PrimaryKey val year: Int,
    val title: String,
    val coverPhotoId: Long? = null,
    val accentHex: String? = null
)

@Entity(tableName = "month_cleanup", primaryKeys = ["year", "month"])
data class MonthCleanupEntity(
    val year: Int,
    val month: Int,
    val deletedCount: Int,
    val freedBytes: Long,
    val clearedDaysCsv: String,
    val completedAtMillis: Long
)

@Entity(tableName = "custom_books")
data class CustomBookEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val accentHex: String,
    val coverPhotoId: Long? = null,
    val photoIdsCsv: String,
    val createdAtMillis: Long
)

@Entity(tableName = "demo_trashed")
data class DemoTrashedEntity(
    @PrimaryKey val photoId: Long,
    val trashedAtMillis: Long
)
