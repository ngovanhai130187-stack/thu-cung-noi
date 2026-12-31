package vn.thucungnoi.app

/** Bộ dạng tạm thời của một con sau khi được bảo biến hình. */
enum class Guise(val hat: Hat?) { NONE(null), LUCKY(Hat.TURBAN), SANTA(Hat.SANTA), WITCH(Hat.WITCH), PARTY(Hat.PARTY), COLOR(null) }

/**
 * Trò diễn theo lời nói, con nào cũng làm được. [say] là câu mẫu, [show] là cảnh phủ màn hình đi kèm.
 * Trong [say], "cua" được thay bằng tên con vật đang có.
 */
enum class Trick(val say: String, val show: Show? = null, val guise: Guise? = null, val sky: Weather? = null) {
    LAP("chạy một vòng"),
    FIREWORKS("bắn pháo hoa", show = Show.FIREWORKS),
    LUCKY("thành cua lộc", show = Show.LUCK, guise = Guise.LUCKY),
    CLAP("vỗ tay"),
    ROLL("lăn tròn"),
    LAUGH("cười lên"),
    HIDE("trốn đi"),
    FLY("bay lên"),
    JUMP("nhảy ba cái"),
    SPIN("xoay một vòng"),
    FLIP("lộn nhào"),
    DANCE("nhảy múa"),
    WAVE("vẫy tay chào"),
    BOW("cúi chào"),
    SWAY("lắc lư"),
    GYM("tập thể dục"),
    EAT("ăn đi"),
    CRY("kêu lên"),
    ZIGZAG("chạy zích zắc"),
    COME("lại đây"),
    UP("lên trên"),
    DOWN("xuống dưới"),
    LEFT("sang trái"),
    RIGHT("sang phải"),
    BIG("to lên"),
    SMALL("nhỏ lại"),
    HEARTS("thả tim", show = Show.HEARTS),
    BALLOONS("thả bóng bay", show = Show.BALLOONS),
    SNOW("cho tuyết rơi", show = Show.SNOW),
    BLOSSOM("tung hoa", show = Show.BLOSSOM),
    LANTERNS("thả đèn lồng", show = Show.LANTERNS),
    STARS("rắc sao", show = Show.STARS),
    LOTUS("thả hoa sen", show = Show.LOTUS),
    RAIN("làm mưa", sky = Weather.RAIN),
    WIND("gọi gió", sky = Weather.WIND),
    LEAVES("cho lá rơi", sky = Weather.LEAVES),
    SANTA("thành cua Noel", show = Show.SNOW, guise = Guise.SANTA),
    WITCH("thành phù thủy", show = Show.HALLOWEEN, guise = Guise.WITCH),
    PARTY("mừng sinh nhật", show = Show.BALLOONS, guise = Guise.PARTY),
    COLOR("đổi màu", guise = Guise.COLOR),
    STILL("đứng yên"),
    RESET("trở lại bình thường");

    fun sayFor(s: Species) = say.replace("cua", s.label.lowercase())

    /** Câu con vật đáp lại trước khi diễn. */
    fun reply(s: Species) = when (this) {
        LAP -> "Chạy đây!"
        FIREWORKS -> "Bùm bùm, pháo hoa nè!"
        LUCKY -> "${s.label} lộc tới rồi, phát tài phát lộc!"
        JUMP -> "Hấp!"
        SPIN -> "Xoay nè!"
        FLIP -> "Xem mình lộn nhào nè!"
        DANCE -> "Lên nhạc nào!"
        WAVE -> "Xin chào bạn!"
        CRY -> "${Chatter.cry(s)}! ${Chatter.cry(s)}!"
        COME -> "Mình tới đây!"
        CLAP -> "Hoan hô, hoan hô!"
        ROLL -> "Lăn lăn lăn!"
        LAUGH -> "Ha ha ha, vui quá!"
        HIDE -> "Đố bạn tìm thấy mình!"
        FLY -> "Mình bay nè!"
        BOW -> "Kính chào bạn!"
        SWAY -> "Lắc bên này, lắc bên kia!"
        GYM -> "Một hai, một hai!"
        EAT -> "Măm măm, ngon quá!"
        ZIGZAG -> "Đố ai đuổi kịp mình!"
        UP -> "Mình leo lên đây!"
        DOWN -> "Mình xuống đây!"
        LEFT -> "Rẽ trái nè!"
        RIGHT -> "Rẽ phải nè!"
        STARS -> "Lấp lánh ánh sao!"
        LOTUS -> "Hoa sen thơm ngát!"
        BIG -> "Mình to chưa?"
        SMALL -> "Mình bé xíu nè!"
        HEARTS -> "Yêu bạn nhiều!"
        BALLOONS -> "Bóng bay nè!"
        SNOW -> "Tuyết rơi rồi!"
        BLOSSOM -> "Hoa đào hoa mai nè!"
        LANTERNS -> "Lên đèn nào!"
        RAIN -> "Mưa rồi, mưa rồi!"
        WIND -> "Gió lên nào!"
        LEAVES -> "Lá rơi đẹp quá!"
        SANTA -> "Hô hô hô, Giáng sinh an lành!"
        WITCH -> "Úm ba la!"
        PARTY -> "Chúc mừng sinh nhật!"
        COLOR -> "Áo mới của mình nè!"
        STILL -> "Mình đứng yên nhé"
        RESET -> "Mình như cũ rồi nè!"
    }

