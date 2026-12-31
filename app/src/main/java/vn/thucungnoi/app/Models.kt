package vn.thucungnoi.app

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/** Dựng hình 3D cho con vật, chuồng, đồ chơi và đồ dụ. Mọi hình đều tự thiết kế. */
object Models {
    private enum class Eyes { OPEN, CLOSED, HAPPY, DIZZY, WIDE }

    private const val WHITE = 0xFFFFFFFF.toInt()
    private const val DARK = 0xFF2A2020.toInt()

    // ---- Con vật ----

    /** Bộ lộc: vàng óng, điểm đỏ, con nào mặc cũng hợp. */
    private val LUCKY = Coat("Lộc", 0xFFFFC21C.toInt(), 0xFFFFF2B8.toInt(), 0xFFF0452F.toInt(), ink = 0xFF7A3412.toInt())

    private val PetSim.showing get() = act in SHOWING

    /** Tay bên [k] giơ cao tới đâu, 0 đến 1, khi chào và khi diễn. */
    private fun raise(sim: PetSim, k: Int): Float = when (sim.act) {
        Act.TAP -> if (k > 0) sin(min(sim.actTime / 0.8f, 1f) * PI.toFloat()) else 0f
        Act.WAVE -> min(1f, sim.actTime * 5f) * if (k > 0) 1f else 0.35f
        Act.DANCE -> 0.5f + 0.5f * sin(sim.actTime * 8.4f + if (k > 0) 0f else PI.toFloat())
        Act.JUMP, Act.FLIP -> 0.7f
        Act.SPIN, Act.ROLL, Act.SWAY -> 0.4f
        // Vỗ tay: hai tay cùng giơ rồi đập vào nhau.
        Act.CLAP -> 0.62f + 0.16f * sin(sim.actTime * 16f)
        Act.LAUGH -> 0.25f + 0.10f * sin(sim.actTime * 13f)
        Act.GYM -> 0.5f - 0.5f * cos(sim.actTime * 2f * PI.toFloat() / 0.8f)
        Act.FLY -> 0.75f + 0.25f * sin(sim.actTime * 24f)
        // Che mắt trước khi biến mất.
        Act.HIDE -> 0.8f
        else -> 0f
    }

    fun pet(sim: PetSim, own: Coat, season: Hat = Hat.NONE): FloatArray {
        val hat = sim.guise.hat ?: season
        val coat = when (sim.guise) {
            Guise.LUCKY -> LUCKY
            Guise.COLOR -> sim.species.coats.let { it[(it.indexOf(own) + 1) % it.size] }
            else -> own
        }
        val r = Rig(hat)
        val t = sim.clock
        val lift = when (sim.act) {
            Act.PRESS -> sin(min(sim.actTime / 0.75f, 1f) * PI.toFloat()) * 0.32f
            Act.POUNCE -> if (sim.speed > 0f) 0.14f else 0f
            else -> 0f
        }
        if (sim.act != Act.HELD && sim.pop > 0.3f) r.part(Shape.DISC, 0f, 0.005f, 0f, 0.42f - lift * 0.4f, 1f, 0.40f - lift * 0.4f, 0, Skin.SHADOW)
        if (sim.guise == Guise.LUCKY) fortune(r, t)
        r.move(0f, lift, 0f)
        if (sim.roll != 0f) { r.move(0f, 0.5f, 0f); r.turnX(sim.roll); r.move(0f, -0.5f, 0f) }
        if (sim.tilt != 0f) { r.move(0f, 0.45f, 0f); r.turnZ(sim.tilt); r.move(0f, -0.45f, 0f) }
        if (sim.pop != 1f) r.scale(max(0.001f, sim.pop))
        val beat = sim.actTime
        when (sim.act) {
            Act.DANCE -> r.turnZ(sin(beat * 4.2f) * 9f)
            Act.SWAY -> r.turnZ(sin(beat * 5.2f) * 15f)
            // Cua thấp và bè ngang nên chỉ cúi nhẹ, kẻo càng lún xuống đất.
            Act.BOW -> r.turnX((if (sim.species == Species.CRAB) 13f else 34f) * sin(min(beat / 1.8f, 1f) * PI.toFloat()))
            Act.LAUGH -> { r.turnX(-7f); r.turnZ(sin(beat * 13f) * 4f) }
            Act.GYM -> { val q = 0.5f - 0.5f * cos(beat * 2f * PI.toFloat() / 0.8f); r.scale(1f + 0.05f * q, 1f - 0.20f * (1f - q), 1f + 0.05f * q) }
            else -> Unit
        }
        // Thu nhỏ một chút để tai thỏ nằm trọn trong khung, và để chuột trông bé nhất đàn.
        if (sim.species == Species.RABBIT) r.scale(0.90f) else if (sim.species == Species.MOUSE) r.scale(0.93f)
        // Cua đi ngang, nên lúc chạy nó xoay người vuông góc với hướng đi.
        val sideways = sim.species == Species.CRAB && (sim.act == Act.WALK || sim.act == Act.POUNCE)
        r.turnY(sim.yaw * 180f / PI.toFloat() - if (sideways) 90f * sim.facing else 0f)
        when (sim.species) {
            Species.PENGUIN -> penguin(r, sim, coat, t)
            Species.CRAB -> crab(r, sim, coat, t)
            Species.DUCK, Species.BIRD, Species.CHICKEN -> fowl(r, sim, coat, t)
            else -> beast(r, sim, coat, t)
        }
        return r.scene()
    }

    /** Kích thước thân, đầu của từng loài đi bốn chân. */
    private class Build(
        val bw: Float, val bh: Float, val bl: Float, val hw: Float, val hh: Float, val hd: Float, val leg: Float,
    )

    private fun build(s: Species) = when (s) {
        Species.CAT -> Build(0.22f, 0.21f, 0.31f, 0.335f, 0.285f, 0.285f, 0.075f)
        Species.DOG -> Build(0.23f, 0.22f, 0.33f, 0.31f, 0.285f, 0.29f, 0.08f)
        Species.CAPYBARA -> Build(0.29f, 0.26f, 0.38f, 0.255f, 0.245f, 0.30f, 0.085f)
        Species.PIG -> Build(0.29f, 0.265f, 0.34f, 0.31f, 0.28f, 0.28f, 0.08f)
        Species.MOUSE -> Build(0.205f, 0.21f, 0.26f, 0.295f, 0.265f, 0.275f, 0.066f)
        Species.RABBIT -> Build(0.225f, 0.225f, 0.275f, 0.30f, 0.275f, 0.27f, 0.076f)
        else -> Build(0.235f, 0.225f, 0.32f, 0.345f, 0.275f, 0.28f, 0.078f)
    }

    private fun beast(r: Rig, sim: PetSim, coat: Coat, t: Float) {
        val s = sim.species
        val b = build(s)
        when (sim.act) {
            Act.WALK, Act.POUNCE, Act.EAT, Act.PRESS -> standing(r, sim, s, b, coat, t)
            Act.SLEEP -> sleeping(r, s, b, coat, t)
            Act.HELD -> held(r, s, b, coat, t)
            else -> sitting(r, sim, s, b, coat, t)
        }
    }

    private fun bodySkin(c: Coat) = when (c.mark) {
        Mark.STRIPES -> Skin.BODY_STRIPES; Mark.PATCHES -> Skin.PATCHES; Mark.SPOTS -> Skin.SPOTS; Mark.NONE -> Skin.PLAIN
    }

    private fun legColor(s: Species, c: Coat) = if (s == Species.RACCOON) c.accent else c.base
    private fun sock(s: Species, c: Coat) = if (s == Species.RACCOON) c.accent else if (s == Species.MOUSE) mix(c.accent, WHITE, 0.25f) else if (s == Species.CAPYBARA || s == Species.PIG) shade(c.base, 0.8f) else c.light

    private fun leg(r: Rig, x: Float, y: Float, z: Float, len: Float, swing: Float, s: Species, b: Build, c: Coat) = r.group {
        move(x, y, z); turnX(-swing)
        part(Shape.BALL, 0f, -len * 0.45f, 0f, b.leg, len * 0.62f, b.leg * 1.05f, legColor(s, c))
        part(Shape.BALL, 0f, -len + 0.045f, 0.022f, b.leg * 1.08f, 0.052f, b.leg * 1.3f, sock(s, c))
    }

