package vn.thucungnoi.app

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/** Phong cảnh 3D của ứng dụng và cảnh mùa lễ. Mọi hình đều tự thiết kế. */
object Scenery {
    private const val TAU = 2 * PI.toFloat()
    private const val WHITE = 0xFFFFFFFF.toInt()
    private const val GOLD = 0xFFFFC83A.toInt()
    private const val RED = 0xFFE23B32.toInt()
    private val BRIGHT = intArrayOf(0xFFFF5C5C.toInt(), 0xFFFFC83A.toInt(), 0xFF4CC98A.toInt(), 0xFF4FA8F5.toInt(), 0xFFC67BF0.toInt(), 0xFFFF8FC0.toInt())
    private val PETALS = intArrayOf(0xFFFF9DBB.toInt(), 0xFFFFD23F.toInt(), 0xFFFFB7CC.toInt(), 0xFFFFC21F.toInt())

    private class Look(val near: Int, val far: Int, val hill: Int, val leaf: Int, val leaf2: Int, val trunk: Int, val cloud: Int)

    private fun look(night: Boolean, show: Show?): Look {
        val snow = show == Show.SNOW
        val tet = show == Show.BLOSSOM
        return if (night) Look(
            if (snow) 0xFF8FA9C8.toInt() else 0xFF2F6A55.toInt(), if (snow) 0xFF7490B4.toInt() else 0xFF285B52.toInt(), if (snow) 0xFF5E7BA3.toInt() else 0xFF264A58.toInt(),
            if (tet) 0xFFC9718F.toInt() else 0xFF2E7358.toInt(), if (tet) 0xFFC99A3A.toInt() else 0xFF3C8261.toInt(), 0xFF5A4238.toInt(), 0xFF5C6F92.toInt(),
        ) else Look(
            if (snow) 0xFFF1F7FC.toInt() else 0xFFB2EA76.toInt(), if (snow) 0xFFDDEAF5.toInt() else 0xFF7CC663.toInt(), if (snow) 0xFFC3D8EA.toInt() else 0xFF74BFA0.toInt(),
            if (tet) 0xFFFFA3BF.toInt() else 0xFF4FAE5C.toInt(), if (tet) 0xFFFFD04A.toInt() else 0xFF74C45A.toInt(), 0xFF9A6A48.toInt(), 0xFFFFFFFF.toInt(),
        )
    }

    // ---- Phong cảnh ----

    /** Đồng cỏ sau lưng đàn thú trong khung chơi. Gốc ở giữa mép dưới, khung cao 1 đơn vị, rộng [wide]. */
    fun meadow(wide: Float, t: Float, night: Boolean, show: Show?): FloatArray {
        val r = Rig(); val l = look(night, show); val e = wide / 2
        for ((x, w, h) in listOf(Triple(-0.62f, 0.55f, 0.15f), Triple(0.15f, 0.62f, 0.20f), Triple(0.86f, 0.5f, 0.14f))) r.part(Shape.BALL, x * wide / 1.5f, 0.02f, -2.2f, w, h, 0.2f, l.hill, gloss = 0f)
        r.part(Shape.BALL, -0.5f * wide / 1.5f, 0.01f, -1.85f, 0.75f, 0.10f, 0.3f, l.far, gloss = 0f)
        r.part(Shape.BALL, 0.55f * wide / 1.5f, 0.01f, -1.85f, 0.8f, 0.12f, 0.3f, l.far, gloss = 0f)
        r.part(Shape.BOX, 0f, 0.006f, -0.6f, e + 0.4f, 0.006f, 1.4f, l.near, gloss = 0f)
        tree(r, -e * 0.86f, -1.35f, 0.42f, l, 0, t, show); tree(r, -e * 0.55f, -1.75f, 0.33f, l, 1, t, show); tree(r, e * 0.30f, -1.8f, 0.30f, l, 0, t, show)
        for (i in 0..5) { val x = -e + 0.05f + i * 0.13f; r.part(Shape.BOX, x, 0.07f, -0.98f, 0.014f, 0.07f, 0.014f, shade(WHITE, if (night) 0.6f else 0.97f)) }
        for (y in 0..1) r.part(Shape.BOX, -e + 0.36f, 0.055f + y * 0.05f, -0.965f, 0.36f, 0.010f, 0.008f, shade(WHITE, if (night) 0.55f else 0.93f))
        for (i in 0..15) {
            val x = -e + wide * ((i * 0.7549f + 0.1f) % 1f); val z = 0.55f - 1.5f * ((i * 0.5698f) % 1f)
            if (i % 3 == 0 && show != Show.SNOW) for (k in -1..1) r.group { move(x + k * 0.012f, 0.02f, z); turnZ(-k * 24f + sin(t * 1.5f + i) * 5f); part(Shape.CONE, 0f, 0.012f, 0f, 0.008f, 0.032f, 0.008f, shade(l.leaf2, 0.9f)) }
            if (i % 3 != 0 && show != Show.SNOW) flowerOnStem(r, x, z, 0.018f, BRIGHT[i % BRIGHT.size], t + i, night)
        }
        if (show == Show.SNOW) snowman(r, -e * 0.36f, -0.9f, 0.5f)
        return r.scene()
    }

