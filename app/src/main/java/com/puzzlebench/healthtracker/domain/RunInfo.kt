package com.puzzlebench.healthtracker.domain

import java.util.Locale

enum class RunOutcome { Read, Failed, Unavailable }

/** One extraction run, kept so strategies can be compared on the same photo. */
data class RunInfo(
    /** What the user had selected. */
    val strategy: ExtractionStrategy,
    /** The extractor that produced the values; null when nothing was read. */
    val source: ExtractionStrategy?,
    val elapsedMillis: Long,
    val outcome: RunOutcome,
    val vitals: ExtractedVitals?,
    /** Why a run failed, when the extractor said. */
    val note: String? = null,
)

/** `0.4 s`, `8.4 s`, `1 min 5 s`. */
fun formatElapsed(millis: Long): String {
    if (millis < 60_000) return String.format(Locale.US, "%.1f s", millis / 1000.0)
    val totalSeconds = (millis + 500) / 1000
    return "${totalSeconds / 60} min ${totalSeconds % 60} s"
}
