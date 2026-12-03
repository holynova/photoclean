package com.photoclean.app.engine

import android.graphics.Bitmap
import android.graphics.Color
import com.photoclean.app.data.model.CleanupDeckItem
import com.photoclean.app.data.model.CleanupSortMode
import com.photoclean.app.data.model.DiagnosticsSummary
import com.photoclean.app.data.model.MediaType
import com.photoclean.app.data.model.PhotoItem
import com.photoclean.app.data.model.SpecialCleanupMode
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.random.Random

/**
 * 100% on-device perceptual hashing (64-bit dHash), Laplacian sharpness estimation,
 * and burst/similar clustering with automatic best-shot ranking.
 */
object SimilarityEngine {

    private const val BURST_TIME_WINDOW_MS = 180_000L // 3 minutes
    private const val DHASH_HAMMING_THRESHOLD = 12

    /**
     * Pure pixel-array 64-bit horizontal gradient difference hash (9x8 grayscale grid).
     */
    fun computeDHashFromGray9x8(gray9x8: FloatArray): Long {
        require(gray9x8.size == 72) { "Expected 9x8 = 72 grayscale values" }
        var hash = 0L
        var bitIndex = 0
        for (y in 0 until 8) {
            val rowOffset = y * 9
            for (x in 0 until 8) {
                if (gray9x8[rowOffset + x] > gray9x8[rowOffset + x + 1]) {
                    hash = hash or (1L shl bitIndex)
                }
                bitIndex++
            }
        }
        return hash
    }

    /**
     * Pure pixel-array Laplacian variance sharpness metric on a grayscale grid.
     * Higher value = crisper focus & edges.
     */
    fun computeLaplacianVariance(gray: FloatArray, width: Int, height: Int): Float {
        if (width < 3 || height < 3 || gray.size < width * height) return 0f
        var sum = 0.0
        var sumSq = 0.0
        var count = 0
        for (y in 1 until height - 1) {
            val row = y * width
            for (x in 1 until width - 1) {
                val lap = (
                    -4.0 * gray[row + x] +
                        gray[row + x - 1] +
                        gray[row + x + 1] +
                        gray[row - width + x] +
                        gray[row + width + x]
                    )
                sum += lap
                sumSq += lap * lap
                count++
            }
        }
        if (count == 0) return 0f
        val mean = sum / count
        return ((sumSq / count) - (mean * mean)).coerceAtLeast(0.0).toFloat()
    }

    fun hammingDistance(a: Long, b: Long): Int = java.lang.Long.bitCount(a xor b)

    /**
     * Computes both 64-bit dHash and Laplacian sharpness directly from an Android Bitmap
     * using single-call batch getPixels() (15x-30x faster than per-pixel JNI getPixel loops).
     */
    fun analyzeBitmap(bitmap: Bitmap): Pair<Long, Float> {
        val smallHashBmp = Bitmap.createScaledBitmap(bitmap, 9, 8, true)
        val hashPixels = IntArray(72)
        smallHashBmp.getPixels(hashPixels, 0, 9, 0, 0, 9, 8)
        if (smallHashBmp !== bitmap) smallHashBmp.recycle()

        val gray9x8 = FloatArray(72) { i -> luminance(hashPixels[i]) }
        val dHash = computeDHashFromGray9x8(gray9x8)

        val sharpW = 48
        val sharpH = 48
        val sharpBmp = Bitmap.createScaledBitmap(bitmap, sharpW, sharpH, true)
        val sharpPixels = IntArray(sharpW * sharpH)
        sharpBmp.getPixels(sharpPixels, 0, sharpW, 0, 0, sharpW, sharpH)
        if (sharpBmp !== bitmap) sharpBmp.recycle()

        val graySharp = FloatArray(sharpW * sharpH) { i -> luminance(sharpPixels[i]) }
        val sharpness = computeLaplacianVariance(graySharp, sharpW, sharpH)

        return dHash to sharpness
    }

    private fun luminance(pixel: Int): Float {
        val r = (pixel shr 16) and 0xFF
        val g = (pixel shr 8) and 0xFF
        val b = pixel and 0xFF
        return 0.299f * r + 0.587f * g + 0.114f * b
    }

