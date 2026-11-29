package com.lectoscan.export

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ExportFormatTest {

    @Test
    fun hasExactlyTxtPdfDocx() {
        assertEquals(listOf("TXT", "PDF", "DOCX"), ExportFormat.entries.map { it.name })
    }

    @Test
    fun extensionsAreExpectedAndUnique() {
        assertEquals("txt", ExportFormat.TXT.extension)
        assertEquals("pdf", ExportFormat.PDF.extension)
        assertEquals("docx", ExportFormat.DOCX.extension)
        val exts = ExportFormat.entries.map { it.extension }
        assertEquals(exts.size, exts.toSet().size)
    }

    @Test
    fun mimeTypesAreValid() {
        assertEquals("text/plain", ExportFormat.TXT.mimeType)
        assertEquals("application/pdf", ExportFormat.PDF.mimeType)
        assertTrue(ExportFormat.DOCX.mimeType.startsWith("application/vnd.openxmlformats"))
        assertTrue(ExportFormat.entries.all { it.mimeType.contains("/") && it.label.isNotBlank() })
    }
}
