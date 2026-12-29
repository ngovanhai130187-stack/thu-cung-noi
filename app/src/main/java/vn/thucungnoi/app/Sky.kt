package vn.thucungnoi.app

import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import org.json.JSONException
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import kotlin.concurrent.thread

/** Thời tiết thật từ Open-Meteo. Chỉ gửi tên nơi người dùng tự gõ, không đọc vị trí của máy. */
class Sky {
    private val main = Handler(Looper.getMainLooper())
    private var place = ""
    private var known: SkyNow? = null
    private var at = 0L
    private var asked = 0L

    /** Bản còn mới của [wanted], hoặc null. Bản cũ hay chưa có thì tải ngầm rồi gọi [then]. */
    fun now(wanted: String, then: (() -> Unit)? = null): SkyNow? {
        val time = SystemClock.elapsedRealtime()
        if (wanted != place) { place = wanted; known = null; asked = 0L }
        if (wanted.isBlank()) return null
        val fresh = known?.takeIf { time - at < FRESH_MS }
        if (fresh == null && (asked == 0L || time - asked > RETRY_MS)) {
            asked = time
            thread(name = "thoi-tiet") {
                val got = try { fetch(wanted) } catch (e: IOException) { Log.w("Sky", "Không tải được thời tiết", e); null } catch (e: JSONException) { Log.w("Sky", "Dữ liệu thời tiết lạ", e); null }
                main.post { if (wanted == place) { if (got != null) { known = got; at = SystemClock.elapsedRealtime() }; then?.invoke() } }
            }
        } else if (fresh == null) then?.let { main.post(it) }
        return fresh
    }

    private fun fetch(name: String): SkyNow? {
        val (label, lat, lon) = SkyJson.place(get("https://geocoding-api.open-meteo.com/v1/search?count=1&language=vi&name=" + URLEncoder.encode(name.trim(), "UTF-8"))) ?: return null
        return SkyJson.now(
            label,
            get("https://api.open-meteo.com/v1/forecast?latitude=$lat&longitude=$lon&current=temperature_2m,weather_code&daily=temperature_2m_max,temperature_2m_min,precipitation_probability_max&timezone=auto&forecast_days=1"),
        )
    }

    private fun get(url: String): String {
        val http = URL(url).openConnection() as HttpURLConnection
        try {
            http.connectTimeout = 10_000; http.readTimeout = 10_000
            if (http.responseCode != 200) throw IOException("HTTP ${http.responseCode}")
            return http.inputStream.bufferedReader().use { it.readText() }
        } finally {
            http.disconnect()
        }
    }

    private companion object {
        const val FRESH_MS = 45 * 60_000L
        const val RETRY_MS = 60_000L
    }
}

object SkyJson {
    fun place(json: String): Triple<String, Double, Double>? =
        JSONObject(json).optJSONArray("results")?.optJSONObject(0)?.let { Triple(it.getString("name"), it.getDouble("latitude"), it.getDouble("longitude")) }

    fun now(place: String, json: String): SkyNow {
        val all = JSONObject(json); val current = all.getJSONObject("current"); val day = all.getJSONObject("daily")
        return SkyNow(
            place, current.getDouble("temperature_2m"), current.getInt("weather_code"),
            day.getJSONArray("temperature_2m_min").getDouble(0), day.getJSONArray("temperature_2m_max").getDouble(0),
            day.getJSONArray("precipitation_probability_max").optInt(0, 0),
        )
    }
}
