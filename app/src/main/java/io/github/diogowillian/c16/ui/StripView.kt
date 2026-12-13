package io.github.diogowillian.c16.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Rect
import android.graphics.RectF
import android.view.View
import io.github.diogowillian.c16.lkd.ClipLibrary
import io.github.diogowillian.c16.lkd.LkdDecoder
import java.util.Random

/**
 * The rectangular band across the top: plays Carozerra clips (.lkd) with the
 * OEL look (crisp pixels, soft glow, scanlines) and advances them on its own.
 */
class StripView(context: Context) : View(context) {

    var mode = "seq"
    var intervalSec = 30
    var animatedOnly = true

    var clipName: String = ClipLibrary.TEST_CLIP
        private set
    private var frames: List<Bitmap> = emptyList()
    private var glow: List<Bitmap> = emptyList()
    private var frame = 0
    private var clipStarted = 0L
    private val random = Random()

    private val crisp = Paint().apply { isFilterBitmap = false }
    private val bloom = Paint(Paint.FILTER_BITMAP_FLAG).apply {
        xfermode = PorterDuffXfermode(PorterDuff.Mode.SCREEN); alpha = 170
    }
    private val scan = Paint().apply { color = 0x40000000 }
    private val frameStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeWidth = 3f; color = 0xFF1B2830.toInt()
    }
    private val dst = RectF()
    private val src = Rect()

    private val tick = object : Runnable {
        override fun run() {
            if (frames.isNotEmpty()) frame = (frame + 1) % frames.size
            val now = System.currentTimeMillis()
            if (mode != "fixed" && now - clipStarted > intervalSec * 1000L) advance()
            invalidate()
            postDelayed(this, 62L)  // ~16 fps, the original units' pace
        }
    }

    override fun onAttachedToWindow() { super.onAttachedToWindow(); post(tick) }
    override fun onDetachedFromWindow() { removeCallbacks(tick); super.onDetachedFromWindow() }

    fun pool(): List<String> =
        ClipLibrary.all.filter { !animatedOnly || "still" !in it }.ifEmpty { listOf(ClipLibrary.TEST_CLIP) }

    fun advance() {
        val p = pool()
        val next = when (mode) {
            "random" -> if (p.size == 1) p[0] else {
                var n: String
                do { n = p[random.nextInt(p.size)] } while (n == clipName)
                n
            }
            else -> p[(p.indexOf(clipName) + 1).mod(p.size)]
        }
        show(next)
    }

    fun show(name: String) {
        clipStarted = System.currentTimeMillis()
        val bytes = try {
            ClipLibrary.fileFor(name)?.readBytes()
                ?: context.assets.open("clips/$name").use { it.readBytes() }
        } catch (e: Exception) { null } ?: return
        val clip = try { LkdDecoder.decode(bytes, name) } catch (e: Exception) { return }
        frames.forEach { it.recycle() }; glow.forEach { it.recycle() }
        frames = clip.frames.map { Bitmap.createBitmap(it, clip.width, clip.height, Bitmap.Config.ARGB_8888) }
        glow = frames.map { Bitmap.createScaledBitmap(it, (clip.width / 4).coerceAtLeast(1), (clip.height / 4).coerceAtLeast(1), true) }
        clipName = name
        frame = 0
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        canvas.drawColor(0xFF000000.toInt())
        val f = frames.getOrNull(frame) ?: return
        // Fit the 4:1 clip inside the band, keeping its aspect, centred.
        val s = minOf(width / f.width.toFloat(), height / f.height.toFloat()) * 0.96f
        val w = f.width * s; val h = f.height * s
        dst.set((width - w) / 2, (height - h) / 2, (width + w) / 2, (height + h) / 2)
        canvas.drawBitmap(f, null, dst, crisp)
        glow.getOrNull(frame)?.let { canvas.drawBitmap(it, null, dst, bloom) }
        val step = (h / f.height).coerceAtLeast(2f)
        var y = dst.top
        while (y < dst.bottom) { canvas.drawRect(dst.left, y, dst.right, y + step * 0.28f, scan); y += step }
        canvas.drawRoundRect(dst.left - 6, dst.top - 6, dst.right + 6, dst.bottom + 6, 10f, 10f, frameStroke)
    }
}
