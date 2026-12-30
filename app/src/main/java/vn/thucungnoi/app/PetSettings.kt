package vn.thucungnoi.app

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit

data class Member(val species: Species, val coat: Int = 0, val name: String = "", val weather: Weather = species.weather) {
    val style get() = species.coats[coat.coerceIn(species.coats.indices)]
}

data class PetConfig(
    val enabled: Boolean = false,
    /** Mọi loài kèm màu lông và tên đã đặt, kể cả loài chưa cho vào đàn. */
    val all: List<Member> = Species.entries.map { Member(it) },
    val flock: Set<Species> = setOf(Species.CAT, Species.DOG),
    val showName: Boolean = true,
    val size: Float = 72f,
    val energy: Energy = Energy.NORMAL,
    val toy: Toy = Toy.NONE,
    val house: House = House.BARN,
    val lure: Boolean = true,
    val sound: Boolean = true,
    val hideLandscape: Boolean = true,
    val startOnBoot: Boolean = false,
    /** Nghe liên tục để đợi từ khóa. Tắt sẵn vì tốn pin và dùng micro suốt lúc màn hình sáng. */
    val wake: Boolean = false,
    /** Từ khóa tự đặt, dùng thêm bên cạnh tên con vật. */
    val keyword: String = "",
    val talk: Boolean = true,
    val voice: Boolean = true,
    /** Hiệu ứng và đồ đội đầu mùa lễ. */
    val festive: Boolean = true,
    /** Nơi xem thời tiết, do người dùng gõ. */
    val place: String = "",
) {
    val members get() = all.filter { it.species in flock }
    fun member(s: Species) = all.first { it.species == s }
    /** Đổi số con hiển thị: thêm loài chưa có theo thứ tự, hoặc bớt con được thêm sau cùng. */
    fun withCount(n: Int): PetConfig {
        val want = n.coerceIn(1, Species.entries.size)
        return copy(flock = (flock + (Species.entries - flock).take((want - flock.size).coerceAtLeast(0))).take(want).toSet())
    }
    fun with(m: Member) = copy(all = all.map { if (it.species == m.species) m else it })
}

/** Nơi lưu lựa chọn; màn cài đặt ghi vào, dịch vụ nghe thay đổi để áp dụng ngay. */
class PetSettings(context: Context) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences("pet", Context.MODE_PRIVATE)

    fun load(): PetConfig {
        val d = PetConfig()
        // Bản 1.x chỉ có một con, lưu ở các khóa species, coat và name.
        val old = prefs.getString("species", null)?.let { n -> Species.entries.firstOrNull { it.name == n } }
        val flock = prefs.getString("flock", null)?.split(',')?.mapNotNull { n -> Species.entries.firstOrNull { it.name == n } }?.toSet()
        return PetConfig(
            enabled = prefs.getBoolean("enabled", d.enabled),
            all = Species.entries.map { s ->
                val was = s == old
                Member(
                    s,
                    prefs.getInt("coat_${s.name}", if (was) prefs.getInt("coat", 0) else 0),
                    prefs.getString("name_${s.name}", null) ?: if (was) prefs.getString("name", "").orEmpty() else "",
                    enumOr(prefs.getString("weather_${s.name}", null), s.weather),
                )
            },
            flock = flock?.takeIf { it.isNotEmpty() } ?: old?.let { setOf(it) } ?: d.flock,
            showName = prefs.getBoolean("showName", d.showName),
            size = prefs.getFloat("size", d.size).coerceIn(MIN_SIZE, MAX_SIZE),
            energy = enumOr(prefs.getString("energy", null), d.energy),
            toy = enumOr(prefs.getString("toy", null), d.toy),
            house = enumOr(prefs.getString("house", null), d.house),
            lure = prefs.getBoolean("lure", d.lure),
            sound = prefs.getBoolean("sound", d.sound),
            hideLandscape = prefs.getBoolean("hideLandscape", d.hideLandscape),
            startOnBoot = prefs.getBoolean("startOnBoot", d.startOnBoot),
            wake = prefs.getBoolean("wake", d.wake),
            keyword = prefs.getString("keyword", null).orEmpty(),
            talk = prefs.getBoolean("talk", d.talk),
            voice = prefs.getBoolean("voice", d.voice),
            festive = prefs.getBoolean("festive", d.festive),
            place = prefs.getString("place", null).orEmpty(),
        )
    }

    fun update(change: (PetConfig) -> PetConfig): PetConfig {
        val c = change(load())
        prefs.edit {
            putBoolean("enabled", c.enabled)
            putString("flock", c.flock.joinToString(",") { it.name })
            c.all.forEach { putInt("coat_${it.species.name}", it.coat); putString("name_${it.species.name}", it.name); putString("weather_${it.species.name}", it.weather.name) }
            putBoolean("showName", c.showName)
            putFloat("size", c.size)
            putString("energy", c.energy.name)
            putString("toy", c.toy.name)
            putString("house", c.house.name)
            putBoolean("lure", c.lure)
            putBoolean("sound", c.sound)
            putBoolean("hideLandscape", c.hideLandscape)
            putBoolean("startOnBoot", c.startOnBoot)
            putBoolean("wake", c.wake)
            putString("keyword", c.keyword)
            putBoolean("talk", c.talk)
            putBoolean("voice", c.voice)
            putBoolean("festive", c.festive)
            putString("place", c.place)
        }
        return c
    }

    fun listen(l: SharedPreferences.OnSharedPreferenceChangeListener) = prefs.registerOnSharedPreferenceChangeListener(l)
    fun unlisten(l: SharedPreferences.OnSharedPreferenceChangeListener) = prefs.unregisterOnSharedPreferenceChangeListener(l)

    private inline fun <reified T : Enum<T>> enumOr(name: String?, default: T): T =
        enumValues<T>().firstOrNull { it.name == name } ?: default

    companion object {
        const val MIN_SIZE = 48f
        const val MAX_SIZE = 128f
    }
}
