package vn.thucungnoi.app

/** Người dùng gọi [species] (null là gọi chung) rồi nói [rest]; [rest] rỗng nghĩa là mới chỉ gọi tên. [all] là gọi cả đàn. */
data class Call(val species: Species?, val rest: String, val all: Boolean = false)

/** Tìm tiếng gọi như "Mèo ơi mở Zalo" trong câu máy nghe được. Chỉ nhận con đang hiển thị. */
object WakeWord {
    private val CALLING = setOf("oi", "a", "nay")

    /** Cách gọi khác theo vùng miền, và cách máy hay nghe tên nước ngoài. */
    private val NICKNAMES = mapOf(
        Species.PIG to listOf("heo"), Species.DOG to listOf("cún", "cún con"), Species.CAPYBARA to listOf("ca pi ba ra", "ca py ba ra", "ca pi", "capi", "capy", "chuột lang"),
        Species.MOUSE to listOf("chuột nhắt", "chuột con", "chuột tí"),
    )
    private val HERD = listOf("cả đàn", "cả lũ", "cả bầy", "cả bọn").map { it.split(' ').map(AppMatcher::plain) }

    fun find(spoken: List<String>, members: List<Member>, keyword: String): Call? {
        val own = tokens(keyword).map { it.second }
        val names = buildList {
            if (own.isNotEmpty()) add(Triple(own, null, true))
            add(Triple(listOf("thu", "cung"), null, false))
            HERD.forEach { add(Triple(it, null, false)) }
            for (m in members) {
                NICKNAMES[m.species]?.forEach { n -> add(Triple(tokens(n).map { it.second }, m.species, false)) }
                add(Triple(tokens(m.species.label).map { it.second }, m.species, false))
                tokens(m.name).map { it.second }.takeIf { it.isNotEmpty() }?.let { add(Triple(it, m.species, false)) }
            }
        }.sortedByDescending { it.first.size } // "Gấu mèo ơi" không được hiểu thành "mèo ơi".
        for (raw in spoken) {
            val words = tokens(raw)
            val plain = words.map { it.second }
            for ((name, species, alone) in names) for (i in 0..plain.size - name.size) {
                if (plain.subList(i, i + name.size) != name) continue
                var end = i + name.size
                // Tên thường gặp trong lời nói hằng ngày nên phải có "ơi"; từ khóa tự đặt thì không cần.
                if (!alone && plain.getOrNull(end) !in CALLING) continue
                while (plain.getOrNull(end) in CALLING) end++
                return Call(species, words.drop(end).joinToString(" ") { it.first }, name in HERD)
            }
        }
        return null
    }

    private fun tokens(text: String) = text.split(Regex("\\s+")).map { it to AppMatcher.plain(it).replace(" ", "") }.filter { it.second.isNotEmpty() }
}
