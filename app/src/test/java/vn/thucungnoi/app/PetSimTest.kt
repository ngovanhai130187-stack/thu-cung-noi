package vn.thucungnoi.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.random.Random

class PetSimTest {
    private val events = mutableListOf<PetEvent>()
    private fun world(vararg sp: Species = arrayOf(Species.CAT)) = World(Random(1)) { _, e -> events += e }.apply {
        setBounds(0f, 24f, 400f, 800f); setFlock(sp.toList()); pets.forEach { it.placeAt(200f, 700f) }
    }
    private fun World.run(sec: Float, each: () -> Unit = {}) = repeat((sec * 60).toInt()) { step(1 / 60f); each() }

    @Test fun wholeFlockStaysInsideTheScreen() {
        for (toy in Toy.entries) for (house in House.entries) {
            val s = world(*Species.entries.toTypedArray()); s.energy = Energy.PLAYFUL; s.lureOn = true; s.chooseHouse(house); s.chooseToy(toy)
            val r = Random(9)
            repeat(10) {
                if (toy != Toy.NONE) { s.holdToy(r.nextFloat() * 500 - 50, r.nextFloat() * 900 - 50); s.releaseToy(r.nextFloat() * 6000 - 3000, r.nextFloat() * 6000 - 3000) }
                s.run(8f) {
                    s.pets.forEach { assertTrue("${it.species} $toy ${it.x} ${it.y}", it.x in 36f..364f && it.y in 60f..764f && it.yaw.isFinite()) }
                    assertTrue(toy == Toy.NONE || s.toyX in 16f..384f && s.toyY in 40f..784f)
                }
            }
        }
    }

    @Test fun flockRunsAroundAllFourCorners() {
        val s = world(Species.CAT, Species.DOG); s.energy = Energy.PLAYFUL
        s.startLap(s.pets[0])
        val seen = s.pets.associateWith { mutableSetOf<Int>() }
        s.run(25f) {
            s.pets.forEach { p ->
                listOf(36f to 60f, 364f to 60f, 364f to 764f, 36f to 764f).forEachIndexed { i, (cx, cy) -> if (hypot(p.x - cx, p.y - cy) < 40f) seen.getValue(p) += i }
            }
        }
        seen.values.forEach { assertEquals(setOf(0, 1, 2, 3), it) }
    }

    @Test fun waitsWhileTheUserIsTouchingTheScreen() {
        val s = world(); s.energy = Energy.PLAYFUL; s.lureOn = true
        s.run(50f) { s.screenTouched(); assertEquals(Act.SIT, s.pets[0].act); assertNull(s.lure) }
    }

    @Test fun lureAppearsWhenIdleAndVanishesOnTouch() {
        val s = world(Species.CAT, Species.PIG); s.lureOn = true
        s.screenTouched(); s.run(4.8f); assertNull(s.lure)
        s.run(0.5f); assertTrue(s.lure != null)
        s.screenTouched(); assertNull(s.lure)
        s.run(1f); assertTrue(s.pets.all { it.act == Act.SIT })
    }

    /** Máy để yên lâu thì cả đàn phải được nghỉ phần lớn thời gian, vẽ thưa, để máy không nóng. */
    @Test fun drawsLittleWhenThePhoneIsLeftAlone() {
        val s = world(Species.CAT, Species.DOG, Species.CRAB); s.lureOn = true; s.energy = Energy.NORMAL; s.chooseHouse(House.BARN)
        var frames = 0; var t = 0f
        while (t < 1200f) { val ms = s.frameMs { s.weather > 0f }; s.step(ms / 1000f); t += ms / 1000f; frames++ }
        assertTrue("${frames / t} hình mỗi giây", frames / t < 15f)
        s.screenTouched(); s.setFlock(listOf(Species.CAT)); s.pets[0].comeOut(); s.run(1f)
        assertTrue(s.frameMs { false } == 100L)
        s.pets[0].hold(100f, 100f); assertEquals(16L, s.frameMs { false })
    }

    @Test fun petsRunToFoodAndFinishIt() {
        val s = world(Species.CAT, Species.DOG); s.spawnLure(LureKind.FISH)
        var ate = false
        s.run(15f) { ate = ate || s.pets.all { it.act == Act.EAT } }
        assertTrue(ate); assertNull(s.lure)
    }

    @Test fun butterflyLeadsThemAroundThenLeaves() {
        val s = world(); s.spawnLure(LureKind.BUTTERFLY)
        var far = 0f
        s.run(16f) { far = maxOf(far, 764f - s.pets[0].y) }
        assertTrue(far > 500f); assertNull(s.lure)
    }

    @Test fun nearestPetPressesTheAppOnce() {
        for (sp in Species.entries) {
            val s = world(sp, if (sp == Species.CAT) Species.DOG else Species.CAT); s.pets[1].placeAt(40f, 100f)
            var pressed = 0
            assertTrue(s.sendTo(200f, 320f) { pressed++ })
            var jumped = false
            s.run(5.5f) { jumped = jumped || s.pets.any { it.act == Act.PRESS } }
            assertTrue("$sp", jumped); assertEquals(1, pressed); assertNull(s.errand)
        }
    }

    @Test fun errandStillFinishesWhenThePetIsHeldBack() {
        val s = world(); var pressed = 0
        s.sendTo(200f, 100f) { pressed++ }
        s.run(6f) { s.pets[0].hold(300f, 700f) }
        assertEquals(1, pressed)
    }

