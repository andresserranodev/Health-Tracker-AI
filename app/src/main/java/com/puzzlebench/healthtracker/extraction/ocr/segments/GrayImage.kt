package com.puzzlebench.healthtracker.extraction.ocr.segments

/** Grayscale picture, one brightness value (0..255) per pixel, row by row. */
class GrayImage(val width: Int, val height: Int, val luma: IntArray) {
    init {
        require(luma.size == width * height) { "luma size must be width * height" }
    }
}

/** A label's bounding box in image pixels (right and bottom exclusive). */
data class Box(val left: Int, val top: Int, val right: Int, val bottom: Int) {
    val centerY: Int get() = (top + bottom) / 2
}
