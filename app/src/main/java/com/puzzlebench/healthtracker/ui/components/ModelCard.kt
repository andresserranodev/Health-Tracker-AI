package com.puzzlebench.healthtracker.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.puzzlebench.healthtracker.R
import com.puzzlebench.healthtracker.download.DownloadFailure
import com.puzzlebench.healthtracker.download.ModelState
import com.puzzlebench.healthtracker.ui.preview.AllConfigurationPreviews
import com.puzzlebench.healthtracker.ui.preview.LightDarkPreviews
import com.puzzlebench.healthtracker.ui.preview.PreviewSurface

/** The Gemma model: download, progress with cancel, ready with delete, or the reason a download failed. */
@Composable
fun ModelCard(
    state: ModelState,
    onDownload: () -> Unit,
    onCancel: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    OutlinedCard(modifier = modifier.fillMaxWidth()) {
        Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(text = stringResource(R.string.model_title), style = MaterialTheme.typography.titleSmall)
            when (state) {
                ModelState.NotDownloaded -> {
                    Text(stringResource(R.string.model_description), style = MaterialTheme.typography.bodySmall)
                    TextButton(onClick = onDownload) { Text(stringResource(R.string.model_download)) }
                }
                is ModelState.Downloading -> {
                    val fraction = if (state.total > 0) state.bytes.toFloat() / state.total else 0f
                    LinearProgressIndicator(progress = { fraction }, modifier = Modifier.fillMaxWidth())
                    Text(
                        stringResource(R.string.model_progress, (fraction * 100).toInt()),
                        style = MaterialTheme.typography.bodySmall,
                    )
                    TextButton(onClick = onCancel) { Text(stringResource(R.string.model_cancel)) }
                }
                ModelState.Ready -> {
                    Text(stringResource(R.string.model_ready), style = MaterialTheme.typography.bodySmall)
                    TextButton(onClick = onDelete) { Text(stringResource(R.string.model_delete)) }
                }
                is ModelState.Failed -> {
                    val message = when (state.reason) {
                        DownloadFailure.Network -> R.string.model_failed_network
                        DownloadFailure.Storage -> R.string.model_failed_storage
                    }
                    Text(stringResource(message), style = MaterialTheme.typography.bodySmall)
                    TextButton(onClick = onDownload) { Text(stringResource(R.string.model_download)) }
                }
            }
        }
    }
}

@AllConfigurationPreviews
@Composable
private fun ModelCardNotDownloadedPreview() {
    PreviewSurface { ModelCard(ModelState.NotDownloaded, onDownload = {}, onCancel = {}, onDelete = {}) }
}

@LightDarkPreviews
@Composable
private fun ModelCardDownloadingPreview() {
    PreviewSurface {
        ModelCard(ModelState.Downloading(bytes = 1_240_000_000, total = 2_481_831_936), onDownload = {}, onCancel = {}, onDelete = {})
    }
}

@LightDarkPreviews
@Composable
private fun ModelCardReadyPreview() {
    PreviewSurface { ModelCard(ModelState.Ready, onDownload = {}, onCancel = {}, onDelete = {}) }
}

@LightDarkPreviews
@Composable
private fun ModelCardFailedPreview() {
    PreviewSurface { ModelCard(ModelState.Failed(DownloadFailure.Network), onDownload = {}, onCancel = {}, onDelete = {}) }
}
