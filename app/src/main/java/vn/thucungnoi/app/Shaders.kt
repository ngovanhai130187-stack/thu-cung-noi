package vn.thucungnoi.app

/** GLSL ES 1.00, chạy trên mọi máy có OpenGL ES 2.0. */
object Shaders {
    // uPart là nguyên một khối của [Rig]: 4 cột ma trận, rồi màu, hoa văn và độ bóng. Gửi một lần cho mỗi khối.
    const val VERTEX = """
attribute vec3 aP;
attribute vec3 aN;
uniform mat4 uView;
uniform highp vec4 uPart[8];
varying vec3 vN;
varying vec3 vL;
varying vec3 vW;
void main() {
  vec4 w = uPart[0] * aP.x + uPart[1] * aP.y + uPart[2] * aP.z + uPart[3];
  vW = w.xyz;
  vL = aP;
  vec3 a = uPart[0].xyz; vec3 b = uPart[1].xyz; vec3 c = uPart[2].xyz;
  vN = a * (aN.x / max(dot(a, a), 1e-9)) + b * (aN.y / max(dot(b, b), 1e-9)) + c * (aN.z / max(dot(c, c), 1e-9));
  gl_Position = uView * w;
}
"""

    /** Màu ra đã nhân sẵn alpha. */
    const val FRAGMENT = """
#ifdef GL_FRAGMENT_PRECISION_HIGH
precision highp float;
#else
precision mediump float;
#endif
uniform highp vec4 uPart[8];
uniform vec3 uEye;
varying vec3 vN;
varying vec3 vL;
varying vec3 vW;

float blob(vec3 d, vec3 at, float c) { return smoothstep(c - 0.04, c + 0.04, dot(d, normalize(at))); }

void main() {
  if (vW.y < 0.0) discard;
  vec3 uBase = uPart[4].xyz;
  vec3 uUnder = vec3(uPart[4].w, uPart[5].xy);
  vec3 uAccent = vec3(uPart[5].zw, uPart[6].x);
  vec4 uMask = vec4(uPart[6].yzw, uPart[7].x);
  float uSkin = uPart[7].y;
  float uGloss = uPart[7].w;
  vec3 L = vL;
  vec3 d = normalize(vL + vec3(0.0001));
  if (uSkin > 6.5 && uSkin < 7.5) {
    float a = 0.30 * (1.0 - smoothstep(0.35, 1.0, length(vL.xz)));
    gl_FragColor = vec4(0.0, 0.0, 0.0, a);
    return;
  }
  vec3 c = uBase;
  float k = 0.0;
  if (uSkin > 0.5 && uSkin < 1.5) k = smoothstep(0.35, 0.6, sin(d.z * 9.0 + 0.6)) * smoothstep(0.05, 0.3, d.y);
  else if (uSkin < 2.5 && uSkin > 1.5) {
    k = smoothstep(0.45, 0.7, cos(d.x * 17.0)) * smoothstep(0.52, 0.62, d.y) * step(abs(d.x), 0.5) * smoothstep(-0.35, -0.1, d.z);
    k = max(k, smoothstep(0.4, 0.65, sin(d.y * 14.0 + 0.4)) * smoothstep(0.80, 0.88, abs(d.x)) * step(abs(d.y), 0.35));
  }
  else if (uSkin < 3.5 && uSkin > 2.5) k = max(blob(d, vec3(-0.7, 0.6, 0.35), 0.74), max(blob(d, vec3(0.8, 0.5, -0.5), 0.78), blob(d, vec3(-0.2, 0.7, -0.9), 0.84)));
  else if (uSkin < 4.5 && uSkin > 3.5) k = max(max(blob(d, vec3(0.8, 0.5, 0.2), 0.92), blob(d, vec3(-0.8, 0.35, -0.3), 0.90)), max(blob(d, vec3(0.1, 0.9, -0.5), 0.92), blob(d, vec3(-0.6, 0.6, 0.6), 0.95)));
  else if (uSkin < 5.5 && uSkin > 4.5) k = blob(d, vec3(0.62, 0.62, 0.45), 0.84);
  else if (uSkin < 6.5 && uSkin > 5.5) {
    float side = smoothstep(0.10, 0.2, abs(d.x));
    float brow = smoothstep(0.24, 0.30, d.y) * (1.0 - smoothstep(0.44, 0.52, d.y)) * smoothstep(0.45, 0.65, d.z);
    c = mix(c, uUnder, brow);
    k = side * smoothstep(-0.36, -0.28, d.y) * (1.0 - smoothstep(0.22, 0.28, d.y)) * smoothstep(0.12, 0.3, d.z);
  }
  else if (uSkin < 9.5 && uSkin > 8.5) k = 0.55 * max(smoothstep(0.90, 0.96, abs(fract(L.x * 2.5) * 2.0 - 1.0)), smoothstep(0.90, 0.96, abs(fract(L.z * 2.5) * 2.0 - 1.0)));
  else if (uSkin < 10.5 && uSkin > 9.5) {
    float row = floor(d.y * 6.0);
    float ang = atan(d.x, d.z) * 2.2 + mod(row, 2.0) * 0.5;
    k = max(smoothstep(0.86, 0.94, abs(fract(d.y * 6.0) * 2.0 - 1.0)), smoothstep(0.90, 0.96, abs(fract(ang) * 2.0 - 1.0)));
  }
  else if (uSkin < 11.5 && uSkin > 10.5) k = max(max(blob(d, vec3(0.2, 0.7, 0.8), 0.95), blob(d, vec3(-0.8, 0.5, 0.4), 0.94)), max(blob(d, vec3(0.9, 0.35, 0.3), 0.95), blob(d, vec3(-0.25, 1.0, 0.1), 0.95)));
  else if (uSkin < 12.5 && uSkin > 11.5) k = smoothstep(0.70, 0.76, length(L.xz)) ;
  else if (uSkin > 12.5 && uSkin < 13.5) k = 0.7 * smoothstep(0.2, 0.8, sin(d.x * 16.0 + sin(d.y * 5.0) * 3.0));
  if (uSkin > 13.5) c = mix(c, uUnder, smoothstep(uMask.w - 0.75, uMask.w + 0.55, dot(d, uMask.xyz)));
  else if (uSkin < 5.5 || uSkin > 6.5) c = mix(c, uUnder, smoothstep(uMask.w - 0.05, uMask.w + 0.05, dot(d, uMask.xyz)));
  c = mix(c, uAccent, k);
  if (uSkin > 7.5 && uSkin < 8.5) { gl_FragColor = vec4(c, 1.0); return; }

  vec3 n = normalize(vN);
  vec3 light = normalize(vec3(-0.45, 0.85, 0.62));
  float lit = dot(n, light);
  float wrap = smoothstep(-0.55, 0.95, lit);
  vec3 shade = mix(vec3(0.60, 0.55, 0.68), vec3(1.08, 1.05, 1.0), wrap);
  shade *= mix(0.80, 1.0, smoothstep(0.0, 0.35, vW.y));
  float facing = clamp(dot(n, uEye), 0.0, 1.0);
  float rim = pow(1.0 - facing, 3.0);
  // Chỗ khuất sáng ngả màu đậm hơn thay vì xám đi.
  c = mix(c * c * 0.55 + c * 0.45, c, wrap);
  c *= shade;
  c *= mix(1.0, 0.72, smoothstep(0.55, 1.0, 1.0 - facing));
  c += vec3(0.30, 0.26, 0.48) * rim * smoothstep(-0.2, 0.7, n.y - n.x * 0.5);
  c += vec3(uGloss) * pow(clamp(dot(n, normalize(light + uEye)), 0.0, 1.0), 22.0) * 3.4;
  gl_FragColor = vec4(clamp(c, 0.0, 1.0), 1.0);
}
"""
}