    private fun standing(r: Rig, sim: PetSim, s: Species, b: Build, c: Coat, t: Float) {
        val fast = (sim.speed / s.run).coerceIn(0f, 1f)
        val p = sim.stride * 2f * PI.toFloat() * (1.5f - 0.75f * fast)
        val amp = if (sim.act == Act.WALK || sim.speed > 0f) 24f + 26f * fast else 0f
        // Thỏ không bước mà nhảy từng nhịp.
        val hops = s == Species.RABBIT
        val bob = if (amp > 0f) abs(sin(p)) * (if (hops) 0.13f + 0.08f * fast else 0.02f + 0.05f * fast) else 0f
        val stalk = sim.act == Act.POUNCE && sim.speed == 0f
        if (stalk) { r.turnZ(sin(t * 26f) * 4f); r.move(0f, -0.05f, 0f) }
        val hip = 0.22f
        r.move(0f, bob, 0f)
        if (sim.act == Act.PRESS) r.turnX(-38f * sin(min(sim.actTime / 0.75f, 1f) * PI.toFloat()))
        r.turnX(if (fast > 0.35f) sin(p + 0.6f) * 6f * fast else 0f)
        // Chạy chậm thì chân bước chéo, chạy nhanh thì hai chân trước cùng vươn.
        val f = b.bl * 0.62f
        val gallop = fast > 0.35f || hops
        val reach = if (sim.act == Act.PRESS) 75f * sin(min(sim.actTime / 0.6f, 1f) * PI.toFloat()) else 0f
        leg(r, -b.bw * 0.62f, hip, f, hip, sin(p) * amp + reach, s, b, c)
        leg(r, b.bw * 0.62f, hip, f, hip, sin(if (gallop) p + 0.5f else p + PI.toFloat()) * amp + reach, s, b, c)
        leg(r, -b.bw * 0.62f, hip, -f, hip, sin(p + PI.toFloat()) * amp, s, b, c)
        leg(r, b.bw * 0.62f, hip, -f, hip, sin(if (gallop) p + PI.toFloat() + 0.5f else p) * amp, s, b, c)
        r.part(Shape.BALL, 0f, 0.36f, 0f, b.bw, b.bh, b.bl, c.base, bodySkin(c), c.accent, c.light, 0f, -0.9f, 0.43f, 0.72f)
        tail(r, s, c, 0f, 0.43f, -b.bl * 0.88f, t, 0.3f + fast)
        r.group {
            val dip = if (sim.act == Act.EAT) 0.5f + 0.5f * sin(t * 9f) else 0f
            move(0f, 0.63f - dip * 0.12f - (if (sim.act == Act.EAT) 0.10f else 0f) + sin(p * 2f) * 0.012f, b.bl * 0.72f + dip * 0.03f)
            turnX(if (sim.act == Act.EAT) 16f + dip * 12f else 0f)
            head(this, s, b, c, if (sim.act == Act.EAT) Eyes.HAPPY else blink(t), t)
        }
    }

    private fun sitting(r: Rig, sim: PetSim, s: Species, b: Build, c: Coat, t: Float) {
        val breathe = 1f + sin(t * 2.2f) * 0.012f
        val petted = sim.act == Act.PETTED; val dizzy = sim.act == Act.DIZZY; val tap = sim.act == Act.TAP
        tail(r, s, c, 0f, 0.13f, -b.bh * 1.05f, t, if (petted || tap || sim.showing) 1f else 0.1f)
        r.part(Shape.BALL, 0f, 0.31f, -0.03f, b.bw * 1.1f, 0.315f * breathe, b.bh * 1.12f, c.base, bodySkin(c), c.accent, c.light, 0f, 0.1f, 1f, 0.78f)
        for (k in intArrayOf(-1, 1)) {
            r.part(Shape.BALL, k * b.bw * 0.86f, 0.13f, 0.02f, 0.105f, 0.125f, 0.15f, c.base)
            r.part(Shape.BALL, k * b.bw * 0.95f, 0.05f, 0.17f, 0.07f, 0.05f, 0.11f, sock(s, c))
        }
        val wave = raise(sim, 1)
        for (k in intArrayOf(-1, 1)) r.group {
            val up = raise(sim, k)
            move(k * (0.09f + up * 0.08f), 0.29f + up * 0.06f, 0.16f + up * 0.04f)
            turnZ(k * up * 32f); turnX(-up * (118f + sin(t * 18f) * 12f))
            leg(this, 0f, 0f, 0f, 0.29f, 4f, s, b, c)
        }
        r.group {
            move(0f, 0.74f + (breathe - 1f), 0.05f)
            turnZ(when { dizzy -> sin(t * 7f) * 14f; petted -> sin(t * 5f) * 8f; tap -> wave * 9f; else -> sin(t * 0.7f) * 2.5f })
            head(this, s, b, c, when { dizzy -> Eyes.DIZZY; petted || tap || sim.showing -> Eyes.HAPPY; else -> blink(t) }, t)
        }
    }

    private fun sleeping(r: Rig, s: Species, b: Build, c: Coat, t: Float) {
        val breathe = 1f + sin(t * 1.6f) * 0.03f
        r.part(Shape.BALL, 0f, 0.19f * breathe, -0.08f, b.bw * 1.35f, 0.20f * breathe, b.bl * 1.12f, c.base, bodySkin(c), c.accent, c.light, 0f, -1f, 0.3f, 0.8f)
        for (k in intArrayOf(-1, 1)) r.part(Shape.BALL, k * 0.15f, 0.045f, 0.36f, 0.07f, 0.048f, 0.12f, sock(s, c))
        if (s == Species.MOUSE) r.string(30, { 0.026f - 0.012f * it }, { c.accent }) { u -> val a = 3.0f - 2.3f * u; Triple(sin(a) * b.bw * 1.75f, 0.03f, cos(a) * b.bl * 1.35f - 0.04f) }
        if (s == Species.CAT || s == Species.RACCOON || s == Species.DOG) r.string(
            24, { if (s == Species.RACCOON) 0.085f - 0.03f * it else 0.05f },
            { i -> if (s == Species.RACCOON && i % 7 > 3) c.accent else c.base },
        ) { u -> val a = 2.9f - 1.9f * u; Triple(sin(a) * b.bw * 1.45f, 0.07f, cos(a) * b.bl * 1.15f - 0.06f) }
        r.group {
            move(0f, 0.27f, 0.24f); turnZ(7f); turnX(8f); scale(0.95f)
            head(this, s, b, c, Eyes.CLOSED, t)
        }
    }

    private fun held(r: Rig, s: Species, b: Build, c: Coat, t: Float) {
        val sw = sin(t * 5f)
        r.move(0f, 0.95f, 0f); r.turnZ(sw * 5f); r.move(0f, -0.95f, 0f)
        tail(r, s, c, 0f, 0.2f, -b.bh * 0.8f, t, 0.5f)
        r.part(Shape.BALL, 0f, 0.38f, 0f, b.bw * 0.98f, 0.30f, b.bh, c.base, bodySkin(c), c.accent, c.light, 0f, 0f, 1f, 0.72f)
        leg(r, -0.11f, 0.2f, 0.05f, 0.2f, 12f + sw * 14f, s, b, c); leg(r, 0.11f, 0.2f, 0.05f, 0.2f, 12f - sw * 14f, s, b, c)
        leg(r, -0.16f, 0.5f, 0.13f, 0.2f, 42f + sw * 8f, s, b, c); leg(r, 0.16f, 0.5f, 0.13f, 0.2f, 42f - sw * 8f, s, b, c)
        r.group { move(0f, 0.8f, 0.04f); head(this, s, b, c, Eyes.WIDE, t) }
    }

    private fun tail(r: Rig, s: Species, c: Coat, x: Float, y: Float, z: Float, t: Float, excite: Float) {
        val e = min(excite, 1f)
        val w = sin(t * (2f + 11f * e)) * (0.05f + 0.07f * e)
        when (s) {
            Species.CAT -> r.string(28, { 0.045f - 0.008f * it }, { if (c.mark == Mark.STRIPES && it % 7 > 4) c.accent else c.base }) { u ->
                Triple(x + w * u * 1.6f + 0.05f * sin(u * 3f), y + 0.36f * u * u + 0.05f * u, z - 0.20f * sin(u * 2.4f))
            }
            Species.DOG -> r.string(16, { 0.058f - 0.018f * it }, { if (it > 11) c.light else c.base }) { u ->
                Triple(x + w * 2f * u, y + 0.24f * u, z - 0.13f * u + 0.05f * u * u)
            }
            Species.RACCOON -> r.string(24, { 0.075f + 0.045f * sin(it * 2.7f) - 0.02f * it }, { if (it % 7 > 3 || it > 21) c.accent else c.base }) { u ->
                Triple(x + w * u, y + 0.30f * u * u + 0.02f, z - 0.27f * sin(u * 2f))
            }
            Species.PIG -> r.string(36, { 0.022f }, { shade(c.base, 0.9f) }) { u ->
                Triple(x + sin(u * 9f) * 0.045f, y + 0.02f + cos(u * 9f) * 0.045f, z - 0.02f - 0.11f * u + w * 0.1f)
            }
            Species.RABBIT -> r.ball(x + w * 0.3f, y, z - 0.02f, 0.095f, c.light)
            // Đuôi mảnh, dài, cong vút lên như dấu hỏi.
            Species.MOUSE -> r.string(34, { 0.030f - 0.014f * it }, { c.accent }) { u ->
                Triple(x + 0.10f * u + 0.17f * sin(u * 3.6f) + w * 1.5f * u, y - 0.02f + 0.46f * u * u, z - 0.24f * sin(u * 2.1f))
            }
            else -> r.ball(x, y - 0.03f, z + 0.01f, 0.05f, c.base)
        }
    }

    private fun blink(t: Float) = if (t % 3.7f < 0.14f) Eyes.CLOSED else Eyes.OPEN

