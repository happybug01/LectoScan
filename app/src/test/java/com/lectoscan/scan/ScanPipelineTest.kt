package com.lectoscan.scan

import android.graphics.Rect
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class ScanPipelineTest {

    @Test
    fun blocksAreRescaledToTargetImageSize() {
        val r = OcrResult(
            "abc",
            listOf(
                TextBlockModel(
                    Rect(10, 10, 50, 20),
                    "abc",
                    listOf(LineModel(Rect(10, 10, 50, 20), "abc"))
                )
            ),
            3
        )
        val out = ScanPipeline.run { r.rescaled(100, 100, 200, 400) }
        assertEquals(Rect(20, 40, 100, 80), out.blocks[0].rect)
        assertEquals(Rect(20, 40, 100, 80), out.blocks[0].lines[0].rect)
        assertEquals("abc", out.blocks[0].text)
    }

    @Test
    fun rescaleIsIdentityWhenSizesMatch() {
        val r = OcrResult("abc", listOf(TextBlockModel(Rect(1, 2, 3, 4), "abc", emptyList())), 3)
        val out = ScanPipeline.run { r.rescaled(100, 100, 100, 100) }
        assertEquals(Rect(1, 2, 3, 4), out.blocks[0].rect)
    }
}