/** Lưới của một khối: [data] có 6 số mỗi đỉnh (vị trí, pháp tuyến), [index] nối các đỉnh thành tam giác. */
class Mesh(val data: FloatArray, val index: ShortArray)

object Meshes {
    /** Số mức chi tiết: 0 mịn nhất, dùng cho khối to trên màn hình. */
    const val LEVELS = 3

    /** Khối càng nhỏ trên màn hình thì càng ít tam giác, mắt không phân biệt được. [radius] tính bằng điểm ảnh. */
    fun level(radius: Float) = if (radius > 28f) 0 else if (radius > 9f) 1 else 2

    fun build(shape: Shape, level: Int = 0): Mesh = when (shape) {
        Shape.BALL -> lathe(ROWS[level], COLS[level]) { t -> val a = Math.PI * t; floatArrayOf(kotlin.math.sin(a).toFloat(), kotlin.math.cos(a).toFloat()) }
        // Nón đầu tròn, dùng cho tai và mỏ.
        Shape.CONE -> lathe(if (level == 0) 15 else if (level == 1) 10 else 5, COLS[level]) { t ->
            if (t < 0.4f) { val a = Math.PI / 2 * (t / 0.4); floatArrayOf((0.2 * kotlin.math.sin(a)).toFloat(), (0.8 + 0.2 * kotlin.math.cos(a)).toFloat()) }
            else { val u = (t - 0.4f) / 0.6f; floatArrayOf(0.2f + 0.8f * u, 0.8f - 1.8f * u) }
        }
        Shape.TUBE -> lathe(if (level == 0) 12 else 8, COLS[level]) { t ->
            when {
                t < 0.25f -> floatArrayOf(t / 0.25f * 0.86f, 1f)
                t < 0.4f -> { val a = Math.PI / 2 * ((t - 0.25) / 0.15); floatArrayOf((0.86 + 0.14 * kotlin.math.sin(a)).toFloat(), (0.86 + 0.14 * kotlin.math.cos(a)).toFloat()) }
                else -> floatArrayOf(1f, 0.86f - 1.86f * (t - 0.4f) / 0.6f)
            }
        }
        Shape.BOX -> flat(listOf(
            q(-1, -1, 1, 1, -1, 1, 1, 1, 1, -1, 1, 1), q(1, -1, -1, -1, -1, -1, -1, 1, -1, 1, 1, -1),
            q(1, -1, 1, 1, -1, -1, 1, 1, -1, 1, 1, 1), q(-1, -1, -1, -1, -1, 1, -1, 1, 1, -1, 1, -1),
            q(-1, 1, 1, 1, 1, 1, 1, 1, -1, -1, 1, -1), q(-1, -1, -1, 1, -1, -1, 1, -1, 1, -1, -1, 1),
        ))
        // Lăng trụ tam giác, đầu hồi quay về phía trước.
        Shape.ROOF -> flat(listOf(
            q(-1, -1, 1, 1, -1, 1, 0, 1, 1, 0, 1, 1), q(1, -1, -1, -1, -1, -1, 0, 1, -1, 0, 1, -1),
            q(1, -1, 1, 1, -1, -1, 0, 1, -1, 0, 1, 1), q(-1, -1, -1, -1, -1, 1, 0, 1, 1, 0, 1, -1),
            q(-1, -1, -1, 1, -1, -1, 1, -1, 1, -1, -1, 1),
        ))
        Shape.DISC -> {
            val n = COLS[level]
            val data = FloatArray((n + 1) * 6)
            for (j in 0..n) {
                val a = 2 * Math.PI * j / n
                if (j < n) { data[j * 6] = kotlin.math.sin(a).toFloat(); data[j * 6 + 2] = kotlin.math.cos(a).toFloat() }
                data[j * 6 + 4] = 1f
            }
            Mesh(data, ShortArray(n * 3) { k -> when (k % 3) { 0 -> n; 1 -> k / 3; else -> (k / 3 + 1) % n }.toShort() })
        }
    }

