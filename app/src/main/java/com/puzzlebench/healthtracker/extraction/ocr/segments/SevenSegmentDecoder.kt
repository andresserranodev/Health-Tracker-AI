package com.puzzlebench.healthtracker.extraction.ocr.segments

import com.puzzlebench.healthtracker.domain.ExtractedVitals
import com.puzzlebench.healthtracker.domain.VitalField

/**
 * Reads SYS, DIA and PPM from the lit seven-segment digits of a blood pressure monitor.
 *
 * General OCR cannot read these digits (the segments are separate and glow), but OCR does find
 * the small SYS / DIA / PULSE labels reliably. The labels give the rows; this decoder does the digits.
 *
 * For each row it:
 * 1. thresholds the area left of the label to find the lit segments,
 * 2. finds the digit block: the vertical run of lit rows at the label's height, and its rightmost
 *    group of columns,
 * 3. checks, for every plausible value, how well its seven-segment drawing agrees with the block.
 *
 * All three rows come from the same display, so they share one digit width and spacing. The decoder
 * picks the shared geometry that fits the three rows best, which stops a row from matching a wrong
 * number with a made-up geometry.
 *
 * It returns null whenever the match is weak or ambiguous, so a bad photo is an error, never a
 * wrong number. Pure Kotlin, so it is unit tested on the JVM.
 *
 * Expected layout: labels on the right of the digits, one row each, top to bottom (SYS, DIA, PULSE).
 */
object SevenSegmentDecoder {

    private const val MIN_SCORE = 0.93
    private const val MIN_MARGIN = 0.03
    private const val CANVAS_HEIGHT = 40
    private const val TOLERANCE = 3
    private const val SEGMENT_THICKNESS = 0.14

    // Segments a..g as bits 0..6: top, top-right, bottom-right, bottom, bottom-left, top-left, middle.
    private val DIGIT_SEGMENTS = intArrayOf(
        0b0111111, // 0
        0b0000110, // 1
        0b1011011, // 2
        0b1001111, // 3
        0b1100110, // 4
        0b1101101, // 5
        0b1111101, // 6
        0b0000111, // 7
        0b1111111, // 8
        0b1101111, // 9
    )

    private val PITCH_RATIOS = (0..10).map { 0.80 + it * 0.05 }
    private val WIDTH_RATIOS = (0..7).map { 0.50 + it * 0.05 }

    private val HORIZONTAL = setOf(0, 3, 6)
    private val STRETCHES = listOf(0.85, 0.92, 1.0, 1.08, 1.15)

    private val FIELDS = listOf(VitalField.SYS, VitalField.DIA, VitalField.PPM)

    /** Reads the three rows. [sys], [dia] and [pulse] are the label boxes, top to bottom. */
    fun decode(image: GrayImage, sys: Box, dia: Box, pulse: Box): ExtractedVitals? {
        val spacing = ((pulse.centerY - sys.centerY) / 2).takeIf { it > 0 } ?: return null
        val rows = listOf(sys, dia, pulse).map { label ->
            findDigitBlock(image, label, spacing)?.let(::toCanvas) ?: return null
        }
        return decodeRows(rows)
    }

    /**
     * Reads the three rows without knowing where the labels are, for photos where text recognition
     * misses them. It looks for three stacked bands of lit pixels of about the same height, takes
     * each band's rightmost tall group of lit columns as the end of its digits (the small label boxes
     * are not tall), and decodes them like [decode]. Returns null unless the picture looks like such a display.
     */
    fun decodeUnlabeled(image: GrayImage): ExtractedVitals? {
        val threshold = brightThreshold(image)
        val bands = findDigitBands(image, threshold) ?: return null
        val rows = bands.map { band ->
            val height = band.last - band.first + 1
            val right = lastTallPieceEnd(image, threshold, band) ?: return null
            val x1 = (right + 1).coerceAtMost(image.width)
            val x0 = (x1 - height * 4).coerceAtLeast(0)
            blockInRun(image, threshold, band, x0, x1)?.let(::toCanvas) ?: return null
        }
        return decodeRows(rows)
    }