    /** Đầu có tâm ở gốc tọa độ hiện tại. */
    private fun head(r: Rig, s: Species, b: Build, c: Coat, eyes: Eyes, t: Float) {
        val skin = when {
            s == Species.RACCOON -> Skin.BANDIT
            c.mark == Mark.STRIPES -> Skin.HEAD_STRIPES
            c.mark == Mark.PATCHES || c.mark == Mark.SPOTS -> Skin.EYE_PATCH
            else -> Skin.PLAIN
        }
        r.part(Shape.BALL, 0f, 0f, 0f, b.hw, b.hh, b.hd, c.base, skin, c.accent, c.light)
        ears(r, s, b, c, t)
        r.group { move(0f, b.hh * 0.86f, 0.01f); if (s == Species.RABBIT || s == Species.MOUSE) scale(0.82f) else if (s == Species.CAPYBARA) scale(0.85f); turnX(-5f); Scenery.hat(this, hat, t) }
        when (s) {
            Species.CAPYBARA -> {
                r.part(Shape.BALL, 0f, -0.05f, 0.17f, 0.195f, 0.165f, 0.20f, c.base, under = c.light, dx = 0f, dy = -0.2f, dz = 1f, cut = 0.55f)
                for (k in intArrayOf(-1, 1)) r.part(Shape.BALL, k * 0.055f, 0.01f, 0.352f, 0.022f, 0.028f, 0.014f, DARK)
                mouth(r, -0.105f, 0.338f, 0.045f, c)
            }
            Species.PIG -> {
                r.group { move(0f, -0.055f, 0.27f); turnX(84f); part(Shape.TUBE, 0f, 0.02f, 0f, 0.105f, 0.062f, 0.082f, shade(c.accent.takeIf { c.mark == Mark.NONE } ?: 0xFFEFA0A6.toInt(), 1.02f)) }
                for (k in intArrayOf(-1, 1)) r.part(Shape.BALL, k * 0.038f, -0.048f, 0.352f, 0.017f, 0.028f, 0.012f, c.ink)
                mouth(r, -0.158f, 0.235f, 0.04f, c)
            }
            else -> {
                val dog = s == Species.DOG
                val pz = if (dog) 0.245f else 0.235f
                for (k in intArrayOf(-1, 1)) r.part(Shape.BALL, k * 0.048f, -0.085f, pz, if (dog) 0.085f else 0.07f, 0.06f, if (dog) 0.10f else 0.07f, c.light)
                r.part(Shape.BALL, 0f, -0.135f, pz - 0.015f, 0.055f, 0.04f, 0.06f, c.light)
                r.part(Shape.BALL, 0f, -0.045f, pz + (if (dog) 0.092f else 0.062f), if (dog) 0.046f else 0.030f, if (dog) 0.034f else 0.022f, 0.026f,
                    if (s == Species.CAT || s == Species.RABBIT) 0xFFE58583.toInt() else if (s == Species.MOUSE) 0xFFF27D93.toInt() else DARK, gloss = 0.3f)
                mouth(r, -0.098f, pz + (if (dog) 0.088f else 0.066f), 0.032f, c)
                if (s == Species.RABBIT || s == Species.MOUSE) for (k in intArrayOf(-1, 1)) r.part(Shape.BALL, k * 0.0155f, -0.128f, pz + 0.050f, 0.0155f, 0.028f, 0.012f, WHITE, gloss = 0.2f)
                if (dog && eyes == Eyes.HAPPY) r.part(Shape.BALL, 0f, -0.15f, pz + 0.05f, 0.034f, 0.05f, 0.02f, 0xFFF08A8A.toInt())
                if (s == Species.CAT || s == Species.MOUSE) for (k in intArrayOf(-1, 1)) for (j in 0..1) r.group {
                    move(k * 0.10f, -0.075f - j * 0.032f, pz + 0.035f); turnZ(k * (6f - 14f * j)); turnY(k * -22f)
                    part(Shape.BALL, k * 0.07f, 0f, 0f, 0.07f, 0.0045f, 0.0045f, shade(c.light, 0.86f))
                }
            }
        }
        val capy = s == Species.CAPYBARA
        val a = if (capy) 44f else 25f
        for (k in intArrayOf(-1, 1)) {
            eye(r, k, b, k * a, if (capy) 20f else 4f, eyes, s, c)
            onFace(r, b, k * (a + 14f), if (capy) -8f else -16f) { part(Shape.BALL, 0f, 0f, 0f, 0.05f, 0.032f, 0.008f, mix(c.base.takeIf { s != Species.RACCOON } ?: c.light, 0xFFF47C86.toInt(), 0.5f)) }
        }
    }

    /** Đặt vật lên mặt đầu theo hai góc, đã quay sẵn cho áp vào bề mặt. */
    private inline fun onFace(r: Rig, b: Build, yaw: Float, pitch: Float, block: Rig.() -> Unit) = r.group {
        val y = yaw * 0.017453293f; val p = pitch * 0.017453293f
        val dx = sin(y) * cos(p); val dy = sin(p); val dz = cos(y) * cos(p)
        move(dx * b.hw, dy * b.hh, dz * b.hd)
        turnY(yaw); turnX(-pitch); block()
    }

    private fun eye(r: Rig, side: Int, b: Build, yaw: Float, pitch: Float, mode: Eyes, s: Species, c: Coat) = onFace(r, b, yaw, pitch) {
        val k = if (s == Species.CAPYBARA) 0.72f else 1f
        val line = if (s == Species.RACCOON || luma(c.base) < 90) c.light else c.ink
        when (mode) {
            Eyes.OPEN, Eyes.WIDE -> {
                val q = k * if (mode == Eyes.WIDE) 1.28f else 1.15f
                part(Shape.BALL, 0f, 0f, -0.004f, 0.069f * q, 0.080f * q, 0.030f, 0xFFFDFBF8.toInt(), gloss = 0.16f)
                pupil(this, -side * 0.010f * q, 0f, 0.020f, q, iris(s, c))
            }
            else -> expression(this, mode, line, k)
        }
    }

    private fun expression(r: Rig, mode: Eyes, line: Int, k: Float) {
        if (mode == Eyes.DIZZY) for (d in intArrayOf(-1, 1)) r.group {
            turnZ(45f * d); part(Shape.BALL, 0f, 0f, 0.012f, 0.055f * k, 0.013f, 0.013f, line)
        } else {
            val up = if (mode == Eyes.HAPPY) 1f else -1f
            r.string(15, { 0.0115f * k }, { line }) { u -> val a = (u - 0.5f) * 2f; Triple(a * 0.05f * k, up * (0.026f - 0.036f * a * a) * k, 0.012f) }
        }
    }

    private fun iris(s: Species, c: Coat) = if (luma(c.eye) > 140) c.eye else when (s) {
        Species.CAT -> 0xFF4DB06A.toInt()
        Species.DOG, Species.CAPYBARA -> 0xFF9A5B2C.toInt()
        Species.RACCOON -> 0xFFD08A2C.toInt()
        Species.CHICKEN -> 0xFFB5622A.toInt()
        Species.RABBIT -> 0xFFA9506A.toInt()
        Species.MOUSE -> 0xFF6A4A9C.toInt()
        Species.BIRD, Species.DUCK -> 0xFF4E6FD6.toInt()
        else -> 0xFF2E9BDC.toInt()
    }

    /** Mống mắt có viền đậm, con ngươi và hai đốm sáng. */
    private fun pupil(r: Rig, x: Float, y: Float, z: Float, q: Float, iris: Int) {
        r.part(Shape.BALL, x, y, z, 0.050f * q, 0.057f * q, 0.016f, shade(iris, 0.45f), gloss = 0f)
        r.part(Shape.BALL, x, y - 0.002f, z + 0.005f, 0.043f * q, 0.050f * q, 0.016f, iris, Skin.SOFT, under = mix(iris, WHITE, 0.45f), cut = 0.3f, gloss = 0f)
        r.part(Shape.BALL, x, y + 0.002f, z + 0.011f, 0.028f * q, 0.035f * q, 0.015f, 0xFF17131A.toInt(), gloss = 0f)
        r.part(Shape.BALL, x - 0.014f * q, y + 0.021f * q, z + 0.024f, 0.015f * q, 0.017f * q, 0.008f, WHITE, Skin.GLOW)
        r.part(Shape.BALL, x + 0.017f * q, y - 0.020f * q, z + 0.022f, 0.007f * q, 0.008f * q, 0.006f, WHITE, Skin.GLOW)
    }

    private fun mouth(r: Rig, y: Float, z: Float, w: Float, c: Coat) {
        val ink = if (luma(c.light) < 130) shade(c.light, 0.35f) else c.ink
        for (k in intArrayOf(-1, 1)) r.string(9, { 0.0075f }, { ink }) { u ->
            Triple(k * w * u, y - sin(u * PI.toFloat()) * w * 0.5f, z - w * u * 0.35f + 0.004f)
        }
    }

