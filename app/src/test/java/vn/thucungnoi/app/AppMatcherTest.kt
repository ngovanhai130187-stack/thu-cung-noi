package vn.thucungnoi.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AppMatcherTest {
    private val apps = listOf(
        "YouTube" to "com.google.android.youtube", "Facebook" to "com.facebook.katana", "Messenger" to "com.facebook.orca",
        "Zalo" to "com.zing.zalo", "TikTok" to "com.ss.android.ugc.trill", "Maps" to "com.google.android.apps.maps",
        "Máy ảnh" to "com.sec.android.app.camera", "Cài đặt" to "com.android.settings", "Đồng hồ" to "com.sec.android.app.clockpackage",
        "CH Play" to "com.android.vending", "Lịch" to "com.samsung.android.calendar", "Máy tính" to "com.sec.android.app.popupcalculator",
        "Google" to "com.google.android.googlequicksearchbox", "Gmail" to "com.google.android.gm", "VCB Digibank" to "com.VCB",
        "Bộ sưu tập" to "com.sec.android.gallery3d", "Shopee" to "com.shopee.vn", "YouTube Music" to "com.google.android.apps.youtube.music",
    ).map { AppEntry(it.first, it.second, "Main") }

    private fun open(vararg said: String) = (AppMatcher.understand(said.toList(), apps) as? Command.Open)?.app?.label

    @Test fun findsAppsByNameWithOrWithoutTheVerb() {
        assertEquals("YouTube", open("youtube")); assertEquals("YouTube", open("Mở YouTube")); assertEquals("Zalo", open("mở ứng dụng Zalo giúp tôi"))
        assertEquals("Máy ảnh", open("mở máy ảnh lên")); assertEquals("Đồng hồ", open("đồng hồ")); assertEquals("Lịch", open("lịch"))
        assertEquals("YouTube Music", open("mở youtube music")); assertEquals("VCB Digibank", open("mở digibank"))
    }

    @Test fun forgivesVietnameseHearingOfForeignNames() {
        assertEquals("YouTube", open("mở du túp")); assertEquals("Facebook", open("phây búc")); assertEquals("TikTok", open("tóp tóp"))
        assertEquals("Zalo", open("da lô")); assertEquals("Shopee", open("sốp bi", "shoppee")); assertEquals("Maps", open("mở bản đồ"))
        assertEquals("Messenger", open("mở mess"))
    }

    @Test fun understandsHerdingCommands() {
        assertEquals(Command.GoHome, AppMatcher.understand(listOf("Về chuồng"), apps))
        assertEquals(Command.ComeOut, AppMatcher.understand(listOf("ra chơi"), apps))
    }

    @Test fun refusesToGuess() {
        assertNull(open("hôm nay trời đẹp quá")); assertNull(open("")); assertNull(AppMatcher.understand(emptyList(), apps))
    }
}