    /** Hình nền sau các khung lựa chọn. Màn hình rộng 1 đơn vị, cao [tall]. */
    fun backdrop(tall: Float, t: Float, night: Boolean, show: Show?): FloatArray {
        val r = Rig(); val l = look(night, show)
        // Khinh khí cầu trôi chậm.
        r.group {
            move(-0.30f + 0.05f * sin(t * 0.13f), tall * 0.60f + 0.02f * sin(t * 0.6f), -1f); turnY(t * 9f); scale(0.13f)
            for (i in 0..7) group { turnY(i * 45f); part(Shape.BALL, 0f, 0.55f, 0.20f, 0.26f, 0.56f, 0.32f, if (i % 2 == 0) 0xFFFF7E67.toInt() else 0xFFFFE3B0.toInt()) }
            part(Shape.TUBE, 0f, -0.32f, 0f, 0.15f, 0.12f, 0.15f, 0xFFB07B4C.toInt())
            for (k in intArrayOf(-1, 1)) part(Shape.TUBE, k * 0.12f, -0.12f, 0.05f, 0.012f, 0.16f, 0.012f, 0xFF7A563A.toInt())
        }
        for ((x, w, h) in listOf(Triple(-0.38f, 0.42f, 0.36f), Triple(0.10f, 0.40f, 0.27f), Triple(0.46f, 0.36f, 0.42f))) r.part(Shape.BALL, x, 0.02f, -2f, w, h, 0.2f, l.hill, gloss = 0f)
        r.part(Shape.BALL, -0.30f, 0.01f, -1.6f, 0.50f, 0.20f, 0.25f, l.far, gloss = 0f)
        r.part(Shape.BALL, 0.36f, 0.01f, -1.5f, 0.46f, 0.15f, 0.25f, l.far, gloss = 0f)
        r.part(Shape.BOX, 0f, 0.02f, -1.2f, 0.9f, 0.10f, 0.02f, l.far, gloss = 0f)
        r.part(Shape.BALL, 0.05f, 0.01f, -0.45f, 1.15f, 0.16f, 0.52f, l.near, gloss = 0f)
        tree(r, -0.41f, -0.62f, 0.34f, l, 0, t, show, 0.10f); tree(r, -0.24f, -1.1f, 0.24f, l, 1, t, show, 0.14f)
        tree(r, 0.42f, -0.66f, 0.38f, l, 1, t, show, 0.09f); tree(r, 0.25f, -1.1f, 0.22f, l, 0, t, show, 0.14f)
        if (show == Show.SNOW) snowman(r, 0.10f, -0.2f, 0.26f, 0.10f)
        return r.scene()
    }

    /** Mặt trời hay trăng sao và mây, vẽ trước phong cảnh. Khung rộng [wide], cao [top]. */
    fun sky(wide: Float, top: Float, size: Float, t: Float, night: Boolean, show: Show?): FloatArray {
        val r = Rig(); val l = look(night, show); val e = wide / 2
        val x = e * 0.66f; val y = top - 0.13f * size
        if (night) {
            r.part(Shape.BALL, x, y, -0.6f, 0.085f * size, 0.085f * size, 0.02f, 0xFFFFF0C2.toInt(), Skin.GLOW)
            for (i in 0..15) {
                val s = 0.004f + 0.003f * abs(sin(t * 1.3f + i * 1.9f))
                r.part(Shape.BALL, -e + 2 * e * ((i * 0.7549f) % 1f), top * (0.52f + 0.46f * ((i * 0.5698f) % 1f)), -0.7f, s, s, 0.004f, 0xFFFFF6DA.toInt(), Skin.GLOW)
            }
        } else r.group {
            move(x, y, -0.6f)
            part(Shape.BALL, 0f, 0f, 0f, 0.085f * size, 0.085f * size, 0.03f, 0xFFFFD75E.toInt(), Skin.GLOW)
            for (i in 0..9) group { turnZ(i * 36f + t * 5f); part(Shape.BALL, 0f, 0.125f * size, 0f, 0.012f * size, 0.022f * size, 0.01f, 0xFFFFE08A.toInt(), Skin.GLOW) }
        }
        for (i in 0..3) {
            val span = 2 * e + 0.5f
            val cx = -e - 0.25f + (i * 0.29f * span + t * (0.010f + 0.004f * i)) % span
            val cy = top * (0.93f - 0.13f * i) - 0.02f; val q = size * (0.75f + 0.25f * (i % 2))
            for ((dx, dy, s) in CLOUD) r.part(Shape.BALL, cx + dx * q, cy + dy * q, -0.3f + 0.12f * i, s * q, s * 0.82f * q, s * q, l.cloud, Skin.SOFT, under = shade(l.cloud, 0.86f), cut = 0.2f, gloss = 0.01f)
        }
        return r.scene()
    }

    private fun tree(r: Rig, x: Float, z: Float, h: Float, l: Look, kind: Int, t: Float, show: Show?, ground: Float = 0f) = r.group {
        move(x, ground, z); scale(h); turnZ(sin(t * 0.8f + x * 9f) * 1.4f)
        part(Shape.TUBE, 0f, 0.18f, 0f, 0.055f, 0.20f, 0.055f, l.trunk)
        if (show == Show.SNOW || show != Show.BLOSSOM && kind == 1) {
            for (i in 0..2) part(Shape.CONE, 0f, 0.45f + i * 0.20f, 0f, 0.33f - i * 0.075f, 0.21f, 0.33f - i * 0.075f, shade(if (show == Show.SNOW) 0xFF3F9A6B.toInt() else l.leaf, 0.92f + i * 0.06f), Skin.SOFT, under = WHITE.takeIf { show == Show.SNOW } ?: l.leaf2, dy = 1f, cut = 0.5f)
            if (show == Show.SNOW) for (i in 0..8) { val a = i * 2.4f; val y = 0.32f + i * 0.055f; val q = 0.30f - i * 0.026f; ball(sin(a) * q, y, cos(a) * q, 0.028f, BRIGHT[i % BRIGHT.size], 0.3f) }
        } else {
            val c = if (kind == 0) l.leaf else l.leaf2
            for ((dx, dy, s) in CROWN) part(Shape.BALL, dx, 0.62f + dy, 0.02f, s, s * 0.95f, s, c, Skin.SOFT, under = mix(c, WHITE, 0.25f), dx = -0.4f, dy = 0.8f, dz = 0.4f, cut = 0.5f, gloss = 0.02f)
        }
    }