    /**
     * Picks the best frame inside a burst/similar group:
     * 1) User favorite first
     * 2) Highest Laplacian sharpness
     * 3) Highest resolution / file size tie-breaker
     */
    fun pickBestPhoto(photos: List<PhotoItem>): PhotoItem {
        return photos.maxWith(
            compareBy<PhotoItem> { it.isFavorite }
                .thenBy { it.sharpness }
                .thenBy { it.width.toLong() * it.height.toLong() }
                .thenBy { it.sizeBytes }
        )
    }

    /**
     * Builds the Arc Cleanup deck for a month, clustering temporally & visually similar
     * bursts into stacked cards with the best frame on top.
     */
    fun buildCleanupDeck(
        photos: List<PhotoItem>,
        sortMode: CleanupSortMode
    ): List<CleanupDeckItem> {
        if (photos.isEmpty()) return emptyList()

        val sortedByTime = photos.sortedBy { it.takenAtMillis }
        val clusters = mutableListOf<MutableList<PhotoItem>>()

        for (photo in sortedByTime) {
            val existing = clusters.lastOrNull()
            if (existing != null && shouldClusterTogether(existing.last(), photo)) {
                existing.add(photo)
            } else {
                clusters.add(mutableListOf(photo))
            }
        }

        val deck = clusters.map { group ->
            val best = pickBestPhoto(group)
            val isStack = group.size > 1
            val orderedGroup = listOf(best) + group.filter { it.id != best.id }
                .sortedByDescending { it.sharpness }

            // Higher score = better candidate for quick cleanup in "智能推荐" mode
            val screenshotBoost = if (best.isScreenshot) 50f else 0f
            val burstBoost = if (isStack) 30f + group.size * 8f else 0f
            val blurPenalty = if (best.sharpness in 0.1f..80f) 25f else 0f
            val sizeBoost = (group.sumOf { it.sizeBytes } / (1024f * 1024f)).coerceAtMost(20f)

            CleanupDeckItem(
                key = "deck_${best.id}_${group.size}",
                day = best.day,
                takenAtMillis = best.takenAtMillis,
                bestPhoto = best,
                photos = orderedGroup,
                isStack = isStack,
                suggestScore = screenshotBoost + burstBoost + blurPenalty + sizeBoost
            )
        }

        return when (sortMode) {
            CleanupSortMode.DATE -> deck.sortedBy { it.takenAtMillis }
            CleanupSortMode.SIZE -> deck.sortedByDescending { item ->
                item.photos.sumOf { it.sizeBytes }
            }
            CleanupSortMode.SUGGESTED -> deck.sortedByDescending { it.suggestScore }
        }
    }

    private fun shouldClusterTogether(prev: PhotoItem, curr: PhotoItem): Boolean {
        if (prev.mediaType == MediaType.VIDEO || curr.mediaType == MediaType.VIDEO) return false
        if (prev.day != curr.day || prev.year != curr.year || prev.month != curr.month) return false
        val dt = abs(curr.takenAtMillis - prev.takenAtMillis)
        if (dt > BURST_TIME_WINDOW_MS) return false
        // If both hashes computed, verify visual similarity
        if (prev.dHash != 0L && curr.dHash != 0L) {
            return hammingDistance(prev.dHash, curr.dHash) <= DHASH_HAMMING_THRESHOLD
        }
        // Fallback: ultra-rapid burst (< 8 seconds apart)
        return dt <= 8_000L
    }