    private fun ears(r: Rig, s: Species, b: Build, c: Coat, t: Float) {
        val twitch = if (t % 5f < 0.18f) 10f else 0f
        for (k in intArrayOf(-1, 1)) r.group {
            val tw = if (k > 0) twitch else 0f
            when (s) {
                Species.CAT -> {
                    move(k * 0.195f, b.hh * 0.80f, 0.01f); turnZ(k * -(20f + tw)); turnY(k * 12f)
                    part(Shape.CONE, 0f, 0.07f, 0f, 0.115f, 0.15f, 0.062f, if (c.mark == Mark.PATCHES && k < 0) c.accent else c.base)
                    part(Shape.CONE, 0f, 0.055f, 0.028f, 0.075f, 0.105f, 0.042f, 0xFFF3A9A8.toInt())
                }
                Species.DOG -> {
                    move(k * b.hw * 0.80f, b.hh * 0.62f, 0.01f); turnZ(k * (16f + tw + sin(t * 2f) * 2f))
                    part(Shape.BALL, k * 0.03f, -0.13f, 0f, 0.062f, 0.19f, 0.115f, c.accent)
                }
                Species.PIG -> {
                    move(k * 0.18f, b.hh * 0.82f, 0.05f); turnZ(k * -(30f + tw)); turnX(28f)
                    part(Shape.CONE, 0f, 0.06f, 0f, 0.10f, 0.12f, 0.04f, shade(c.base, 0.94f))
                    part(Shape.CONE, 0f, 0.05f, 0.018f, 0.066f, 0.085f, 0.03f, 0xFFF09AA2.toInt())
                }
                Species.RABBIT -> {
                    // Tai dài đung đưa; giống tai cụp thì rủ xuống hai bên.
                    val lop = c.label == "Tai cụp"
                    if (lop) { move(k * b.hw * 0.66f, b.hh * 0.70f, -0.01f); turnZ(k * -(152f + sin(t * 1.8f) * 3f - tw)); turnY(k * -14f) }
                    else { move(k * 0.115f, b.hh * 0.78f, -0.03f); turnZ(k * -(9f + tw + sin(t * 1.6f + k) * 2.5f)); turnX(-7f) }
                    part(Shape.BALL, 0f, 0.20f, 0f, 0.075f, 0.24f, 0.048f, c.base)
                    part(Shape.BALL, 0f, 0.20f, if (lop) -0.020f else 0.022f, 0.044f, 0.185f, 0.032f, c.accent)
                }
                Species.MOUSE -> {
                    // Tai tròn mỏng như chiếc lá, vểnh ra hai bên, lòng tai hồng.
                    move(k * 0.225f, b.hh * 0.66f, -0.04f); turnZ(k * -(34f + tw)); turnY(k * -10f)
                    part(Shape.BALL, 0f, 0.115f, 0f, 0.150f, 0.158f, 0.040f, c.base)
                    part(Shape.BALL, 0f, 0.112f, 0.024f, 0.108f, 0.116f, 0.026f, c.accent, Skin.SOFT, under = mix(c.accent, WHITE, 0.45f), dy = -1f, cut = 0.2f)
                }
                Species.CAPYBARA -> {
                    move(k * 0.165f, b.hh * 0.84f, -0.09f); turnZ(k * -(24f + tw))
                    part(Shape.BALL, 0f, 0.02f, 0f, 0.055f, 0.065f, 0.032f, shade(c.base, 0.85f))
                    part(Shape.BALL, 0f, 0.018f, 0.018f, 0.032f, 0.04f, 0.02f, shade(c.base, 0.62f))
                }
                else -> {
                    move(k * 0.215f, b.hh * 0.80f, -0.01f); turnZ(k * -(24f + tw))
                    part(Shape.BALL, 0f, 0.035f, 0f, 0.092f, 0.10f, 0.05f, c.accent)
                    part(Shape.BALL, 0f, 0.03f, 0.028f, 0.056f, 0.064f, 0.032f, c.light)
                }
            }
        }
    }

    private fun penguin(r: Rig, sim: PetSim, c: Coat, t: Float) {
        var flap = 10f + sin(t * 2f) * 4f
        var eyes = blink(t)
        var feet = true
        var nod = 0f
        var stepL = 0f; var stepR = 0f
        when (sim.act) {
            Act.WALK, Act.POUNCE -> {
                val p = sim.stride * 11f
                if (sim.speed > sim.species.run * 0.45f) {
                    // Đi nhanh thì nằm trượt trên bụng.
                    r.move(0f, 0.27f, -0.48f); r.turnX(76f); nod = -64f
                    flap = 48f + sin(t * 20f) * 10f; feet = false
                } else {
                    r.turnZ(sin(p) * 9f); flap = 32f
                    stepL = max(0f, sin(p)) * 0.07f; stepR = max(0f, -sin(p)) * 0.07f
                }
            }
            Act.TAP -> { flap = 65f + sin(sim.actTime * 22f) * 32f; eyes = Eyes.HAPPY }
            Act.PRESS -> { flap = 115f; r.turnX(-12f) }
            Act.EAT -> { r.turnX(14f + 9f * sin(t * 9f)); eyes = Eyes.HAPPY }
            Act.PETTED -> { r.turnZ(sin(t * 5f) * 7f); flap = 42f; eyes = Eyes.HAPPY }
            Act.DIZZY -> { r.turnZ(sin(t * 7f) * 11f); flap = 62f; eyes = Eyes.DIZZY }
            Act.HELD -> { r.turnZ(sin(t * 5f) * 6f); flap = 78f + sin(t * 18f) * 30f; eyes = Eyes.WIDE }
            in SHOWING -> { flap = 62f + sin(sim.actTime * 18f) * 34f; eyes = Eyes.HAPPY }
            Act.SLEEP -> { r.scale(1.08f, 0.86f + sin(t * 1.6f) * 0.015f, 1.08f); flap = 5f; eyes = Eyes.CLOSED }
            else -> Unit
        }
        for (k in intArrayOf(-1, 1)) {
            val up = if (k < 0) stepL else stepR
            if (feet) r.part(Shape.BALL, k * 0.12f, 0.03f + up, 0.13f, 0.09f, 0.035f, 0.13f, c.accent)
            r.group {
                move(k * 0.25f, 0.56f, 0f); turnZ(k * flap)
                part(Shape.BALL, k * 0.03f, -0.17f, 0f, 0.05f, 0.20f, 0.10f, shade(c.base, 0.92f))
            }
        }
        r.part(Shape.BALL, 0f, 0.39f, 0f, 0.31f, 0.38f, 0.28f, c.base, under = c.light, dx = 0f, dy = -0.08f, dz = 1f, cut = 0.52f)
        r.part(Shape.CONE, 0f, 0.12f, -0.27f, 0.09f, 0.05f, 0.09f, c.base)
        r.group {
            move(0f, 0.79f, 0.03f); turnX(nod)
            val b = Build(0f, 0f, 0f, 0.285f, 0.255f, 0.255f, 0f)
            part(Shape.BALL, 0f, 0f, 0f, b.hw, b.hh, b.hd, c.base)
            group { move(0f, b.hh * 0.86f, 0f); turnX(-5f); Scenery.hat(this, hat, t) }
            // Mặt trắng gồm hai mảng tròn, tạo thành hình trái tim.
            for (k in intArrayOf(-1, 1)) onFace(this, b, k * 24f, -6f) { part(Shape.BALL, 0f, 0f, -0.035f, 0.125f, 0.135f, 0.05f, c.light) }
            group { move(0f, -0.055f, 0.255f); turnX(96f); part(Shape.CONE, 0f, 0.02f, 0f, 0.06f, 0.055f, 0.034f, c.accent) }
            for (k in intArrayOf(-1, 1)) {
                onFace(this, b, k * 25f, 2f) { move(0f, 0f, 0.012f); group { eyeOnWhite(this, eyes, c) } }
                onFace(this, b, k * 40f, -19f) { part(Shape.BALL, 0f, 0f, 0.008f, 0.042f, 0.027f, 0.01f, 0xFFF9BBBB.toInt()) }
            }
        }
    }

    // ---- Cua ----

