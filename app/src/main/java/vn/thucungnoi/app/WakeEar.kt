package vn.thucungnoi.app

import android.content.Context
import android.content.Intent
import android.media.AudioFormat
import android.media.AudioManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.util.Log

/** Đổi giọng nói tiếng Việt thành chữ; dùng chung cho màn nghe và tai nghe từ khóa. */
fun speechIntent(): Intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
    .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
    .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "vi-VN")
    .putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 5)
    .putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
    // Nhiều máy bỏ qua hai số này, nên còn có [Pause] tự đếm.
    .putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, AppMatcher.PAUSE_MS)
    .putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, AppMatcher.PAUSE_MS)

fun Bundle.phrases(): List<String> = getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.filter { it.isNotBlank() }.orEmpty()

/** Tự chốt câu nói khi người dùng ngừng, không đợi máy nghe báo xong. */
class Pause(private val main: Handler, private val done: (List<String>) -> Unit) {
    private var said = emptyList<String>()
    private val fire = Runnable { val s = said; clear(); if (s.isNotEmpty()) done(s) }

    /** Vừa nghe thêm được chữ. [wait] null là chưa có gì đáng làm. */
    fun heard(phrases: List<String>, wait: Long?) {
        // Máy có thể gửi lại y nguyên chữ cũ; khi đó không đếm lại từ đầu.
        if (phrases == said) return
        main.removeCallbacks(fire)
        said = if (wait == null) emptyList() else phrases
        if (wait != null) main.postDelayed(fire, wait)
    }

    fun clear() { main.removeCallbacks(fire); said = emptyList() }
}

/**
 * Đợi từ khóa. Bình thường chỉ có [Mic] canh tiếng, rất nhẹ; có người nói thì mới mở bộ nhận giọng nói và đưa âm thanh cho nó.
 * Máy nào có dịch vụ giọng nói không nhận âm thanh kiểu đó thì quay về cách cũ: mở từng lượt nghe nối nhau.
 * Nhường micro và loa khi máy đang gọi điện hay phát nhạc, phim.
 */
class WakeEar(private val context: Context, private val patience: (String) -> Long?, private val onHeard: (List<String>) -> Unit, private val onBroken: (String) -> Unit) {
    private val main = Handler(Looper.getMainLooper())
    private val audio = context.getSystemService(AudioManager::class.java)
    private var recognizer: SpeechRecognizer? = null
    private var on = false
    private var failures = 0
    // Nhận giọng nói ngay trên máy thì lời nói không rời điện thoại, nên ưu tiên khi có.
    private var onDevice = Build.VERSION.SDK_INT >= 33 && SpeechRecognizer.isOnDeviceRecognitionAvailable(context)

    /** Dịch vụ giọng nói nhận được âm thanh từ [mic]; [proven] là đã có lần nghe ra chữ bằng cách này. */
    private var feeds = Build.VERSION.SDK_INT >= 33
    private var proven = false
    private var blanks = 0
    private var mic: Mic? = null
    private var hearing = false
    private var notBefore = 0L
    private var micFails = 0
    /** Số lượt liền nhau không ai nói gì, chỉ tính ở cách cũ. */
    private var silent = 0

    private val next = Runnable { round() }
    private val watch = Runnable { round() }
    /** Dịch vụ im luôn không báo kết quả thì bỏ lượt đó. */
    private val giveUp = Runnable { if (hearing) { drop(); pause.clear(); again(1000) } }
    private val pause: Pause = Pause(main) { said -> recognizer?.cancel(); failures = 0; onHeard(said); again(250) }

    fun set(wanted: Boolean) {
        if (wanted == on) return
        on = wanted
        main.removeCallbacks(next); main.removeCallbacks(watch); pause.clear()
        if (on) { failures = 0; silent = 0; notBefore = 0L; main.post(next) } else { closeMic(); drop() }
    }

    private val mediaBusy get() = audio.mode != AudioManager.MODE_NORMAL || audio.isMusicActive

    private fun round() {
        if (!on) return
        main.removeCallbacks(next); main.removeCallbacks(watch)
        if (mediaBusy) { closeMic(); if (hearing) { recognizer?.cancel(); pause.clear(); hearing = false }; main.postDelayed(next, 3000); return }
        if (!onDevice && !SpeechRecognizer.isRecognitionAvailable(context)) { fail("Máy chưa có dịch vụ nhận giọng nói nên mình chưa nghe được"); return }
        if (!feeds) { hear(null); return }
        if (mic == null) mic = Mic(main, ::sound, ::stuck, ::micGone)
        // Xem lại sau vài giây phòng khi có cuộc gọi hay nhạc.
        main.postDelayed(watch, 3000)
    }

    private fun sound() {
        val m = mic ?: return
        if (!on || !feeds || hearing || mediaBusy) return
        if (SystemClock.uptimeMillis() < notBefore) { m.endFeed(); return }
        hear(m)
    }

