package com.puzzlebench.healthtracker.ui

import com.puzzlebench.healthtracker.domain.ExtractedVitals
import com.puzzlebench.healthtracker.domain.ExtractionResult
import com.puzzlebench.healthtracker.domain.ExtractionStrategy
import com.puzzlebench.healthtracker.domain.RunInfo
import com.puzzlebench.healthtracker.domain.RunOutcome
import com.puzzlebench.healthtracker.domain.formatElapsed
import java.time.LocalDateTime
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class BloodPressureViewModelTest {

    private val now = LocalDateTime.of(2026, 12, 22, 14, 15)
    private val validVitals = ExtractedVitals(sys = 120, dia = 80, ppm = 72)
    private val validDraft = RecordDraft(sys = "120", dia = "80", ppm = "72")

    /** Result returned by the fake pipeline; change it between steps to simulate different photos. */
    private var nextResult: ExtractionResult = ExtractionResult.Failed

    private val viewModel = BloodPressureViewModel(
        pipeline = { _ -> nextResult },
        clock = { now },
    )

    @Before
    fun setUp() {
        // Unconfined so viewModelScope.launch runs synchronously in these tests.
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun successfulExtraction_opensFormPrefilledWithValues() {
        nextResult = ExtractionResult.Success(validVitals)

        viewModel.onPhotoSelected("content://photo")

        assertEquals(UiState.FormReady(validDraft), viewModel.uiState.value)
        assertNull(viewModel.latestRecord.value)
    }

    @Test
    fun failedExtraction_showsErrorAndKeepsLatestRecord() {
        saveValidReading()
        val previous = viewModel.latestRecord.value

        nextResult = ExtractionResult.Failed
        viewModel.onPhotoSelected("content://photo")

        assertEquals(UiState.Error(ErrorReason.ExtractionFailed), viewModel.uiState.value)
        assertEquals(previous, viewModel.latestRecord.value)
    }

    @Test
    fun unsupportedDevice_showsUnsupportedError() {
        nextResult = ExtractionResult.Unsupported

        viewModel.onPhotoSelected("content://photo")

        assertEquals(UiState.Error(ErrorReason.Unsupported), viewModel.uiState.value)
    }

    @Test
    fun unreadableImage_showsImageError() {
        nextResult = ExtractionResult.ImageUnreadable

        viewModel.onPhotoSelected("content://photo")

        assertEquals(UiState.Error(ErrorReason.ImageUnreadable), viewModel.uiState.value)
    }

    @Test
    fun exceptionInPipeline_isTreatedAsExtractionFailure() {
        val throwing = BloodPressureViewModel(
            pipeline = { _ -> throw IllegalStateException("boom") },
            clock = { now },
        )

        throwing.onPhotoSelected("content://photo")

        assertEquals(UiState.Error(ErrorReason.ExtractionFailed), throwing.uiState.value)
        assertNull(throwing.latestRecord.value)
    }

    @Test
    fun save_replacesLatestRecordWithCurrentTimestampAndCloses() {
        nextResult = ExtractionResult.Success(validVitals)
        viewModel.onPhotoSelected("content://photo")

        viewModel.onFormSaved(validDraft)

        assertEquals(UiState.Idle, viewModel.uiState.value)
        assertEquals(now, viewModel.latestRecord.value?.timestamp)
        assertEquals(120, viewModel.latestRecord.value?.sys)
        assertEquals(80, viewModel.latestRecord.value?.dia)
        assertEquals(72, viewModel.latestRecord.value?.ppm)
    }

    @Test
    fun save_withOutOfRangeValue_isBlockedAndFormStaysOpen() {
        nextResult = ExtractionResult.Success(validVitals)
        viewModel.onPhotoSelected("content://photo")

        viewModel.onFormSaved(validDraft.copy(sys = "300"))

        assertEquals(UiState.FormReady(validDraft), viewModel.uiState.value)
        assertNull(viewModel.latestRecord.value)
    }

    @Test
    fun save_withNonIntegerValue_isBlocked() {
        nextResult = ExtractionResult.Success(validVitals)
        viewModel.onPhotoSelected("content://photo")

        viewModel.onFormSaved(validDraft.copy(dia = "80.5"))

        assertNull(viewModel.latestRecord.value)
    }

    @Test
    fun cancelForm_keepsLatestRecord() {
        saveValidReading()
        val previous = viewModel.latestRecord.value

        nextResult = ExtractionResult.Success(validVitals.copy(sys = 130))
        viewModel.onPhotoSelected("content://photo")
        viewModel.onFormCancelled()

        assertEquals(UiState.Idle, viewModel.uiState.value)
        assertEquals(previous, viewModel.latestRecord.value)
    }

    @Test
    fun cameraPermissionDenied_showsPermissionErrorWithoutLoading() {
        viewModel.onAddRecordClicked()
        viewModel.onCameraPermissionDenied()

        assertEquals(UiState.Error(ErrorReason.CameraPermissionDenied), viewModel.uiState.value)
        assertNull(viewModel.latestRecord.value)
    }

    @Test
    fun cancelledPicker_returnsToIdleAndKeepsLatestRecord() {
        saveValidReading()
        val previous = viewModel.latestRecord.value

        viewModel.onAddRecordClicked()
        viewModel.onPhotoCancelled()

        assertEquals(UiState.Idle, viewModel.uiState.value)
        assertEquals(previous, viewModel.latestRecord.value)
    }

    /** Runs one successful extraction and saves it, leaving the VM with a latest record. */
    private fun saveValidReading() {
        nextResult = ExtractionResult.Success(validVitals)
        viewModel.onPhotoSelected("content://photo")
        viewModel.onFormSaved(validDraft)
    }

    // --- Strategy selection, timing and run log ---

    private var fakeNanos = 0L
    private val strategies = mutableListOf<ExtractionStrategy>()
    private val timedViewModel = BloodPressureViewModel(
        pipeline = { _ ->
            fakeNanos += 2_500_000_000L // the pipeline "takes" 2.5 s
            nextResult
        },
        clock = { now },
        onStrategyChanged = { strategies += it },
        nanoTime = { fakeNanos },
    )

    @Test
    fun selectingAStrategy_updatesStateAndNotifiesTheExtractor() {
        assertEquals(ExtractionStrategy.Auto, timedViewModel.strategy.value)

        timedViewModel.onStrategySelected(ExtractionStrategy.Ocr)

        assertEquals(ExtractionStrategy.Ocr, timedViewModel.strategy.value)
        assertEquals(listOf(ExtractionStrategy.Ocr), strategies)
    }

    @Test
    fun everyRun_isLoggedWithItsTimeStrategyAndValues() {
        timedViewModel.onStrategySelected(ExtractionStrategy.Gemma)
        nextResult = ExtractionResult.Success(validVitals, ExtractionStrategy.Gemma)

        timedViewModel.onPhotoSelected("content://photo")

        val run = timedViewModel.runs.value.single()
        assertEquals(ExtractionStrategy.Gemma, run.strategy)
        assertEquals(ExtractionStrategy.Gemma, run.source)
        assertEquals(2500L, run.elapsedMillis)
        assertEquals(RunOutcome.Read, run.outcome)
        assertEquals(validVitals, run.vitals)
    }

    @Test
    fun failedAndUnavailableRuns_areLoggedToo() {
        nextResult = ExtractionResult.Failed
        timedViewModel.onPhotoSelected("content://photo")
        timedViewModel.onErrorShown()
        nextResult = ExtractionResult.Unsupported
        timedViewModel.onPhotoSelected("content://photo")

        assertEquals(
            listOf(RunOutcome.Unavailable, RunOutcome.Failed),
            timedViewModel.runs.value.map { it.outcome },
        )
    }

    @Test
    fun runLog_keepsOnlyTheNewestRunsFirst() {
        nextResult = ExtractionResult.Failed
        repeat(MAX_RUNS_KEPT + 3) {
            timedViewModel.onPhotoSelected("content://photo")
            timedViewModel.onErrorShown()
        }

        assertEquals(MAX_RUNS_KEPT, timedViewModel.runs.value.size)
    }

    @Test
    fun rerun_isOfferedAfterAPhotoAndSendsTheLastPhotoMarker() {
        val photos = mutableListOf<String>()
        val viewModel = BloodPressureViewModel(pipeline = { photo ->
            photos += photo
            ExtractionResult.Success(validVitals)
        })
        assertEquals(false, viewModel.canRerun.value)

        viewModel.onPhotoSelected("content://photo")
        viewModel.onFormCancelled()
        viewModel.onRerunClicked()

        assertEquals(true, viewModel.canRerun.value)
        assertEquals(listOf("content://photo", RERUN_LAST_PHOTO), photos)
    }

    @Test
    fun unreadableImage_isNotLoggedAndDoesNotOfferRerun() {
        nextResult = ExtractionResult.ImageUnreadable

        timedViewModel.onPhotoSelected("content://photo")

        assertEquals(emptyList<RunInfo>(), timedViewModel.runs.value)
        assertEquals(false, timedViewModel.canRerun.value)
    }

    @Test
    fun gemmaNotAvailable_asksToDownloadTheModel() {
        timedViewModel.onStrategySelected(ExtractionStrategy.Gemma)
        nextResult = ExtractionResult.Unsupported

        timedViewModel.onPhotoSelected("content://photo")

        assertEquals(UiState.Error(ErrorReason.ModelNotDownloaded), timedViewModel.uiState.value)
    }

    @Test
    fun formatElapsed_showsSecondsThenMinutes() {
        assertEquals("0.4 s", formatElapsed(400))
        assertEquals("8.4 s", formatElapsed(8_400))
        assertEquals("1 min 5 s", formatElapsed(65_000))
    }

    @Test
    fun failureWithAReason_isShownAsAnErrorAndKeptInTheRunLog() {
        nextResult = ExtractionResult.FailedWith("no DIA label")

        timedViewModel.onPhotoSelected("content://photo")

        assertEquals(UiState.Error(ErrorReason.ExtractionFailed), timedViewModel.uiState.value)
        val run = timedViewModel.runs.value.single()
        assertEquals(RunOutcome.Failed, run.outcome)
        assertEquals("no DIA label", run.note)
    }
}
