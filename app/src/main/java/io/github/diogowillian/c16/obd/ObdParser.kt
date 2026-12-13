package io.github.diogowillian.c16.obd

/**
 * Turns raw ELM327 replies into numbers. Pure Kotlin so it can be unit-tested
 * off the device. Replies are expected with echo, spaces and headers off
 * (ATE0 ATS0 ATH0) but the parser tolerates spaces, line breaks, "SEARCHING..."
 * and the ">" prompt anyway.
 */
object ObdParser {

    /** Hex bytes that follow "41 <pid>" in a mode 01 reply, or null for NO DATA / errors. */
    fun mode01Bytes(reply: String, pid: Int): IntArray? {
        val want = "41" + "%02X".format(pid)
        for (line in lines(reply)) {
            val i = line.indexOf(want)
            if (i < 0) continue
            val hex = line.substring(i + want.length)
            if (hex.length < 2) continue
            return hexBytes(hex)
        }
        return null
    }

    fun speedKmh(reply: String): Int? = mode01Bytes(reply, 0x0D)?.getOrNull(0)

    fun rpm(reply: String): Int? = mode01Bytes(reply, 0x0C)?.let {
        if (it.size < 2) null else (it[0] * 256 + it[1]) / 4
    }

    fun coolantC(reply: String): Int? = mode01Bytes(reply, 0x05)?.getOrNull(0)?.minus(40)

    fun intakeAirC(reply: String): Int? = mode01Bytes(reply, 0x0F)?.getOrNull(0)?.minus(40)

    fun mapKpa(reply: String): Int? = mode01Bytes(reply, 0x0B)?.getOrNull(0)

    fun engineLoadPct(reply: String): Double? =
        mode01Bytes(reply, 0x04)?.getOrNull(0)?.let { it * 100.0 / 255.0 }

    /** Mass air flow in grams per second. */
    fun mafGs(reply: String): Double? = mode01Bytes(reply, 0x10)?.let {
        if (it.size < 2) null else (it[0] * 256 + it[1]) / 100.0
    }

    /** "ATRV" answers with the adapter's supply voltage, e.g. "12.6V". */
    fun voltage(reply: String): Double? =
        Regex("""(\d{1,2}(?:\.\d{1,2})?)\s*V""", RegexOption.IGNORE_CASE)
            .find(reply)?.groupValues?.get(1)?.toDoubleOrNull()

    /**
     * Stored trouble codes from a mode 03 reply. Legacy protocols send
     * "43" + 3 code pairs per line; CAN sends "43" + a count byte + pairs.
     * Empty slots (0000) are dropped.
     */
    fun troubleCodes(reply: String): List<String> {
        val codes = LinkedHashSet<String>()
        for (line in lines(reply)) {
            val i = line.indexOf("43")
            if (i != 0) continue
            var bytes = hexBytes(line.substring(2)) ?: continue
            // CAN replies carry a count byte first, so they have an odd length.
            if (bytes.size % 2 == 1) bytes = bytes.copyOfRange(1, bytes.size)
            var k = 0
            while (k + 1 < bytes.size) {
                val a = bytes[k]; val b = bytes[k + 1]
                if (a != 0 || b != 0) codes.add(decodeDtc(a, b))
                k += 2
            }
        }
        return codes.toList()
    }

    /** Two raw bytes to the familiar form, e.g. 0x01 0x33 -> P0133. */
    fun decodeDtc(a: Int, b: Int): String {
        val system = "PCBU"[(a shr 6) and 0x3]
        val d1 = (a shr 4) and 0x3
        val d2 = a and 0xF
        return "%c%d%X%02X".format(system, d1, d2, b)
    }

    /** True when the reply says the car does not answer that PID. */
    fun isNoData(reply: String): Boolean {
        val r = reply.uppercase()
        return "NO DATA" in r || "UNABLE" in r || "ERROR" in r || "STOPPED" in r || "?" in r
    }

    private fun lines(reply: String): List<String> =
        reply.uppercase()
            .replace("SEARCHING...", "")
            .replace(">", "")
            .split('\r', '\n')
            .map { it.replace(" ", "").trim() }
            .filter { it.isNotEmpty() }

    private fun hexBytes(hex: String): IntArray? {
        val clean = hex.filter { it.isDigit() || it in 'A'..'F' }
        if (clean.length < 2) return null
        return IntArray(clean.length / 2) { clean.substring(it * 2, it * 2 + 2).toInt(16) }
    }
}
