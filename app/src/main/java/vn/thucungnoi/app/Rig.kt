package vn.thucungnoi.app

import kotlin.math.cos
import kotlin.math.sin

enum class Shape { BALL, CONE, TUBE, BOX, ROOF, DISC }

/** Hoa văn được shader vẽ thẳng lên bề mặt. */
enum class Skin { PLAIN, BODY_STRIPES, HEAD_STRIPES, PATCHES, SPOTS, EYE_PATCH, BANDIT, SHADOW, GLOW, PLANKS, BRICKS, DOTS, MELON, YARN, SOFT }

/**
 * Ghép một vật từ nhiều khối đơn giản. Trục y hướng lên, z hướng về người xem, mặt đất ở y = 0,
 * con vật cao khoảng 1 đơn vị. Kết quả là một mảng số để luồng vẽ đọc, mỗi khối [STRIDE] số.
 */
class Rig(val hat: Hat = Hat.NONE) {
    private var data = FloatArray(STRIDE * 64)
    private var used = 0
    private var m = identity()
    private val stack = ArrayDeque<FloatArray>()

    fun scene() = data.copyOf(used)

    inline fun group(block: Rig.() -> Unit) { push(); block(); pop() }
    fun push() { stack.addLast(m.copyOf()) }
    fun pop() { m = stack.removeLast() }

    fun move(x: Float, y: Float, z: Float) {
        for (i in 0..2) m[12 + i] += m[i] * x + m[4 + i] * y + m[8 + i] * z
    }
    fun scale(k: Float) = scale(k, k, k)
    fun scale(x: Float, y: Float, z: Float) { for (i in 0..2) { m[i] *= x; m[4 + i] *= y; m[8 + i] *= z } }
    /** Các góc quay tính bằng độ. */
    fun turnX(deg: Float) = turn(deg, 4, 8)
    fun turnY(deg: Float) = turn(deg, 8, 0)
    fun turnZ(deg: Float) = turn(deg, 0, 4)

    private fun turn(deg: Float, a: Int, b: Int) {
        val r = deg * 0.017453293f; val c = cos(r); val s = sin(r)
        for (i in 0..2) { val p = m[a + i]; val q = m[b + i]; m[a + i] = p * c + q * s; m[b + i] = q * c - p * s }
    }

    /**
     * Đặt một khối có tâm (x, y, z) và bán kính (rx, ry, rz).
     * [under] tô phần quay về hướng (dx, dy, dz), rộng hẹp theo [cut]: gần 1 là một chấm nhỏ, -1 là cả khối.
     */
    fun part(
        shape: Shape, x: Float, y: Float, z: Float, rx: Float, ry: Float, rz: Float, color: Int,
        skin: Skin = Skin.PLAIN, accent: Int = color, under: Int = color,
        dx: Float = 0f, dy: Float = -1f, dz: Float = 0f, cut: Float = 2f, gloss: Float = 0.075f,
    ) {
        if (used + STRIDE > data.size) data = data.copyOf(data.size * 2)
        val o = used
        for (i in 0..2) {
            data[o + i] = m[i] * rx; data[o + 4 + i] = m[4 + i] * ry; data[o + 8 + i] = m[8 + i] * rz
            data[o + 12 + i] = m[i] * x + m[4 + i] * y + m[8 + i] * z + m[12 + i]
        }
        data[o + 3] = 0f; data[o + 7] = 0f; data[o + 11] = 0f; data[o + 15] = 1f
        rgb(color, o + 16); rgb(under, o + 19); rgb(accent, o + 22)
        data[o + 25] = dx; data[o + 26] = dy; data[o + 27] = dz; data[o + 28] = cut
        data[o + 29] = skin.ordinal.toFloat(); data[o + 30] = shape.ordinal.toFloat(); data[o + 31] = gloss
        used += STRIDE
    }

    fun ball(x: Float, y: Float, z: Float, r: Float, color: Int, gloss: Float = 0.075f) =
        part(Shape.BALL, x, y, z, r, r, r, color, gloss = gloss)

    /** Chuỗi khối cầu nối các điểm thành một nét tròn mềm. */
    inline fun string(n: Int, r: (Float) -> Float, color: (Int) -> Int, at: (Float) -> Triple<Float, Float, Float>) {
        for (i in 0 until n) { val t = i / (n - 1f); val (x, y, z) = at(t); ball(x, y, z, r(t), color(i)) }
    }

    private fun rgb(c: Int, o: Int) {
        data[o] = (c shr 16 and 255) / 255f; data[o + 1] = (c shr 8 and 255) / 255f; data[o + 2] = (c and 255) / 255f
    }

    companion object {
        const val STRIDE = 32
        private fun identity() = FloatArray(16).also { it[0] = 1f; it[5] = 1f; it[10] = 1f; it[15] = 1f }
    }
}
