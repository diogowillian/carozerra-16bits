package io.github.diogowillian.c16

import android.content.Context
import io.github.diogowillian.c16.obd.Fuel

/** Every setting, in one SharedPreferences file. */
class Prefs(ctx: Context) {
    private val p = ctx.getSharedPreferences("c16", Context.MODE_PRIVATE)

    var carName: String
        get() = p.getString("car_name", "Meu carro") ?: "Meu carro"
        set(v) = p.edit().putString("car_name", v).apply()

    var accent: Int
        get() = p.getInt("accent", ACCENTS[0])
        set(v) = p.edit().putInt("accent", v).apply()

    var obdAddress: String?
        get() = p.getString("obd_address", null)
        set(v) = p.edit().putString("obd_address", v).apply()

    var obdName: String?
        get() = p.getString("obd_name", null)
        set(v) = p.edit().putString("obd_name", v).apply()

    var fuel: Fuel
        get() = runCatching { Fuel.valueOf(p.getString("fuel", "") ?: "") }.getOrDefault(Fuel.GASOLINA_C)
        set(v) = p.edit().putString("fuel", v.name).apply()

    var displacementL: Double
        get() = p.getFloat("displacement", 1.6f).toDouble()
        set(v) = p.edit().putFloat("displacement", v.toFloat()).apply()

    var demo: Boolean
        get() = p.getBoolean("demo", false)
        set(v) = p.edit().putBoolean("demo", v).apply()

    /** "seq", "random" or "fixed". */
    var stripMode: String
        get() = p.getString("strip_mode", "seq") ?: "seq"
        set(v) = p.edit().putString("strip_mode", v).apply()

    var stripInterval: Int
        get() = p.getInt("strip_interval", 30)
        set(v) = p.edit().putInt("strip_interval", v).apply()

    var stripClip: String
        get() = p.getString("strip_clip", "") ?: ""
        set(v) = p.edit().putString("strip_clip", v).apply()

    // ---- vehicle chosen from the list
    var brand: String
        get() = p.getString("brand", "") ?: ""
        set(v) = p.edit().putString("brand", v).apply()
    var brandLogo: String
        get() = p.getString("brand_logo", "") ?: ""
        set(v) = p.edit().putString("brand_logo", v).apply()
    var model: String
        get() = p.getString("model", "") ?: ""
        set(v) = p.edit().putString("model", v).apply()
    var year: Int
        get() = p.getInt("year", 0)
        set(v) = p.edit().putInt("year", v).apply()
    var engine: Double
        get() = p.getFloat("engine", 0f).toDouble()
        set(v) = p.edit().putFloat("engine", v.toFloat()).apply()
    var body: String
        get() = p.getString("body", "hatch") ?: "hatch"
        set(v) = p.edit().putString("body", v).apply()
    var paintName: String
        get() = p.getString("paint_name", "Prata") ?: "Prata"
        set(v) = p.edit().putString("paint_name", v).apply()
    var paintColor: Int
        get() = p.getInt("paint_color", 0xFFAAB0B8.toInt())
        set(v) = p.edit().putInt("paint_color", v).apply()
    var paintImagin: String
        get() = p.getString("paint_imagin", "silver") ?: "silver"
        set(v) = p.edit().putString("paint_imagin", v).apply()
    /** Which brand the saved emblem.png belongs to. */
    var emblemFor: String
        get() = p.getString("emblem_for", "") ?: ""
        set(v) = p.edit().putString("emblem_for", v).apply()
    /** The user's own IMAGIN.studio customer key; empty = not used. */
    var imaginKey: String?
        get() = p.getString("imagin_key", null)
        set(v) = p.edit().putString("imagin_key", v).apply()
    var imaginAngle: String
        get() = p.getString("imagin_angle", "01") ?: "01"
        set(v) = p.edit().putString("imagin_angle", v).apply()
    /** "auto" = IMAGIN when a key is set, else our art; "photo" = user's own photo. */
    var carImageSource: String
        get() = p.getString("car_src", "auto") ?: "auto"
        set(v) = p.edit().putString("car_src", v).apply()

    /** Package chosen for a button slot ("nav", "phone", "music", "radio"). */
    fun appFor(slot: String): String? = p.getString("app_$slot", null)
    fun setAppFor(slot: String, pkg: String?) = p.edit().putString("app_$slot", pkg).apply()

    companion object {
        val ACCENTS = intArrayOf(
            0xFF12E0FF.toInt(), // ciano OEL
            0xFFFF3B4A.toInt(), // vermelho
            0xFF3DFF7A.toInt(), // verde
            0xFFFFB020.toInt(), // âmbar
            0xFFB07BFF.toInt(), // lilás
            0xFFF2F6FA.toInt(), // branco
        )
    }
}
