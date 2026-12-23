package com.puzzlebench.healthtracker.extraction

import com.puzzlebench.healthtracker.domain.ExtractedVitals
import com.puzzlebench.healthtracker.domain.ExtractionResult
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FallbackVitalsExtractorTest {

    private val expected = ExtractedVitals(sys = 120, dia = 80, ppm = 72)

    @Test
    fun withFallback_usesFallbackOnlyWhenPrimaryUnsupported() = runTest {
        val fallbackResult = ExtractionResult.Success(expected)

        assertEquals(
            fallbackResult,
            withFallback(primary = { ExtractionResult.Unsupported }, fallback = { fallbackResult }),
        )
    }

    @Test
    fun withFallback_keepsPrimaryResultOtherwise() = runTest {
        var fallbackCalled = false
        val fallback: suspend () -> ExtractionResult = {
            fallbackCalled = true
            ExtractionResult.Success(expected)
        }

        assertEquals(ExtractionResult.Failed, withFallback({ ExtractionResult.Failed }, fallback))
        assertEquals(
            ExtractionResult.Success(expected),
            withFallback({ ExtractionResult.Success(expected) }, fallback),
        )
        assertTrue(!fallbackCalled)
    }

    @Test
    fun withFallback_usesFallbackOnFailureOnlyWhenAsked() = runTest {
        val rescue = ExtractionResult.Success(expected)

        assertEquals(ExtractionResult.Failed, withFallback({ ExtractionResult.Failed }, { rescue }))
        assertEquals(rescue, withFallback({ ExtractionResult.Failed }, { rescue }, alsoOnFailure = true))
        assertEquals(
            ExtractionResult.ImageUnreadable,
            withFallback({ ExtractionResult.ImageUnreadable }, { rescue }, alsoOnFailure = true),
        )
    }
}
