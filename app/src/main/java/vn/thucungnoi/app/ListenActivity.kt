package vn.thucungnoi.app

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.SpeechRecognizer
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

/**
 * Màn trong suốt nghe tên ứng dụng rồi sai con vật đi mở.
 * Micro chỉ bật trong lúc màn này đang hiện.
 */
class ListenActivity : ComponentActivity() {
    private var status by mutableStateOf("")
    private var typed by mutableStateOf("")
    private var level by mutableFloatStateOf(0f)
    private var listening by mutableStateOf(false)
    private var sending by mutableStateOf(false)
    /** Chỉ hiện ô gõ và nút bấm khi không nghe được bằng micro. */
    private var typing by mutableStateOf(false)
    private var tries = 0
    private var reconnects = 0
    private var recognizer: SpeechRecognizer? = null
    private val apps by lazy { Apps.installed(this) }
    private val later = Handler(Looper.getMainLooper())
    private val pause = Pause(later) { said -> recognizer?.cancel(); quiet(); obey(said) }
    /** Không nói gì thì đóng, không để micro mở lâu. */
    private val silence = Runnable { finish() }
    private val micAllowed get() = checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

    private val askMic = registerForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        if (ok) listen() else type("Chưa có quyền micro. Bạn có thể gõ tên ứng dụng.")
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { AppTheme { if (!sending) if (typing) Panel() else if (status.isNotEmpty()) Bubble() } }
        PetService.running?.listen(true)
        if (micAllowed) listen() else askMic.launch(Manifest.permission.RECORD_AUDIO)
    }

    private fun type(why: String) { quiet(); status = why; typing = true }
    private fun quiet() { listening = false; level = 0f; pause.clear(); later.removeCallbacks(silence) }

    /** Bong bóng nhỏ, không có nút: chỉ cần nói, chạm ra ngoài là đóng. */
    @androidx.compose.runtime.Composable
    private fun Bubble() {
        Box(
            Modifier.fillMaxSize().clickable(remember0(), null, onClickLabel = "Đóng") { finish() }.safeDrawingPadding().padding(24.dp, 72.dp),
            contentAlignment = Alignment.TopCenter,
        ) {
            Surface(shape = RoundedCornerShape(28.dp), color = MaterialTheme.colorScheme.background, shadowElevation = 8.dp) {
                Column(Modifier.widthIn(max = 360.dp).padding(horizontal = 24.dp, vertical = 16.dp), Arrangement.spacedBy(10.dp), Alignment.CenterHorizontally) {
                    Text(status, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
                    if (listening) LinearProgressIndicator({ level }, Modifier.width(160.dp))
                }
            }
        }
    }

    @androidx.compose.runtime.Composable
    private fun Panel() {
        Box(
            Modifier.fillMaxSize().clickable(remember0(), null, onClickLabel = "Đóng") { finish() }.safeDrawingPadding().padding(16.dp, 72.dp),
            contentAlignment = Alignment.TopCenter,
        ) {
            Surface(
                Modifier.widthIn(max = 480.dp).fillMaxWidth().clickable(remember0(), null) { },
                shape = RoundedCornerShape(28.dp), color = MaterialTheme.colorScheme.background, shadowElevation = 8.dp,
            ) {
                Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(status, style = MaterialTheme.typography.titleMedium)
                    OutlinedTextField(
                        typed, { typed = it }, Modifier.fillMaxWidth(), label = { Text("Gõ tên ứng dụng, hoặc “bắn pháo hoa”") }, singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go), keyboardActions = KeyboardActions(onGo = { obey(listOf(typed)) }),
                    )
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
                        TextButton(::finish) { Text("Đóng") }
                        Button({ obey(listOf(typed)) }, enabled = typed.isNotBlank()) { Text("Làm") }
                    }
                }
            }
        }
    }

    @androidx.compose.runtime.Composable
    private fun remember0() = androidx.compose.runtime.remember { MutableInteractionSource() }

    private fun listen(prompt: String = "Đang nghe, bạn đọc tên ứng dụng hoặc bảo mình diễn nhé") {
        if (isFinishing) return
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            type("Máy chưa có dịch vụ nhận giọng nói. Bạn có thể gõ tên ứng dụng.")
            return
        }
        val r = recognizer ?: SpeechRecognizer.createSpeechRecognizer(this).also { recognizer = it; it.setRecognitionListener(ears) }
        status = prompt
        listening = true
        r.startListening(speechIntent())
        later.removeCallbacks(silence); later.postDelayed(silence, 2 * SILENCE_MS)
    }

    private val ears = object : RecognitionListener {
        override fun onResults(results: Bundle) {
            if (sending) return
            quiet()
            obey(results.phrases())
        }
        override fun onPartialResults(partial: Bundle) {
            val said = partial.phrases()
            if (said.isEmpty() || !listening) return
            later.removeCallbacks(silence)
            status = "“${said.first()}”"
            val call = called(said)
            pause.heard(said, if (call == null) AppMatcher.pause(said.first(), apps) else if (call.rest.isBlank()) 1200L else AppMatcher.pause(call.rest, apps))
        }
        override fun onError(error: Int) {
            if (sending) return
            quiet()
            when (error) {
                SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> finish()
                SpeechRecognizer.ERROR_NO_MATCH -> again("Chưa nghe rõ, bạn đọc lại nhé")
                // Tai nghe từ khóa vừa nhường micro thì dịch vụ có thể ngắt một nhịp; tự nối lại, đừng bày bảng gõ.
                SpeechRecognizer.ERROR_RECOGNIZER_BUSY, SpeechRecognizer.ERROR_CLIENT, SpeechRecognizer.ERROR_AUDIO,
                SpeechRecognizer.ERROR_SERVER_DISCONNECTED, SpeechRecognizer.ERROR_TOO_MANY_REQUESTS -> reconnect()
                SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT, SpeechRecognizer.ERROR_SERVER ->
                    type("Dịch vụ giọng nói cần mạng mà chưa kết nối được. Bạn có thể gõ tên ứng dụng.")
                SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED, SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE ->
                    type("Dịch vụ giọng nói của máy chưa có tiếng Việt. Tải thêm tiếng Việt hoặc gõ tên ứng dụng.")
                SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> type("Dịch vụ giọng nói chưa được dùng micro. Bạn có thể gõ tên ứng dụng.")
                else -> type("Không nghe được (mã $error). Bạn có thể gõ tên ứng dụng.")
            }
        }
        override fun onRmsChanged(rmsdB: Float) { level = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f) }
        override fun onReadyForSpeech(params: Bundle?) {
            // Máy mở micro có khi chậm, nên đếm im lặng từ lúc nghe được thật.
            if (listening) { later.removeCallbacks(silence); later.postDelayed(silence, SILENCE_MS) }
        }
        override fun onBeginningOfSpeech() = Unit
        override fun onBufferReceived(buffer: ByteArray?) = Unit
        override fun onEndOfSpeech() { level = 0f }
        override fun onEvent(eventType: Int, params: Bundle?) = Unit
    }

    private fun reconnect() {
        if (typing) return
        if (++reconnects > 4) { status = "Micro đang bận. Bấm đúp vào con vật để gọi lại nhé."; later.postDelayed(::finish, 2500); return }
        recognizer?.destroy(); recognizer = null
        status = "Đang bật micro…"
        later.postDelayed({ listen() }, 400L * reconnects)
    }

    /** Tự nghe lại vài lần để người dùng không phải bấm gì. */
    private fun again(why: String) {
        if (typing) { status = why; return }
        if (++tries < MAX_TRIES) { status = why; later.postDelayed({ listen(why) }, 700) }
        else { status = "Chưa nghe rõ lời bạn. Bấm đúp vào con vật để gọi lại."; later.postDelayed(::finish, 2500) }
    }

    /** Người dùng có thể vẫn nói cả tên con vật: "cua ơi bắn pháo hoa". */
    private fun called(spoken: List<String>): Call? = PetSettings(this).load().let { WakeWord.find(spoken, it.members, it.keyword) }

    private fun obey(heard: List<String>) {
        val call = called(heard)
        if (call != null && call.rest.isBlank()) { again("Dạ, mình nghe đây!"); return }
        val spoken = call?.let { listOf(it.rest) } ?: heard
        when (val c = AppMatcher.understand(spoken, apps)) {
            null -> again("Không thấy ứng dụng “${spoken.firstOrNull().orEmpty()}”, bạn đọc lại nhé")
            is Command.Unsure -> again("${c.apps.take(3).joinToString(" hay ") { it.label }}? Bạn đọc đủ tên nhé")
            is Command.Ask -> if (PetService.running?.answer(c.topic) == true) finish() else again("Bật Cho ra màn hình trước để con vật trả lời nhé")
            is Command.Do -> if (PetService.running?.perform(call?.species, if (call?.all == true) Command.Do(c.trick, c.times, all = true) else c) == true) finish() else again("Bật Cho ra màn hình trước để con vật diễn nhé")
            Command.GoHome -> { PetService.running?.callHome(call?.species); finish() }
            Command.ComeOut -> { PetService.running?.letOut(call?.species); finish() }
            is Command.Open -> send(c.app)
        }
    }

    private fun send(app: AppEntry) {
        recognizer?.cancel()
        quiet()
        sending = true
        // Con vật đang ẩn hoặc chưa bật thì mở thẳng ứng dụng.
        if (PetService.running?.fetch(Apps.icon(this, app)) { launch(app) } != true) launch(app)
    }

    private fun launch(app: AppEntry) {
        if (isFinishing) return
        val problem = Apps.open(this, app)
        if (problem == null) finish() else { sending = false; type(problem) }
    }

    override fun onStop() {
        super.onStop()
        // Rời màn hình là tắt micro ngay. Hộp xin quyền không gọi tới đây.
        if (!isChangingConfigurations) finish()
    }

    override fun onDestroy() {
        later.removeCallbacksAndMessages(null)
        recognizer?.destroy()
        PetService.running?.listen(false)
        super.onDestroy()
    }

    companion object {
        private const val MAX_TRIES = 2
        private const val SILENCE_MS = 6000L

        fun intent(context: Context): Intent =
            Intent(context, ListenActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION)
    }
}
