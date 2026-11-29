package com.lectoscan.data

import org.junit.Assert.assertEquals
import org.junit.Test

class BookTitlesTest {

    @Test
    fun documentTitle() {
        assertEquals(
            "Document du 01/01/2026 10:00",
            BookTitles.sessionTitle(ScanMode.DOCUMENT, null, null, "01/01/2026 10:00")
        )
    }

    @Test
    fun wholeBookTitleMentionsComplet() {
        assertEquals(
            "Livre complet du 01/01/2026",
            BookTitles.sessionTitle(ScanMode.BOOK, BookScope.WHOLE, null, "01/01/2026")
        )
    }

    @Test
    fun wholeBookIgnoresPartName() {
        assertEquals(
            "Livre complet du D",
            BookTitles.sessionTitle(ScanMode.BOOK, BookScope.WHOLE, "ignoré", "D")
        )
    }

    @Test
    fun partWithNameUsesIt() {
        assertEquals(
            "Livre — Chapitres 1 à 5 du 01/01/2026",
            BookTitles.sessionTitle(ScanMode.BOOK, BookScope.PART, "Chapitres 1 à 5", "01/01/2026")
        )
    }

    @Test
    fun partWithBlankNameFallsBack() {
        assertEquals(
            "Livre — partie du 01/01/2026",
            BookTitles.sessionTitle(ScanMode.BOOK, BookScope.PART, "   ", "01/01/2026")
        )
    }

    @Test
    fun partWithNullNameFallsBack() {
        assertEquals(
            "Livre — partie du X",
            BookTitles.sessionTitle(ScanMode.BOOK, BookScope.PART, null, "X")
        )
    }

    @Test
    fun partNameIsTrimmed() {
        assertEquals(
            "Livre — début du D",
            BookTitles.sessionTitle(ScanMode.BOOK, BookScope.PART, "  début  ", "D")
        )
    }
}
