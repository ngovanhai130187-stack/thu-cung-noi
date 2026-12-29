package vn.thucungnoi.app

import kotlin.math.cos
import kotlin.math.sin

/** Máy quay song song, nhìn hơi từ trên xuống. */
object Camera {
    private const val PITCH = 0.27f
    /** Hướng từ vật tới người xem. */
    val eye = floatArrayOf(0f, sin(PITCH), cos(PITCH))

    /** Ma trận đưa gốc tọa độ của vật về điểm ảnh (px, py) trong khung [w]×[h], mỗi đơn vị dài [unit] điểm ảnh. */
    fun view(px: Float, py: Float, unit: Float, w: Float, h: Float): FloatArray {
        val sx = 2 * unit / w; val sy = 2 * unit / h
        val c = cos(PITCH); val s = sin(PITCH)
        return floatArrayOf(
            sx, 0f, 0f, 0f,
            0f, sy * c, -s * 0.2f, 0f,
            0f, -sy * s, -c * 0.2f, 0f,
            2 * px / w - 1, 1 - 2 * py / h, 0f, 1f,
        )
    }
}
