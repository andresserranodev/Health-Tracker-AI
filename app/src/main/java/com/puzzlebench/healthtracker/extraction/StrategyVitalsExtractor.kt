package com.puzzlebench.healthtracker.extraction

import android.graphics.Bitmap
import com.puzzlebench.healthtracker.domain.ExtractionResult
import com.puzzlebench.healthtracker.domain.ExtractionStrategy
import com.puzzlebench.healthtracker.domain.VitalsExtractor

/**
 * Runs the extractor the user picked. [ExtractionStrategy.Auto] tries Gemini Nano, then Gemma (if
 * downloaded), then OCR; the others run only that extractor, so their results and times can be
 * compared. A picked extractor that is not available answers [ExtractionResult.Unsupported].
 */
class StrategyVitalsExtractor(
    private val geminiNano: VitalsExtractor,
    private val gemma: VitalsExtractor,
    private val ocr: VitalsExtractor,
) : VitalsExtractor {

    @Volatile
    var strategy: ExtractionStrategy = ExtractionStrategy.Auto

    private val auto = FallbackVitalsExtractor(
        primary = geminiNano,
        fallback = FallbackVitalsExtractor(primary = gemma, fallback = ocr, alsoOnFailure = true),
    )

    override suspend fun extract(bitmap: Bitmap): ExtractionResult = when (strategy) {
        ExtractionStrategy.Auto -> auto.extract(bitmap)
        ExtractionStrategy.GeminiNano -> geminiNano.extract(bitmap)
        ExtractionStrategy.Gemma -> gemma.extract(bitmap)
        ExtractionStrategy.Ocr -> ocr.extract(bitmap)
    }

    override fun close() {
        geminiNano.close()
        gemma.close()
        ocr.close()
    }
}
