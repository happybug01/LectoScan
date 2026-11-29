package com.lectoscan.util

import org.junit.Assert.assertEquals
import org.junit.Test

class TextCleanerTest {

    @Test
    fun removesHyphenationAtLineBreak() {
        assertEquals("Bonjour", TextCleaner.clean("Bon-\njour"))
    }

    @Test
    fun normalizesSpacesAndTabs() {
        assertEquals("a b c", TextCleaner.clean("a   b\t c"))
    }

    @Test
    fun replacesNonBreakingSpaces() {
        assertEquals("a b", TextCleaner.clean("a b"))
    }

    @Test
    fun collapsesBlankLines() {
        assertEquals("a\n\nb", TextCleaner.clean("a\n\n\n\nb"))
    }

    @Test
    fun trimsLineEndsAndWholeText() {
        assertEquals("a\nb", TextCleaner.clean("  a  \nb \n"))
    }
}
