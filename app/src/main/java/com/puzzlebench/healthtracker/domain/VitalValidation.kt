package com.puzzlebench.healthtracker.domain

enum class VitalField(val range: IntRange) {
    SYS(60..260),
    DIA(30..150),
    PPM(30..220),
}

/** Returns the value if [text] is a whole number inside the field's plausible range, otherwise null. */
fun parseVital(field: VitalField, text: String): Int? {
    val value = text.trim().toIntOrNull() ?: return null
    return value.takeIf { it in field.range }
}