    private fun flowerOnStem(r: Rig, x: Float, z: Float, s: Float, c: Int, t: Float, night: Boolean) = r.group {
        move(x, 0.012f, z); turnZ(sin(t) * 6f)
        part(Shape.TUBE, 0f, s * 1.2f, 0f, s * 0.12f, s * 1.3f, s * 0.12f, 0xFF4E9A51.toInt())
        move(0f, s * 2.8f, 0f); turnX(-25f); flower(this, s, if (night) shade(c, 0.75f) else c)
    }

    /** Bông hoa năm cánh quay mặt ra trước. */
    private fun flower(r: Rig, s: Float, c: Int) {
        for (i in 0..4) r.group { turnZ(i * 72f); part(Shape.BALL, 0f, s * 0.72f, 0f, s * 0.46f, s * 0.60f, s * 0.20f, c, Skin.SOFT, under = mix(c, WHITE, 0.5f), dy = -1f, cut = 0.6f) }
        r.ball(0f, 0f, s * 0.16f, s * 0.34f, if (c == GOLD || c == PETALS[1] || c == PETALS[3]) 0xFFE8772E.toInt() else GOLD)
    }

    private fun snowman(r: Rig, x: Float, z: Float, h: Float, ground: Float = 0f) = r.group {
        move(x, ground, z); scale(h)
        ball(0f, 0.20f, 0f, 0.23f, WHITE); ball(0f, 0.52f, 0f, 0.165f, WHITE)
        part(Shape.TUBE, 0f, 0.385f, 0f, 0.13f, 0.035f, 0.13f, RED)
        for (k in intArrayOf(-1, 1)) ball(k * 0.055f, 0.56f, 0.15f, 0.020f, 0xFF2A2020.toInt())
        group { move(0f, 0.515f, 0.15f); turnX(90f); part(Shape.CONE, 0f, 0.05f, 0f, 0.026f, 0.07f, 0.026f, 0xFFF08A3C.toInt()) }
        for (i in 0..1) ball(0f, 0.17f + i * 0.11f, 0.225f - i * 0.02f, 0.020f, 0xFF2A2020.toInt())
        part(Shape.TUBE, 0f, 0.665f, 0f, 0.17f, 0.012f, 0.17f, 0xFF3B3440.toInt()); part(Shape.TUBE, 0f, 0.74f, 0f, 0.105f, 0.08f, 0.105f, 0xFF3B3440.toInt())
    }

    // ---- Đồ đội đầu ----

    /** Đặt mũ có đáy ở gốc tọa độ hiện tại. */
    fun hat(r: Rig, kind: Hat, t: Float) {
        if (kind == Hat.SANTA || kind == Hat.PARTY || kind == Hat.WITCH) r.scale(1f, 0.80f, 1f)
        when (kind) {
            Hat.NONE -> Unit
            Hat.SANTA -> {
                r.part(Shape.TUBE, 0f, 0.025f, 0f, 0.165f, 0.040f, 0.155f, WHITE)
                r.group {
                    turnZ(-14f + sin(t * 2f) * 3f); part(Shape.CONE, 0f, 0.16f, 0f, 0.145f, 0.16f, 0.135f, RED)
                    ball(0f, 0.32f, 0f, 0.045f, WHITE)
                }
            }
            Hat.PARTY -> {
                r.part(Shape.CONE, 0f, 0.15f, 0f, 0.12f, 0.17f, 0.12f, 0xFF4FA8F5.toInt())
                for (i in 0..13) { val a = i * 2.4f; val y = 0.03f + i * 0.016f; val q = 0.118f * (1f - y / 0.36f); r.ball(sin(a) * q, y, cos(a) * q, 0.017f, BRIGHT[i % 2 * 5]) }
                r.ball(0f, 0.32f, 0f, 0.042f, GOLD)
            }
            Hat.TURBAN -> {
                for (i in 0..2) r.part(Shape.TUBE, 0f, 0.02f + i * 0.038f, 0f, 0.155f + i * 0.012f, 0.026f, 0.15f + i * 0.012f, shade(RED, 1f - 0.07f * i))
                r.part(Shape.BALL, 0f, 0.075f, 0.170f, 0.040f, 0.040f, 0.016f, GOLD, gloss = 0.3f)
            }
            Hat.WITCH -> {
                r.part(Shape.TUBE, 0f, 0.012f, 0f, 0.25f, 0.013f, 0.23f, 0xFF4A3566.toInt())
                r.part(Shape.TUBE, 0f, 0.045f, 0f, 0.142f, 0.030f, 0.135f, 0xFFF08A2C.toInt())
                r.group { turnZ(-10f); part(Shape.CONE, 0f, 0.19f, 0f, 0.135f, 0.19f, 0.128f, 0xFF4A3566.toInt()) }
            }
            Hat.LEAF -> {
                r.part(Shape.CONE, 0f, 0.09f, 0f, 0.29f, 0.115f, 0.27f, 0xFFF3DDA8.toInt())
                r.part(Shape.TUBE, 0f, 0.000f, 0f, 0.292f, 0.010f, 0.272f, 0xFFD9B877.toInt())
                r.group { move(0f, 0.075f, 0.172f); turnX(-52f); star(this, 0.045f, RED) }
            }
            Hat.FLOWER -> for (i in 0..8) r.group {
                val a = i * TAU / 9; move(sin(a) * 0.175f, 0.02f, cos(a) * 0.165f); turnY(a * 57.3f); turnX(-22f)
                flower(this, 0.042f, if (i % 2 == 0) 0xFFFF9DBB.toInt() else WHITE)
            }
        }
    }

