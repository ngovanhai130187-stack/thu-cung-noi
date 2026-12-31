package vn.thucungnoi.app

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.PixelFormat
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.SystemClock
import android.view.Choreographer
import android.view.Gravity
import android.view.MotionEvent
import android.view.VelocityTracker
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowInsets
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.TextView
import java.time.LocalDate
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/** Chỗ đặt mô hình con vật trong khung có tâm (cx, cy); mọi số là điểm ảnh. */
fun placedPet(sim: PetSim, who: Member, weather: Float, cx: Float, cy: Float, size: Float, hat: Hat = Hat.NONE) =
    Placed(Models.pet(sim, who.style, hat) + if (sim.skyK > 0f) Models.weather(sim.sky, sim.skyK, sim.clock) else Models.weather(who.weather, weather, sim.clock), cx, cy + size * 0.44f, size * 0.88f)

fun placedHouse(kind: House, guests: Int, t: Float, cx: Float, cy: Float, size: Float) =
    Placed(Models.house(kind, guests, t), cx, cy + size * 0.55f, size * 1.12f)

/**
 * Mỗi con vật, đồ chơi, đồ dụ và chuồng là một cửa sổ nhỏ vừa bằng hình vẽ,
 * nên mọi chỗ khác trên màn hình vẫn bấm được bình thường.
 */
class PetOverlay(private val context: Context, private var config: PetConfig, private val onCall: () -> Unit) {
    private val wm = context.getSystemService(WindowManager::class.java)
    private val dp = context.resources.displayMetrics.density
    private val sounds = PetSounds()
    private val world = World { pet, event -> if (config.sound) sounds.play(pet.species, event) }
    private val pets = LinkedHashMap<PetSim, Floating<PetView>>()
    private val toy = Floating(ToyView(), "Đồ chơi")
    private val lure = Floating(LureView(), "Đồ dụ")
    private val house = Floating(HouseView(), "Chuồng")
    private val badge = Floating(ImageView(context).apply { contentDescription = "Ứng dụng sắp mở" }, "Ứng dụng sắp mở")
    private val bubble = Floating(TextView(context).apply {
        setTextColor(0xFF2B2320.toInt()); textSize = 14f; gravity = Gravity.CENTER; maxLines = 5
        val h = (12 * dp).roundToInt(); val v = (8 * dp).roundToInt()
        setPadding(h, v, h, v)
        background = GradientDrawable().apply { setColor(0xF7FFFFFF.toInt()); cornerRadius = 16 * dp; setStroke((1 * dp).roundToInt(), 0x33000000) }
        setOnClickListener { saying = null; kick() }
    }, "Lời nói")
    /** Cảnh lễ phủ cả màn hình, chạm xuyên qua được. */
    private val festival = Floating(ModelView(context, 0.5f), "Cảnh ngày lễ", through = true)
    private var today: LocalDate? = null
    private var season: Coming? = null
    private var festK = 0f
    private var festDrawnAt = 0L
    private var greetFor = 0f
    /** Cảnh người dùng vừa bảo con vật làm ra, còn [askedFor] giây; [askedBy] là những con đang diễn. */
    private var asked: Show? = null
    private var askedFor = 0f
    private var askedBy = emptyList<PetSim>()
    private var askedFrom = emptyList<Pair<Float, Float>>()
    /** Máy đang tiết kiệm pin hay đang nóng: vẽ thưa hơn, bỏ thời tiết và cảnh lễ. */
    var saver = false
    private var saying: PetSim? = null
    private var sayingUntil = 0L
    private val handler = android.os.Handler(context.mainLooper)
    private var alive = false
    private var lastFrame = 0L
    private var measuredAt = 0L

    private val frame = Choreographer.FrameCallback { tick(it) }
    private val slowTick = Runnable { if (alive) Choreographer.getInstance().postFrameCallback(frame) }

    fun show() {
        world.setFlock(config.members.map { it.species })
        configure(config)
        house.sync(config.house != House.NONE, world.houseX, world.houseY)
        world.pets.forEach { it.placeAt(world.slotX(world.pets.indexOf(it)), world.bottom) }
        alive = true
        moveWindows()
        Choreographer.getInstance().postFrameCallback(frame)
    }

    fun apply(next: PetConfig) {
        if (next == config) return
        configure(next)
        kick()
    }

