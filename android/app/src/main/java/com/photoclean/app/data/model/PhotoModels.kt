package com.photoclean.app.data.model

enum class CleanupSortMode(val label: String) {
    DATE("按日期"),
    SIZE("按大小"),
    SUGGESTED("智能推荐")
}

enum class MediaType {
    IMAGE,
    VIDEO
}

enum class SpecialCleanupMode(val title: String) {
    BIG_VIDEOS("大视频排行"),
    SCREENSHOTS("截图专项"),
    SIMILAR_BURSTS("相似连拍"),
    RANDOM_20("盲盒 20 张")
}

data class PhotoItem(
    val id: Long,
    val contentUri: String,
    val displayName: String,
    val takenAtMillis: Long,
    val year: Int,
    val month: Int,
    val day: Int,
    val sizeBytes: Long,
    val width: Int,
    val height: Int,
    val isFavorite: Boolean = false,
    val isScreenshot: Boolean = false,
    val mediaType: MediaType = MediaType.IMAGE,
    val durationMs: Long = 0L,
    val dHash: Long = 0L,
    val sharpness: Float = 0f,
    val cityName: String? = null,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val isDemo: Boolean = false
)

data class DayEntry(
    val day: Int,
    val coverPhoto: PhotoItem,
    val photos: List<PhotoItem>
)

data class MonthCleanupRecord(
    val year: Int,
    val month: Int,
    val deletedCount: Int,
    val freedBytes: Long,
    val clearedDays: Set<Int>,
    val completedAtMillis: Long
)

data class MonthSummary(
    val year: Int,
    val month: Int,
    val photoCount: Int,
    val totalBytes: Long,
    val days: List<DayEntry>,
    val cleanup: MonthCleanupRecord?
)

data class YearbookSummary(
    val year: Int,
    val title: String,
    val coverPhoto: PhotoItem?,
    val photoCount: Int,
    val cleanedMonths: Int,
    val customAccentHex: String? = null
)

data class YearbookDetail(
    val yearbook: YearbookSummary,
    val months: List<MonthSummary>,
    val photos: List<PhotoItem>
)

data class CleanupDeckItem(
    val key: String,
    val day: Int,
    val takenAtMillis: Long,
    val bestPhoto: PhotoItem,
    val photos: List<PhotoItem>,
    val isStack: Boolean,
    val suggestScore: Float = 0f
)

data class RecommendedCleanup(
    val year: Int,
    val month: Int,
    val photoCount: Int
)

data class CleanupSessionResult(
    val year: Int,
    val month: Int,
    val deletedCount: Int,
    val freedBytes: Long,
    val keptPhotos: List<PhotoItem>,
    val clearedDays: Set<Int>
)

data class OnThisDayGroup(
    val year: Int,
    val photos: List<PhotoItem>
)

data class CustomBookSummary(
    val id: Long,
    val title: String,
    val accentHex: String,
    val coverPhoto: PhotoItem?,
    val photos: List<PhotoItem>,
    val createdAtMillis: Long
)

data class CleanupStats(
    val totalFreedBytes: Long,
    val totalDeletedCount: Int,
    val cleanedMonthsCount: Int,
    val totalPhotosCount: Int
)

data class DiagnosticsSummary(
    val totalReclaimableBytes: Long,
    val totalReclaimableCount: Int,
    val videoCount: Int,
    val videoBytes: Long,
    val largestVideoBytes: Long,
    val videoPreview: PhotoItem?,
    val similarStackCount: Int,
    val similarRedundantCount: Int,
    val similarReclaimableBytes: Long,
    val similarPreview: PhotoItem?,
    val screenshotCount: Int,
    val screenshotBytes: Long,
    val screenshotPreview: PhotoItem?,
    val progressPercent: Int,
    val cleanedMonthsCount: Int,
    val totalActiveMonthsCount: Int,
    val totalFreedBytes: Long,
    val totalDeletedCount: Int
)

data class AnnualMonthStatus(
    val month: Int,
    val cleaned: Boolean,
    val photoCount: Int,
    val deletedCount: Int,
    val freedBytes: Long
)

data class AnnualReportData(
    val year: Int,
    val deletedCount: Int,
    val freedBytes: Long,
    val keptCount: Int,
    val cleanedMonthsCount: Int,
    val months: List<AnnualMonthStatus>,
    val highlightPhotos: List<PhotoItem>
)
