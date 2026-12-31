package vn.thucungnoi.app

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.SurfaceTexture
import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.EGLContext
import android.opengl.EGLDisplay
import android.opengl.EGLSurface
import android.opengl.GLES20
import android.os.Handler
import android.os.HandlerThread
import android.util.Log
import android.view.TextureView
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.atomic.AtomicReference

/** Một vật trong khung hình: gốc của nó nằm ở điểm ảnh (x, y), mỗi đơn vị dài [unit] điểm ảnh. */
class Placed(val scene: FloatArray, val x: Float, val y: Float, val unit: Float)

/** Luồng vẽ 3D dùng chung cho mọi cửa sổ, để chỉ có một ngữ cảnh OpenGL. */
object GlStage {
    private const val TAG = "GlStage"
    private val thread = HandlerThread("ve-3d").apply { start() }
    val handler = Handler(thread.looper)

    private var display: EGLDisplay = EGL14.EGL_NO_DISPLAY
    private var context: EGLContext = EGL14.EGL_NO_CONTEXT
    private lateinit var config: EGLConfig
    private var program = 0
    /** Mỗi khối ở mỗi mức chi tiết có hai vùng nhớ: đỉnh và thứ tự nối đỉnh. */
    private val buffers = IntArray(Shape.entries.size * Meshes.LEVELS * 2)
    private val counts = IntArray(Shape.entries.size * Meshes.LEVELS)
    private var aP = 0; private var aN = 0
    private var uView = 0; private var uPart = 0; private var uEye = 0
    private var broken = false
    private val real = IntArray(2)

    private fun check(ok: Boolean, what: String) { if (!ok) throw IllegalStateException("$what lỗi 0x${Integer.toHexString(EGL14.eglGetError())}") }

