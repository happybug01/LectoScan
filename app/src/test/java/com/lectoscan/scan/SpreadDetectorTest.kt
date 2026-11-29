package com.lectoscan.scan

import android.graphics.Bitmap
import android.graphics.Rect
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class SpreadDetectorTest {

    private fun block(l: Int, t: Int, r: Int, b: Int, text: String = "lorem ipsum dolor") =
        TextBlockModel(Rect(l, t, r, b), text, emptyList())

    @Test
    fun detectsTwoPageSpreadWithGutter() {
        val width = 1000
        val blocks = listOf(block(50, 50, 450, 500), block(550, 50, 950, 500))
        assertTrue(SpreadDetector.isSpread(blocks, width))
        val gutter = SpreadDetector.findGutterX(blocks, width)
        assertNotNull(gutter)
        assertTrue(gutter!! in 450..550)
    }

    @Test
    fun singleColumnIsNotASpread() {
        val blocks = listOf(block(100, 50, 400, 500), block(120, 520, 380, 900))
        assertFalse(SpreadDetector.isSpread(blocks, 1000))
    }

    @Test
    fun noBlocksIsNotASpread() {
        assertFalse(SpreadDetector.isSpread(emptyList(), 1000))
    }

    @Test
    fun splitAtCutsBitmapInTwo() {
        val bmp = Bitmap.createBitmap(100, 50, Bitmap.Config.ARGB_8888)
        val (left, right) = SpreadDetector.splitAt(bmp, 40)
        assertEquals(40, left.width)
        assertEquals(60, right.width)
        assertEquals(50, left.height)
        assertEquals(50, right.height)
    }

    @Test
    fun splitAtClampsOutOfRangeCut() {
        val bmp = Bitmap.createBitmap(100, 50, Bitmap.Config.ARGB_8888)
        val (left, right) = SpreadDetector.splitAt(bmp, 5000)
        assertEquals(99, left.width)
        assertEquals(1, right.width)
    }
}
