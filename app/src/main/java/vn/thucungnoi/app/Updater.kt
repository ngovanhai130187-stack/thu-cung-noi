package vn.thucungnoi.app

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageInstaller
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.core.content.IntentCompat
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import kotlin.concurrent.thread

sealed interface UpdateState {
    data object Unknown : UpdateState
    data object Checking : UpdateState
    data object UpToDate : UpdateState
    data class Ready(val version: String) : UpdateState
    /** [done] từ 0 đến 1. */
    data class Downloading(val version: String, val done: Float) : UpdateState
    data class Installing(val version: String) : UpdateState
    /** [version] khác null khi đã biết có bản mới, để người dùng thử tải lại. */
    data class Failed(val why: String, val version: String? = null) : UpdateState
}

/**
 * Xem trang Releases có bản mới không, tải về rồi nhờ hệ thống cài.
 * Android tự từ chối APK khác tên gói, khác khóa ký hoặc cũ hơn bản đang dùng.
 */
class Updater(context: Context) {
    private val app = context.applicationContext
    private val main = Handler(Looper.getMainLooper())
    val current: String = app.packageManager.getPackageInfo(app.packageName, 0).versionName.orEmpty()
    var state by mutableStateOf<UpdateState>(UpdateState.Unknown)
        private set

    init {
        ContextCompat.registerReceiver(app, Results(), IntentFilter(ACTION_RESULT), ContextCompat.RECEIVER_NOT_EXPORTED)
    }

    private var checkedAt = 0L
    private val working get() = state.let { it is UpdateState.Checking || it is UpdateState.Downloading || it is UpdateState.Installing }
    private fun put(next: UpdateState) { main.post { state = next } }

    /** [quiet] là lần tự kiểm tra khi mở ứng dụng: không có mạng thì im lặng. */
    fun check(quiet: Boolean) {
        val now = SystemClock.elapsedRealtime()
        if (working || quiet && (state is UpdateState.Ready || state is UpdateState.Failed || checkedAt != 0L && now - checkedAt < RECHECK_MS)) return
        checkedAt = now
        state = UpdateState.Checking
        thread(name = "xem-ban-moi") {
            put(
                try {
                    val found = latest()
                    if (Versions.newer(found, current)) UpdateState.Ready(found) else UpdateState.UpToDate
                } catch (e: IOException) {
                    Log.w(TAG, "Không xem được bản mới", e)
                    if (quiet) UpdateState.Unknown else UpdateState.Failed(if (e is NotPublic) e.message!! else "Không kết nối được tới GitHub. Bạn kiểm tra mạng rồi thử lại.")
                },
            )
        }
    }

