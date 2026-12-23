package com.puzzlebench.healthtracker.ui

sealed interface UiState {
    data object Idle : UiState
    data object PickingSource : UiState
    data object Loading : UiState
    data class FormReady(val draft: RecordDraft) : UiState
    data class Error(val reason: ErrorReason) : UiState
}

/** Editable form values, kept as text so partially typed input is representable. */
data class RecordDraft(val sys: String, val dia: String, val ppm: String)

enum class ErrorReason {
    CameraPermissionDenied,
    CameraUnavailable,
    Unsupported,
    ImageUnreadable,
    ExtractionFailed,
    ModelNotDownloaded,
}
