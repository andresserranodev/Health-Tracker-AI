package com.puzzlebench.healthtracker.domain

import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

data class BloodPressureRecord(
    val timestamp: LocalDateTime,
    val sys: Int,
    val dia: Int,
    val ppm: Int,
)

private val recordTimestampFormat = DateTimeFormatter.ofPattern("HH:mm : dd:MM:yy")

/** Formats as `hh:mm : dd:MM:yy`, e.g. `14:15 : 22:12:26`. */
fun BloodPressureRecord.formattedTimestamp(): String = timestamp.format(recordTimestampFormat)
