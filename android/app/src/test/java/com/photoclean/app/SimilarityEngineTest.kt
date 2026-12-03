package com.photoclean.app

import com.photoclean.app.data.model.CleanupSortMode
import com.photoclean.app.data.model.MediaType
import com.photoclean.app.data.model.PhotoItem
import com.photoclean.app.data.model.SpecialCleanupMode
import com.photoclean.app.engine.SimilarityEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class SimilarityEngineTest {

    private fun fakePhoto(
        id: Long,
        day: Int = 9,
        takenAt: Long = 1_700_000_000_000L,
        sizeBytes: Long = 4_000_000L,
        dHash: Long = 0L,
        sharpness: Float = 300f,
        isFavorite: Boolean = false,
        isScreenshot: Boolean = false
    ): PhotoItem = PhotoItem(
        id = id,
        contentUri = "file:///android_asset/demo_photos/05-cat.jpg",
        displayName = "IMG_$id.jpg",
        takenAtMillis = takenAt,
        year = 2025,
        month = 11,
        day = day,
        sizeBytes = sizeBytes,
        width = 3024,
        height = 4032,
        isFavorite = isFavorite,
        isScreenshot = isScreenshot,
        dHash = dHash,
        sharpness = sharpness,
        isDemo = true
    )

    @Test
    fun dHash_isIdenticalForIdenticalGradientsAndDetectsChanges() {
        val leftBright = FloatArray(72) { idx ->
            val col = idx % 9
            (9 - col) * 20f
        }
        val rightBright = FloatArray(72) { idx ->
            val col = idx % 9
            col * 20f
        }
        val hashA = SimilarityEngine.computeDHashFromGray9x8(leftBright)
        val hashB = SimilarityEngine.computeDHashFromGray9x8(rightBright)
        assertEquals(64, SimilarityEngine.hammingDistance(hashA, hashB))
        assertEquals(0, SimilarityEngine.hammingDistance(hashA, hashA))
    }

    @Test
    fun laplacianVariance_scoresSharpCheckerboardHigherThanFlatBlur() {
        val w = 16
        val h = 16
        val flat = FloatArray(w * h) { 128f }
        val sharp = FloatArray(w * h) { idx ->
            val x = idx % w
            val y = idx / w
            if ((x + y) % 2 == 0) 255f else 0f
        }
        val flatScore = SimilarityEngine.computeLaplacianVariance(flat, w, h)
        val sharpScore = SimilarityEngine.computeLaplacianVariance(sharp, w, h)
        assertEquals(0f, flatScore, 0.001f)
        assertTrue("Expected sharp score > 10000, got $sharpScore", sharpScore > 10_000f)
    }

    @Test
    fun buildCleanupDeck_clustersBurstAndPicksSharpestBestPhoto() {
        val baseTime = 1_762_669_200_000L
        val baseHash = 0x55AA33CC11EE2244L
        val photos = listOf(
            fakePhoto(1, takenAt = baseTime, dHash = baseHash xor 0x3L, sharpness = 120f),
            fakePhoto(2, takenAt = baseTime + 2_000L, dHash = baseHash, sharpness = 680f),
            fakePhoto(3, takenAt = baseTime + 4_000L, dHash = baseHash xor 0x7L, sharpness = 90f),
            fakePhoto(4, day = 10, takenAt = baseTime + 86_400_000L, dHash = 0x00FF00FF00FF00FFL, sharpness = 400f)
        )

        val deck = SimilarityEngine.buildCleanupDeck(photos, CleanupSortMode.DATE)
        assertEquals(2, deck.size)
        assertTrue(deck[0].isStack)
        assertEquals(3, deck[0].photos.size)
        assertEquals(2L, deck[0].bestPhoto.id)
        assertFalse(deck[1].isStack)
        assertEquals(4L, deck[1].bestPhoto.id)
    }

    @Test
    fun pickBestPhoto_prioritizesUserFavoriteOverSharpness() {
        val sharpNormal = fakePhoto(1, sharpness = 950f, isFavorite = false)
        val favored = fakePhoto(2, sharpness = 300f, isFavorite = true)
        assertEquals(2L, SimilarityEngine.pickBestPhoto(listOf(sharpNormal, favored)).id)
    }

    @Test
    fun sortModeSuggested_boostsScreenshotsAndBurstsFirst() {
        val baseTime = 1_762_669_200_000L
        val normal = fakePhoto(1, day = 1, takenAt = baseTime, dHash = 1L, sharpness = 500f)
        val screenshot = fakePhoto(2, day = 2, takenAt = baseTime + 100_000L, dHash = 0xFFFFL, isScreenshot = true)
        val deck = SimilarityEngine.buildCleanupDeck(listOf(normal, screenshot), CleanupSortMode.SUGGESTED)
        assertEquals(2L, deck.first().bestPhoto.id)
    }

    @Test
    fun computeDiagnostics_andSpecialDecks_quantifyVideosScreenshotsBurstsAndRandom20() {
        val baseTime = 1_762_669_200_000L
        val h = 0x55AA33CC11EE2244L
        val vidBig = fakePhoto(10, day = 1, takenAt = baseTime, sizeBytes = 200_000_000L).copy(mediaType = MediaType.VIDEO, durationMs = 60_000L)
        val vidSmall = fakePhoto(11, day = 2, takenAt = baseTime + 1000L, sizeBytes = 50_000_000L).copy(mediaType = MediaType.VIDEO, durationMs = 15_000L)
        val burstBest = fakePhoto(12, day = 3, takenAt = baseTime + 2000L, sizeBytes = 4_000_000L, dHash = h, sharpness = 600f)
        val burstBlur = fakePhoto(13, day = 3, takenAt = baseTime + 4000L, sizeBytes = 3_500_000L, dHash = h xor 1L, sharpness = 80f)
        val shot = fakePhoto(14, day = 4, takenAt = baseTime + 5000L, sizeBytes = 2_500_000L, isScreenshot = true)
        val all = listOf(vidBig, vidSmall, burstBest, burstBlur, shot)

        val diag = SimilarityEngine.computeDiagnostics(
            allPhotos = all,
            cleanedMonthKeys = setOf(2025 to 11),
            totalDeletedCount = 5,
            totalFreedBytes = 30_000_000L
        )
        assertEquals(2, diag.videoCount)
        assertEquals(250_000_000L, diag.videoBytes)
        assertEquals(1, diag.similarStackCount)
        assertEquals(1, diag.similarRedundantCount)
        assertEquals(3_500_000L, diag.similarReclaimableBytes)
        assertEquals(1, diag.screenshotCount)
        assertEquals(256_000_000L, diag.totalReclaimableBytes)
        assertEquals(100, diag.progressPercent)

        val videoDeck = SimilarityEngine.buildSpecialDeck(all, SpecialCleanupMode.BIG_VIDEOS)
        assertEquals(listOf(10L, 11L), videoDeck.map { it.bestPhoto.id })

        val shotDeck = SimilarityEngine.buildSpecialDeck(all, SpecialCleanupMode.SCREENSHOTS)
        assertEquals(listOf(14L), shotDeck.map { it.bestPhoto.id })

        val randomDeck = SimilarityEngine.buildSpecialDeck(all, SpecialCleanupMode.RANDOM_20, limit = 3, random = Random(42))
        assertEquals(3, randomDeck.size)
    }
}
