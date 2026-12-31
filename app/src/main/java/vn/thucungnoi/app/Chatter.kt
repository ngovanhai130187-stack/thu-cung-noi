package vn.thucungnoi.app

import java.time.LocalDateTime
import kotlin.math.roundToInt
import kotlin.random.Random

enum class Topic { BATTERY, DATE, TIME, WEATHER, HOLIDAY }

/** Thời tiết thật ở nơi người dùng chọn; [code] theo bảng mã WMO. */
class SkyNow(val place: String, val temp: Double, val code: Int, val low: Double, val high: Double, val rainChance: Int)

class Facts(val battery: Int, val charging: Boolean, val now: LocalDateTime, val sky: SkyNow?)

/** Soạn câu con vật nói. */
class Chatter(private val random: Random = Random.Default) {
    private var last: Topic? = null

    fun pick(facts: Facts): Topic {
        if (facts.battery in 0..20 && !facts.charging && last != Topic.BATTERY) return Topic.BATTERY.also { last = it }
        val can = Topic.entries.filter { it != last && (it != Topic.WEATHER || facts.sky != null) && (it != Topic.BATTERY || facts.battery >= 0) &&
            (it != Topic.HOLIDAY || Holidays.next(facts.now.toLocalDate()).any { c -> c.days <= 45 }) }
        return can.random(random).also { last = it }
    }

    fun line(topic: Topic, f: Facts, who: Species): String = cry(who) + "! " + when (topic) {
        Topic.BATTERY -> when {
            f.battery < 0 -> "Mình chưa xem được pin"
            f.charging && f.battery >= 100 -> "Pin đầy 100% rồi, rút sạc được rồi đó"
            f.charging -> "Đang sạc, pin được ${f.battery}% rồi"
            f.battery <= 20 -> "Pin chỉ còn ${f.battery}%, cắm sạc đi bạn ơi"
            else -> "Pin còn ${f.battery}% nhé"
        }
        Topic.DATE -> "Hôm nay là ${DAYS[f.now.dayOfWeek.value - 1]}, ngày ${f.now.dayOfMonth} tháng ${f.now.monthValue}"
        Topic.TIME -> "Bây giờ là ${clock(f.now)}"
        Topic.HOLIDAY -> Holidays.next(f.now.toLocalDate(), 6).let { all ->
            val it = all.first()
            // Tết Nguyên Đán đang tới gần thì luôn nhắc thêm.
            val tet = all.firstOrNull { c -> c.holiday == Holiday.TET && c !== it && c.days <= 60 }
            when (it.days) { 0 -> it.holiday.wish; 1 -> "Ngày mai là ${it.holiday.label} rồi"; else -> "Còn ${it.days} ngày nữa là ${it.holiday.label}" } +
                (tet?.let { t -> ", còn ${t.days} ngày nữa tới Tết Nguyên Đán" } ?: "")
        }
        Topic.WEATHER -> f.sky?.let {
            "${it.place} đang ${it.temp.roundToInt()} độ, ${sky(it.code)}" +
                if (it.rainChance >= 50) ". Khả năng mưa ${it.rainChance}%, nhớ mang ô nhé" else ". Cả ngày từ ${it.low.roundToInt()} đến ${it.high.roundToInt()} độ"
        } ?: "Bạn chọn nơi xem thời tiết trong ứng dụng Thú Cưng Nổi trước nhé"
    }

    private fun clock(t: LocalDateTime): String {
        val h = t.hour
        val part = when (h) { in 0..10 -> "sáng"; in 11..12 -> "trưa"; in 13..17 -> "chiều"; else -> "tối" }
        val twelve = if (h == 0) 12 else if (h > 12) h - 12 else h
        return "$twelve giờ" + (if (t.minute == 0) "" else " ${t.minute}") + (if (h == 0) " đêm" else " $part")
    }

    companion object {
        private val DAYS = listOf("thứ Hai", "thứ Ba", "thứ Tư", "thứ Năm", "thứ Sáu", "thứ Bảy", "Chủ nhật")

        fun cry(s: Species) = when (s) {
            Species.CAT -> "Meo"
            Species.DOG -> "Gâu gâu"
            Species.CAPYBARA -> "Ùm"
            Species.PIG -> "Ụt ịt"
            Species.PENGUIN -> "Quác"
            Species.RACCOON -> "Khịt khịt"
            Species.CRAB -> "Lách cách"
            Species.DUCK -> "Cạp cạp"
            Species.BIRD -> "Chíp chíp"
            Species.CHICKEN -> "Cục tác"
            Species.RABBIT -> "Chụt chụt"
            Species.MOUSE -> "Chít chít"
        }

        fun sky(code: Int) = when (code) {
            0 -> "trời quang"
            1, 2 -> "có mây rải rác"
            3 -> "nhiều mây"
            45, 48 -> "có sương mù"
            in 51..57 -> "có mưa phùn"
            61, 80 -> "có mưa nhỏ"
            63, 81 -> "có mưa vừa"
            65, 82 -> "có mưa to"
            66, 67 -> "có mưa lạnh"
            in 71..77, 85, 86 -> "có tuyết"
            95, 96, 99 -> "có dông"
            else -> "thời tiết bình thường"
        }
    }
}
