package io.github.diogowillian.c16

import android.annotation.SuppressLint
import android.app.Activity
import android.app.AlertDialog
import android.bluetooth.BluetoothAdapter
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import io.github.diogowillian.c16.obd.Fuel
import java.io.File

/** Vehicle, OBD2 and launcher settings, laid out in code (no XML layouts). */
class SettingsActivity : Activity() {

    private lateinit var prefs: Prefs
    private lateinit var list: LinearLayout
    private val d by lazy { resources.displayMetrics.density }
    private fun dp(v: Int) = (v * d).toInt()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = Prefs(this)
        list = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(24), dp(16), dp(24), dp(32))
        }
        // Opaque backgrounds: some head units do not clear the window between
        // frames, which left old text painted under the new (overlapping text bug).
        list.setBackgroundColor(BG)
        setContentView(ScrollView(this).apply {
            setBackgroundColor(BG); isFillViewport = true
            addView(list, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        })
        Catalog.load(this)
        build()
    }

    private fun build() {
        list.removeAllViews()
        title("Ajustes")

        section("Veículo")
        row("Marca e modelo", if (prefs.model.isEmpty()) "Toque para escolher na lista de carros nacionais"
            else listOf(prefs.brand, prefs.model, prefs.year.takeIf { it > 0 }?.toString(),
                prefs.engine.takeIf { it > 0 }?.let { "%.1f".format(it) }).filterNotNull().joinToString(" · ")) { pickBrand() }
        row("Cor da lataria", prefs.paintName) { pickPaint() }
        row("Imagem do carro", when {
            prefs.carImageSource == "photo" -> "Foto própria (pendrive/memória) · toque para trocar"
            !prefs.imaginKey.isNullOrBlank() -> "Imagem real do IMAGIN.studio (com a sua chave)"
            else -> "Ilustração da carroceria (${Catalog.bodies[prefs.body] ?: prefs.body}) na cor escolhida"
        }) { pickImageSource() }
        row("Chave IMAGIN.studio", if (prefs.imaginKey.isNullOrBlank()) "Não configurada · imagens reais do modelo, serviço pago"
            else "Configurada") { editImaginKey() }
        row("Nome exibido", prefs.carName + " · usado quando nenhum modelo foi escolhido") { editName() }
        row("Cor de destaque", "Botões, ponteiros e brilho") { pickAccent() }

        section("OBD2 (ELM327 Bluetooth)")
        row("Adaptador", prefs.obdName ?: "Nenhum: pareie o ELM327 no Bluetooth da central e toque aqui") { pickAdapter() }
        row("Combustível", prefs.fuel.label + " · usado no cálculo de km/l") { pickFuel() }
        row("Cilindrada", "%.1f L · usada quando o carro não tem sensor MAF".format(prefs.displacementL)) { editDisplacement() }
        row("Modo demonstração", if (prefs.demo) "LIGADO: dados simulados" else "Desligado") {
            prefs.demo = !prefs.demo; build()
        }

        section("Tela inicial")
        row("Usar como tela inicial da central", "Abre o ajuste do Android para escolher o launcher") {
            val i = Intent(Settings.ACTION_HOME_SETTINGS)
            try { startActivity(i) } catch (e: Exception) { startActivity(Intent(Settings.ACTION_SETTINGS)) }
        }
        row("Botões", "Segure Navegação, Telefone, Música ou Rádio na tela inicial para escolher o app de cada um") {}

        section("Sobre")
        row("Carozerra 16bits", "Versão ${packageManager.getPackageInfo(packageName, 0).versionName}\n" +
            "Animações: arquivos .lkd decodificados com o código do projeto Carozerra (licença MIT).\n" +
            "Emblemas: car-logos-dataset (marcas pertencem aos seus donos, uso só para identificação).\n" +
            "Imagens reais de carros: IMAGIN.studio, quando você usa a sua própria chave.") {}
    }

    // ---- vehicle ---------------------------------------------------------------------

    private fun editName() {
        val e = EditText(this).apply { setText(prefs.carName); setSingleLine() }
        AlertDialog.Builder(this).setTitle("Nome do carro").setView(e)
            .setPositiveButton("Salvar") { _, _ -> prefs.carName = e.text.toString().trim().ifEmpty { "Meu carro" }; build() }
            .setNegativeButton("Cancelar", null).show()
    }

    private fun pickImage() {
        val i = Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("image/*")
        try {
            @Suppress("DEPRECATION") startActivityForResult(i, REQ_IMAGE)
        } catch (e: Exception) {
            @Suppress("DEPRECATION")
            startActivityForResult(Intent(Intent.ACTION_GET_CONTENT).setType("image/*"), REQ_IMAGE)
        }
    }

    /** Copies the chosen picture, scaled down to at most 1280 px, into app storage. */
    private fun saveImage(uri: Uri) {
        try {
            val bytes = contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: return
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
            var sample = 1
            while (bounds.outWidth / sample > 1280 || bounds.outHeight / sample > 1280) sample *= 2
            val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = sample })
                ?: throw IllegalArgumentException("não é uma imagem")
            File(filesDir, MainActivity.CAR_IMAGE).outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
            Toast.makeText(this, "Imagem do carro salva", Toast.LENGTH_SHORT).show()
        } catch (e: Exception) {
            Toast.makeText(this, "Não foi possível abrir essa imagem", Toast.LENGTH_LONG).show()
        }
        build()
    }

    private fun pickBrand() {
        val brands = Catalog.brands
        val labels = brands.map { it.name } + "Outra marca ou modelo…"
        AlertDialog.Builder(this).setTitle("Marca")
            .setItems(labels.toTypedArray()) { _, i ->
                if (i == brands.size) customModel() else pickModel(brands[i])
            }.show()
    }

    private fun pickModel(b: Catalog.Brand) {
        AlertDialog.Builder(this).setTitle(b.name)
            .setItems(b.models.map { "${it.name}  (${Catalog.bodies[it.body] ?: it.body})" }.toTypedArray()) { _, i ->
                val m = b.models[i]
                prefs.brand = b.name; prefs.brandLogo = b.logo
                prefs.model = m.name; prefs.body = m.body
                pickYear(m)
            }.show()
    }

    private fun pickYear(m: Catalog.Model) {
        val years = (m.toYear downTo m.fromYear).toList()
        AlertDialog.Builder(this).setTitle("Ano do ${m.name}")
            .setItems(years.map { it.toString() }.toTypedArray()) { _, i ->
                prefs.year = years[i]
                pickEngine(m)
            }.show()
    }

    private fun pickEngine(m: Catalog.Model) {
        AlertDialog.Builder(this).setTitle("Motor")
            .setItems(m.engines.map { "%.1f".format(it) }.toTypedArray()) { _, i ->
                prefs.engine = m.engines[i]
                prefs.displacementL = m.engines[i]   // used by the km/l estimate
                pickPaint()
            }.show()
    }

    private fun customModel() {
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(20), dp(8), dp(20), 0) }
        val brand = EditText(this).apply { hint = "Marca (ex.: Peugeot)"; setSingleLine() }
        val model = EditText(this).apply { hint = "Modelo (ex.: 208)"; setSingleLine() }
        box.addView(brand); box.addView(model)
        AlertDialog.Builder(this).setTitle("Outro veículo").setView(box)
            .setPositiveButton("Próximo") { _, _ ->
                val b = brand.text.toString().trim(); val m = model.text.toString().trim()
                if (b.isEmpty() || m.isEmpty()) { toast("Preencha marca e modelo"); return@setPositiveButton }
                prefs.brand = b; prefs.brandLogo = b.lowercase().replace(' ', '-')
                prefs.model = m; prefs.year = 0; prefs.engine = 0.0
                val keys = Catalog.bodies.keys.toList()
                AlertDialog.Builder(this).setTitle("Tipo de carroceria")
                    .setItems(keys.map { Catalog.bodies[it] }.toTypedArray()) { _, i ->
                        prefs.body = keys[i]; pickPaint()
                    }.show()
            }.setNegativeButton("Cancelar", null).show()
    }

    private fun pickPaint() {
        val paints = Paints.all
        AlertDialog.Builder(this).setTitle("Cor da lataria")
            .setItems(paints.map { it.name }.toTypedArray()) { _, i ->
                prefs.paintName = paints[i].name; prefs.paintColor = paints[i].color; prefs.paintImagin = paints[i].imagin
                build()
            }.setOnCancelListener { build() }.show()
    }

    private fun pickImageSource() {
        val opts = arrayOf("Automático (IMAGIN com chave, senão ilustração)", "Foto do meu carro (pendrive ou memória)")
        AlertDialog.Builder(this).setTitle("Imagem do carro")
            .setItems(opts) { _, i ->
                if (i == 0) { prefs.carImageSource = "auto"; build() } else { prefs.carImageSource = "photo"; pickImage() }
            }.show()
    }

    private fun editImaginKey() {
        val e = EditText(this).apply { setText(prefs.imaginKey ?: ""); setSingleLine(); hint = "chave de cliente" }
        AlertDialog.Builder(this).setTitle("Chave IMAGIN.studio")
            .setMessage("Imagens reais do modelo na cor escolhida, fornecidas pelo IMAGIN.studio. " +
                "É um serviço pago: peça a sua chave em service@imagin.studio. " +
                "As imagens são deles e não ficam salvas na central; com internet, o app as busca ao abrir.")
            .setView(e)
            .setPositiveButton("Salvar") { _, _ -> prefs.imaginKey = e.text.toString().trim().ifEmpty { null }; build() }
            .setNeutralButton("Remover") { _, _ -> prefs.imaginKey = null; build() }
            .setNegativeButton("Cancelar", null).show()
    }

    private fun pickAccent() {
        val names = arrayOf("Ciano", "Vermelho", "Verde", "Âmbar", "Lilás", "Branco")
        AlertDialog.Builder(this).setTitle("Cor de destaque")
            .setItems(names) { _, i -> prefs.accent = Prefs.ACCENTS[i]; build() }.show()
    }

    // ---- OBD2 ------------------------------------------------------------------------

    @SuppressLint("MissingPermission")
    private fun pickAdapter() {
        if (Build.VERSION.SDK_INT >= 31 &&
            ContextCompat.checkSelfPermission(this, PERM_BT_CONNECT) != PackageManager.PERMISSION_GRANTED
        ) {
            ActivityCompat.requestPermissions(this, arrayOf(PERM_BT_CONNECT), REQ_BT); return
        }
        val bt = BluetoothAdapter.getDefaultAdapter()
        if (bt == null) { toast("Este aparelho não tem Bluetooth"); return }
        if (!bt.isEnabled) { toast("Ligue o Bluetooth da central primeiro"); return }
        val devices = bt.bondedDevices.toList()
        if (devices.isEmpty()) {
            AlertDialog.Builder(this).setTitle("Nenhum aparelho pareado")
                .setMessage("Ligue a ignição com o ELM327 conectado na tomada OBD2, abra o Bluetooth da central e pareie o adaptador (senha comum: 1234 ou 0000). Depois volte aqui.")
                .setPositiveButton("Abrir Bluetooth") { _, _ -> startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS)) }
                .setNegativeButton("Fechar", null).show()
            return
        }
        val labels = devices.map { (it.name ?: "Sem nome") + "\n" + it.address }.toTypedArray()
        AlertDialog.Builder(this).setTitle("Escolha o adaptador OBD2")
            .setItems(labels) { _, i ->
                prefs.obdAddress = devices[i].address
                prefs.obdName = devices[i].name ?: devices[i].address
                prefs.demo = false
                build()
            }.show()
    }

    private fun pickFuel() {
        val fuels = Fuel.values()
        AlertDialog.Builder(this).setTitle("Combustível")
            .setItems(fuels.map { it.label }.toTypedArray()) { _, i -> prefs.fuel = fuels[i]; build() }.show()
    }

    private fun editDisplacement() {
        val e = EditText(this).apply {
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
            setText("%.1f".format(prefs.displacementL).replace(',', '.'))
        }
        AlertDialog.Builder(this).setTitle("Cilindrada do motor (litros)").setView(e)
            .setPositiveButton("Salvar") { _, _ ->
                val v = e.text.toString().replace(',', '.').toDoubleOrNull()
                if (v != null && v in 0.6..8.0) prefs.displacementL = v else toast("Valor inválido (ex.: 1.6)")
                build()
            }.setNegativeButton("Cancelar", null).show()
    }

    // ---- plumbing ----------------------------------------------------------------------

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        @Suppress("DEPRECATION")
        super.onActivityResult(requestCode, resultCode, data)
        val uri = data?.data
        if (requestCode == REQ_IMAGE && resultCode == RESULT_OK && uri != null) saveImage(uri)
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        if (requestCode == REQ_BT) {
            if (grantResults.firstOrNull() == PackageManager.PERMISSION_GRANTED) pickAdapter()
            else toast("Sem permissão de Bluetooth não dá para conectar ao OBD2")
        }
    }

    private fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_LONG).show()

    private fun title(t: String) = list.addView(TextView(this).apply {
        text = t; textSize = 28f; typeface = Typeface.DEFAULT_BOLD; setTextColor(Color.WHITE)
        setPadding(0, 0, 0, dp(8))
    })

    private fun section(t: String) = list.addView(TextView(this).apply {
        text = t; textSize = 14f; typeface = Typeface.DEFAULT_BOLD
        setTextColor(prefs.accent); setPadding(0, dp(18), 0, dp(6))
    })

    private fun row(label: String, value: String, onClick: () -> Unit) {
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(12), dp(16), dp(12))
            background = GradientDrawable().apply { setColor(0xFF0D161C.toInt()); cornerRadius = 12 * d }
            minimumHeight = dp(56)
            setOnClickListener { onClick() }
        }
        box.addView(TextView(this).apply { text = label; textSize = 17f; setTextColor(Color.WHITE) })
        box.addView(TextView(this).apply { text = value; textSize = 14f; setTextColor(0xFF93A8B4.toInt()) })
        list.addView(box, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            bottomMargin = dp(8)
        })
    }

    companion object {
        private const val REQ_IMAGE = 61
        private const val REQ_BT = 62
        private const val PERM_BT_CONNECT = "android.permission.BLUETOOTH_CONNECT"
        private const val BG = 0xFF070C10.toInt()
    }
}
