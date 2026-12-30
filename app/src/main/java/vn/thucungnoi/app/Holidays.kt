package vn.thucungnoi.app

import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.PI
import kotlin.math.floor
import kotlin.math.sin

/** Cảnh hiện trên màn hình trong mùa lễ. */
enum class Show { SNOW, FIREWORKS, BLOSSOM, HEARTS, FLOWERS, LOTUS, STARS, BALLOONS, LANTERNS, HALLOWEEN, LUCK }

/** Đồ đội đầu của cả đàn trong mùa lễ. */
enum class Hat { NONE, SANTA, PARTY, TURBAN, WITCH, LEAF, FLOWER }

/** Cảnh hiện từ [before] ngày trước tới [after] ngày sau ngày lễ. */
enum class Holiday(
    val label: String, val show: Show, val hat: Hat, val before: Int, val after: Int, val wish: String, val on: (Int) -> LocalDate,
) {
    NEW_YEAR("Tết Dương lịch", Show.FIREWORKS, Hat.PARTY, 4, 1, "Chúc mừng năm mới", { LocalDate.of(it, 1, 1) }),
    TET("Tết Nguyên Đán", Show.BLOSSOM, Hat.TURBAN, 14, 6, "Chúc mừng năm mới, an khang thịnh vượng", { Lunar.toSolar(1, 1, it) }),
    VALENTINE("Lễ Tình nhân", Show.HEARTS, Hat.NONE, 3, 0, "Chúc bạn một ngày thật ngọt ngào", { LocalDate.of(it, 2, 14) }),
    WOMEN("Quốc tế Phụ nữ", Show.FLOWERS, Hat.FLOWER, 3, 0, "Chúc mừng ngày mùng 8 tháng 3", { LocalDate.of(it, 3, 8) }),
    HUNG_KINGS("Giỗ Tổ Hùng Vương", Show.LOTUS, Hat.LEAF, 3, 0, "Hôm nay là Giỗ Tổ Hùng Vương", { Lunar.toSolar(10, 3, it) }),
    REUNIFICATION("lễ 30 tháng 4", Show.STARS, Hat.LEAF, 4, 1, "Chúc mừng ngày Giải phóng miền Nam, thống nhất đất nước", { LocalDate.of(it, 4, 30) }),
    CHILDREN("Quốc tế Thiếu nhi", Show.BALLOONS, Hat.PARTY, 4, 0, "Chúc các bé một ngày thật vui", { LocalDate.of(it, 6, 1) }),
    NATIONAL("Quốc khánh", Show.STARS, Hat.LEAF, 4, 1, "Chúc mừng Quốc khánh mùng 2 tháng 9", { LocalDate.of(it, 9, 2) }),
    MID_AUTUMN("Tết Trung thu", Show.LANTERNS, Hat.NONE, 10, 1, "Trung thu vui vẻ, phá cỗ thôi nào", { Lunar.toSolar(15, 8, it) }),
    VN_WOMEN("Ngày Phụ nữ Việt Nam", Show.FLOWERS, Hat.FLOWER, 3, 0, "Chúc mừng ngày Phụ nữ Việt Nam", { LocalDate.of(it, 10, 20) }),
    HALLOWEEN("Halloween", Show.HALLOWEEN, Hat.WITCH, 6, 0, "Cho kẹo hay bị ghẹo nào", { LocalDate.of(it, 10, 31) }),
    TEACHERS("Ngày Nhà giáo Việt Nam", Show.FLOWERS, Hat.FLOWER, 3, 0, "Chúc mừng ngày Nhà giáo Việt Nam", { LocalDate.of(it, 11, 20) }),
    CHRISTMAS("Giáng sinh", Show.SNOW, Hat.SANTA, 14, 1, "Giáng sinh an lành nhé", { LocalDate.of(it, 12, 25) }),
}

/** [days] là số ngày còn lại; âm khi lễ đã qua. */
data class Coming(val holiday: Holiday, val days: Int) {
    val whenText get() = when { days < 0 -> "đang diễn ra"; days == 0 -> "hôm nay"; days == 1 -> "ngày mai"; else -> "còn $days ngày" }
}

object Holidays {
    private fun around(today: LocalDate) = Holiday.entries.flatMap { h ->
        (today.year - 1..today.year + 1).map { Coming(h, ChronoUnit.DAYS.between(today, h.on(it)).toInt()) }
    }

