package vn.thucungnoi.app

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.min

enum class Act { SIT, WALK, SLEEP, TAP, HELD, PETTED, DIZZY, POUNCE, EAT, PRESS, INSIDE }

/** Hành vi của một con vật trong [world]; (x, y) là tâm của nó, đơn vị dp và giây. */
class PetSim(private val world: World, val species: Species) {
    var x = 180f; private set
    var y = 500f; private set
    var act = Act.SIT; private set
    var actTime = 0f; private set
    /** 1 là ở bên phải, -1 là bên trái. */
    var facing = 1f; private set
    /** Hướng quay người: 0 là nhìn ra ngoài, π/2 sang phải, π là quay lưng. */
    var yaw = 0.35f; private set
    var speed = 0f; private set
    /** Pha bước chân, tăng theo quãng đường đi được. */
    var stride = 0f; private set
    var clock = world.random.nextFloat() * 10f; private set
    var homeBound = false; private set

    /** Số lần còn muốn vờn đồ chơi trước khi chán. */
    private var playsLeft = 0
    private var route: List<Pair<Float, Float>> = emptyList()
    private var routeWait = 0f
    private var strolling = false
    private val flier get() = species == Species.BIRD
    /** Số điểm chim còn lượn qua trước khi đậu. */
    private var hops = 0
    private var targetX = 0f
    private var targetY = 0f
    private var rest = 4f + world.random.nextFloat() * 4f
    private var sinceCare = 0f
    private var purrIn = 0f
    private var wantYaw = 0.35f

    private val size get() = world.size
    private val index get() = world.pets.indexOf(this).coerceAtLeast(0)
    val busy get() = act != Act.SIT && act != Act.SLEEP && act != Act.INSIDE || routeWait > 0f
    internal val canJoin get() = act == Act.SIT && !homeBound && route.isEmpty()

    fun placeAt(px: Float, py: Float) { x = cx(px); y = cy(py) }

    // ---- Người dùng và cả đàn ----

    fun tap() {
        if (act == Act.HELD || act == Act.INSIDE) return
        calm(); care(); enter(Act.TAP); world.onEvent(this, PetEvent.CALL)
    }

    fun stroke() {
        care()
        if (act != Act.PETTED) { calm(); enter(Act.PETTED); purrIn = 0f } else actTime = min(actTime, 0.5f)
    }

    fun hold(px: Float, py: Float) {
        care(); calm()
        if (world.carrier === this) world.carrier = null
        if (act != Act.HELD) enter(Act.HELD)
        if (abs(px - x) > 1.5f) facing = if (px > x) 1f else -1f
        placeAt(px, py)
    }

    fun release(shaken: Boolean) {
        if (act != Act.HELD) return
        // Thả lên chuồng là cho vào ngủ.
        if (world.house != House.NONE && hypot(x - world.houseX, y - world.houseY) < world.houseR) { enter(Act.INSIDE); return }
        if (shaken) { enter(Act.DIZZY); world.onEvent(this, PetEvent.DIZZY) } else enter(Act.SIT)
    }

    fun goHome() { if (act != Act.INSIDE && act != Act.HELD) { calm(); homeBound = true; if (act != Act.WALK) enter(Act.SIT) } }
    fun nap() { if (act != Act.HELD) { calm(); enter(Act.SLEEP) } }

    fun comeOut() {
        homeBound = false
        if (act == Act.INSIDE) { placeAt(world.houseX + size * 0.3f * (index % 3 - 1), world.houseY + size * 0.4f); care(); enter(Act.SIT) }
        if (act == Act.SLEEP) { care(); enter(Act.SIT) }
    }

    internal fun interest() { playsLeft = PLAYS; if (act != Act.INSIDE) { calm(); care(); if (act == Act.SLEEP) enter(Act.SIT) } }
    /** Đang chạy cũng dừng lại để nghe. */
    internal fun attend() { if (act != Act.HELD) { calm(); care(); enter(Act.SIT) } }
    internal fun settle() { calm(); if (act == Act.WALK || act == Act.POUNCE || act == Act.EAT) enter(Act.SIT) }
    internal fun cheer() { care(); enter(Act.TAP); if (index == 0) world.onEvent(this, PetEvent.CALL) }
    /** Nhấp nhổm lúc nói, không kêu; đang chạy hay đang ăn thì vừa làm vừa nói. */
    fun chirp() { if (act == Act.SIT || act == Act.SLEEP) { care(); enter(Act.TAP) } }
    internal fun perkUp() { if (act == Act.SIT || act == Act.SLEEP) { care(); enter(Act.TAP) }; world.onEvent(this, PetEvent.CALL) }
    internal fun runLap(points: List<Pair<Float, Float>>, wait: Float) { route = points; routeWait = wait }

    // ---- Theo thời gian ----

