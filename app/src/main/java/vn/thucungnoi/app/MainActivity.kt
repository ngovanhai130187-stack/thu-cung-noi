package vn.thucungnoi.app

import android.Manifest
import android.annotation.SuppressLint
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.net.toUri
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDate
import kotlin.math.roundToInt

class MainActivity : ComponentActivity() {
    private lateinit var settings: PetSettings
    private var config by mutableStateOf(PetConfig())
    private var canDraw by mutableStateOf(false)
    private var wakeAfterMic = false
    private var micAllowed by mutableStateOf(false)
    private val updater by lazy { Updater.of(this) }
    /** Người dùng đã bấm bật và đang đi cấp quyền; quay lại là bật luôn. */
    private var pendingStart = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        settings = PetSettings(this)
        pendingStart = savedInstanceState?.getBoolean("pendingStart") ?: false
        setContent {
            val askNotify = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
            AppTheme {
                SettingsScreen(
                    config = config,
                    canDraw = canDraw,
                    onChange = ::change,
                    onToggle = { on ->
                        if (on && Build.VERSION.SDK_INT >= 33) askNotify.launch(Manifest.permission.POST_NOTIFICATIONS)
                        turn(on)
                    },
                    onAskOverlay = ::askOverlay,
                    onListen = { askMic.launch(Manifest.permission.RECORD_AUDIO) },
                    onWake = ::wake,
                    onReleases = { startActivity(Intent(Intent.ACTION_VIEW, RELEASES.toUri())) },
                    updater = updater,
                    micAllowed = micAllowed,
                    onAppInfo = { startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, packageUri())) },
                )
            }
        }
    }

    private val askMic = registerForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        micAllowed = ok
        if (ok && wakeAfterMic) wake(true)
        wakeAfterMic = false
        // Đã từ chối hẳn thì hệ thống không hỏi nữa, phải mở trang quyền.
        if (!ok && !shouldShowRequestPermissionRationale(Manifest.permission.RECORD_AUDIO)) startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, packageUri()))
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean("pendingStart", pendingStart)
    }

    override fun onResume() {
        super.onResume()
        // Có thể vừa bị tắt từ thông báo, nên luôn đọc lại.
        config = settings.load()
        canDraw = Settings.canDrawOverlays(this)
        micAllowed = checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        updater.check(quiet = true)
        if (canDraw && pendingStart) turn(true) else if (canDraw && config.enabled) PetService.start(this)
    }

    private fun change(next: PetConfig) { config = settings.update { next } }

    private fun wake(on: Boolean) {
        if (on && !micAllowed) { wakeAfterMic = true; askMic.launch(Manifest.permission.RECORD_AUDIO); return }
        change(config.copy(wake = on))
        // Gọi lại lúc ứng dụng đang mở để dịch vụ được cấp micro.
        if (config.enabled && canDraw) PetService.start(this)
    }

    private fun turn(on: Boolean) {
        if (on && !canDraw) { pendingStart = true; askOverlay(); return }
        pendingStart = false
        change(config.copy(enabled = on))
        if (on) PetService.start(this)
    }

    private fun askOverlay() = startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, packageUri()))
    private fun packageUri(): Uri = "package:$packageName".toUri()
}

private const val RELEASES = "https://github.com/ngovanhai130187-stack/thu-cung-noi/releases/latest"

private val Light = lightColorScheme(
    primary = Color(0xFF2F6B5E), onPrimary = Color.White,
    primaryContainer = Color(0xFFCBE6DC), onPrimaryContainer = Color(0xFF12362E),
    secondaryContainer = Color(0xFFCBE6DC), onSecondaryContainer = Color(0xFF12362E),
    background = Color(0xFFF5F8F6), onBackground = Color(0xFF1B2421),
    surface = Color(0xFFF5F8F6), onSurface = Color(0xFF1B2421),
    surfaceVariant = Color(0xFFE1EAE6), surfaceContainerHighest = Color(0xFFE1EAE6), onSurfaceVariant = Color(0xFF4A5853),
    outline = Color(0xFF84938D), outlineVariant = Color(0xFFCAD6D1),
)
private val Dark = darkColorScheme(
    primary = Color(0xFF8FD0BE), onPrimary = Color(0xFF0B332A),
    primaryContainer = Color(0xFF234F45), onPrimaryContainer = Color(0xFFD2F0E6),
    secondaryContainer = Color(0xFF234F45), onSecondaryContainer = Color(0xFFD2F0E6),
    background = Color(0xFF121816), onBackground = Color(0xFFE3EAE7),
    surface = Color(0xFF121816), onSurface = Color(0xFFE3EAE7),
    surfaceVariant = Color(0xFF26302D), surfaceContainerHighest = Color(0xFF26302D), onSurfaceVariant = Color(0xFFB3C1BB),
    outline = Color(0xFF7E8D87), outlineVariant = Color(0xFF3A4743),
)