    @Test fun houseCallsThemInAndLetsThemOut() {
        val s = world(Species.CAT, Species.PENGUIN); s.chooseHouse(House.BARN)
        s.tapHouse(); s.run(10f); assertEquals(2, s.inside)
        assertTrue(s.sendTo(200f, 300f) {}); assertEquals(1, s.inside)
        s.run(6f); s.tapHouse(); s.run(10f); assertEquals(2, s.inside)
        s.tapHouse(); assertEquals(0, s.inside)
        s.callHome(); s.run(10f); s.chooseHouse(House.NONE); assertEquals(0, s.inside)
    }

    @Test fun sleepyPetsGoHomeOrNapWhereTheyAre() {
        for (house in listOf(House.NONE, House.IGLOO)) {
            val s = world(); s.energy = Energy.PLAYFUL; s.chooseHouse(house)
            val seen = mutableSetOf<Act>()
            s.run(110f) { seen += s.pets[0].act }
            assertTrue(if (house == House.NONE) Act.SLEEP in seen else Act.INSIDE in seen)
        }
    }

    @Test fun followsTheLaserAndStopsBesideIt() {
        val s = world(); s.chooseToy(Toy.LASER)
        s.holdToy(60f, 120f); s.releaseToy(0f, 0f); s.run(8f)
        val p = s.pets[0]
        assertEquals(Act.SIT, p.act)
        assertTrue(abs(p.x - 60f) > 30f && hypot(p.x - 60f, p.y - 120f) < 90f)
    }

    @Test fun dogBringsTheBallBack() {
        val s = world(Species.DOG); s.chooseToy(Toy.BALL)
        s.holdToy(200f, 700f); s.releaseToy(0f, -1500f)
        var carried = false
        s.run(12f) { carried = carried || s.carrier != null }
        assertTrue(carried); assertNull(s.carrier)
        assertTrue(hypot(s.toyX - 200f, s.toyY - 700f) < 60f)
    }

    @Test fun reactsToTouch() {
        val s = world(); val p = s.pets[0]
        p.tap(); assertEquals(Act.TAP, p.act); assertEquals(listOf(PetEvent.CALL), events)
        p.stroke(); s.run(0.1f); assertEquals(Act.PETTED, p.act); assertTrue(PetEvent.PURR in events)
        s.run(3f); assertEquals(Act.SIT, p.act)
        p.hold(100f, 100f); assertEquals(100f, p.x, 0.01f)
        p.release(shaken = true); assertEquals(Act.DIZZY, p.act)
        s.run(3.2f); assertEquals(Act.SIT, p.act)
    }

    @Test fun weatherComesInSpellsAndStopsOnTouch() {
        val s = world(); s.screenTouched(); s.run(4.9f); assertEquals(0f, s.weather, 0f)
        s.run(3f); assertEquals(1f, s.weather, 0.01f)
        s.run(20f); assertEquals(0f, s.weather, 0f)
        s.run(25f); assertTrue(s.weather > 0f)
        s.screenTouched(); assertEquals(0f, s.weather, 0f)
    }

    @Test fun calledPetStopsRunningThenFetchesTheApp() {
        val s = world(Species.CAT, Species.DOG, Species.BIRD); s.energy = Energy.PLAYFUL
        s.startLap(s.pets[0]); s.run(2f)
        val far = s.pets.maxBy { hypot(it.x - 200f, it.y - 300f) }
        s.listen(far); val x = far.x; val y = far.y
        s.run(8f) { assertEquals(Act.SIT, far.act) }
        assertEquals(x, far.x, 0.01f); assertEquals(y, far.y, 0.01f); assertNull(s.lure)
        var pressed = 0
        // Con được gọi là con đi mở, dù con khác ở gần hơn.
        s.sendTo(200f, 300f) { pressed++ }; assertTrue(s.errand!!.runner === far)
        s.run(6f); assertEquals(1, pressed); assertNull(s.listener)
    }

    @Test fun listeningWakesThemUpAndNeverSticks() {
        val s = world(); s.chooseHouse(House.BARN); s.callHome(); s.run(10f); assertEquals(1, s.inside)
        s.listen(); assertEquals(0, s.inside); s.run(46f); assertNull(s.listener)
    }

    @Test fun countAddsAndRemovesPets() {
        val c = PetConfig(flock = linkedSetOf(Species.CRAB, Species.CAT))
        assertEquals(listOf(Species.CRAB, Species.CAT, Species.DOG), c.withCount(3).flock.toList())
        assertEquals(listOf(Species.CRAB), c.withCount(0).flock.toList())
        assertEquals(Species.entries.toSet(), c.withCount(99).flock)
    }

    @Test fun flockCanChangeWhileBusy() {
        val s = world(*Species.entries.toTypedArray()); s.chooseToy(Toy.BALL); s.releaseToy(900f, -900f); s.run(1f)
        s.sendTo(200f, 200f) {}; s.setFlock(listOf(Species.PIG)); s.run(8f)
        assertEquals(1, s.pets.size); assertFalse(s.pets[0].x.isNaN())
        s.setBounds(0f, 0f, 40f, 40f); s.run(5f); assertEquals(20f, s.pets[0].x, 0.01f)
    }
}