    private fun decodeRows(rows: List<Canvas>): ExtractedVitals? {
        // One digit shape (width and spacing relative to height) for all rows: the one where the three
        // best matches add up highest. Each row may stretch it a little, since a photo taken at an
        // angle makes the rows look slightly different and the measured height is only approximate.
        var bestTotal = -Double.MAX_VALUE
        var bestScores: List<Map<Int, Double>>? = null
        for (pitchRatio in PITCH_RATIOS) for (widthRatio in WIDTH_RATIOS) {
            if (pitchRatio - widthRatio < 0.15) continue // digits would touch or overlap
            val scores = rows.mapIndexed { i, row ->
                // Per value, the best score over the allowed stretches of this row.
                val best = HashMap<Int, Double>()
                for (stretch in STRETCHES) {
                    for ((value, score) in scoreValues(row, FIELDS[i].range, pitchRatio * stretch, widthRatio * stretch)) {
                        if (score > (best[value] ?: -Double.MAX_VALUE)) best[value] = score
                    }
                }
                best
            }
            val total = scores.sumOf { it.values.max() }
            if (total > bestTotal) {
                bestTotal = total
                bestScores = scores
            }
        }

        val readings = bestScores?.map { pick(it) ?: return null } ?: return null
        val (s, d, p) = readings
        if (s <= d) return null
        return ExtractedVitals(sys = s, dia = d, ppm = p)
    }

    /** The best value, or null when its score is low or another value is nearly as good. */
    private fun pick(scores: Map<Int, Double>): Int? {
        val ranked = scores.entries.sortedByDescending { it.value }
        val best = ranked.firstOrNull() ?: return null
        val runnerUp = ranked.getOrNull(1)?.value ?: 0.0
        return best.key.takeIf { best.value >= MIN_SCORE && best.value - runnerUp >= MIN_MARGIN }
    }

    private class DigitBlock(val lit: Array<BooleanArray>, val height: Int)

    /** The digit block drawn on a canvas [CANVAS_HEIGHT] high; x grows leftwards from the block's right edge. */
    private class Canvas(
        val mask: Array<BooleanArray>,
        /** [mask] widened sideways by [TOLERANCE], to test vertical segments. */
        val nearSideways: Array<BooleanArray>,
        /** [mask] grown up and down by [TOLERANCE], to test horizontal segments. */
        val nearVertically: Array<BooleanArray>,
        val width: Int,
        val area: Int,
    )

    private fun findDigitBlock(image: GrayImage, label: Box, spacing: Int): DigitBlock? {
        // The label's rounded border starts a little left of its text, so keep clear of it.
        val x1 = (label.left - spacing / 5).coerceIn(0, image.width)
        val x0 = (x1 - spacing * 5 / 2).coerceAtLeast(0)
        val y0 = (label.centerY - spacing).coerceAtLeast(0)
        val y1 = (label.centerY + spacing).coerceAtMost(image.height)
        if (x1 - x0 < 8 || y1 - y0 < 8) return null

        // The glass around the digits glows, so a single Otsu split also keeps the glow.
        // Splitting the bright half again leaves only the lit segments.
        val threshold = otsu(image, x0, y0, x1, y1, from = otsu(image, x0, y0, x1, y1, from = 0))
        fun lit(x: Int, y: Int) = image.luma[y * image.width + x] >= threshold

        // Vertical run of lit rows that overlaps the label.
        val rowLit = BooleanArray(y1 - y0) { r ->
            var count = 0
            for (x in x0 until x1) if (lit(x, y0 + r)) count++
            count >= 2
        }
        val labelRows = label.top until label.bottom
        val run = runs(rowLit, maxGap = (spacing / 12).coerceAtLeast(2))
            .map { (it.first + y0)..(it.last + y0) }
            .maxByOrNull { overlap(it, labelRows) }
            ?.takeIf { overlap(it, labelRows) > 0 }
            ?: return null
        val height = run.last - run.first + 1
        if (height < spacing * 35 / 100 || height > spacing * 13 / 10) return null

        return blockInRun(image, threshold, run, x0, x1)
    }

    /** The rightmost group of lit columns between [x0] and [x1] inside the rows [run]. */
    private fun blockInRun(image: GrayImage, threshold: Int, run: IntRange, x0: Int, x1: Int): DigitBlock? {
        if (x1 - x0 < 4) return null
        val height = run.last - run.first + 1
        fun lit(x: Int, y: Int) = image.luma[y * image.width + x] >= threshold
        val minLit = (height * 8 / 100).coerceAtLeast(1)
        val colLit = BooleanArray(x1 - x0) { c ->
            var count = 0
            for (y in run) if (lit(x0 + c, y)) count++
            count >= minLit
        }
        val group = runs(colLit, maxGap = height * 3 / 2).lastOrNull() ?: return null
        val left = x0 + group.first
        val right = x0 + group.last
        val cells = Array(height) { r -> BooleanArray(right - left + 1) { c -> lit(left + c, run.first + r) } }
        return DigitBlock(cells, height)
    }