    // ---- Cảnh lễ toàn màn hình ----

    /**
     * Màn hình rộng 1 đơn vị, cao [tall], gốc ở giữa mép dưới. [k] từ 0 đến 1 là độ rõ;
     * [fire] thêm pháo hoa, dùng đúng dịp giao thừa.
     * [from] là chỗ các con vật đang đứng: pháo bay lên từ tay chúng, kể từ [t] = 0.
     */
    fun festival(show: Show, k: Float, t: Float, tall: Float, fire: Boolean, from: List<Pair<Float, Float>> = emptyList()): FloatArray {
        val r = Rig()
        if (k <= 0f) return r.scene()
        when (show) {
            Show.SNOW -> {
                garland(r, tall, k, t)
                drift(r, 38, tall, k, t, 0.075f) { i ->
                    if (i % 3 == 0) for (a in 0..2) group { turnZ(a * 60f + t * 20f); part(Shape.BALL, 0f, 0f, 0f, 0.0028f, 0.019f, 0.0028f, 0xFFBFE2FA.toInt()) }
                    else ball(0f, 0f, 0f, 0.007f + 0.002f * (i % 4), 0xFFEAF5FD.toInt())
                }
                for (q in intArrayOf(-1, 1)) r.group { move(q * 0.40f, 0.02f, 0f); scale(0.30f * k); tree(this, 0f, 0f, 1f, look(false, Show.SNOW), 1, t, Show.SNOW); group { move(0f, 0.98f, 0f); star(this, 0.085f, GOLD) } }
                for (i in 0..2) gift(r, -0.24f + i * 0.09f, 0.045f * k, BRIGHT[i * 2 % 6], BRIGHT[(i * 2 + 1) % 6])
            }
            Show.FIREWORKS -> { fireworks(r, tall, k, t, from = from); confetti(r, tall, k, t, 22) }
            Show.BLOSSOM -> {
                branch(r, -0.52f, tall * 0.965f, 1f, 0xFFFF9DBB.toInt(), k, t); branch(r, 0.52f, tall * 0.90f, -1f, PETALS[1], k, t)
                for (i in 0..1) lantern(r, if (i == 0) -0.12f else 0.13f, tall - 0.13f - i * 0.05f, 0.052f * k, t + i)
                drift(r, 26, tall, k, t, 0.085f) { i -> turnY(sin(t * 1.7f + i) * 60f); turnZ(t * 40f + i * 50f)
                    if (i % 6 == 0) { part(Shape.BOX, 0f, 0f, 0f, 0.018f, 0.027f, 0.002f, RED); part(Shape.BALL, 0f, 0f, 0.003f, 0.009f, 0.009f, 0.002f, GOLD) }
                    else if (i % 5 == 0) flower(this, 0.016f, PETALS[i % 4]) else part(Shape.BALL, 0f, 0f, 0f, 0.014f, 0.010f, 0.003f, PETALS[i % 4]) }
                if (fire) fireworks(r, tall, k, t)
            }
            Show.HEARTS -> drift(r, 20, tall, k, -t, 0.08f) { i -> turnZ(sin(t * 1.4f + i) * 14f); turnY(sin(t + i) * 30f); heart(this, 0.015f + 0.005f * (i % 4), if (i % 3 == 0) 0xFFFF9DBB.toInt() else if (i % 3 == 1) 0xFFF0476B.toInt() else RED) }
            Show.FLOWERS -> drift(r, 22, tall, k, t, 0.075f) { i -> turnY(sin(t + i) * 35f); turnZ(t * 25f + i * 40f)
                if (i % 2 == 0) flower(this, 0.019f, BRIGHT[i / 2 % 6]) else part(Shape.BALL, 0f, 0f, 0f, 0.015f, 0.010f, 0.003f, BRIGHT[(i + 4) % 6]) }
            Show.LOTUS -> {
                for (q in intArrayOf(-1, 1)) r.group { move(q * 0.36f, 0.045f, 0f); scale(k); turnZ(sin(t + q) * 4f); lotus(this, 0.075f) }
                drift(r, 16, tall, k, t, 0.07f) { i -> turnZ(t * 30f + i * 47f); turnY(sin(t * 1.3f + i) * 50f); part(Shape.BALL, 0f, 0f, 0f, 0.011f, 0.021f, 0.004f, if (i % 2 == 0) 0xFFFF9FC0.toInt() else 0xFFFFD0E0.toInt()) }
            }
            Show.STARS -> {
                drift(r, 18, tall, k, t, 0.075f) { i -> turnY(t * 50f + i * 40f); turnZ(sin(t + i) * 20f); star(this, 0.022f + 0.004f * (i % 3), if (i % 3 == 0) RED else GOLD) }
                for (q in intArrayOf(-1, 1)) flag(r, q * 0.38f, k, t)
                fireworks(r, tall, k, t, 2)
            }
            Show.BALLOONS -> {
                drift(r, 13, tall, k, -t, 0.07f) { i -> turnZ(sin(t * 1.2f + i) * 7f)
                    val c = BRIGHT[i % 6]
                    part(Shape.BALL, 0f, 0f, 0f, 0.040f, 0.048f, 0.040f, c, gloss = 0.3f); part(Shape.CONE, 0f, -0.050f, 0f, 0.009f, 0.009f, 0.009f, shade(c, 0.8f))
                    string(9, { 0.0018f }, { 0xFF8A8F98.toInt() }) { u -> Triple(sin(u * 5f + t * 2f) * 0.006f, -0.058f - u * 0.08f, 0f) } }
                confetti(r, tall, k, t, 14)
            }
            Show.LANTERNS -> {
                r.part(Shape.BALL, 0.28f, tall - 0.24f, -0.4f, 0.11f * k, 0.11f * k, 0.03f, 0xFFFFE28A.toInt(), Skin.GLOW)
                for ((x, y, s) in listOf(Triple(-0.045f, 0.03f, 0.022f), Triple(0.03f, -0.04f, 0.028f), Triple(0.04f, 0.045f, 0.014f))) r.part(Shape.BALL, 0.28f + x * k, tall - 0.24f + y * k, -0.36f, s * k, s * k, 0.01f, 0xFFF6CF66.toInt(), Skin.GLOW)
                for (i in 0..3) r.group {
                    val top = tall - 0.02f
                    move(-0.40f + i * 0.20f, top, 0f); turnZ(sin(t * 1.3f + i * 1.7f) * 7f)
                    val drop = 0.15f + 0.09f * (i % 2)
                    part(Shape.TUBE, 0f, -drop / 2, 0f, 0.0022f, drop / 2, 0.0022f, 0xFF8A5A3C.toInt())
                    move(0f, -drop - 0.05f, 0f); scale(k); turnY(sin(t * 0.9f + i) * 25f)
                    if (i % 2 == 0) starLantern(this, 0.058f, if (i == 0) RED else 0xFF38B27A.toInt()) else lanternBody(this, 0.050f)
                }
                drift(r, 12, tall, k, t, 0.07f) { i -> star(this, 0.011f, if (i % 2 == 0) GOLD else 0xFFFFE9A8.toInt()) }
            }
            Show.LUCK -> {
                for (i in 0..1) lantern(r, if (i == 0) -0.36f else 0.36f, tall - 0.17f, 0.062f * k, t + i)
                drift(r, 34, tall, k, t, 0.11f) { i ->
                    if (i % 4 == 0) { turnZ(sin(t * 1.6f + i) * 24f); turnY(sin(t * 1.2f + i) * 40f); envelope(this, 0.030f) }
                    else if (i % 7 == 1) { turnZ(sin(t + i) * 20f); ingot(this, 0.030f) }
                    else { turnZ(i * 40f); turnY(sin(t * 2.6f + i) * 58f); coin(this, 0.019f) }
                }
                for (q in intArrayOf(-1, 1)) for (j in 0..2) r.group { move(q * (0.44f - j * 0.075f), 0.012f + 0.03f * (j % 2), 0.02f * j); scale(k); ingot(this, 0.05f) }
            }
            Show.HALLOWEEN -> {
                for (i in 0..5) r.group {
                    val f = (t * (0.07f + 0.012f * i) + i * 0.29f) % 1f; val s = k * min(1f, min(f, 1f - f) * 8f)
                    move(-0.6f + 1.2f * f, tall * (0.52f + 0.075f * i) + 0.03f * sin(t * 2f + i), 0f); scale(s * 0.045f); bat(this, t * 12f + i)
                }
                for (i in 0..2) r.group { move(-0.36f + i * 0.36f, 0.055f + 0.012f * abs(sin(t * 2f + i)), 0f); scale(k * (0.062f - 0.012f * (i % 2))); pumpkin(this) }
                drift(r, 5, tall, k, -t, 0.05f) { i -> ghost(this, 0.032f, t + i) }
                drift(r, 12, tall, k, t, 0.08f) { i -> turnZ(t * 60f + i * 40f); part(Shape.BALL, 0f, 0f, 0f, 0.015f, 0.009f, 0.003f, if (i % 2 == 0) 0xFFE8792E.toInt() else 0xFF8A4FC0.toInt()) }
            }
        }
        return r.scene()
    }