    private fun crab(r: Rig, sim: PetSim, c: Coat, t: Float) {
        val moving = sim.speed > 0f
        val p = sim.stride * 15f
        val act = sim.act
        val asleep = act == Act.SLEEP
        val eyes = when (act) {
            Act.SLEEP -> Eyes.CLOSED; Act.DIZZY -> Eyes.DIZZY; Act.HELD -> Eyes.WIDE
            Act.TAP, Act.PETTED, Act.EAT, in SHOWING -> Eyes.HAPPY; else -> blink(t)
        }
        val y = when { asleep -> 0.25f; act == Act.HELD -> 0.46f; else -> 0.35f + (if (moving) abs(sin(p)) * 0.035f else sin(t * 2.2f) * 0.006f) }
        when (act) { Act.PETTED -> r.turnZ(sin(t * 5f) * 5f); Act.DIZZY -> r.turnZ(sin(t * 7f) * 9f); Act.HELD -> r.turnZ(sin(t * 5f) * 6f); else -> if (moving) r.turnZ(sin(p) * 3f) }
        // Ba đôi chân, mỗi chân cong vòng xuống đất.
        for (k in intArrayOf(-1, 1)) for (i in 0..2) {
            val ph = if (moving) sin(p + i * 2.1f + if (k > 0) PI.toFloat() else 0f) else 0f
            val spread = -0.17f + i * 0.13f
            val foot = if (act == Act.HELD) 0.12f + sin(t * 9f + i) * 0.03f else 0.02f + max(0f, ph) * 0.08f
            r.string(20, { 0.047f - 0.014f * it }, { if (it > 13) shade(c.base, 0.82f) else c.base }) { step ->
                // Đoạn gần bàn chân dốc hơn nên chia dày hơn, kẻo chân cua rời thành từng hạt.
                val u = if (step < 0.3f) step * 1.45f else 0.435f + (step - 0.3f) * 0.8071f
                Triple(k * (0.28f + 0.22f * sin(u * 1.9f) + ph * 0.05f * u), y + 0.02f + (foot - y) * u * u + 0.10f * sin(u * PI.toFloat()), spread * (1f + 0.7f * u) - 0.03f)
            }
        }
        // Mai cua tròn dẹt, chuyển từ màu đậm trên lưng sang màu sáng phía trước.
        r.part(Shape.BALL, 0f, y - 0.045f, 0.01f, 0.335f, 0.20f, 0.275f, mix(c.light, c.accent, 0.35f), Skin.SOFT, under = c.light, dy = -0.3f, dz = 0.9f, cut = 0.2f)
        r.part(Shape.BALL, 0f, y + 0.025f, 0f, 0.375f, 0.225f, 0.29f, c.base, Skin.SOFT, under = c.accent, dy = -0.15f, dz = 0.99f, cut = 0.62f, gloss = 0.12f)
        for ((x, up, s) in listOf(Triple(-0.20f, 0.72f, 0.020f), Triple(-0.09f, 0.86f, 0.014f), Triple(0.13f, 0.80f, 0.021f), Triple(0.23f, 0.62f, 0.014f), Triple(0.02f, 0.66f, 0.016f), Triple(-0.27f, 0.45f, 0.013f))) {
            val nx = x / 0.375f; val z = kotlin.math.sqrt(max(0f, 1f - nx * nx - up * up))
            r.part(Shape.BALL, x, y + 0.025f + up * 0.225f, z * 0.29f, s, s * 0.6f, s, mix(c.accent, c.light, 0.4f))
        }
        // Miệng cười.
        r.string(25, { 0.0125f }, { c.ink }) { u ->
            val a = (u - 0.5f) * 2f
            val x = a * 0.19f; val h = -0.075f + 0.065f * a * a
            // Bám theo mặt cong của mai và bụng, chỗ nào nhô ra hơn thì lấy.
            val shell = 0.29f * kotlin.math.sqrt(max(0f, 1f - (x / 0.375f) * (x / 0.375f) - ((h - 0.025f) / 0.225f) * ((h - 0.025f) / 0.225f)))
            val belly = 0.01f + 0.275f * kotlin.math.sqrt(max(0f, 1f - (x / 0.335f) * (x / 0.335f) - ((h + 0.045f) / 0.20f) * ((h + 0.045f) / 0.20f)))
            Triple(x, y + h, max(shell, belly))
        }
        for (k in intArrayOf(-1, 1)) r.part(Shape.BALL, k * 0.235f, y + 0.035f, 0.222f, 0.044f, 0.028f, 0.020f, mix(c.base, 0xFFFF8FA0.toInt(), 0.65f))
        // Mắt trên cuống.
        for (k in intArrayOf(-1, 1)) r.group {
            move(k * 0.155f, y + 0.18f, 0.08f); turnZ(-k * (7f + sin(t * 1.7f + k) * 3f)); if (asleep) turnX(12f)
            val stalk = if (asleep) 0.05f else 0.11f
            part(Shape.TUBE, 0f, stalk * 0.4f, 0f, 0.034f, stalk * 0.62f, 0.034f, c.base)
            move(0f, stalk + 0.12f, 0f); turnZ(k * 7f)
            ball(0f, 0f, 0f, 0.155f, c.base, 0.14f)
            if (eyes == Eyes.OPEN || eyes == Eyes.WIDE) {
                part(Shape.BALL, 0f, 0f, 0.036f, 0.130f, 0.132f, 0.130f, 0xFFFDFBF8.toInt(), gloss = 0.16f)
                pupil(this, -k * 0.014f, 0f, 0.152f, if (eyes == Eyes.WIDE) 1.2f else 1.42f, iris(Species.CRAB, c))
            } else group { move(0f, 0f, 0.146f); scale(1.6f); expression(this, eyes, if (luma(c.base) < 120) c.light else c.ink, 1f) }
            part(Shape.BALL, -k * 0.005f, 0.172f, 0.085f, 0.072f, 0.019f, 0.022f, c.ink)
            // Cua không có đỉnh đầu nên đội mũ trên một bên mắt.
            if (k < 0) group { move(0f, 0.128f, -0.02f); turnZ(8f); scale(0.70f); Scenery.hat(this, hat, t) }
        }
        // Hai càng.
        for (k in intArrayOf(-1, 1)) {
            val raise = when (act) {
                Act.PRESS -> sin(min(sim.actTime / 0.7f, 1f) * PI.toFloat())
                Act.TAP, in SHOWING -> max(0.1f, raise(sim, k))
                Act.HELD -> 0.55f + sin(t * 12f + k) * 0.15f
                Act.EAT -> 0.25f + 0.25f * sin(t * 9f + k * 1.6f)
                Act.PETTED -> 0.35f
                Act.WALK, Act.POUNCE -> 0.42f + 0.1f * sin(p + k)
                else -> 0.03f * sin(t * 2f + k)
            }
            val snap = when (act) { Act.TAP, Act.PRESS, Act.EAT, in SHOWING -> 14f + 14f * sin(t * 22f); Act.SLEEP -> 4f; else -> 17f + 5f * sin(t * 2.4f + k) }
            val cx = k * (0.36f + raise * 0.10f); val cy = (if (asleep) 0.19f else 0.21f) + raise * 0.52f; val cz = 0.31f - raise * 0.08f
            r.string(9, { 0.056f }, { c.base }) { u ->
                Triple(k * 0.29f + (cx - k * 0.29f) * u + k * 0.07f * sin(u * 3.1f), y - 0.02f + (cy - y + 0.02f) * u, 0.13f + (cz - 0.13f) * u)
            }
            r.group {
                move(cx, cy, cz); turnZ(-k * ((if (asleep) 82f else 66f) + raise * 115f)); turnY(-k * 18f)
                // Lòng càng rồi hai ngón cong ôm vào nhau.
                part(Shape.BALL, 0f, 0f, 0f, 0.145f, 0.160f, 0.110f, c.base, Skin.SOFT, under = c.accent, dx = -k * 0.4f, dy = -0.7f, dz = 0.6f, cut = 0.45f, gloss = 0.13f)
                for (f in intArrayOf(-1, 1)) group {
                    move(f * 0.062f, -0.090f, 0f); turnZ(f * snap)
                    string(14, { (if (f == k) 0.082f else 0.066f) * (1f - 0.80f * it * it) }, { if (it > 7) c.light else if (it > 3) mix(c.accent, c.light, 0.5f) else c.accent }) { u ->
                        Triple(f * 0.062f * sin(u * PI.toFloat()), -0.185f * u, 0f)
                    }
                }
            }
        }
    }

    // ---- Vịt và chim ----

