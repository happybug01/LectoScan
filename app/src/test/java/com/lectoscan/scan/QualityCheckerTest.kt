package com.lectoscan.scan

import android.graphics.Rect
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class QualityCheckerTest {

    private fun result(chars: Int, blocks: Int): OcrResult {
        val list = (0 until blocks).map {
            TextBlockModel(Rect(0, it * 20, 100, it * 20 + 10), "x".repeat(10), emptyList())
        }
        return OcrResult("x".repeat(chars), list, chars)
    }

    @Test
    fun goodExtractionIsOk() {
        val q = QualityChecker.evaluate(result(200, 3), blur = 200.0)
        assertTrue(q.ok)
        assertTrue(q.score > 0)
        assertTrue(q.messages.isEmpty())
    }

    @Test
    fun tooFewCharsIsNotOk() {
        val q = QualityChecker.evaluate(result(5, 1), blur = 200.0)
        assertFalse(q.ok)
        assertTrue(q.messages.any { it.contains("Peu de texte") })
    }

    @Test
    fun blurryPhotoIsNotOk() {
        val q = QualityChecker.evaluate(result(200, 3), blur = 10.0)
        assertFalse(q.ok)
        assertTrue(q.messages.any { it.contains("floue") })
    }

    @Test
    fun noBlocksIsNotOk() {
        val q = QualityChecker.evaluate(result(0, 0), blur = 200.0)
        assertFalse(q.ok)
        assertEquals(false, q.ok)
    }

    @Test
    fun boundaryMinCharsIsOk() {
        val q = QualityChecker.evaluate(result(QualityChecker.MIN_CHARS, 1), blur = QualityChecker.MIN_BLUR)
        assertTrue(q.ok)
    }

    @Test
    fun scoreIsAlwaysBetween0And100() {
        val high = QualityChecker.evaluate(result(10000, 50), blur = 10000.0)
        assertTrue(high.score in 0..100)
        assertEquals(100, high.score)
        val low = QualityChecker.evaluate(result(0, 0), blur = 0.0)
        assertEquals(0, low.score)
    }

    @Test
    fun justBelowBlurThresholdIsNotOk() {
        val q = QualityChecker.evaluate(result(200, 3), blur = QualityChecker.MIN_BLUR - 0.5)
        assertFalse(q.ok)
    }
}
