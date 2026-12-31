package vn.thucungnoi.app

import kotlin.math.sqrt

/**
 * Canh lúc có người bắt đầu nói bằng cách so độ lớn của tiếng với tiếng ồn nền.
 * Phép tính rất nhẹ nên chạy suốt được, để bộ nhận giọng nói tốn pin chỉ phải chạy khi cần.
 */
class SoundGate {
    /** Độ lớn của tiếng ồn quanh máy, tự dò theo thời gian. */
    var floor = 120f; private set
    private var loudRun = 0
    /** Đã yên bao nhiêu mili giây. */
    var quietMs = 0; private set

    /** Nhận [n] mẫu 16 kHz tính từ [from]; trả về true khi vừa đủ lâu để coi là tiếng nói. */
    fun hear(pcm: ShortArray, from: Int, n: Int): Boolean {
        if (n <= 0) return false
        var sum = 0.0; var mean = 0.0
        for (i in from until from + n) mean += pcm[i]
        mean /= n
        for (i in from until from + n) { val v = pcm[i] - mean; sum += v * v }
        val rms = sqrt(sum / n).toFloat()
        val loud = rms > maxOf(QUIETEST, floor * RATIO)
        // Nền giảm nhanh, tăng chậm: tiếng nói vài giây không bị coi là ồn, còn quạt hay xe thì có.
        floor += (rms - floor) * if (rms < floor) 0.25f else 0.015f
        floor = floor.coerceIn(5f, 4000f)
        loudRun = if (loud) loudRun + 1 else 0
        quietMs = if (loud) 0 else quietMs + n / (RATE / 1000)
        return loudRun == NEEDED
    }

    fun rearm() { loudRun = 0; quietMs = 0 }

    companion object {
        const val RATE = 16_000
        /** Mỗi lần xét một đoạn dài 100 mili giây. */
        const val STEP = RATE / 10
        private const val QUIETEST = 140f
        private const val RATIO = 2.4f
        private const val NEEDED = 2
    }
}
