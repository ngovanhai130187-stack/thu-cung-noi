package vn.thucungnoi.app

import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

enum class Toy(val label: String) {
    NONE("Không"), LASER("Chấm laser"), BALL("Bóng"), YARN("Cuộn len");

    val rolls get() = this == BALL || this == YARN
}

enum class House(val label: String) { NONE("Không"), BARN("Chuồng gỗ"), MUSHROOM("Nhà nấm"), IGLOO("Lều tuyết") }

/** Mức hiếu động: nghỉ bao lâu giữa hai lần chạy, tính bằng giây. */
enum class Energy(val label: String, val restMin: Float, val restMax: Float) {
    CALM("Trầm", 40f, 90f), NORMAL("Vừa", 14f, 35f), PLAYFUL("Nghịch", 5f, 14f)
}

enum class PetEvent { CALL, PURR, DIZZY }

enum class LureKind { FISH, BONE, MELON, CARROT, COOKIE, CHEESE, WORM, BUTTERFLY }

/** Thời tiết riêng của từng con, hiện quanh nó khi máy rảnh. */
enum class Weather(val label: String) { NONE("Không"), LEAVES("Lá rơi"), WIND("Gió"), RAIN("Mưa") }

/** [guests] là những con được mời ăn theo lời người dùng; null là con nào cũng được. */
class Lure(val kind: LureKind, var x: Float, var y: Float, val guests: List<PetSim>? = null) {
    var age = 0f
    var eaten = 0f
    /** Quãng đường bướm đã bay dọc mép màn hình. */
    var travelled = 0f
    var direction = 1f
    val flies get() = kind == LureKind.BUTTERFLY
}

/** Việc sai một con vật chạy tới biểu tượng ứng dụng và bấm mở. */
class Errand(val x: Float, val y: Float, val runner: PetSim, val onPress: () -> Unit) {
    var age = 0f
    var pressed = false
}

/**
 * Cả đàn, đồ chơi, chuồng và đồ dụ trên cùng một màn hình.
 * Đơn vị là dp và giây. Không dùng lớp nào của Android để chạy thử được trên máy tính.
 */
