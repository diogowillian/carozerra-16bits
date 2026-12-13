package io.github.diogowillian.c16

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.os.Handler
import android.os.Looper
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/** The national-models list shipped in assets/veiculos/modelos.json. */
object Catalog {
    data class Model(val name: String, val body: String, val fromYear: Int, val toYear: Int, val engines: List<Double>)
    data class Brand(val name: String, val logo: String, val models: List<Model>)

    var brands: List<Brand> = emptyList(); private set
    var bodies: Map<String, String> = emptyMap(); private set

    fun load(ctx: Context) {
        if (brands.isNotEmpty()) return
        val json = JSONObject(ctx.assets.open("veiculos/modelos.json").bufferedReader().use { it.readText() })
        val b = json.getJSONObject("carrocerias")
        bodies = b.keys().asSequence().associateWith { b.getString(it) }
        val arr = json.getJSONArray("marcas")
        brands = (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            val ms = o.getJSONArray("modelos")
            Brand(o.getString("nome"), o.getString("logo"), (0 until ms.length()).map { j ->
                val m = ms.getJSONObject(j)
                val anos = m.getJSONArray("anos")
                val mot = m.getJSONArray("motores")
                Model(m.getString("nome"), m.getString("carroceria"), anos.getInt(0), anos.getInt(1),
                    (0 until mot.length()).map { mot.getDouble(it) })
            })
        }
    }
}

/** Body paint colours offered in the vehicle list. */
object Paints {
    data class Tinta(val name: String, val color: Int, val imagin: String)
    val all = listOf(
        Tinta("Branco", 0xFFF0F2F5.toInt(), "white"),
        Tinta("Prata", 0xFFAAB0B8.toInt(), "silver"),
        Tinta("Cinza", 0xFF6E747B.toInt(), "grey"),
        Tinta("Preto", 0xFF2A2C30.toInt(), "black"),
        Tinta("Vermelho", 0xFFC8181F.toInt(), "red"),
        Tinta("Vinho", 0xFF6E1420.toInt(), "dark-red"),
        Tinta("Azul", 0xFF1E50BE.toInt(), "blue"),
        Tinta("Azul-marinho", 0xFF17244A.toInt(), "dark-blue"),
        Tinta("Verde", 0xFF2E7D4F.toInt(), "green"),
        Tinta("Amarelo", 0xFFF0BE14.toInt(), "yellow"),
        Tinta("Laranja", 0xFFE8701E.toInt(), "orange"),
        Tinta("Bege", 0xFFC9B48E.toInt(), "beige"),
        Tinta("Marrom", 0xFF5C3A24.toInt(), "brown"),
    )
}

/**
 * Builds the car picture and fetches the brand emblem.
 * Priority for the car picture: the user's own photo, then IMAGIN.studio
 * (only with the user's own customer key), then our recolourable body-type art.
 */
class VehicleArt(private val ctx: Context, private val prefs: Prefs) {

    private val main = Handler(Looper.getMainLooper())

    /** Our art: body layer tinted (multiply) with the paint, detail layer on top. */
    fun silhouette(body: String, color: Int): Bitmap? = try {
        val opts = BitmapFactory.Options()
        val lat = ctx.assets.open("veiculos/${body}_lataria.png").use { BitmapFactory.decodeStream(it, null, opts) }
            ?: error("lataria")
        val det = ctx.assets.open("veiculos/${body}_detalhes.png").use { BitmapFactory.decodeStream(it, null, opts) }
            ?: error("detalhes")
        val out = Bitmap.createBitmap(lat.width, lat.height, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        c.drawBitmap(lat, 0f, 0f, Paint(Paint.FILTER_BITMAP_FLAG).apply {
            colorFilter = PorterDuffColorFilter(color, PorterDuff.Mode.MULTIPLY)
        })
        c.drawBitmap(det, 0f, 0f, Paint(Paint.FILTER_BITMAP_FLAG))
        lat.recycle(); det.recycle()
        out
    } catch (e: Exception) { null }

    /**
     * IMAGIN.studio image for the configured car. Their terms do not allow
     * storing their images, so this is kept in memory only and fetched again
     * on each launch.
     */
    fun imagin(done: (Bitmap?) -> Unit) {
        val key = prefs.imaginKey?.trim()
        if (key.isNullOrEmpty() || prefs.model.isEmpty()) { done(null); return }
        val url = "https://cdn.imagin.studio/getImage?customer=" + enc(key) +
            "&make=" + enc(slug(prefs.brand)) + "&modelFamily=" + enc(slug(prefs.model)) +
            (if (prefs.year > 0) "&modelYear=${prefs.year}" else "") +
            "&paintDescription=" + enc(prefs.paintImagin) + "&angle=" + enc(prefs.imaginAngle) +
            "&zoomtype=fullscreen"
        Thread {
            val bmp = fetch(url)?.let { BitmapFactory.decodeByteArray(it, 0, it.size) }
            main.post { done(bmp) }
        }.start()
    }

    /** Brand emblem from the car-logos-dataset CDN, saved once per brand. */
    fun emblem(done: (Bitmap?) -> Unit) {
        val logo = prefs.brandLogo
        val f = File(ctx.filesDir, EMBLEM)
        if (prefs.emblemFor == logo && f.isFile) { done(BitmapFactory.decodeFile(f.path)); return }
        if (logo.isEmpty()) { done(if (f.isFile) BitmapFactory.decodeFile(f.path) else null); return }
        Thread {
            val bytes = fetch("$LOGO_CDN/$logo.png")
            val bmp = bytes?.let { BitmapFactory.decodeByteArray(it, 0, it.size) }
            if (bmp != null) { f.writeBytes(bytes); prefs.emblemFor = logo }
            main.post { done(bmp ?: if (f.isFile) BitmapFactory.decodeFile(f.path) else null) }
        }.start()
    }

    private fun fetch(url: String): ByteArray? = try {
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 10000; c.readTimeout = 20000
        c.setRequestProperty("User-Agent", "Carozerra16bits")
        try { if (c.responseCode == 200) c.inputStream.use { it.readBytes() } else null } finally { c.disconnect() }
    } catch (e: Exception) { null }

    private fun enc(s: String) = URLEncoder.encode(s, "UTF-8")
    private fun slug(s: String) = s.lowercase().trim().replace(' ', '-')

    companion object {
        const val EMBLEM = "emblem.png"
        const val LOGO_CDN = "https://cdn.jsdelivr.net/gh/filippofilip95/car-logos-dataset@v2.8.0/logos/thumb"
    }
}
