package vn.thucungnoi.app

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioAttributes
import android.media.AudioManager
import android.os.BatteryManager
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import java.time.LocalDateTime
import java.util.Locale
import kotlin.random.Random

/** Phần trò chuyện của cả đàn: nghe từ khóa, làm theo lời gọi, thỉnh thoảng tự nói. */
class Talker(private val context: Context, private val overlay: () -> PetOverlay?) {
    private val main = Handler(Looper.getMainLooper())
    private val audio = context.getSystemService(AudioManager::class.java)
    private val chatter = Chatter()
    private val sky = Sky()
    private val ear = WakeEar(context, ::patience, ::heard) { why -> wakeBroken = true; speak(null, why, aloud = false) }
    private var config = PetConfig()
    private var active = false
    private var micReady = false
    private var wakeBroken = false
    /** Màn nghe đang mở và tự dùng micro. */
    private var screenOpen = false
    private var speaking = false

    /** Con vừa được gọi tên và đang đợi lệnh. */
    private var waiting = false
    private var waitingFor: Species? = null
    private var waitingAll = false
    private var misses = 0

    private var tts: TextToSpeech? = null
    private var ttsReady = false

    private val chat = Runnable {
        if (active && !waiting && !screenOpen) { val f = facts(); overlay()?.anyone()?.let { speak(it, chatter.line(chatter.pick(f), f, it)) } }
        planChat()
    }
    private val giveUp = Runnable { stopWaiting() }
    private val spoken = Runnable { speaking = false; tune() }

    fun apply(next: PetConfig, visible: Boolean, micReady: Boolean) {
        if (next.wake != config.wake || next.keyword != config.keyword) wakeBroken = false
        val was = active && config.talk
        config = next; active = visible; this.micReady = micReady
        if (next.voice && next.talk && visible && tts == null) startVoice()
        if (visible && next.talk) { sky.now(next.place); if (!was) planChat(FIRST_CHAT_MS) }
        if (!visible) { main.removeCallbacksAndMessages(null); stopWaiting(); hush(); stopVoice() } else if (!next.talk) main.removeCallbacks(chat)
        tune()
    }

    /** Người dùng vừa mở lại ứng dụng: thử nghe lại dù lần trước hỏng. */
    fun retryWake() { wakeBroken = false }

    fun listenScreen(open: Boolean) { screenOpen = open; if (open) { stopWaiting(); hush() }; tune() }

    fun close() {
        active = false
        main.removeCallbacksAndMessages(null)
        ear.set(false)
        stopVoice()
    }

    private fun tune() = ear.set(active && config.wake && micReady && !wakeBroken && !screenOpen && !speaking)

    private fun planChat(ms: Long = Random.nextLong(CHAT_MIN_MS, CHAT_MAX_MS)) {
        main.removeCallbacks(chat)
        if (active && config.talk) main.postDelayed(chat, ms)
    }

    // ---- Nghe ----

    /** Đang nghe dở câu [said]: đợi bao lâu nữa thì làm; null là chưa ai gọi. */
    private fun patience(said: String): Long? {
        val call = WakeWord.find(listOf(said), config.members, config.keyword)
        return when {
            call != null && call.rest.isBlank() -> 1200L
            call != null -> AppMatcher.pause(call.rest, Apps.installed(context))
            waiting -> AppMatcher.pause(said, Apps.installed(context))
            else -> null
        }
    }

    private fun heard(said: List<String>) {
        val call = WakeWord.find(said, config.members, config.keyword)
        when {
            call != null && call.rest.isBlank() -> { waitingAll = call.all; wait(call.species, if (call.all) "Dạ, cả đàn nghe đây!" else "Dạ, mình nghe đây!") }
            call != null -> { waitingAll = call.all; overlay()?.listen(call.species); obey(listOf(call.rest), call.species) }
            waiting -> obey(said, waitingFor)
        }
    }

    private fun wait(who: Species?, line: String) {
        waiting = true; waitingFor = who; misses = 0
        overlay()?.listen(who)
        // Chỉ hiện chữ: đọc thành tiếng thì micro nghe lẫn vào câu lệnh.
        speak(who, line, aloud = false)
        main.removeCallbacks(giveUp); main.postDelayed(giveUp, WAIT_MS)
    }

    private fun stopWaiting() {
        main.removeCallbacks(giveUp)
        if (waiting) overlay()?.stopListening()
        waiting = false
    }