    /** Vừa mở khóa trong mùa lễ thì cảnh lễ hiện vài giây, cách nhau ít nhất nửa giờ. */
    fun greet() {
        val now = SystemClock.elapsedRealtime()
        if (!alive || greetedAt != 0L && now - greetedAt < GREET_EVERY_MS) return
        measure()
        if (season == null || !config.festive || saver) return
        greetedAt = now; greetFor = GREET_S
        kick()
    }

    private val hat get() = if (config.festive) season?.holiday?.hat ?: Hat.NONE else Hat.NONE

    /** Hiện lúc vừa mở khóa và từng đợt ngắn khi máy rảnh; người dùng chạm là tan đi. */
    private fun drawFestival(dt: Float, now: Long) {
        val s = season?.takeIf { config.festive && !saver }
        if (greetFor > 0f) { greetFor -= dt; if (world.sinceTouch < 0.3f && greetFor < GREET_S - 2.5f) greetFor = 0f }
        val idle = world.sinceTouch - World.IDLE_AFTER
        val on = s != null && (greetFor > 0f || idle > 0f && idle < 3 * FEST_CYCLE && idle % FEST_CYCLE < FEST_SPELL && world.errand == null && world.listener == null)
        if (asked != null) {
            askedFor -= dt
            if (world.sinceTouch < 0.3f && askedFor < ASKED_S - 2.5f) askedFor = 0f
        }
        festK = (festK + (if (on || askedFor > 0f) dt else -dt * 1.6f) / 0.8f).coerceIn(0f, 1f)
        if (festK <= 0f && askedFor <= 0f) asked = null
        val own = asked
        val show = own ?: s?.holiday?.show
        festival.sync(festK > 0f && show != null, festival.wide / 2, festival.tall / 2)
        if (festK <= 0f || show == null || now - festDrawnAt < (FEST_MS - 6) * 1_000_000) return
        festDrawnAt = now
        val w = festival.view.width.toFloat(); val h = festival.view.height.toFloat()
        if (w <= 0f) return
        val scene = if (own != null) {
            // Pháo bay lên từ đúng chỗ con vật đang đứng lúc bắt đầu.
            val t = ASKED_S - askedFor
            if (askedFrom.isEmpty()) askedFrom = askedBy.map { (it.x * dp / w - 0.5f) to ((h - (it.y - config.size * 0.4f) * dp) / w / 0.964f).coerceAtLeast(0f) }
            Scenery.festival(own, festK, if (own == Show.FIREWORKS) t else t + 20f, tall(w, h), false, askedFrom)
        } else Scenery.festival(show, festK, world.clock, tall(w, h), s != null && s.days in -3..1) // Pháo hoa ngày Tết chỉ bắn quanh giao thừa.
        festival.view.show(listOf(Placed(scene, w / 2, h, w)))
    }

    fun heardVolume() { world.heardVolume(); kick() }
    /** Con được gọi đứng lại quay ra nghe; không nói con nào thì chọn con gần giữa màn hình. */
    fun listen(who: Species? = null) { world.listen(world.pets.firstOrNull { it.species == who }); kick() }
    fun stopListening() { world.stopListening(); kick() }
    fun anyone(): Species? = world.talker()?.species

    /** Hiện bong bóng lời nói đi theo con [who], hoặc con đang nghe, trong [ms] mili giây. */
    fun say(who: Species?, line: String, ms: Long) {
        val pet = world.pets.firstOrNull { it.species == who } ?: world.listener ?: world.talker() ?: world.pets.firstOrNull() ?: return
        if (pet.act == Act.INSIDE) pet.comeOut()
        saying = pet; sayingUntil = SystemClock.uptimeMillis() + ms
        val v = bubble.view
        v.text = line
        val most = minOf(240 * dp, (world.right - world.left) * dp).roundToInt()
        v.measure(View.MeasureSpec.makeMeasureSpec(most, View.MeasureSpec.AT_MOST), View.MeasureSpec.UNSPECIFIED)
        bubble.resize(v.measuredWidth / dp, v.measuredHeight / dp)
        pet.chirp()
        kick()
    }
    private fun petOf(who: Species?) = world.pets.firstOrNull { it.species == who }
    /** Chỉ con [who], hoặc cả đàn khi không nói con nào. */
    fun callHome(who: Species? = null) { world.callHome(petOf(who)); kick() }
    fun letOut(who: Species? = null) { world.letOut(petOf(who)); kick() }

