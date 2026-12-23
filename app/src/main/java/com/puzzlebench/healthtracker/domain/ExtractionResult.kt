package com.puzzlebench.healthtracker.domain

sealed interface ExtractionResult {
    /** [source] is the extractor that read the values, when the extractor reports it. */
    data class Success(val vitals: ExtractedVitals, val source: ExtractionStrategy? = null) : ExtractionResult
    /** The device cannot run on-device Gemini Nano with structured output. */
    data object Unsupported : ExtractionResult
    /** The model ran but the output was missing, invalid, or the model is not ready. */
    data object Failed : ExtractionResult
    /** Same as [Failed], with the reason, which the run log shows. */
    data class FailedWith(val detail: String) : ExtractionResult
    /** The photo could not be decoded. */
    data object ImageUnreadable : ExtractionResult
}

/** True for [ExtractionResult.Failed] and [ExtractionResult.FailedWith]. */
val ExtractionResult.isFailure: Boolean
    get() = this == ExtractionResult.Failed || this is ExtractionResult.FailedWith
