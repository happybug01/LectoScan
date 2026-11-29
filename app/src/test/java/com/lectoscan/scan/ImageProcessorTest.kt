package com.lectoscan.scan

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Rect
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class ImageProcessorTest {

    private fun pageBitmap(w: Int, h: Int, content: Rect? = null): Bitmap {
        val px = IntArray(w * h) { Color.WHITE }
        if (content != null) {
            for (y in content.top until content.bottom) {
                for (x in content.left until content.right) {
                    px[y * w + x] = Color.BLACK
                }
            }
        }
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        bmp.setPixels(px, 0, w, 0, 0, w, h)
        return bmp
    }

    private fun boxBlurSameSize(src: Bitmap, radius: Int): Bitmap {
        val w = src.width
        val h = src.height
        val srcPx = IntArray(w * h)
        src.getPixels(srcPx, 0, w, 0, 0, w, h)
        val out = IntArray(w * h)
        for (y in 0 until h) {
            for (x in 0 until w) {
                var sum = 0
                var count = 0
                for (dy in -radius..radius) {
                    for (dx in -radius..radius) {
                        val yy = y + dy
                        val xx = x + dx
                        if (yy in 0 until h && xx in 0 until w) {
                            sum += srcPx[yy * w + xx] and 0xFF
                            count++
                        }
                    }
                }
                val v = sum / count
                out[y * w + x] = Color.rgb(v, v, v)
            }
        }
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        bmp.setPixels(out, 0, w, 0, 0, w, h)
        return bmp
    }

    @Test
    fun blurScoreIsHigherOnSharpImageThanOnBlurredOne() {
        val sharp = pageBitmap(200, 200, Rect(20, 20, 180, 180))
        val blurred = boxBlurSameSize(sharp, 3)
        val sharpScore = ImageProcessor.blurScore(sharp)
        val blurredScore = ImageProcessor.blurScore(blurred)
        assertTrue("sharp=$sharpScore blurred=$blurredScore", sharpScore > blurredScore)
    }

    @Test
    fun autoContrastBrightensDarkGradient() {
        val w = 50
        val h = 50
        val px = IntArray(w * h) { i ->
            val v = 40 + (i % w) * 20 / w
            Color.rgb(v, v, v)
        }
        val dark = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        dark.setPixels(px, 0, w, 0, 0, w, h)
        val out = ImageProcessor.autoContrast(dark)
        val center = IntArray(1)
        out.getPixels(center, 0, 1, w / 2, h / 2, 1, 1)
        assertTrue((center[0] shr 16) and 0xFF > 100)
    }

    @Test
    fun adaptiveThresholdOutputsOnlyBlackOrWhite() {
        val bmp = pageBitmap(120, 120, Rect(10, 10, 110, 110))
        val out = ImageProcessor.adaptiveThreshold(bmp)
        val px = IntArray(out.width * out.height)
        out.getPixels(px, 0, out.width, 0, 0, out.width, out.height)
        for (c in px) {
            val v = c and 0xFF
            assertTrue("valeur non binaire: $v", v == 0 || v == 255)
        }
    }

    @Test
    fun contentRectFindsDrawnContent() {
        val bmp = pageBitmap(400, 400, Rect(100, 100, 300, 300))
        val r = ImageProcessor.contentRect(bmp)
        assertTrue("left=${r.left}", r.left in 80..130)
        assertTrue("top=${r.top}", r.top in 80..130)
        assertTrue("right=${r.right}", r.right in 280..340)
        assertTrue("bottom=${r.bottom}", r.bottom in 280..340)
    }

    @Test
    fun autoCropCropsToContent() {
        val bmp = pageBitmap(400, 400, Rect(100, 100, 300, 300))
        val cropped = ImageProcessor.autoCrop(bmp)
        assertTrue(cropped.width < 400)
        assertTrue(cropped.height < 400)
        assertTrue(cropped.width >= 180)
    }

    @Test
    fun autoCropKeepsFullImageWhenNoContent() {
        val bmp = pageBitmap(200, 200)
        val cropped = ImageProcessor.autoCrop(bmp)
        assertEquals(200, cropped.width)
        assertEquals(200, cropped.height)
    }

    @Test
    fun downscaleKeepsSmallImagesUntouched() {
        val bmp = pageBitmap(100, 80)
        assertEquals(100, ImageProcessor.downscale(bmp, 400).width)
    }

    @Test
    fun downscaleShrinksBigImages() {
        val bmp = pageBitmap(2000, 1000)
        val out = ImageProcessor.downscale(bmp, 500)
        assertEquals(500, out.width)
        assertEquals(250, out.height)
    }

    @Test
    fun grayscaleProducesGrayPixels() {
        val bmp = pageBitmap(20, 20, Rect(2, 2, 18, 18))
        val g = ImageProcessor.grayscale(bmp)
        val px = IntArray(1)
        g.getPixels(px, 0, 1, 5, 5, 1, 1)
        val c = px[0]
        assertEquals((c shr 16) and 0xFF, (c shr 8) and 0xFF)
        assertEquals((c shr 8) and 0xFF, c and 0xFF)
    }

    @Test
    fun sharpenKeepsDimensions() {
        val bmp = pageBitmap(60, 40, Rect(5, 5, 55, 35))
        val s = ImageProcessor.sharpen(bmp)
        assertEquals(60, s.width)
        assertEquals(40, s.height)
    }

    @Test
    fun enhanceForOcrCapsSize() {
        val big = pageBitmap(3000, 2000, Rect(100, 100, 2900, 1900))
        val out = ImageProcessor.enhanceForOcr(big)
        assertTrue(kotlin.math.max(out.width, out.height) <= 2400)
    }

    @Test
    fun cleanDocumentKeepsAspectAndCapsSize() {
        val big = pageBitmap(3000, 2000, Rect(100, 100, 2900, 1900))
        val out = ImageProcessor.cleanDocument(big)
        assertTrue(kotlin.math.max(out.width, out.height) <= 1800)
        assertEquals(out.width.toFloat() / out.height.toFloat(), 1.5f, 0.01f)
    }
}