    /** Con [who], con đang nghe hoặc cả đàn diễn theo lời người dùng. Trả về false nếu không có con nào. */
    fun perform(who: Species?, c: Command.Do): Boolean {
        if (!alive) return false
        val cast = world.cast(petOf(who), c.all)
        val lead = cast.firstOrNull() ?: return false
        val line = c.trick.reply(lead.species)
        say(lead.species, line, 1800L + line.length * 60L)
        world.perform(cast, c.trick, c.times)
        if (c.trick == Trick.RESET) askedFor = 0f
        c.trick.show?.let { asked = it; askedFor = ASKED_S; askedBy = cast; askedFrom = emptyList(); festK = 0f }
        kick()
        return true
    }

    /** Hiện biểu tượng giữa màn hình rồi cho một con chạy tới bấm. */
    fun fetch(icon: Drawable, onPress: () -> Unit): Boolean {
        if (!alive) return false
        val x = (world.left + world.right) / 2; val y = world.top + (world.bottom - world.top) * 0.38f
        badge.view.setImageDrawable(icon)
        if (!world.sendTo(x, y) { onPress(); kick() }) return false
        kick()
        return true
    }

    fun remeasureSoon() { handler.post { if (alive) { measure(); kick() } } }

    fun remove() {
        alive = false
        Choreographer.getInstance().removeFrameCallback(frame)
        handler.removeCallbacksAndMessages(null)
        (pets.values + toy + lure + house + badge + bubble + festival).forEach { it.drop() }
        sounds.close()
    }

    /** Tắt màn hình thì ngừng vẽ nhưng giữ nguyên chỗ đứng. */
    fun setPaused(paused: Boolean) {
        if (alive != paused) return
        alive = !paused
        lastFrame = 0L
        if (paused) {
            Choreographer.getInstance().removeFrameCallback(frame)
            handler.removeCallbacks(slowTick)
        } else kick()
    }

    private fun configure(next: PetConfig) {
        config = next
        world.size = next.size
        world.energy = next.energy
        world.lureOn = next.lure
        measure()
        world.setFlock(next.members.map { it.species })
        world.chooseHouse(next.house)
        world.chooseToy(next.toy)
        (pets.keys - world.pets.toSet()).forEach { pets.remove(it)?.drop() }
        world.pets.forEach { sim -> pets.getOrPut(sim) { Floating(PetView(sim), sim.species.label) }}
        toy.resize(TOY_BOX, TOY_BOX)
        lure.resize(next.size * 0.8f, next.size * 0.8f)
        house.resize(next.size * HOUSE_BOX, next.size * HOUSE_BOX)
        badge.resize(BADGE, BADGE)
    }

    /** Vùng con vật được đi lại: toàn màn hình trừ thanh hệ thống và phần khuyết. */
    private fun measure() {
        val m = wm.currentWindowMetrics
        festival.resize(m.bounds.width() / dp, m.bounds.height() / dp)
        val day = LocalDate.now()
        if (day != today) { today = day; season = Holidays.season(day) }
        val i = m.windowInsets.getInsetsIgnoringVisibility(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout())
        world.setBounds(
            i.left / dp, i.top / dp,
            (m.bounds.width() - i.right) / dp, (m.bounds.height() - i.bottom) / dp,
        )
    }

    private fun tick(now: Long) {
        if (!alive) return
        Choreographer.getInstance().removeFrameCallback(frame)
        // Màn 120 Hz thì lúc nhanh nhất cũng chỉ vẽ 60 hình một giây.
        if (lastFrame != 0L && now - lastFrame < 10_500_000L) { Choreographer.getInstance().postFrameCallback(frame); return }
        val dt = if (lastFrame == 0L) 0f else (now - lastFrame) / 1e9f
        lastFrame = now
        // Thanh điều hướng có thể đổi chiều cao mà cửa sổ nổi không được báo.
        if (now - measuredAt > REMEASURE_NS) { measuredAt = now; measure() }
        world.step(dt)
        if (!alive) return
        drawFestival(dt.coerceAtMost(0.1f), now)
        moveWindows()
        // Trong lúc chạy ở trên có thể đã có lời gọi vẽ gấp; giữ đúng một lượt chờ.
        Choreographer.getInstance().removeFrameCallback(frame); handler.removeCallbacks(slowTick)
        val pace = world.frameMs(::weathered).let { if (festK > 0f || greetFor > 0f) minOf(it, FEST_MS) else it }
        val gap = if (saver && pace > 16L) pace * 2 else pace
        // Hẹn sớm hơn vài mili giây để rơi đúng vào nhịp màn hình cần vẽ, các nhịp ở giữa máy được nghỉ.
        if (gap <= 16L) Choreographer.getInstance().postFrameCallback(frame)
        else handler.postDelayed(slowTick, (gap - 6 - (System.nanoTime() - now) / 1_000_000).coerceAtLeast(1))
    }