@Composable
fun AppTheme(content: @Composable () -> Unit) =
    MaterialTheme(colorScheme = if (isSystemInDarkTheme()) Dark else Light, content = content)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SettingsScreen(
    config: PetConfig,
    canDraw: Boolean,
    onChange: (PetConfig) -> Unit,
    onToggle: (Boolean) -> Unit,
    onAskOverlay: () -> Unit,
    onAppInfo: () -> Unit,
    onListen: () -> Unit,
    onWake: (Boolean) -> Unit,
    onReleases: () -> Unit,
    updater: Updater,
    micAllowed: Boolean,
) {
    val night = isSystemInDarkTheme()
    val today = LocalDate.now()
    val season = remember(today, config.festive) { if (config.festive) Holidays.season(today)?.holiday else null }
    /** Ngày lễ người dùng bấm xem thử. */
    var preview by remember { mutableStateOf<Holiday?>(null) }
    /** Cảnh đi kèm trò đang diễn thử trong khung. */
    var trial by remember { mutableStateOf<Show?>(null) }
    val stage = remember { arrayOfNulls<StageView>(1) }
    val scroll = rememberScrollState()
    val scope = rememberCoroutineScope()
    val saver = LocalContext.current.getSystemService(PowerManager::class.java).isPowerSaveMode
    Surface(color = Color.Transparent, contentColor = MaterialTheme.colorScheme.onBackground, modifier = Modifier.fillMaxSize().background(sky(night))) {
        val show = (preview ?: season)?.show
        AndroidView({ SceneView(it, if (saver) 1000L else 100L, 0.6f) }, Modifier.fillMaxSize(), update = { v ->
            v.scene = { w, h, t -> listOf(Placed(Scenery.sky(1f, tall(w, h), 0.62f, t, night, show), w / 2, h, w), Placed(Scenery.backdrop(tall(w, h), t, night, show), w / 2, h, w)) }
        })
        Box(Modifier.verticalScroll(scroll).safeDrawingPadding(), contentAlignment = Alignment.TopCenter) {
            Column(
                Modifier.widthIn(max = 560.dp).fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Text("Thú Cưng Nổi", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
                UpdateBanner(updater)
                Stage(config, preview ?: season, night) { stage[0] = it }
                Card {
                    SwitchRow("Cho ra màn hình", "Cả đàn chạy trên mọi ứng dụng", config.enabled && canDraw, onToggle)
                    if (!canDraw) PermissionNote(onAskOverlay, onAppInfo)
                }

                Section("Bảo con vật diễn") {
                    var allTricks by remember { mutableStateOf(false) }
                    val star = config.members.first().species
                    val name = star.label.lowercase()
                    Note("Con nào cũng nghe được: nói “${star.label} ơi, bắn pháo hoa” khi đã bật nghe từ khóa, hoặc bấm đúp vào nó rồi nói “bắn pháo hoa”. Nói “cả đàn ơi…” thì tất cả cùng diễn. Thêm số lần cũng được, như “$name ơi chạy hai vòng”.")
                    Note("Các câu nó hiểu, chạm để xem thử:")
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        (if (allTricks) Trick.entries else Trick.entries.take(8)).forEach { t ->
                            AssistChip({
                                val c = Trick.find(t.sayFor(star)) ?: Command.Do(t)
                                // Con vật đang ở ngoài thì diễn luôn ngoài màn hình, không thì diễn trong khung ở đầu trang.
                                if (PetService.running?.perform(star, c) != true) { stage[0]?.perform(star, c); trial = t.show; scope.launch { scroll.animateScrollTo(0) } }
                            }, { Text(t.sayFor(star).replaceFirstChar { it.uppercase() }) })
                        }
                    }
                    if (!allTricks) TextButton({ allTricks = true }) { Text("Xem đủ ${Trick.entries.size} câu") }
                    Note("Biến hình và đổi cỡ kéo dài 30 giây, cảnh pháo hoa hay tiền vàng khoảng 11 giây; chạm màn hình là cảnh tan.")
                }

                Section("Đàn của bạn") {
                    CountRow(config.flock.size) { onChange(config.withCount(it)) }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Species.entries.forEach { s ->
                            val inFlock = s in config.flock
                            FilterChip(
                                inFlock,
                                // Luôn giữ lại ít nhất một con.
                                { if (!inFlock) onChange(config.copy(flock = config.flock + s)) else if (config.flock.size > 1) onChange(config.copy(flock = config.flock - s)) },
                                { Text(s.label) },
                            )
                        }
                    }
                    config.members.forEach { m -> key(m.species) { MemberRow(m) { onChange(config.with(it)) } } }
                    SwitchRow("Hiện tên", "Hiện trên đầu lúc nó ngồi yên", config.showName) { onChange(config.copy(showName = it)) }
                    var size by remember { mutableFloatStateOf(config.size) }
                    Column {
                        Text("Cỡ: ${size.roundToInt()}")
                        Slider(
                            value = size,
                            onValueChange = { size = it },
                            onValueChangeFinished = { onChange(config.copy(size = size)) },
                            valueRange = PetSettings.MIN_SIZE..PetSettings.MAX_SIZE,
                            modifier = Modifier.semantics { contentDescription = "Cỡ con vật" },
                        )
                    }
                }

                Section("Gọi mở ứng dụng") {
                    Note("Bấm đúp vào một con vật, hoặc bấm Gọi ứng dụng trên thông báo, rồi đọc tên ứng dụng. Nghe ra tên ứng dụng hay trang cài đặt (Wi-Fi, Bluetooth, âm thanh…) là nó chạy đi mở liền; bạn ngừng nói khoảng 2 giây thì nó cũng thôi nghe. Nói “về chuồng” hay “ra chơi” để gọi cả đàn.")
                    Note("Giọng nói do dịch vụ nhận giọng nói của điện thoại xử lý, có thể gửi qua mạng tùy máy. Nếu không bật nghe từ khóa, micro chỉ mở lúc bạn gọi.")
                    SwitchRow("Nghe từ khóa", "Gọi “${config.members.first().let { it.name.ifBlank { it.species.label } }} ơi, mở YouTube” mà không cần chạm", config.wake && micAllowed) { onWake(it) }
                    if (config.wake && micAllowed) {
                        var word by remember { mutableStateOf(config.keyword) }
                        OutlinedTextField(word, { word = it.take(24); onChange(config.copy(keyword = word)) }, Modifier.fillMaxWidth(), label = { Text("Từ khóa riêng (không bắt buộc)") }, singleLine = true)
                        Note("Gọi tên hoặc loài của con đang hiển thị kèm “ơi”, hay từ khóa riêng. Có thể nói liền một câu, hoặc gọi trước, đợi nó dừng lại rồi nói. Cũng hỏi được: “Mèo ơi, pin còn bao nhiêu?”")
                        Note("Khi bật, micro canh tiếng nói suốt lúc màn hình sáng nên tốn thêm ít pin. Có người nói thì mới gọi dịch vụ giọng nói của máy; không lưu lại âm thanh. Tự tạm dừng khi có cuộc gọi, nhạc hoặc phim.")
                    }
                    // Đã cho phép micro thì không cần nút nào nữa, gọi thẳng con vật.
                    if (!micAllowed) OutlinedButton(onListen) { Text("Cho phép micro") }
                }

                Section("Trò chuyện") {
                    SwitchRow("Đôi lúc nói chuyện", "Báo phần trăm pin, ngày giờ và thời tiết", config.talk) { onChange(config.copy(talk = it)) }
                    if (config.talk) {
                        SwitchRow("Đọc thành tiếng", "Máy để im lặng hoặc đang phát nhạc thì chỉ hiện chữ", config.voice) { onChange(config.copy(voice = it)) }
                        var place by remember { mutableStateOf(config.place) }
                        OutlinedTextField(
                            place, { place = it.take(40) }, Modifier.fillMaxWidth().onFocusChanged { if (!it.isFocused && place.trim() != config.place) onChange(config.copy(place = place.trim())) },
                            label = { Text("Nơi xem thời tiết") }, placeholder = { Text("Ví dụ: Hà Nội") }, singleLine = true,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done), keyboardActions = KeyboardActions { onChange(config.copy(place = place.trim())); defaultKeyboardAction(ImeAction.Done) },
                        )
                        Note("Tên nơi này được gửi tới Open-Meteo.com để lấy dữ liệu thời tiết. Để trống thì không gửi gì và con vật không nói về thời tiết.")
                    }
                }

                Section("Chuồng") {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        House.entries.forEach { h -> FilterChip(config.house == h, { onChange(config.copy(house = h)) }, { Text(h.label) }) }
                    }
                    Note("Chạm vào chuồng để gọi cả đàn về, chạm lần nữa để thả ra. Kéo để dời chuồng. Lâu không ai chơi thì chúng tự về ngủ.")
                }

                Section("Đồ chơi") {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Toy.entries.forEach { t ->
                            FilterChip(config.toy == t, { onChange(config.copy(toy = t)) }, { Text(t.label) })
                        }
                    }
                    Text(
                        when (config.toy) {
                            Toy.NONE -> "Cả đàn tự rủ nhau chạy vòng quanh màn hình rồi nghỉ."
                            Toy.LASER -> "Kéo chấm đỏ đi đâu, cả đàn chạy theo tới đó."
                            Toy.BALL, Toy.YARN ->
                                if (Species.DOG in config.flock) "Vuốt mạnh để ném. Cả đàn đuổi theo, chó sẽ tha về chỗ bạn thả tay."
                                else "Vuốt mạnh để ném. Cả đàn đuổi theo và hất đi vài lần rồi nghỉ."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                Section("Khi máy rảnh") {
                    SwitchRow("Tự thả đồ dụ", "Cá, xương, cà rốt, bánh quy, sâu hay bướm hiện ra khi không ai chạm màn hình", config.lure) { onChange(config.copy(lure = it)) }
                    Note("Sau 5 giây không chạm, đồ dụ hiện ra và mỗi con có thời tiết riêng quanh mình. Chạm lại là biến mất ngay. Đang bật đồ chơi thì không thả đồ dụ.")
                }

                Section("Ngày lễ") {
                    SwitchRow("Hiệu ứng ngày lễ", "Tới gần ngày lễ thì cả đàn đội mũ và màn hình có cảnh riêng", config.festive) { onChange(config.copy(festive = it)) }
                    Holidays.next(today, 3).forEach { Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) { Text(it.holiday.label); Note(it.whenText) } }
                    Note("Cảnh lễ hiện vài giây khi mở khóa và từng đợt ngắn lúc máy rảnh, chạm là tan. Ngày âm lịch được tính ngay trên máy. Xem thử:")
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Holiday.entries.forEach { h -> FilterChip(preview == h, { preview = if (preview == h) null else h }, { Text(h.label.replaceFirstChar { c -> c.uppercase() }) }) }
                    }
                }

                Section("Tính nết") {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Energy.entries.forEach { e ->
                            FilterChip(config.energy == e, { onChange(config.copy(energy = e)) }, { Text(e.label) })
                        }
                    }
                    SwitchRow("Tiếng kêu", "Theo âm lượng nhạc của máy", config.sound) { onChange(config.copy(sound = it)) }
                    SwitchRow("Ẩn khi xoay ngang", "Để không che phim và trò chơi", config.hideLandscape) { onChange(config.copy(hideLandscape = it)) }
                    SwitchRow("Ra cùng lúc mở máy", "Tự xuất hiện sau khi khởi động lại", config.startOnBoot) { onChange(config.copy(startOnBoot = it)) }
                }

                Section("Cách chơi") {
                    Hint("Chạm", "nó giơ chân và kêu một tiếng")
                    Hint("Bấm đúp", "gọi nó đi mở ứng dụng hoặc diễn trò")
                    Hint("Xoa qua lại trên người", "nó lim dim mắt, thả tim")
                    Hint("Kéo ra xa", "nhấc nó sang chỗ khác")
                    Hint("Nhấc lên rồi lắc mạnh", "nó chóng mặt")
                    Hint("Đổi âm lượng", "nó nghe thấy và lên tiếng")
                }
                Section("Cập nhật") {
                    Note(
                        when (val u = updater.state) {
                            UpdateState.Checking -> "Đang xem bản mới…"
                            UpdateState.UpToDate -> "Bạn đang dùng bản ${updater.current}, mới nhất."
                            is UpdateState.Ready -> "Bạn đang dùng bản ${updater.current}. Đã có bản ${u.version}."
                            is UpdateState.Failed -> "Bạn đang dùng bản ${updater.current}. ${u.why}"
                            else -> "Bạn đang dùng bản ${updater.current}. Ứng dụng tự xem có bản mới không và tải ngay tại đây, không cần vào GitHub."
                        },
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton({ updater.check(quiet = false) }, enabled = updater.state != UpdateState.Checking) { Text("Kiểm tra bản mới") }
                        TextButton(onReleases) { Text("Mở trang tải") }
                    }
                }
                Section("Riêng tư và pin") {
                    Hint("Không thu thập dữ liệu", "Không tài khoản, không quảng cáo, không theo dõi. Mọi lựa chọn chỉ nằm trong máy này và mất khi gỡ ứng dụng.")
                    Hint("Chỉ dùng mạng cho hai việc", "Xem và tải bản mới từ GitHub; hỏi thời tiết ở nơi bạn gõ. Lời bạn nói do dịch vụ giọng nói của điện thoại xử lý, ứng dụng không ghi âm hay lưu lại.")
                    Hint("Không đọc màn hình", "Không dùng Trợ năng, không xin vị trí, danh bạ hay ảnh. Chỉ xem tên các app đã cài để mở theo lời bạn.")
                    Hint("Tắt màn hình là nghỉ hẳn", "Không vẽ, không nghe, không nói cho tới khi bạn mở khóa. Máy bật tiết kiệm pin thì vẽ thưa lại, bỏ thời tiết và cảnh lễ.")
                }
                // Chừa chỗ để thấy phong cảnh ở cuối trang.
                Spacer(Modifier.height(140.dp))
            }
        }
        preview?.let { h ->
            LaunchedEffect(h) { delay(9000); preview = null }
            Festival(h.show, h.label) { preview = null }
        }
        trial?.let { s ->
            LaunchedEffect(s) { delay(9000); trial = null }
            Festival(s, "con vật diễn") { trial = null }
        }
    }
}

