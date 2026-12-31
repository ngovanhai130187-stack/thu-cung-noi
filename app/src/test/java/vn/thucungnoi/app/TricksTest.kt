package vn.thucungnoi.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.hypot
import kotlin.random.Random

class TricksTest {
    private val apps = listOf("YouTube", "Zalo", "Máy ảnh", "Shopee", "Bộ lọc", "Đồng hồ", "Nhạc của tui", "Lịch", "Cài đặt", "Quay phim").map { AppEntry(it, "x." + it.lowercase(), "Main") }
    private fun hear(s: String) = AppMatcher.understand(listOf(s), apps)
    private fun trick(s: String) = (hear(s) as? Command.Do)?.trick

    @Test fun everyListedPhraseWorksForEveryAnimalWithAndWithoutAccents() {
        for (s in Species.entries) for (t in Trick.entries) {
            val call = WakeWord.find(listOf("${s.label} ơi ${t.sayFor(s)}"), listOf(Member(s)), "")!!
            assertEquals(s, call.species)
            assertEquals("${s.label}: ${t.sayFor(s)}", t, trick(call.rest)); assertEquals(t, trick(AppMatcher.plain(call.rest)))
            assertTrue(t.reply(s).isNotBlank())
        }
    }

    @Test fun understandsTheUsersOwnExamplesAndOtherWordings() {
        assertEquals(Trick.LAP, trick("chạy 1 vòng")); assertEquals(Trick.LAP, trick("chạy vòng quanh màn hình đi")); assertEquals(Trick.LAP, trick("bay một vòng")); assertEquals(Trick.LAP, trick("chạy đi"))
        assertEquals(Trick.FIREWORKS, trick("bắn pháo hoa đi")); assertEquals(Trick.FIREWORKS, trick("mở pháo hoa"))
        for (s in listOf("thành cua lộc", "biến thành cua lộc đi", "hóa thành cua lọc", "cua lốc", "thành thỏ lộc", "phát tài", "mưa tiền", "lì xì cho mình")) assertEquals(s, Trick.LUCKY, trick(s))
        assertEquals(Trick.DANCE, trick("múa đi")); assertEquals(Trick.RAIN, trick("mưa đi")); assertEquals(Trick.RAIN, trick("cho trời mưa")); assertEquals(Trick.CRY, trick("hát đi")); assertEquals(Trick.CRY, trick("sủa đi"))
        assertEquals(Trick.SANTA, trick("thành ông già Noel")); assertEquals(Trick.JUMP, trick("nhảy lên")); assertEquals(Trick.COME, trick("lại đây nào")); assertEquals(Trick.SPIN, trick("quay vòng vòng"))
    }

    @Test fun understandsOtherWaysToAskForTheNewTricks() {
        for ((s, t) in listOf("hoan hô nào" to Trick.CLAP, "lăn hai vòng" to Trick.ROLL, "cười đi" to Trick.LAUGH, "trốn tìm" to Trick.HIDE, "biến mất đi" to Trick.HIDE, "bay cao lên" to Trick.FLY, "cúi đầu chào" to Trick.BOW,
            "lắc hông" to Trick.SWAY, "tập gym đi" to Trick.GYM, "ăn cơm đi" to Trick.EAT, "chạy dích dắc" to Trick.ZIGZAG, "chạy zigzag" to Trick.ZIGZAG, "leo lên" to Trick.UP, "đi xuống" to Trick.DOWN, "qua bên trái" to Trick.LEFT,
            "chạy sang phải" to Trick.RIGHT, "cho sao rơi" to Trick.STARS, "hoa sen nở" to Trick.LOTUS, "bay một vòng" to Trick.LAP, "nhảy hai lần" to Trick.JUMP, "thả bóng bay" to Trick.BALLOONS)) assertEquals(s, t, trick(s))
        assertEquals(2, (hear("lăn hai vòng") as Command.Do).times)
        for (s in listOf("đám cưới", "cuối tuần", "hình tròn", "chỗ ẩn nấp ở đâu", "tại sao", "làm sao đây", "bên này", "con trai", "chăn đi", "lần đi trước", "món ăn")) assertNull(s, trick(s))
    }

    @Test fun onlyTheInvitedPetEatsAndItsFoodStaysWhenTouched() {
        val w = world(Species.MOUSE, Species.CAT); w.pets[1].placeAt(60f, 300f)
        w.perform(listOf(w.pets[0]), Trick.EAT, 1); assertEquals(LureKind.CHEESE, w.lure!!.kind)
        var ate = false
        w.run(12f) { w.screenTouched(); ate = ate || w.pets[0].act == Act.EAT; assertTrue(w.pets[1].act != Act.EAT && w.pets[1].act != Act.WALK) }
        assertTrue(ate); assertNull(w.lure)
    }

    @Test fun goesWhereItIsTold() {
        for ((t, ok) in listOf<Pair<Trick, (PetSim) -> Boolean>>(Trick.UP to { it.y < 90f }, Trick.DOWN to { it.y > 730f }, Trick.LEFT to { it.x < 70f }, Trick.RIGHT to { it.x > 330f })) {
            val w = world(Species.MOUSE); w.pets[0].placeAt(200f, 400f); w.perform(w.pets.toList(), t, 1)
            w.run(6f) { w.screenTouched() }; assertTrue("$t ${w.pets[0].x} ${w.pets[0].y}", ok(w.pets[0]))
        }
    }

