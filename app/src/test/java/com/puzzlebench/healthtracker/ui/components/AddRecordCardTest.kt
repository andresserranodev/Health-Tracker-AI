package com.puzzlebench.healthtracker.ui.components

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.puzzlebench.healthtracker.R
import com.puzzlebench.healthtracker.ui.theme.HealthTrackerTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AddRecordCardTest {

    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val addRecord get() = rule.activity.getString(R.string.add_record)

    @Test
    fun idle_buttonIsEnabledAndReportsClicks() {
        var clicks = 0
        rule.setContent { HealthTrackerTheme { AddRecordCard(loading = false, elapsedMillis = 0, onClick = { clicks++ }) } }

        rule.onNodeWithContentDescription(addRecord).assertIsEnabled().performClick()

        assertEquals(1, clicks)
    }

    @Test
    fun loading_disablesButtonAndShowsElapsedTime() {
        rule.setContent { HealthTrackerTheme { AddRecordCard(loading = true, elapsedMillis = 3_200, onClick = {}) } }

        rule.onNodeWithContentDescription(addRecord).assertIsNotEnabled()
        rule.onNodeWithText(rule.activity.getString(R.string.reading_loading_timed, "3.2 s")).assertIsDisplayed()
    }

    @Test
    fun idle_hasNoTimer() {
        rule.setContent { HealthTrackerTheme { AddRecordCard(loading = false, elapsedMillis = 3_200, onClick = {}) } }

        rule.onNodeWithText(rule.activity.getString(R.string.reading_loading_timed, "3.2 s")).assertDoesNotExist()
    }
}
