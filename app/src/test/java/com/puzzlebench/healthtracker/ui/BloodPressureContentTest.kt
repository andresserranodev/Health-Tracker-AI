package com.puzzlebench.healthtracker.ui

import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.puzzlebench.healthtracker.R
import com.puzzlebench.healthtracker.domain.BloodPressureRecord
import com.puzzlebench.healthtracker.domain.ExtractionStrategy
import com.puzzlebench.healthtracker.download.ModelState
import com.puzzlebench.healthtracker.ui.preview.SampleData
import com.puzzlebench.healthtracker.ui.theme.HealthTrackerTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class BloodPressureContentTest {

    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private fun str(id: Int, vararg args: Any) = rule.activity.getString(id, *args)

    private fun show(
        latest: BloodPressureRecord? = SampleData.record,
        loading: Boolean = false,
        fontScale: Float = 1f,
        onAddRecord: () -> Unit = {},
        onStrategy: (ExtractionStrategy) -> Unit = {},
    ) = rule.setContent {
        val density = LocalDensity.current
        CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale)) {
            HealthTrackerTheme {
                BloodPressureContent(
                    latest = latest,
                    strategy = ExtractionStrategy.Auto,
                    runs = SampleData.runs,
                    canRerun = true,
                    loading = loading,
                    modelState = ModelState.Ready,
                    onStrategy = onStrategy,
                    onRerun = {},
                    onAddRecord = onAddRecord,
                    onDownloadModel = {},
                    onCancelDownload = {},
                    onDeleteModel = {},
                )
            }
        }
    }

    @Test
    fun showsTheLatestRecordAndTheCardsBelowIt() {
        show()

        rule.onNodeWithText("114").assertIsDisplayed()
        rule.onNodeWithText(str(R.string.strategy_title)).assertIsDisplayed()
        rule.onNodeWithContentDescription(str(R.string.add_record)).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun pageScrollsToTheModelCard() {
        show()

        rule.onNodeWithText(str(R.string.model_title)).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun cameraButtonReportsTheTap() {
        var taps = 0
        show(onAddRecord = { taps++ })

        rule.onNodeWithContentDescription(str(R.string.add_record)).performScrollTo().performClick()

        assertEquals(1, taps)
    }

    @Test
    fun whileLoading_cameraButtonIsDisabled() {
        show(loading = true)

        rule.onNodeWithContentDescription(str(R.string.add_record)).performScrollTo().assertIsNotEnabled()
    }

    @Test
    fun largestFontSize_stillShowsAndReachesEverything() {
        show(fontScale = 2f)

        rule.onNodeWithText("114").assertIsDisplayed()
        rule.onNodeWithText(str(R.string.model_title)).performScrollTo().assertIsDisplayed()
        rule.onNodeWithText(str(R.string.strategy_gemma_short)).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun emptyState_showsTheHint() {
        show(latest = null)

        rule.onNodeWithText(str(R.string.no_records)).assertIsDisplayed()
    }
}