    private fun obey(said: List<String>, who: Species?) {
        fun retry(line: String) {
            if (waiting && ++misses >= 2) { speak(who, "Lúc khác gọi mình nhé!", aloud = false); stopWaiting(); return }
            val had = misses; wait(who, line); misses = had
        }
        when (val c = AppMatcher.understand(said, Apps.installed(context))) {
            null -> retry("Mình chưa rõ, bạn đọc lại nhé")
            is Command.Unsure -> retry("${c.apps.take(3).joinToString(" hay ") { it.label }}? Đọc đủ tên nhé")
            is Command.Ask -> { stopWaiting(); overlay()?.stopListening(); answer(c.topic, who) }
            Command.GoHome -> { stopWaiting(); overlay()?.stopListening(); overlay()?.callHome(who) }
            Command.ComeOut -> { stopWaiting(); overlay()?.stopListening(); overlay()?.letOut(who) }
            is Command.Do -> {
                overlay()?.perform(who, if (waitingAll) Command.Do(c.trick, c.times, all = true) else c)
                stopWaiting()
            }
            is Command.Open -> {
                speak(who, "Để mình mở ${c.app.label}!", aloud = false)
                val sent = overlay()?.fetch(Apps.icon(context, c.app)) { open(c.app, who) } == true
                waiting = false; main.removeCallbacks(giveUp)
                if (!sent) open(c.app, who)
            }
        }
    }

    private fun open(app: AppEntry, who: Species?) { Apps.open(context, app)?.let { speak(who, it, aloud = false) } }

    // ---- Nói ----

    fun answer(topic: Topic, who: Species? = null) {
        fun say() { val s = who ?: overlay()?.anyone() ?: return; val f = facts(); speak(s, chatter.line(topic, f, s)) }
        if (topic == Topic.WEATHER && config.place.isNotBlank() && sky.now(config.place) == null) {
            speak(who, "Đợi mình ngó trời chút nhé", aloud = false)
            sky.now(config.place)
            main.postDelayed({
                val s = who ?: overlay()?.anyone() ?: return@postDelayed
                if (sky.now(config.place) == null) speak(s, "Mình chưa xem được thời tiết ở ${config.place}", aloud = false) else say()
            }, 4000)
        } else say()
    }

    private fun facts(): Facts {
        val b = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = b?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1; val full = b?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        return Facts(if (level < 0) -1 else level * 100 / full, (b?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) ?: 0) != 0, LocalDateTime.now(), sky.now(config.place))
    }

    private fun speak(who: Species?, line: String, aloud: Boolean = true) {
        overlay()?.say(who, line, 2500L + line.length * 70L) ?: return
        // Máy để im lặng, đang gọi điện hay đang phát nhạc thì chỉ hiện chữ.
        if (!aloud || !config.voice || !ttsReady || audio.ringerMode != AudioManager.RINGER_MODE_NORMAL || audio.mode != AudioManager.MODE_NORMAL || audio.isMusicActive) return
        val engine = tts ?: return
        engine.setPitch(when (who) { Species.BIRD, Species.MOUSE -> 1.7f; Species.CAT, Species.CHICKEN, Species.DUCK, Species.RABBIT -> 1.45f; Species.DOG, Species.CAPYBARA -> 0.85f; else -> 1.2f })
        speaking = true; tune()
        main.removeCallbacks(spoken); main.postDelayed(spoken, 15_000)
        engine.speak(line, TextToSpeech.QUEUE_FLUSH, null, "pet")
    }

    private fun hush() { tts?.stop(); main.removeCallbacks(spoken); speaking = false }

    /** Trả lại bộ đọc của máy, để nó cũng được nghỉ. */
    private fun stopVoice() { tts?.shutdown(); tts = null; ttsReady = false }

    private fun startVoice() {
        var mine: TextToSpeech? = null
        mine = TextToSpeech(context) { status ->
            val engine = mine ?: return@TextToSpeech
            if (engine !== tts) return@TextToSpeech
            ttsReady = status == TextToSpeech.SUCCESS && engine.setLanguage(Locale.forLanguageTag("vi-VN")) >= TextToSpeech.LANG_AVAILABLE
            engine.setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build())
            engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(id: String?) = Unit
                override fun onDone(id: String?) { end() }
                @Deprecated("Bản cũ của Android vẫn gọi") override fun onError(id: String?) { end() }
                override fun onError(id: String?, code: Int) { end() }
                override fun onStop(id: String?, interrupted: Boolean) { end() }
                private fun end() { main.removeCallbacks(spoken); main.postDelayed(spoken, 300) }
            })
        }
        tts = mine
    }

    private companion object {
        const val FIRST_CHAT_MS = 25_000L
        const val CHAT_MIN_MS = 90_000L
        const val CHAT_MAX_MS = 240_000L
        const val WAIT_MS = 8_000L
    }
}
