package vn.thucungnoi.app

enum class Mark { NONE, STRIPES, PATCHES, SPOTS }

/** Một bộ lông: màu chính, màu bụng và mõm, màu hoa văn, màu nét. */
class Coat(
    val label: String,
    val base: Int,
    val light: Int,
    val accent: Int,
    val mark: Mark = Mark.NONE,
    val ink: Int = 0xFF3A2A20.toInt(),
    val eye: Int = 0xFF2B1F18.toInt(),
)

/** Tốc độ [walk] và [run] tính bằng dp mỗi giây. */
enum class Species(
    val label: String,
    val treat: LureKind,
    val weather: Weather,
    val walk: Float,
    val run: Float,
    val coats: List<Coat>,
) {
    CAT("Mèo", LureKind.FISH, Weather.LEAVES, 60f, 430f, listOf(
        Coat("Mướp vàng", 0xFFF2A65A.toInt(), 0xFFFFF0DC.toInt(), 0xFFD07F36.toInt(), Mark.STRIPES),
        Coat("Mướp xám", 0xFFA7B0B5.toInt(), 0xFFF1F3F3.toInt(), 0xFF6F7B82.toInt(), Mark.STRIPES),
        Coat("Tam thể", 0xFFFFF6EA.toInt(), 0xFFFFFFFF.toInt(), 0xFFE08E45.toInt(), Mark.PATCHES),
        Coat("Mun", 0xFF45434D.toInt(), 0xFF6A6773.toInt(), 0xFF2F2D35.toInt(), ink = 0xFF1C1A20.toInt(), eye = 0xFFFFD35C.toInt()),
    )),
    DOG("Chó", LureKind.BONE, Weather.WIND, 72f, 460f, listOf(
        Coat("Vàng", 0xFFE8BC74.toInt(), 0xFFFFF1D6.toInt(), 0xFFB98640.toInt()),
        Coat("Đốm", 0xFFFBF7F0.toInt(), 0xFFFFFFFF.toInt(), 0xFF4B4340.toInt(), Mark.SPOTS),
        Coat("Sô-cô-la", 0xFF8A5A3C.toInt(), 0xFFD9B08C.toInt(), 0xFF62402B.toInt()),
        Coat("Nhị thể", 0xFFFFF6EA.toInt(), 0xFFFFFFFF.toInt(), 0xFFB9743A.toInt(), Mark.PATCHES),
    )),
    CAPYBARA("Capybara", LureKind.MELON, Weather.RAIN, 34f, 230f, listOf(
        Coat("Nâu đất", 0xFFB07F56.toInt(), 0xFFCFA57D.toInt(), 0xFF7C5638.toInt()),
        Coat("Mật ong", 0xFFD9A866.toInt(), 0xFFF0CE9B.toInt(), 0xFFA67640.toInt()),
    )),
    PIG("Lợn", LureKind.CARROT, Weather.LEAVES, 50f, 330f, listOf(
        Coat("Hồng", 0xFFF7B7BC.toInt(), 0xFFFFDDDD.toInt(), 0xFFE58B95.toInt(), ink = 0xFF7A3F48.toInt()),
        Coat("Đốm đen", 0xFFFAD2D2.toInt(), 0xFFFFE9E6.toInt(), 0xFF5A4A4E.toInt(), Mark.SPOTS, ink = 0xFF5E383F.toInt()),
    )),
    PENGUIN("Cánh cụt", LureKind.FISH, Weather.WIND, 38f, 380f, listOf(
        Coat("Xanh đêm", 0xFF3E4A63.toInt(), 0xFFFDFBF5.toInt(), 0xFFF6A53C.toInt(), ink = 0xFF222A3B.toInt()),
        Coat("Xanh băng", 0xFF6FA6C9.toInt(), 0xFFFDFBF5.toInt(), 0xFFF6A53C.toInt(), ink = 0xFF2F4F66.toInt()),
    )),
    RACCOON("Gấu mèo", LureKind.COOKIE, Weather.LEAVES, 56f, 390f, listOf(
        Coat("Xám", 0xFF9C9A9B.toInt(), 0xFFF4F0EA.toInt(), 0xFF4A464A.toInt()),
        Coat("Hung", 0xFFC98F62.toInt(), 0xFFFFF0DF.toInt(), 0xFF6B4330.toInt()),
    )),
    CRAB("Cua", LureKind.FISH, Weather.RAIN, 58f, 340f, listOf(
        Coat("Cam đỏ", 0xFFEE4A2B.toInt(), 0xFFFFC063.toInt(), 0xFFFFA24D.toInt(), ink = 0xFF6E1F16.toInt()),
        Coat("Xanh biển", 0xFF2F8FD0.toInt(), 0xFFA9EBE4.toInt(), 0xFF7FD3E0.toInt(), ink = 0xFF153F66.toInt()),
        Coat("Tím mộng", 0xFF9A5BD0.toInt(), 0xFFFFC4DC.toInt(), 0xFFE39AE0.toInt(), ink = 0xFF43235F.toInt()),
    )),
    DUCK("Vịt", LureKind.WORM, Weather.RAIN, 46f, 350f, listOf(
        Coat("Vàng tơ", 0xFFFFC928.toInt(), 0xFFFFEE9A.toInt(), 0xFFFF8A1F.toInt(), ink = 0xFF7A4A12.toInt()),
        Coat("Trắng", 0xFFF7F4EC.toInt(), 0xFFFFFFFF.toInt(), 0xFFFF9A2E.toInt(), ink = 0xFF6B5240.toInt()),
        Coat("Cổ xanh", 0xFFA98465.toInt(), 0xFFEADCC8.toInt(), 0xFFF2B233.toInt(), Mark.PATCHES, ink = 0xFF41301F.toInt()),
    )),
    BIRD("Chim", LureKind.WORM, Weather.WIND, 70f, 480f, listOf(
        Coat("Xanh trời", 0xFF3FA7F0.toInt(), 0xFFFFF3DA.toInt(), 0xFFFFA62B.toInt(), ink = 0xFF1D4A73.toInt()),
        Coat("Đỏ thắm", 0xFFEB4B45.toInt(), 0xFFFFDFC4.toInt(), 0xFFFFB02E.toInt(), ink = 0xFF6B1D20.toInt()),
        Coat("Xanh lá", 0xFF62BF4E.toInt(), 0xFFFFF29A.toInt(), 0xFFFF8F3A.toInt(), ink = 0xFF28551F.toInt()),
    )),
    CHICKEN("Gà", LureKind.WORM, Weather.LEAVES, 58f, 400f, listOf(
        Coat("Trắng", 0xFFFBF6EA.toInt(), 0xFFFFFFFF.toInt(), 0xFFFFA62B.toInt(), ink = 0xFF6B4A35.toInt()),
        Coat("Nâu đỏ", 0xFFC4622D.toInt(), 0xFFF6D3A0.toInt(), 0xFFFFB437.toInt(), ink = 0xFF5B2413.toInt()),
        Coat("Gà con", 0xFFFFD84A.toInt(), 0xFFFFF3B0.toInt(), 0xFFFF9330.toInt(), ink = 0xFF7A4A12.toInt()),
    )),
    RABBIT("Thỏ", LureKind.CARROT, Weather.LEAVES, 62f, 450f, listOf(
        Coat("Trắng", 0xFFFBF8F4.toInt(), 0xFFFFFFFF.toInt(), 0xFFF6B3BC.toInt(), ink = 0xFF6B4A4A.toInt()),
        Coat("Xám khói", 0xFFA9A6B0.toInt(), 0xFFF3F1F4.toInt(), 0xFFEFA9B4.toInt()),
        Coat("Nâu kem", 0xFFD9A874.toInt(), 0xFFFFF0DA.toInt(), 0xFFF0A7A2.toInt()),
        Coat("Tai cụp", 0xFFC98C5E.toInt(), 0xFFFFF3E4.toInt(), 0xFFEFA39C.toInt()),
    )),
    MOUSE("Chuột", LureKind.CHEESE, Weather.LEAVES, 64f, 470f, listOf(
        Coat("Xám khói", 0xFFA4A9B8.toInt(), 0xFFF5F0F2.toInt(), 0xFFF7A8B8.toInt(), ink = 0xFF4A3E4C.toInt()),
        Coat("Trắng sữa", 0xFFFCF8F3.toInt(), 0xFFFFFFFF.toInt(), 0xFFF9B4C0.toInt(), ink = 0xFF6B4A50.toInt()),
        Coat("Nâu hạt dẻ", 0xFFC08A5C.toInt(), 0xFFFFEFD9.toInt(), 0xFFF3A59E.toInt(), ink = 0xFF5A3826.toInt()),
        Coat("Xanh mộng", 0xFF8FB4E0.toInt(), 0xFFF2F7FD.toInt(), 0xFFFFB3C6.toInt(), ink = 0xFF33456B.toInt()),
    ));
}
