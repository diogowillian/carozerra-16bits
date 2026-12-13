package io.github.diogowillian.c16.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.view.MotionEvent
import android.view.View
import io.github.diogowillian.c16.obd.ObdData
import io.github.diogowillian.c16.obd.Trip

/**
 * Live vehicle data: two arc gauges (speed, RPM) and four tiles
 * (engine temp, battery, consumption, trouble codes). Tapping the
 * consumption tile or the codes tile calls back for their detail screens.
 */
class GaugePanel(context: Context) : View(context) {

    var accent = 0xFF12E0FF.toInt()
        set(v) { field = v; invalidate() }
    var data = ObdData()
        set(v) { field = v; invalidate() }
    var trip: Trip? = null
    var codes: Int? = null
        set(v) { field = v; invalidate() }
    var status = ""
        set(v) { field = v; invalidate() }

    var onTripTap: (() -> Unit)? = null
    var onCodesTap: (() -> Unit)? = null

    private val d = resources.displayMetrics.density
    private val track = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; color = 0xFF16222A.toInt() }
    private val arc = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND }
    private val big = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFFFFFF.toInt(); textAlign = Paint.Align.CENTER; typeface = Typeface.create("sans-serif-condensed", Typeface.BOLD) }
    private val small = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF8FA6B3.toInt(); textAlign = Paint.Align.CENTER }
    private val tileBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF0B1217.toInt() }
    private val tileLine = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; color = 0xFF1D2B34.toInt() }
    private val r = RectF()
    private val tiles = Array(4) { RectF() }

    override fun onDraw(c: Canvas) {
        val w = width.toFloat(); val h = height.toFloat()
        val gaugeH = h * 0.62f
        val gw = w / 2
        gauge(c, 0f, 0f, gw, gaugeH, data.speedKmh?.toFloat(), 220f, data.speedKmh?.toString() ?: "--", "km/h")
        gauge(c, gw, 0f, gw, gaugeH, data.rpm?.toFloat(), 8000f, data.rpm?.let { "%.1f".format(it / 1000f) } ?: "--", "x1000 rpm")

        // Tiles
        val ty = gaugeH + 6 * d
        val th = h - ty - 18 * d
        val tw = (w - 3 * 8 * d) / 4
        val km = data.kmL
        val cons = when {
            km != null -> "%.1f".format(km) to "km/l"
            data.lph != null -> "%.1f".format(data.lph) to "L/h parado"
            else -> "--" to "consumo"
        }
        val temp = data.coolantC
        val volt = data.voltage
        val items = listOf(
            Triple(temp?.toString() ?: "--", "°C motor", temp != null && temp >= 105),
            Triple(volt?.let { "%.1f".format(it) } ?: "--", "V bateria", volt != null && (volt < 11.8 || volt > 15.0)),
            Triple(cons.first, cons.second, false),
            Triple(codes?.let { if (it == 0) "OK" else it.toString() } ?: "?", if (codes == null) "toque: falhas" else "falhas", (codes ?: 0) > 0),
        )
        for (i in 0 until 4) {
            val x = i * (tw + 8 * d)
            tiles[i].set(x, ty, x + tw, ty + th)
            c.drawRoundRect(tiles[i], 12 * d, 12 * d, tileBg)
            tileLine.strokeWidth = 1.5f * d
            c.drawRoundRect(tiles[i], 12 * d, 12 * d, tileLine)
            val (value, label, alert) = items[i]
            big.textSize = th * 0.42f
            big.color = if (alert) 0xFFFF4D5A.toInt() else 0xFFFFFFFF.toInt()
            c.drawText(value, tiles[i].centerX(), ty + th * 0.55f, big)
            small.textSize = th * 0.17f
            c.drawText(label, tiles[i].centerX(), ty + th * 0.85f, small)
        }
        big.color = 0xFFFFFFFF.toInt()
        small.textSize = 12 * d
        small.textAlign = Paint.Align.RIGHT
        c.drawText(status, w, h - 3 * d, small)
        small.textAlign = Paint.Align.CENTER
    }

    private fun gauge(c: Canvas, x: Float, y: Float, w: Float, h: Float, v: Float?, max: Float, text: String, unit: String) {
        val size = minOf(w, h * 1.25f) * 0.86f
        val stroke = size * 0.07f
        val cx = x + w / 2; val cy = y + h * 0.58f
        r.set(cx - size / 2 + stroke, cy - size / 2 + stroke, cx + size / 2 - stroke, cy + size / 2 - stroke)
        track.strokeWidth = stroke; arc.strokeWidth = stroke
        c.drawArc(r, 150f, 240f, false, track)
        if (v != null) {
            arc.color = accent
            c.drawArc(r, 150f, 240f * (v / max).coerceIn(0f, 1f), false, arc)
        }
        big.textSize = size * 0.27f
        c.drawText(text, cx, cy + size * 0.08f, big)
        small.textSize = size * 0.09f
        c.drawText(unit, cx, cy + size * 0.22f, small)
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        if (e.action == MotionEvent.ACTION_UP) {
            when {
                tiles[2].contains(e.x, e.y) -> onTripTap?.invoke()
                tiles[3].contains(e.x, e.y) -> onCodesTap?.invoke()
            }
        }
        return true
    }
}
