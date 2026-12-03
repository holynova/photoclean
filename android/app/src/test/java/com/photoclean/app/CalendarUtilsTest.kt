package com.photoclean.app

import com.photoclean.app.util.CalendarUtils
import com.photoclean.app.util.OfflineCityGeocoder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CalendarUtilsTest {

    @Test
    fun november2025_startsOnSaturdayWithFiveLeadingNulls() {
        // Nov 1, 2025 is Saturday -> Monday-first grid has 5 leading nulls (Mon..Fri)
        val cells = CalendarUtils.getMonthCalendarCells(2025, 11)
        assertEquals(35, cells.size)
        for (i in 0 until 5) assertNull(cells[i])
        assertEquals(1, cells[5])
        assertEquals(2, cells[6])
        assertEquals(30, cells[34])
    }

    @Test
    fun leapYearFebruary2024_has29Days() {
        val cells = CalendarUtils.getMonthCalendarCells(2024, 2)
        val nonNullDays = cells.filterNotNull()
        assertEquals(29, nonNullDays.size)
        assertEquals(29, nonNullDays.last())
    }

    @Test
    fun formatBytes_scalesCleanlyAcrossUnits() {
        assertEquals("0 MB", CalendarUtils.formatBytes(0L))
        assertEquals("4.2 MB", CalendarUtils.formatBytes((4.2 * 1024 * 1024).toLong()))
        assertEquals("1.20 GB", CalendarUtils.formatBytes((1.20 * 1024 * 1024 * 1024).toLong()))
    }

    @Test
    fun equivalentPhotosCount_estimates3MbPerPhoto() {
        val onePointTwoGb = (1.2 * 1024 * 1024 * 1024).toLong()
        assertEquals(409, CalendarUtils.equivalentPhotosCount(onePointTwoGb))
    }

    @Test
    fun allTwelveMonths_haveThemesAndChineseNames() {
        for (m in 1..12) {
            val theme = CalendarUtils.themeForMonth(m)
            val name = CalendarUtils.monthNameZh(m)
            assertEquals(true, name.endsWith("月"))
            assertEquals(true, theme.accentArgb != 0)
        }
    }

    @Test
    fun offlineCityGeocoder_resolvesChineseAndGlobalCitiesAccurately() {
        assertEquals("上海", OfflineCityGeocoder.lookupCity(31.2304, 121.4737))
        assertEquals("北京", OfflineCityGeocoder.lookupCity(39.91, 116.40))
        assertEquals("杭州", OfflineCityGeocoder.lookupCity(30.25, 120.16))
        assertEquals("京都", OfflineCityGeocoder.lookupCity(35.01, 135.77))
        assertNull(OfflineCityGeocoder.lookupCity(0.0, 0.0))
        assertNull(OfflineCityGeocoder.lookupCity(-45.0, -120.0))
    }
}
