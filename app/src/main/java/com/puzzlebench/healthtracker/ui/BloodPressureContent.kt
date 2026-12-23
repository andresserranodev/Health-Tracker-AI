package com.puzzlebench.healthtracker.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.puzzlebench.healthtracker.domain.BloodPressureRecord
import com.puzzlebench.healthtracker.domain.ExtractionStrategy
import com.puzzlebench.healthtracker.domain.RunInfo
import com.puzzlebench.healthtracker.download.ModelState
import com.puzzlebench.healthtracker.ui.components.AddRecordCard
import com.puzzlebench.healthtracker.ui.components.ExtractionCard
import com.puzzlebench.healthtracker.ui.components.LatestRecordCard
import com.puzzlebench.healthtracker.ui.components.ModelCard
import com.puzzlebench.healthtracker.ui.components.rememberElapsedMillis
import com.puzzlebench.healthtracker.ui.preview.AllConfigurationPreviews
import com.puzzlebench.healthtracker.ui.preview.LightDarkPreviews
import com.puzzlebench.healthtracker.ui.preview.SampleData
import com.puzzlebench.healthtracker.ui.theme.HealthTrackerTheme

/**
 * The page: latest record, reading method, camera button and model card. It only shows what it is
 * given and reports taps, so it needs no ViewModel and can be previewed and tested on its own.
 */
@Composable
fun BloodPressureContent(
    latest: BloodPressureRecord?,
    strategy: ExtractionStrategy,
    runs: List<RunInfo>,
    canRerun: Boolean,
    loading: Boolean,
    modelState: ModelState,
    onStrategy: (ExtractionStrategy) -> Unit,
    onRerun: () -> Unit,
    onAddRecord: () -> Unit,
    onDownloadModel: () -> Unit,
    onCancelDownload: () -> Unit,
    onDeleteModel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            // The cards no longer all fit on a small screen, so the page scrolls.
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        LatestRecordCard(record = latest)
        ExtractionCard(
            strategy = strategy,
            runs = runs,
            canRerun = canRerun,
            busy = loading,
            onStrategy = onStrategy,
            onRerun = onRerun,
        )
        val elapsed by rememberElapsedMillis(running = loading)
        AddRecordCard(loading = loading, elapsedMillis = elapsed, onClick = onAddRecord)
        ModelCard(
            state = modelState,
            onDownload = onDownloadModel,
            onCancel = onCancelDownload,
            onDelete = onDeleteModel,
        )
    }
}

@AllConfigurationPreviews
@Composable
private fun BloodPressureContentPreview() {
    FullPagePreview {
        BloodPressureContent(
            latest = SampleData.record,
            strategy = ExtractionStrategy.Auto,
            runs = SampleData.runs,
            canRerun = true,
            loading = false,
            modelState = ModelState.Ready,
            onStrategy = {},
            onRerun = {},
            onAddRecord = {},
            onDownloadModel = {},
            onCancelDownload = {},
            onDeleteModel = {},
        )
    }
}

@LightDarkPreviews
@Composable
private fun BloodPressureContentEmptyPreview() {
    FullPagePreview {
        BloodPressureContent(
            latest = null,
            strategy = ExtractionStrategy.Auto,
            runs = emptyList(),
            canRerun = false,
            loading = true,
            modelState = ModelState.NotDownloaded,
            onStrategy = {},
            onRerun = {},
            onAddRecord = {},
            onDownloadModel = {},
            onCancelDownload = {},
            onDeleteModel = {},
        )
    }
}

/** The page scrolls, so a preview needs a fixed height to lay out in. */
@Composable
private fun FullPagePreview(content: @Composable () -> Unit) {
    HealthTrackerTheme {
        Surface(modifier = Modifier.height(1200.dp)) { content() }
    }
}
