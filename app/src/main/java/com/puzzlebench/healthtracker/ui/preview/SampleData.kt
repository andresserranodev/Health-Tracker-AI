package com.puzzlebench.healthtracker.ui.preview

import com.puzzlebench.healthtracker.domain.BloodPressureRecord
import com.puzzlebench.healthtracker.domain.ExtractedVitals
import com.puzzlebench.healthtracker.domain.ExtractionStrategy
import com.puzzlebench.healthtracker.domain.RunInfo
import com.puzzlebench.healthtracker.domain.RunOutcome
import java.time.LocalDateTime

/** Fixed values for previews and tests. */
object SampleData {
    val record = BloodPressureRecord(
        timestamp = LocalDateTime.of(2026, 12, 22, 14, 15),
        sys = 114,
        dia = 76,
        ppm = 64,
    )

    val vitals = ExtractedVitals(sys = 114, dia = 76, ppm = 64)

    val runs = listOf(
        RunInfo(ExtractionStrategy.Ocr, ExtractionStrategy.Ocr, 1_100, RunOutcome.Read, vitals),
        RunInfo(ExtractionStrategy.Gemma, ExtractionStrategy.Gemma, 5_400, RunOutcome.Read, vitals),
        RunInfo(ExtractionStrategy.Auto, ExtractionStrategy.Gemma, 6_300, RunOutcome.Read, vitals),
        RunInfo(ExtractionStrategy.GeminiNano, null, 100, RunOutcome.Unavailable, null),
        RunInfo(ExtractionStrategy.Ocr, null, 200, RunOutcome.Failed, null, note = "no DIA label; text: HomeLife | SET | MEM"),
        RunInfo(ExtractionStrategy.Ocr, null, 300, RunOutcome.Failed, null),
    )
}
