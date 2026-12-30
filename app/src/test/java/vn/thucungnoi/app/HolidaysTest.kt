package vn.thucungnoi.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class HolidaysTest {
    private fun d(s: String) = LocalDate.parse(s)

    @Test fun findsTetByTheVietnameseCalendar() {
        // Năm 2007 và 2030 Việt Nam ăn Tết trước Trung Quốc một ngày; 1985 trước một tháng.
        for (day in listOf("1985-01-21", "2007-02-17", "2023-01-22", "2024-02-10", "2025-01-29", "2026-02-17", "2027-02-06", "2028-01-26", "2029-02-13", "2030-02-02", "2033-01-31"))
            assertEquals(d(day), Lunar.toSolar(1, 1, d(day).year))
    }

    @Test fun findsOtherLunarDaysAroundLeapMonths() {
        assertEquals(d("2023-09-29"), Lunar.toSolar(15, 8, 2023)); assertEquals(d("2025-10-06"), Lunar.toSolar(15, 8, 2025)); assertEquals(d("2026-09-25"), Lunar.toSolar(15, 8, 2026))
        assertEquals(d("2023-04-29"), Lunar.toSolar(10, 3, 2023)); assertEquals(d("2025-04-07"), Lunar.toSolar(10, 3, 2025)); assertEquals(d("2026-04-26"), Lunar.toSolar(10, 3, 2026))
    }

    @Test fun picksTheSeason() {
        fun at(s: String) = Holidays.season(d(s))?.holiday
        assertEquals(Holiday.CHRISTMAS, at("2026-12-24")); assertEquals(Holiday.NEW_YEAR, at("2026-12-30")); assertEquals(Holiday.NEW_YEAR, at("2027-01-02"))
        assertNull(at("2027-01-15")); assertEquals(Holiday.TET, at("2027-01-30")); assertEquals(Holiday.TET, at("2027-02-10"))
        assertEquals(Holiday.VALENTINE, at("2027-02-14")); assertEquals(Holiday.HALLOWEEN, at("2027-10-31")); assertNull(at("2027-07-10"))
    }

    @Test fun countsDownAcrossTheNewYear() {
        val c = Holidays.next(d("2026-12-30"), 2)
        assertEquals(listOf(Coming(Holiday.NEW_YEAR, 2), Coming(Holiday.TET, 38)), c)
        for (i in 0..800) assertTrue(Holidays.next(d("2026-01-01").plusDays(i.toLong())).single().days in 0..95)
    }
}
