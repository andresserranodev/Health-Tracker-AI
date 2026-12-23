package com.puzzlebench.healthtracker.extraction.gemma

import com.puzzlebench.healthtracker.domain.ExtractedVitals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class GemmaVitalsParserTest {
    private val expected = ExtractedVitals(sys = 114, dia = 76, ppm = 64)

    @Test
    fun parse_readsPlainJson() {
        assertEquals(expected, GemmaVitalsParser.parse("""{"sys": 114, "dia": 76, "ppm": 64}"""))
    }

    @Test
    fun parse_readsJsonInsideCodeFenceAndWords() {
        val reply = "Here is the reading:\n```json\n{\"sys\":114,\"dia\":76,\"ppm\":64}\n```\nHope it helps."

        assertEquals(expected, GemmaVitalsParser.parse(reply))
    }

    @Test
    fun parse_acceptsOtherKeyNamesAndCase() {
        assertEquals(expected, GemmaVitalsParser.parse("""{"Systolic": 114, "Diastolic": 76, "Pulse": 64}"""))
        assertEquals(expected, GemmaVitalsParser.parse("SYS=114 DIA=76 BPM=64"))
    }

    @Test
    fun parse_acceptsQuotedNumbers() {
        assertEquals(expected, GemmaVitalsParser.parse("""{"sys": "114", "dia": "76", "ppm": "64"}"""))
    }

    @Test
    fun parse_returnsNullWhenAValueIsMissing() {
        assertNull(GemmaVitalsParser.parse("""{"sys": 114, "dia": 76}"""))
        assertNull(GemmaVitalsParser.parse("I cannot read this image."))
    }

    @Test
    fun parse_returnsNullWhenOutOfRangeOrOrderedWrong() {
        assertNull(GemmaVitalsParser.parse("""{"sys": 300, "dia": 76, "ppm": 64}"""))
        assertNull(GemmaVitalsParser.parse("""{"sys": 70, "dia": 114, "ppm": 64}"""))
        assertNull(GemmaVitalsParser.parse("""{"sys": 114, "dia": 76, "ppm": 20}"""))
    }
}
