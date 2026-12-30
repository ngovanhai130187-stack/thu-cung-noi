package vn.thucungnoi.app

import java.text.Normalizer

/** Một ứng dụng, hoặc một trang cài đặt của máy khi [packageName] rỗng; khi đó [activity] là tên hành động. */
class AppEntry(val label: String, val packageName: String, val activity: String) {
    val isSetting get() = packageName.isEmpty()
}

sealed interface Command {
    class Open(val app: AppEntry) : Command
    /** Hai ứng dụng khớp ngang nhau: hỏi lại chứ không mở bừa. */
    class Unsure(val apps: List<AppEntry>) : Command
    data object GoHome : Command
    data object ComeOut : Command
    /** Hỏi pin, ngày giờ hay thời tiết. */
    class Ask(val topic: Topic) : Command
    /** Diễn [trick] trên màn hình; [all] là cả đàn cùng làm. */
    class Do(val trick: Trick, val times: Int = 1, val all: Boolean = false) : Command
}

/** Đổi câu nói thành việc cần làm. Bỏ dấu và chấp nhận sai vài âm, vì máy hay nghe tên tiếng Anh thành tiếng Việt. */
object AppMatcher {
    private const val ENOUGH = 0.64
    private const val SURE = 0.9
    /** Ngừng nói chừng này thì coi như đã nói xong. */
    const val PAUSE_MS = 2000L

    val SETTINGS = listOf(
        "Wi-Fi" to "WIFI_SETTINGS", "Bluetooth" to "BLUETOOTH_SETTINGS", "Âm thanh" to "SOUND_SETTINGS",
        "Màn hình" to "DISPLAY_SETTINGS", "Pin" to "BATTERY_SAVER_SETTINGS", "Vị trí" to "LOCATION_SOURCE_SETTINGS",
        "Mạng di động" to "NETWORK_OPERATOR_SETTINGS", "Dữ liệu di động" to "DATA_USAGE_SETTINGS", "Chế độ máy bay" to "AIRPLANE_MODE_SETTINGS",
        "Bộ nhớ" to "INTERNAL_STORAGE_SETTINGS", "Ngày giờ" to "DATE_SETTINGS", "Ngôn ngữ" to "LOCALE_SETTINGS",
        "Bảo mật" to "SECURITY_SETTINGS", "Quản lý ứng dụng" to "APPLICATION_SETTINGS", "Trợ năng" to "ACCESSIBILITY_SETTINGS",
    ).map { (label, action) -> AppEntry(label, "", "android.settings.$action") }

    /** [spoken] là các cách máy nghe được, từ chắc nhất đến kém chắc. */
    fun understand(spoken: List<String>, apps: List<AppEntry>): Command? {
        for (raw in spoken) when (plain(raw)) {
            in HOME -> return Command.GoHome
            in OUT -> return Command.ComeOut
        }
        // Trò diễn đi trước ứng dụng, trừ khi nói đúng nguyên tên một ứng dụng.
        if (spoken.none { raw -> apps.any { plain(it.label) == plain(raw) } }) spoken.firstNotNullOfOrNull { Trick.find(it) }?.let { return it }
        spoken.firstNotNullOfOrNull { question(plain(it)) }?.let { return Command.Ask(it) }
        // "Cài đặt wifi" là trang Wi-Fi chứ không phải màn Cài đặt chung.
        for (raw in spoken) {
            val said = strip(plain(raw))
            if (!said.startsWith("cai dat ")) continue
            val page = said.removePrefix("cai dat ")
            SETTINGS.map { it to score(page, it) }.maxBy { it.second }.takeIf { it.second >= 0.7 }?.let { return Command.Open(it.first) }
        }
        val ranked = (apps + SETTINGS).map { app ->
            app to (spoken.withIndex().maxOfOrNull { (i, raw) -> strip(plain(raw)).let { if (it.isEmpty()) 0.0 else score(it, app) - i * 0.02 } } ?: 0.0)
        }.filter { it.second >= ENOUGH }.sortedByDescending { it.second }
        val (best, points) = ranked.firstOrNull() ?: return null
        val rivals = ranked.drop(1).filter { points < SURE && points - it.second < 0.02 && it.first.label != best.label }
        return if (rivals.isEmpty()) Command.Open(best) else Command.Unsure(listOf(best) + rivals.map { it.first })
    }

