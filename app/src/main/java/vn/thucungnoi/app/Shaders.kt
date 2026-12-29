package vn.thucungnoi.app

/** GLSL ES 1.00, chạy trên mọi máy có OpenGL ES 2.0. */
object Shaders {
    const val VERTEX = """
attribute vec3 aP;
attribute vec3 aN;
uniform mat4 uModel;
uniform mat4 uView;
uniform vec3 uInv;
varying vec3 vN;
varying vec3 vL;
varying vec3 vW;
void main() {
  vec4 w = uModel * vec4(aP, 1.0);
  vW = w.xyz;
  vL = aP;
  vN = mat3(uModel[0].xyz, uModel[1].xyz, uModel[2].xyz) * (aN * uInv);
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
uniform vec3 uBase;
uniform vec3 uUnder;
uniform vec3 uAccent;
uniform vec4 uMask;
uniform float uSkin;
uniform float uGloss;
uniform vec3 uEye;
varying vec3 vN;
varying vec3 vL;
varying vec3 vW;

float blob(vec3 d, vec3 at, float c) { return smoothstep(c - 0.04, c + 0.04, dot(d, normalize(at))); }

void main() {
  if (vW.y < 0.0) discard;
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

/** Lưới tam giác của các khối, gồm vị trí và pháp tuyến xen kẽ (6 số mỗi đỉnh). */
object Meshes {
    fun build(shape: Shape): FloatArray = when (shape) {
        Shape.BALL -> lathe(18, 28) { t -> val a = Math.PI * t; floatArrayOf(kotlin.math.sin(a).toFloat(), kotlin.math.cos(a).toFloat()) }
        // Nón đầu tròn, dùng cho tai và mỏ.
        Shape.CONE -> lathe(14, 24) { t ->
            if (t < 0.4f) { val a = Math.PI / 2 * (t / 0.4); floatArrayOf((0.2 * kotlin.math.sin(a)).toFloat(), (0.8 + 0.2 * kotlin.math.cos(a)).toFloat()) }
            else { val u = (t - 0.4f) / 0.6f; floatArrayOf(0.2f + 0.8f * u, 0.8f - 1.8f * u) }
        }
        Shape.TUBE -> lathe(12, 28) { t ->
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
            val out = ArrayList<Float>()
            for (j in 0 until 28) for (p in listOf(null, j, j + 1)) {
                val a = 2 * Math.PI * (p ?: 0) / 28
                out += if (p == null) 0f else kotlin.math.sin(a).toFloat(); out += 0f
                out += if (p == null) 0f else kotlin.math.cos(a).toFloat(); out += 0f; out += 1f; out += 0f
            }
            out.toFloatArray()
        }
    }

    /** Xoay một đường nghiêng (bán kính, độ cao) quanh trục y. */
    private fun lathe(rows: Int, cols: Int, profile: (Float) -> FloatArray): FloatArray {
        val p = Array(rows + 1) { profile(it / rows.toFloat()) }
        fun normal(i: Int): FloatArray {
            val a = p[maxOf(0, i - 1)]; val b = p[minOf(rows, i + 1)]
            val nr = a[1] - b[1]; val ny = b[0] - a[0]
            val l = kotlin.math.hypot(nr, ny).coerceAtLeast(1e-6f)
            return if (i == 0) floatArrayOf(0f, 1f) else floatArrayOf(nr / l, ny / l)
        }
        val out = ArrayList<Float>(rows * cols * 36)
        for (i in 0 until rows) for (j in 0 until cols) {
            for ((r, c) in listOf(i to j, i + 1 to j, i + 1 to j + 1, i to j, i + 1 to j + 1, i to j + 1)) {
                val a = 2 * Math.PI * c / cols; val s = kotlin.math.sin(a).toFloat(); val k = kotlin.math.cos(a).toFloat()
                val n = normal(r)
                out += p[r][0] * s; out += p[r][1]; out += p[r][0] * k
                out += n[0] * s; out += n[1]; out += n[0] * k
            }
        }
        return out.toFloatArray()
    }

    private fun q(vararg v: Int) = FloatArray(12) { v[it].toFloat() }

    private fun flat(quads: List<FloatArray>): FloatArray {
        val out = ArrayList<Float>()
        for (f in quads) {
            val ux = f[3] - f[0]; val uy = f[4] - f[1]; val uz = f[5] - f[2]
            val vx = f[6] - f[0]; val vy = f[7] - f[1]; val vz = f[8] - f[2]
            val nx = uy * vz - uz * vy; val ny = uz * vx - ux * vz; val nz = ux * vy - uy * vx
            val l = kotlin.math.sqrt(nx * nx + ny * ny + nz * nz)
            for (i in intArrayOf(0, 1, 2, 0, 2, 3)) {
                out += f[i * 3]; out += f[i * 3 + 1]; out += f[i * 3 + 2]
                out += nx / l; out += ny / l; out += nz / l
            }
        }
        return out.toFloatArray()
    }
}
