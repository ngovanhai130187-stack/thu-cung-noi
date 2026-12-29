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

    @Test fun asksInsteadOfOpeningTheWrongApp() {
        val more = listOf("Google Maps", "Google Drive", "Zalo", "Tiki", "Lịch").map { AppEntry(it, "x." + it.lowercase().replace(' ', '.'), "Main") }
        fun say(s: String) = AppMatcher.understand(listOf(s), more)
        assertEquals(listOf("Google Maps", "Google Drive"), (say("mở google") as Command.Unsure).apps.map { it.label })
        assertEquals("Google Drive", (say("mở google drive") as Command.Open).app.label)
        assertEquals("Zalo", (say("mở zalo chat") as Command.Open).app.label)
        assertNull(say("mở tiktok")); assertNull(say("mở du lịch bụi")); assertNull(say("mở viber"))
    }

    @Test fun opensPhoneSettingsPages() {
        fun page(s: String) = (AppMatcher.understand(listOf(s), apps) as Command.Open).app
        assertEquals("Wi-Fi", page("mở wifi").label); assertEquals("Wi-Fi", page("mở cài đặt wifi").label); assertEquals("Wi-Fi", page("bật oai phai").label)
        assertEquals("Bluetooth", page("mở bluetooth").label); assertEquals("Âm thanh", page("cài đặt âm thanh").label); assertEquals("Màn hình", page("mở cài đặt màn hình").label)
        assertEquals("Pin", page("mở pin").label); assertEquals("Chế độ máy bay", page("bật chế độ máy bay").label)
        assertEquals("Cài đặt", page("mở cài đặt").label); assertEquals("com.android.settings", page("cài đặt điện thoại").packageName)
    }

    @Test fun actsAtOnceWhenTheNameIsCompleteAndWaitsWhenItMayGoOn() {
        assertEquals(0L, AppMatcher.pause("mở Zalo", apps)); assertEquals(0L, AppMatcher.pause("mở cài đặt wifi", apps)); assertEquals(0L, AppMatcher.pause("mở bluetooth", apps))
        // Còn YouTube Music, và còn có thể nói tiếp "cài đặt wifi".
        assertEquals(2000L, AppMatcher.pause("mở youtube", apps)); assertEquals(0L, AppMatcher.pause("mở youtube music", apps)); assertEquals(2000L, AppMatcher.pause("mở cài đặt", apps))
        assertEquals(2000L, AppMatcher.pause("mở", apps)); assertEquals(2000L, AppMatcher.pause("hôm nay trời", apps))
    }

    @Test fun understandsHerdingCommands() {
        assertEquals(Command.GoHome, AppMatcher.understand(listOf("Về chuồng"), apps))
        assertEquals(Command.ComeOut, AppMatcher.understand(listOf("ra chơi"), apps))
    }

    @Test fun refusesToGuess() {
        assertNull(open("hôm nay trời đẹp quá")); assertNull(open("")); assertNull(AppMatcher.understand(emptyList(), apps))
    }
}
