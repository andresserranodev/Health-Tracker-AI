package com.puzzlebench.healthtracker.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.puzzlebench.healthtracker.R
import com.puzzlebench.healthtracker.domain.VitalField
import com.puzzlebench.healthtracker.domain.parseVital
import com.puzzlebench.healthtracker.ui.RecordDraft
import com.puzzlebench.healthtracker.ui.preview.LightDarkPreviews
import com.puzzlebench.healthtracker.ui.preview.PreviewSurface

/** Confirm or fix the values read from the photo. Save stays disabled until all three are in range. */
@Composable
fun RecordFormDialog(
    draft: RecordDraft,
    onSave: (RecordDraft) -> Unit,
    onCancel: () -> Unit,
) {
    var sys by remember(draft) { mutableStateOf(draft.sys) }
    var dia by remember(draft) { mutableStateOf(draft.dia) }
    var ppm by remember(draft) { mutableStateOf(draft.ppm) }
    val valid = parseVital(VitalField.SYS, sys) != null &&
        parseVital(VitalField.DIA, dia) != null &&
        parseVital(VitalField.PPM, ppm) != null

    AlertDialog(
        onDismissRequest = onCancel,
        title = { Text(stringResource(R.string.form_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                VitalInput(stringResource(R.string.label_sys), VitalField.SYS, sys, onValueChange = { sys = it })
                VitalInput(stringResource(R.string.label_dia), VitalField.DIA, dia, onValueChange = { dia = it })
                VitalInput(stringResource(R.string.label_ppm), VitalField.PPM, ppm, onValueChange = { ppm = it })
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSave(RecordDraft(sys, dia, ppm)) },
                enabled = valid,
            ) { Text(stringResource(R.string.action_save)) }
        },
        dismissButton = {
            TextButton(onClick = onCancel) { Text(stringResource(R.string.action_cancel)) }
        },
    )
}

/** A number field that shows the allowed range as an error while the text is not a valid [field] value. */
@Composable
fun VitalInput(
    label: String,
    field: VitalField,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val invalid = parseVital(field, value) == null
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        singleLine = true,
        isError = invalid,
        supportingText = {
            if (invalid) {
                Text(stringResource(R.string.form_range_error, field.range.first, field.range.last))
            }
        },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = modifier.fillMaxWidth(),
    )
}

@LightDarkPreviews
@Composable
private fun RecordFormDialogPreview() {
    PreviewSurface { RecordFormDialog(RecordDraft("114", "76", "64"), onSave = {}, onCancel = {}) }
}

@LightDarkPreviews
@Composable
private fun RecordFormDialogInvalidPreview() {
    PreviewSurface { RecordFormDialog(RecordDraft("300", "", "64"), onSave = {}, onCancel = {}) }
}
