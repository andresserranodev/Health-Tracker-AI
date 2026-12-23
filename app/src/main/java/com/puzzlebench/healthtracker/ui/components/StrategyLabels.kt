package com.puzzlebench.healthtracker.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.puzzlebench.healthtracker.R
import com.puzzlebench.healthtracker.domain.ExtractionStrategy
import com.puzzlebench.healthtracker.domain.RunInfo
import com.puzzlebench.healthtracker.domain.RunOutcome
import com.puzzlebench.healthtracker.domain.formatElapsed

internal fun ExtractionStrategy.shortLabelRes(): Int = when (this) {
    ExtractionStrategy.Auto -> R.string.strategy_auto_short
    ExtractionStrategy.GeminiNano -> R.string.strategy_nano_short
    ExtractionStrategy.Gemma -> R.string.strategy_gemma_short
    ExtractionStrategy.Ocr -> R.string.strategy_ocr_short
}

internal fun ExtractionStrategy.labelRes(): Int = when (this) {
    ExtractionStrategy.Auto -> R.string.strategy_auto
    ExtractionStrategy.GeminiNano -> R.string.strategy_nano
    ExtractionStrategy.Gemma -> R.string.strategy_gemma
    ExtractionStrategy.Ocr -> R.string.strategy_ocr
}

/** One line of the run log: method, time and what was read (or why not). */
@Composable
internal fun runDescription(run: RunInfo): String {
    val method = if (run.strategy == ExtractionStrategy.Auto && run.source != null) {
        stringResource(R.string.strategy_via, stringResource(run.strategy.labelRes()), stringResource(run.source.labelRes()))
    } else {
        stringResource(run.strategy.labelRes())
    }
    val time = formatElapsed(run.elapsedMillis)
    val vitals = run.vitals
    return when {
        vitals != null -> stringResource(R.string.run_read, method, time, vitals.sys, vitals.dia, vitals.ppm)
        run.outcome == RunOutcome.Unavailable -> stringResource(R.string.run_unavailable, method, time)
        run.note != null -> stringResource(R.string.run_failed_note, method, time, run.note)
        else -> stringResource(R.string.run_failed, method, time)
    }
}