    @Test fun countsAndCallsEveryone() {
        fun c(s: String) = hear(s) as Command.Do
        assertEquals(2, c("chạy hai vòng").times); assertEquals(3, c("nhảy 3 cái").times); assertEquals(1, c("xoay một vòng").times); assertEquals(Trick.MOST, c("chạy 100 vòng").times)
        assertTrue(c("cả đàn nhảy múa").all); assertTrue(!c("nhảy múa").all)
        val flock = listOf(Member(Species.PIG), Member(Species.DOG), Member(Species.CAPYBARA))
        assertEquals(Call(null, "bắn pháo hoa", all = true), WakeWord.find(listOf("Cả đàn ơi bắn pháo hoa"), flock, ""))
        assertEquals(Call(Species.PIG, "nhảy đi"), WakeWord.find(listOf("heo ơi nhảy đi"), flock, "")); assertEquals(Call(Species.CAPYBARA, "nhảy đi"), WakeWord.find(listOf("ca pi ba ra ơi nhảy đi"), flock, ""))
    }

    @Test fun leavesAppsQuestionsAndSmallTalkAlone() {
        for ((s, app) in listOf("mở YouTube" to "YouTube", "chạy Zalo" to "Zalo", "mở bộ lọc" to "Bộ lọc", "quay phim" to "Quay phim", "mở quay phim" to "Quay phim", "mở máy ảnh lên" to "Máy ảnh"))
            assertEquals(app, (hear(s) as Command.Open).app.label)
        assertEquals(Topic.HOLIDAY, (hear("còn mấy ngày nữa tới Noel") as Command.Ask).topic); assertEquals(Topic.WEATHER, (hear("thời tiết có mưa không") as Command.Ask).topic)
        for (s in listOf("mua hàng", "sửa xe", "đi chợ về rồi", "tìm đường", "hôm nay ăn cháo", "tuyệt vời")) assertNull(s, trick(s))
        assertEquals(Command.GoHome, hear("về chuồng")); assertEquals(Command.ComeOut, hear("ra chơi"))
    }

    @Test fun startsAtOnceUnlessMoreMayFollow() {
        for (s in listOf("chạy một vòng", "bắn pháo hoa", "thành cua lộc", "to lên")) assertEquals(s, 0L, AppMatcher.pause(s, apps))
        for (s in listOf("nhảy", "xoay hai", "chạy")) assertTrue(s, AppMatcher.pause(s, apps) in 500..1000)
        for (s in listOf("thành", "thành cua", "nhỏ", "bắn")) assertEquals(s, AppMatcher.PAUSE_MS, AppMatcher.pause(s, apps))
    }

    private fun world(vararg sp: Species) = World(Random(4)).apply { setBounds(0f, 24f, 400f, 800f); setFlock(sp.toList()); energy = Energy.CALM; pets.forEach { it.placeAt(200f, 700f) } }
    private fun World.run(sec: Float, each: () -> Unit = {}) = repeat((sec * 60).toInt()) { step(1 / 60f); each() }

    @Test fun everyAnimalPerformsEveryTrickInsideTheScreenAndThenRests() {
        for (s in Species.entries) for (t in Trick.entries) {
            val w = world(s); val p = w.pets[0]; val o = s.coats[0]
            w.lureOn = true; w.listen(p); w.perform(w.cast(null, false), t, 2)
            var n = 0; var moved = false
            w.run(60f) {
                w.screenTouched()
                if (n++ % 40 == 0) Models.pet(p, o).let { a -> assertTrue("$s $t", a.isNotEmpty() && a.all(Float::isFinite)) }
                assertTrue("$s $t", p.x in 35.9f..364.1f && p.y - p.hop in 59.9f..764.1f && p.yaw.isFinite() && p.scale in 0.5f..1.75f)
                if (p.act != Act.SIT || p.lively) moved = true
            }
            assertTrue("$s $t", moved || t == Trick.STILL)
            assertEquals("$s $t", Act.SIT, p.act); assertEquals(1f, p.scale); assertEquals(Guise.NONE, p.guise); assertEquals(0f, p.skyK); assertTrue(!w.busy)
        }
    }

    @Test fun runsTheLapsItWasToldEvenWithAToyOut() {
        val w = world(Species.CRAB); w.chooseToy(Toy.BALL); w.pets[0].placeAt(200f, 700f)
        w.perform(w.cast(null, false), Trick.LAP, 2)
        val corners = listOf(36f to 60f, 364f to 60f, 364f to 764f, 36f to 764f); val visits = IntArray(4); var last = -1
        w.run(40f) { corners.forEachIndexed { i, (x, y) -> if (hypot(w.pets[0].x - x, w.pets[0].y - y) < 40f && last != i) { visits[i]++; last = i } } }
        assertTrue(visits.toList().toString(), visits.all { it >= 2 })
    }

    @Test fun touchingStopsTheTrickAndEveryoneCanJoin() {
        val w = world(*Species.entries.toTypedArray())
        w.chooseHouse(House.BARN); w.callHome(); w.run(20f)
        w.perform(w.cast(null, true), Trick.LUCKY, 1)
        assertTrue(w.pets.all { it.act == Act.SPIN && it.guise == Guise.LUCKY })
        w.perform(w.cast(w.pets[2], false), Trick.LAP, 1); w.run(1f); assertTrue(w.pets[2].ordered)
        w.pets[2].tap(); assertTrue(!w.pets[2].ordered)
    }
}