    private fun fowl(r: Rig, sim: PetSim, c: Coat, t: Float) {
        val duck = sim.species == Species.DUCK
        val act = sim.act
        val fast = sim.speed / sim.species.run
        val p = sim.stride * if (duck) 12f else 9f
        val moving = sim.speed > 0f
        val hen = sim.species == Species.CHICKEN
        val flying = !duck && !hen && fast > 0.28f || act == Act.PRESS
        val eyes = when (act) {
            Act.SLEEP -> Eyes.CLOSED; Act.DIZZY -> Eyes.DIZZY; Act.HELD -> Eyes.WIDE
            Act.TAP, Act.PETTED, Act.EAT, in SHOWING -> Eyes.HAPPY; else -> blink(t)
        }
        val asleep = act == Act.SLEEP
        val hop = if (moving && !duck && !hen && !flying) abs(sin(p)) * 0.10f else 0f
        val flap = when {
            flying -> 70f + 55f * sin(t * 30f)
            act == Act.HELD -> 62f + 34f * sin(t * 22f)
            act == Act.TAP || sim.showing -> 48f + 40f * sin(sim.actTime * 20f)
            act == Act.DIZZY || act == Act.PETTED -> 30f
            (duck || hen) && fast > 0.35f -> 42f + 30f * sin(t * 24f)
            else -> 6f + 3f * sin(t * 2f)
        }
        when (act) {
            Act.PETTED -> r.turnZ(sin(t * 5f) * 6f); Act.DIZZY -> r.turnZ(sin(t * 7f) * 11f); Act.HELD -> r.turnZ(sin(t * 5f) * 6f)
            else -> if (moving && (duck || hen)) r.turnZ(sin(p) * if (duck) 8f else 4f)
        }
        val base = if (asleep) -0.13f else hop + if (flying) 0.13f + 0.03f * sin(t * 9f) else 0f
        // Chân.
        if (!asleep) for (k in intArrayOf(-1, 1)) {
            val step = if (moving && !flying) sin(p + if (k > 0) PI.toFloat() else 0f) else 0f
            val fz = if (flying) -0.16f else 0.04f + step * (if (duck || hen) 0.09f else 0.02f)
            val fy = base + max(0f, step) * 0.05f + if (flying) 0.05f else 0f
            r.string(18, { 0.024f }, { c.accent }) { u -> Triple(k * 0.095f, base + 0.19f + (fy + 0.03f - base - 0.19f) * u, 0.01f + (fz - 0.01f) * u) }
            if (duck) for (q in -1..1) r.group { move(k * 0.095f, fy + 0.022f, fz); turnY(q * 26f); part(Shape.BALL, 0f, 0f, 0.055f, 0.040f, 0.020f, 0.085f, c.accent) }
            else for (q in -1..1) r.group { move(k * 0.095f, fy + 0.016f, fz); turnY(q * 34f); part(Shape.BALL, 0f, 0f, 0.04f, 0.016f, 0.015f, 0.055f, c.accent) }
        }
        val dip = if (act == Act.EAT) 0.5f + 0.5f * sin(t * 9f) else 0f
        r.move(0f, base, 0f)
        r.group {
            move(0f, 0.38f, 0f); turnX((if (flying) 26f else 0f) + dip * 14f)
            val under = c.light
            if (duck) {
                part(Shape.BALL, 0f, 0f, -0.04f, 0.265f, 0.225f * (1f + sin(t * 2.2f) * 0.012f), 0.32f, c.base, Skin.SOFT, under = under, dy = -0.8f, dz = 0.5f, cut = 0.45f)
                for (q in 0..2) group { move(0f, 0.09f + q * 0.03f, -0.32f + q * 0.03f); turnX(-38f - q * 14f + sin(t * 6f) * 4f * (if (act == Act.TAP) 3f else 1f)); part(Shape.BALL, 0f, 0f, -0.05f, 0.085f - q * 0.018f, 0.032f, 0.115f, shade(c.base, 1f - q * 0.04f)) }
            } else {
                part(Shape.BALL, 0f, 0.02f, -0.01f, 0.255f, 0.245f * (1f + sin(t * 2.4f) * 0.012f), 0.27f, c.base, under = under, dy = -0.35f, dz = 0.94f, cut = 0.60f)
                // Đuôi gà xòe cao, đuôi chim dài và cụp.
                if (hen) for (q in -2..2) group { move(0f, 0.12f, -0.20f); turnZ(q * 20f); turnX(-34f + sin(t * 4f) * 3f); part(Shape.BALL, 0f, 0.15f, 0f, 0.050f, 0.17f, 0.035f, shade(c.base, if (q % 2 == 0) 0.9f else 0.76f)) }
                else for (q in -1..1) group { move(0f, -0.02f, -0.24f); turnY(q * 15f); turnX(18f + sin(t * 4f) * 3f); part(Shape.BALL, 0f, 0f, -0.13f, 0.045f, 0.022f, 0.17f, shade(c.base, 0.78f)) }
            }
            for (k in intArrayOf(-1, 1)) group {
                // Cánh gồm ba lớp lông xếp so le.
                move(k * 0.235f, 0.07f, -0.02f); turnZ(k * flap)
                for (q in 0..2) part(Shape.BALL, k * 0.015f, -0.10f - q * 0.045f, -0.035f - q * 0.045f, 0.036f - q * 0.005f, 0.135f, 0.125f - q * 0.022f, shade(c.base, 0.95f - q * 0.10f), gloss = 0.1f)
            }
        }
        r.group {
            move(0f, (if (duck) 0.735f else 0.70f) - dip * 0.16f - (if (asleep) 0.05f else 0f), (if (duck) 0.10f else 0.06f) + dip * 0.10f)
            turnX(dip * 26f + if (asleep) 14f else 0f)
            turnZ(if (act == Act.SIT) sin(t * 0.8f) * 4f else 0f)
            val b = Build(0f, 0f, 0f, 0.265f, 0.255f, 0.250f, 0f)
            val mallard = duck && c.mark == Mark.PATCHES
            val face = if (mallard) 0xFF2F9A6A.toInt() else c.base
            if (mallard) part(Shape.TUBE, 0f, -0.19f, -0.01f, 0.175f, 0.035f, 0.175f, WHITE)
            part(Shape.BALL, 0f, 0f, 0f, b.hw, b.hh, b.hd, face, Skin.SOFT, under = if (duck) mix(face, WHITE, 0.25f) else mix(face, c.light, 0.55f), dy = -0.75f, dz = 0.65f, cut = 0.7f, gloss = 0.11f)
            if (hat != Hat.NONE) group { move(0f, b.hh * 0.86f, 0f); turnX(-5f); Scenery.hat(this, hat, t) }
            else if (hen) {
                val red = 0xFFE5362F.toInt(); val small = if (c.label == "Gà con") 0.62f else 1f
                for ((z, h, q) in listOf(Triple(0.10f, 0.225f, 0.055f), Triple(0.01f, 0.265f, 0.070f), Triple(-0.09f, 0.235f, 0.058f))) part(Shape.BALL, 0f, h, z, 0.032f * small, q * small, q * small, red, gloss = 0.14f)
                for (k in intArrayOf(-1, 1)) part(Shape.BALL, k * 0.024f, -0.125f, 0.235f, 0.024f * small, 0.046f * small, 0.018f, red, gloss = 0.14f)
            }
            // Chỏm lông trên đầu.
            else for (q in -1..1) group { move(q * 0.018f, 0.235f, -0.01f); turnZ(q * -26f); turnX(-22f + sin(t * 3f) * 5f); part(Shape.BALL, 0f, 0.055f, 0f, 0.022f, if (duck) 0.062f else 0.085f, 0.022f, face) }
            if (duck) {
                val open = when (act) { Act.TAP, Act.WAVE, Act.DANCE, Act.LAUGH, Act.HELD -> 9f + 9f * sin(t * 20f); Act.EAT -> 8f * dip; else -> 1.5f }
                group { move(0f, -0.045f, 0.215f); turnX(open); part(Shape.BALL, 0f, -0.018f, 0.070f, 0.085f, 0.022f, 0.105f, shade(c.accent, 0.85f)) }
                group { move(0f, -0.030f, 0.215f); turnX(-open * 0.5f); part(Shape.BALL, 0f, 0f, 0.075f, 0.105f, 0.032f, 0.125f, c.accent, gloss = 0.14f); part(Shape.BALL, 0f, 0.022f, 0.035f, 0.055f, 0.034f, 0.07f, c.accent, gloss = 0.14f) }
            } else {
                val open = when (act) { Act.TAP, Act.WAVE, Act.DANCE, Act.LAUGH, Act.HELD -> 12f + 12f * sin(t * 24f); Act.EAT -> 12f * dip; else -> 0f }
                group { move(0f, -0.045f, 0.215f); turnX(96f + open); part(Shape.CONE, 0f, 0.045f, 0f, 0.042f, 0.06f, 0.026f, shade(c.accent, 0.82f)) }
                group { move(0f, -0.025f, 0.225f); turnX(88f - open * 0.4f); part(Shape.CONE, 0f, 0.05f, 0f, 0.052f, 0.08f, 0.036f, c.accent, gloss = 0.14f) }
            }
            for (k in intArrayOf(-1, 1)) {
                onFace(this, b, k * 29f, 9f) { group { scale(1.12f); if (eyes == Eyes.OPEN || eyes == Eyes.WIDE) { part(Shape.BALL, 0f, 0f, -0.004f, 0.069f, 0.080f, 0.030f, 0xFFFDFBF8.toInt(), gloss = 0.16f); pupil(this, -k * 0.010f, 0f, 0.020f, 1f, iris(sim.species, c)) } else expression(this, eyes, if (mallard) WHITE else c.ink, 1f) } }
                onFace(this, b, k * 47f, -15f) { part(Shape.BALL, 0f, 0f, 0f, 0.044f, 0.028f, 0.010f, mix(face, 0xFFFF7F86.toInt(), 0.6f)) }
            }
        }
    }

    private fun eyeOnWhite(r: Rig, mode: Eyes, c: Coat) = eye(r, 0, Build(0f, 0f, 0f, 0f, 0f, 0f, 0f), 0f, 0f, mode, Species.PENGUIN, Coat("", c.light, c.light, c.accent, ink = c.ink))

    // ---- Chuồng ----

