package com.puzzlebench.healthtracker.extraction

import android.graphics.Bitmap
import com.puzzlebench.healthtracker.domain.ExtractionResult
import com.puzzlebench.healthtracker.domain.VitalsExtractor
import com.puzzlebench.healthtracker.domain.isFailure

/**
 * Tries [primary] and runs [fallback] when the primary cannot help: always when it answers
 * [ExtractionResult.Unsupported] (not available on this device), and also when it answers
 * a failure if [alsoOnFailure] is set. Any other result is returned as is.
 */
class FallbackVitalsExtractor(
    private val primary: VitalsExtractor,
    private val fallback: VitalsExtractor,
    private val alsoOnFailure: Boolean = false,
) : VitalsExtractor {

    override suspend fun extract(bitmap: Bitmap): ExtractionResult =
        withFallback(
            primary = { primary.extract(bitmap) },
            fallback = { fallback.extract(bitmap) },
            alsoOnFailure = alsoOnFailure,
        )

    override fun close() {
        primary.close()
        fallback.close()
    }
}

internal suspend fun withFallback(
    primary: suspend () -> ExtractionResult,
    fallback: suspend () -> ExtractionResult,
    alsoOnFailure: Boolean = false,
): ExtractionResult {
    val result = primary()
    val useFallback = result == ExtractionResult.Unsupported || (alsoOnFailure && result.isFailure)
    return if (useFallback) fallback() else result
}
