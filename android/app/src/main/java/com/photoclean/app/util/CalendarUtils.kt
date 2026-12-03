package com.photoclean.app.util

import androidx.compose.ui.graphics.Color
import java.time.Instant
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

data class MonthVisualTheme(
    val accent: Color,
    val accentArgb: Int,
    val pillBg: Color,
    val pillBgArgb: Int,
    val backdropCenter: Color,
    val backdropEdge: Color = Color(0xFF09090B)
)

object CalendarUtils {

    val WEEK_LABELS_ZH = listOf("一", "二", "三", "四", "五", "六", "日")

    val MONTH_NAMES_ZH = mapOf(
        1 to "一月",
        2 to "二月",
        3 to "三月",
        4 to "四月",
        5 to "五月",
        6 to "六月",
        7 to "七月",
        8 to "八月",
        9 to "九月",
        10 to "十月",
        11 to "十一月",
        12 to "十二月"
    )

    val YEAR_BAND_COLORS = listOf(
        Color(0xFF2EB85C), // bright green
        Color(0xFFF5342A), // bright red (2026)
        Color(0xFFF7C600), // bright yellow (2025)
        Color(0xFF1AA3C4), // bright cyan (2024)
        Color(0xFF9B6BFF), // bright violet
        Color(0xFFFF8A00)  // bright orange
    )

    fun getYearBandColor(year: Int, customAccentHex: String? = null): Color {
        if (!customAccentHex.isNullOrBlank()) {
            runCatching { return Color(android.graphics.Color.parseColor(customAccentHex)) }
        }
        // Match Prototype A colors: 2024=Cyan, 2025=Yellow, 2026=Red
        return when (year) {
            2024 -> Color(0xFF1AA3C4)
            2025 -> Color(0xFFF7C600)
            2026 -> Color(0xFFF5342A)
            else -> YEAR_BAND_COLORS[kotlin.math.abs(year) % YEAR_BAND_COLORS.size]
        }
    }

    val MONTH_THEMES: Map<Int, MonthVisualTheme> = mapOf(
        1 to MonthVisualTheme(Color(0xFFB84A4A), 0xFFB84A4A.toInt(), Color(0xFFF6E7E7), 0xFFF6E7E7.toInt(), Color(0xFF341618)),
        2 to MonthVisualTheme(Color(0xFFC46888), 0xFFC46888.toInt(), Color(0xFFF6E9EE), 0xFFF6E9EE.toInt(), Color(0xFF331926)),
        3 to MonthVisualTheme(Color(0xFF5D8C6A), 0xFF5D8C6A.toInt(), Color(0xFFE8F2EB), 0xFFE8F2EB.toInt(), Color(0xFF152B1E)),
        4 to MonthVisualTheme(Color(0xFF4F89A8), 0xFF4F89A8.toInt(), Color(0xFFE6F0F6), 0xFFE6F0F6.toInt(), Color(0xFF132533)),
        5 to MonthVisualTheme(Color(0xFF5D92C4), 0xFF5D92C4.toInt(), Color(0xFFE7F0F9), 0xFFE7F0F9.toInt(), Color(0xFF15273B)),
        6 to MonthVisualTheme(Color(0xFF488A78), 0xFF488A78.toInt(), Color(0xFFE4F2EE), 0xFFE4F2EE.toInt(), Color(0xFF122B24)),
        7 to MonthVisualTheme(Color(0xFF8A5694), 0xFF8A5694.toInt(), Color(0xFFF1E8F3), 0xFFF1E8F3.toInt(), Color(0xFF2A1830)),
        8 to MonthVisualTheme(Color(0xFFD6704B), 0xFFD6704B.toInt(), Color(0xFFF8ECE6), 0xFFF8ECE6.toInt(), Color(0xFF381C14)),
        9 to MonthVisualTheme(Color(0xFFC28A48), 0xFFC28A48.toInt(), Color(0xFFF6EFE4), 0xFFF6EFE4.toInt(), Color(0xFF302212)),
        10 to MonthVisualTheme(Color(0xFFC45B43), 0xFFC45B43.toInt(), Color(0xFFF6E8E4), 0xFFF6E8E4.toInt(), Color(0xFF331713)),
        11 to MonthVisualTheme(Color(0xFF8B79A8), 0xFF8B79A8.toInt(), Color(0xFFEEECF4), 0xFFEEECF4.toInt(), Color(0xFF341E3E)),
        12 to MonthVisualTheme(Color(0xFF5B7A9E), 0xFF5B7A9E.toInt(), Color(0xFFE9EEF4), 0xFFE9EEF4.toInt(), Color(0xFF162131))
    )

    fun themeForMonth(month: Int): MonthVisualTheme {
        return MONTH_THEMES[month] ?: MONTH_THEMES.getValue(11)
    }

    fun monthNameZh(month: Int): String = MONTH_NAMES_ZH[month] ?: "${month}月"

    /**
     * Returns Monday-first calendar cells for a given year & month (null = padding cell).
     * Always padded to full 7-column rows (35 or 42 cells).
     */
    fun getMonthCalendarCells(year: Int, month: Int): List<Int?> {
        val ym = YearMonth.of(year, month.coerceIn(1, 12))
        val firstDayOfWeek = ym.atDay(1).dayOfWeek.value // 1=Mon .. 7=Sun
        val leadingNulls = firstDayOfWeek - 1
        val daysInMonth = ym.lengthOfMonth()

        val result = ArrayList<Int?>(42)
        repeat(leadingNulls) { result.add(null) }
        for (d in 1..daysInMonth) result.add(d)
        while (result.size % 7 != 0) result.add(null)
        return result
    }

    fun formatBytes(bytes: Long): String {
        if (bytes <= 0L) return "0 MB"
        val kb = 1024.0
        val mb = kb * 1024.0
        val gb = mb * 1024.0
        return when {
            bytes >= gb -> String.format(Locale.US, "%.2f GB", bytes / gb)
            bytes >= mb -> String.format(Locale.US, "%.1f MB", bytes / mb)
            bytes >= kb -> String.format(Locale.US, "%.0f KB", bytes / kb)
            else -> "$bytes B"
        }
    }

    fun equivalentPhotosCount(freedBytes: Long): Int {
        if (freedBytes <= 0L) return 0
        // Average smartphone photo ~3 MB
        return (freedBytes / (3L * 1024L * 1024L)).toInt().coerceAtLeast(1)
    }

    fun formatDurationMs(durationMs: Long): String {
        if (durationMs <= 0L) return "VIDEO"
        val totalSec = (durationMs / 1000L).coerceAtLeast(1L)
        val m = totalSec / 60L
        val s = totalSec % 60L
        return String.format(Locale.US, "%02d:%02d", m, s)
    }

    private val DATE_FMT: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd", Locale.US)
    private val TIME_FMT: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm", Locale.US)

    fun formatDateYmd(takenAtMillis: Long): String {
        val zdt = Instant.ofEpochMilli(takenAtMillis).atZone(ZoneId.systemDefault())
        return DATE_FMT.format(zdt)
    }

    fun formatTimeHm(takenAtMillis: Long): String {
        val zdt = Instant.ofEpochMilli(takenAtMillis).atZone(ZoneId.systemDefault())
        return TIME_FMT.format(zdt)
    }

    fun formatDateTimeCity(takenAtMillis: Long, cityName: String?): String {
        val base = "${formatDateYmd(takenAtMillis)} ${formatTimeHm(takenAtMillis)}"
        return if (!cityName.isNullOrBlank()) "$base · $cityName" else base
    }
}