    /** Ngày lễ đang trong mùa, nếu có; trùng nhau thì lấy ngày gần nhất. */
    fun season(today: LocalDate): Coming? = around(today)
        .filter { it.days in -it.holiday.after..it.holiday.before }.minByOrNull { kotlin.math.abs(it.days) }

    fun next(today: LocalDate, count: Int = 1): List<Coming> = around(today).filter { it.days >= 0 }.sortedBy { it.days }.take(count)
}

/**
 * Âm lịch Việt Nam, tính theo ngày sóc và trung khí ở múi giờ GMT+7
 * (thuật toán của Hồ Ngọc Đức). Có năm lệch một ngày so với lịch Trung Quốc.
 */
object Lunar {
    private const val ZONE = 7.0 / 24
    private const val MONTH = 29.530588853
    private const val EPOCH = 2440588L // Ngày Julius của 1/1/1970.

    /** Ngày [day] tháng [month] (không nhuận) năm âm lịch [year]. */
    fun toSolar(day: Int, month: Int, year: Int): LocalDate {
        val a = eleventh(if (month < 11) year - 1 else year)
        val b = eleventh(if (month < 11) year else year + 1)
        var off = Math.floorMod(month - 11, 12)
        if (b - a > 365 && off >= leapOffset(a)) off++
        val k = floor(0.5 + (a - 2415021.076998695) / MONTH).toInt()
        return LocalDate.ofEpochDay(newMoon(k + off) + day - 1 - EPOCH)
    }

    /** Ngày đầu tháng 11 âm lịch, tháng chứa Đông chí. */
    private fun eleventh(year: Int): Long {
        val k = floor((LocalDate.of(year, 12, 31).toEpochDay() + EPOCH - 2415021) / MONTH).toInt()
        val d = newMoon(k)
        return if (sunSign(d) >= 9) newMoon(k - 1) else d
    }

    private fun leapOffset(a: Long): Int {
        val k = floor((a - 2415021.076998695) / MONTH + 0.5).toInt()
        var i = 1; var now = sunSign(newMoon(k + i)); var last: Int
        do { last = now; i++; now = sunSign(newMoon(k + i)) } while (now != last && i < 14)
        return i - 1
    }

    private fun s(deg: Double) = sin(deg * PI / 180)

    private fun newMoon(k: Int): Long {
        val t = k / 1236.85; val t2 = t * t; val t3 = t2 * t
        val mean = 2415020.75933 + 29.53058868 * k + 0.0001178 * t2 - 0.000000155 * t3 + 0.00033 * s(166.56 + 132.87 * t - 0.009173 * t2)
        val m = 359.2242 + 29.10535608 * k - 0.0000333 * t2 - 0.00000347 * t3
        val p = 306.0253 + 385.81691806 * k + 0.0107306 * t2 + 0.00001236 * t3
        val f = 21.2964 + 390.67050646 * k - 0.0016528 * t2 - 0.00000239 * t3
        val c = (0.1734 - 0.000393 * t) * s(m) + 0.0021 * s(2 * m) - 0.4068 * s(p) + 0.0161 * s(2 * p) - 0.0004 * s(3 * p) +
            0.0104 * s(2 * f) - 0.0051 * s(m + p) - 0.0074 * s(m - p) + 0.0004 * s(2 * f + m) - 0.0004 * s(2 * f - m) -
            0.0006 * s(2 * f + p) + 0.0010 * s(2 * f - p) + 0.0005 * s(2 * p + m)
        val delta = -0.000278 + 0.000265 * t + 0.000262 * t2
        return floor(mean + c - delta + 0.5 + ZONE).toLong()
    }

    /** Cung hoàng đạo của mặt trời lúc 0 giờ, từ 0 đến 11. */
    private fun sunSign(day: Long): Int {
        val t = (day - 0.5 - ZONE - 2451545.0) / 36525; val t2 = t * t
        val m = 357.52910 + 35999.05030 * t - 0.0001559 * t2 - 0.00000048 * t * t2
        val l = 280.46645 + 36000.76983 * t + 0.0003032 * t2 +
            (1.914600 - 0.004817 * t - 0.000014 * t2) * s(m) + (0.019993 - 0.000101 * t) * s(2 * m) + 0.000290 * s(3 * m)
        return floor((l - 360 * floor(l / 360)) / 30).toInt()
    }
}