    /**
     * Lit-segment threshold for the whole picture: Otsu three times, each pass on the pixels above the last.
     * A bright screen background lies above the first two splits; only the lit segments are above the third.
     */
    private fun brightThreshold(image: GrayImage): Int {
        var threshold = 0
        repeat(3) { threshold = otsu(image, 0, 0, image.width, image.height, from = threshold) }
        return threshold
    }

    /**
     * Three stacked bands of rows with lit pixels, about the same height and close together: the
     * digit rows. Returns null when no such trio exists.
     */
    private fun findDigitBands(image: GrayImage, threshold: Int): List<IntRange>? {
        val rowLit = BooleanArray(image.height) { y ->
            var count = 0
            for (x in 0 until image.width) if (image.luma[y * image.width + x] >= threshold) count++
            count >= 3
        }
        val bands = runs(rowLit, maxGap = 2)
            .filter { (it.last - it.first + 1) in image.height * 3 / 100..image.height * 25 / 100 }
        var best: List<IntRange>? = null
        var bestTotal = 0
        for (i in 0..bands.size - 3) {
            val trio = bands.subList(i, i + 3)
            val heights = trio.map { it.last - it.first + 1 }
            if (heights.max() > heights.min() * 135 / 100) continue
            val gapsOk = (0..1).all { trio[it + 1].first - trio[it].last <= heights.max() }
            if (gapsOk && heights.sum() > bestTotal) {
                bestTotal = heights.sum()
                best = trio
            }
        }
        return best
    }

    /**
     * Right end of the last tall piece of lit columns in [band]. A piece is a run of lit columns with
     * almost no gap, and it is tall when its lit pixels span most of the band's height: a digit stroke
     * does, while label text, label borders, units and icons next to the digits do not.
     */
    private fun lastTallPieceEnd(image: GrayImage, threshold: Int, band: IntRange): Int? {
        val height = band.last - band.first + 1
        val minLit = (height * 4 / 100).coerceAtLeast(1)
        val colLit = BooleanArray(image.width) { x ->
            var count = 0
            for (y in band) if (image.luma[y * image.width + x] >= threshold) count++
            count >= minLit
        }
        val gap = (height / 40).coerceAtLeast(1)
        for (piece in runs(colLit, maxGap = gap).asReversed()) {
            if (piece.last - piece.first + 1 < 2) continue
            // Rows where the piece has lit pixels; its tallest unbroken stretch must cover most of the band
            // (two label boxes one above the other leave a gap between them, a digit stroke does not).
            val rowLit = BooleanArray(height) { r ->
                val y = band.first + r
                piece.any { x -> image.luma[y * image.width + x] >= threshold }
            }
            val tallest = runs(rowLit, maxGap = gap).maxOfOrNull { it.last - it.first + 1 } ?: 0
            if (tallest >= height * 60 / 100) return piece.last
        }
        return null
    }

    private fun toCanvas(block: DigitBlock): Canvas? {
        val h = CANVAS_HEIGHT
        val scale = block.height.toDouble() / h
        val blockWidth = block.lit[0].size
        val width = (blockWidth / scale).toInt().coerceAtLeast(1)
        val mask = Array(h) { BooleanArray(width) }
        var area = 0
        for (cy in 0 until h) for (cx in 0 until width) {
            val ys = (cy * scale).toInt() until maxOf(((cy + 1) * scale).toInt(), (cy * scale).toInt() + 1)
            val xs = (cx * scale).toInt() until maxOf(((cx + 1) * scale).toInt(), (cx * scale).toInt() + 1)
            var lit = 0
            var total = 0
            for (y in ys) for (x in xs) {
                val bx = blockWidth - 1 - x // x counts leftwards from the right edge
                if (bx < 0 || y >= block.height) continue
                total++
                if (block.lit[y][bx]) lit++
            }
            if (total > 0 && lit * 2 >= total) {
                mask[cy][cx] = true
                area++
            }
        }
        return if (area == 0) null else Canvas(mask, dilate(mask, TOLERANCE, 0), dilate(mask, 0, TOLERANCE), width, area)
    }

