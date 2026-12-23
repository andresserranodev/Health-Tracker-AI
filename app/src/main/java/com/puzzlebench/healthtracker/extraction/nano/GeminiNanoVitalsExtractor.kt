package com.puzzlebench.healthtracker.extraction.nano

import android.graphics.Bitmap
import com.google.mlkit.genai.common.DownloadStatus
import com.google.mlkit.genai.common.ExperimentalGenAiApi
import com.google.mlkit.genai.common.FeatureStatus
import com.google.mlkit.genai.common.GenAiException
import com.google.mlkit.genai.prompt.Feature
import com.google.mlkit.genai.prompt.Generation
import com.google.mlkit.genai.prompt.GenerativeModel
import com.google.mlkit.genai.prompt.ImagePart
import com.google.mlkit.genai.prompt.TextPart
import com.google.mlkit.genai.prompt.generateContentRequest
import com.google.mlkit.genai.prompt.generateTypedContentRequest
import com.puzzlebench.healthtracker.domain.ExtractedVitals
import com.puzzlebench.healthtracker.domain.ExtractionResult
import com.puzzlebench.healthtracker.domain.ExtractionStrategy
import com.puzzlebench.healthtracker.domain.VitalsExtractor

/**
 * On-device extraction with Gemini Nano through the ML Kit Prompt API.
 * Uses Structured Output so the response is parsed straight into [ExtractedVitals].
 * Never calls a cloud API.
 */
@OptIn(ExperimentalGenAiApi::class)
class GeminiNanoVitalsExtractor(
    private val model: GenerativeModel = Generation.getClient(),
) : VitalsExtractor {

    override suspend fun extract(bitmap: Bitmap): ExtractionResult {
        try {
            ensureModelReady()?.let { return it }
            if (!model.getAvailableFeatures().contains(Feature.STRUCTURED_OUTPUT)) {
                return ExtractionResult.Unsupported
            }

            val baseRequest = generateContentRequest(ImagePart(bitmap), TextPart(PROMPT)) {
                temperature = 0f
            }
            val typedRequest = generateTypedContentRequest(baseRequest, ExtractedVitals::class)
            val vitals = model.generateContent(typedRequest).candidates.firstOrNull()?.response
                ?: return ExtractionResult.Failed
            return ExtractionResult.Success(vitals, ExtractionStrategy.GeminiNano)
        } catch (e: GenAiException) {
            return ExtractionResult.Failed
        }
    }

    override fun close() {
        model.close()
    }

    /** Returns null when the model is ready, otherwise the reason it is not. */
    private suspend fun ensureModelReady(): ExtractionResult? = when (model.checkStatus()) {
        FeatureStatus.AVAILABLE -> null
        FeatureStatus.DOWNLOADABLE -> downloadModel()
        FeatureStatus.DOWNLOADING -> ExtractionResult.Failed
        else -> ExtractionResult.Unsupported
    }

    private suspend fun downloadModel(): ExtractionResult? {
        var completed = false
        model.download().collect { status ->
            if (status == DownloadStatus.DownloadCompleted) completed = true
        }
        return if (completed) null else ExtractionResult.Failed
    }

    private companion object {
        const val PROMPT =
            "This image shows a blood pressure monitor display. " +
                "Read the systolic pressure (SYS, top number), the diastolic pressure (DIA, bottom number) " +
                "and the pulse rate (PPM, beats per minute). Use only the numbers shown on the display."
    }
}
