package vn.thucungnoi.app

import java.text.Normalizer

class AppEntry(val label: String, val packageName: String, val activity: String)

sealed interface Command {
    class Open(val app: AppEntry) : Command
    data object GoHome : Command
    data object ComeOut : Command
}

/** Đổi câu nói thành việc cần làm. Bỏ dấu và chấp nhận sai vài âm, vì máy hay nghe tên tiếng Anh thành tiếng Việt. */
object AppMatcher {
    private const val ENOUGH = 0.64

    /** [spoken] là các cách máy nghe được, từ chắc nhất đến kém chắc. */
    fun understand(spoken: List<String>, apps: List<AppEntry>): Command? {
        for (raw in spoken) when (plain(raw)) {
            in HOME -> return Command.GoHome
            in OUT -> return Command.ComeOut
        }
        return spoken.flatMapIndexed { i, raw ->
            val said = strip(plain(raw))
            if (said.isEmpty()) emptyList() else apps.map { it to score(said, it) - i * 0.02 }
        }.maxByOrNull { it.second }?.takeIf { it.second >= ENOUGH }?.let { Command.Open(it.first) }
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
        if (hints != null && hints.any { it in label || it in app.packageName.lowercase() }) return 0.95
        val short = minOf(s.length, label.length); val long = maxOf(s.length, label.length)
        val words = plain(app.label).split(' ')
        val inside = when {
            short < 3 -> 0.0
            // Nói một từ trong tên, ví dụ "Google Maps" chỉ nói "maps".
            words.size > 1 && s in words -> 0.86
            label.startsWith(s) || s.startsWith(label) -> 0.7 + 0.2 * short / long
            s in label || label in s -> 0.6 + 0.2 * short / long
            else -> 0.0
        }
        return maxOf(inside, 1.0 - distance(s, label).toDouble() / long)
    }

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
    private val HOME = setOf("ve chuong", "ve nha", "di ngu", "vao chuong", "vao nha", "ve chuong di", "ve nha di", "di ngu di")
    private val OUT = setOf("ra day", "ra choi", "lai day", "day di", "ra ngoai", "ra day choi", "ra choi di")
    private val ALIASES: Map<String, List<String>> = buildMap {
        fun say(vararg spoken: String, hints: List<String>) = spoken.forEach { put(it, hints) }
        say("du tup", "diu tup", "iu tup", "u tup", "you tube", hints = listOf("youtube"))
        say("phay buc", "phe buc", "fay buc", "face", "phay", hints = listOf("facebook"))
        say("da lo", "za lo", "gia lo", "ra lo", hints = listOf("zalo"))
        say("tich toc", "tic toc", "tip top", "top top", "tik tok", hints = listOf("tiktok", "musically"))
        say("mes", "mess", "met sen go", "met xen go", hints = listOf("messenger", "orca"))
        say("in ta", "insta", "in sta gram", hints = listOf("instagram"))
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
