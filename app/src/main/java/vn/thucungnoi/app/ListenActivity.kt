package vn.thucungnoi.app

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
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
    private var recognizer: SpeechRecognizer? = null
    private val apps by lazy { installedApps() }

    private val askMic = registerForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        if (ok) listen() else status = "Chưa có quyền micro. Bạn có thể gõ tên ứng dụng."
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { AppTheme { if (!sending) Panel() } }
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) listen()
        else askMic.launch(Manifest.permission.RECORD_AUDIO)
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
                    if (listening) LinearProgressIndicator({ level }, Modifier.fillMaxWidth())
                    OutlinedTextField(
                        typed, { typed = it }, Modifier.fillMaxWidth(), label = { Text("Hoặc gõ tên ứng dụng") }, singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go), keyboardActions = KeyboardActions(onGo = { obey(listOf(typed)) }),
                    )
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
                        TextButton(::finish) { Text("Đóng") }
                        if (typed.isNotBlank()) Button({ obey(listOf(typed)) }) { Text("Mở") }
                        else if (!listening) Button(::listen) { Text("Nói lại") }
                    }
                }
            }
        }
    }

    @androidx.compose.runtime.Composable
    private fun remember0() = androidx.compose.runtime.remember { MutableInteractionSource() }

    private fun listen() {
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) { askMic.launch(Manifest.permission.RECORD_AUDIO); return }
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            status = "Máy chưa có dịch vụ nhận giọng nói. Bạn có thể gõ tên ứng dụng."
            return
        }
        val r = recognizer ?: SpeechRecognizer.createSpeechRecognizer(this).also { recognizer = it; it.setRecognitionListener(ears) }
        status = "Đang nghe, bạn đọc tên ứng dụng nhé"
        listening = true
        r.startListening(
            Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "vi-VN")
                .putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 5)
                .putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true),
        )
    }

    private val ears = object : RecognitionListener {
        override fun onResults(results: Bundle) {
            listening = false
            obey(results.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION).orEmpty())
        }
        override fun onPartialResults(partial: Bundle) {
            partial.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()?.takeIf { it.isNotBlank() }?.let { status = "“$it”" }
        }
        override fun onError(error: Int) {
            listening = false
            status = when (error) {
                SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "Chưa nghe rõ. Bạn nói lại hoặc gõ tên ứng dụng."
                SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT, SpeechRecognizer.ERROR_SERVER ->
                    "Dịch vụ giọng nói cần mạng mà chưa kết nối được. Bạn có thể gõ tên ứng dụng."
                SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED, SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE ->
                    "Dịch vụ giọng nói của máy chưa có tiếng Việt. Tải thêm tiếng Việt hoặc gõ tên ứng dụng."
                SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Dịch vụ giọng nói chưa được dùng micro. Bạn có thể gõ tên ứng dụng."
                else -> "Không nghe được (mã $error). Bạn thử lại hoặc gõ tên ứng dụng."
            }
        }
        override fun onRmsChanged(rmsdB: Float) { level = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f) }
        override fun onReadyForSpeech(params: Bundle?) = Unit
        override fun onBeginningOfSpeech() = Unit
        override fun onBufferReceived(buffer: ByteArray?) = Unit
        override fun onEndOfSpeech() { level = 0f }
        override fun onEvent(eventType: Int, params: Bundle?) = Unit
    }

    private fun obey(spoken: List<String>) {
        when (val c = AppMatcher.understand(spoken, apps)) {
            null -> { status = "Không tìm thấy ứng dụng nào tên “${spoken.firstOrNull().orEmpty()}”"; listening = false }
            Command.GoHome -> { PetService.running?.callHome(); finish() }
            Command.ComeOut -> { PetService.running?.letOut(); finish() }
            is Command.Open -> send(c.app)
        }
    }

    private fun send(app: AppEntry) {
        recognizer?.cancel()
        listening = false
        val name = ComponentName(app.packageName, app.activity)
        val icon = try { packageManager.getActivityIcon(name) } catch (e: PackageManager.NameNotFoundException) { packageManager.defaultActivityIcon }
        sending = true
        // Con vật đang ẩn hoặc chưa bật thì mở thẳng ứng dụng.
        if (PetService.running?.fetch(icon) { launch(name) } != true) launch(name)
    }

    private fun launch(name: ComponentName) {
        if (isFinishing) return
        try {
            startActivity(
                Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setComponent(name)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED),
            )
            finish()
        } catch (e: ActivityNotFoundException) {
            sending = false; status = "Ứng dụng này không mở được."
        } catch (e: SecurityException) {
            sending = false; status = "Ứng dụng này không cho mở từ bên ngoài."
        }
    }

    private fun installedApps(): List<AppEntry> =
        packageManager.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
            .filter { it.activityInfo.packageName != packageName }
            .map { AppEntry(it.loadLabel(packageManager).toString(), it.activityInfo.packageName, it.activityInfo.name) }

    override fun onStop() {
        super.onStop()
        // Rời màn hình là tắt micro ngay. Hộp xin quyền không gọi tới đây.
        if (!isChangingConfigurations) finish()
    }

    override fun onDestroy() {
        recognizer?.destroy()
        super.onDestroy()
    }

    companion object {
        fun intent(context: Context): Intent =
            Intent(context, ListenActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION)
    }
}