    /** Score (about 0..1) of every value in [range] for one row, for one digit width and spacing. */
    private fun scoreValues(row: Canvas, range: IntRange, pitchRatio: Double, widthRatio: Double): Map<Int, Double> {
        val h = CANVAS_HEIGHT
        val pitch = pitchRatio * h
        val digitWidth = widthRatio * h
        val thickness = SEGMENT_THICKNESS * h
        // A segment counts as lit when the mask is near its centre line (photos blur and slant digits).
        val sideways = { cx: Int, cy: Int -> cx in 0 until row.width && row.nearSideways[cy][cx + TOLERANCE] }
        val vertically = { cx: Int, cy: Int -> cx in 0 until row.width && row.nearVertically[cy][cx] }
        // fill[pos][segment]: share of that segment's centre line near lit pixels; pos 0 is the rightmost digit.
        val fill = Array(3) { pos ->
            DoubleArray(7) { seg ->
                segmentFill(seg, (pos * pitch).toInt(), digitWidth, thickness, h, if (seg in HORIZONTAL) vertically else sideways)
            }
        }
        // explained[pos][digit]: lit pixels that digit's lit segments account for (within the tolerance).
        val explained = Array(3) { pos ->
            IntArray(10) { d -> explainedPixels(row, DIGIT_SEGMENTS[d], (pos * pitch).toInt(), digitWidth, thickness) }
        }
        val result = HashMap<Int, Double>()
        for (value in range) {
            val digits = value.toString().reversed()
            var agreement = 0.0
            var explainedTotal = 0
            for ((pos, ch) in digits.withIndex()) {
                val on = DIGIT_SEGMENTS[ch - '0']
                var digitAgreement = 0.0
                for (seg in 0 until 7) {
                    val shouldBeLit = on shr seg and 1 == 1
                    val soft = if (shouldBeLit) fill[pos][seg] else 1 - fill[pos][seg]
                    // Mostly a hard yes/no per segment, so one wrong segment costs the same whatever
                    // the glow; the soft part only breaks ties.
                    val hard = if ((fill[pos][seg] >= 0.5) == shouldBeLit) 1.0 else 0.0
                    digitAgreement += 0.9 * hard + 0.1 * soft
                }
                agreement += digitAgreement / 7
                explainedTotal += explained[pos][ch - '0']
            }
            agreement /= digits.length
            // Lit pixels no segment of this candidate accounts for mean a segment or digit is missing from it.
            val unexplained = 1.0 - (explainedTotal.toDouble() / row.area).coerceAtMost(1.0)
            result[value] = agreement - unexplained
        }
        return result
    }

    /** Lit pixels within [TOLERANCE] of the lit segments of one digit placed [shift] canvas pixels from the right edge. */
    private fun explainedPixels(row: Canvas, segments: Int, shift: Int, w: Double, t: Double): Int {
        val h = CANVAS_HEIGHT
        val mid = h / 2.0
        val seen = Array(h) { BooleanArray(row.width) }
        var count = 0
        fun cover(u0: Double, u1: Double, y0: Double, y1: Double) {
            val xa = (shift + u0).toInt() - TOLERANCE
            val xb = Math.ceil(shift + u1).toInt() + TOLERANCE
            val ya = (y0.toInt() - TOLERANCE).coerceAtLeast(0)
            val yb = (Math.ceil(y1).toInt() + TOLERANCE).coerceAtMost(h)
            for (y in ya until yb) for (x in xa.coerceAtLeast(0) until xb.coerceAtMost(row.width)) {
                if (!seen[y][x]) {
                    seen[y][x] = true
                    if (row.mask[y][x]) count++
                }
            }
        }
        if (segments and 1 != 0) cover(0.0, w, 0.0, t) // a
        if (segments and 2 != 0) cover(0.0, t, 0.0, mid + t / 2) // b
        if (segments and 4 != 0) cover(0.0, t, mid - t / 2, h.toDouble()) // c
        if (segments and 8 != 0) cover(0.0, w, h - t, h.toDouble()) // d
        if (segments and 16 != 0) cover(w - t, w, mid - t / 2, h.toDouble()) // e
        if (segments and 32 != 0) cover(w - t, w, 0.0, mid + t / 2) // f
        if (segments and 64 != 0) cover(0.0, w, mid - t / 2, mid + t / 2) // g
        return count
    }

