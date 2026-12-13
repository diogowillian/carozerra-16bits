package io.github.diogowillian.c16.obd

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothSocket
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import java.io.InputStream
import java.io.OutputStream
import java.util.UUID

/** One snapshot of everything the screen shows. Null = not available (yet). */
data class ObdData(
    val speedKmh: Int? = null,
    val rpm: Int? = null,
    val coolantC: Int? = null,
    val voltage: Double? = null,
    val lph: Double? = null,
    val kmL: Double? = null,
    val loadPct: Double? = null,
    val usingMaf: Boolean? = null,
)

enum class LinkState(val label: String) {
    OFF("OBD2 desligado"),
    CONNECTING("Conectando ao OBD2…"),
    INITIALIZING("Iniciando o adaptador…"),
    LIVE("OBD2 conectado"),
    DEMO("Modo demonstração"),
    ERROR("OBD2 sem resposta"),
}

/**
 * Talks to an ELM327 over classic Bluetooth (SPP), polls the live PIDs on a
 * background thread and posts snapshots to the main thread. Reconnects on its
 * own after a drop. One command at a time: the ELM327 is strictly half-duplex.
 */
class ObdLink(
    private val settings: () -> Settings,
    private val onData: (ObdData, Trip) -> Unit,
    private val onState: (LinkState, String?) -> Unit,
) {
    data class Settings(val address: String?, val fuel: Fuel, val displacementL: Double, val demo: Boolean)

    private val main = Handler(Looper.getMainLooper())
    @Volatile private var running = false
    @Volatile private var socket: BluetoothSocket? = null
    private var thread: Thread? = null
    val trip = Trip()
    private val lock = Object()

    fun start() {
        if (running) return
        running = true
        thread = Thread(::loop, "obd").also { it.start() }
    }

    fun stop() {
        running = false
        closeSocket()
        thread?.interrupt()
        thread = null
    }

    // ---- trouble codes (called from the UI; runs on its own thread) ----------

    fun readCodes(done: (List<String>?) -> Unit) = Thread {
        val r = command("03", 5000)
        val codes = r?.let { ObdParser.troubleCodes(it) }
        main.post { done(codes) }
    }.start()

    fun clearCodes(done: (Boolean) -> Unit) = Thread {
        val r = command("04", 5000)
        val ok = r != null && "44" in r.replace(" ", "")
        main.post { done(ok) }
    }.start()

    // ---- loop -----------------------------------------------------------------

    private fun loop() {
        while (running) {
            val s = settings()
            if (s.demo) { demo(s); continue }
            if (s.address.isNullOrEmpty()) { post(LinkState.OFF, "Escolha o adaptador nas Configurações"); sleep(2000); continue }
            try {
                post(LinkState.CONNECTING, null)
                connect(s.address)
                post(LinkState.INITIALIZING, null)
                initElm()
                post(LinkState.LIVE, null)
                poll()
            } catch (e: Throwable) {
                android.util.Log.w("ObdLink", "link dropped", e)
                post(LinkState.ERROR, e.message)
            } finally {
                closeSocket()
            }
            sleep(5000)  // then try again
        }
    }

    @SuppressLint("MissingPermission")
    private fun connect(address: String) {
        val adapter = BluetoothAdapter.getDefaultAdapter() ?: error("Este aparelho não tem Bluetooth")
        if (!adapter.isEnabled) error("Bluetooth desligado")
        val dev: BluetoothDevice = adapter.getRemoteDevice(address)
        adapter.cancelDiscovery()
        val sock = try {
            dev.createRfcommSocketToServiceRecord(SPP).also { it.connect() }
        } catch (e: Exception) {
            // Many cheap ELM327 clones only answer on RFCOMM channel 1.
            val m = dev.javaClass.getMethod("createRfcommSocket", Int::class.javaPrimitiveType)
            (m.invoke(dev, 1) as BluetoothSocket).also { it.connect() }
        }
        socket = sock
    }

    private fun initElm() {
        command("ATZ", 3000)          // reset
        sleep(500)
        for (c in listOf("ATE0", "ATL0", "ATS0", "ATH0", "ATAT1", "ATSP0")) command(c, 2000)
        // First real request makes the adapter search for the protocol.
        val r = command("0100", 10000) ?: error("O carro não respondeu (ignição ligada?)")
        if (ObdParser.isNoData(r) && "41" !in r) error("O carro não respondeu (ignição ligada?)")
    }

    private fun poll() {
        var hasMaf: Boolean? = null
        var cycle = 0
        var last = SystemClock.elapsedRealtime()
        var data = ObdData()
        while (running) {
            val speed = command("010D")?.let(ObdParser::speedKmh)
            val rpm = command("010C")?.let(ObdParser::rpm)
            if (speed == null && rpm == null) {
                // Two misses in a row means the car went quiet (ignition off) or the link died.
                if (command("010D")?.let(ObdParser::speedKmh) == null) error("Sem dados do carro")
            }
            var coolant = data.coolantC; var volts = data.voltage; var load = data.loadPct
            if (cycle % 5 == 0) {
                coolant = command("0105")?.let(ObdParser::coolantC) ?: coolant
                volts = command("ATRV")?.let(ObdParser::voltage) ?: volts
                load = command("0104")?.let(ObdParser::engineLoadPct) ?: load
            }
            // Air mass: MAF sensor when the car has one, speed-density otherwise.
            val s = settings()
            var maf: Double? = null
            if (hasMaf != false) {
                maf = command("0110")?.let(ObdParser::mafGs)
                if (hasMaf == null) hasMaf = maf != null
            }
            if (hasMaf == false && rpm != null) {
                val map = command("010B")?.let(ObdParser::mapKpa)
                val iat = command("010F")?.let(ObdParser::intakeAirC) ?: 25
                if (map != null) maf = FuelCalc.mafFromMap(rpm, map, iat, s.displacementL)
            }
            val lph = maf?.let { FuelCalc.litersPerHour(it, s.fuel) }
            val now = SystemClock.elapsedRealtime()
            trip.add(speed ?: 0, lph, (now - last) / 1000.0)
            last = now
            data = ObdData(
                speedKmh = speed, rpm = rpm, coolantC = coolant, voltage = volts,
                lph = lph, kmL = if (speed != null && lph != null) FuelCalc.kmPerLiter(speed, lph) else null,
                loadPct = load, usingMaf = hasMaf,
            )
            val d = data
            main.post { onData(d, trip) }
            cycle++
        }
    }

    /** Clearly fake data so the screen can be tried without a car. */
    private fun demo(s: Settings) {
        post(LinkState.DEMO, null)
        var last = SystemClock.elapsedRealtime()
        while (running && settings().demo) {
            val t = SystemClock.elapsedRealtime() / 1000.0
            val speed = (55 + 45 * Math.sin(t / 9)).toInt().coerceAtLeast(0)
            val rpm = (900 + speed * 32 + 300 * Math.sin(t * 1.7)).toInt()
            val maf = 2.5 + speed * 0.12 + 2 * Math.max(0.0, Math.sin(t / 3))
            val lph = FuelCalc.litersPerHour(maf, settings().fuel)
            val now = SystemClock.elapsedRealtime()
            trip.add(speed, lph, (now - last) / 1000.0); last = now
            val d = ObdData(speed, rpm, 89 + (2 * Math.sin(t / 20)).toInt(), 13.9 + 0.2 * Math.sin(t / 7),
                lph, FuelCalc.kmPerLiter(speed, lph), 35.0, true)
            main.post { onData(d, trip) }
            sleep(250)
        }
    }

    // ---- ELM327 I/O ---------------------------------------------------------------

    /** Sends one command and returns everything up to the ">" prompt, or null. */
    private fun command(cmd: String, timeoutMs: Long = 1500): String? = synchronized(lock) {
        val sock = socket ?: return null
        return try {
            val out: OutputStream = sock.outputStream
            val inp: InputStream = sock.inputStream
            while (inp.available() > 0) inp.read()   // drop stale bytes
            out.write((cmd + "\r").toByteArray(Charsets.US_ASCII))
            out.flush()
            val sb = StringBuilder()
            val end = SystemClock.elapsedRealtime() + timeoutMs
            while (SystemClock.elapsedRealtime() < end) {
                if (inp.available() > 0) {
                    val c = inp.read()
                    if (c < 0) break
                    if (c == '>'.code) return sb.toString()
                    sb.append(c.toChar())
                } else Thread.sleep(5)
            }
            if (sb.isEmpty()) null else sb.toString()
        } catch (e: java.io.IOException) {
            throw e
        }
    }

    private fun closeSocket() {
        try { socket?.close() } catch (_: Exception) {}
        socket = null
    }

    private fun post(s: LinkState, detail: String?) = main.post { onState(s, detail) }

    private fun sleep(ms: Long) = try { Thread.sleep(ms) } catch (_: InterruptedException) {}

    companion object {
        val SPP: UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")
    }
}