    private fun weathered(sim: PetSim) = !saver && world.weather > 0f && config.member(sim.species).weather != Weather.NONE

    /** Bỏ nhịp chậm đang chờ để phản hồi ngay. */
    private fun kick() {
        if (!alive) return
        handler.removeCallbacks(slowTick)
        Choreographer.getInstance().removeFrameCallback(frame)
        Choreographer.getInstance().postFrameCallback(frame)
    }

    private fun moveWindows() {
        // Thứ tự thêm cửa sổ là thứ tự chồng lớp: chuồng dưới cùng.
        house.sync(config.house != House.NONE, world.houseX, world.houseY)
        house.view.draw3d()
        val now = lastFrame / 1_000_000
        val l = world.lure
        lure.sync(l != null, l?.x ?: 0f, l?.y ?: 0f)
        if (l != null) lure.view.draw3d(l, now)
        val e = world.errand
        badge.sync(e != null, e?.x ?: 0f, e?.y ?: 0f)
        if (e != null) {
            val pop = min(1f, e.age * 5f)
            val k = if (e.pressed) 0.82f else pop * (1f + 0.04f * sin(e.age * 6f))
            badge.view.scaleX = k; badge.view.scaleY = k
        }
        pets.forEach { (sim, win) ->
            val box = config.size * PET_BOX * sim.scale
            win.resize(box, box)
            win.sync(sim.act != Act.INSIDE, sim.x, sim.y - sim.hop)
            if (sim.act != Act.INSIDE) win.view.draw3d(now)
        }
        val talker = saying?.takeIf { it in world.pets && it.act != Act.INSIDE && SystemClock.uptimeMillis() < sayingUntil }
        saying = talker
        if (talker != null) {
            val halfW = bubble.wide / 2; val halfH = bubble.tall / 2
            val r = config.size * 0.72f * talker.scale
            val above = talker.y - talker.hop - r - halfH
            // Sát mép trên thì bong bóng nằm dưới chân.
            bubble.sync(true, world.clampX(talker.x, halfW), if (above - halfH < world.top) talker.y + r + halfH else above)
        } else bubble.sync(false, 0f, 0f)
        toy.sync(world.toy != Toy.NONE, world.toyX, world.toyY)
        if (world.toy != Toy.NONE) toy.view.draw3d(now)
    }

    /** Một cửa sổ nổi, chỉ được thêm vào khi cần lần đầu; lúc ẩn thì không chắn chạm. */
    private inner class Floating<V : View>(val view: V, name: String, through: Boolean = false) {
        private var added = false
        private var changed = true
        private val lp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
                WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED or
                if (through) WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE else WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH,
            PixelFormat.TRANSLUCENT,
        ).apply {
            @SuppressLint("RtlHardcoded")
            gravity = Gravity.TOP or Gravity.LEFT
            title = name
            // Android chặn chạm vào ứng dụng bên dưới nếu cửa sổ phủ lên đậm quá 80%.
            if (through) alpha = 0.78f
            fitInsetsTypes = 0
            layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
            if (Build.VERSION.SDK_INT >= 34) setCanPlayMoveAnimation(false)
        }

        val wide get() = lp.width / dp
        val tall get() = lp.height / dp

        fun resize(wDp: Float, hDp: Float) {
            val w = (wDp * dp).roundToInt(); val h = (hDp * dp).roundToInt()
            if (w != lp.width || h != lp.height) { lp.width = w; lp.height = h; changed = true }
        }

