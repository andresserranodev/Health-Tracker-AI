package com.puzzlebench.healthtracker.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.puzzlebench.healthtracker.R
import com.puzzlebench.healthtracker.domain.ExtractionStrategy
import com.puzzlebench.healthtracker.domain.RunInfo
import com.puzzlebench.healthtracker.ui.preview.AllConfigurationPreviews
import com.puzzlebench.healthtracker.ui.preview.LightDarkPreviews
import com.puzzlebench.healthtracker.ui.preview.PreviewSurface
import com.puzzlebench.healthtracker.ui.preview.SampleData

/**
 * Picks how photos are read, offers to run the last photo again and lists the recent runs, so the
 * methods can be compared. Everything is disabled while a reading is [busy].
 */
@Composable
fun ExtractionCard(
    strategy: ExtractionStrategy,
    runs: List<RunInfo>,
    canRerun: Boolean,
    busy: Boolean,
    onStrategy: (ExtractionStrategy) -> Unit,
    onRerun: () -> Unit,
    modifier: Modifier = Modifier,
) {
    OutlinedCard(modifier = modifier.fillMaxWidth()) {
        Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(text = stringResource(R.string.strategy_title), style = MaterialTheme.typography.titleSmall)
            StrategySelector(strategy = strategy, enabled = !busy, onStrategy = onStrategy)
            if (canRerun) {
                TextButton(onClick = onRerun, enabled = !busy) { Text(stringResource(R.string.rerun)) }
            }
            RunLog(runs)
        }
    }
}

/** Auto / Nano / Gemma / OCR as one row of buttons. */
@Composable
fun StrategySelector(
    strategy: ExtractionStrategy,
    enabled: Boolean,
    onStrategy: (ExtractionStrategy) -> Unit,
    modifier: Modifier = Modifier,
) {
    val options = ExtractionStrategy.entries
    SingleChoiceSegmentedButtonRow(modifier = modifier.fillMaxWidth()) {
        options.forEachIndexed { index, option ->
            SegmentedButton(
                selected = option == strategy,
                onClick = { onStrategy(option) },
                enabled = enabled,
                shape = SegmentedButtonDefaults.itemShape(index, options.size),
            ) { Text(stringResource(option.shortLabelRes())) }
        }
    }
}

/** The recent runs, newest first. Shows nothing when there are none. */
@Composable
fun RunLog(runs: List<RunInfo>, modifier: Modifier = Modifier) {
    if (runs.isEmpty()) return
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(text = stringResource(R.string.runs_title), style = MaterialTheme.typography.labelMedium)
        runs.forEach { run -> Text(text = runDescription(run), style = MaterialTheme.typography.bodySmall) }
    }
}

@AllConfigurationPreviews
@Composable
private fun ExtractionCardPreview() {
    PreviewSurface {
        ExtractionCard(
            strategy = ExtractionStrategy.Auto,
            runs = SampleData.runs,
            canRerun = true,
            busy = false,
            onStrategy = {},
            onRerun = {},
        )
    }
}

@LightDarkPreviews
@Composable
private fun ExtractionCardBusyPreview() {
    PreviewSurface {
        ExtractionCard(
            strategy = ExtractionStrategy.Gemma,
            runs = emptyList(),
            canRerun = true,
            busy = true,
            onStrategy = {},
            onRerun = {},
        )
    }
}