    /** Rải [n] vật rơi từ trên xuống; [t] âm thì bay từ dưới lên. */
    private inline fun drift(r: Rig, n: Int, tall: Float, k: Float, t: Float, speed: Float, draw: Rig.(Int) -> Unit) {
        for (i in 0 until n) {
            val seed = (i * 0.7549f) % 1f
            var f = (t * speed * (0.85f + 0.1f * (i % 3)) + seed) % 1f; if (f < 0f) f += 1f
            val s = k * min(1f, min(f, 1f - f) * 12f) * 1.35f
            if (s < 0.03f) continue
            r.group { move(-0.48f + 0.96f * ((i * 0.5698f + 0.13f) % 1f) + 0.03f * sin(t * 0.9f + i * 1.7f), 0.02f + (tall - 0.04f) * (1f - f), 0f); scale(s); draw(i) }
        }
    }

    private fun confetti(r: Rig, tall: Float, k: Float, t: Float, n: Int) = drift(r, n, tall, k, t, 0.13f) { i ->
        turnX(t * 150f + i * 60f); turnY(t * 110f + i * 30f); part(Shape.BOX, 0f, 0f, 0f, 0.009f, 0.005f, 0.0012f, BRIGHT[i % 6])
    }

    private fun fireworks(r: Rig, tall: Float, k: Float, t: Float, n: Int = 4, from: List<Pair<Float, Float>> = emptyList()) {
        for (i in 0 until n) {
            val at = t / 2.8f + i * 0.27f; val round = kotlin.math.floor(at).toInt(); val f = at - round
            // Quả này được châm từ trước khi con vật ra tay.
            if (from.isNotEmpty() && round < i * 0.27f) continue
            val (sx, sy) = if (from.isEmpty()) 0f to 0f else from[(round + i) % from.size]
            val seed = ((round * 0.754f + i * 0.569f) % 1f + 1f) % 1f
            val x = -0.34f + 0.68f * seed; val y = tall * (0.60f + 0.28f * ((seed * 7.3f) % 1f)); val c = BRIGHT[Math.floorMod(round + i * 2, 6)]
            if (f < 0.28f) { val u = f / 0.28f; for (q in 0..4) r.part(Shape.BALL, if (from.isEmpty()) x else sx + (x - sx) * (u - q * 0.03f), max(0.01f, sy + (y - sy) * (u - q * 0.03f)), 0f, 0.005f * k * (1f - q * 0.17f), 0.009f * k, 0.005f * k, 0xFFFFE9A8.toInt(), Skin.GLOW); continue }
            val u = (f - 0.28f) / 0.72f; val out = 1f - (1f - u) * (1f - u) * (1f - u)
            for (ring in 0..1) { val m = if (ring == 0) 18 else 10
                for (j in 0 until m) { val a = j * TAU / m + ring * 0.3f; val big = if (ring == 0) 0.19f else 0.105f
                    for (q in 0..2) { val d = big * (out - q * 0.055f).coerceAtLeast(0f); val s = 0.0125f * k * (1f - u * u) * (1f - q * 0.27f)
                        if (s > 0.0005f) r.part(Shape.BALL, x + cos(a) * d, max(0.01f, y + sin(a) * d - 0.07f * u * u), 0f, s, s, s, if (ring == 0) c else mix(c, WHITE, 0.55f), Skin.GLOW) } } }
        }
    }