        /** Đặt tâm cửa sổ tại (x, y) dp. */
        fun sync(visible: Boolean, x: Float, y: Float) {
            val v = if (visible) View.VISIBLE else View.GONE
            if (view.visibility != v) view.visibility = v
            if (!visible) return
            val nx = (x * dp - lp.width / 2f).roundToInt(); val ny = (y * dp - lp.height / 2f).roundToInt()
            if (nx != lp.x || ny != lp.y) { lp.x = nx; lp.y = ny; changed = true }
            if (!added) { wm.addView(view, lp); added = true } else if (changed) wm.updateViewLayout(view, lp)
            changed = false
        }

        fun drop() { if (added) wm.removeViewImmediate(view); added = false }
    }

    @SuppressLint("ViewConstructor", "ClickableViewAccessibility")
    private inner class PetView(private val sim: PetSim) : FrameLayout(context) {
        private val model = ModelView(context)
        private val effects = Effects()
        private val touch = PetTouch()
        private var lastTap = 0L
        private var drawnAt = 0L
        private var drawnAct: Act? = null
        private var drawnMember: Member? = null
        private val top = object : View(context) {
            override fun onDraw(canvas: Canvas) {
                effects.around(canvas, sim, width / 2f, height / 2f, config.size * sim.scale * dp)
                val name = config.member(sim.species).name
                val resting = sim.act == Act.SIT && sim.actTime in 1.5f..6f || sim.act == Act.PETTED
                if (config.showName && name.isNotBlank() && resting) effects.name(canvas, name, width / 2f, 0f, width.toFloat(), 11f * dp)
            }
        }

        init {
            addView(model); addView(top)
            contentDescription = sim.species.label
        }

        /** Con đang chạy vẽ đều, con ngồi yên hay ngủ chỉ vẽ lại vài lần mỗi giây. */
        fun draw3d(now: Long) {
            if (width == 0) return
            val member = config.member(sim.species)
            if (sim.act == drawnAct && member == drawnMember && now - drawnAt < sim.frameMs(weathered(sim)) - 6) return
            drawnAt = now; drawnAct = sim.act; drawnMember = member
            model.show(listOf(placedPet(sim, member, if (sim.act == Act.HELD || saver) 0f else world.weather, width / 2f, height / 2f, config.size * sim.scale * dp, hat)))
            top.invalidate()
        }

        override fun onTouchEvent(e: MotionEvent): Boolean {
            val x = e.rawX / dp; val y = e.rawY / dp
            when (e.actionMasked) {
                MotionEvent.ACTION_OUTSIDE -> { world.screenTouched(); return false }
                MotionEvent.ACTION_DOWN -> { touch.down(x, y); world.screenTouched() }
                MotionEvent.ACTION_MOVE -> when (touch.move(x, y, e.eventTime, config.size)) {
                    PetTouch.Result.STROKE -> sim.stroke()
                    PetTouch.Result.HOLD -> sim.hold(x, y)
                    else -> Unit
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> when (touch.up(e.eventTime)) {
                    PetTouch.Result.TAP -> if (e.actionMasked == MotionEvent.ACTION_UP) {
                        val twice = e.eventTime - lastTap < ViewConfiguration.getDoubleTapTimeout() + 100
                        lastTap = if (twice) 0L else e.eventTime
                        if (twice) { world.listen(sim); onCall() } else sim.tap()
                    }
                    PetTouch.Result.DROP -> sim.release(shaken = false)
                    PetTouch.Result.DROP_SHAKEN -> sim.release(shaken = true)
                    else -> Unit
                }
            }
            kick()
            return true
        }
    }

    @SuppressLint("ViewConstructor", "ClickableViewAccessibility")
    private inner class HouseView : FrameLayout(context) {
        private val model = ModelView(context)
        private var downX = 0f; private var downY = 0f; private var moved = false
        private var drawn: Any? = null
        private var drawnAt = 0f

        init { addView(model); contentDescription = "Chuồng" }

        fun draw3d() {
            if (config.house == House.NONE || width == 0) return
            // Chuồng trống thì đứng yên, chỉ vẽ một lần; có con ở trong mới có khói bay.
            val look = listOf(config.house, world.inside, config.size, width)
            if (look == drawn && (world.inside == 0 || world.clock - drawnAt < 0.2f)) return
            drawn = look; drawnAt = world.clock
            model.show(listOf(placedHouse(config.house, world.inside, world.clock, width / 2f, height / 2f, config.size * dp)))
        }

        override fun onTouchEvent(e: MotionEvent): Boolean {
            when (e.actionMasked) {
                MotionEvent.ACTION_OUTSIDE -> return false
                MotionEvent.ACTION_DOWN -> { downX = e.rawX; downY = e.rawY; moved = false }
                MotionEvent.ACTION_MOVE -> {
                    if (abs(e.rawX - downX) + abs(e.rawY - downY) > 12 * dp) moved = true
                    if (moved) world.moveHouse(e.rawX / dp, e.rawY / dp)
                }
                MotionEvent.ACTION_UP -> if (!moved) world.tapHouse()
            }
            kick()
            return true
        }
    }

    @SuppressLint("ViewConstructor", "ClickableViewAccessibility")
    private inner class LureView : FrameLayout(context) {
        private val model = ModelView(context)
        private var drawnAt = 0L
        private var drawn: Lure? = null
        init { addView(model) }
        fun draw3d(l: Lure, now: Long) {
            if (width == 0) return
            if (l === drawn && now - drawnAt < if (l.flies) 27 else 60) return
            drawn = l; drawnAt = now
            model.show(listOf(Placed(Models.lure(l), width / 2f, height * 0.84f, height * 0.95f)))
        }
        override fun onTouchEvent(e: MotionEvent): Boolean {
            if (e.actionMasked == MotionEvent.ACTION_DOWN) { world.screenTouched(); kick() }
            return e.actionMasked != MotionEvent.ACTION_OUTSIDE
        }
    }

    @SuppressLint("ViewConstructor", "ClickableViewAccessibility")
    private inner class ToyView : FrameLayout(context) {
        private val model = ModelView(context)
        private val effects = Effects()
        private var tracker: VelocityTracker? = null
        private val dot = object : View(context) {
            override fun onDraw(canvas: Canvas) = effects.laser(canvas, width / 2f, height / 2f, 15f * dp, world.clock)
        }

        init { addView(model); addView(dot) }

        private var drawnToy: Toy? = null
        private var drawnSpin = 0f
        private var dotAt = 0L

        fun draw3d(now: Long) {
            if (width == 0) return
            val laser = world.toy == Toy.LASER
            // Bóng đứng yên thì không cần vẽ lại; chấm laser chỉ nhấp nháy nhẹ.
            if (drawnToy == world.toy && if (laser) now - dotAt < 94 else drawnSpin == world.toySpin) return
            drawnToy = world.toy; drawnSpin = world.toySpin; dotAt = now
            model.visibility = if (laser) GONE else VISIBLE
            dot.visibility = if (laser) VISIBLE else GONE
            if (laser) dot.invalidate()
            else model.show(listOf(Placed(Models.toy(world.toy, world.toySpin), width / 2f, height * 0.82f, height * 0.86f)))
        }

        override fun onTouchEvent(e: MotionEvent): Boolean {
            if (e.actionMasked == MotionEvent.ACTION_OUTSIDE) return false
            if (e.actionMasked == MotionEvent.ACTION_DOWN) { tracker?.recycle(); tracker = VelocityTracker.obtain() }
            // Cửa sổ chạy theo ngón tay nên phải đo vận tốc theo tọa độ màn hình.
            val screen = MotionEvent.obtain(e).apply { setLocation(e.rawX, e.rawY) }
            tracker?.addMovement(screen)
            screen.recycle()
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE -> world.holdToy(e.rawX / dp, e.rawY / dp)
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    val v = tracker
                    v?.computeCurrentVelocity(1000)
                    world.releaseToy((v?.xVelocity ?: 0f) / dp, (v?.yVelocity ?: 0f) / dp)
                    v?.recycle(); tracker = null
                }
            }
            kick()
            return true
        }
    }

    private companion object {
        /** Giữ chung cho cả tiến trình, vì cửa sổ bị dựng lại mỗi lần xoay máy hay ẩn hiện. */
        var greetedAt = 0L
        const val GREET_EVERY_MS = 30 * 60_000L
        const val GREET_S = 7f
        const val ASKED_S = 11f
        const val FEST_CYCLE = 120f
        const val FEST_SPELL = 14f
        const val FEST_MS = 40L
        const val PET_BOX = 1.4f
        const val HOUSE_BOX = 1.9f
        const val TOY_BOX = 48f
        const val BADGE = 64f
        const val REMEASURE_NS = 5_000_000_000L
    }
}
