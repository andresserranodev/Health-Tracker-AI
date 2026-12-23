package com.puzzlebench.healthtracker.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.puzzlebench.healthtracker.R
import com.puzzlebench.healthtracker.domain.BloodPressureRecord
import com.puzzlebench.healthtracker.domain.formattedTimestamp
import com.puzzlebench.healthtracker.ui.preview.AllConfigurationPreviews
import com.puzzlebench.healthtracker.ui.preview.LightDarkPreviews
import com.puzzlebench.healthtracker.ui.preview.PreviewSurface
import com.puzzlebench.healthtracker.ui.preview.SampleData

/** The newest saved reading, or a hint when there is none. */
@Composable
fun LatestRecordCard(record: BloodPressureRecord?, modifier: Modifier = Modifier) {
    Card(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.fillMaxWidth().heightIn(min = 180.dp).padding(16.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (record == null) {
                Text(
                    text = stringResource(R.string.no_records),
                    style = MaterialTheme.typography.titleMedium,
                )
            } else {
                Text(
                    text = record.formattedTimestamp(),
                    style = MaterialTheme.typography.titleMedium,
                )
                Spacer(Modifier.height(24.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                ) {
                    VitalValue(stringResource(R.string.label_sys), record.sys)
                    VitalValue(stringResource(R.string.label_dia), record.dia)
                    VitalValue(stringResource(R.string.label_ppm), record.ppm)
                }
            }
        }
    }
}

/** A labelled number, such as SYS above 114. */
@Composable
fun VitalValue(label: String, value: Int, modifier: Modifier = Modifier) {
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text = label, style = MaterialTheme.typography.labelLarge)
        Text(text = value.toString(), style = MaterialTheme.typography.displaySmall)
    }
}

@AllConfigurationPreviews
@Composable
private fun LatestRecordCardPreview() {
    PreviewSurface { LatestRecordCard(SampleData.record) }
}

@LightDarkPreviews
@Composable
private fun LatestRecordCardEmptyPreview() {
    PreviewSurface { LatestRecordCard(record = null) }
}