    /** [guests] con đang ở trong; đèn sáng khi có khách. */
    fun house(kind: House, guests: Int, t: Float): FloatArray {
        val r = Rig()
        r.part(Shape.DISC, 0f, 0.004f, 0f, 0.80f, 1f, 0.66f, 0, Skin.SHADOW)
        r.turnY(-20f)
        val lamp = if (guests > 0) 0xFFFFD98A.toInt() else 0xFF4A3A38.toInt()
        when (kind) {
            House.NONE -> Unit
            House.BARN -> {
                val red = 0xFFCB5145.toInt(); val cream = 0xFFFFF1DC.toInt(); val roof = 0xFF6D4A3C.toInt()
                r.part(Shape.BOX, 0f, 0.30f, 0f, 0.46f, 0.30f, 0.40f, red, Skin.PLANKS, shade(red, 0.6f))
                r.part(Shape.ROOF, 0f, 0.78f, 0f, 0.46f, 0.18f, 0.40f, red, Skin.PLANKS, shade(red, 0.6f))
                for (k in intArrayOf(-1, 1)) r.group {
                    move(k * 0.27f, 0.80f, 0f); turnZ(k * -38f); part(Shape.BOX, 0f, 0.02f, 0f, 0.37f, 0.035f, 0.50f, roof, Skin.PLANKS, shade(roof, 0.7f))
                }
                door(r, 0.405f, 0.19f, 0.25f, cream, lamp, guests)
                r.part(Shape.BALL, 0f, 0.77f, 0.405f, 0.085f, 0.085f, 0.03f, cream)
                r.part(Shape.BALL, 0f, 0.77f, 0.42f, 0.058f, 0.058f, 0.028f, lamp, if (guests > 0) Skin.GLOW else Skin.PLAIN)
            }
            House.MUSHROOM -> {
                val cap = 0xFFE4574C.toInt(); val stem = 0xFFFFF0DA.toInt()
                r.part(Shape.TUBE, 0f, 0.32f, 0f, 0.37f, 0.32f, 0.35f, stem)
                r.part(Shape.BALL, 0f, 0.66f, 0f, 0.60f, 0.40f, 0.57f, cap, Skin.DOTS, WHITE, 0xFFFFDCC4.toInt(), 0f, -1f, 0f, 0.35f)
                door(r, 0.335f, 0.16f, 0.21f, 0xFFA9714B.toInt(), lamp, guests)
                r.group {
                    move(0.30f, 0.98f, -0.1f)
                    part(Shape.TUBE, 0f, 0f, 0f, 0.06f, 0.11f, 0.06f, 0xFFA9714B.toInt())
                    if (guests > 0) for (i in 0..2) { val f = (t * 0.3f + i / 3f) % 1f; ball(sin(f * 5f) * 0.04f, 0.14f + f * 0.25f, 0f, 0.045f * (1f - f) + 0.012f, 0xFFF4F1EC.toInt()) }
                }
            }
            House.IGLOO -> {
                val snow = 0xFFEAF4FB.toInt()
                r.part(Shape.BALL, 0f, 0.05f, 0f, 0.62f, 0.72f, 0.56f, snow, Skin.BRICKS, 0xFFB7D3E6.toInt())
                r.group { move(0f, 0.20f, 0.46f); turnX(90f); part(Shape.TUBE, 0f, 0.02f, 0f, 0.29f, 0.20f, 0.27f, 0xFFD9EAF5.toInt()) }
                r.part(Shape.BALL, 0f, 0.17f, 0.665f, 0.19f, 0.19f, 0.02f, lamp, if (guests > 0) Skin.GLOW else Skin.PLAIN)
                peek(r, 0.67f, guests)
            }
        }
        return r.scene()
    }

    private fun door(r: Rig, z: Float, w: Float, h: Float, frame: Int, hole: Int, guests: Int) {
        r.part(Shape.BALL, 0f, h * 0.95f, z, w * 1.18f, h * 1.12f, 0.03f, frame)
        r.part(Shape.BALL, 0f, h * 0.90f, z + 0.014f, w * 0.94f, h * 0.95f, 0.028f, hole, if (guests > 0) Skin.GLOW else Skin.PLAIN)
        peek(r, z + 0.03f, guests)
    }

    /** Vài đôi mắt nhắm ngủ sau cửa. */
    private fun peek(r: Rig, z: Float, guests: Int) {
        for (g in 0 until min(guests, 2)) for (k in intArrayOf(-1, 1)) r.string(9, { 0.010f }, { DARK }) { u ->
            val a = (u - 0.5f) * 2f
            Triple(k * 0.055f + a * 0.032f + (if (guests > 1) (g - 0.5f) * 0.10f else 0f), 0.17f + g * 0.12f - 0.02f * (1f - a * a), z)
        }
    }

    // ---- Đồ chơi và đồ dụ ----

    fun toy(kind: Toy, spin: Float): FloatArray {
        val r = Rig()
        r.part(Shape.DISC, 0f, 0f, 0f, 0.42f, 1f, 0.34f, 0, Skin.SHADOW)
        r.move(0f, 0.38f, 0f); r.turnZ(-spin * 57.3f); r.turnX(24f)
        if (kind == Toy.BALL) {
            r.part(Shape.BALL, 0f, 0f, 0f, 0.38f, 0.38f, 0.38f, 0xFFE9573F.toInt(), gloss = 0.3f)
            r.part(Shape.TUBE, 0f, 0f, 0f, 0.388f, 0.09f, 0.388f, 0xFFFFF1DC.toInt(), gloss = 0.3f)
        } else r.part(Shape.BALL, 0f, 0f, 0f, 0.38f, 0.38f, 0.38f, 0xFF6E9FD8.toInt(), Skin.YARN, 0xFFB9D3F0.toInt())
        return r.scene()
    }

    /** Thời tiết bao quanh một con vật; [k] từ 0 đến 1 là độ rõ. */
    /** Thỏi vàng và đồng tiền quanh chân, vài đồng bay vòng quanh. */
    private fun fortune(r: Rig, t: Float) {
        for (k in intArrayOf(-1, 1)) r.group { move(k * 0.50f, 0.02f, 0.20f); turnY(k * -20f); Scenery.ingot(this, 0.13f) }
        for (i in 0..5) r.group {
            val a = t * 0.9f + i * PI.toFloat() / 3f
            move(cos(a) * 0.62f, 0.45f + 0.28f * sin(t * 1.3f + i * 1.9f), sin(a) * 0.5f); turnY(sin(t * 2.4f + i) * 58f)
            Scenery.coin(this, 0.062f)
        }
    }

    fun weather(kind: Weather, k: Float, t: Float): FloatArray {
        val r = Rig()
        if (k > 0f) when (kind) {
            Weather.NONE -> Unit
            Weather.LEAVES -> for (i in 0..7) {
                val seed = i * 0.618f % 1f
                val f = (t * (0.20f + 0.05f * seed) + i / 8f) % 1f
                val a = i * 2.4f + t * 0.5f
                // Nhỏ dần ở hai đầu để lá không hiện ra hay mất đi đột ngột.
                val s = k * min(1f, min(f, 1f - f) * 7f) * (0.85f + 0.35f * seed)
                if (s > 0.02f) r.group {
                    move(cos(a) * 0.56f + sin(t * 1.8f + i) * 0.10f, 1.24f - 1.20f * f, sin(a) * 0.45f)
                    turnZ(sin(t * 2.1f + i * 1.7f) * 50f + i * 40f); turnY(sin(t * 1.6f + i) * 55f); scale(s)
                    val c = LEAF[i % LEAF.size]
                    part(Shape.BALL, 0f, 0f, 0f, 0.075f, 0.042f, 0.012f, c, Skin.SOFT, under = mix(c, WHITE, 0.35f), cut = 0.4f)
                    part(Shape.BALL, 0.02f, 0f, 0.008f, 0.085f, 0.006f, 0.008f, shade(c, 0.62f))
                }
            }
            Weather.WIND -> {
                for (i in 0..3) {
                    val f = (t * (0.42f + 0.07f * i) + i * 0.29f) % 1f
                    val s = k * min(1f, min(f, 1f - f) * 5f)
                    val y = 0.24f + 0.27f * i; val z = if (i % 2 == 0) 0.42f else -0.42f
                    val head = -1.05f + 1.75f * f
                    // Luồng gió uốn lượn, cuối cuộn tròn lại.
                    if (s > 0.02f) r.string(80, { u -> 0.017f * s * sin((0.06f + 0.88f * u) * PI.toFloat()) }, { if (it > 52) 0xFFF4FBFF.toInt() else 0xFFA9D3EA.toInt() }) { u ->
                        val c = max(0f, u - 0.62f) / 0.38f * 5.2f
                        if (u < 0.62f) Triple(head + u * 0.72f, y + sin(u * 6f + t * 3f) * 0.022f * (1f - u / 0.62f), z)
                        else Triple(head + 0.446f + sin(c) * 0.085f, y + (1f - cos(c)) * 0.085f, z)
                    }
                }
                for (i in 0..1) {
                    val f = (t * 0.55f + i * 0.5f) % 1f
                    val s = k * min(1f, min(f, 1f - f) * 6f)
                    if (s > 0.02f) r.group { move(-0.75f + 1.5f * f, 0.35f + 0.45f * i + sin(t * 5f + i) * 0.08f, 0.48f); turnZ(t * 260f); turnY(t * 190f); part(Shape.BALL, 0f, 0f, 0f, 0.058f * s, 0.034f * s, 0.012f * s, LEAF[3 + i]) }
                }
            }
            Weather.RAIN -> {
                r.group {
                    // Đám mây nhỏ trôi theo trên đầu.
                    move(sin(t * 0.8f) * 0.04f, 1.17f, 0f); scale(0.35f + 0.65f * k)
                    val c = 0xFFC3D0DE.toInt()
                    for ((x, y, q) in CLOUD) part(Shape.BALL, x, y, 0f, q * k, q * 0.82f * k, q * k, mix(c, WHITE, 0.45f), Skin.SOFT, under = shade(c, 0.82f), cut = 0.2f, gloss = 0.02f)
                }
                for (i in 0..13) {
                    val seed = i * 0.618f % 1f
                    val f = (t * (1.15f + 0.3f * seed) + seed) % 1f
                    val x = -0.40f + 0.80f * ((i * 0.381f) % 1f); val z = 0.42f * sin(i * 2.1f)
                    if (f < 0.88f) r.part(Shape.BALL, x - f * 0.05f, 1.08f - 1.06f * f / 0.88f, z, 0.011f * k, 0.048f * k, 0.011f * k, 0xFF6DB6EC.toInt(), gloss = 0.3f)
                    else { val q = (f - 0.88f) / 0.12f; for (d in intArrayOf(-1, 1)) r.ball(x - 0.05f + d * 0.05f * q, 0.02f + 0.06f * sin(q * PI.toFloat()), z, 0.012f * k, 0xFF8CC8F2.toInt()) }
                }
            }
        }
        return r.scene()
    }

