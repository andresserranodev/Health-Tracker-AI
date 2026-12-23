package com.puzzlebench.healthtracker.extraction.ocr

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import androidx.core.graphics.scale
import androidx.test.platform.app.InstrumentationRegistry
import com.puzzlebench.healthtracker.domain.ExtractedVitals
import com.puzzlebench.healthtracker.domain.ExtractionResult
import com.puzzlebench.healthtracker.domain.ExtractionStrategy
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

/** Runs the real ML Kit text recognition, so it needs a device or emulator. */
class OcrVitalsExtractorTest {

    @Test
    fun extract_readsSevenSegmentHomeLifePhoto() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().context
        val bitmap = context.assets.open("homelife_114_76_64.jpg").use { BitmapFactory.decodeStream(it) }
        val extractor = OcrVitalsExtractor()

        val result = extractor.extract(bitmap)
        extractor.close()

        assertEquals(ExtractionResult.Success(ExtractedVitals(sys = 114, dia = 76, ppm = 64), ExtractionStrategy.Ocr), result)
    }

    @Test
    fun extract_readsThePhotoEvenWhenTheLabelsAreHidden() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().context
        val photo = context.assets.open("homelife_114_76_64.jpg").use { BitmapFactory.decodeStream(it) }
        val hidden = photo.copy(Bitmap.Config.ARGB_8888, true)
        // Paint over the SYS / DIA / PULSE label strip so text recognition cannot find the labels.
        Canvas(hidden).drawRect(795f, 480f, hidden.width.toFloat(), 1000f, Paint().apply { color = Color.rgb(40, 40, 40) })
        // The app scales photos to 1024 px on the long side before extracting.
        val scale = 1024f / maxOf(hidden.width, hidden.height)
        val scaled = hidden.scale((hidden.width * scale).toInt(), (hidden.height * scale).toInt())
        val extractor = OcrVitalsExtractor()

        val result = extractor.extract(scaled)
        extractor.close()

        assertEquals(ExtractionResult.Success(ExtractedVitals(sys = 114, dia = 76, ppm = 64), ExtractionStrategy.Ocr), result)
    }
}