    private fun prepare() {
        if (context != EGL14.EGL_NO_CONTEXT) return
        display = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
        check(EGL14.eglInitialize(display, IntArray(1), 0, IntArray(1), 0), "eglInitialize")
        // Ưu tiên khử răng cưa 4 mẫu. Có máy liệt kê cả cấu hình không dùng được, nên thử lần lượt.
        for (c in configs(4) + configs(0)) {
            val made = EGL14.eglCreateContext(display, c, EGL14.EGL_NO_CONTEXT, intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, 2, EGL14.EGL_NONE), 0)
            if (made == null || made == EGL14.EGL_NO_CONTEXT) { EGL14.eglGetError(); continue }
            config = c; context = made
            return
        }
        throw IllegalStateException("Không có cấu hình EGL phù hợp")
    }

    private fun configs(samples: Int): List<EGLConfig> {
        val found = arrayOfNulls<EGLConfig>(64)
        val count = IntArray(1)
        EGL14.eglChooseConfig(
            display,
            intArrayOf(
                EGL14.EGL_RED_SIZE, 8, EGL14.EGL_GREEN_SIZE, 8, EGL14.EGL_BLUE_SIZE, 8, EGL14.EGL_ALPHA_SIZE, 8, EGL14.EGL_DEPTH_SIZE, 16,
                EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT, EGL14.EGL_SURFACE_TYPE, EGL14.EGL_WINDOW_BIT,
                EGL14.EGL_SAMPLE_BUFFERS, if (samples > 0) 1 else 0, EGL14.EGL_SAMPLES, samples, EGL14.EGL_NONE,
            ), 0, found, 0, found.size, count, 0,
        )
        return found.take(count[0]).filterNotNull()
    }

    fun open(texture: SurfaceTexture): EGLSurface? {
        if (broken) return null
        return try {
            prepare()
            EGL14.eglCreateWindowSurface(display, config, texture, intArrayOf(EGL14.EGL_NONE), 0).takeIf { it != EGL14.EGL_NO_SURFACE }
        } catch (e: RuntimeException) {
            broken = true
            Log.e(TAG, "Không dựng được 3D", e)
            null
        }
    }

    fun close(surface: EGLSurface) {
        EGL14.eglMakeCurrent(display, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT)
        EGL14.eglDestroySurface(display, surface)
    }

    fun draw(surface: EGLSurface, items: List<Placed>, w: Int, h: Int) {
        if (!EGL14.eglMakeCurrent(display, surface, surface, context)) return
        // Không chờ nhịp màn hình ở đây, nếu không nhiều cửa sổ sẽ đợi lẫn nhau.
        EGL14.eglSwapInterval(display, 0)
        if (program == 0) load()
        // Hệ thống có lúc tự đặt lại cỡ vùng vẽ, nên hỏi cỡ thật thay vì tự tính.
        EGL14.eglQuerySurface(display, surface, EGL14.EGL_WIDTH, real, 0); EGL14.eglQuerySurface(display, surface, EGL14.EGL_HEIGHT, real, 1)
        GLES20.glViewport(0, 0, real[0], real[1])
        GLES20.glClearColor(0f, 0f, 0f, 0f)
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)
        GLES20.glUseProgram(program)
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_ONE, GLES20.GL_ONE_MINUS_SRC_ALPHA)
        GLES20.glUniform3fv(uEye, 1, Camera.eye, 0)
        for (item in items) {
            // Con đứng dưới che con đứng trên, nên mỗi con dùng riêng vùng chiều sâu.
            if (items.size > 1) GLES20.glClear(GLES20.GL_DEPTH_BUFFER_BIT)
            GLES20.glUniformMatrix4fv(uView, 1, false, Camera.view(item.x, item.y, item.unit, w.toFloat(), h.toFloat()), 0)
            parts(item.scene, item.unit * real[0] / w)
        }
        EGL14.eglSwapBuffers(display, surface)
    }

    /** [unit] là số điểm ảnh thật của một đơn vị dài, để chọn mức chi tiết. */
    private fun parts(s: FloatArray, unit: Float) {
        var o = 0
        var bound = -1
        var shadow = false
        while (o < s.size) {
            fun len(k: Int) = s[o + k] * s[o + k] + s[o + k + 1] * s[o + k + 1] + s[o + k + 2] * s[o + k + 2]
            GLES20.glUniform4fv(uPart, 8, s, o)
            val flat = s[o + 29].toInt() == Skin.SHADOW.ordinal
            if (flat != shadow) { shadow = flat; GLES20.glDepthMask(!flat) }
            val mesh = s[o + 30].toInt() * Meshes.LEVELS + Meshes.level(kotlin.math.sqrt(maxOf(len(0), len(4), len(8))) * unit)
            if (mesh != bound) {
                bound = mesh
                GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, buffers[mesh * 2])
                GLES20.glBindBuffer(GLES20.GL_ELEMENT_ARRAY_BUFFER, buffers[mesh * 2 + 1])
                GLES20.glVertexAttribPointer(aP, 3, GLES20.GL_FLOAT, false, 24, 0)
                GLES20.glVertexAttribPointer(aN, 3, GLES20.GL_FLOAT, false, 24, 12)
            }
            GLES20.glDrawElements(GLES20.GL_TRIANGLES, counts[mesh], GLES20.GL_UNSIGNED_SHORT, 0)
            o += Rig.STRIDE
        }
        if (shadow) GLES20.glDepthMask(true)
    }

    private fun load() {
        program = GLES20.glCreateProgram()
        for ((type, code) in listOf(GLES20.GL_VERTEX_SHADER to Shaders.VERTEX, GLES20.GL_FRAGMENT_SHADER to Shaders.FRAGMENT)) {
            val id = GLES20.glCreateShader(type)
            GLES20.glShaderSource(id, code.trim())
            GLES20.glCompileShader(id)
            val ok = IntArray(1); GLES20.glGetShaderiv(id, GLES20.GL_COMPILE_STATUS, ok, 0)
            if (ok[0] == 0) Log.e(TAG, "Shader lỗi: ${GLES20.glGetShaderInfoLog(id)}")
            GLES20.glAttachShader(program, id)
        }
        GLES20.glLinkProgram(program)
        aP = GLES20.glGetAttribLocation(program, "aP"); aN = GLES20.glGetAttribLocation(program, "aN")
        GLES20.glEnableVertexAttribArray(aP); GLES20.glEnableVertexAttribArray(aN)
        fun u(name: String) = GLES20.glGetUniformLocation(program, name)
        uView = u("uView"); uPart = u("uPart"); uEye = u("uEye")
        GLES20.glGenBuffers(buffers.size, buffers, 0)
        for (s in Shape.entries) for (level in 0 until Meshes.LEVELS) {
            val mesh = Meshes.build(s, level); val i = s.ordinal * Meshes.LEVELS + level
            counts[i] = mesh.index.size
            val v = ByteBuffer.allocateDirect(mesh.data.size * 4).order(ByteOrder.nativeOrder()).apply { asFloatBuffer().put(mesh.data) }
            val n = ByteBuffer.allocateDirect(mesh.index.size * 2).order(ByteOrder.nativeOrder()).apply { asShortBuffer().put(mesh.index) }
            GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, buffers[i * 2])
            GLES20.glBufferData(GLES20.GL_ARRAY_BUFFER, mesh.data.size * 4, v, GLES20.GL_STATIC_DRAW)
            GLES20.glBindBuffer(GLES20.GL_ELEMENT_ARRAY_BUFFER, buffers[i * 2 + 1])
            GLES20.glBufferData(GLES20.GL_ELEMENT_ARRAY_BUFFER, mesh.index.size * 2, n, GLES20.GL_STATIC_DRAW)
        }
    }
}

