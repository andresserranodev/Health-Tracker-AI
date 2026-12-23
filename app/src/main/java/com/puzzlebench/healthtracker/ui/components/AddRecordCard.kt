package com.puzzlebench.healthtracker.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.puzzlebench.healthtracker.R
import com.puzzlebench.healthtracker.domain.formatElapsed
import com.puzzlebench.healthtracker.ui.preview.AllConfigurationPreviews
import com.puzzlebench.healthtracker.ui.preview.LightDarkPreviews
import com.puzzlebench.healthtracker.ui.preview.PreviewSurface

/**
 * The camera button. While [loading] it is disabled and shows a spinner with [elapsedMillis], the
 * time the current reading has taken so far.
 */
@Composable
fun AddRecordCard(
    loading: Boolean,
    elapsedMillis: Long,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    OutlinedCard(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            IconButton(onClick = onClick, enabled = !loading) {
                Icon(
                    imageVector = Icons.Filled.CameraAlt,
                    contentDescription = stringResource(R.string.add_record),
                )
            }
            Text(text = stringResource(R.string.add_record), style = MaterialTheme.typography.labelLarge)
            if (loading) {
                Spacer(Modifier.height(12.dp))
                CircularProgressIndicator()
                Text(
                    text = stringResource(R.string.reading_loading_timed, formatElapsed(elapsedMillis)),
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
    }
}

@AllConfigurationPreviews
@Composable
private fun AddRecordCardPreview() {
    PreviewSurface { AddRecordCard(loading = false, elapsedMillis = 0, onClick = {}) }
}

@LightDarkPreviews
@Composable
private fun AddRecordCardLoadingPreview() {
    PreviewSurface { AddRecordCard(loading = true, elapsedMillis = 3_200, onClick = {}) }
}
