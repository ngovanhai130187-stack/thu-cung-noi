package vn.thucungnoi.app

import android.Manifest
import android.app.KeyguardManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.content.res.Configuration
import android.hardware.display.DisplayManager
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.provider.Settings
import android.util.Log
import android.view.Display
import android.view.WindowManager
import androidx.core.content.ContextCompat

/** Giữ con vật sống trên màn hình khi người dùng đang ở ứng dụng khác. */
class PetService : Service() {
    private lateinit var settings: PetSettings
    private lateinit var windowContext: Context
    private var overlay: PetOverlay? = null
    private var hidden = false
    /** Màn hình sáng và đã mở khóa. Ngược lại thì cả ứng dụng nghỉ: không vẽ, không nghe, không nói. */
    private var awake = true
    private var checkedAt = 0L
    private val power by lazy { getSystemService(PowerManager::class.java) }
    private val locked get() = getSystemService(KeyguardManager::class.java).isKeyguardLocked
    /** Hệ thống đã cho dịch vụ này dùng micro khi ứng dụng không mở. */
    private var micReady = false
    private val talker by lazy { Talker(this) { overlay } }

    private val onSettings = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        apply()
        // Thông báo có ghi tên con vật.
        if ((key?.startsWith("name_") == true || key == "flock") && settings.load().enabled) {
            getSystemService(NotificationManager::class.java).notify(NOTE_ID, notification())
        }
    }

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                Intent.ACTION_SCREEN_OFF -> rest()
                Intent.ACTION_SCREEN_ON -> lookAtLock.run()
                Intent.ACTION_USER_PRESENT -> wakeUp()
                PowerManager.ACTION_POWER_SAVE_MODE_CHANGED -> if (awake) apply()
                VOLUME_CHANGED -> if (awake && intent.getIntExtra(VOLUME_STREAM, -1) == android.media.AudioManager.STREAM_MUSIC) overlay?.heardVolume()
            }
        }
    }

    private val main = Handler(Looper.getMainLooper())
    /** Màn đang sáng mà còn khóa thì xem lại sau, phòng khi hệ thống không báo lúc mở khóa. */
    private var darkLooks = 0
    private val lookAtLock = object : Runnable {
        override fun run() {
            main.removeCallbacks(this)
            if (awake) return
            // Bấm nguồn hai lần thật nhanh thì hệ thống có thể gộp mất tín hiệu sáng màn, nên xem lại thêm vài lượt rồi mới thôi.
            if (power.isInteractive) darkLooks = 0 else if (++darkLooks > 10) { darkLooks = 0; return }
            if (locked || darkLooks > 0) main.postDelayed(this, 2000) else wakeUp()
        }
    }

    private fun rest() { main.removeCallbacks(lookAtLock); darkLooks = 0; if (awake) { awake = false; apply() } }

    private fun wakeUp() {
        if (awake) return
        main.removeCallbacks(lookAtLock)
        awake = true
        apply()
        overlay?.greet()
        lookForUpdate()
    }

    /** Lúc mở khóa, cách nhau ít nhất nửa ngày, để người dùng không phải tự vào xem. */
    private fun lookForUpdate() {
        val now = SystemClock.elapsedRealtime()
        if (checkedAt != 0L && now - checkedAt < CHECK_MS) return
        checkedAt = now
        Updater.of(this).check(quiet = true) { Notes.updateFound(this, it) }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        settings = PetSettings(this)
        awake = power.isInteractive && !locked
        val display = getSystemService(DisplayManager::class.java).getDisplay(Display.DEFAULT_DISPLAY)
        windowContext = createWindowContext(display, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, null)
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(CHANNEL, "Con vật đang chạy", NotificationManager.IMPORTANCE_LOW).apply { setShowBadge(false) },
        )
        ContextCompat.registerReceiver(
            this, receiver,
            IntentFilter().apply {
                addAction(Intent.ACTION_SCREEN_OFF); addAction(Intent.ACTION_SCREEN_ON); addAction(Intent.ACTION_USER_PRESENT); addAction(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED); addAction(VOLUME_CHANGED)
            },
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )
        settings.listen(onSettings)
        power.addThermalStatusListener(mainExecutor, onHeat)
        running = this
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_TOGGLE -> hidden = !hidden
            ACTION_QUIT -> settings.update { it.copy(enabled = false) }
        }
        goForeground()
        talker.retryWake()
        apply()
        lookAtLock.run()
        return START_STICKY
    }

    /** Micro chỉ được cấp cho dịch vụ khi ứng dụng đang mở, nên sau khi khởi động lại máy phải mở ứng dụng một lần. */
    private fun goForeground() {
        val plain = ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
        val wanted = settings.load().let { it.wake && it.enabled } && checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        micReady = wanted
        if (wanted) try {
            startForeground(NOTE_ID, notification(), plain or ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE)
            return
        } catch (e: SecurityException) {
            micReady = false
            Log.i(TAG, "Chưa được dùng micro ở nền: ${e.message}")
        }
        startForeground(NOTE_ID, notification(), plain)
    }

    private fun apply() {
        val config = settings.load()
        if (!config.enabled || !Settings.canDrawOverlays(this)) {
            removeOverlay()
            talk(config)
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return
        }
        val landscape = resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
        if (hidden || landscape && config.hideLandscape) { removeOverlay(); talk(config); return }
        val current = overlay
        if (current != null) { current.saver = gentle; current.apply(config); current.setPaused(!awake); talk(config); return }
        val next = PetOverlay(windowContext, config) { startActivity(ListenActivity.intent(this)) }
        try {
            next.show()
            overlay = next
            next.saver = gentle
            next.setPaused(!awake)
            next.greet()
            talk(config)
        } catch (e: WindowManager.BadTokenException) {
            Log.w(TAG, "Hệ thống không cho vẽ nổi", e)
            next.remove()
        }
    }

    /** Máy đang ấm lên, do bất cứ ứng dụng nào: con vật vẽ thưa lại; nóng hẳn thì thôi nghe từ khóa tới khi nguội. */
    private var heat = 0
    private val gentle get() = power.isPowerSaveMode || heat >= PowerManager.THERMAL_STATUS_MODERATE
    private val onHeat = PowerManager.OnThermalStatusChangedListener { if (it != heat) { heat = it; if (overlay != null) apply() } }

    private fun talk(config: PetConfig) = talker.apply(config, overlay != null && awake && config.enabled, micReady && heat < PowerManager.THERMAL_STATUS_SEVERE)

    private fun removeOverlay() { overlay?.remove(); overlay = null }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        apply()
        // Hệ thống có thể chưa kịp đổi kích thước màn, nên đo lại ở nhịp sau.
        overlay?.remeasureSoon()
    }

    override fun onDestroy() {
        if (running === this) running = null
        settings.unlisten(onSettings)
        power.removeThermalStatusListener(onHeat)
        unregisterReceiver(receiver)
        main.removeCallbacksAndMessages(null)
        talker.close()
        removeOverlay()
        super.onDestroy()
    }

    private fun notification(): Notification {
        val config = settings.load()
        val who = config.members.joinToString(", ") { it.name.ifBlank { it.species.label } }
        val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        val call = PendingIntent.getActivity(this, 1, ListenActivity.intent(this), PendingIntent.FLAG_IMMUTABLE)
        return Notification.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(if (hidden) "$who đang trốn" else "$who đang chơi trên màn hình")
            .setContentText(
                when {
                    config.wake && micReady -> "Đang đợi bạn gọi, ví dụ: ${config.members.first().let { it.name.ifBlank { it.species.label } }} ơi, mở YouTube"
                    config.wake -> "Mở ứng dụng một lần để bật lại nghe từ khóa"
                    else -> "Bấm đúp vào con vật rồi đọc tên ứng dụng muốn mở"
                },
            )
            .setContentIntent(open)
            .setOngoing(true)
            .addAction(Notification.Action.Builder(null, "Gọi ứng dụng", call).build())
            .addAction(action(if (hidden) "Hiện lại" else "Tạm ẩn", ACTION_TOGGLE))
            .addAction(action("Tắt", ACTION_QUIT))
            .setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE)
            .build()
    }

    private fun action(label: String, action: String): Notification.Action {
        val pi = PendingIntent.getService(
            this, action.hashCode(), Intent(this, PetService::class.java).setAction(action), PendingIntent.FLAG_IMMUTABLE,
        )
        return Notification.Action.Builder(null, label, pi).build()
    }

    fun fetch(icon: android.graphics.drawable.Drawable, onPress: () -> Unit) = overlay?.fetch(icon, onPress) ?: false
    /** Màn nghe mở ra hoặc đóng lại. */
    fun listen(open: Boolean) { talker.listenScreen(open); if (open) overlay?.listen() else overlay?.stopListening() }
    fun answer(topic: Topic) = overlay != null && awake.also { if (it) talker.answer(topic) }
    fun perform(who: Species?, c: Command.Do) = overlay != null && awake && overlay?.perform(who, c) == true
    fun callHome(who: Species? = null) { overlay?.callHome(who) }
    fun letOut(who: Species? = null) { overlay?.letOut(who) }

    companion object {
        /** Dịch vụ đang chạy trong cùng tiến trình, để màn nghe giọng nói sai việc cho đàn. */
        var running: PetService? = null
            private set

        private const val CHECK_MS = 12 * 3_600_000L
        private const val TAG = "PetService"
        private const val CHANNEL = "pet"
        private const val NOTE_ID = 1
        private const val ACTION_TOGGLE = "vn.thucungnoi.app.TOGGLE"
        private const val ACTION_QUIT = "vn.thucungnoi.app.QUIT"
        private const val VOLUME_CHANGED = "android.media.VOLUME_CHANGED_ACTION"
        private const val VOLUME_STREAM = "android.media.EXTRA_VOLUME_STREAM_TYPE"

        fun start(context: Context) =
            ContextCompat.startForegroundService(context, Intent(context, PetService::class.java))
    }
}