    internal fun step(dt: Float) {
        clock += dt; actTime += dt; sinceCare += dt
        when (act) {
            Act.HELD -> { speed = 0f; wantYaw = 0f }
            Act.TAP -> { wantYaw = 0.15f * facing; if (actTime > 0.8f) enter(Act.SIT) }
            Act.PETTED -> {
                wantYaw = 0.15f * facing
                purrIn -= dt
                if (purrIn <= 0f) { purrIn = 1.3f; world.onEvent(this, PetEvent.PURR) }
                if (actTime > 2.2f) enter(Act.SIT)
            }
            Act.DIZZY -> { wantYaw = 0f; if (actTime > 3f) enter(Act.SIT) }
            Act.SLEEP -> { wantYaw = 0.7f * facing; if (actTime > rest || onErrand()) { care(); enter(Act.SIT) } }
            Act.INSIDE -> if (actTime > rest) comeOut()
            Act.EAT -> if (world.lure == null || onErrand()) enter(Act.SIT)
            Act.PRESS -> {
                wantYaw = PI.toFloat()
                if (actTime > 0.42f) world.errand?.pressed = true
                if (actTime > 0.75f) { enter(Act.SIT); world.finishErrand() }
            }
            Act.POUNCE -> pounce(dt)
            Act.SIT, Act.WALK -> think(dt)
        }
        var turn = (wantYaw - yaw) % TAU
        if (turn > PI) turn -= TAU
        if (turn < -PI) turn += TAU
        yaw += turn * min(1f, dt * 9f)
    }

    private fun onErrand() = world.errand?.runner === this

    private fun think(dt: Float) {
        val w = world
        w.errand?.let { e ->
            if (e.runner === this) {
                if (go(e.x, e.y + size * 0.62f, dt, 4f, hurry = true)) enter(Act.PRESS)
                return
            }
        }
        if (w.listener === this) { if (act == Act.WALK) enter(Act.SIT); speed = 0f; wantYaw = 0f; care(); return }
        if (homeBound) {
            if (go(w.houseX, w.houseY + size * 0.2f, dt, size * 0.2f)) { homeBound = false; enter(Act.INSIDE) }
            return
        }
        if (w.carrier === this) {
            if (go(w.homeX, w.homeY, dt, size * 0.3f)) {
                w.carrier = null; w.kickToy(0f, 0f)
                w.pets.forEach { it.playsLeft = 0 }
                care(); enter(Act.TAP); w.onEvent(this, PetEvent.CALL)
            }
            return
        }
        if (w.toy == Toy.LASER) { followLaser(dt); return }
        if (w.toy.rolls && (w.toyHeld || playsLeft > 0)) { chaseToy(dt); return }
        w.lure?.let { chaseLure(it, dt); return }
        if (route.isNotEmpty()) {
            if (routeWait > 0f) { routeWait -= dt; return }
            val (px, py) = route.first()
            // Cua góc sớm một chút cho đường chạy mềm.
            if (go(px, py, dt, size * 0.3f, pace = species.walk * 2.6f)) {
                route = route.drop(1)
                if (route.isEmpty()) stroll()
            }
            return
        }
        if (strolling) {
            if (go(targetX, targetY, dt, if (flier) size * 0.4f else 3f, pace = if (flier) species.run * 0.45f else species.walk)) {
                // Chim lượn qua vài điểm khắp màn hình rồi mới đậu xuống mép dưới.
                if (flier && hops > 0) { hops--; aim(); return }
                strolling = false; enter(Act.SIT)
            }
            return
        }
        if (act == Act.WALK) enter(Act.SIT)
        idle()
    }

    private fun followLaser(dt: Float) {
        // Đứng cạnh chấm sáng để không che chỗ đang trỏ; con thứ hai trở đi xếp sang hai bên.
        var side = if (index % 2 == 0) 1f else -1f
        val away = size * (0.75f + 0.7f * (index / 2))
        val spot = world.toyX + side * away
        if (spot < world.left + size / 2 || spot > world.right - size / 2) side = -side
        val sx = world.toyX + side * away
        if (act == Act.WALK || hypot(cx(sx) - x, cy(world.toyY) - y) > size * 0.45f) {
            if (go(sx, world.toyY, dt, 3f)) { look(world.toyX); enter(Act.SIT) }
        } else idle()
    }

    private fun chaseToy(dt: Float) {
        val d = hypot(world.toyX - x, world.toyY - y)
        if (world.toyHeld || world.carrier != null) {
            // Ngồi nhìn, chỉ chạy lại khi đồ chơi ở xa.
            if (d > size * 2.2f || act == Act.WALK && d > size * (1.2f + 0.3f * index)) go(world.toyX, world.toyY, dt, size)
            else { look(world.toyX); if (act == Act.WALK) enter(Act.SIT) }
            return
        }
        if (species == Species.CAT && d in size * 0.7f..size * 1.5f && act == Act.WALK) { look(world.toyX); enter(Act.POUNCE); return }
        if (go(world.toyX, world.toyY, dt, size * 0.35f)) reachToy()
    }

