package com.puzzlebench.healthtracker.ui.components

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.puzzlebench.healthtracker.R
import com.puzzlebench.healthtracker.ui.RecordDraft
import com.puzzlebench.healthtracker.ui.theme.HealthTrackerTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DialogsTest {

    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private fun str(id: Int, vararg args: Any) = rule.activity.getString(id, *args)

    @Test
    fun sourceDialog_offersCameraGalleryAndCancel() {
        val taps = mutableListOf<String>()
        rule.setContent {
            HealthTrackerTheme {
                SourceDialog(
                    onTakePhoto = { taps += "camera" },
                    onChooseGallery = { taps += "gallery" },
                    onDismiss = { taps += "dismiss" },
                )
            }
        }

        rule.onNodeWithText(str(R.string.add_record_source_title)).assertIsDisplayed()
        rule.onNodeWithText(str(R.string.action_take_photo)).performClick()
        rule.onNodeWithText(str(R.string.action_choose_gallery)).performClick()
        rule.onNodeWithText(str(R.string.action_cancel)).performClick()

        assertEquals(listOf("camera", "gallery", "dismiss"), taps)
    }

    @Test
    fun form_withValidDraft_savesTheValues() {
        var saved: RecordDraft? = null
        rule.setContent {
            HealthTrackerTheme { RecordFormDialog(RecordDraft("114", "76", "64"), onSave = { saved = it }, onCancel = {}) }
        }

        rule.onNodeWithText(str(R.string.action_save)).assertIsEnabled().performClick()

        assertEquals(RecordDraft("114", "76", "64"), saved)
    }

    @Test
    fun form_withOutOfRangeValue_disablesSaveAndShowsTheRange() {
        rule.setContent {
            HealthTrackerTheme { RecordFormDialog(RecordDraft("300", "76", "64"), onSave = {}, onCancel = {}) }
        }

        rule.onNodeWithText(str(R.string.action_save)).assertIsNotEnabled()
        rule.onNodeWithText(str(R.string.form_range_error, 60, 260)).assertIsDisplayed()
    }

    @Test
    fun form_fixingTheValueEnablesSave() {
        var saved: RecordDraft? = null
        rule.setContent {
            HealthTrackerTheme { RecordFormDialog(RecordDraft("", "76", "64"), onSave = { saved = it }, onCancel = {}) }
        }
        rule.onNodeWithText(str(R.string.action_save)).assertIsNotEnabled()

        rule.onNodeWithText(str(R.string.label_sys)).performTextClearance()
        rule.onNodeWithText(str(R.string.label_sys)).performTextInput("120")
        rule.onNodeWithText(str(R.string.action_save)).assertIsEnabled().performClick()

        assertEquals(RecordDraft("120", "76", "64"), saved)
    }

    @Test
    fun form_cancelReportsCancel() {
        var cancelled = false
        rule.setContent {
            HealthTrackerTheme { RecordFormDialog(RecordDraft("114", "76", "64"), onSave = {}, onCancel = { cancelled = true }) }
        }

        rule.onNodeWithText(str(R.string.action_cancel)).performClick()

        assertEquals(true, cancelled)
    }
}