    /** Đồng tiền vàng có lỗ vuông, mặt hướng ra ngoài. */
    internal fun coin(r: Rig, s: Float) = r.group {
        turnX(90f)
        part(Shape.TUBE, 0f, 0f, 0f, s, s * 0.14f, s, 0xFFF0A81E.toInt(), gloss = 0.25f)
        part(Shape.TUBE, 0f, 0f, 0f, s * 0.80f, s * 0.17f, s * 0.80f, 0xFFFFD65A.toInt(), gloss = 0.3f)
        part(Shape.BOX, 0f, 0f, 0f, s * 0.24f, s * 0.20f, s * 0.24f, 0xFFB8641A.toInt())
    }

    /** Thỏi vàng cong hai đầu. */
    internal fun ingot(r: Rig, s: Float) {
        r.string(13, { s * (0.30f + 0.16f * sin(it * PI.toFloat())) }, { GOLD }) { u -> val a = (u - 0.5f) * 2f; Triple(a * s * 0.95f, s * (0.34f + 0.42f * a * a), 0f) }
        r.part(Shape.BALL, 0f, s * 0.78f, 0f, s * 0.44f, s * 0.36f, s * 0.38f, 0xFFFFDC6A.toInt(), gloss = 0.3f)
    }

    /** Phong bao lì xì. */
    private fun envelope(r: Rig, s: Float) {
        r.part(Shape.BOX, 0f, 0f, 0f, s * 0.68f, s, s * 0.05f, RED)
        r.part(Shape.BOX, 0f, s * 0.66f, 0f, s * 0.70f, s * 0.05f, s * 0.07f, GOLD)
        r.part(Shape.BALL, 0f, -s * 0.05f, s * 0.05f, s * 0.32f, s * 0.32f, s * 0.05f, GOLD, gloss = 0.2f)
        r.part(Shape.BOX, 0f, -s * 0.05f, s * 0.10f, s * 0.10f, s * 0.10f, s * 0.02f, RED)
    }

    private fun garland(r: Rig, tall: Float, k: Float, t: Float) {
        for (w in 0..2) { val x0 = -0.5f + w / 3f
            r.string(26, { 0.0042f * k }, { 0xFF2F8A57.toInt() }) { u -> Triple(x0 + u / 3f, tall - 0.045f - 0.055f * sin(u * PI.toFloat()), 0f) }
            for (i in 0..4) { val u = (i + 0.5f) / 5; val c = BRIGHT[(w * 5 + i) % 6]; val on = sin(t * 3f + i * 2.1f + w) > -0.2f
                r.part(Shape.BALL, x0 + u / 3f, tall - 0.064f - 0.055f * sin(u * PI.toFloat()), 0.01f, 0.0105f * k, 0.0145f * k, 0.0105f * k, if (on) mix(c, WHITE, 0.2f) else shade(c, 0.7f), if (on) Skin.GLOW else Skin.PLAIN) }
        }
    }

