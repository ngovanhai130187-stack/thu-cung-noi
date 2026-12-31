package vn.thucungnoi.app

import android.annotation.SuppressLint
import android.content.Context
import android.view.Choreographer

/** Cảnh 3D tự chạy, vẽ thưa và ở độ phân giải thấp hơn màn hình để đỡ tốn pin. Chỉ chạy khi đang hiện. */
@SuppressLint("ViewConstructor")
class SceneView(context: Context, private val gapMs: Long, quality: Float = 0.75f) : ModelView(context, quality) {
    /** Nhận rộng, cao (điểm ảnh) và số giây đã chạy. */
    var scene: (Float, Float, Float) -> List<Placed> = { _, _, _ -> emptyList() }
        set(value) { field = value; drawnAt = 0L }
    private var start = 0L
    private var drawnAt = 0L

    private val frame = object : Choreographer.FrameCallback {
        override fun doFrame(now: Long) {
            if (start == 0L) start = now
            if (width > 0 && now - drawnAt >= (gapMs - 6) * 1_000_000) { drawnAt = now; show(scene(width.toFloat(), height.toFloat(), (now - start) / 1e9f)) }
            Choreographer.getInstance().postFrameCallbackDelayed(this, (gapMs - 8).coerceAtLeast(1))
        }
    }

    override fun onWindowVisibilityChanged(visibility: Int) {
        super.onWindowVisibilityChanged(visibility)
        Choreographer.getInstance().removeFrameCallback(frame)
        if (visibility == VISIBLE) Choreographer.getInstance().postFrameCallback(frame)
    }

    override fun onDetachedFromWindow() {
        Choreographer.getInstance().removeFrameCallback(frame)
        super.onDetachedFromWindow()
    }
}

/** Đơn vị của các cảnh toàn màn hình là chiều rộng; máy quay nhìn nghiêng nên chiều cao hụt đi một chút. */
fun tall(w: Float, h: Float) = h / w / 0.964f
