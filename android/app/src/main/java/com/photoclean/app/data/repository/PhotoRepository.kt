package com.photoclean.app.data.repository

import android.content.ContentUris
import android.content.Context
import android.content.IntentSender
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.util.Size
import androidx.exifinterface.media.ExifInterface
import com.photoclean.app.util.OfflineCityGeocoder
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import com.photoclean.app.data.db.CustomBookEntity
import com.photoclean.app.data.db.DemoTrashedEntity
import com.photoclean.app.data.db.MonthCleanupEntity
import com.photoclean.app.data.db.PhotoAnalysisEntity
import com.photoclean.app.data.db.PhotoCleanDao
import com.photoclean.app.data.db.YearbookConfigEntity
import com.photoclean.app.data.model.AnnualMonthStatus
import com.photoclean.app.data.model.AnnualReportData
import com.photoclean.app.data.model.CleanupDeckItem
import com.photoclean.app.data.model.CleanupSessionResult
import com.photoclean.app.data.model.CleanupSortMode
import com.photoclean.app.data.model.CleanupStats
import com.photoclean.app.data.model.CustomBookSummary
import com.photoclean.app.data.model.DayEntry
import com.photoclean.app.data.model.DiagnosticsSummary
import com.photoclean.app.data.model.MediaType
import com.photoclean.app.data.model.MonthCleanupRecord
import com.photoclean.app.data.model.MonthSummary
import com.photoclean.app.data.model.OnThisDayGroup
import com.photoclean.app.data.model.PhotoItem
import com.photoclean.app.data.model.RecommendedCleanup
import com.photoclean.app.data.model.SpecialCleanupMode
import com.photoclean.app.data.model.YearbookDetail
import com.photoclean.app.data.model.YearbookSummary
import com.photoclean.app.engine.SimilarityEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.ZoneId