    private fun gift(r: Rig, x: Float, s: Float, c: Int, ribbon: Int) = r.group {
        move(x, s * 0.8f, 0.05f); turnY(20f)
        part(Shape.BOX, 0f, 0f, 0f, s * 0.8f, s * 0.7f, s * 0.8f, c)
        part(Shape.BOX, 0f, 0f, 0f, s * 0.14f, s * 0.72f, s * 0.82f, ribbon); part(Shape.BOX, 0f, 0f, 0f, s * 0.82f, s * 0.72f, s * 0.14f, ribbon)
        for (q in intArrayOf(-1, 1)) group { move(q * s * 0.22f, s * 0.86f, 0f); turnZ(q * 30f); part(Shape.BALL, 0f, 0f, 0f, s * 0.28f, s * 0.15f, s * 0.12f, ribbon) }
    }

    /** Cành đào hay cành mai vươn ra từ mép màn hình. */
    private fun branch(r: Rig, x: Float, y: Float, dir: Float, c: Int, k: Float, t: Float) = r.group {
        move(x, y, 0f); turnZ(sin(t * 0.8f) * 1.5f * dir); scale(k)
        val wood = 0xFF7A4B35.toInt()
        string(22, { 0.010f - 0.006f * it }, { wood }) { u -> Triple(dir * u * 0.36f, -0.05f * u - 0.06f * u * u + 0.012f * sin(u * 9f), 0f) }
        for ((u, up) in listOf(0.3f to 0.07f, 0.55f to -0.09f, 0.75f to 0.06f)) string(10, { 0.005f - 0.002f * it }, { wood }) { v -> Triple(dir * (u * 0.36f + v * 0.07f), -0.05f * u - 0.06f * u * u + up * v, 0f) }
        for (i in 0..10) group {
            val u = 0.12f + i * 0.085f; move(dir * u * 0.36f, -0.05f * u - 0.06f * u * u + 0.045f * sin(i * 2.3f), 0.015f); turnZ(i * 31f)
            flower(this, 0.019f + 0.004f * (i % 3), c)
        }
    }

    private fun lantern(r: Rig, x: Float, y: Float, s: Float, t: Float) = r.group {
        move(x, y + s * 2.4f, 0f); turnZ(sin(t * 1.4f) * 6f); part(Shape.TUBE, 0f, -s * 0.6f, 0f, 0.002f, s * 0.7f, 0.002f, GOLD); move(0f, -s * 2.4f, 0f); lanternBody(this, s)
    }

    private fun lanternBody(r: Rig, s: Float) {
        r.part(Shape.BALL, 0f, 0f, 0f, s, s * 0.82f, s, 0xFFF0392F.toInt(), gloss = 0.16f)
        for (a in intArrayOf(-38, 0, 38)) r.group { turnY(a.toFloat()); part(Shape.BALL, 0f, 0f, s * 0.93f, s * 0.035f, s * 0.70f, s * 0.1f, 0xFFFF7A4A.toInt()) }
        for (q in intArrayOf(-1, 1)) r.part(Shape.TUBE, 0f, q * s * 0.80f, 0f, s * 0.42f, s * 0.10f, s * 0.42f, GOLD)
        for (q in -1..1) r.part(Shape.BALL, q * s * 0.16f, -s * 1.25f, 0f, s * 0.05f, s * 0.40f, s * 0.05f, GOLD)
    }

    private fun star(r: Rig, s: Float, c: Int) {
        for (i in 0..4) r.group { turnZ(i * 72f); part(Shape.CONE, 0f, s * 0.52f, 0f, s * 0.36f, s * 0.52f, s * 0.20f, c, gloss = 0.16f) }
        r.part(Shape.BALL, 0f, 0f, 0f, s * 0.40f, s * 0.40f, s * 0.24f, c, gloss = 0.16f)
    }

    /** Đèn ông sao. */
    private fun starLantern(r: Rig, s: Float, c: Int) {
        r.string(44, { s * 0.045f }, { GOLD }) { u -> Triple(cos(u * TAU) * s * 1.06f, sin(u * TAU) * s * 1.06f, 0f) }
        star(r, s, c)
        r.part(Shape.BALL, 0f, 0f, s * 0.22f, s * 0.17f, s * 0.17f, s * 0.08f, 0xFFFFE9A8.toInt(), Skin.GLOW)
        for (i in 0..4) { val a = i * TAU / 5 + PI.toFloat() / 2; r.ball(cos(a) * s * 1.06f, sin(a) * s * 1.06f, 0f, s * 0.09f, BRIGHT[i]) }
    }

    private fun heart(r: Rig, s: Float, c: Int) {
        for (q in intArrayOf(-1, 1)) r.group { move(q * s * 0.45f, s * 0.28f, 0f); turnZ(q * -38f); part(Shape.BALL, 0f, -s * 0.16f, 0f, s * 0.58f, s * 0.92f, s * 0.42f, c, gloss = 0.2f) }
    }

