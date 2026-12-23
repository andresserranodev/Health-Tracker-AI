package com.puzzlebench.healthtracker.extraction.ocr.segments

import com.puzzlebench.healthtracker.domain.ExtractedVitals
import javax.imageio.ImageIO
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SevenSegmentDecoderTest {

    @Test
    fun decode_readsRealHomeLifePhoto() {
        val image = loadPhoto("/homelife_114_76_64.jpg")
        // Label boxes as ML Kit text recognition reports them for this photo.
        val result = SevenSegmentDecoder.decode(
            image,
            sys = Box(807, 529, 873, 563),
            dia = Box(838, 730, 904, 778),
            pulse = Box(812, 936, 908, 978),
        )

        assertEquals(ExtractedVitals(sys = 114, dia = 76, ppm = 64), result)
    }

    @Test
    fun decode_readsSyntheticDisplays() {
        val cases = listOf(
            Triple(120, 80, 72),
            Triple(99, 60, 45),
            Triple(140, 90, 110),
            Triple(108, 68, 58),
            Triple(135, 85, 100),
            Triple(118, 79, 63),
            Triple(160, 100, 88),
            Triple(101, 61, 51),
        )
        for ((sys, dia, ppm) in cases) {
            val display = SyntheticDisplay(sys, dia, ppm)
            assertEquals(
                "display $sys/$dia/$ppm",
                ExtractedVitals(sys, dia, ppm),
                SevenSegmentDecoder.decode(display.image, display.sysLabel, display.diaLabel, display.pulseLabel),
            )
        }
    }

    @Test
    fun decode_readsSlantedBlurredAndNoisyDisplays() {
        val display = SyntheticDisplay(sys = 127, dia = 84, ppm = 69, slant = 0.12, blur = 2, noise = 18)

        assertEquals(
            ExtractedVitals(127, 84, 69),
            SevenSegmentDecoder.decode(display.image, display.sysLabel, display.diaLabel, display.pulseLabel),
        )
    }

    @Test
    fun decode_returnsNullOnBlankImage() {
        val blank = GrayImage(1000, 1200, IntArray(1000 * 1200) { 90 })

        assertNull(
            SevenSegmentDecoder.decode(blank, Box(800, 300, 860, 340), Box(800, 500, 860, 540), Box(800, 700, 860, 740)),
        )
    }

    @Test
    fun decode_neverReturnsAWrongNumberOnDisplaysWithAMissingSegment() {
        // A dead segment can turn one digit into another; the decoder must then refuse or stay right.
        val display = SyntheticDisplay(sys = 120, dia = 80, ppm = 72, deadSegmentInSys = true)

        val result = SevenSegmentDecoder.decode(display.image, display.sysLabel, display.diaLabel, display.pulseLabel)

        assertTrue("got $result", result == null || result == ExtractedVitals(120, 80, 72))
    }

    @Test
    fun decode_isFastEnoughForAPhone() {
        val display = SyntheticDisplay(sys = 135, dia = 85, ppm = 100)
        val start = System.nanoTime()
        SevenSegmentDecoder.decode(display.image, display.sysLabel, display.diaLabel, display.pulseLabel)
        val millis = (System.nanoTime() - start) / 1_000_000

        assertTrue("took $millis ms", millis < 2000)
    }

    @Test
    fun decodeUnlabeled_readsRealPhotoWithoutLabels() {
        val image = loadPhoto("/homelife_114_76_64.jpg")
        // Paint over the label strip (SYS / DIA / PULSE and their boxes), as if text recognition had missed them.
        val masked = image.luma.copyOf()
        for (y in 480 until 1020) for (x in 795 until image.width) masked[y * image.width + x] = 40

        val result = SevenSegmentDecoder.decodeUnlabeled(GrayImage(image.width, image.height, masked))

        assertEquals(ExtractedVitals(sys = 114, dia = 76, ppm = 64), result)
    }

    @Test
    fun decodeUnlabeled_readsRealPhotoWithLabelsStillThere() {
        val image = loadPhoto("/homelife_114_76_64.jpg")

        val result = SevenSegmentDecoder.decodeUnlabeled(image)

        assertEquals(ExtractedVitals(114, 76, 64), result)
    }

    @Test
    fun decodeUnlabeled_readsSyntheticDisplays() {
        val cases = listOf(Triple(120, 80, 72), Triple(99, 60, 45), Triple(140, 90, 110), Triple(118, 79, 63))
        for ((sys, dia, ppm) in cases) {
            val display = SyntheticDisplay(sys, dia, ppm)
            assertEquals("display $sys/$dia/$ppm", ExtractedVitals(sys, dia, ppm), SevenSegmentDecoder.decodeUnlabeled(display.image))
        }
    }

    @Test
    fun decodeUnlabeled_returnsNullOnBlankImage() {
        val blank = GrayImage(1000, 1200, IntArray(1000 * 1200) { 90 })

        assertNull(SevenSegmentDecoder.decodeUnlabeled(blank))
    }

    @Test
    fun decodeUnlabeled_returnsNullOnThreePlainBars() {
        val width = 1000
        val height = 1200
        val luma = IntArray(width * height) { 60 }
        for (top in listOf(200, 500, 800)) {
            for (y in top until top + 150) for (x in 300 until 700) luma[y * width + x] = 255
        }

        assertNull(SevenSegmentDecoder.decodeUnlabeled(GrayImage(width, height, luma)))
    }

    @Test
    fun decodeUnlabeled_returnsNullOnNoise() {
        val random = Random(3)
        val noise = GrayImage(800, 1000, IntArray(800 * 1000) { random.nextInt(0, 256) })

        assertNull(SevenSegmentDecoder.decodeUnlabeled(noise))
    }

    private fun loadPhoto(resource: String): GrayImage {
        val img = ImageIO.read(javaClass.getResourceAsStream(resource))
        val luma = IntArray(img.width * img.height) {
            val c = img.getRGB(it % img.width, it / img.width)
            ((c shr 16 and 255) * 3 + (c shr 8 and 255) * 6 + (c and 255)) / 10
        }
        return GrayImage(img.width, img.height, luma)
    }

    /** A monitor face drawn with seven-segment digits on a glowing grey background, labels on the right. */
    private class SyntheticDisplay(
        sys: Int,
        dia: Int,
        ppm: Int,
        private val slant: Double = 0.0,
        private val blur: Int = 1,
        private val noise: Int = 0,
        private val deadSegmentInSys: Boolean = false,
    ) {
        private val width = 1100
        private val height = 1500
        private val pixels = IntArray(width * height) { 120 }
        private val random = Random(7)
        val sysLabel = Box(800, 330, 866, 364)
        val diaLabel = Box(800, 530, 866, 564)
        val pulseLabel = Box(800, 730, 866, 764)

        init {
            drawNumber(sys, rightEdge = 760, top = 300, digitHeight = 150, dead = if (deadSegmentInSys) 3 else -1)
            drawNumber(dia, rightEdge = 760, top = 500, digitHeight = 150)
            drawNumber(ppm, rightEdge = 760, top = 700, digitHeight = 150)
            // Label borders are bright too and sit just right of the digits.
            for (label in listOf(sysLabel, diaLabel, pulseLabel)) {
                fill(label.left - 30, label.top - 6, label.left - 26, label.bottom + 6)
                fill(label.left - 30, label.top - 6, label.right + 10, label.top - 2)
            }
        }

        val image: GrayImage
            get() {
                val blurred = boxBlur(pixels, blur)
                val noisy = IntArray(blurred.size) { (blurred[it] + random.nextInt(-noise, noise + 1)).coerceIn(0, 255) }
                return GrayImage(width, height, noisy)
            }

        private fun fill(x0: Int, y0: Int, x1: Int, y1: Int) {
            for (y in y0 until y1) for (x in x0 until x1) {
                if (x in 0 until width && y in 0 until height) pixels[y * width + x] = 255
            }
        }

        private fun drawNumber(value: Int, rightEdge: Int, top: Int, digitHeight: Int, dead: Int = -1) {
            val t = digitHeight * 14 / 100
            val digitWidth = digitHeight * 65 / 100
            val pitch = digitHeight * 110 / 100
            for ((pos, ch) in value.toString().reversed().withIndex()) {
                val segments = SEGMENTS[ch - '0']
                val right = rightEdge - pos * pitch
                val left = right - digitWidth
                val mid = top + digitHeight / 2
                val bottom = top + digitHeight
                fun seg(bit: Int, x0: Int, y0: Int, x1: Int, y1: Int) {
                    if (segments shr bit and 1 == 0 || bit == dead) return
                    for (y in y0 until y1) {
                        val shift = (slant * (bottom - y)).toInt()
                        for (x in x0 until x1) {
                            val px = x + shift
                            if (px in 0 until width && y in 0 until height) pixels[y * width + px] = 255
                        }
                    }
                }
                seg(0, left, top, right, top + t)
                seg(1, right - t, top, right, mid + t / 2)
                seg(2, right - t, mid - t / 2, right, bottom)
                seg(3, left, bottom - t, right, bottom)
                seg(4, left, mid - t / 2, left + t, bottom)
                seg(5, left, top, left + t, mid + t / 2)
                seg(6, left, mid - t / 2, right, mid + t / 2)
            }
        }

        private fun boxBlur(src: IntArray, radius: Int): IntArray {
            if (radius == 0) return src
            val out = IntArray(src.size)
            for (y in 0 until height) for (x in 0 until width) {
                var sum = 0
                var n = 0
                for (dy in -radius..radius) for (dx in -radius..radius) {
                    val nx = x + dx
                    val ny = y + dy
                    if (nx in 0 until width && ny in 0 until height) {
                        sum += src[ny * width + nx]
                        n++
                    }
                }
                out[y * width + x] = sum / n
            }
            return out
        }

        private companion object {
            val SEGMENTS = intArrayOf(0b0111111, 0b0000110, 0b1011011, 0b1001111, 0b1100110, 0b1101101, 0b1111101, 0b0000111, 0b1111111, 0b1101111)
        }
    }
}