    /**
     * Người dùng đã nói tới [said] thì nên đợi thêm bao lâu (mili giây) trước khi làm.
     * Đã đủ một tên ứng dụng hay trang cài đặt thì làm ngay; còn có thể nói tiếp thành tên dài hơn thì đợi.
     */
    fun pause(said: String, apps: List<AppEntry>): Long {
        val c = understand(listOf(said), apps) ?: return PAUSE_MS
        if (c is Command.Do) return if (Trick.mayGoOn(said)) 800L else 0L
        if (Trick.begins(said)) return PAUSE_MS
        if (c !is Command.Open) return if (c is Command.Unsure) PAUSE_MS else 600L
        val name = strip(plain(said)).replace(" ", "")
        val label = plain(c.app.label).replace(" ", "")
        val sure = score(strip(plain(said)), c.app) >= SURE || c.app.isSetting
        val longer = (apps + SETTINGS).any { val l = plain(it.label).replace(" ", ""); l != label && l.startsWith(name) }
        return if (sure && !longer && plain(said) != "cai dat" && !plain(said).endsWith(" cai dat")) 0L else PAUSE_MS
    }

    /** "Mở thời tiết" là mở ứng dụng, còn "thời tiết thế nào" là hỏi. */
    private fun question(said: String): Topic? {
        val s = " $said "
        if (LEADING.any { it.length > 1 && s.startsWith(" $it ") && it != "cho" && it != "hay" && it != "toi" && it != "minh" }) return null
        return when {
            " pin " in s -> Topic.BATTERY
            " thoi tiet " in s || " troi mua " in s || " nhiet do " in s || " bao nhieu do " in s -> Topic.WEATHER
            " ngay nua " in s || " bao lau nua " in s || " le gi " in s || " sap toi " in s -> Topic.HOLIDAY
            " may gio " in s -> Topic.TIME
            " ngay may " in s || " thu may " in s || " ngay bao nhieu " in s || " ngay gi " in s || " ngay thang " in s -> Topic.DATE
            else -> null
        }
    }

    fun plain(text: String): String = Normalizer.normalize(text.lowercase(), Normalizer.Form.NFD)
        .replace(Regex("\\p{Mn}+"), "").replace('đ', 'd')
        .replace(Regex("[^a-z0-9]+"), " ").trim()

    /** Bỏ các từ như "mở ứng dụng ... giúp tôi". */
    private fun strip(said: String): String {
        var words = said.split(' ').filter { it.isNotEmpty() }
        while (words.size > 1 && words.first() in LEADING) words = words.drop(1)
        while (words.size > 1 && words.last() in TRAILING) words = words.dropLast(1)
        return words.joinToString(" ")
    }

    private fun score(said: String, app: AppEntry): Double {
        val label = plain(app.label).replace(" ", "")
        val s = said.replace(" ", "")
        if (label.isEmpty()) return 0.0
        if (s == label) return 1.0
        val hints = ALIASES[said]
        if (hints != null && hints.any { it in label || it in app.packageName.lowercase() || app.isSetting && it == app.activity }) return 0.95 - label.length * 0.001
        val short = minOf(s.length, label.length); val long = maxOf(s.length, label.length)
        val words = plain(app.label).split(' ')
        val inside = when {
            short < 3 -> 0.0
            // Nói một từ trong tên, ví dụ "Google Maps" chỉ nói "maps".
            words.size > 1 && s in words -> 0.86
            label.startsWith(s) || aligned(label, said.split(' '), fromStart = true) -> 0.7 + 0.2 * short / long
            aligned(s, words) || aligned(label, said.split(' ')) -> 0.5 + 0.3 * short / long
            else -> 0.0
        }
        // Nghe sai vài âm thì được, sai quá nhiều thì coi như tên khác.
        val alike = 1.0 - distance(s, label).toDouble() / long
        return maxOf(inside, if (alike >= 0.7) alike else 0.0)
    }