    companion object {
        /** Tìm trò diễn trong câu nói; null là không phải lệnh diễn. */
        fun find(raw: String): Command.Do? {
            val said = AppMatcher.plain(raw)
            if (said.isEmpty() || ASKING.containsMatchIn(said)) return null
            val trick = match(said, raw.lowercase().trim()) ?: return null
            // "Mở ..." là mở ứng dụng, trừ "mở pháo hoa".
            if (OPENING.containsMatchIn(said) && trick.show == null) return null
            return Command.Do(trick, times(said), EVERYONE.containsMatchIn(said))
        }

        /** Có thể còn nói tiếp thành trò khác, ví dụ "nhảy" rồi "múa", "xoay hai" rồi "vòng". */
        fun mayGoOn(said: String): Boolean = AppMatcher.plain(said).substringAfterLast(' ').let { it in OPEN_ENDED || it in NUMBERS || it.toIntOrNull() != null }

        /** Mới là phần đầu của một câu bảo diễn, như "thành…" hay "nhỏ…": đừng vội hiểu ra trang Âm thanh hay Bộ nhớ. */
        fun begins(said: String): Boolean = AppMatcher.plain(said).let { s -> s in BEGINNINGS || entries.any { AppMatcher.plain(it.say).startsWith("$s ") } }

        private fun match(s: String, raw: String): Trick? {
            fun has(pattern: String) = Regex("\\b(?:$pattern)\\b").containsMatchIn(s)
            // Bỏ dấu thì "múa", "mưa", "mua" giống nhau nên phải xem cả chữ có dấu; gõ không dấu thì cho qua.
            val bare = raw.all { it.code < 128 }
            fun accent(vararg words: String) = bare || words.any { it in raw }
            val turn = has("thanh|bien|hoa than|mac|doi|gia lam")
            return when {
                has("li xi|phat loc|phat tai|than tai|tai loc|tien roi|rai tien") || has("mua tien") && accent("mưa") ||
                    turn && has("loc") || s == "loc" || Species.entries.any { has(AppMatcher.plain(it.label) + " loc") } -> LUCKY
                turn && has("no ?e[ln]|giang sinh|ong gia") -> SANTA
                has("phu thuy") -> WITCH
                has("sinh nhat") -> PARTY
                has("(?:doi|thay) (?:mau|ao|do|bo)") -> COLOR
                has("phao hoa|phao bong|ban phao") -> FIREWORKS
                has("bong bay") -> BALLOONS
                has("(?:tha|ban|tang|gui|bay|roi) tim|tim (?:bay|roi)|trai tim") -> HEARTS
                has("tuyet") && accent("tuyết") -> SNOW
                has("(?:rac|roi|rai|tha|bay) sao|sao (?:roi|bay|bang)|ngoi sao") && accent("sao") -> STARS
                has("hoa sen|sen no") -> LOTUS
                has("hoa roi|(?:tung|rac|rai|tha) hoa|hoa dao|hoa mai") -> BLOSSOM
                has("den troi|den long|tha den") -> LANTERNS
                has("la roi|(?:roi|tha) la") -> LEAVES
                (has("(?:lam|tao|goi|cho|tha) (?:troi |con )?mua|mua (?:roi|di)") || s == "mua") && accent("mưa") -> RAIN
                has("(?:lam|tao|goi|thoi|noi|cho) (?:troi |con )?gio|gio (?:thoi|len)") && accent("gió") -> WIND
                (has("lan (?:tron|lon|qua|\\w+ vong|nao)") || s == "lan" || s == "lan di") && accent("lăn") -> ROLL
                has("(?:zi[ck]h?|zig|di[ck]h?|gi[ck]h?) ?(?:za[ck]h?|zag|da[ck]h?|gia[ck])|ngoan ngoeo") -> ZIGZAG
                has("tron (?:di|tim|nao)|di tron|choi tron|nap (?:di|nao)|bien mat|u oa") && accent("trốn", "núp", "nấp", "biến mất", "òa", "oà") -> HIDE
                has("lon nhao|nhao lon|lon meo|san ?to|lon (?:\\w+ )?vong|lon (?:\\w+ )?cai") -> FLIP
                has("xoay|quay") && !has("man hinh|phim|video|clip|lai|so|ve") -> SPIN
                has("(?:chay|bay|bo|di|boi|dao|luon)\\b.*\\b(?:vong|quanh)") || Regex("chay( di| nao| nhanh| len)*").matches(s) -> LAP
                has("nhay mua|khieu vu|nhun nhay|mua may|mua lan") || has("mua") && !bare && "múa" in raw -> DANCE
                has("nhay") -> JUMP
                has("bay (?:len|cao|di|nao)|cat canh") && accent("bay", "cất cánh") -> FLY
                has("cui (?:chao|dau|nguoi)|khoanh tay") -> BOW
                has("vo tay|hoan ho") -> CLAP
                has("cuoi") && accent("cười") -> LAUGH
                has("lac (?:lu|hong|mong|nguoi|dau|di)|dung dua") && accent("lắc", "đung đưa") -> SWAY
                has("the duc|tap gym|hit dat|squat") -> GYM
                has("an (?:di|nao|thoi|com|banh|moi|ngon)|cho an|an pho mai") && accent("ăn") -> EAT
                has("vay (?:tay|cang|canh|duoi|chan|chao)|(?:gio|dua) (?:tay|cang|canh|chan)|xin chao|hello") || has("chao") && accent("chào") -> WAVE
                has("keu|len tieng|cat tieng") || has("sua|hat|gay") && !bare && listOf("sủa", "hát", "gáy").any { it in raw } -> CRY
                has("phong to|to len|lon len|to ra|khong lo") -> BIG
                has("(?:sang|qua|ben|ve|re) (?:ben |phia )?trai") && accent("trái") -> LEFT
                has("(?:sang|qua|ben|ve|re) (?:ben |phia )?phai") && accent("phải") -> RIGHT
                has("(?:len|leo) tren|leo (?:len|cao)|len (?:cao|dinh|noc)") -> UP
                has("xuong (?:duoi|day|chan)|(?:di|chay|leo|tuot) xuong") -> DOWN
                has("thu nho|nho lai|be lai|nho di|be di|nho xiu|be xiu|ti hon") -> SMALL
                has("binh thuong|nhu cu|tro lai|bien lai") -> RESET
                has("(?:lai|den|toi|qua) (?:day|gan)") -> COME
                has("(?:dung|ngoi|nam) (?:im|yen|xuong)|dung lai") -> STILL
                else -> null
            }
        }

        private fun times(s: String): Int {
            val n = Regex("\\b(\\w+) (?:vong|lan|cai|phat)\\b").find(s)?.groupValues?.get(1) ?: return 1
            return (NUMBERS[n] ?: n.toIntOrNull() ?: 1).coerceIn(1, MOST)
        }

        const val MOST = 5
        private val NUMBERS = mapOf("mot" to 1, "hai" to 2, "ba" to 3, "vai" to 3, "may" to 3, "bon" to 4, "nam" to 5)
        private val OPEN_ENDED = setOf("nhay", "xoay", "quay", "chay", "mua", "lon")
        private val BEGINNINGS = setOf("bien", "bien thanh", "hoa", "hoa thanh", "doi", "mac", "phong", "thu", "be", "lon")
        private val ASKING = Regex("\\b(may gio|may ngay|ngay may|thu may|bao nhieu|bao lau|bao gio|the nao|le gi|ngay nua|mua khong|gio khong|tuyet khong)\\b")
        private val OPENING = Regex("^(?:hay |giup |cho )*(?:mo|vao|bat|tat|open|app|ung dung)\\b")
        private val EVERYONE = Regex("\\b(?:ca dan|ca lu|ca bay|ca bon|tat ca|moi con|ca nha)\\b")
    }
}
