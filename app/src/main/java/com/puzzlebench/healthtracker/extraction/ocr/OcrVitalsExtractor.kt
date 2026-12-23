package com.puzzlebench.healthtracker.extraction.ocr

import android.graphics.Bitmap
import android.graphics.Color
import com.google.android.gms.tasks.Task
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.Text
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.TextRecognizer
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.puzzlebench.healthtracker.domain.ExtractionResult
import com.puzzlebench.healthtracker.domain.ExtractionStrategy
import com.puzzlebench.healthtracker.domain.VitalsExtractor
import com.puzzlebench.healthtracker.extraction.ocr.segments.Box
import com.puzzlebench.healthtracker.extraction.ocr.segments.GrayImage
import com.puzzlebench.healthtracker.extraction.ocr.segments.SevenSegmentDecoder
import kotlin.coroutines.cancellation.CancellationException
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.suspendCancellableCoroutine

/**
 * Fallback for devices without Gemini Nano. Uses ML Kit text recognition (bundled Latin model, no
 * network) in two ways:
 *
 * 1. Monitors light their digits as seven separate segments, which text recognition misreads. It does
 *    find the SYS / DIA / PULSE labels, so their positions go to [SevenSegmentDecoder], which reads
 *    the digits next to them.
 * 2. If the labels are not found, [SevenSegmentDecoder.decodeUnlabeled] looks for the three stacked rows
 *    of digits directly in the picture.
 * 3. If that finds nothing either, the recognised text goes to [VitalsOcrParser], which works for
 *    displays printed in a normal font.
 */
class OcrVitalsExtractor(
    private val recognizer: TextRecognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS),
) : VitalsExtractor {

    override suspend fun extract(bitmap: Bitmap): ExtractionResult {
        return try {
            val text = recognizer.process(InputImage.fromBitmap(bitmap, 0)).await()
            val lines = text.textBlocks.flatMap { it.lines }

            val search = findLabels(lines)
            val gray = bitmap.toGrayImage()
            // Labels found: read the digits left of each. Otherwise (or if that fails) look for three
            // stacked rows of seven-segment digits without needing the labels.
            val fromSegments = search.boxes?.let { (sys, dia, pulse) ->
                SevenSegmentDecoder.decode(gray, sys, dia, pulse)
            } ?: SevenSegmentDecoder.decodeUnlabeled(gray)
            val sorted = lines
                // Read top to bottom, then left to right, whatever order ML Kit grouped the blocks in.
                .sortedWith(
                    compareBy(
                        { it.boundingBox?.centerY() ?: Int.MAX_VALUE },
                        { it.boundingBox?.left ?: Int.MAX_VALUE },
                    ),
                )
                .map { it.text }
            val vitals = fromSegments ?: VitalsOcrParser.parse(sorted)
            if (vitals != null) {
                ExtractionResult.Success(vitals, ExtractionStrategy.Ocr)
            } else {
                val why = search.problem ?: "digits not matched"
                ExtractionResult.FailedWith("$why; text: ${sorted.joinToString(" | ").take(70)}")
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            ExtractionResult.FailedWith("${e.javaClass.simpleName}: ${e.message}".take(90))
        }
    }

    override fun close() {
        recognizer.close()
    }

    private class LabelSearch(val boxes: Triple<Box, Box, Box>?, val problem: String?)

    /** The SYS, DIA and PULSE label boxes, if each was found once and they stack top to bottom. */
    private fun findLabels(lines: List<Text.Line>): LabelSearch {
        val missing = mutableListOf<String>()
        fun find(name: String, isLabel: (String) -> Boolean): Box? {
            val matches = lines.filter { isLabel(it.text.uppercase()) }.mapNotNull { it.boundingBox }
            if (matches.size != 1) missing += if (matches.isEmpty()) "no $name label" else "$name label x${matches.size}"
            return matches.singleOrNull()?.let { Box(it.left, it.top, it.right, it.bottom) }
        }
        val sys = find("SYS") { it.contains("SYS") }
        val dia = find("DIA") { it.contains("DIA") }
        val pulse = find("PULSE") { it.contains("PUL") || it.contains("PPM") || it.contains("BPM") }
        if (sys == null || dia == null || pulse == null) return LabelSearch(null, missing.joinToString(", "))
        if (!(sys.centerY < dia.centerY && dia.centerY < pulse.centerY)) {
            return LabelSearch(null, "labels not stacked SYS, DIA, PULSE")
        }
        return LabelSearch(Triple(sys, dia, pulse), null)
    }

    private fun Bitmap.toGrayImage(): GrayImage {
        val argb = IntArray(width * height)
        getPixels(argb, 0, width, 0, 0, width, height)
        val luma = IntArray(argb.size) {
            val c = argb[it]
            (Color.red(c) * 3 + Color.green(c) * 6 + Color.blue(c)) / 10
        }
        return GrayImage(width, height, luma)
    }
}

private suspend fun <T> Task<T>.await(): T = suspendCancellableCoroutine { continuation ->
    addOnSuccessListener { continuation.resume(it) }
    addOnFailureListener { continuation.resumeWithException(it) }
}
