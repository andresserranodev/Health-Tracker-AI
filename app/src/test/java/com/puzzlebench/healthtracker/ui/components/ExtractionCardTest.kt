package com.puzzlebench.healthtracker.ui.components

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.puzzlebench.healthtracker.R
import com.puzzlebench.healthtracker.domain.ExtractedVitals
import com.puzzlebench.healthtracker.domain.ExtractionStrategy
import com.puzzlebench.healthtracker.domain.RunInfo
import com.puzzlebench.healthtracker.domain.RunOutcome
import com.puzzlebench.healthtracker.ui.preview.SampleData
import com.puzzlebench.healthtracker.ui.theme.HealthTrackerTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ExtractionCardTest {

    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private fun str(id: Int, vararg args: Any) = rule.activity.getString(id, *args)

    private fun show(
        strategy: ExtractionStrategy = ExtractionStrategy.Auto,
        runs: List<RunInfo> = emptyList(),
        canRerun: Boolean = false,
        busy: Boolean = false,
        onStrategy: (ExtractionStrategy) -> Unit = {},
        onRerun: () -> Unit = {},
    ) = rule.setContent {
        HealthTrackerTheme { ExtractionCard(strategy, runs, canRerun, busy, onStrategy, onRerun) }
    }

    @Test
    fun marksTheSelectedStrategy() {
        show(strategy = ExtractionStrategy.Gemma)

        rule.onNodeWithText(str(R.string.strategy_gemma_short)).assertIsSelected()
    }

    @Test
    fun tappingAStrategyReportsIt() {
        val picked = mutableListOf<ExtractionStrategy>()
        show(onStrategy = { picked += it })

        rule.onNodeWithText(str(R.string.strategy_ocr_short)).performClick()
        rule.onNodeWithText(str(R.string.strategy_nano_short)).performClick()

        assertEquals(listOf(ExtractionStrategy.Ocr, ExtractionStrategy.GeminiNano), picked)
    }

    @Test
    fun whileBusy_selectorAndRerunAreDisabled() {
        show(canRerun = true, busy = true)

        rule.onNodeWithText(str(R.string.strategy_ocr_short)).assertIsNotEnabled()
        rule.onNodeWithText(str(R.string.rerun)).assertIsNotEnabled()
    }

    @Test
    fun rerunButtonOnlyWhenThereIsAPhoto() {
        show(canRerun = false)

        rule.onNodeWithText(str(R.string.rerun)).assertDoesNotExist()
    }

    @Test
    fun tappingRerunReportsIt() {
        var reruns = 0
        show(canRerun = true, onRerun = { reruns++ })

        rule.onNodeWithText(str(R.string.rerun)).assertIsEnabled().performClick()

        assertEquals(1, reruns)
    }

    @Test
    fun noRuns_hidesTheLog() {
        show(runs = emptyList())

        rule.onNodeWithText(str(R.string.runs_title)).assertDoesNotExist()
    }

    @Test
    fun runLog_describesReadFailedAndUnavailableRuns() {
        val vitals = ExtractedVitals(114, 76, 64)
        show(
            runs = listOf(
                RunInfo(ExtractionStrategy.Auto, ExtractionStrategy.Gemma, 6_300, RunOutcome.Read, vitals),
                RunInfo(ExtractionStrategy.GeminiNano, null, 100, RunOutcome.Unavailable, null),
                RunInfo(ExtractionStrategy.Ocr, null, 200, RunOutcome.Failed, null, note = "no DIA label"),
                RunInfo(ExtractionStrategy.Ocr, null, 300, RunOutcome.Failed, null),
            ),
        )

        rule.onNodeWithText(str(R.string.runs_title)).assertIsDisplayed()
        rule.onNodeWithText("Auto → Gemma 4 E2B · 6.3 s · SYS 114 · DIA 76 · PPM 64").assertIsDisplayed()
        rule.onNodeWithText("Gemini Nano · 0.1 s · not available").assertIsDisplayed()
        rule.onNodeWithText("OCR · 0.2 s · could not read (no DIA label)").assertIsDisplayed()
        rule.onNodeWithText("OCR · 0.3 s · could not read").assertIsDisplayed()
    }

    @Test
    fun runLog_showsAllSampleRuns() {
        show(runs = SampleData.runs)

        rule.onNodeWithText("OCR · 1.1 s · SYS 114 · DIA 76 · PPM 64").assertIsDisplayed()
    }
}