    private val ROWS = intArrayOf(18, 10, 6)
    private val COLS = intArrayOf(28, 16, 10)

    /** Xoay một đường nghiêng (bán kính, độ cao) quanh trục y. */
    private fun lathe(rows: Int, cols: Int, profile: (Float) -> FloatArray): Mesh {
        val p = Array(rows + 1) { profile(it / rows.toFloat()) }
        val data = FloatArray((rows + 1) * (cols + 1) * 6)
        var o = 0
        for (r in 0..rows) {
            val a = p[maxOf(0, r - 1)]; val b = p[minOf(rows, r + 1)]
            val l = kotlin.math.hypot(a[1] - b[1], b[0] - a[0]).coerceAtLeast(1e-6f)
            val nr = if (r == 0) 0f else (a[1] - b[1]) / l; val ny = if (r == 0) 1f else (b[0] - a[0]) / l
            for (c in 0..cols) {
                val w = 2 * Math.PI * c / cols; val s = kotlin.math.sin(w).toFloat(); val k = kotlin.math.cos(w).toFloat()
                data[o++] = p[r][0] * s; data[o++] = p[r][1]; data[o++] = p[r][0] * k
                data[o++] = nr * s; data[o++] = ny; data[o++] = nr * k
            }
        }
        val index = ArrayList<Short>(rows * cols * 6)
        fun at(r: Int, c: Int) = (r * (cols + 1) + c).toShort()
        for (r in 0 until rows) for (c in 0 until cols) {
            // Ở hai cực, một nửa số tam giác bị dẹt thành đoạn thẳng nên bỏ đi.
            if (p[r + 1][0] > 1e-4f) { index += at(r, c); index += at(r + 1, c); index += at(r + 1, c + 1) }
            if (p[r][0] > 1e-4f) { index += at(r, c); index += at(r + 1, c + 1); index += at(r, c + 1) }
        }
        return Mesh(data, index.toShortArray())
    }

    private fun q(vararg v: Int) = FloatArray(12) { v[it].toFloat() }

    private fun flat(quads: List<FloatArray>): Mesh {
        val out = ArrayList<Float>()
        for (f in quads) {
            val ux = f[3] - f[0]; val uy = f[4] - f[1]; val uz = f[5] - f[2]
            val vx = f[6] - f[0]; val vy = f[7] - f[1]; val vz = f[8] - f[2]
            val nx = uy * vz - uz * vy; val ny = uz * vx - ux * vz; val nz = ux * vy - uy * vx
            val l = kotlin.math.sqrt(nx * nx + ny * ny + nz * nz)
            for (i in 0..3) {
                out += f[i * 3]; out += f[i * 3 + 1]; out += f[i * 3 + 2]
                out += nx / l; out += ny / l; out += nz / l
            }
        }
        return Mesh(out.toFloatArray(), ShortArray(quads.size * 6) { (it / 6 * 4 + CORNERS[it % 6]).toShort() })
    }

    private val CORNERS = intArrayOf(0, 1, 2, 0, 2, 3)
}
