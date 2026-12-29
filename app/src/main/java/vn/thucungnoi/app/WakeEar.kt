package vn.thucungnoi.app

import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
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
 * Nghe liên tục để đợi từ khóa, bằng cách mở từng lượt nhận giọng nói nối nhau.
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
    private val next = Runnable { round() }
    private val pause = Pause(main) { said -> recognizer?.cancel(); failures = 0; onHeard(said); again(250) }

    fun set(wanted: Boolean) {
        if (wanted == on) return
        on = wanted
        main.removeCallbacks(next); pause.clear()
        if (on) { failures = 0; main.post(next) } else { recognizer?.destroy(); recognizer = null }
    }

    private fun round() {
        if (!on) return
        if (audio.mode != AudioManager.MODE_NORMAL || audio.isMusicActive) { main.postDelayed(next, 3000); return }
        if (!onDevice && !SpeechRecognizer.isRecognitionAvailable(context)) { fail("Máy chưa có dịch vụ nhận giọng nói nên mình chưa nghe được"); return }
        val r = recognizer ?: make().also { recognizer = it; it.setRecognitionListener(listener) }
        r.startListening(speechIntent())
    }

    private fun make() = if (onDevice && Build.VERSION.SDK_INT >= 33) SpeechRecognizer.createOnDeviceSpeechRecognizer(context) else SpeechRecognizer.createSpeechRecognizer(context)
    private fun again(ms: Long) { main.removeCallbacks(next); if (on) main.postDelayed(next, ms) }
    private fun fail(why: String) { set(false); onBroken(why) }

    private val listener = object : RecognitionListener {
        override fun onResults(results: Bundle) {
            if (!on) return
            failures = 0; pause.clear()
            results.phrases().takeIf { it.isNotEmpty() }?.let(onHeard)
            again(250)
        }

        override fun onError(error: Int) {
            if (!on) return
            pause.clear()
            when (error) {
                SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> { failures = 0; again(400) }
                // Có lúc hệ thống chỉ từ chối thoáng qua, nên thử vài lượt rồi mới bỏ.
                SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> if (++failures >= 4) fail("Mình chưa được phép dùng micro") else again(1500)
                SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED, SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE ->
                    if (onDevice) { onDevice = false; recognizer?.destroy(); recognizer = null; again(300) }
                    else fail("Dịch vụ giọng nói của máy chưa có tiếng Việt")
                else -> {
                    // Lỗi mạng hay dịch vụ bận: thử lại thưa dần cho đỡ tốn pin.
                    Log.i("WakeEar", "Lượt nghe lỗi $error")
                    recognizer?.destroy(); recognizer = null
                    again((1000L shl failures.coerceAtMost(6)).coerceAtMost(60_000L)); failures++
                }
            }
        }

        override fun onPartialResults(partial: Bundle) {
            if (!on) return
            val said = partial.phrases()
            if (said.isNotEmpty()) pause.heard(said, patience(said.first()))
        }
        override fun onReadyForSpeech(params: Bundle?) = Unit
        override fun onBeginningOfSpeech() = Unit
        override fun onRmsChanged(rmsdB: Float) = Unit
        override fun onBufferReceived(buffer: ByteArray?) = Unit
        override fun onEndOfSpeech() = Unit
        override fun onEvent(eventType: Int, params: Bundle?) = Unit
    }
}