private fun sky(night: Boolean) = Brush.verticalGradient(
    if (night) listOf(Color(0xFF141C3F), Color(0xFF33407A), Color(0xFF6A5F93)) else listOf(Color(0xFF7CC8F5), Color(0xFFD9F1FB), Color(0xFFFFF3D9)),
)

/** Xem thử cảnh lễ phủ cả màn hình, chạm để tắt. */
@SuppressLint("ClickableViewAccessibility")
@Composable
private fun Festival(show: Show, label: String, onEnd: () -> Unit) {
    AndroidView(
        { SceneView(it, 40L, 0.6f).apply { alpha = 0.9f; setOnTouchListener { _, _ -> onEnd(); true } } },
        Modifier.fillMaxSize().semantics { contentDescription = "Xem thử cảnh $label" },
        update = { v -> v.scene = { w, h, t -> listOf(Placed(Scenery.festival(show, (t * 1.3f).coerceAtMost(1f), t + 20f, tall(w, h), true), w / 2, h, w)) } },
    )
}

/** Chỉ hiện khi có bản mới hoặc đang cập nhật dở. */
@Composable
private fun UpdateBanner(updater: Updater) {
    val u = updater.state
    val version = when (u) {
        is UpdateState.Ready -> u.version
        is UpdateState.Downloading -> u.version
        is UpdateState.Installing -> u.version
        is UpdateState.Failed -> u.version
        else -> null
    } ?: return
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.primaryContainer).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text("Đã có bản $version", fontWeight = FontWeight.SemiBold)
        when (u) {
            is UpdateState.Downloading -> {
                Text("Đang tải ${(u.done * 100).roundToInt()}%", style = MaterialTheme.typography.bodyMedium)
                LinearProgressIndicator({ u.done }, Modifier.fillMaxWidth())
            }
            is UpdateState.Installing -> Text("Đang cài, ứng dụng sẽ tự đóng rồi bạn mở lại là xong. Nếu Android hỏi thì bấm Cập nhật.", style = MaterialTheme.typography.bodyMedium)
            else -> {
                Text((u as? UpdateState.Failed)?.why ?: "Cài đè lên bản cũ, mọi lựa chọn vẫn giữ nguyên.", style = MaterialTheme.typography.bodyMedium)
                Button({ updater.install(version) }) { Text("Cập nhật ngay") }
            }
        }
    }
}

