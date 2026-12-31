package vn.thucungnoi.app

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.Handler
import android.os.ParcelFileDescriptor
import android.os.Process
import android.os.SystemClock
import android.system.ErrnoException
import android.system.Os
import android.system.OsConstants
import android.util.Log

/**
 * Micro canh tiếng nói. Âm thanh chỉ nằm trong bộ nhớ, giữ tối đa [KEEP] đoạn gần nhất rồi bỏ;
 * có tiếng nói thì báo [onSound] và chuyển đoạn đó cho dịch vụ nhận giọng nói của máy qua [feed].
 * [onStuck] là dịch vụ không chịu đọc âm thanh được đưa, [onDead] là không mở được micro.
 */
class Mic(private val main: Handler, private val onSound: () -> Unit, private val onStuck: () -> Unit, private val onDead: () -> Unit) {
    private val lock = Any()
    @Volatile private var alive = true
    private val recent = ArrayDeque<ByteArray>()
    private var out: ParcelFileDescriptor? = null
    private var input: ParcelFileDescriptor? = null
    private val waiting = ArrayDeque<ByteArray>()
    private var offset = 0
    private var movedAt = 0L
    private var fedAt = 0L
    private var fresh = false
    /** Lượt vừa rồi có bao nhiêu đoạn nghe rõ tiếng; đọc từ luồng chính. */
    @Volatile var voiced = 0; private set

    init { Thread(::listen, "canh-tieng").start() }

    /** Mở một ống dẫn, đầu tiên là đoạn vừa nghe để không mất tiếng gọi, sau đó là tiếng đang thu. */
    fun feed(): ParcelFileDescriptor = synchronized(lock) {
        endFeed()
        val (read, write) = ParcelFileDescriptor.createPipe()
        // Dịch vụ đọc chậm thì luồng thu tiếng cũng không bị kẹt theo.
        Os.fcntlInt(write.fileDescriptor, OsConstants.F_SETFL, OsConstants.O_NONBLOCK)
        input = read; out = write
        waiting.addAll(recent); offset = 0; voiced = 0
        fedAt = SystemClock.uptimeMillis(); movedAt = fedAt
        read
    }

    /** Xong một lượt: đóng ống, quên đoạn đã nghe và canh lại từ đầu. */
    fun endFeed() = synchronized(lock) {
        closeOut()
        input?.close(); input = null
        waiting.clear(); recent.clear(); fresh = true
    }

    fun close() { alive = false; endFeed() }

    private fun closeOut() { out?.close(); out = null }

    // Quyền micro đã được kiểm tra trước khi dịch vụ bật nghe; bị thu hồi giữa chừng thì báo [onDead].
    @SuppressLint("MissingPermission")
    private fun listen() {
        Process.setThreadPriority(Process.THREAD_PRIORITY_BACKGROUND)
        val chunk = SoundGate.STEP * 2
        val record = try {
            AudioRecord.Builder().setAudioSource(MediaRecorder.AudioSource.VOICE_RECOGNITION)
                .setAudioFormat(AudioFormat.Builder().setSampleRate(SoundGate.RATE).setEncoding(AudioFormat.ENCODING_PCM_16BIT).setChannelMask(AudioFormat.CHANNEL_IN_MONO).build())
                .setBufferSizeInBytes(maxOf(chunk * 2 * 4, AudioRecord.getMinBufferSize(SoundGate.RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)))
                .build().also { it.startRecording() }
        } catch (e: Exception) { Log.i(TAG, "Không mở được micro: ${e.message}"); null }
        if (record == null || record.recordingState != AudioRecord.RECORDSTATE_RECORDING) { record?.release(); dead(); return }
        val pcm = ShortArray(chunk)
        val gate = SoundGate()
        try {
            while (alive) {
                val n = record.read(pcm, 0, chunk)
                if (n <= 0) { dead(); break }
                val sound = synchronized(lock) {
                    if (fresh) { gate.rearm(); fresh = false }
                    var heard = false
                    var at = 0
                    while (at < n) {
                        val k = minOf(SoundGate.STEP, n - at)
                        heard = gate.hear(pcm, at, k) || heard
                        if (gate.quietMs == 0) voiced++
                        at += k
                    }
                    push(ByteArray(n * 2) { i -> (pcm[i / 2].toInt() shr (i % 2 * 8)).toByte() }, gate)
                    heard && out == null && input == null
                }
                if (sound) main.post { if (alive) onSound() }
            }
        } finally { record.stop(); record.release() }
    }

    private fun push(bytes: ByteArray, gate: SoundGate) {
        if (out == null) { recent.addLast(bytes); while (recent.size > KEEP) recent.removeFirst(); return }
        waiting.addLast(bytes)
        val now = SystemClock.uptimeMillis()
        try {
            while (true) {
                val b = waiting.firstOrNull() ?: break
                offset += Os.write(out!!.fileDescriptor, b, offset, b.size - offset)
                movedAt = now
                if (offset >= b.size) { waiting.removeFirst(); offset = 0 }
            }
        } catch (e: ErrnoException) {
            if (e.errno != OsConstants.EAGAIN) { closeOut(); return }
            if (now - movedAt > STUCK_MS) { closeOut(); main.post { if (alive) onStuck() }; return }
        }
        // Người nói đã ngừng hoặc nói quá dài thì đóng ống cho dịch vụ chốt câu.
        if (waiting.isEmpty() && gate.quietMs >= DONE_MS && now - fedAt > DONE_MS || now - fedAt > MOST_MS) closeOut()
    }

    private fun dead() { if (alive) main.post { if (alive) onDead() } }

    private companion object {
        const val TAG = "Mic"
        /** 8 đoạn 200 mili giây: đủ dài để giữ trọn tiếng gọi đầu câu. */
        const val KEEP = 8
        const val DONE_MS = 2200
        const val MOST_MS = 12_000
        const val STUCK_MS = 3000
    }
}