    private fun chaseLure(l: Lure, dt: Float) {
        if (l.flies) {
            // Bám theo bướm thành hàng, không con nào đè con nào.
            if (hypot(l.x - x, l.y - y) > size * (0.7f + 0.55f * index)) go(l.x, l.y, dt, size * 0.4f)
            else { look(l.x); if (act == Act.WALK) enter(Act.SIT) }
            return
        }
        val side = if (index % 2 == 0) 1f else -1f
        val row = index / 2
        if (go(l.x + side * size * 0.55f, l.y + row * size * 0.4f, dt, size * 0.12f)) { look(l.x); care(); enter(Act.EAT) }
    }

    private fun idle() {
        speed = 0f
        wantYaw = 0.35f * facing
        if (sinceCare > SLEEPY_AFTER && actTime > 6f) {
            if (world.house != House.NONE) homeBound = true else enter(Act.SLEEP)
            return
        }
        // Đang gõ hay đang bấm thì con vật ngồi yên, không chạy lại.
        if (world.toy == Toy.LASER || actTime < rest || world.sinceTouch < QUIET_AFTER_TOUCH) return
        if (world.random.nextFloat() < LAP_CHANCE) world.startLap(this) else stroll()
    }

    private fun stroll() {
        strolling = true
        if (flier) { hops = 3 + world.random.nextInt(4); aim(); return }
        land()
    }

    private fun aim() {
        if (hops == 0) { land(); return }
        targetX = cx(world.left + world.random.nextFloat() * (world.right - world.left))
        targetY = cy(world.top + world.random.nextFloat() * (world.bottom - world.top) * 0.75f)
    }

    private fun land() {
        targetX = world.slotX(index, world.random.nextFloat())
        targetY = cy(world.bottom - size / 2 - world.random.nextFloat() * size * 0.6f)
    }

    private fun pounce(dt: Float) {
        speed = 0f
        if (!world.toy.rolls || world.toyHeld || world.carrier != null || onErrand()) { enter(Act.SIT); return }
        if (actTime < 0.55f) return
        val d = hypot(world.toyX - x, world.toyY - y)
        val s = 620f * dt
        if (d <= maxOf(size * 0.35f, s)) { reachToy(); return }
        look(world.toyX); speed = 620f
        placeAt(x + (world.toyX - x) / d * s, y + (world.toyY - y) / d * s)
        if (actTime > 1.3f) enter(Act.WALK)
    }

    private fun reachToy() {
        playsLeft--
        care()
        if (species == Species.DOG && hypot(world.homeX - x, world.homeY - y) > size) {
            world.carrier = this; world.kickToy(0f, 0f); enter(Act.WALK); return
        }
        if (playsLeft <= 0) { enter(Act.SIT); return }
        // Hất đồ chơi đi rồi đuổi tiếp, hướng vào phía rộng hơn của màn hình.
        val dir = if (world.toyX > (world.left + world.right) / 2) -1f else 1f
        world.kickToy(dir * (180f + world.random.nextFloat() * 260f), (world.random.nextFloat() - 0.5f) * 260f)
        enter(Act.TAP)
    }

    /** Đi về phía (tx, ty); trả về true khi đã tới trong khoảng [near]. */
    private fun go(tx0: Float, ty0: Float, dt: Float, near: Float, pace: Float = 0f, hurry: Boolean = false): Boolean {
        val tx = cx(tx0); val ty = cy(ty0)
        val dx = tx - x; val dy = ty - y; val d = hypot(dx, dy)
        if (d <= near) { speed = 0f; return true }
        if (act != Act.WALK) enter(Act.WALK)
        val want = when {
            pace > 0f -> pace
            hurry -> (d * 4f).coerceIn(200f, 640f)
            else -> (d * 2.4f).coerceIn(species.walk, species.run)
        }
        speed += (want - speed) * min(1f, dt * 7f)
        if (abs(dx) > 4f) facing = if (dx > 0) 1f else -1f
        wantYaw = atan2(dx, dy)
        val s = min(speed * dt, d)
        x += dx / d * s; y += dy / d * s
        stride += s / size
        return d - s <= near
    }

    private fun look(tx: Float) { facing = if (tx >= x) 1f else -1f; wantYaw = 0.9f * facing }
    private fun care() { sinceCare = 0f }
    private fun calm() { route = emptyList(); routeWait = 0f; strolling = false; homeBound = false }

    private fun enter(next: Act) {
        act = next; actTime = 0f
        if (next != Act.WALK) speed = 0f
        rest = when (next) {
            Act.SLEEP, Act.INSIDE -> 60f + world.random.nextFloat() * 120f
            else -> world.energy.restMin + world.random.nextFloat() * (world.energy.restMax - world.energy.restMin)
        }
        if (next == Act.INSIDE) calm()
    }

    private fun cx(v: Float) = world.clampX(v, size / 2)
    private fun cy(v: Float) = world.clampY(v, size / 2)

    companion object {
        const val SLEEPY_AFTER = 60f
        const val QUIET_AFTER_TOUCH = 2.5f
        private const val PLAYS = 4
        private const val LAP_CHANCE = 0.6f
        private const val TAU = (2 * PI).toFloat()
    }
}