@Composable
private fun PermissionNote(onAskOverlay: () -> Unit, onAppInfo: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text("Cần quyền hiển thị trên ứng dụng khác", fontWeight = FontWeight.SemiBold)
        Text(
            "Nếu công tắc của Thú Cưng Nổi bị mờ, mở Thông tin ứng dụng, bấm ⋮ ở góc trên rồi chọn Cho phép cài đặt bị hạn chế.",
            style = MaterialTheme.typography.bodyMedium,
        )
        @OptIn(ExperimentalLayoutApi::class)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onAskOverlay) { Text("Cấp quyền") }
            TextButton(onAppInfo) { Text("Thông tin ứng dụng") }
        }
    }
}

@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    Card {
        Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        content()
    }
}

/** Khung gần đục, để chữ dễ đọc trên nền phong cảnh. */
@Composable
private fun Card(content: @Composable () -> Unit) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(MaterialTheme.colorScheme.surface.copy(alpha = 0.94f)).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) { content() }
}

@Composable
private fun SwitchRow(title: String, note: String, on: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().toggleable(on, role = Role.Switch, onValueChange = onChange).padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(end = 16.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(note, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(on, null)
    }
}

@Composable
private fun Hint(what: String, result: String) {
    Column {
        Text(what, fontWeight = FontWeight.Medium)
        Text(result, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun Note(text: String) =
    Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)

@Composable
private fun CountRow(count: Int, onChange: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(Modifier.weight(1f)) {
            Text("Số con hiển thị", style = MaterialTheme.typography.bodyLarge)
            Note("Từ 1 đến ${Species.entries.size} con, mỗi loài một con")
        }
        OutlinedButton({ onChange(count - 1) }, Modifier.semantics { contentDescription = "Bớt một con" }, enabled = count > 1) { Text("−") }
        Text("$count", style = MaterialTheme.typography.titleLarge)
        OutlinedButton({ onChange(count + 1) }, Modifier.semantics { contentDescription = "Thêm một con" }, enabled = count < Species.entries.size) { Text("+") }
    }
}

/** Tên và màu lông của một con trong đàn. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MemberRow(member: Member, onChange: (Member) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        // Giữ chữ đang gõ tại chỗ để con trỏ nhập không nhảy.
        var name by remember { mutableStateOf(member.name) }
        OutlinedTextField(
            value = name,
            onValueChange = { name = it.take(16); onChange(member.copy(name = name)) },
            label = { Text("Tên ${member.species.label.lowercase()}") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            member.species.coats.forEachIndexed { i, coat ->
                val picked = member.coat == i
                val shape = RoundedCornerShape(50)
                Row(
                    Modifier.clip(shape)
                        .border(
                            if (picked) 2.dp else 1.dp,
                            if (picked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant, shape,
                        )
                        .selectable(picked, role = Role.RadioButton) { onChange(member.copy(coat = i)) }
                        .padding(start = 8.dp, end = 14.dp, top = 8.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    // Hai nửa: màu lông chính và màu hoa văn.
                    Canvas(Modifier.size(24.dp)) {
                        drawArc(Color(coat.base), 135f, 180f, true)
                        drawArc(Color(if (coat.accent == coat.base) coat.light else coat.accent), -45f, 180f, true)
                        drawCircle(Color(coat.ink), style = Stroke(1.dp.toPx()))
                    }
                    Text(coat.label, style = MaterialTheme.typography.labelLarge)
                }
            }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), itemVerticalAlignment = Alignment.CenterVertically) {
            Note("Thời tiết")
            Weather.entries.forEach { w -> FilterChip(member.weather == w, { onChange(member.copy(weather = w)) }, { Text(w.label) }) }
        }
    }
}

@Composable
private fun Stage(config: PetConfig, holiday: Holiday?, night: Boolean, onReady: (StageView) -> Unit) {
    AndroidView(
        { StageView(it).also(onReady) },
        Modifier.fillMaxWidth().height(230.dp).clip(RoundedCornerShape(24.dp))
            .background(sky(night))
            .semantics { contentDescription = "Khung chơi thử với đàn thú cưng" },
        update = { it.config = config; it.holiday = holiday; it.night = night },
    )
}
