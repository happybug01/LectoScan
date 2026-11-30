package com.lectoscan.scan

import android.graphics.Rect
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class TextBlockModelTest {

    @Test
    fun jsonRoundTripPreservesEverything() {
        val blocks = listOf(
            TextBlockModel(
                Rect(1, 2, 3, 4),
                "Bonjour",
                listOf(LineModel(Rect(1, 2, 3, 4), "Bonjour"), LineModel(Rect(5, 6, 7, 8), "le monde"))
            ),
            TextBlockModel(Rect(10, 20, 30, 40), "été à Paris", emptyList())
        )
        val json = TextBlockModel.listToJson(blocks)
        val back = TextBlockModel.listFromJson(json)
        assertEquals(2, back.size)
        assertEquals("Bonjour", back[0].text)
        assertEquals(Rect(1, 2, 3, 4), back[0].rect)
        assertEquals(2, back[0].lines.size)
        assertEquals("le monde", back[0].lines[1].text)
        assertEquals(Rect(5, 6, 7, 8), back[0].lines[1].rect)
        assertEquals("été à Paris", back[1].text)
    }

    @Test
    fun emptyListRoundTrips() {
        val back = TextBlockModel.listFromJson(TextBlockModel.listToJson(emptyList()))
        assertEquals(0, back.size)
    }
}