    /**
     * Computes P0 Storage Diagnostics (Large Videos / Similar Bursts / Screenshots)
     * plus Global Cleanup Progress Ring percentage.
     */
    fun computeDiagnostics(
        allPhotos: List<PhotoItem>,
        cleanedMonthKeys: Set<Pair<Int, Int>>,
        totalDeletedCount: Int,
        totalFreedBytes: Long
    ): DiagnosticsSummary {
        val videos = allPhotos.filter { it.mediaType == MediaType.VIDEO }.sortedByDescending { it.sizeBytes }
        val videoBytes = videos.sumOf { it.sizeBytes }

        val screenshots = allPhotos.filter { it.mediaType == MediaType.IMAGE && it.isScreenshot }
            .sortedByDescending { it.sizeBytes }
        val screenshotBytes = screenshots.sumOf { it.sizeBytes }

        val similarDeck = buildCleanupDeck(
            allPhotos.filter { it.mediaType == MediaType.IMAGE },
            CleanupSortMode.DATE
        ).filter { it.isStack }

        val similarRedundantCount = similarDeck.sumOf { (it.photos.size - 1).coerceAtLeast(0) }
        val similarBytes = similarDeck.sumOf { item ->
            item.photos.filter { it.id != item.bestPhoto.id }.sumOf { it.sizeBytes }
        }

        val activeMonthKeys = allPhotos.map { it.year to it.month }.toSet()
        val universeMonths = (activeMonthKeys + cleanedMonthKeys).size
        val monthRatio = if (universeMonths > 0) cleanedMonthKeys.size.toFloat() / universeMonths else 0f
        val itemRatio = if (allPhotos.size + totalDeletedCount > 0) {
            totalDeletedCount.toFloat() / (allPhotos.size + totalDeletedCount)
        } else 0f
        val progressPercent = (maxOf(monthRatio, itemRatio) * 100f).roundToInt().coerceIn(0, 100)

        return DiagnosticsSummary(
            totalReclaimableBytes = videoBytes + similarBytes + screenshotBytes,
            totalReclaimableCount = videos.size + similarRedundantCount + screenshots.size,
            videoCount = videos.size,
            videoBytes = videoBytes,
            largestVideoBytes = videos.firstOrNull()?.sizeBytes ?: 0L,
            videoPreview = videos.firstOrNull(),
            similarStackCount = similarDeck.size,
            similarRedundantCount = similarRedundantCount,
            similarReclaimableBytes = similarBytes,
            similarPreview = similarDeck.firstOrNull()?.bestPhoto,
            screenshotCount = screenshots.size,
            screenshotBytes = screenshotBytes,
            screenshotPreview = screenshots.firstOrNull(),
            progressPercent = progressPercent,
            cleanedMonthsCount = cleanedMonthKeys.size,
            totalActiveMonthsCount = universeMonths,
            totalFreedBytes = totalFreedBytes,
            totalDeletedCount = totalDeletedCount
        )
    }

    /**
     * Builds Special Cleanup Decks: Big Videos, Screenshots, Similar Bursts, or Random Blind-Box 20.
     */
    fun buildSpecialDeck(
        allPhotos: List<PhotoItem>,
        mode: SpecialCleanupMode,
        limit: Int = 20,
        random: Random = Random.Default
    ): List<CleanupDeckItem> {
        return when (mode) {
            SpecialCleanupMode.BIG_VIDEOS -> {
                allPhotos
                    .filter { it.mediaType == MediaType.VIDEO }
                    .sortedByDescending { it.sizeBytes }
                    .map { v ->
                        CleanupDeckItem(
                            key = "vid_${v.id}",
                            day = v.day,
                            takenAtMillis = v.takenAtMillis,
                            bestPhoto = v,
                            photos = listOf(v),
                            isStack = false,
                            suggestScore = v.sizeBytes.toFloat()
                        )
                    }
            }
            SpecialCleanupMode.SCREENSHOTS -> {
                allPhotos
                    .filter { it.isScreenshot && it.mediaType == MediaType.IMAGE }
                    .sortedByDescending { it.sizeBytes }
                    .map { s ->
                        CleanupDeckItem(
                            key = "scr_${s.id}",
                            day = s.day,
                            takenAtMillis = s.takenAtMillis,
                            bestPhoto = s,
                            photos = listOf(s),
                            isStack = false,
                            suggestScore = s.sizeBytes.toFloat()
                        )
                    }
            }
            SpecialCleanupMode.SIMILAR_BURSTS -> {
                buildCleanupDeck(
                    allPhotos.filter { it.mediaType == MediaType.IMAGE },
                    CleanupSortMode.SIZE
                ).filter { it.isStack }
            }
            SpecialCleanupMode.RANDOM_20 -> {
                allPhotos
                    .shuffled(random)
                    .take(limit)
                    .map { p ->
                        CleanupDeckItem(
                            key = "rnd_${p.id}",
                            day = p.day,
                            takenAtMillis = p.takenAtMillis,
                            bestPhoto = p,
                            photos = listOf(p),
                            isStack = false
                        )
                    }
            }
        }
    }
}
