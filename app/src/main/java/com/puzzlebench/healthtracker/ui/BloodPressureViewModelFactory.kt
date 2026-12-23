package com.puzzlebench.healthtracker.ui

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.puzzlebench.healthtracker.domain.ExtractionResult
import com.puzzlebench.healthtracker.domain.VitalsExtractor
import com.puzzlebench.healthtracker.download.GemmaModelStore
import com.puzzlebench.healthtracker.extraction.StrategyVitalsExtractor
import com.puzzlebench.healthtracker.extraction.gemma.GemmaVitalsExtractor
import com.puzzlebench.healthtracker.extraction.nano.GeminiNanoVitalsExtractor
import com.puzzlebench.healthtracker.extraction.ocr.OcrVitalsExtractor
import com.puzzlebench.healthtracker.imaging.ImageProcessor

fun bloodPressureViewModelFactory(context: Context): ViewModelProvider.Factory = viewModelFactory {
    initializer {
        // Auto: Gemini Nano first. Without it: Gemma 4 E2B if the user downloaded it, and on-device OCR
        // when Gemma is missing or cannot read the photo. The user can also pin one extractor.
        val appContext = context.applicationContext
        val extractor = StrategyVitalsExtractor(
            geminiNano = GeminiNanoVitalsExtractor(),
            gemma = GemmaVitalsExtractor(GemmaModelStore.get(appContext), appContext.cacheDir),
            ocr = OcrVitalsExtractor(),
        )
        val images = ImageProcessor(appContext)
        val lastPhoto = LastPhoto()
        BloodPressureViewModel(
            pipeline = { photo -> extractFromPhoto(photo, images, extractor, lastPhoto) },
            release = extractor::close,
            onStrategyChanged = { extractor.strategy = it },
        )
    }
}

/** The previous photo, kept in memory (about 3 MB) so another strategy can be tried on it. */
private class LastPhoto {
    @Volatile
    var bitmap: Bitmap? = null
}

private suspend fun extractFromPhoto(
    photo: String,
    images: ImageProcessor,
    extractor: VitalsExtractor,
    lastPhoto: LastPhoto,
): ExtractionResult {
    val bitmap = if (photo == RERUN_LAST_PHOTO) {
        lastPhoto.bitmap
    } else {
        val uri = Uri.parse(photo)
        images.load(uri).also {
            // The bitmap is all extraction needs, so the camera capture file can go now.
            images.discard(uri)
            lastPhoto.bitmap = it
        }
    }
    return bitmap?.let { extractor.extract(it) } ?: ExtractionResult.ImageUnreadable
}
