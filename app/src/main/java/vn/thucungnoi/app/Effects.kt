package vn.thucungnoi.app

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/** Phần vẽ phẳng phủ lên hình 3D: tim, chữ z, sao, thẻ tên và chấm laser. */
class Effects {
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
    }
    private val path = Path()
    private val box = RectF()

    /** Vẽ quanh con vật có tâm (cx, cy), cạnh [size] điểm ảnh. */
    fun around(c: Canvas, sim: PetSim, cx: Float, cy: Float, size: Float) {
        c.save()
        c.translate(cx - size / 2, cy - size / 2)
        c.scale(size / 100f, size / 100f)
        when (sim.act) {
            Act.PETTED -> for (i in 0..2) {
                val f = (sim.clock * 0.7f + i / 3f) % 1f
                heart(c, 22f + i * 28f + sin((f + i) * 6f) * 4f, 20f - f * 26f, 5f, ((1f - f) * 255).toInt())
            }
            Act.SLEEP -> for (i in 0..1) {
                val f = (sim.clock * 0.35f + i * 0.5f) % 1f
                val x = if (sim.facing > 0) 78f + f * 10f else 22f - f * 10f
                text.textSize = 10f + f * 8f
                // Viền trắng để đọc được trên nền tối.
                text.style = Paint.Style.STROKE; text.strokeWidth = 2.4f
                text.color = 0xFFFFFFFF.toInt(); text.alpha = ((1f - f) * 220).toInt()
                c.drawText("z", x, 46f - f * 30f, text)
                text.style = Paint.Style.FILL
                text.color = 0xFF4A4F63.toInt(); text.alpha = ((1f - f) * 240).toInt()
                c.drawText("z", x, 46f - f * 30f, text)
            }
            Act.DIZZY -> for (i in 0..3) {
                val a = sim.clock * 5f + i * PI.toFloat() / 2f
                star(c, 50f + cos(a) * 32f, 4f + sin(a) * 6f, 6f, ((3f - sim.actTime).coerceIn(0f, 1f) * 255).toInt())
            }
            Act.EAT -> for (i in 0..3) {
                val f = (sim.clock * 1.6f + i / 4f) % 1f
                fill.color = 0xFFE9B872.toInt(); fill.alpha = ((1f - f) * 255).toInt()
                c.drawCircle(50f + sim.facing * (32f + (i - 1.5f) * 9f * f), 82f - 40f * f * (1f - f) * 2f, 2.4f, fill)
            }
            else -> Unit
        }
        c.restore()
    }

    fun name(c: Canvas, name: String, cx: Float, top: Float, maxWidth: Float, textPx: Float) {
        text.style = Paint.Style.FILL; text.alpha = 255
        text.textSize = textPx
        val pad = textPx * 0.5f
        val w = text.measureText(name)
        if (w + 2 * pad > maxWidth) text.textSize = textPx * (maxWidth - 2 * pad) / w
        val half = min(w / 2 + pad, maxWidth / 2)
        box.set(cx - half, top, cx + half, top + textPx * 1.45f)
        fill.color = 0xF2FFFFFF.toInt()
        c.drawRoundRect(box, box.height() / 2, box.height() / 2, fill)
        text.color = 0xFF2B2320.toInt()
        c.drawText(name, cx, box.centerY() - (text.ascent() + text.descent()) / 2, text)
    }

    fun laser(c: Canvas, cx: Float, cy: Float, r: Float, clock: Float) {
        val k = 1f + sin(clock * 9f) * 0.06f
        for (i in 4 downTo 1) {
            fill.color = 0xFFFF2B2B.toInt(); fill.alpha = 34
            c.drawCircle(cx, cy, r * k * (0.45f + 0.14f * i), fill)
        }
        fill.color = 0xFFFF3030.toInt(); c.drawCircle(cx, cy, r * 0.42f, fill)
        fill.color = 0xFFFFE0E0.toInt(); c.drawCircle(cx, cy, r * 0.18f, fill)
    }

    private fun heart(c: Canvas, x: Float, y: Float, r: Float, alpha: Int) {
        path.rewind()
        path.moveTo(x, y + r)
        path.cubicTo(x - r * 2f, y - r * 0.4f, x - r * 0.8f, y - r * 1.5f, x, y - r * 0.4f)
        path.cubicTo(x + r * 0.8f, y - r * 1.5f, x + r * 2f, y - r * 0.4f, x, y + r)
        fill.color = 0xFFE8546A.toInt(); fill.alpha = alpha
        c.drawPath(path, fill)
    }

    private fun star(c: Canvas, x: Float, y: Float, r: Float, alpha: Int) {
        path.rewind()
        for (i in 0 until 10) {
            val a = -PI.toFloat() / 2 + i * PI.toFloat() / 5
            val q = if (i % 2 == 0) r else r * 0.45f
            if (i == 0) path.moveTo(x + cos(a) * q, y + sin(a) * q) else path.lineTo(x + cos(a) * q, y + sin(a) * q)
        }
        path.close()
        fill.color = 0xFFFFC83D.toInt(); fill.alpha = alpha
        c.drawPath(path, fill)
    }
}
