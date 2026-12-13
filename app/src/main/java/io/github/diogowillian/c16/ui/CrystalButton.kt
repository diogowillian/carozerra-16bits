package io.github.diogowillian.c16.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.view.MotionEvent
import android.view.View

/** Which glyph a button draws. Drawn with paths, so no image assets are needed. */
enum class Glyph { NAV, PHONE, MUSIC, RADIO, APPS, SETTINGS }

/**
 * A "crystal glass" button: a dark glassy body with a bright reflection across
 * its upper half, a thin light rim and an accent glow at the bottom edge.
 */
class CrystalButton(context: Context, val glyph: Glyph, val label: String) : View(context) {

    var accent = 0xFF12E0FF.toInt()
        set(v) { field = v; invalidate() }

    private val d = resources.displayMetrics.density
    private val body = Paint(Paint.ANTI_ALIAS_FLAG)
    private val shine = Paint(Paint.ANTI_ALIAS_FLAG)
    private val glow = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rim = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val ink = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND
    }
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER; color = 0xFFE6F2F8.toInt() }
    private val r = RectF()
    private val p = Path()
    private var pressedNow = false

    init { isClickable = true; isLongClickable = true }

    override fun onDraw(c: Canvas) {
        val w = width.toFloat(); val h = height.toFloat()
        val rad = minOf(w, h) * 0.22f
        r.set(2 * d, 2 * d, w - 2 * d, h - 2 * d)
        body.shader = LinearGradient(0f, 0f, 0f, h, 0xFF1C2A33.toInt(), 0xFF05090C.toInt(), Shader.TileMode.CLAMP)
        c.drawRoundRect(r, rad, rad, body)
        // accent glow rising from the bottom
        glow.shader = RadialGradient(w / 2, h, w * 0.6f, (accent and 0x00FFFFFF) or 0x66000000, 0, Shader.TileMode.CLAMP)
        c.drawRoundRect(r, rad, rad, glow)
        // glass reflection over the top half
        shine.shader = LinearGradient(0f, r.top, 0f, h * 0.5f, 0x55FFFFFF, 0x08FFFFFF, Shader.TileMode.CLAMP)
        c.drawRoundRect(r.left + 3 * d, r.top + 3 * d, r.right - 3 * d, h * 0.5f, rad * 0.8f, rad * 0.8f, shine)
        rim.strokeWidth = 1.5f * d
        rim.shader = LinearGradient(0f, 0f, 0f, h, 0x99FFFFFF.toInt(), (accent and 0x00FFFFFF) or 0x99000000.toInt(), Shader.TileMode.CLAMP)
        c.drawRoundRect(r, rad, rad, rim)
        if (pressedNow) { fill.color = 0x33FFFFFF; c.drawRoundRect(r, rad, rad, fill) }

        val s = minOf(w, h * 0.7f) * 0.36f
        val cx = w / 2; val cy = h * 0.42f
        ink.color = 0xFFFFFFFF.toInt(); ink.strokeWidth = s * 0.11f
        fill.color = 0xFFFFFFFF.toInt()
        drawGlyph(c, cx, cy, s)
        text.textSize = minOf(h * 0.15f, w * 0.14f)
        c.drawText(label, cx, h * 0.86f, text)
    }

    private fun drawGlyph(c: Canvas, cx: Float, cy: Float, s: Float) {
        p.reset()
        when (glyph) {
            Glyph.NAV -> {
                p.moveTo(cx, cy - s * 0.6f); p.lineTo(cx + s * 0.45f, cy + s * 0.55f)
                p.lineTo(cx, cy + s * 0.3f); p.lineTo(cx - s * 0.45f, cy + s * 0.55f); p.close()
                c.drawPath(p, fill)
            }
            Glyph.PHONE -> {
                p.moveTo(cx - s * 0.45f, cy - s * 0.5f)
                p.quadTo(cx - s * 0.6f, cy + s * 0.1f, cx + s * 0.05f, cy + s * 0.55f)
                p.lineTo(cx + s * 0.45f, cy + s * 0.35f)
                c.drawPath(p, ink)
                c.drawCircle(cx - s * 0.45f, cy - s * 0.5f, s * 0.12f, fill)
                c.drawCircle(cx + s * 0.45f, cy + s * 0.35f, s * 0.12f, fill)
            }
            Glyph.MUSIC -> {
                c.drawCircle(cx - s * 0.32f, cy + s * 0.38f, s * 0.17f, fill)
                c.drawCircle(cx + s * 0.32f, cy + s * 0.28f, s * 0.17f, fill)
                p.moveTo(cx - s * 0.17f, cy + s * 0.38f); p.lineTo(cx - s * 0.17f, cy - s * 0.42f)
                p.lineTo(cx + s * 0.47f, cy - s * 0.55f); p.lineTo(cx + s * 0.47f, cy + s * 0.28f)
                c.drawPath(p, ink)
            }
            Glyph.RADIO -> {
                r.set(cx - s * 0.6f, cy - s * 0.25f, cx + s * 0.6f, cy + s * 0.55f)
                c.drawRoundRect(r, s * 0.1f, s * 0.1f, ink)
                c.drawLine(cx - s * 0.4f, cy - s * 0.25f, cx + s * 0.3f, cy - s * 0.65f, ink)
                c.drawCircle(cx + s * 0.28f, cy + s * 0.15f, s * 0.15f, fill)
                c.drawLine(cx - s * 0.42f, cy + s * 0.05f, cx - s * 0.05f, cy + s * 0.05f, ink)
                c.drawLine(cx - s * 0.42f, cy + s * 0.27f, cx - s * 0.05f, cy + s * 0.27f, ink)
            }
            Glyph.APPS -> for (i in 0 until 3) for (j in 0 until 3) {
                c.drawCircle(cx + (i - 1) * s * 0.42f, cy + (j - 1) * s * 0.42f, s * 0.11f, fill)
            }
            Glyph.SETTINGS -> {
                c.drawCircle(cx, cy, s * 0.32f, ink)
                for (k in 0 until 8) {
                    val a = Math.toRadians(k * 45.0)
                    c.drawLine(cx + (s * 0.42f * Math.cos(a)).toFloat(), cy + (s * 0.42f * Math.sin(a)).toFloat(),
                        cx + (s * 0.6f * Math.cos(a)).toFloat(), cy + (s * 0.6f * Math.sin(a)).toFloat(), ink)
                }
            }
        }
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.action) {
            MotionEvent.ACTION_DOWN -> { pressedNow = true; invalidate() }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> { pressedNow = false; invalidate() }
        }
        return super.onTouchEvent(e)
    }
}
