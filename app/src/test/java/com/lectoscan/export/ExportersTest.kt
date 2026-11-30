package com.lectoscan.export

import com.lectoscan.data.PageSide
import com.lectoscan.data.ScannedPage
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.ZipInputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class ExportersTest {

    private fun page(index: Int, text: String) = ScannedPage(
        id = "p$index",
        sessionId = "s1",
        pageIndex = index,
        side = PageSide.SINGLE,
        imagePath = "/nonexistent/page$index.jpg",
        text = text,
        blocksJson = "[]",
        charCount = text.length,
        blurScore = 100.0,
        qualityOk = true,
        createdAt = 0L
    )

    @Test
    fun txtExportContainsCleanedTextAndPageSeparator() {
        val out = ByteArrayOutputStream()
        Exporters.exportTxt(listOf(page(0, "Bon-\njour  le   monde"), page(1, "Page deux")), out)
        val s = out.toString(Charsets.UTF_8)
        assertTrue(s.contains("Bonjour le monde"))
        assertTrue(s.contains("\u000C"))
        assertTrue(s.contains("Page deux"))
    }

    @Test
    fun docxExportProducesValidZipStructure() {
        val out = ByteArrayOutputStream()
        Exporters.exportDocx(listOf(page(0, "Titre\nLigne un")), "Test", out)
        val zip = ZipInputStream(ByteArrayInputStream(out.toByteArray()))
        val names = mutableListOf<String>()
        var entry = zip.nextEntry
        while (entry != null) {
            names += entry.name
            entry = zip.nextEntry
        }
        assertTrue(names.contains("[Content_Types].xml"))
        assertTrue(names.contains("_rels/.rels"))
        assertTrue(names.contains("word/document.xml"))
        assertTrue(names.contains("word/_rels/document.xml.rels"))
    }

    @Test
    fun txtKeepsPageOrderWithOneSeparatorPerGap() {
        val out = ByteArrayOutputStream()
        Exporters.exportTxt(listOf(page(0, "première"), page(1, "deuxième"), page(2, "troisième")), out)
        val s = out.toString(Charsets.UTF_8)
        val i1 = s.indexOf("première")
        val i2 = s.indexOf("deuxième")
        val i3 = s.indexOf("troisième")
        assertTrue(i1 >= 0 && i1 < i2 && i2 < i3)
        assertEquals(2, s.count { it == '\u000C' })
    }

    @Test
    fun docxContainsSessionTitle() {
        val out = ByteArrayOutputStream()
        Exporters.exportDocx(listOf(page(0, "contenu")), "Mon Livre Complet", out)
        val zip = ZipInputStream(ByteArrayInputStream(out.toByteArray()))
        var entry = zip.nextEntry
        var document = ""
        while (entry != null) {
            if (entry.name == "word/document.xml") document = zip.readBytes().toString(Charsets.UTF_8)
            entry = zip.nextEntry
        }
        assertTrue(document.contains("Mon Livre Complet"))
        assertTrue(document.contains("contenu"))
    }

    @Test
    fun docxEscapesXmlInText() {
        val out = ByteArrayOutputStream()
        Exporters.exportDocx(listOf(page(0, "a < b & \"c\"")), "Test", out)
        val zip = ZipInputStream(ByteArrayInputStream(out.toByteArray()))
        var entry = zip.nextEntry
        var document = ""
        while (entry != null) {
            if (entry.name == "word/document.xml") {
                document = zip.readBytes().toString(Charsets.UTF_8)
            }
            entry = zip.nextEntry
        }
        assertTrue(document.contains("a &lt; b &amp; &quot;c&quot;"))
    }
}