    /**
     * Share (0..1) of segment [seg]'s centre line that lies on lit pixels, for the digit whose right
     * edge is [shift] canvas pixels from the block's right edge. [lit] answers for a canvas pixel.
     */
    private fun segmentFill(
        seg: Int,
        shift: Int,
        digitWidth: Double,
        t: Double,
        h: Int,
        lit: (Int, Int) -> Boolean,
    ): Double {
        val mid = h / 2.0
        val left = digitWidth - t / 2 // centre of the left vertical segments
        val right = t / 2 // centre of the right vertical segments
        // Each segment as a line from (u0, y0) to (u1, y1), u counted leftwards from the digit's right edge.
        // Lines stop short of the corners so neighbouring segments do not bleed into each other: a horizontal
        // line is only widened vertically and a vertical one only sideways.
        val line = when (seg) {
            0 -> doubleArrayOf(t + 1, t / 2, digitWidth - t - 1, t / 2) // a: top
            1 -> doubleArrayOf(right, t + 1, right, mid - t / 2 - 1) // b: top-right
            2 -> doubleArrayOf(right, mid + t / 2 + 1, right, h - t - 1) // c: bottom-right
            3 -> doubleArrayOf(t + 1, h - t / 2, digitWidth - t - 1, h - t / 2) // d: bottom
            4 -> doubleArrayOf(left, mid + t / 2 + 1, left, h - t - 1) // e: bottom-left
            5 -> doubleArrayOf(left, t + 1, left, mid - t / 2 - 1) // f: top-left
            else -> doubleArrayOf(t + 1, mid, digitWidth - t - 1, mid) // g: middle
        }
        val samples = 12
        var hits = 0
        for (i in 0 until samples) {
            val f = (i + 0.5) / samples
            val cx = shift + (line[0] + (line[2] - line[0]) * f).toInt()
            val cy = (line[1] + (line[3] - line[1]) * f).toInt().coerceIn(0, h - 1)
            if (lit(cx, cy)) hits++
        }
        return hits.toDouble() / samples
    }

    /** [flags] grown by [rx] pixels sideways and [ry] up and down; the result is [rx] wider on each side. */
    private fun dilate(flags: Array<BooleanArray>, rx: Int, ry: Int): Array<BooleanArray> {
        val h = flags.size
        val w = flags[0].size
        val grown = Array(h) { BooleanArray(w + 2 * rx) }
        for (y in 0 until h) for (x in 0 until w) {
            if (!flags[y][x]) continue
            for (dy in -ry..ry) for (dx in -rx..rx) {
                val ny = y + dy
                if (ny in 0 until h) grown[ny][x + dx + rx] = true
            }
        }
        return grown
    }

    /** Otsu threshold over the pixels at or above [from]. */
    private fun otsu(image: GrayImage, x0: Int, y0: Int, x1: Int, y1: Int, from: Int): Int {
        val histogram = IntArray(256)
        for (y in y0 until y1) for (x in x0 until x1) {
            val v = image.luma[y * image.width + x].coerceIn(0, 255)
            if (v >= from) histogram[v]++
        }
        val total = histogram.sum()
        var sumAll = 0L
        for (i in 0..255) sumAll += i.toLong() * histogram[i]
        var weightBackground = 0
        var sumBackground = 0L
        var bestVariance = -1.0
        var best = 128
        for (t in 0..255) {
            weightBackground += histogram[t]
            if (weightBackground == 0) continue
            val weightForeground = total - weightBackground
            if (weightForeground == 0) break
            sumBackground += t.toLong() * histogram[t]
            val meanBackground = sumBackground.toDouble() / weightBackground
            val meanForeground = (sumAll - sumBackground).toDouble() / weightForeground
            val variance = weightBackground.toDouble() * weightForeground *
                (meanBackground - meanForeground) * (meanBackground - meanForeground)
            if (variance > bestVariance) {
                bestVariance = variance
                best = t + 1
            }
        }
        return best
    }

    /** Index ranges of consecutive true values, joining runs separated by at most [maxGap] false values. */
    private fun runs(flags: BooleanArray, maxGap: Int): List<IntRange> {
        val result = mutableListOf<IntRange>()
        var start = -1
        var lastOn = -1
        for (i in flags.indices) {
            if (!flags[i]) continue
            if (start == -1) {
                start = i
            } else if (i - lastOn - 1 > maxGap) {
                result += start..lastOn
                start = i
            }
            lastOn = i
        }
        if (start != -1) result += start..lastOn
        return result
    }

    private fun overlap(a: IntRange, b: IntRange): Int =
        (minOf(a.last, b.last) - maxOf(a.first, b.first) + 1).coerceAtLeast(0)
}