    private val LEAF = intArrayOf(0xFFE8792E.toInt(), 0xFFD9432F.toInt(), 0xFFF2B632.toInt(), 0xFF8DB843.toInt(), 0xFFC96A2B.toInt())
    private val CLOUD = listOf(Triple(-0.22f, -0.01f, 0.095f), Triple(-0.09f, 0.03f, 0.125f), Triple(0.08f, 0.025f, 0.13f), Triple(0.22f, -0.01f, 0.10f), Triple(0f, -0.03f, 0.11f))

    fun lure(l: Lure): FloatArray {
        val r = Rig()
        val t = l.age
        if (l.flies) return butterfly(r, t)
        val pop = min(1f, t * 4f)
        r.part(Shape.DISC, 0f, 0f, 0f, 0.42f * pop, 1f, 0.34f * pop, 0, Skin.SHADOW)
        r.move(0f, 0.30f + abs(sin(t * 3f)) * 0.10f, 0f)
        r.scale(pop * (1f - 0.65f * l.eaten.coerceIn(0f, 1f)))
        r.turnY(sin(t * 1.4f) * 28f); r.turnZ(10f)
        when (l.kind) {
            LureKind.FISH -> {
                val blue = 0xFF6FB1D6.toInt()
                r.part(Shape.BALL, 0.04f, 0f, 0f, 0.34f, 0.19f, 0.13f, blue, under = 0xFFF3F8FA.toInt(), cut = 0.35f, gloss = 0.35f)
                for (k in intArrayOf(-1, 1)) r.group { move(-0.32f, k * 0.07f, 0f); turnZ(k * -40f); part(Shape.BALL, -0.05f, 0f, 0f, 0.13f, 0.06f, 0.03f, shade(blue, 0.85f)) }
                r.part(Shape.BALL, 0f, 0.18f, 0f, 0.11f, 0.06f, 0.025f, shade(blue, 0.85f))
                r.ball(0.24f, 0.04f, 0.10f, 0.03f, DARK)
            }
            LureKind.BONE -> {
                val bone = 0xFFFFF3DF.toInt()
                r.group { turnZ(90f); part(Shape.TUBE, 0f, 0f, 0f, 0.075f, 0.24f, 0.075f, bone) }
                for (x in intArrayOf(-1, 1)) for (y in intArrayOf(-1, 1)) r.ball(x * 0.26f, y * 0.075f, 0f, 0.105f, bone)
            }
            LureKind.CARROT -> {
                r.group { turnZ(118f); part(Shape.CONE, 0f, 0.02f, 0f, 0.14f, 0.32f, 0.14f, 0xFFF08A3C.toInt()); for (k in -1..1) group { move(0f, -0.30f, 0f); turnZ(k * 24f); part(Shape.BALL, 0f, -0.12f, 0f, 0.045f, 0.14f, 0.04f, 0xFF63A94F.toInt()) } }
            }
            LureKind.MELON -> {
                r.group { turnX(80f); part(Shape.TUBE, 0f, 0f, 0f, 0.33f, 0.06f, 0.33f, 0xFFEF5A5F.toInt(), Skin.MELON, 0xFF4E9A51.toInt()) }
                for (i in 0..5) { val a = i * 1.047f; r.part(Shape.BALL, sin(a) * 0.14f, cos(a) * 0.14f + 0.01f, 0.062f, 0.016f, 0.026f, 0.012f, DARK) }
            }
            LureKind.CHEESE -> {
                // Miếng phô mai hình nêm, có lỗ tròn.
                val yellow = 0xFFFFC83A.toInt()
                r.turnY(-24f)
                r.group { turnX(-90f); part(Shape.ROOF, 0f, 0f, 0f, 0.27f, 0.27f, 0.13f, yellow, under = 0xFFFFE28A.toInt(), dy = 1f, cut = 0.9f) }
                for ((x, y, q) in listOf(Triple(-0.14f, 0.03f, 0.046f), Triple(0.03f, -0.05f, 0.036f), Triple(0.16f, 0.045f, 0.040f))) r.part(Shape.BALL, x, y, 0.265f, q, q, 0.012f, 0xFFE09A1C.toInt(), gloss = 0f)
                for ((x, z, q) in listOf(Triple(0.03f, 0.10f, 0.050f), Triple(-0.06f, -0.03f, 0.034f), Triple(0.13f, 0.17f, 0.030f))) r.part(Shape.BALL, x, 0.128f, z, q, 0.012f, q, 0xFFE09A1C.toInt(), gloss = 0f)
            }
            LureKind.WORM -> {
                val pink = 0xFFF58FA8.toInt()
                r.string(26, { 0.085f - 0.02f * it }, { if (it % 6 < 2) shade(pink, 0.88f) else pink }) { u ->
                    Triple(0.30f - 0.60f * u, 0.10f * sin(u * 8f + t * 6f) + (if (u < 0.2f) 0.10f * (0.2f - u) / 0.2f else 0f), 0.05f * cos(u * 8f))
                }
                for (k in intArrayOf(-1, 1)) r.ball(0.33f + k * 0.03f, 0.10f + 0.10f * sin(t * 6f) + 0.03f, 0.115f, 0.018f, DARK)
            }
            LureKind.COOKIE, LureKind.BUTTERFLY -> {
                r.group { turnX(80f); part(Shape.TUBE, 0f, 0f, 0f, 0.31f, 0.07f, 0.31f, 0xFFDCA45E.toInt()) }
                for (i in 0..6) { val a = i * 2.4f; val d = 0.06f + 0.028f * i; r.ball(sin(a) * d, cos(a) * d, 0.075f, 0.034f, 0xFF5C3A28.toInt()) }
            }
        }
        return r.scene()
    }

    private fun butterfly(r: Rig, t: Float): FloatArray {
        val flap = 20f + 50f * (0.5f + 0.5f * sin(t * 17f))
        r.move(0f, 0.45f, 0f); r.turnX(38f); r.turnY(sin(t * 2f) * 30f)
        for (k in intArrayOf(-1, 1)) r.group {
            turnY(k * -flap)
            part(Shape.BALL, k * 0.21f, 0.11f, 0f, 0.21f, 0.18f, 0.018f, 0xFFF6A04C.toInt(), under = 0xFFFFD98A.toInt(), dx = -k.toFloat(), dy = 0f, dz = 0f, cut = -0.1f)
            part(Shape.BALL, k * 0.15f, -0.13f, 0f, 0.14f, 0.13f, 0.016f, 0xFFE8743F.toInt())
        }
        r.part(Shape.BALL, 0f, 0f, 0f, 0.035f, 0.19f, 0.035f, DARK)
        r.ball(0f, 0.20f, 0f, 0.055f, DARK)
        return r.scene()
    }

    private fun shade(c: Int, k: Float) = rgb((c shr 16 and 255) * k, (c shr 8 and 255) * k, (c and 255) * k)
    private fun mix(a: Int, b: Int, k: Float) = rgb(
        (a shr 16 and 255) * (1 - k) + (b shr 16 and 255) * k, (a shr 8 and 255) * (1 - k) + (b shr 8 and 255) * k, (a and 255) * (1 - k) + (b and 255) * k,
    )
    private fun rgb(r: Float, g: Float, b: Float) =
        0xFF shl 24 or (r.toInt().coerceIn(0, 255) shl 16) or (g.toInt().coerceIn(0, 255) shl 8) or b.toInt().coerceIn(0, 255)
    private fun luma(c: Int) = ((c shr 16 and 255) * 3 + (c shr 8 and 255) * 6 + (c and 255)) / 10
}