/** Khung trong suốt hiện hình 3D; [quality] dưới 1 thì vẽ ít điểm ảnh hơn rồi phóng lên. Gọi [show] từ luồng giao diện; khung hình cũ chưa kịp vẽ thì bị bỏ qua. */
@SuppressLint("ViewConstructor")
open class ModelView(context: Context, private val quality: Float = 1f) : TextureView(context), TextureView.SurfaceTextureListener {
    private class Frame(val items: List<Placed>, val w: Int, val h: Int)

    private var surface: EGLSurface? = null // Chỉ dùng trên luồng vẽ.
    private val waiting = AtomicReference<Frame?>()
    private var last: List<Placed>? = null
    private val draw = Runnable {
        val f = waiting.getAndSet(null) ?: return@Runnable
        surface?.let { GlStage.draw(it, f.items, f.w, f.h) }
    }

    init { isOpaque = false; surfaceTextureListener = this }

    fun show(items: List<Placed>) {
        last = items
        if (!isAvailable || width == 0) return
        surfaceTexture?.let { shrink(it, width, height) }
        if (waiting.getAndSet(Frame(items, width, height)) == null) GlStage.handler.post(draw)
    }

    override fun onSurfaceTextureAvailable(st: SurfaceTexture, w: Int, h: Int) {
        shrink(st, w, h)
        GlStage.handler.post { surface = GlStage.open(st) }
        last?.let { show(it) }
    }

    private fun shrink(st: SurfaceTexture, w: Int, h: Int) { if (quality != 1f) st.setDefaultBufferSize((w * quality).toInt().coerceAtLeast(1), (h * quality).toInt().coerceAtLeast(1)) }

    override fun onSurfaceTextureSizeChanged(st: SurfaceTexture, w: Int, h: Int) { shrink(st, w, h); last?.let { show(it) } }

    override fun onSurfaceTextureDestroyed(st: SurfaceTexture): Boolean {
        GlStage.handler.post { surface?.let { GlStage.close(it) }; surface = null; st.release() }
        return false
    }

    override fun onSurfaceTextureUpdated(st: SurfaceTexture) = Unit
}
