package vn.thucungnoi.app

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.view.Choreographer
import android.view.MotionEvent
import android.view.View
import android.widget.FrameLayout
import kotlin.math.abs

/** Khung chơi thử trong ứng dụng, dùng đúng bộ hành vi và hình 3D của con vật ngoài màn hình. */
class StageView(context: Context) : FrameLayout(context) {
    private val dp = resources.displayMetrics.density
    private val world = World().apply { energy = Energy.PLAYFUL }
    private val model = ModelView(context)
    private val effects = Effects()
    private val touch = PetTouch()
    private var held: PetSim? = null
    private var last = 0L

    var config = PetConfig()
        set(value) {
            field = value
            world.size = value.size * 0.86f
            world.setFlock(value.members.map { it.species })
            bounds()
        }

    /** Ngày lễ đang hiện trong khung, và màu tối. */
    var holiday: Holiday? = null
    var night = false

    /** Diễn thử trong khung. */
    fun perform(who: Species, c: Command.Do) = world.perform(world.cast(world.pets.firstOrNull { it.species == who }, c.all), c.trick, c.times)

    private val top = object : View(context) {
        override fun onDraw(canvas: Canvas) = world.pets.forEach { p ->
            effects.around(canvas, p, p.x * dp, (p.y - p.hop) * dp, world.size * p.scale * dp)
            val name = config.member(p.species).name
            if (config.showName && name.isNotBlank() && p.act == Act.SIT) {
                effects.name(canvas, name, p.x * dp, (p.y - world.size * 0.5f - 18f) * dp, 160 * dp, 11f * dp)
            }
        }
    }

    private val frame = object : Choreographer.FrameCallback {
        override fun doFrame(now: Long) {
            Choreographer.getInstance().postFrameCallbackDelayed(this, 25L)
            if (last != 0L && now - last < 28_000_000L || width == 0) return
            if (last != 0L) world.step((now - last) / 1e9f)
            last = now
            val items = ArrayList<Placed>()
            if (config.house != House.NONE) items += placedHouse(config.house, 0, world.clock, width - 78 * dp, height * 0.5f, 72 * dp)
            world.pets.sortedBy { it.y }.forEach { items += placedPet(it, config.member(it.species), 1f, it.x * dp, (it.y - it.hop) * dp, world.size * it.scale * dp, holiday?.hat ?: Hat.NONE) }
            model.show(items)
            top.invalidate()
        }
    }

    /** Phong cảnh ít động nên vẽ riêng ở lớp dưới, thưa hơn nhiều so với đàn thú. */
    private val land = SceneView(context, 120L, 0.7f).apply {
        scene = { w, h, t ->
            listOf(
                Placed(Scenery.sky(w / h, 1 / 0.964f, 1f, t, night, holiday?.show), w / 2, h, h),
                Placed(Scenery.meadow(w / h, t, night, holiday?.show), w / 2, h, h),
            )
        }
    }

    init { addView(land); addView(model); addView(top) }

    private fun bounds() { if (width > 0) world.setBounds(8f, 30f, width / dp - 8f, height / dp - 6f) }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        bounds()
        if (oldw == 0) world.pets.forEachIndexed { i, p -> p.placeAt(world.slotX(i), world.bottom) }
    }

    /** Chỉ chạy khi màn đang hiện, để không tốn pin ở nền. */
    override fun onWindowVisibilityChanged(visibility: Int) {
        super.onWindowVisibilityChanged(visibility)
        Choreographer.getInstance().removeFrameCallback(frame)
        last = 0L
        if (visibility == VISIBLE) Choreographer.getInstance().postFrameCallback(frame)
    }

    override fun onDetachedFromWindow() {
        Choreographer.getInstance().removeFrameCallback(frame)
        super.onDetachedFromWindow()
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(e: MotionEvent): Boolean {
        val x = e.x / dp; val y = e.y / dp
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                val r = world.size / 2
                held = world.pets.sortedByDescending { it.y }.firstOrNull { abs(it.x - x) < r && abs(it.y - y) < r }
                if (held == null) return false
                parent.requestDisallowInterceptTouchEvent(true)
                touch.down(x, y)
            }
            MotionEvent.ACTION_MOVE -> when (touch.move(x, y, e.eventTime, world.size)) {
                PetTouch.Result.STROKE -> held?.stroke()
                PetTouch.Result.HOLD -> held?.hold(x, y)
                else -> Unit
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                val r = touch.up(e.eventTime)
                if (r == PetTouch.Result.TAP && e.actionMasked == MotionEvent.ACTION_UP) held?.tap()
                held?.release(r == PetTouch.Result.DROP_SHAKEN)
                held = null
            }
        }
        return true
    }
}