    private fun hear(from: Mic?) {
        val r = recognizer ?: make().also { recognizer = it; it.setRecognitionListener(listener) }
        val ask = speechIntent()
        if (from != null && Build.VERSION.SDK_INT >= 33) ask
            .putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE, from.feed())
            .putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE_CHANNEL_COUNT, 1)
            .putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE_ENCODING, AudioFormat.ENCODING_PCM_16BIT)
            .putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE_SAMPLING_RATE, SoundGate.RATE)
        hearing = true
        main.removeCallbacks(giveUp); if (from != null) main.postDelayed(giveUp, 25_000)
        r.startListening(ask)
    }

    /** Dịch vụ giọng nói của máy này không dùng được âm thanh đưa sẵn. */
    private fun unfit() {
        if (!on || !feeds) return
        Log.i("WakeEar", "Dịch vụ giọng nói không nhận âm thanh đưa sẵn, chuyển sang nghe từng lượt")
        feeds = false
        main.removeCallbacks(watch)
        closeMic(); drop(); again(300)
    }

    /** Dịch vụ không đọc âm thanh được đưa. Trước đó từng nghe được thì chỉ là nghẽn nhất thời. */
    private fun stuck() { if (proven) { drop(); again(1000) } else unfit() }

    /** Ứng dụng khác có thể đang giữ micro, nên thử mở lại vài lần rồi mới đổi cách. */
    private fun micGone() { closeMic(); if (++micFails < 3) { drop(); again(5000) } else unfit() }

    private fun closeMic() { mic?.close(); mic = null }
    private fun drop() { recognizer?.destroy(); recognizer = null; hearing = false }
    private fun make() = if (onDevice && Build.VERSION.SDK_INT >= 33) SpeechRecognizer.createOnDeviceSpeechRecognizer(context) else SpeechRecognizer.createSpeechRecognizer(context)
    private fun fail(why: String) { set(false); onBroken(why) }

    /** Xong một lượt. Cách mới thì về canh tiếng, sớm nhất sau [ms]; cách cũ thì hẹn lượt sau. */
    private fun again(ms: Long) {
        main.removeCallbacks(next); main.removeCallbacks(giveUp)
        hearing = false
        if (!on) return
        if (feeds) { notBefore = SystemClock.uptimeMillis() + ms; mic?.endFeed(); if (mic == null) main.postDelayed(next, ms) }
        else main.postDelayed(next, if (silent >= 6) maxOf(ms, 2000L) else ms)
    }

    /** Có tiếng rõ mà nhiều lần liền không ra chữ nào thì có lẽ dịch vụ không thật sự nghe được âm thanh đưa sẵn. */
    private fun blank(): Boolean {
        if (!feeds || proven || (mic?.voiced ?: 0) < 6 || ++blanks < 6) return false
        unfit(); return true
    }

    private fun words() { failures = 0; blanks = 0; silent = 0; if (feeds) proven = true }

    private val listener = object : RecognitionListener {
        override fun onResults(results: Bundle) {
            if (!on || !hearing) return
            pause.clear()
            val said = results.phrases()
            if (said.isEmpty()) { silent++; if (blank()) return } else { words(); onHeard(said) }
            again(250)
        }

        override fun onError(error: Int) {
            if (!on || !hearing) return
            pause.clear()
            when (error) {
                SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> { failures = 0; silent++; if (!blank()) again(400) }
                // Có lúc hệ thống chỉ từ chối thoáng qua, nên thử vài lượt rồi mới bỏ.
                SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> if (++failures >= 4) fail("Mình chưa được phép dùng micro") else again(1500)
                SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED, SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE ->
                    if (onDevice) { onDevice = false; drop(); again(300) }
                    else fail("Dịch vụ giọng nói của máy chưa có tiếng Việt")
                else -> {
                    Log.i("WakeEar", "Lượt nghe lỗi $error")
                    if (feeds && !proven && (error == SpeechRecognizer.ERROR_AUDIO || error == SpeechRecognizer.ERROR_CLIENT) && failures >= 1) { failures = 0; unfit(); return }
                    // Lỗi mạng hay dịch vụ bận: thử lại thưa dần cho đỡ tốn pin.
                    drop()
                    again((1000L shl failures.coerceAtMost(6)).coerceAtMost(60_000L)); failures++
                }
            }
        }

        override fun onPartialResults(partial: Bundle) {
            if (!on || !hearing) return
            val said = partial.phrases()
            if (said.isNotEmpty()) { words(); pause.heard(said, patience(said.first())) }
        }
        override fun onReadyForSpeech(params: Bundle?) = Unit
        override fun onBeginningOfSpeech() = Unit
        override fun onRmsChanged(rmsdB: Float) = Unit
        override fun onBufferReceived(buffer: ByteArray?) = Unit
        override fun onEndOfSpeech() = Unit
        override fun onEvent(eventType: Int, params: Bundle?) = Unit
    }
}
