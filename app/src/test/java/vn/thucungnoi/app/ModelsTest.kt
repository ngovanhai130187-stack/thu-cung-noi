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
        for (m in Shape.entries) for (level in 0 until Meshes.LEVELS) {
            val d = Meshes.build(m, level)
            assertTrue(d.data.size % 6 == 0 && d.data.all { it.isFinite() } && d.index.isNotEmpty() && d.index.size % 3 == 0 && d.index.all { it in 0 until d.data.size / 6 })
        }
    }

    /** Khối nhỏ dùng lưới thưa, nếu không thì máy nóng. */
    @Test fun smallPartsUseFewTriangles() {
        fun cost(s: Shape, level: Int) = Meshes.build(s, level).index.size
        assertTrue(cost(Shape.BALL, 1) * 3 < cost(Shape.BALL, 0) && cost(Shape.BALL, 2) * 8 < cost(Shape.BALL, 0))
        assertTrue(Meshes.level(60f) == 0 && Meshes.level(15f) == 1 && Meshes.level(4f) == 2)
        for (s in Species.entries) {
            val w = World(Random(1)); w.setBounds(0f, 0f, 400f, 800f); w.setFlock(listOf(s))
            val a = Models.pet(w.pets[0], s.coats[0]); var triangles = 0
            for (o in a.indices step Rig.STRIDE) {
                fun len(k: Int) = kotlin.math.sqrt(a[o + k] * a[o + k] + a[o + k + 1] * a[o + k + 1] + a[o + k + 2] * a[o + k + 2])
                triangles += Meshes.build(Shape.entries[a[o + 30].toInt()], Meshes.level(maxOf(len(0), len(4), len(8)) * 190f)).index.size / 3
            }
            assertTrue("$s $triangles", a.size / Rig.STRIDE < 260 && triangles < 45_000)
        }
    }
}
