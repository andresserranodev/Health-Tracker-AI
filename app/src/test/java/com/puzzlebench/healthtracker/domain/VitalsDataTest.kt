package com.puzzlebench.healthtracker.domain

import java.time.LocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class VitalsDataTest {

    @Test
    fun timestamp_formatsAsHhMmDdMmYy() {
        val record = BloodPressureRecord(
            timestamp = LocalDateTime.of(2026, 12, 22, 14, 15),
            sys = 120,
            dia = 80,
            ppm = 72,
        )

        assertEquals("14:15 : 22:12:26", record.formattedTimestamp())
    }

    @Test
    fun parseVital_acceptsBoundsInclusive() {
        assertEquals(60, parseVital(VitalField.SYS, "60"))
        assertEquals(260, parseVital(VitalField.SYS, "260"))
        assertEquals(30, parseVital(VitalField.DIA, "30"))
        assertEquals(150, parseVital(VitalField.DIA, "150"))
        assertEquals(220, parseVital(VitalField.PPM, "220"))
    }

    @Test
    fun parseVital_rejectsOutOfRangeAndNonInteger() {
        assertNull(parseVital(VitalField.SYS, "59"))
        assertNull(parseVital(VitalField.SYS, "261"))
        assertNull(parseVital(VitalField.DIA, "151"))
        assertNull(parseVital(VitalField.PPM, "29"))
        assertNull(parseVital(VitalField.PPM, "72.5"))
        assertNull(parseVital(VitalField.PPM, ""))
    }

    @Test
    fun parseVital_trimsWhitespace() {
        assertEquals(120, parseVital(VitalField.SYS, " 120 "))
    }
}
