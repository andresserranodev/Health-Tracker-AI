package com.puzzlebench.healthtracker.domain

import android.graphics.Bitmap

interface VitalsExtractor {
    suspend fun extract(bitmap: Bitmap): ExtractionResult
    fun close()
}
