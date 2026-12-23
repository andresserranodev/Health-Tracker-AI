package com.puzzlebench.healthtracker.ui.components

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.puzzlebench.healthtracker.R
import com.puzzlebench.healthtracker.ui.preview.SampleData
import com.puzzlebench.healthtracker.ui.theme.HealthTrackerTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LatestRecordCardTest {

    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun withoutRecord_showsHint() {
        rule.setContent { HealthTrackerTheme { LatestRecordCard(record = null) } }

        rule.onNodeWithText(rule.activity.getString(R.string.no_records)).assertIsDisplayed()
    }

    @Test
    fun withRecord_showsTimestampAndThreeValues() {
        rule.setContent { HealthTrackerTheme { LatestRecordCard(SampleData.record) } }

        rule.onNodeWithText("14:15 : 22:12:26").assertIsDisplayed()
        rule.onNodeWithText("114").assertIsDisplayed()
        rule.onNodeWithText("76").assertIsDisplayed()
        rule.onNodeWithText("64").assertIsDisplayed()
        rule.onNodeWithText(rule.activity.getString(R.string.label_sys)).assertIsDisplayed()
        rule.onNodeWithText(rule.activity.getString(R.string.label_dia)).assertIsDisplayed()
        rule.onNodeWithText(rule.activity.getString(R.string.label_ppm)).assertIsDisplayed()
    }
}
