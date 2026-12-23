package com.puzzlebench.healthtracker.extraction.ocr

import com.puzzlebench.healthtracker.domain.ExtractedVitals
import com.puzzlebench.healthtracker.domain.VitalField
import com.puzzlebench.healthtracker.domain.parseVital

/**
 * Turns the text lines OCR read from a blood pressure monitor into [ExtractedVitals].
 * Pure Kotlin, so it can be unit tested without Android.
 *
 * Two strategies, in order:
 * 1. Labels: "SYS 120", "DIA 80", "PUL 72" (also PULSE, PPM, BPM, HR).
 * 2. Position: the first three plausible numbers in reading order are SYS, DIA, PPM,
 *    which is how most monitors lay out the display (top to bottom).
 *
 * Returns null when the text does not give three values inside the plausible ranges.
 */
object VitalsOcrParser {

    private val labeled = Regex(
        """(?i)\b(SYS|DIA|PUL(?:SE)?|PPM|BPM|HR)\b\D{0,6}?(\d{2,3})(?!\d)""",
    )

    // 2-3 digit numbers that are not part of a time, date or decimal (14:15, 22/12, 36.5).
    private val number = Regex("""(?<![\d:/.\-])\d{2,3}(?![\d:/.\-])""")

    fun parse(lines: List<String>): ExtractedVitals? {
        val text = lines.joinToString(separator = " ")
        return parseLabeled(text) ?: parseByPosition(lines)
    }

    private fun parseLabeled(text: String): ExtractedVitals? {
        val values = mutableMapOf<VitalField, Int>()
        for (match in labeled.findAll(text)) {
            val field = when (match.groupValues[1].uppercase()) {
                "SYS" -> VitalField.SYS
                "DIA" -> VitalField.DIA
                else -> VitalField.PPM
            }
            val value = parseVital(field, match.groupValues[2]) ?: continue
            values.putIfAbsent(field, value)
        }
        return build(values[VitalField.SYS], values[VitalField.DIA], values[VitalField.PPM])
    }

    private fun parseByPosition(lines: List<String>): ExtractedVitals? {
        val numbers = lines
            .flatMap { line -> number.findAll(line).map { it.value.toInt() }.toList() }
            // Drop numbers no vital can take, such as a year or a model number.
            .filter { value -> VitalField.entries.any { value in it.range } }
        if (numbers.size < 3) return null
        return build(numbers[0], numbers[1], numbers[2])
    }

    private fun build(sys: Int?, dia: Int?, ppm: Int?): ExtractedVitals? {
        if (sys == null || dia == null || ppm == null) return null
        if (sys !in VitalField.SYS.range || dia !in VitalField.DIA.range || ppm !in VitalField.PPM.range) return null
        // Systolic is always above diastolic; if not, the numbers were misread or misordered.
        if (sys <= dia) return null
        return ExtractedVitals(sys = sys, dia = dia, ppm = ppm)
    }
}
