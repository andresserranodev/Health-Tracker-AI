package com.puzzlebench.healthtracker.extraction.ocr

import com.puzzlebench.healthtracker.domain.ExtractedVitals
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VitalsOcrParserTest {

    private val expected = ExtractedVitals(sys = 120, dia = 80, ppm = 72)

    @Test
    fun parse_readsThreeNumbersInDisplayOrder() {
        assertEquals(expected, VitalsOcrParser.parse(listOf("120", "80", "72")))
    }

    @Test
    fun parse_readsLabelledValues() {
        val lines = listOf("SYS 120 mmHg", "DIA 80 mmHg", "PUL 72 /min")

        assertEquals(expected, VitalsOcrParser.parse(lines))
    }

    @Test
    fun parse_labelsWinOverPosition() {
        // Pulse printed first: only the labels say which number is which.
        val lines = listOf("PULSE 72", "SYS 120", "DIA 80")

        assertEquals(expected, VitalsOcrParser.parse(lines))
    }

    @Test
    fun parse_acceptsPpmAndBpmLabels() {
        assertEquals(expected, VitalsOcrParser.parse(listOf("SYS 120", "DIA 80", "PPM 72")))
        assertEquals(expected, VitalsOcrParser.parse(listOf("SYS 120", "DIA 80", "BPM 72")))
    }

    @Test
    fun parse_ignoresTimeAndDate() {
        val lines = listOf("14:15", "22/12", "120", "80", "72")

        assertEquals(expected, VitalsOcrParser.parse(lines))
    }

    @Test
    fun parse_ignoresNumbersNoVitalCanTake() {
        // 2026 has four digits and 7 has one: neither is a vital.
        val lines = listOf("2026", "M7", "120", "80", "72")

        assertEquals(expected, VitalsOcrParser.parse(lines))
    }

    @Test
    fun parse_returnsNullWhenFewerThanThreeNumbers() {
        assertNull(VitalsOcrParser.parse(listOf("120", "80")))
        assertNull(VitalsOcrParser.parse(emptyList()))
    }

    @Test
    fun parse_returnsNullWhenSystolicNotAboveDiastolic() {
        assertNull(VitalsOcrParser.parse(listOf("80", "120", "72")))
    }

    @Test
    fun parse_returnsNullWhenValueOutOfRange() {
        // DIA 20 is below the plausible range and would be dropped, leaving two numbers.
        assertNull(VitalsOcrParser.parse(listOf("120", "20", "72")))
        assertNull(VitalsOcrParser.parse(listOf("SYS 300", "DIA 80", "PUL 72")))
    }
}
