package com.puzzlebench.healthtracker.extraction.gemma

import com.puzzlebench.healthtracker.domain.ExtractedVitals
import com.puzzlebench.healthtracker.domain.VitalField
import com.puzzlebench.healthtracker.domain.parseVital

/**
 * Reads SYS, DIA and PPM out of the text a language model replied with.
 *
 * Asked for JSON like `{"sys":120,"dia":80,"ppm":72}`, models still wrap it in code fences or
 * words, and may use other key names, so this looks for `key: number` pairs instead of parsing JSON.
 * Values outside the plausible ranges, or SYS not above DIA, give null.
 */
object GemmaVitalsParser {

    private fun valueOf(text: String, keys: String): Int? =
        Regex("""(?i)["']?\b(?<key>$keys)\b["']?\s*[:=]\s*["']?(?<value>\d{1,3})(?!\d)""")
            .find(text)?.groups?.get("value")?.value?.toIntOrNull()

    fun parse(reply: String): ExtractedVitals? {
        val sys = valueOf(reply, "sys|systolic")?.let { parseVital(VitalField.SYS, it.toString()) } ?: return null
        val dia = valueOf(reply, "dia|diastolic")?.let { parseVital(VitalField.DIA, it.toString()) } ?: return null
        val ppm = valueOf(reply, "ppm|pulse|pul|bpm|hr|heart_rate")
            ?.let { parseVital(VitalField.PPM, it.toString()) } ?: return null
        if (sys <= dia) return null
        return ExtractedVitals(sys = sys, dia = dia, ppm = ppm)
    }
}
