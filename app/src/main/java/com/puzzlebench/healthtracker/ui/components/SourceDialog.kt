package com.puzzlebench.healthtracker.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.puzzlebench.healthtracker.R
import com.puzzlebench.healthtracker.ui.preview.LightDarkPreviews
import com.puzzlebench.healthtracker.ui.preview.PreviewSurface

/** Asks whether the photo comes from the camera or the gallery. */
@Composable
fun SourceDialog(
    onTakePhoto: () -> Unit,
    onChooseGallery: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.add_record_source_title)) },
        text = {
            Column {
                TextButton(onClick = onTakePhoto) { Text(stringResource(R.string.action_take_photo)) }
                TextButton(onClick = onChooseGallery) { Text(stringResource(R.string.action_choose_gallery)) }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
        },
    )
}

@LightDarkPreviews
@Composable
private fun SourceDialogPreview() {
    PreviewSurface { SourceDialog(onTakePhoto = {}, onChooseGallery = {}, onDismiss = {}) }
}