    /** [part] có đúng bằng một dãy từ liền nhau không; tránh khớp vào giữa một từ khác. */
    private fun aligned(part: String, words: List<String>, fromStart: Boolean = false): Boolean =
        (if (fromStart) 0..0 else words.indices).any { i -> (i + 1..words.size).any { j -> words.subList(i, j).joinToString("") == part } }

    private fun distance(a: String, b: String): Int {
        var prev = IntArray(b.length + 1) { it }
        for (i in 1..a.length) {
            val row = IntArray(b.length + 1); row[0] = i
            for (j in 1..b.length) row[j] = minOf(prev[j] + 1, row[j - 1] + 1, prev[j - 1] + if (a[i - 1] == b[j - 1]) 0 else 1)
            prev = row
        }
        return prev[b.length]
    }

    private val LEADING = setOf("mo", "vao", "bat", "chay", "hay", "giup", "toi", "minh", "cho", "app", "ung", "dung", "open", "trang")
    private val TRAILING = setOf("len", "di", "nhe", "nao", "giup", "toi", "minh", "cho", "a", "voi")
    private val HOME = setOf("ve chuong", "ve nha", "di ngu", "vao chuong", "vao nha", "ve chuong di", "ve nha di", "di ngu di", "ngu di")
    private val OUT = setOf("ra day", "ra choi", "day di", "thuc day", "day thoi", "ra ngoai", "ra day choi", "ra choi di")
    private val ALIASES: Map<String, List<String>> = buildMap {
        fun say(vararg spoken: String, hints: List<String>) = spoken.forEach { put(it, hints) }
        say("du tup", "diu tup", "iu tup", "u tup", "you tube", hints = listOf("youtube"))
        say("phay buc", "phe buc", "fay buc", "face", "phay", hints = listOf("facebook"))
        say("da lo", "za lo", "gia lo", "ra lo", hints = listOf("zalo"))
        say("tich toc", "tic toc", "tip top", "top top", "tik tok", hints = listOf("tiktok", "musically"))
        say("mes", "mess", "met sen go", "met xen go", hints = listOf("messenger", "orca"))
        say("in ta", "insta", "in sta gram", hints = listOf("instagram"))
        say("wai phai", "oai phai", "wifi", "goai phai", hints = listOf("android.settings.WIFI_SETTINGS"))
        say("blu tut", "bo lu tut", "blutut", hints = listOf("android.settings.BLUETOOTH_SETTINGS"))
        say("am luong", hints = listOf("android.settings.SOUND_SETTINGS"))
        say("do sang", hints = listOf("android.settings.DISPLAY_SETTINGS"))
        say("dinh vi", hints = listOf("android.settings.LOCATION_SOURCE_SETTINGS"))
        say("may anh", "chup anh", "chup hinh", "camera", hints = listOf("camera"))
        say("thu vien", "bo suu tap", "anh", "hinh anh", hints = listOf("gallery", "photos"))
        say("ban do", "chi duong", "gu gol map", "google map", hints = listOf("maps"))
        say("cua hang", "ch play", "kho ung dung", hints = listOf("com.android.vending"))
        say("cai dat", hints = listOf("settings"))
        say("dong ho", "bao thuc", hints = listOf("clock"))
        say("tin nhan", "nhan tin", hints = listOf("messaging", "mms"))
        say("danh ba", hints = listOf("contacts"))
        say("dien thoai", "goi dien", hints = listOf("dialer"))
        say("lich", hints = listOf("calendar"))
        say("may tinh", hints = listOf("calculator"))
        say("trinh duyet", "internet", hints = listOf("chrome", "browser", "sbrowser"))
        say("thu", "thu dien tu", "gi meo", "gmail", hints = listOf("com.google.android.gm"))
    }
}