class PhotoRepository(
    private val context: Context,
    private val dao: PhotoCleanDao
) {
    private val zone = ZoneId.systemDefault()

    suspend fun loadPhotos(useDemoMode: Boolean): List<PhotoItem> = withContext(Dispatchers.IO) {
        val analysisMap = dao.getAllAnalysis().associateBy { it.photoId }
        if (useDemoMode) {
            val trashedIds = dao.getDemoTrashedIds().toSet()
            DemoAlbumProvider.createDemoPhotos()
                .filterNot { trashedIds.contains(it.id) }
                .map { p ->
                    val a = analysisMap[p.id]
                    if (a != null) {
                        p.copy(
                            isFavorite = a.isFavorite,
                            dHash = a.dHash,
                            sharpness = a.sharpness,
                            cityName = a.cityName ?: p.cityName
                        )
                    } else p
                }
        } else {
            (queryMediaStorePhotos(analysisMap) + queryMediaStoreVideos(analysisMap))
                .sortedByDescending { it.takenAtMillis }
        }
    }

    private fun queryMediaStoreVideos(analysisMap: Map<Long, PhotoAnalysisEntity>): List<PhotoItem> {
        val result = mutableListOf<PhotoItem>()
        val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        } else {
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI
        }
        val projection = mutableListOf(
            MediaStore.Video.Media._ID,
            MediaStore.Video.Media.DISPLAY_NAME,
            MediaStore.Video.Media.DATE_TAKEN,
            MediaStore.Video.Media.DATE_ADDED,
            MediaStore.Video.Media.SIZE,
            MediaStore.Video.Media.WIDTH,
            MediaStore.Video.Media.HEIGHT,
            MediaStore.Video.Media.DURATION
        )
        val selection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            "${MediaStore.Video.Media.IS_TRASHED} = 0 AND ${MediaStore.Video.Media.SIZE} > 0"
        } else {
            "${MediaStore.Video.Media.SIZE} > 0"
        }
        val sortOrder = "${MediaStore.Video.Media.DATE_TAKEN} DESC, ${MediaStore.Video.Media.DATE_ADDED} DESC"

        runCatching {
            context.contentResolver.query(collection, projection.toTypedArray(), selection, null, sortOrder)?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media._ID)
                val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DISPLAY_NAME)
                val takenCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DATE_TAKEN)
                val addedCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DATE_ADDED)
                val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.SIZE)
                val wCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.WIDTH)
                val hCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.HEIGHT)
                val durCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DURATION)

                while (cursor.moveToNext()) {
                    val rawId = cursor.getLong(idCol)
                    // Offset video IDs to avoid colliding with Image MediaStore IDs
                    val uniqueId = rawId + 1_000_000_000_000L
                    val name = cursor.getString(nameCol) ?: "VID_$rawId.mp4"
                    val rawTaken = cursor.getLong(takenCol)
                    val rawAdded = cursor.getLong(addedCol)
                    val takenAt = when {
                        rawTaken > 100_000_000_000L -> rawTaken
                        rawAdded > 0L -> rawAdded * 1000L
                        else -> System.currentTimeMillis()
                    }
                    val zdt = Instant.ofEpochMilli(takenAt).atZone(zone)
                    val cached = analysisMap[uniqueId]
                    val uri = ContentUris.withAppendedId(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, rawId).toString()

                    result.add(
                        PhotoItem(
                            id = uniqueId,
                            contentUri = uri,
                            displayName = name,
                            takenAtMillis = takenAt,
                            year = zdt.year,
                            month = zdt.monthValue,
                            day = zdt.dayOfMonth,
                            sizeBytes = cursor.getLong(sizeCol),
                            width = cursor.getInt(wCol),
                            height = cursor.getInt(hCol),
                            isFavorite = cached?.isFavorite ?: false,
                            isScreenshot = false,
                            mediaType = MediaType.VIDEO,
                            durationMs = cursor.getLong(durCol),
                            cityName = cached?.cityName,
                            latitude = cached?.latitude,
                            longitude = cached?.longitude,
                            isDemo = false
                        )
                    )
                }
            }
        }
        return result
    }

    private fun queryMediaStorePhotos(analysisMap: Map<Long, PhotoAnalysisEntity>): List<PhotoItem> {
        val result = mutableListOf<PhotoItem>()
        val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        } else {
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI
        }

        val projection = mutableListOf(
            MediaStore.Images.Media._ID,
            MediaStore.Images.Media.DISPLAY_NAME,
            MediaStore.Images.Media.DATE_TAKEN,
            MediaStore.Images.Media.DATE_ADDED,
            MediaStore.Images.Media.DATE_MODIFIED,
            MediaStore.Images.Media.SIZE,
            MediaStore.Images.Media.WIDTH,
            MediaStore.Images.Media.HEIGHT
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            projection.add(MediaStore.Images.Media.BUCKET_DISPLAY_NAME)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            projection.add(MediaStore.Images.Media.IS_FAVORITE)
        }

        val selection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            "${MediaStore.Images.Media.IS_TRASHED} = 0 AND ${MediaStore.Images.Media.SIZE} > 0"
        } else {
            "${MediaStore.Images.Media.SIZE} > 0"
        }

        val sortOrder = "${MediaStore.Images.Media.DATE_TAKEN} DESC, ${MediaStore.Images.Media.DATE_ADDED} DESC"

        runCatching {
            context.contentResolver.query(
                collection,
                projection.toTypedArray(),
                selection,
                null,
                sortOrder
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media._ID)
                val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DISPLAY_NAME)
                val takenCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DATE_TAKEN)
                val addedCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DATE_ADDED)
                val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.SIZE)
                val wCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.WIDTH)
                val hCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.HEIGHT)
                val bucketCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    cursor.getColumnIndex(MediaStore.Images.Media.BUCKET_DISPLAY_NAME)
                } else -1
                val favCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    cursor.getColumnIndex(MediaStore.Images.Media.IS_FAVORITE)
                } else -1

                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idCol)
                    val name = cursor.getString(nameCol) ?: "IMG_$id.jpg"
                    val rawTaken = cursor.getLong(takenCol)
                    val rawAddedSec = cursor.getLong(addedCol)
                    val takenAt = when {
                        rawTaken > 100_000_000_000L -> rawTaken
                        rawAddedSec > 0L -> rawAddedSec * 1000L
                        else -> System.currentTimeMillis()
                    }
                    val zdt = Instant.ofEpochMilli(takenAt).atZone(zone)
                    val size = cursor.getLong(sizeCol)
                    val w = cursor.getInt(wCol)
                    val h = cursor.getInt(hCol)
                    val bucket = if (bucketCol >= 0) cursor.getString(bucketCol) ?: "" else ""
                    val sysFav = favCol >= 0 && cursor.getInt(favCol) == 1
                    val isScreenshot = bucket.contains("screenshot", ignoreCase = true) ||
                        name.contains("screenshot", ignoreCase = true) ||
                        name.contains("截屏")

                    val cached = analysisMap[id]
                    val uri = ContentUris.withAppendedId(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, id).toString()

                    result.add(
                        PhotoItem(
                            id = id,
                            contentUri = uri,
                            displayName = name,
                            takenAtMillis = takenAt,
                            year = zdt.year,
                            month = zdt.monthValue,
                            day = zdt.dayOfMonth,
                            sizeBytes = size,
                            width = w,
                            height = h,
                            isFavorite = cached?.isFavorite ?: sysFav,
                            isScreenshot = isScreenshot,
                            dHash = cached?.dHash ?: 0L,
                            sharpness = cached?.sharpness ?: 0f,
                            cityName = cached?.cityName,
                            latitude = cached?.latitude,
                            longitude = cached?.longitude,
                            isDemo = false
                        )
                    )
                }
            }
        }
        return result
    }

    /**
     * Fast non-blocking bounded parallel analysis for unindexed photos in a month:
     * Uses Android 10+ hardware loadThumbnail(128x128) (10x-20x faster than full-stream JPEG decode)
     * with 4 parallel workers and a safe per-pass budget so large months NEVER freeze or loop.
     */
    suspend fun analyzeBatchInBackground(
        photos: List<PhotoItem>,
        maxAnalyzeCount: Int = 60
    ): Map<Long, PhotoAnalysisEntity> = withContext(Dispatchers.Default) {
        val unindexed = photos
            .filter { !it.isDemo && it.mediaType == MediaType.IMAGE && it.dHash == 0L }
            .take(maxAnalyzeCount)
        if (unindexed.isEmpty()) return@withContext emptyMap()

        val semaphore = Semaphore(4)
        val analyzed = coroutineScope {
            unindexed.map { photo ->
                async {
                    semaphore.withPermit {
                        val bmp = decodeFastThumbnail(photo) ?: return@withPermit null
                        val (hash, sharp) = SimilarityEngine.analyzeBitmap(bmp)
                        bmp.recycle()
                        val loc = extractExifLocation(photo)
                        PhotoAnalysisEntity(
                            photoId = photo.id,
                            dHash = hash,
                            sharpness = sharp,
                            isFavorite = photo.isFavorite,
                            cityName = loc?.first ?: photo.cityName,
                            latitude = loc?.second ?: photo.latitude,
                            longitude = loc?.third ?: photo.longitude,
                            lastModifiedMillis = System.currentTimeMillis()
                        )
                    }
                }
            }.awaitAll().filterNotNull()
        }

        if (analyzed.isNotEmpty()) {
            withContext(Dispatchers.IO) {
                dao.upsertAnalysisList(analyzed)
            }
        }
        analyzed.associateBy { it.photoId }
    }

    /**
     * Resolves EXIF GPS -> offline city name on-demand for a single viewed photo and caches in Room.
     */
    suspend fun resolveCityForPhoto(photo: PhotoItem): Triple<String?, Double?, Double?>? =
        withContext(Dispatchers.IO) {
            if (photo.isDemo || !photo.cityName.isNullOrBlank()) {
                return@withContext Triple(photo.cityName, photo.latitude, photo.longitude)
            }
            val loc = extractExifLocation(photo) ?: return@withContext null
            val existing = dao.getAnalysis(photo.id)
            dao.upsertAnalysis(
                PhotoAnalysisEntity(
                    photoId = photo.id,
                    dHash = existing?.dHash ?: photo.dHash,
                    sharpness = existing?.sharpness ?: photo.sharpness,
                    isFavorite = existing?.isFavorite ?: photo.isFavorite,
                    cityName = loc.first,
                    latitude = loc.second,
                    longitude = loc.third,
                    lastModifiedMillis = System.currentTimeMillis()
                )
            )
            loc
        }

    private fun extractExifLocation(photo: PhotoItem): Triple<String?, Double, Double>? {
        if (photo.isDemo) return null
        return runCatching {
            val baseUri = Uri.parse(photo.contentUri)
            val originalUri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                runCatching { MediaStore.setRequireOriginal(baseUri) }.getOrDefault(baseUri)
            } else baseUri

            val latLng: DoubleArray? = if (photo.mediaType == MediaType.VIDEO) {
                extractVideoIsoLocation(originalUri) ?: extractVideoIsoLocation(baseUri)
            } else {
                // Prefer seekable FileDescriptor first (works reliably for HEIC/HEIF/DNG/JPEG on OEM ROMs)
                readExifLatLongViaFd(originalUri)
                    ?: readExifLatLongViaStream(originalUri)
                    ?: readExifLatLongViaFd(baseUri)
                    ?: readExifLatLongViaStream(baseUri)
            }

            if (latLng == null || (latLng[0] == 0.0 && latLng[1] == 0.0)) return@runCatching null
            val lat = latLng[0]
            val lng = latLng[1]
            val city = OfflineCityGeocoder.lookupCity(lat, lng)
            Triple(city, lat, lng)
        }.getOrNull()
    }

    private fun readExifLatLongViaFd(uri: Uri): DoubleArray? = runCatching {
        context.contentResolver.openFileDescriptor(uri, "r")?.use { pfd ->
            ExifInterface(pfd.fileDescriptor).latLong
        }
    }.getOrNull()

    private fun readExifLatLongViaStream(uri: Uri): DoubleArray? = runCatching {
        context.contentResolver.openInputStream(uri)?.use { stream ->
            ExifInterface(stream).latLong
        }
    }.getOrNull()

    private fun extractVideoIsoLocation(uri: Uri): DoubleArray? = runCatching {
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(context, uri)
            val iso = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_LOCATION) ?: return@runCatching null
            // ISO-6709 format e.g. "+31.2304+121.4737/" or "+31.2304+121.4737+012.0/"
            val match = Regex("""([+-]\d+(?:\.\d+)?)([+-]\d+(?:\.\d+)?)""").find(iso) ?: return@runCatching null
            val lat = match.groupValues[1].toDoubleOrNull() ?: return@runCatching null
            val lng = match.groupValues[2].toDoubleOrNull() ?: return@runCatching null
            doubleArrayOf(lat, lng)
        } finally {
            runCatching { retriever.release() }
        }
    }.getOrNull()

    private fun decodeFastThumbnail(photo: PhotoItem): Bitmap? = runCatching {
        val uri = Uri.parse(photo.contentUri)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val thumb = runCatching {
                context.contentResolver.loadThumbnail(uri, Size(128, 128), null)
            }.getOrNull()
            if (thumb != null) return@runCatching thumb
        }
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, opts)
        }
        val maxSide = maxOf(opts.outWidth, opts.outHeight).coerceAtLeast(1)
        val sample = (maxSide / 128).coerceAtLeast(1)
        val decodeOpts = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.RGB_565
        }
        context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, decodeOpts)
        }
    }.getOrNull()

    suspend fun buildYearbooks(photos: List<PhotoItem>): List<YearbookSummary> = withContext(Dispatchers.IO) {
        val configs = dao.getAllYearbookConfigs().associateBy { it.year }
        val cleanups = dao.getAllMonthCleanups().groupBy { it.year }
        val byYear = photos.groupBy { it.year }

        byYear.entries
            .sortedBy { it.key }
            .map { (year, yearPhotos) ->
                val cfg = configs[year]
                val cover = cfg?.coverPhotoId?.let { cid -> yearPhotos.firstOrNull { it.id == cid } }
                    ?: yearPhotos.firstOrNull { it.isFavorite }
                    ?: yearPhotos.firstOrNull()
                YearbookSummary(
                    year = year,
                    title = cfg?.title ?: "我的 $year",
                    coverPhoto = cover,
                    photoCount = yearPhotos.size,
                    cleanedMonths = cleanups[year]?.size ?: 0,
                    customAccentHex = cfg?.accentHex
                )
            }
    }

    suspend fun buildYearbookDetail(year: Int, allPhotos: List<PhotoItem>): YearbookDetail = withContext(Dispatchers.IO) {
        val yearPhotos = allPhotos.filter { it.year == year }.sortedBy { it.takenAtMillis }
        val cfg = dao.getYearbookConfig(year)
        val cleanups = dao.getAllMonthCleanups()
            .filter { it.year == year }
            .associateBy { it.month }

        val cover = cfg?.coverPhotoId?.let { cid -> yearPhotos.firstOrNull { it.id == cid } }
            ?: yearPhotos.firstOrNull { it.isFavorite }
            ?: yearPhotos.firstOrNull()

        val months = (1..12).map { m ->
            val mPhotos = yearPhotos.filter { it.month == m }
            val days = mPhotos.groupBy { it.day }
                .entries
                .sortedBy { it.key }
                .map { (day, dPhotos) ->
                    DayEntry(
                        day = day,
                        coverPhoto = SimilarityEngine.pickBestPhoto(dPhotos),
                        photos = dPhotos
                    )
                }
            val cEntity = cleanups[m]
            MonthSummary(
                year = year,
                month = m,
                photoCount = mPhotos.size,
                totalBytes = mPhotos.sumOf { it.sizeBytes },
                days = days,
                cleanup = cEntity?.toDomain()
            )
        }

        YearbookDetail(
            yearbook = YearbookSummary(
                year = year,
                title = cfg?.title ?: "我的 $year",
                coverPhoto = cover,
                photoCount = yearPhotos.size,
                cleanedMonths = cleanups.size,
                customAccentHex = cfg?.accentHex
            ),
            months = months,
            photos = yearPhotos
        )
    }

    suspend fun findRecommendedCleanup(allPhotos: List<PhotoItem>): RecommendedCleanup? = withContext(Dispatchers.IO) {
        if (allPhotos.isEmpty()) return@withContext null
        val cleanedKeys = dao.getAllMonthCleanups().map { it.year to it.month }.toSet()
        val grouped = allPhotos.groupBy { it.year to it.month }

        // Prefer uncleaned month with highest photo count; fallback to most recent month with photos
        val bestUncleaned = grouped.entries
            .filterNot { cleanedKeys.contains(it.key) }
            .maxByOrNull { it.value.size }

        val target = bestUncleaned ?: grouped.entries.maxByOrNull { it.key.first * 100 + it.key.second }
        target?.let {
            RecommendedCleanup(
                year = it.key.first,
                month = it.key.second,
                photoCount = it.value.size
            )
        }
    }

    /**
     * Instant (<15ms) deck builder: NEVER blocks on bitmap decoding!
     */
    fun buildCleanupDeckImmediate(
        year: Int,
        month: Int,
        allPhotos: List<PhotoItem>,
        sortMode: CleanupSortMode
    ): List<CleanupDeckItem> {
        val monthPhotos = allPhotos.filter { it.year == year && it.month == month }
        return SimilarityEngine.buildCleanupDeck(monthPhotos, sortMode)
    }

    suspend fun updateYearbookConfig(year: Int, title: String? = null, coverPhotoId: Long? = null, accentHex: String? = null) {
        withContext(Dispatchers.IO) {
            val existing = dao.getYearbookConfig(year)
            dao.upsertYearbookConfig(
                YearbookConfigEntity(
                    year = year,
                    title = title ?: existing?.title ?: "我的 $year",
                    coverPhotoId = coverPhotoId ?: existing?.coverPhotoId,
                    accentHex = accentHex ?: existing?.accentHex
                )
            )
        }
    }

    suspend fun toggleFavorite(photo: PhotoItem): Boolean = withContext(Dispatchers.IO) {
        val nextFav = !photo.isFavorite
        val existing = dao.getAnalysis(photo.id)
        dao.upsertAnalysis(
            PhotoAnalysisEntity(
                photoId = photo.id,
                dHash = existing?.dHash ?: photo.dHash,
                sharpness = existing?.sharpness ?: photo.sharpness,
                isFavorite = nextFav,
                lastModifiedMillis = System.currentTimeMillis()
            )
        )
        nextFav
    }

    /**
     * Builds an Android 11+ native system Trash confirmation IntentSender for real MediaStore photos.
     * Moves selected photos to Android's system Trash ("最近删除", recoverable for 30 days).
     */
    fun createSystemTrashIntentSender(photos: List<PhotoItem>): IntentSender? {
        val realUris = photos.filterNot { it.isDemo }.map { Uri.parse(it.contentUri) }
        if (realUris.isEmpty()) return null
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            MediaStore.createTrashRequest(context.contentResolver, realUris, true).intentSender
        } else {
            null
        }
    }

    /**
     * Fallback deletion for Android 8–10 (API 26–29) or virtual trash for Demo photos.
     */
    suspend fun executeTrashFallbackOrDemo(photos: List<PhotoItem>) = withContext(Dispatchers.IO) {
        val demoPhotos = photos.filter { it.isDemo }
        if (demoPhotos.isNotEmpty()) {
            val now = System.currentTimeMillis()
            dao.insertDemoTrashed(demoPhotos.map { DemoTrashedEntity(it.id, now) })
        }
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
            for (p in photos.filterNot { it.isDemo }) {
                runCatching { context.contentResolver.delete(Uri.parse(p.contentUri), null, null) }
            }
        }
    }

    suspend fun recordMonthCleanup(
        year: Int,
        month: Int,
        deletedPhotos: List<PhotoItem>,
        remainingMonthPhotos: List<PhotoItem>
    ): CleanupSessionResult = withContext(Dispatchers.IO) {
        val deletedIds = deletedPhotos.map { it.id }.toSet()
        val kept = remainingMonthPhotos.filterNot { deletedIds.contains(it.id) }
        val keptDays = kept.map { it.day }.toSet()
        val deletedDays = deletedPhotos.map { it.day }.toSet()
        val newlyClearedDays = deletedDays.filterNot { keptDays.contains(it) }.toSet()

        val existing = dao.getMonthCleanup(year, month)
        val prevCleared = existing?.toDomain()?.clearedDays ?: emptySet()
        val allCleared = (prevCleared + newlyClearedDays).filterNot { keptDays.contains(it) }.toSet()

        val addedBytes = deletedPhotos.sumOf { it.sizeBytes }
        val totalDeleted = (existing?.deletedCount ?: 0) + deletedPhotos.size
        val totalFreed = (existing?.freedBytes ?: 0L) + addedBytes

        dao.upsertMonthCleanup(
            MonthCleanupEntity(
                year = year,
                month = month,
                deletedCount = totalDeleted,
                freedBytes = totalFreed,
                clearedDaysCsv = allCleared.sorted().joinToString(","),
                completedAtMillis = System.currentTimeMillis()
            )
        )

        CleanupSessionResult(
            year = year,
            month = month,
            deletedCount = deletedPhotos.size,
            freedBytes = addedBytes,
            keptPhotos = kept,
            clearedDays = allCleared
        )
    }

    fun getOnThisDayGroups(month: Int, day: Int, allPhotos: List<PhotoItem>): List<OnThisDayGroup> {
        return allPhotos
            .filter { it.month == month && it.day == day }
            .groupBy { it.year }
            .entries
            .sortedBy { it.key }
            .map { (yr, list) -> OnThisDayGroup(yr, list.sortedBy { it.takenAtMillis }) }
    }

    suspend fun loadCustomBooks(allPhotos: List<PhotoItem>): List<CustomBookSummary> = withContext(Dispatchers.IO) {
        val photoMap = allPhotos.associateBy { it.id }
        dao.getAllCustomBooks().map { entity ->
            val ids = entity.photoIdsCsv.split(",").mapNotNull { it.trim().toLongOrNull() }
            val bookPhotos = ids.mapNotNull { photoMap[it] }
            val cover = entity.coverPhotoId?.let { photoMap[it] } ?: bookPhotos.firstOrNull()
            CustomBookSummary(
                id = entity.id,
                title = entity.title,
                accentHex = entity.accentHex,
                coverPhoto = cover,
                photos = bookPhotos,
                createdAtMillis = entity.createdAtMillis
            )
        }
    }

    suspend fun createCustomBook(title: String, accentHex: String, photoIds: List<Long>) = withContext(Dispatchers.IO) {
        dao.upsertCustomBook(
            CustomBookEntity(
                title = title,
                accentHex = accentHex,
                coverPhotoId = photoIds.firstOrNull(),
                photoIdsCsv = photoIds.joinToString(","),
                createdAtMillis = System.currentTimeMillis()
            )
        )
    }

    suspend fun deleteCustomBook(id: Long) = withContext(Dispatchers.IO) {
        dao.deleteCustomBook(id)
    }

    /**
     * Slidebox-style one-tap archive of a photo into an existing Custom Book.
     */
    suspend fun addPhotoToCustomBook(bookId: Long, photoId: Long) = withContext(Dispatchers.IO) {
        val book = dao.getAllCustomBooks().firstOrNull { it.id == bookId } ?: return@withContext
        val existingIds = book.photoIdsCsv.split(",").mapNotNull { it.trim().toLongOrNull() }.toMutableList()
        if (!existingIds.contains(photoId)) {
            existingIds.add(photoId)
        }
        dao.upsertCustomBook(
            book.copy(
                coverPhotoId = book.coverPhotoId ?: photoId,
                photoIdsCsv = existingIds.joinToString(",")
            )
        )
    }

    suspend fun buildDiagnostics(allPhotos: List<PhotoItem>): DiagnosticsSummary = withContext(Dispatchers.IO) {
        val cleanups = dao.getAllMonthCleanups()
        val cleanedKeys = cleanups.filter { it.year > 0 && it.month > 0 }.map { it.year to it.month }.toSet()
        val totalDeleted = cleanups.sumOf { it.deletedCount }
        val totalFreed = cleanups.sumOf { it.freedBytes }
        SimilarityEngine.computeDiagnostics(allPhotos, cleanedKeys, totalDeleted, totalFreed)
    }

    fun buildSpecialDeckImmediate(
        allPhotos: List<PhotoItem>,
        mode: SpecialCleanupMode,
        limit: Int = 20
    ): List<CleanupDeckItem> {
        return SimilarityEngine.buildSpecialDeck(allPhotos, mode, limit)
    }

    suspend fun buildAnnualReport(year: Int, allPhotos: List<PhotoItem>): AnnualReportData = withContext(Dispatchers.IO) {
        val yearPhotos = allPhotos.filter { it.year == year }
        val cleanups = dao.getAllMonthCleanups().filter { it.year == year }.associateBy { it.month }
        val months = (1..12).map { m ->
            val c = cleanups[m]
            AnnualMonthStatus(
                month = m,
                cleaned = c != null,
                photoCount = yearPhotos.count { it.month == m },
                deletedCount = c?.deletedCount ?: 0,
                freedBytes = c?.freedBytes ?: 0L
            )
        }
        val highlights = yearPhotos
            .filter { it.mediaType == MediaType.IMAGE }
            .sortedWith(
                compareByDescending<PhotoItem> { it.isFavorite }
                    .thenBy { it.isScreenshot }
                    .thenByDescending { it.sharpness }
            )
            .take(6)

        AnnualReportData(
            year = year,
            deletedCount = cleanups.values.sumOf { it.deletedCount },
            freedBytes = cleanups.values.sumOf { it.freedBytes },
            keptCount = yearPhotos.size,
            cleanedMonthsCount = cleanups.size,
            months = months,
            highlightPhotos = highlights
        )
    }

    suspend fun loadStats(allPhotos: List<PhotoItem>): CleanupStats = withContext(Dispatchers.IO) {
        val cleanups = dao.getAllMonthCleanups()
        CleanupStats(
            totalFreedBytes = cleanups.sumOf { it.freedBytes },
            totalDeletedCount = cleanups.sumOf { it.deletedCount },
            cleanedMonthsCount = cleanups.size,
            totalPhotosCount = allPhotos.size
        )
    }

    suspend fun resetDemoLibrary() = withContext(Dispatchers.IO) {
        dao.clearDemoTrashed()
        dao.clearAllMonthCleanups()
    }

    private fun MonthCleanupEntity.toDomain(): MonthCleanupRecord {
        val cleared = clearedDaysCsv.split(",").mapNotNull { it.trim().toIntOrNull() }.toSet()
        return MonthCleanupRecord(
            year = year,
            month = month,
            deletedCount = deletedCount,
            freedBytes = freedBytes,
            clearedDays = cleared,
            completedAtMillis = completedAtMillis
        )
    }
}
