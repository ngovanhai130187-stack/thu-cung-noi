package vn.thucungnoi.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime
import kotlin.random.Random

class TalkTest {
    private val flock = listOf(Member(Species.CAT, name = "Mướp"), Member(Species.RACCOON), Member(Species.CHICKEN))
    private fun call(said: String, keyword: String = "") = WakeWord.find(listOf(said), flock, keyword)

    @Test fun hearsTheCallAndTheCommand() {
        assertEquals(Call(Species.CAT, "mở Zalo"), call("Mèo ơi mở Zalo"))
        assertEquals(Call(Species.CAT, "mở YouTube"), call("này Mướp ơi, mở YouTube"))
        assertEquals(Call(Species.RACCOON, ""), call("gấu mèo ơi"))
        assertEquals(Call(Species.CHICKEN, "pin còn bao nhiêu"), call("gà ơi pin còn bao nhiêu"))
        assertEquals(Call(null, "mở bản đồ"), call("thú cưng ơi mở bản đồ"))
        assertEquals(Call(null, "mở Zalo"), call("Jarvis mở Zalo", keyword = "Jarvis"))
    }

    @Test fun ignoresEverydayTalkAndHiddenPets() {
        assertNull(call("con mèo nhà bên kêu suốt")); assertNull(call("mở Zalo")); assertNull(call("chó ơi mở Zalo")); assertNull(call(""))
    }

    @Test fun tellsQuestionsFromApps() {
        fun ask(s: String) = (AppMatcher.understand(listOf(s), listOf(AppEntry("Thời tiết", "w", "M"), AppEntry("Pinterest", "p", "M"))) as? Command.Ask)?.topic
        assertEquals(Topic.BATTERY, ask("pin còn bao nhiêu")); assertEquals(Topic.WEATHER, ask("thời tiết hôm nay thế nào"))
        assertEquals(Topic.TIME, ask("mấy giờ rồi")); assertEquals(Topic.DATE, ask("hôm nay ngày mấy")); assertEquals(Topic.DATE, ask("hôm nay thứ mấy"))
        assertEquals(Topic.HOLIDAY, ask("còn mấy ngày nữa tới Tết")); assertEquals(Topic.HOLIDAY, ask("sắp tới có lễ gì"))
        assertNull(ask("mở thời tiết")); assertNull(ask("mở pinterest"))
    }

    private val sky = SkyNow("Hà Nội", 23.6, 61, 19.2, 26.8, 70)
    private fun facts(b: Int = 45, charging: Boolean = false, sky: SkyNow? = null) = Facts(b, charging, LocalDateTime.of(2026, 12, 29, 16, 5), sky)

    @Test fun saysTheFactsPlainly() {
        val c = Chatter(Random(1))
        assertEquals("Meo! Pin còn 45% nhé", c.line(Topic.BATTERY, facts(), Species.CAT))
        assertEquals("Gâu gâu! Hôm nay là thứ Ba, ngày 29 tháng 12", c.line(Topic.DATE, facts(), Species.DOG))
        assertEquals("Chụt chụt! Còn 3 ngày nữa là Tết Dương lịch, còn 39 ngày nữa tới Tết Nguyên Đán", c.line(Topic.HOLIDAY, facts(), Species.RABBIT))
        assertEquals("Cục tác! Bây giờ là 4 giờ 5 chiều", c.line(Topic.TIME, facts(), Species.CHICKEN))
        assertEquals("Cạp cạp! Hà Nội đang 24 độ, có mưa nhỏ. Khả năng mưa 70%, nhớ mang ô nhé", c.line(Topic.WEATHER, facts(sky = sky), Species.DUCK))
    }

    @Test fun warnsOfLowBatteryAndNeverRepeatsATopic() {
        val c = Chatter(Random(2))
        assertEquals(Topic.BATTERY, c.pick(facts(12)))
        var last = Topic.BATTERY
        repeat(200) { val t = c.pick(facts()); assertTrue(t != last && t != Topic.WEATHER); last = t }
    }

    @Test fun readsOpenMeteo() {
        val p = SkyJson.place("""{"results":[{"id":1581130,"name":"Hà Nội","latitude":21.0245,"longitude":105.84117}]}""")!!
        assertEquals("Hà Nội", p.first); assertEquals(105.84117, p.third, 1e-6)
        assertNull(SkyJson.place("""{"generationtime_ms":0.5}"""))
        val n = SkyJson.now("Hà Nội", """{"current":{"time":"2026-12-29T16:00","interval":900,"temperature_2m":18.4,"weather_code":3},"daily":{"time":["2026-12-29"],"temperature_2m_max":[21.3],"temperature_2m_min":[14.9],"precipitation_probability_max":[null]}}""")
        assertEquals(18.4, n.temp, 1e-6); assertEquals(3, n.code); assertEquals(0, n.rainChance)
    }
}