    private fun lotus(r: Rig, s: Float) {
        for (row in 0..2) for (i in 0 until 7 - row) r.group {
            turnY((i - (6 - row) / 2f) * 30f); turnX(62f - row * 24f)
            part(Shape.BALL, 0f, s * 0.62f, 0f, s * 0.24f, s * 0.62f, s * 0.08f, 0xFFFF9FC0.toInt(), Skin.SOFT, under = 0xFFFFEAF1.toInt(), dy = -1f, cut = 0.5f)
        }
        r.part(Shape.TUBE, 0f, s * 0.30f, 0f, s * 0.20f, s * 0.12f, s * 0.20f, GOLD)
    }

    private fun flag(r: Rig, x: Float, k: Float, t: Float) = r.group {
        move(x - 0.05f, 0.01f, 0f); scale(k)
        part(Shape.TUBE, 0f, 0.12f, 0f, 0.0045f, 0.12f, 0.0045f, 0xFFE9D3A0.toInt())
        for (i in 0..11) { val u = i / 11f; part(Shape.BOX, 0.008f + u * 0.105f, 0.195f + 0.005f * sin(u * 6f - t * 5f) * u, 0.012f * sin(u * 6f - t * 5f) * u, 0.0052f, 0.038f, 0.0015f, RED) }
        move(0.060f, 0.195f + 0.002f * sin(3f - t * 5f), 0.012f); star(this, 0.022f, 0xFFFFDC2E.toInt())
    }

    private fun bat(r: Rig, t: Float) {
        val c = 0xFF4A3566.toInt()
        r.part(Shape.BALL, 0f, 0f, 0f, 0.34f, 0.38f, 0.30f, c)
        for (q in intArrayOf(-1, 1)) {
            r.part(Shape.CONE, q * 0.17f, 0.40f, 0f, 0.10f, 0.17f, 0.07f, c)
            r.ball(q * 0.12f, 0.08f, 0.27f, 0.07f, WHITE); r.ball(q * 0.12f, 0.08f, 0.33f, 0.035f, 0xFF17131A.toInt())
            r.group { turnZ(q * (12f + 32f * sin(t))); for (j in 0..2) part(Shape.BALL, q * (0.45f + j * 0.28f), 0.04f - j * 0.02f, 0f, 0.24f, 0.24f - j * 0.05f, 0.04f, shade(c, 0.9f + 0.08f * j)) }
        }
    }

    private fun pumpkin(r: Rig) {
        val c = 0xFFF08A2C.toInt(); val dark = 0xFF5A2B14.toInt()
        for (i in -2..2) r.part(Shape.BALL, i * 0.34f, 0f, -abs(i) * 0.12f, 0.42f, 0.70f - abs(i) * 0.04f, 0.72f, shade(c, 1f - 0.05f * abs(i)))
        r.group { turnZ(-12f); part(Shape.TUBE, 0f, 0.80f, 0f, 0.10f, 0.18f, 0.10f, 0xFF5E8F3E.toInt()) }
        for (q in intArrayOf(-1, 1)) r.part(Shape.CONE, q * 0.30f, 0.16f, 0.66f, 0.16f, 0.16f, 0.06f, 0xFFFFE27A.toInt(), Skin.GLOW)
        r.string(17, { 0.075f }, { if (it % 4 == 2) dark else 0xFFFFE27A.toInt() }) { u -> val a = (u - 0.5f) * 2f; Triple(a * 0.44f, -0.30f + 0.18f * a * a, 0.72f - 0.16f * a * a) }
    }

    private fun ghost(r: Rig, s: Float, t: Float) {
        val c = 0xFFF1F1FA.toInt()
        r.part(Shape.BALL, 0f, s * 0.35f, 0f, s * 0.75f, s * 0.85f, s * 0.65f, c); r.part(Shape.TUBE, 0f, -s * 0.10f, 0f, s * 0.75f, s * 0.55f, s * 0.65f, c)
        for (i in -1..1) r.ball(i * s * 0.48f, -s * (0.66f + 0.08f * sin(t * 4f + i)), 0f, s * 0.27f, c)
        for (q in intArrayOf(-1, 1)) r.part(Shape.BALL, q * s * 0.26f, s * 0.42f, s * 0.60f, s * 0.11f, s * 0.16f, s * 0.08f, 0xFF2A2430.toInt())
        r.part(Shape.BALL, 0f, s * 0.12f, s * 0.64f, s * 0.12f, s * 0.10f, s * 0.05f, 0xFF2A2430.toInt())
    }

    private val CLOUD = listOf(Triple(-0.115f, -0.01f, 0.055f), Triple(-0.045f, 0.015f, 0.075f), Triple(0.045f, 0.012f, 0.070f), Triple(0.115f, -0.01f, 0.050f))
    private val CROWN = listOf(Triple(-0.20f, -0.06f, 0.21f), Triple(0.20f, -0.05f, 0.20f), Triple(0f, 0.12f, 0.26f), Triple(0f, -0.10f, 0.22f))

    private fun shade(c: Int, k: Float) = rgb((c shr 16 and 255) * k, (c shr 8 and 255) * k, (c and 255) * k)
    private fun mix(a: Int, b: Int, k: Float) = rgb(
        (a shr 16 and 255) * (1 - k) + (b shr 16 and 255) * k, (a shr 8 and 255) * (1 - k) + (b shr 8 and 255) * k, (a and 255) * (1 - k) + (b and 255) * k,
    )
    private fun rgb(r: Float, g: Float, b: Float) =
        0xFF shl 24 or (r.toInt().coerceIn(0, 255) shl 16) or (g.toInt().coerceIn(0, 255) shl 8) or b.toInt().coerceIn(0, 255)
}
