package vn.thucungnoi.app

import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class ModelsTest {
    @Test fun everythingBuildsFiniteScenes() {
        val scenes = mutableListOf<FloatArray>()
        val s = World(Random(3)); s.setBounds(0f, 0f, 400f, 800f); s.setFlock(Species.entries); s.energy = Energy.PLAYFUL; s.lureOn = true; s.chooseHouse(House.BARN)
        repeat(1500) {
            s.step(0.1f)
            if (it % 5 == 0) s.pets.forEach { p -> scenes += Models.pet(p, p.species.coats.random(Random(it))) }
            s.lure?.let { l -> scenes += Models.lure(l) }
        }
        for (w in Weather.entries) if (w != Weather.NONE) for (i in 0..200) scenes += Models.weather(w, 0.05f + (i % 20) / 20f, i * 0.13f)
        for (h in Hat.entries) for (p in s.pets) scenes += Models.pet(p, p.species.coats[0], h)
        for (w in Show.entries) for (i in 0..150) scenes += Scenery.festival(w, 0.1f + (i % 10) / 10f, i * 0.31f, 2.1f, i % 2 == 0)
        for (w in Show.entries + null) for (n in listOf(true, false)) { scenes += Scenery.sky(1.5f, 1f, 1f, 40f, n, w); scenes += Scenery.meadow(1.5f, 40f, n, w); scenes += Scenery.backdrop(2.1f, 40f, n, w) }
        for (h in House.entries) for (g in 0..6) scenes += Models.house(h, g, 2f)
        scenes += Models.toy(Toy.BALL, 1f); scenes += Models.toy(Toy.YARN, 1f)
        scenes.forEach { a -> assertTrue(a.isNotEmpty() && a.size % Rig.STRIDE == 0 && a.all { it.isFinite() }) }
        Shape.entries.forEach { m -> val d = Meshes.build(m); assertTrue(d.size % 18 == 0 && d.all { it.isFinite() }) }
    }
}