class World(
    val random: Random = Random.Default,
    val onEvent: (PetSim, PetEvent) -> Unit = { _, _ -> },
) {
    var size = 72f
    var energy = Energy.NORMAL
    var lureOn = false

    var left = 0f; private set
    var top = 0f; private set
    var right = 360f; private set
    var bottom = 700f; private set

    val pets = mutableListOf<PetSim>()
    var clock = 0f; private set
    var sinceTouch = 100f; private set

    var toy = Toy.NONE; private set
    var toyX = 0f; internal set
    var toyY = 0f; internal set
    var toySpin = 0f; private set
    var toyHeld = false; private set
    var carrier: PetSim? = null; internal set
    var homeX = 0f; private set
    var homeY = 0f; private set
    private var toyVx = 0f
    private var toyVy = 0f

    var house = House.NONE; private set
    var houseX = 0f; private set
    var houseY = 0f; private set
    val houseR get() = size * 0.85f

    var lure: Lure? = null; private set
    private var lureIn = 0f
    /** Đã thả mấy món kể từ lần chạm gần nhất. */
    private var lures = 0
    var errand: Errand? = null; private set
    /** Con đang đứng lại nghe người dùng gọi tên ứng dụng. */
    var listener: PetSim? = null; private set
    private var listenFor = 0f

    /** Độ rõ của thời tiết, 0 đến 1: hiện từng đợt khi không ai chạm, chạm là tắt ngay. */
    val weather: Float get() {
        val t = sinceTouch - IDLE_AFTER
        if (t <= 0f || errand != null || listener != null) return 0f
        // Máy để yên lâu, như lúc đọc báo hay xem phim, thì hiện thưa hẳn cho đỡ nóng máy.
        val p = if (t < 3 * WEATHER_CYCLE) t % WEATHER_CYCLE else t % LONG_CYCLE
        return minOf(p, WEATHER_SPELL - p, 1f).coerceAtLeast(0f)
    }

    val toyMoving get() = toy.rolls && !toyHeld && carrier == null && hypot(toyVx, toyVy) > 0f
    val inside get() = pets.count { it.act == Act.INSIDE }
    /** Đang có thứ chuyển động nên cần vẽ mượt. */
    val busy get() = pets.any { it.busy } || toyMoving || toyHeld || lure?.flies == true || errand != null
    /** Nhịp chung của cả đàn, theo thứ động nhiều nhất. [weather] cho biết con nào đang có thời tiết. */
    fun frameMs(weather: (PetSim) -> Boolean): Long {
        val own = when {
            toyHeld || errand != null -> 16L
            toyMoving || lure?.flies == true -> 33L
            lure != null -> 66L
            toy == Toy.LASER -> 100L
            inside > 0 -> 200L
            else -> 1000L
        }
        return minOf(own, pets.minOfOrNull { it.frameMs(weather(it)) } ?: 1000L)
    }

    fun setFlock(species: List<Species>) {
        if (species == pets.map { it.species }) return
        val kept = species.map { s -> pets.firstOrNull { it.species == s } ?: PetSim(this, s) }
        val fresh = kept.filter { it !in pets }
        pets.clear(); pets += kept
        if (carrier !in pets) carrier = null
        errand?.let { if (it.runner !in pets) errand = null }
        if (listener !in pets) listener = null
        fresh.forEach { it.placeAt(slotX(pets.indexOf(it)), bottom - size) }
    }

    fun setBounds(l: Float, t: Float, r: Float, b: Float) {
        left = l; top = t; right = maxOf(r, l + 1f); bottom = maxOf(b, t + 1f)
        pets.forEach { it.placeAt(it.x, it.y) }
        toyX = clampX(toyX, TOY_R); toyY = clampY(toyY, TOY_R)
        homeX = clampX(homeX, TOY_R); homeY = clampY(homeY, TOY_R)
        houseX = clampX(houseX, houseR); houseY = clampY(houseY, houseR)
    }

    // ---- Đồ chơi ----

    fun chooseToy(next: Toy) {
        if (next == toy) return
        toy = next
        carrier = null; toyHeld = false; toyVx = 0f; toyVy = 0f
        lure = null
        if (next == Toy.NONE) { pets.forEach { it.settle() }; return }
        toyX = clampX((left + right) / 2, TOY_R)
        toyY = clampY(bottom - size * 1.8f, TOY_R)
        homeX = toyX; homeY = toyY
        pets.forEach { it.interest() }
    }

    fun holdToy(px: Float, py: Float) {
        if (toy == Toy.NONE) return
        toyHeld = true; carrier = null
        toyX = clampX(px, TOY_R); toyY = clampY(py, TOY_R)
        pets.forEach { it.interest() }
    }

    fun releaseToy(vx: Float, vy: Float) {
        toyHeld = false
        homeX = toyX; homeY = toyY
        pets.forEach { it.interest() }
        if (toy.rolls) {
            val v = hypot(vx, vy)
            val k = if (v > MAX_THROW) MAX_THROW / v else 1f
            kickToy(vx * k, vy * k)
        }
    }

    internal fun kickToy(vx: Float, vy: Float) { toyVx = vx; toyVy = vy }

    // ---- Chuồng ----

    fun chooseHouse(next: House) {
        if (next == house) return
        if (house == House.NONE) { houseX = clampX(left + houseR, houseR); houseY = clampY(bottom - houseR, houseR) }
        house = next
        if (next == House.NONE) letOut()
    }

    fun moveHouse(px: Float, py: Float) { houseX = clampX(px, houseR); houseY = clampY(py, houseR) }

    /** Có con nào ở ngoài thì gọi hết về; tất cả đã ở trong thì thả ra. */
    fun tapHouse() { if (inside < pets.size) callHome() else letOut() }

    /** Chỉ [pet] về ngủ; không nói con nào thì cả đàn. */
    fun callHome(pet: PetSim? = null) {
        if (pet != null) { if (house == House.NONE) pet.nap() else pet.goHome(); return }
        if (house == House.NONE) { pets.forEach { it.nap() }; return }
        lure = null
        pets.forEach { it.goHome() }
    }

    fun letOut(pet: PetSim? = null) { if (pet != null) pet.comeOut() else pets.forEach { it.comeOut() } }

    // ---- Diễn theo lời nói ----

    /** Những con sẽ diễn: cả đàn, con được gọi tên, con đang nghe, hoặc con gần giữa màn hình nhất. */
    fun cast(pet: PetSim?, all: Boolean): List<PetSim> =
        if (all) pets.toList() else listOfNotNull(pet?.takeIf { it in pets } ?: listener ?: nearest((left + right) / 2, (top + bottom) / 2))

    fun perform(cast: List<PetSim>, trick: Trick, times: Int) {
        lure = null; listener = null
        if (trick == Trick.EAT) cast.firstOrNull()?.let { p ->
            // Bày món ruột ngay cạnh con được gọi, phía còn rộng chỗ; chỉ những con được mời mới ăn.
            p.comeOut()
            val side = if (p.x > (left + right) / 2) -1 else 1
            lure = Lure(p.species.treat, clampX(p.x + side * size * 1.6f, size), clampY(p.y, size), cast)
        }
        cast.filter { errand?.runner !== it }.forEachIndexed { i, p -> p.perform(trick, times, i, cast.size) }
    }

    /** Chỗ đứng khi được gọi lại: giữa màn hình, cả đàn thì dàn hàng ngang. */
    internal fun meet(place: Int, of: Int): Pair<Float, Float> =
        clampX(left + (right - left) * (place + 0.5f) / of, size / 2) to clampY(top + (bottom - top) * 0.5f + (place % 2) * size * 0.6f, size / 2)

    /** Chạy chéo qua chéo lại từ dưới lên rồi về chỗ nghỉ. */
    internal fun zigzag(p: PetSim, place: Int): List<Pair<Float, Float>> =
        (0..5).map { i -> clampX(if ((i + place) % 2 == 0) left else right, size / 2) to clampY(bottom - (bottom - top) * i / 5f, size / 2) } +
            (slotX(pets.indexOf(p)) to bottom - size / 2)

    /** [n] vòng quanh mép màn hình rồi về chỗ nghỉ. */
    internal fun lap(p: PetSim, n: Int): List<Pair<Float, Float>> {
        val c = corners()
        val start = c.indices.minByOrNull { hypot(c[it].first - p.x, c[it].second - p.y) }!!
        return (0..4 * n).map { c[(start + it) % 4] } + (slotX(pets.indexOf(p)) to bottom - size / 2)
    }


    // ---- Chạm và sai việc ----

    /** Có chạm trên màn hình; Android chỉ cho biết lúc nào, không cho biết ở đâu. Đồ dụ biến mất ngay. */
    fun screenTouched() {
        sinceTouch = 0f; lures = 0; lureIn = minOf(lureIn, 20f)
        if (lure != null && lure?.guests == null) { lure = null; pets.forEach { it.settle() } }
    }

    fun heardVolume() { pets.firstOrNull { it.act != Act.INSIDE }?.perkUp() }

    /** [pet] đứng lại, quay mặt ra nghe. Không nói con nào thì chọn con ở gần giữa màn hình nhất. */
    fun listen(pet: PetSim? = null) {
        val p = pet?.takeIf { it in pets } ?: listener ?: nearest((left + right) / 2, (top + bottom) / 2) ?: return
        lure = null
        listener = p; listenFor = LISTEN_LIMIT
        p.comeOut(); p.attend()
    }

    /** Một con đang ở ngoài và thức, để nói chuyện. */
    fun talker(): PetSim? = pets.filter { it.act != Act.INSIDE && it.act != Act.SLEEP && it.act != Act.HELD && errand?.runner !== it }.randomOrNull(random)

    fun stopListening() { listener = null }

    private fun nearest(px: Float, py: Float) = pets.filter { it.act != Act.HELD }
        .minByOrNull { hypot(it.x - px, it.y - py) + if (it.act == Act.INSIDE) 5000f else 0f }

    /** Con đang nghe, hoặc con gần nhất, chạy tới bấm vào điểm (px, py). Trả về false nếu không có con nào. */
    fun sendTo(px: Float, py: Float, onPress: () -> Unit): Boolean {
        val runner = listener?.takeIf { it.act != Act.HELD } ?: nearest(px, py) ?: return false
        lure = null; listener = null
        runner.comeOut()
        if (carrier == runner) carrier = null
        errand = Errand(px, py, runner, onPress)
        return true
    }

    internal fun finishErrand() {
        val e = errand ?: return
        errand = null
        e.onPress()
    }

    // ---- Theo thời gian ----

    fun step(dtRaw: Float) {
        val dt = dtRaw.coerceIn(0f, 0.5f)
        clock += dt; sinceTouch += dt
        // Màn nghe bị đóng bất thường thì con vật cũng không đứng chờ mãi.
        if (listener != null) { listenFor -= dt; if (listenFor <= 0f) listener = null }
        rollToy(dt)
        stepLure(dt)
        errand?.let {
            it.age += dt
            // Dù con vật bị giữ lại giữa đường thì ứng dụng vẫn phải mở.
            if (it.age > ERRAND_LIMIT) finishErrand()
        }
        pets.forEach { it.step(dt) }
    }

    private fun stepLure(dt: Float) {
        val now = lure
        if (now == null) {
            lureIn -= dt
            if (lureOn && toy == Toy.NONE && errand == null && listener == null && pets.isNotEmpty() && pets.none { it.ordered } && sinceTouch > IDLE_AFTER && lureIn <= 0f) spawnLure()
            return
        }
        now.age += dt
        if (now.flies) {
            now.travelled += BUTTERFLY_SPEED * dt
            val (px, py) = edgePoint(now.travelled * now.direction + edgeLength() * 0.5f)
            now.x = px + sin(now.age * 5f) * 10f
            now.y = py + sin(now.age * 7f) * 12f
            if (now.travelled > edgeLength() * 1.15f) dropLure()
        } else {
            if (pets.any { it.act == Act.EAT }) now.eaten += dt / EAT_TIME
            if (now.eaten >= 1f) { dropLure(); pets.filter { it.act == Act.EAT }.forEach { it.cheer() } }
            else if (now.age > 30f) dropLure()
        }
    }

    private fun dropLure() {
        lure = null
        // Món đầu hiện sau 5 giây; để máy yên lâu thì thả thưa dần cho cả đàn được nghỉ.
        lureIn = if (++lures < 3) 25f + random.nextFloat() * 20f else 150f + random.nextFloat() * 90f
    }

    internal fun spawnLure(kind: LureKind? = null) {
        val picked = kind ?: if (random.nextFloat() < 0.4f) LureKind.BUTTERFLY else pets.random(random).species.treat
        val r = size
        lure = Lure(
            picked,
            clampX(left + r + random.nextFloat() * (right - left - 2 * r), r),
            clampY(top + (bottom - top) * (0.45f + 0.45f * random.nextFloat()), r),
        ).apply { direction = if (random.nextBoolean()) 1f else -1f }
        if (picked == LureKind.BUTTERFLY) edgePoint(edgeLength() * 0.5f).let { (px, py) -> lure!!.x = px; lure!!.y = py }
        pets.forEach { it.comeOut(); it.interest() }
    }

    private fun rollToy(dt: Float) {
        carrier?.let {
            toyX = clampX(it.x + it.facing * size * 0.4f, TOY_R); toyY = clampY(it.y + size * 0.05f, TOY_R)
        }
        if (!toyMoving) return
        toyX += toyVx * dt; toyY += toyVy * dt
        toySpin += toyVx * dt / TOY_R
        if (toyX < left + TOY_R || toyX > right - TOY_R) { toyX = clampX(toyX, TOY_R); toyVx *= -0.7f }
        if (toyY < top + TOY_R || toyY > bottom - TOY_R) { toyY = clampY(toyY, TOY_R); toyVy *= -0.7f }
        val v = hypot(toyVx, toyVy)
        val next = v - (v * 1.1f + 25f) * dt
        if (next < 8f) { toyVx = 0f; toyVy = 0f } else { toyVx *= next / v; toyVy *= next / v }
    }

    // ---- Chạy vòng quanh màn hình ----

    /** Con đầu tiên hết kiên nhẫn sẽ rủ cả đàn chạy một vòng. */
    internal fun startLap(leader: PetSim) {
        val dir = if (random.nextBoolean()) 1 else -1
        val corners = corners()
        val start = corners.indices.minByOrNull { hypot(corners[it].first - leader.x, corners[it].second - leader.y) }!!
        val route = (0..4).map { corners[Math.floorMod(start + it * dir, 4)] }
        var place = 0
        (listOf(leader) + pets.filter { it !== leader && it.canJoin }).forEach { it.runLap(route, 0.45f * place++) }
    }

    private fun corners(): List<Pair<Float, Float>> {
        val r = size / 2
        val l = clampX(left, r); val t = clampY(top, r); val rr = clampX(right, r); val b = clampY(bottom, r)
        return listOf(l to t, rr to t, rr to b, l to b)
    }

    private fun edgeLength(): Float { val c = corners(); return 2 * (c[2].first - c[0].first + c[2].second - c[0].second) }

    private fun edgePoint(at: Float): Pair<Float, Float> {
        val c = corners(); val w = c[2].first - c[0].first; val h = c[2].second - c[0].second
        val total = 2 * (w + h)
        if (total <= 0f) return c[0]
        var d = at % total; if (d < 0) d += total
        if (d <= w) return c[0].first + d to c[0].second
        d -= w; if (d <= h) return c[1].first to c[1].second + d
        d -= h; if (d <= w) return c[2].first - d to c[2].second
        d -= w; return c[3].first to c[3].second - min(d, h)
    }

    /** Chỗ nghỉ của con thứ [i] ở mép dưới, chia đều để cả đàn không đứng chồng lên nhau. */
    internal fun slotX(i: Int, jitter: Float = 0.5f): Float {
        val r = size / 2
        return clampX(left + r + (i + jitter) / maxOf(1, pets.size) * (right - left - size), r)
    }

    internal fun clampX(v: Float, r: Float) = if (right - left < 2 * r) (left + right) / 2 else v.coerceIn(left + r, right - r)
    internal fun clampY(v: Float, r: Float) = if (bottom - top < 2 * r) (top + bottom) / 2 else v.coerceIn(top + r, bottom - r)

    companion object {
        const val TOY_R = 16f
        /** Không chạm bao lâu thì thả đồ dụ và đổi thời tiết. */
        const val IDLE_AFTER = 5f
        const val WEATHER_SPELL = 15f
        private const val WEATHER_CYCLE = 45f
        private const val LONG_CYCLE = 180f
        private const val LISTEN_LIMIT = 45f
        private const val EAT_TIME = 3f
        private const val BUTTERFLY_SPEED = 190f
        private const val ERRAND_LIMIT = 5f
        private const val MAX_THROW = 1600f
    }
}
