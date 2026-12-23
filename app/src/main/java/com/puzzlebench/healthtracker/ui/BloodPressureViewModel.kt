package com.puzzlebench.healthtracker.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.puzzlebench.healthtracker.domain.BloodPressureRecord
import com.puzzlebench.healthtracker.domain.ExtractionResult
import com.puzzlebench.healthtracker.domain.ExtractionStrategy
import com.puzzlebench.healthtracker.domain.RunInfo
import com.puzzlebench.healthtracker.domain.RunOutcome
import com.puzzlebench.healthtracker.domain.VitalField
import com.puzzlebench.healthtracker.domain.parseVital
import java.time.LocalDateTime
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Runs one photo (identified by its URI string) through image loading and extraction.
 * [RERUN_LAST_PHOTO] asks for the photo from the previous run, to try another strategy on it.
 */
typealias ExtractionPipeline = suspend (photo: String) -> ExtractionResult

const val RERUN_LAST_PHOTO = "healthtracker:last-photo"

/** How many runs the comparison log keeps. */
const val MAX_RUNS_KEPT = 6

class BloodPressureViewModel(
    private val pipeline: ExtractionPipeline,
    private val release: () -> Unit = {},
    private val clock: () -> LocalDateTime = { LocalDateTime.now() },
    /** Told whenever the user picks another strategy, so the extractor can follow. */
    private val onStrategyChanged: (ExtractionStrategy) -> Unit = {},
    private val nanoTime: () -> Long = System::nanoTime,
) : ViewModel() {

    private val _strategy = MutableStateFlow(ExtractionStrategy.Auto)
    val strategy: StateFlow<ExtractionStrategy> = _strategy.asStateFlow()

    /** Recent runs, newest first, with the time each took: the way to compare strategies. */
    private val _runs = MutableStateFlow<List<RunInfo>>(emptyList())
    val runs: StateFlow<List<RunInfo>> = _runs.asStateFlow()

    /** True once a photo has been processed, so it can be run again with another strategy. */
    private val _canRerun = MutableStateFlow(false)
    val canRerun: StateFlow<Boolean> = _canRerun.asStateFlow()

    private val _latestRecord = MutableStateFlow<BloodPressureRecord?>(null)
    val latestRecord: StateFlow<BloodPressureRecord?> = _latestRecord.asStateFlow()

    private val _uiState = MutableStateFlow<UiState>(UiState.Idle)
    val uiState: StateFlow<UiState> = _uiState.asStateFlow()

    fun onAddRecordClicked() {
        if (_uiState.value == UiState.Loading) return
        _uiState.value = UiState.PickingSource
    }

    /** The source dialog was dismissed, or a source was chosen and is about to open. */
    fun onSourceDismissed() {
        if (_uiState.value == UiState.PickingSource) _uiState.value = UiState.Idle
    }

    /** The camera or gallery returned no photo. The latest record is left unchanged. */
    fun onPhotoCancelled() {
        if (_uiState.value != UiState.Loading) _uiState.value = UiState.Idle
    }

    fun onCameraPermissionDenied() {
        _uiState.value = UiState.Error(ErrorReason.CameraPermissionDenied)
    }

    fun onCameraUnavailable() {
        _uiState.value = UiState.Error(ErrorReason.CameraUnavailable)
    }

    fun onStrategySelected(strategy: ExtractionStrategy) {
        if (_uiState.value == UiState.Loading) return
        _strategy.value = strategy
        onStrategyChanged(strategy)
    }

    /** Processes the previous photo again, with the strategy selected now. */
    fun onRerunClicked() {
        if (_canRerun.value) onPhotoSelected(RERUN_LAST_PHOTO)
    }

    fun onPhotoSelected(photo: String) {
        if (_uiState.value == UiState.Loading) return
        _uiState.value = UiState.Loading
        val strategy = _strategy.value
        viewModelScope.launch {
            val started = nanoTime()
            val result = try {
                pipeline(photo)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                ExtractionResult.Failed
            }
            val elapsedMillis = (nanoTime() - started) / 1_000_000
            if (result != ExtractionResult.ImageUnreadable) {
                _canRerun.value = true
                recordRun(strategy, result, elapsedMillis)
            }
            _uiState.value = when (result) {
                is ExtractionResult.Success -> with(result.vitals) {
                    UiState.FormReady(RecordDraft(sys.toString(), dia.toString(), ppm.toString()))
                }
                ExtractionResult.Unsupported -> UiState.Error(
                    if (strategy == ExtractionStrategy.Gemma) ErrorReason.ModelNotDownloaded else ErrorReason.Unsupported,
                )
                ExtractionResult.ImageUnreadable -> UiState.Error(ErrorReason.ImageUnreadable)
                ExtractionResult.Failed, is ExtractionResult.FailedWith -> UiState.Error(ErrorReason.ExtractionFailed)
            }
        }
    }

    private fun recordRun(strategy: ExtractionStrategy, result: ExtractionResult, elapsedMillis: Long) {
        val run = RunInfo(
            strategy = strategy,
            source = (result as? ExtractionResult.Success)?.source,
            elapsedMillis = elapsedMillis,
            outcome = when (result) {
                is ExtractionResult.Success -> RunOutcome.Read
                ExtractionResult.Unsupported -> RunOutcome.Unavailable
                else -> RunOutcome.Failed
            },
            vitals = (result as? ExtractionResult.Success)?.vitals,
            note = (result as? ExtractionResult.FailedWith)?.detail,
        )
        _runs.value = (listOf(run) + _runs.value).take(MAX_RUNS_KEPT)
    }

    /** Save is accepted only when all three values are valid. Otherwise the form stays open. */
    fun onFormSaved(draft: RecordDraft) {
        val sys = parseVital(VitalField.SYS, draft.sys) ?: return
        val dia = parseVital(VitalField.DIA, draft.dia) ?: return
        val ppm = parseVital(VitalField.PPM, draft.ppm) ?: return
        _latestRecord.value = BloodPressureRecord(clock(), sys, dia, ppm)
        _uiState.value = UiState.Idle
    }

    fun onFormCancelled() {
        _uiState.value = UiState.Idle
    }

    fun onErrorShown() {
        if (_uiState.value is UiState.Error) _uiState.value = UiState.Idle
    }

    override fun onCleared() {
        release()
    }
}
