package io.github.diogowillian.c16

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextClock
import android.widget.TextView
import android.widget.Toast
import io.github.diogowillian.c16.lkd.ClipDownloader
import io.github.diogowillian.c16.lkd.ClipImporter
import io.github.diogowillian.c16.lkd.ClipLibrary
import io.github.diogowillian.c16.obd.Dtc
import io.github.diogowillian.c16.obd.LinkState
import io.github.diogowillian.c16.obd.ObdLink
import io.github.diogowillian.c16.ui.AppDrawer
import io.github.diogowillian.c16.ui.CrystalButton
import io.github.diogowillian.c16.ui.GaugePanel
import io.github.diogowillian.c16.ui.Glyph
import io.github.diogowillian.c16.ui.StripView
import java.io.File

/**
 * The home screen: Carozerra band on top, the car and live OBD2 data in the
 * middle, crystal buttons along the bottom. Declared as a HOME activity, so
 * the head unit can use it as its launcher.
 */
class MainActivity : Activity() {

    private lateinit var prefs: Prefs
    private lateinit var strip: StripView
    private lateinit var stripStatus: TextView
    private lateinit var gauges: GaugePanel
    private lateinit var carImage: ImageView
    private lateinit var carHint: TextView
    private lateinit var emblem: ImageView
    private lateinit var modelName: TextView
    private lateinit var modelInfo: TextView
    private lateinit var credit: TextView
    private lateinit var art: VehicleArt
    private var lastLook = ""
    private val version by lazy { packageManager.getPackageInfo(packageName, 0).versionName ?: "" }
    private lateinit var carCard: FrameLayout
    private lateinit var drawer: AppDrawer
    private val buttons = ArrayList<CrystalButton>()
    private lateinit var link: ObdLink
    private var lastState = LinkState.OFF

    private val d by lazy { resources.displayMetrics.density }
    private fun dp(v: Int) = (v * d).toInt()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        prefs = Prefs(this)
        ClipLibrary.init(this)
        art = VehicleArt(this, prefs)

