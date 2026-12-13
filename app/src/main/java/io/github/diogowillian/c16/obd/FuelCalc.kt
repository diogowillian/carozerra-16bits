package io.github.diogowillian.c16.obd

/**
 * Fuel consumption from OBD2 data, by the standard formulas.
 *
 * Fuel flow (L/h) = MAF (g/s) * 3600 / (AFR * fuel density (g/L))
 *   where AFR is the stoichiometric air-fuel ratio by mass.
 * Without a MAF sensor, the air mass is estimated by the speed-density method:
 *   MAF (g/s) = (RPM / 120) * (MAP * V * VE) / (R * T) * 1000
 *   with MAP in Pa, V the displacement in m3, VE the volumetric efficiency,
 *   R = 287.05 J/(kg*K) for dry air and T the intake air temperature in K.
 *   RPM / 120: a four-stroke engine fills its whole displacement every 2 turns.
 * km/l = speed (km/h) / fuel flow (L/h).
 *
 * Petrol engines run at stoichiometry most of the time, so this is a good
 * estimate (about 10% off). Diesels run lean, so for them it overstates use.
 */
enum class Fuel(val label: String, val afr: Double, val densityGL: Double) {
    // Brazilian pump petrol (gasolina C) carries 27% anhydrous ethanol by volume.
    // Mass fraction of ethanol: 0.27*789 / (0.27*789 + 0.73*745) = 0.281
    // AFR = 0.281*9.0 + 0.719*14.7 = 13.1 ; density = 0.27*789 + 0.73*745 = 757 g/L
    GASOLINA_C("Gasolina comum (E27)", 13.1, 757.0),
    // Hydrated ethanol (etanol hidratado) holds about 7% water by mass: AFR 9.0 * 0.93.
    ETANOL("Etanol hidratado", 8.4, 809.0),
    // Pure petrol (aviation/imported, E0), for cars tuned for it.
    GASOLINA_PURA("Gasolina pura (E0)", 14.7, 745.0),
    DIESEL("Diesel S10", 14.5, 840.0);
}

object FuelCalc {

    private const val R_AIR = 287.05

    /** Speed-density estimate of MAF in g/s. */
    fun mafFromMap(rpm: Int, mapKpa: Int, intakeC: Int, displacementL: Double, ve: Double = 0.85): Double {
        val pa = mapKpa * 1000.0
        val v = displacementL / 1000.0
        val t = intakeC + 273.15
        val kgPerFill = pa * v * ve / (R_AIR * t)
        return kgPerFill * (rpm / 120.0) * 1000.0
    }

    fun litersPerHour(mafGs: Double, fuel: Fuel): Double =
        mafGs * 3600.0 / (fuel.afr * fuel.densityGL)

    /** km/l, or null when the car is (nearly) stopped and km/l means nothing. */
    fun kmPerLiter(speedKmh: Int, lph: Double): Double? =
        if (speedKmh < 3 || lph <= 0.05) null else speedKmh / lph
}

/** Running totals for one trip, fed one sample at a time. */
class Trip {
    var distanceKm = 0.0; private set
    var fuelL = 0.0; private set
    var seconds = 0.0; private set

    fun add(speedKmh: Int, lph: Double?, dtSeconds: Double) {
        if (dtSeconds <= 0 || dtSeconds > 10) return  // ignore gaps (reconnects)
        seconds += dtSeconds
        distanceKm += speedKmh * dtSeconds / 3600.0
        if (lph != null) fuelL += lph * dtSeconds / 3600.0
    }

    val averageKmL: Double? get() = if (fuelL < 0.01) null else distanceKm / fuelL

    fun reset() { distanceKm = 0.0; fuelL = 0.0; seconds = 0.0 }
}
