package io.github.diogowillian.c16.obd

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ObdTest {

    @Test fun parsesSpeedAndRpm() {
        assertEquals(60, ObdParser.speedKmh("410D3C\r\r>"))
        assertEquals(60, ObdParser.speedKmh("SEARCHING...\r41 0D 3C\r>"))
        // 0x1AF8 / 4 = 1726
        assertEquals(1726, ObdParser.rpm("410C1AF8\r>"))
        assertNull(ObdParser.speedKmh("NO DATA\r>"))
    }

    @Test fun parsesTemperaturesMapMafVoltage() {
        assertEquals(82, ObdParser.coolantC("41057A"))      // 0x7A=122-40
        assertEquals(25, ObdParser.intakeAirC("410F41"))    // 0x41=65-40
        assertEquals(35, ObdParser.mapKpa("410B23"))
        assertEquals(5.12, ObdParser.mafGs("41100200")!!, 1e-9) // 512/100
        assertEquals(12.6, ObdParser.voltage("12.6V\r>")!!, 1e-9)
        assertEquals(14.1, ObdParser.voltage("14.1 V")!!, 1e-9)
    }

    @Test fun decodesTroubleCodesLegacyAndCan() {
        assertEquals("P0133", ObdParser.decodeDtc(0x01, 0x33))
        assertEquals("C0300", ObdParser.decodeDtc(0x43, 0x00))
        assertEquals("U0100", ObdParser.decodeDtc(0xC1, 0x00))
        // Legacy: three slots, zero-padded
        assertEquals(listOf("P0133", "P0420"), ObdParser.troubleCodes("43013304200000\r>"))
        // CAN: count byte first
        assertEquals(listOf("P0301", "P0171"), ObdParser.troubleCodes("4302030101 71\r>"))
        assertEquals(emptyList<String>(), ObdParser.troubleCodes("4300\r>"))
    }

    @Test fun fuelFormulas() {
        // 10 g/s on Brazilian petrol: 10*3600/(13.1*757) = 3.630 L/h
        val lph = FuelCalc.litersPerHour(10.0, Fuel.GASOLINA_C)
        assertEquals(3.630, lph, 0.001)
        // at 90 km/h -> 24.8 km/l
        assertEquals(24.79, FuelCalc.kmPerLiter(90, lph)!!, 0.01)
        assertNull(FuelCalc.kmPerLiter(0, lph))
        // Ethanol burns more volume for the same air
        assertTrue(FuelCalc.litersPerHour(10.0, Fuel.ETANOL) > lph)
    }

    @Test fun speedDensityMatchesHandCalculation() {
        // 1.6 L, 3000 rpm, 60 kPa, 30 C, VE 0.85:
        // 60000*0.0016*0.85/(287.05*303.15) = 9.377e-4 kg per fill; *25 fills/s = 23.44 g/s
        assertEquals(23.44, FuelCalc.mafFromMap(3000, 60, 30, 1.6), 0.05)
    }

    @Test fun tripAccumulates() {
        val t = Trip()
        repeat(3600) { t.add(60, 6.0, 1.0) }  // one hour at 60 km/h burning 6 L/h
        assertEquals(60.0, t.distanceKm, 1e-6)
        assertEquals(6.0, t.fuelL, 1e-6)
        assertEquals(10.0, t.averageKmL!!, 1e-6)
    }

    @Test fun dtcDescriptions() {
        assertTrue(Dtc.describe("P0420").startsWith("Catalisador"))
        assertTrue(Dtc.describe("P1234").contains("montadora"))
    }
}