        val root = FrameLayout(this).apply {
            background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(0xFF05080B.toInt(), 0xFF0A1218.toInt(), 0xFF020304.toInt()))
        }
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(10), dp(8), dp(10), dp(8))
        }

        // ---- top: emblem | Carozerra band | model
        val top = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        emblem = ImageView(this).apply {
            scaleType = ImageView.ScaleType.FIT_CENTER
            setPadding(dp(4), dp(4), dp(8), dp(4))
            setOnClickListener { openSettings() }
        }
        top.addView(emblem, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 0.15f))
        val stripBox = FrameLayout(this)
        strip = StripView(this).apply { setOnClickListener { stripMenu() } }
        stripBox.addView(strip)
        stripStatus = TextView(this).apply {
            setTextColor(0xFFBFEFFF.toInt()); textSize = 12f; setShadowLayer(4f, 0f, 0f, Color.BLACK)
            setPadding(dp(8), 0, dp(8), dp(2))
        }
        stripBox.addView(stripStatus, FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM or Gravity.END))
        top.addView(stripBox, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 0.68f))
        val right = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
            setOnClickListener { openSettings() }
        }
        modelName = TextView(this).apply {
            setTextColor(Color.WHITE); textSize = 20f; typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER; maxLines = 2
        }
        modelInfo = TextView(this).apply { setTextColor(0xFF93A8B4.toInt()); textSize = 13f; gravity = Gravity.CENTER }
        val clock = TextClock(this).apply {
            format24Hour = "HH:mm"; format12Hour = "HH:mm"
            setTextColor(Color.WHITE); textSize = 16f; gravity = Gravity.CENTER
        }
        right.addView(modelName); right.addView(modelInfo); right.addView(clock)
        top.addView(right, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 0.17f))
        col.addView(top, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 0.24f))

        // ---- middle: car + gauges
        val mid = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        carCard = FrameLayout(this).apply { setOnClickListener { openSettings() } }
        carImage = ImageView(this).apply { scaleType = ImageView.ScaleType.FIT_CENTER; adjustViewBounds = false }
        carCard.addView(carImage, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT).apply {
            setMargins(dp(4), dp(4), dp(4), dp(14))
        })
        carHint = TextView(this).apply {
            text = "Toque aqui para escolher\no seu carro"
            setTextColor(0x99FFFFFF.toInt()); textSize = 15f; gravity = Gravity.CENTER
        }
        carCard.addView(carHint, FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER))
        credit = TextView(this).apply {
            setTextColor(0x88FFFFFF.toInt()); textSize = 11f
            setPadding(dp(8), 0, dp(8), dp(2))
        }
        carCard.addView(credit, FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM or Gravity.START))
        mid.addView(carCard, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 0.42f).apply { rightMargin = dp(10) })
        gauges = GaugePanel(this).apply {
            onTripTap = { showTrip() }
            onCodesTap = { showCodes() }
        }
        mid.addView(gauges, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 0.58f))
        col.addView(mid, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 0.54f).apply { topMargin = dp(8); bottomMargin = dp(8) })

        // ---- bottom: crystal buttons
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        listOf(
            Triple(Glyph.NAV, "Navegação", "nav"),
            Triple(Glyph.PHONE, "Telefone", "phone"),
            Triple(Glyph.MUSIC, "Música", "music"),
            Triple(Glyph.RADIO, "Rádio", "radio"),
            Triple(Glyph.APPS, "Apps", "apps"),
            Triple(Glyph.SETTINGS, "Ajustes", "settings"),
        ).forEach { (g, label, slot) ->
            val b = CrystalButton(this, g, label)
            b.setOnClickListener { press(slot, label) }
            b.setOnLongClickListener { if (slot in PICKABLE) pickApp(slot, label); true }
            buttons.add(b)
            row.addView(b, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f).apply {
                leftMargin = dp(4); rightMargin = dp(4)
            })
        }
        col.addView(row, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 0.22f))

        root.addView(col)
        drawer = AppDrawer(this)
        root.addView(drawer)
        setContentView(root)

        link = ObdLink(
            settings = { ObdLink.Settings(prefs.obdAddress, prefs.fuel, prefs.displacementL, prefs.demo) },
            onData = { data, trip -> gauges.data = data; gauges.trip = trip },
            onState = { s, detail -> onLinkState(s, detail) },
        )
        strip.show(prefs.stripClip.takeIf { it.isNotEmpty() } ?: ClipLibrary.TEST_CLIP)
    }

    override fun onResume() {
        super.onResume()
        applyLook()
        strip.mode = prefs.stripMode
        strip.intervalSec = prefs.stripInterval
        if (needsBtPermission()) {
            androidx.core.app.ActivityCompat.requestPermissions(this, arrayOf(PERM_BT_CONNECT), REQ_BT)
        } else link.start()
    }

    override fun onDestroy() {
        link.stop()
        super.onDestroy()
    }

    // A launcher never leaves on Back.
    @Deprecated("Deprecated in Java")
    override fun onBackPressed() { if (drawer.isShowing) drawer.hide() }

    private fun applyLook() {
        val a = prefs.accent
        buttons.forEach { it.accent = a }
        gauges.accent = a
        carCard.background = null
        modelName.text = prefs.model.ifEmpty { prefs.carName }
        modelInfo.text = listOfNotNull(
            prefs.brand.takeIf { it.isNotEmpty() },
            prefs.engine.takeIf { it > 0 }?.let { "%.1f".format(it) },
            prefs.year.takeIf { it > 0 }?.toString(),
        ).joinToString(" · ")
        // Reload pictures only when the vehicle setup changed.
        val look = listOf(prefs.brandLogo, prefs.model, prefs.year, prefs.body, prefs.paintColor,
            prefs.paintImagin, prefs.imaginKey, prefs.imaginAngle, prefs.carImageSource,
            File(filesDir, CAR_IMAGE).lastModified()).joinToString("|")
        if (look == lastLook) return
        lastLook = look
        art.emblem { emblem.setImageBitmap(it) }
        val photo = File(filesDir, CAR_IMAGE)
        if (prefs.carImageSource == "photo" && photo.isFile) {
            showCar(BitmapFactory.decodeFile(photo.path), ""); return
        }
        showCar(if (prefs.model.isEmpty()) null else art.silhouette(prefs.body, prefs.paintColor), "")
        art.imagin { bmp -> if (bmp != null) showCar(bmp, "Imagem: IMAGIN.studio") }
    }

    private fun showCar(bmp: android.graphics.Bitmap?, creditText: String) {
        carImage.setImageBitmap(bmp)
        carHint.visibility = if (bmp == null) View.VISIBLE else View.GONE
        credit.text = creditText
    }

    private fun onLinkState(s: LinkState, detail: String?) {
        lastState = s
        gauges.status = s.label + (detail?.let { " · $it" } ?: "") +
            (if (s == LinkState.LIVE || s == LinkState.DEMO) " · ${prefs.fuel.label}" else "") + " · v$version"
        if (s == LinkState.LIVE && gauges.codes == null) link.readCodes { gauges.codes = it?.size }
        if (s == LinkState.DEMO) gauges.codes = 0
    }

    // ---- buttons -------------------------------------------------------------------

    private fun press(slot: String, label: String) {
        when (slot) {
            "apps" -> { drawer.show(); return }
            "settings" -> { openSettings(); return }
        }
        prefs.appFor(slot)?.let { if (AppDrawer.launch(this, it)) return }
        val ok = when (slot) {
            "nav" -> NAV_DEFAULTS.any { AppDrawer.launch(this, it) } ||
                start(Intent(Intent.ACTION_VIEW, android.net.Uri.parse("geo:0,0?q=")))
            "phone" -> start(Intent(Intent.ACTION_DIAL))
            "music" -> start(Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_MUSIC))
            else -> false
        }
        if (!ok) pickApp(slot, label)
    }

    private fun start(i: Intent): Boolean = try {
        startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); true
    } catch (e: Exception) { false }

    private fun pickApp(slot: String, label: String) {
        Toast.makeText(this, "Escolha o app para o botão $label (segure o botão para trocar depois)", Toast.LENGTH_LONG).show()
        drawer.show(label) { pkg -> prefs.setAppFor(slot, pkg); AppDrawer.launch(this, pkg) }
    }

    private fun openSettings() = startActivity(Intent(this, SettingsActivity::class.java))

    // ---- strip menu ----------------------------------------------------------------

    private fun stripMenu() {
        val items = arrayOf(
            "Modo: um a um", "Modo: aleatório", "Modo: fixo (escolher clipe)",
            "Trocar a cada… (agora ${prefs.stripInterval} s)",
            "Baixar clipes do repositório", "Importar clipes de USB / HD externo",
        )
        AlertDialog.Builder(this)
            .setTitle("Animações Carozerra · ${ClipLibrary.installedCount} clipes")
            .setItems(items) { _, which ->
                when (which) {
                    0 -> setMode("seq")
                    1 -> setMode("random")
                    2 -> pickClip()
                    3 -> pickInterval()
                    4 -> download()
                    5 -> importClips()
                }
            }.show()
    }

    private fun setMode(m: String) { prefs.stripMode = m; strip.mode = m; strip.advance() }

    private fun pickClip() {
        val all = ClipLibrary.all
        AlertDialog.Builder(this).setTitle("Clipe fixo")
            .setItems(all.toTypedArray()) { _, i ->
                prefs.stripMode = "fixed"; strip.mode = "fixed"
                prefs.stripClip = all[i]; strip.show(all[i])
            }.show()
    }

    private fun pickInterval() {
        val opts = intArrayOf(15, 30, 60, 120, 300)
        AlertDialog.Builder(this).setTitle("Trocar de clipe a cada")
            .setItems(opts.map { if (it < 60) "$it segundos" else "${it / 60} min" }.toTypedArray()) { _, i ->
                prefs.stripInterval = opts[i]; strip.intervalSec = opts[i]
            }.show()
    }

    private val downloader by lazy { ClipDownloader(this) }
    private val importer by lazy { ClipImporter(this) }

    private fun download() {
        stripStatus.text = "Conectando ao GitHub…"
        downloader.start(
            onProgress = { done, total, failed ->
                stripStatus.text = "Baixando $done de $total" + if (failed > 0) " ($failed com erro)" else ""
            },
            onDone = { failed ->
                stripStatus.text = if (failed == 0) "${ClipLibrary.installedCount} clipes prontos"
                else "$failed arquivos falharam: confira a internet"
                strip.advance()
            },
        )
    }

    private fun importClips() {
        try {
            @Suppress("DEPRECATION")
            startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT_TREE), REQ_TREE)
            stripStatus.text = "Escolha a pasta do pendrive/HD com os .lkd"
        } catch (e: android.content.ActivityNotFoundException) {
            if (androidx.core.content.ContextCompat.checkSelfPermission(this, android.Manifest.permission.READ_EXTERNAL_STORAGE) !=
                PackageManager.PERMISSION_GRANTED
            ) androidx.core.app.ActivityCompat.requestPermissions(this, arrayOf(android.Manifest.permission.READ_EXTERNAL_STORAGE), REQ_STORAGE)
            else scanMounted()
        }
    }

    private fun scanMounted() {
        stripStatus.text = "Procurando nos discos conectados…"
        importer.fromMountedVolumes({ stripStatus.text = it }, ::importDone)
    }

    private fun importDone(r: ClipImporter.Result) {
        stripStatus.text = if (r.installed == 0) "Nenhum .lkd válido encontrado"
        else "${r.installed} clipe(s) instalado(s)" + if (r.skipped > 0) ", ${r.skipped} inválido(s)" else ""
        if (r.installed > 0) strip.advance()
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        @Suppress("DEPRECATION")
        super.onActivityResult(requestCode, resultCode, data)
        val uri = data?.data
        if (requestCode == REQ_TREE && resultCode == RESULT_OK && uri != null) {
            stripStatus.text = "Lendo a pasta…"
            importer.fromTree(uri, { stripStatus.text = it }, ::importDone)
        }
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        val granted = grantResults.firstOrNull() == PackageManager.PERMISSION_GRANTED
        when (requestCode) {
            REQ_BT -> if (granted) link.start() else gauges.status = "Sem permissão de Bluetooth"
            REQ_STORAGE -> if (granted) scanMounted() else stripStatus.text = "Sem permissão para ler o disco"
        }
    }

    private fun needsBtPermission(): Boolean =
        Build.VERSION.SDK_INT >= 31 && !prefs.demo && prefs.obdAddress != null &&
            androidx.core.content.ContextCompat.checkSelfPermission(this, PERM_BT_CONNECT) != PackageManager.PERMISSION_GRANTED

    // ---- OBD detail screens --------------------------------------------------------------

    private fun showTrip() {
        val t = gauges.trip
        val msg = if (t == null) "Ainda sem dados do OBD2." else buildString {
            append("Distância: %.1f km\n".format(t.distanceKm))
            append("Combustível gasto: %.2f L\n".format(t.fuelL))
            append("Média: ").append(t.averageKmL?.let { "%.1f km/l".format(it) } ?: "--").append('\n')
            append("Tempo: %d min\n\n".format((t.seconds / 60).toInt()))
            append("Combustível configurado: ${prefs.fuel.label}\n")
            append(when (gauges.data.usingMaf) {
                true -> "Cálculo pelo sensor de fluxo de ar (MAF)."
                false -> "Seu carro não informa o MAF: cálculo estimado pela pressão do coletor (MAP) e cilindrada de %.1f L.".format(prefs.displacementL)
                null -> ""
            })
            append("\nEstimativa com margem de cerca de 10%.")
        }
        AlertDialog.Builder(this).setTitle("Viagem e consumo").setMessage(msg)
            .setPositiveButton("Fechar", null)
            .setNeutralButton("Zerar viagem") { _, _ -> t?.reset() }
            .show()
    }

    private fun showCodes() {
        if (lastState == LinkState.DEMO) {
            AlertDialog.Builder(this).setTitle("Códigos de falha")
                .setMessage("Modo demonstração: conecte o adaptador OBD2 para ler os códigos reais.")
                .setPositiveButton("OK", null).show(); return
        }
        if (lastState != LinkState.LIVE) {
            Toast.makeText(this, "Conecte o OBD2 primeiro (Ajustes)", Toast.LENGTH_LONG).show(); return
        }
        Toast.makeText(this, "Lendo códigos de falha…", Toast.LENGTH_SHORT).show()
        link.readCodes { codes ->
            gauges.codes = codes?.size
            val msg = when {
                codes == null -> "O carro não respondeu. Tente de novo com a ignição ligada."
                codes.isEmpty() -> "Nenhum código de falha registrado."
                else -> codes.joinToString("\n\n") { "$it\n${Dtc.describe(it)}" }
            }
            val b = AlertDialog.Builder(this).setTitle("Códigos de falha").setMessage(msg)
                .setPositiveButton("Fechar", null)
            if (!codes.isNullOrEmpty()) b.setNeutralButton("Apagar códigos") { _, _ -> confirmClear() }
            b.show()
        }
    }

    private fun confirmClear() {
        val speed = gauges.data.speedKmh
        if (speed == null || speed > 0) {
            AlertDialog.Builder(this).setTitle("Carro em movimento")
                .setMessage("Por segurança, os códigos só podem ser apagados com o carro parado.")
                .setPositiveButton("OK", null).show(); return
        }
        AlertDialog.Builder(this).setTitle("Apagar códigos de falha?")
            .setMessage("Isso apaga os códigos e apaga a luz de injeção. Se o defeito continuar, ela volta a acender. " +
                "Os testes de prontidão (usados em inspeção) também são zerados.")
            .setPositiveButton("Apagar") { _, _ ->
                link.clearCodes { ok ->
                    Toast.makeText(this, if (ok) "Códigos apagados" else "O carro não confirmou", Toast.LENGTH_LONG).show()
                    if (ok) gauges.codes = 0
                }
            }
            .setNegativeButton("Cancelar", null).show()
    }

    companion object {
        const val CAR_IMAGE = "car.png"
        private const val REQ_TREE = 51
        private const val REQ_STORAGE = 52
        private const val REQ_BT = 53
        private const val PERM_BT_CONNECT = "android.permission.BLUETOOTH_CONNECT"
        private val PICKABLE = setOf("nav", "phone", "music", "radio")
        private val NAV_DEFAULTS = listOf("com.waze", "com.google.android.apps.maps")
    }
}
