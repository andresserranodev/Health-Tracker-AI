package com.puzzlebench.healthtracker.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.puzzlebench.healthtracker.domain.ExtractedVitals
import com.puzzlebench.healthtracker.domain.ExtractionResult
import com.puzzlebench.healthtracker.ui.theme.HealthTrackerTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class BloodPressureScreenTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun emptyState_showsNoRecordsYet() {
        setScreen(BloodPressureViewModel(pipeline = { ExtractionResult.Failed }))

        composeTestRule.onNodeWithText("No records yet").assertIsDisplayed()
    }

    @Test
    fun addRecord_offersTakePhotoAndChooseFromGallery() {
        setScreen(BloodPressureViewModel(pipeline = { ExtractionResult.Failed }))

        composeTestRule.onNodeWithContentDescription("Add record").performClick()

        composeTestRule.onNodeWithText("Take photo").assertIsDisplayed()
        composeTestRule.onNodeWithText("Choose from gallery").assertIsDisplayed()
    }

    @Test
    fun outOfRangeExtraction_opensFormWithSaveDisabled() {
        val viewModel = BloodPressureViewModel(
            pipeline = { ExtractionResult.Success(ExtractedVitals(sys = 300, dia = 80, ppm = 72)) },
        )
        setScreen(viewModel)

        composeTestRule.runOnUiThread { viewModel.onPhotoSelected("content://photo") }

        composeTestRule.onNodeWithText("Save").assertIsNotEnabled()
    }

    private fun setScreen(viewModel: BloodPressureViewModel) {
        composeTestRule.setContent {
            HealthTrackerTheme {
                BloodPressureScreen(viewModel = viewModel)
            }
        }
    }
}
