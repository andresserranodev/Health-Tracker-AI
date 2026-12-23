package com.puzzlebench.healthtracker.imaging

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import androidx.core.content.FileProvider
import androidx.core.graphics.scale
import androidx.exifinterface.media.ExifInterface
import java.io.File
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Creates camera capture targets, decodes photos into bitmaps scaled for the model,
 * and deletes camera captures once they are no longer needed.
 */
class ImageProcessor(private val context: Context) {

    private val authority = "${context.packageName}.fileprovider"

    /** A FileProvider URI for a new camera capture in the app cache. */
    fun newCaptureUri(): Uri {
        val dir = File(context.cacheDir, CAPTURE_DIR).apply { mkdirs() }
        val file = File.createTempFile("bp_", ".jpg", dir)
        return FileProvider.getUriForFile(context, authority, file)
    }

    /** Deletes the file behind a camera capture URI. Gallery URIs are left alone. */
    fun discard(uri: Uri) {
        if (uri.authority != authority) return
        val name = uri.lastPathSegment ?: return
        File(context.cacheDir, "$CAPTURE_DIR/$name").delete()
    }

    /** Decodes [uri], applies EXIF rotation, and scales the long side down to [MAX_LONG_SIDE] px. */
    suspend fun load(uri: Uri): Bitmap? = withContext(Dispatchers.IO) {
        try {
            val probe = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            decode(uri, probe)
            if (probe.outWidth <= 0 || probe.outHeight <= 0) return@withContext null

            val options = BitmapFactory.Options().apply {
                inSampleSize = sampleSizeFor(maxOf(probe.outWidth, probe.outHeight))
            }
            val decoded = decode(uri, options) ?: return@withContext null
            scaleToLongSide(rotate(decoded, readRotation(uri)), MAX_LONG_SIDE)
        } catch (e: IOException) {
            null
        } catch (e: SecurityException) {
            null
        }
    }

    private fun decode(uri: Uri, options: BitmapFactory.Options): Bitmap? =
        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }

    private fun readRotation(uri: Uri): Int = try {
        context.contentResolver.openInputStream(uri)?.use { ExifInterface(it).rotationDegrees } ?: 0
    } catch (e: IOException) {
        0
    }

    private fun rotate(bitmap: Bitmap, degrees: Int): Bitmap {
        if (degrees == 0) return bitmap
        val matrix = Matrix().apply { postRotate(degrees.toFloat()) }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }

    private fun scaleToLongSide(bitmap: Bitmap, maxSide: Int): Bitmap {
        val longSide = maxOf(bitmap.width, bitmap.height)
        if (longSide <= maxSide) return bitmap
        val factor = maxSide.toFloat() / longSide
        return bitmap.scale(
            width = (bitmap.width * factor).toInt().coerceAtLeast(1),
            height = (bitmap.height * factor).toInt().coerceAtLeast(1),
        )
    }

    private fun sampleSizeFor(longSide: Int): Int {
        var sample = 1
        while (longSide / (sample * 2) >= MAX_LONG_SIDE) sample *= 2
        return sample
    }

    companion object {
        const val MAX_LONG_SIDE = 1024
        private const val CAPTURE_DIR = "captures"
    }
}
