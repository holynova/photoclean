package com.photoclean.app.data.repository

import com.photoclean.app.data.model.MediaType
import com.photoclean.app.data.model.PhotoItem
import java.time.LocalDate
import java.time.ZoneId

/**
 * Provides a realistic 3-year demo photo library backed by bundled real photos in assets/demo_photos/,
 * matching Prototype A (2024 Kyoto, 2025 Portrait + full November calendar + 3-shot Cat burst, 2026 Sunset)
 * plus multi-year On This Day memories for both today's date and Nov 25.
 */
object DemoAlbumProvider {

    private val zone = ZoneId.systemDefault()

    private fun epoch(year: Int, month: Int, day: Int, hour: Int = 14, minute: Int = 10, sec: Int = 0): Long {
        val ld = LocalDate.of(year, month, day)
        return ld.atTime(hour, minute, sec).atZone(zone).toInstant().toEpochMilli()
    }

    private fun assetUri(file: String): String = "file:///android_asset/demo_photos/$file"

    fun createDemoPhotos(): List<PhotoItem> {
        val list = mutableListOf<PhotoItem>()
        var nextId = -1001L

        fun add(
            file: String,
            year: Int,
            month: Int,
            day: Int,
            sizeMb: Double,
            hour: Int = 14,
            min: Int = 10,
            sec: Int = 0,
            dHash: Long = 0L,
            sharpness: Float = 320f,
            favorite: Boolean = false,
            screenshot: Boolean = false,
            mediaType: MediaType = MediaType.IMAGE,
            durationMs: Long = 0L,
            customName: String? = null,
            city: String? = null
        ) {
            val id = nextId--
            val resolvedCity = city ?: when {
                file.contains("kyoto") -> "京都"
                file.contains("coast") -> "青岛"
                file.contains("mountain") -> "大理"
                file.contains("sunset") -> "三亚"
                file.contains("autumn") -> "杭州"
                file.contains("citynight") -> "上海"
                file.contains("coffee") || file.contains("brunch") -> "上海"
                file.contains("cat") || file.contains("dog") -> "上海"
                file.contains("flowers") -> "苏州"
                else -> "上海"
            }
            list.add(
                PhotoItem(
                    id = id,
                    contentUri = assetUri(file),
                    displayName = customName ?: file,
                    takenAtMillis = epoch(year, month, day, hour, min, sec),
                    year = year,
                    month = month,
                    day = day,
                    sizeBytes = (sizeMb * 1024 * 1024).toLong(),
                    width = 3024,
                    height = 4032,
                    isFavorite = favorite,
                    isScreenshot = screenshot,
                    mediaType = mediaType,
                    durationMs = durationMs,
                    dHash = if (dHash != 0L) dHash else (id * 2654435761L),
                    sharpness = sharpness,
                    cityName = resolvedCity,
                    isDemo = true
                )
            )
        }

        // === 2024 Yearbook (Cover: 03-kyoto.jpg, Cyan Spine) ===
        add("03-kyoto.jpg", 2024, 11, 25, 4.6, 16, 20, favorite = true, sharpness = 510f)
        add("06-mountain.jpg", 2024, 10, 12, 5.1, 10, 15, sharpness = 460f)
        add("02-autumn.jpg", 2024, 10, 18, 4.8, 15, 40, sharpness = 430f)
        add("11-coast.jpg", 2024, 8, 9, 4.4, 17, 30, sharpness = 410f)
        add("08-citynight.jpg", 2024, 12, 3, 5.4, 21, 5, sharpness = 390f)

        // === 2025 Yearbook (Cover: 12-portrait.jpg, Yellow Spine) ===
        // Full November 2025 matching Prototype A calendar spread & Arc Cleanup
        add("05-cat.jpg", 2025, 11, 1, 4.1, 11, 0, sharpness = 490f)
        add("12-portrait.jpg", 2025, 11, 2, 4.8, 15, 20, favorite = true, sharpness = 560f)
        add("04-coffee.jpg", 2025, 11, 3, 3.6, 9, 30, sharpness = 410f)
        add("09-brunch.jpg", 2025, 11, 4, 4.2, 12, 15, sharpness = 420f)
        add("02-autumn.jpg", 2025, 11, 5, 5.3, 16, 0, sharpness = 450f)
        add("10-flowers.jpg", 2025, 11, 6, 3.8, 14, 10, sharpness = 430f)
        add("07-dog.jpg", 2025, 11, 7, 4.5, 10, 45, sharpness = 480f)
        add("01-sunset.jpg", 2025, 11, 8, 7.8, 17, 50, sharpness = 500f)

        // Nov 9: 3-shot Similar Cat Burst (matching Prototype A Screen 03 & 04!)
        val catBaseHash = 0x55AA33CC11EE2244L
        add("05-cat.jpg", 2025, 11, 9, 4.2, 14, 20, 0, dHash = catBaseHash, sharpness = 640f, favorite = false)
        add("05-cat-blur1.jpg", 2025, 11, 9, 3.9, 14, 20, 2, dHash = catBaseHash xor 0x3L, sharpness = 145f)
        add("05-cat-blur2.jpg", 2025, 11, 9, 3.7, 14, 20, 4, dHash = catBaseHash xor 0x7L, sharpness = 92f)

        add("09-brunch.jpg", 2025, 11, 10, 8.5, 11, 30, sharpness = 440f)
        add("08-citynight.jpg", 2025, 11, 11, 6.2, 20, 15, sharpness = 410f)
        add("11-coast.jpg", 2025, 11, 12, 5.1, 16, 40, sharpness = 470f)
        add("04-coffee.jpg", 2025, 11, 14, 3.5, 10, 0, sharpness = 390f)
        add("05-cat.jpg", 2025, 11, 15, 4.0, 13, 20, sharpness = 460f)
        add("09-brunch.jpg", 2025, 11, 16, 4.3, 12, 5, sharpness = 405f)
        add("02-autumn.jpg", 2025, 11, 18, 5.6, 15, 30, sharpness = 480f)
        add("12-portrait.jpg", 2025, 11, 19, 4.9, 16, 15, sharpness = 530f)
        add("01-sunset.jpg", 2025, 11, 20, 5.2, 17, 45, sharpness = 490f)
        add("10-flowers.jpg", 2025, 11, 21, 3.7, 11, 10, sharpness = 420f)
        add("07-dog.jpg", 2025, 11, 22, 4.6, 9, 50, sharpness = 475f)
        add("03-kyoto.jpg", 2025, 11, 23, 5.8, 14, 35, sharpness = 515f)
        add("06-mountain.jpg", 2025, 11, 24, 6.1, 8, 40, sharpness = 505f)
        add("02-autumn.jpg", 2025, 11, 25, 5.4, 15, 10, sharpness = 520f)

        // Additional 2025 months so flipping 3D calendar pages feels alive
        add("10-flowers.jpg", 2025, 10, 4, 3.9, 11, 20, sharpness = 430f)
        add("06-mountain.jpg", 2025, 10, 15, 5.5, 14, 0, sharpness = 490f)
        add("08-citynight.jpg", 2025, 12, 8, 6.0, 21, 30, sharpness = 440f)
        add("04-coffee.jpg", 2025, 12, 20, 3.8, 10, 10, sharpness = 410f)

        // === 2026 Yearbook (Cover: 01-sunset.jpg, Red Spine) ===
        add("01-sunset.jpg", 2026, 2, 14, 5.9, 18, 0, favorite = true, sharpness = 540f)
        add("11-coast.jpg", 2026, 3, 21, 5.2, 16, 15, sharpness = 490f)
        add("07-dog.jpg", 2026, 5, 2, 4.4, 10, 30, sharpness = 470f)
        add("04-coffee.jpg", 2026, 5, 2, 3.9, 10, 30, 3, dHash = 0x1122334455667788L, sharpness = 210f)
        add("04-coffee.jpg", 2026, 5, 2, 4.1, 10, 30, 5, dHash = 0x1122334455667789L, sharpness = 430f)

        // Ensure "On This Day" (today's month/day) also has rich cross-year memories
        val today = LocalDate.now()
        val m = today.monthValue
        val d = today.dayOfMonth.coerceAtMost(28)
        if (!(m == 11 && d == 25)) {
            add("06-mountain.jpg", 2023, m, d, 5.0, 11, 0, sharpness = 470f)
            add("03-kyoto.jpg", 2024, m, d, 4.7, 15, 30, sharpness = 510f)
            add("02-autumn.jpg", 2025, m, d, 5.2, 16, 45, sharpness = 525f)
            add("11-coast.jpg", 2026, m, d, 4.9, 17, 10, sharpness = 495f)
        } else {
            add("06-mountain.jpg", 2023, 11, 25, 5.0, 11, 0, sharpness = 470f)
            add("11-coast.jpg", 2026, 11, 25, 4.9, 17, 10, sharpness = 495f)
        }

        // Demo Big Videos & Screenshots so Space Diagnostics works immediately out of the box
        add("08-citynight.jpg", 2025, 11, 9, 248.0, 20, 30, mediaType = MediaType.VIDEO, durationMs = 84_000L, customName = "VID_2025_city_night_4K.mp4")
        add("11-coast.jpg", 2025, 11, 12, 164.0, 17, 25, mediaType = MediaType.VIDEO, durationMs = 52_000L, customName = "VID_2025_coast_sunset.mov")
        add("05-cat.jpg", 2025, 11, 15, 86.5, 13, 45, mediaType = MediaType.VIDEO, durationMs = 28_000L, customName = "VID_2025_cat_playing.mp4")
        add("04-coffee.jpg", 2025, 11, 14, 2.4, 10, 12, screenshot = true, customName = "Screenshot_coffee_receipt.png")
        add("09-brunch.jpg", 2025, 11, 16, 3.1, 12, 42, screenshot = true, customName = "Screenshot_map_route.png")
        add("10-flowers.jpg", 2025, 11, 21, 1.9, 11, 40, screenshot = true, customName = "Screenshot_order_code.png")

        return list
    }
}