    fun install(version: String) {
        if (working) return
        state = UpdateState.Downloading(version, 0f)
        thread(name = "tai-ban-moi") {
            val installer = app.packageManager.packageInstaller
            var id = -1
            try {
                val http = open("$SITE/download/v$version/$FILE", follow = true)
                try {
                    if (http.responseCode != 200) throw IOException("HTTP ${http.responseCode}")
                    val size = http.contentLengthLong
                    val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL)
                    params.setAppPackageName(app.packageName)
                    if (size > 0) params.setSize(size)
                    id = installer.createSession(params)
                    installer.openSession(id).use { session ->
                        session.openWrite("base.apk", 0, size).use { out ->
                            http.inputStream.use { input ->
                                val buffer = ByteArray(64 * 1024)
                                var got = 0L; var shown = 0
                                while (true) {
                                    val n = input.read(buffer)
                                    if (n < 0) break
                                    out.write(buffer, 0, n); got += n
                                    val percent = if (size > 0) (got * 100 / size).toInt() else 0
                                    if (percent != shown) { shown = percent; put(UpdateState.Downloading(version, percent / 100f)) }
                                }
                                if (size > 0 && got != size) throw IOException("Tải thiếu: $got/$size")
                            }
                            session.fsync(out)
                        }
                        put(UpdateState.Installing(version))
                        // Hệ thống phải ghi thêm kết quả vào intent nên cần FLAG_MUTABLE.
                        val done = PendingIntent.getBroadcast(
                            app, id, Intent(ACTION_RESULT).setPackage(app.packageName).putExtra(EXTRA_VERSION, version),
                            PendingIntent.FLAG_MUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
                        )
                        session.commit(done.intentSender)
                    }
                } finally {
                    http.disconnect()
                }
            } catch (e: IOException) {
                Log.w(TAG, "Không tải được bản mới", e)
                if (id >= 0) runCatching { installer.abandonSession(id) }
                put(UpdateState.Failed("Chưa tải được bản $version. Bạn kiểm tra mạng rồi thử lại.", version))
            }
        }
    }

    /** Trang "latest" chuyển hướng tới .../releases/tag/v2.1.0, nên không cần gọi API có giới hạn lượt. */
    private fun latest(): String {
        val http = open("$SITE/latest", follow = false)
        try {
            val code = http.responseCode
            if (code == 404) throw NotPublic()
            val to = http.getHeaderField("Location") ?: throw IOException("HTTP $code")
            return Versions.fromTag(to) ?: throw IOException("Không có bản nào ở $to")
        } finally {
            http.disconnect()
        }
    }

    private fun open(url: String, follow: Boolean) = (URL(url).openConnection() as HttpURLConnection).apply {
        instanceFollowRedirects = follow
        connectTimeout = 15_000; readTimeout = 30_000
        useCaches = false
    }

    private class NotPublic : IOException("Trang tải trên GitHub chưa công khai nên chưa xem được bản mới.")

    private inner class Results : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            val version = intent.getStringExtra(EXTRA_VERSION).orEmpty()
            when (val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)) {
                PackageInstaller.STATUS_PENDING_USER_ACTION ->
                    IntentCompat.getParcelableExtra(intent, Intent.EXTRA_INTENT, Intent::class.java)
                        ?.let { app.startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                // Cài xong thì tiến trình này bị thay, thường không kịp nhận.
                PackageInstaller.STATUS_SUCCESS -> state = UpdateState.UpToDate
                PackageInstaller.STATUS_FAILURE_ABORTED -> state = UpdateState.Ready(version)
                else -> {
                    Log.w(TAG, "Cài lỗi $status: ${intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE)}")
                    state = UpdateState.Failed(
                        when (status) {
                            PackageInstaller.STATUS_FAILURE_STORAGE -> "Máy không đủ chỗ trống để cài bản $version."
                            PackageInstaller.STATUS_FAILURE_BLOCKED -> "Máy đang chặn cài ứng dụng ngoài cửa hàng. Máy Samsung thì tắt Auto Blocker rồi thử lại."
                            else -> "Máy không cài được bản $version."
                        }, version,
                    )
                }
            }
        }
    }

    companion object {
        const val SITE = "https://github.com/ngovanhai130187-stack/thu-cung-noi/releases"
        private const val RECHECK_MS = 30 * 60_000L
        private const val FILE = "ThuCungNoi.apk"
        private const val TAG = "Updater"
        private const val ACTION_RESULT = "vn.thucungnoi.app.INSTALL_RESULT"
        private const val EXTRA_VERSION = "version"

        private var shared: Updater? = null
        fun of(context: Context) = shared ?: Updater(context).also { shared = it }
    }
}

object Versions {
    private val TAG = Regex("/tag/v(\\d+\\.\\d+\\.\\d+)$")
    fun fromTag(url: String): String? = TAG.find(url)?.groupValues?.get(1)

    fun newer(found: String, current: String): Boolean {
        val a = parts(found); val b = parts(current)
        for (i in 0 until maxOf(a.size, b.size)) {
            val d = a.getOrElse(i) { 0 } - b.getOrElse(i) { 0 }
            if (d != 0) return d > 0
        }
        return false
    }

    private fun parts(v: String) = v.split('.').map { it.toIntOrNull() ?: 0 }
}
