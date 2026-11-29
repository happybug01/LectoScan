package com.lectoscan.export

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import com.lectoscan.data.ScannedPage
import com.lectoscan.scan.ImageProcessor
import com.lectoscan.scan.TextBlockModel
import com.lectoscan.util.TextCleaner
import java.io.File
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.math.max
import kotlin.math.min

object Exporters {

    /** TXT : texte nettoyé page par page, séparateur de page = saut de page (\u000C). */
    fun exportTxt(pages: List<ScannedPage>, out: OutputStream) {
        out.bufferedWriter().use { w ->
            pages.forEachIndexed { i, page ->
                if (i > 0) w.write("\n\u000C\n")
                w.write(TextCleaner.clean(page.text))
                w.write("\n")
            }
        }
    }

    /**
     * PDF : chaque page scannée devient une page A4. L'image nettoyée (noir/blanc, comme la
     * feuille originale : images, tableaux, statistiques restent à leur place) est dessinée,
     * puis le texte OCR est superposé aux coordonnées d'origine pour un texte net et net.
     */
    fun exportPdf(pages: List<ScannedPage>, out: OutputStream) {
        val doc = PdfDocument()
        val imgPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val pageW = 595
        val pageH = 842
        val margin = 36f
        try {
            pages.forEach { page ->
                val src = BitmapFactory.decodeFile(page.imagePath) ?: return@forEach
                val clean = ImageProcessor.cleanDocument(src)
                val info = PdfDocument.PageInfo.Builder(pageW, pageH, page.pageIndex + 1).create()
                val pdfPage = doc.startPage(info)
                val canvas: Canvas = pdfPage.canvas

                val scale = min(
                    (pageW - 2 * margin) / clean.width.toFloat(),
                    (pageH - 2 * margin) / clean.height.toFloat()
                )
                val dw = clean.width * scale
                val dh = clean.height * scale
                val dx = (pageW - dw) / 2f
                val dy = (pageH - dh) / 2f
                canvas.drawBitmap(clean, null, RectF(dx, dy, dx + dw, dy + dh), imgPaint)

                // Les blocs OCR sont exprimés dans le repère de l'image sauvegardée (src) :
                // on les projette dans le repère de l'image dessinée (clean redimensionnée).
                val kx = dw / src.width.toFloat()
                val ky = dh / src.height.toFloat()
                val blocks = runCatching { TextBlockModel.listFromJson(page.blocksJson) }.getOrElse { emptyList() }
                blocks.forEach { block ->
                    block.lines.forEach { line ->
                        val textSize = (line.rect.height() * ky * 0.8f).coerceIn(5f, 48f)
                        textPaint.textSize = textSize
                        val x = dx + line.rect.left * kx
                        val baseline = dy + (line.rect.top * ky) + textSize * 0.9f
                        canvas.drawText(line.text, x, baseline, textPaint)
                    }
                }
                doc.finishPage(pdfPage)
            }
            doc.writeTo(out)
        } finally {
            doc.close()
        }
    }

    /**
     * DOCX (OOXML généré à la main, sans dépendance externe) : chaque page scannée est
     * intégrée en image pleine largeur (la feuille avec ses images/graphiques), suivie du
     * texte reconnu en vrais paragraphes éditables, espacés selon la mise en page d'origine.
     */
    fun exportDocx(pages: List<ScannedPage>, title: String, out: OutputStream) {
        val images = mutableListOf<Pair<String, ByteArray>>()
        val body = StringBuilder()

        pages.forEach { page ->
            val imgFile = File(page.imagePath)
            val src = BitmapFactory.decodeFile(page.imagePath)
            if (src != null) {
                val clean = ImageProcessor.cleanDocument(src)
                val baos = java.io.ByteArrayOutputStream()
                clean.compress(Bitmap.CompressFormat.JPEG, 90, baos)
                val name = "image${page.pageIndex + 1}.jpg"
                images += name to baos.toByteArray()
                val cx = 5486400L // 6 pouces en EMU
                val cy = (cx * clean.height / clean.width.toFloat()).toLong()
                body.append(inlineImageXml(images.size, cx, cy))
            }

            val blocks = runCatching { TextBlockModel.listFromJson(page.blocksJson) }.getOrElse { emptyList() }
            val allLines = blocks.flatMap { it.lines }.sortedWith(
                compareBy({ it.rect.top }, { it.rect.left })
            )
            if (allLines.isEmpty() && page.text.isNotBlank()) {
                TextCleaner.clean(page.text).lines().forEach { line ->
                    if (line.isNotBlank()) body.append(paragraphXml(line, 0L, 24))
                }
            }
            var prevBottom = -1
            for (line in allLines) {
                val text = TextCleaner.clean(line.text)
                if (text.isBlank()) continue
                val spacingBeforeTwips = if (prevBottom >= 0 && line.rect.top > prevBottom) {
                    ((line.rect.top - prevBottom) * 20L * 72 / 96).toLong()
                } else 0L
                val fontHalfPoints = max(16, line.rect.height() * 3 / 2)
                body.append(paragraphXml(text, spacingBeforeTwips, fontHalfPoints))
                prevBottom = line.rect.bottom
            }
            body.append(pageBreakXml())
        }

        ZipOutputStream(out).use { zip ->
            fun text(name: String, content: String) {
                zip.putNextEntry(ZipEntry(name))
                zip.write(content.toByteArray(Charsets.UTF_8))
                zip.closeEntry()
            }
            fun bytes(name: String, content: ByteArray) {
                zip.putNextEntry(ZipEntry(name))
                zip.write(content)
                zip.closeEntry()
            }
            text("[Content_Types].xml", contentTypesXml())
            text("_rels/.rels", rootRelsXml())
            text("word/_rels/document.xml.rels", documentRelsXml(images.size))
            text("word/document.xml", documentXml(title, body.toString()))
            images.forEach { (name, data) -> bytes("word/media/$name", data) }
        }
    }

    private fun esc(s: String): String = s
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")

    private fun inlineImageXml(rId: Int, cx: Long, cy: Long): String = """
        <w:p><w:r><w:drawing>
        <wp:inline distT="0" distB="0" distL="0" distR="0" xmlns:wp="http://schemas.openxmlformats.org/drawingml/2006/wordprocessingDrawing">
        <wp:extent cx="$cx" cy="$cy"/>
        <wp:docPr id="$rId" name="Page $rId"/>
        <a:graphic xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main">
        <a:graphicData uri="http://schemas.openxmlformats.org/drawingml/2006/picture">
        <pic:pic xmlns:pic="http://schemas.openxmlformats.org/drawingml/2006/picture">
        <pic:nvPicPr><pic:cNvPr id="$rId" name="image$rId.jpg"/><pic:cNvPicPr/></pic:nvPicPr>
        <pic:blipFill><a:blip r:embed="rId$rId" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships"/><a:stretch/></pic:blipFill>
        <pic:spPr><a:xfrm><a:off x="0" y="0"/><a:ext cx="$cx" cy="$cy"/></a:xfrm><a:prstGeom prst="rect"><a:avLst/></a:prstGeom></pic:spPr>
        </pic:pic></a:graphicData></a:graphic>
        </wp:inline></w:drawing></w:r></w:p>
    """.trimIndent()

    private fun paragraphXml(text: String, spacingBeforeTwips: Long, fontHalfPoints: Int): String = """
        <w:p><w:pPr><w:spacing w:before="$spacingBeforeTwips" w:after="0"/></w:pPr>
        <w:r><w:rPr><w:sz w:val="$fontHalfPoints"/><w:szCs w:val="$fontHalfPoints"/></w:rPr>
        <w:t xml:space="preserve">${esc(text)}</w:t></w:r></w:p>
    """.trimIndent()

    private fun pageBreakXml(): String =
        """<w:p><w:r><w:br w:type="page"/></w:r></w:p>"""

    private fun contentTypesXml(): String = """
        <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
        <Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
        <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
        <Default Extension="xml" ContentType="application/xml"/>
        <Default Extension="jpg" ContentType="image/jpeg"/>
        <Override PartName="/word/document.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.document.main+xml"/>
        </Types>
    """.trimIndent()

    private fun rootRelsXml(): String = """
        <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
        <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
        <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="word/document.xml"/>
        </Relationships>
    """.trimIndent()

    private fun documentRelsXml(imageCount: Int): String {
        val sb = StringBuilder()
        sb.append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        sb.append("""<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">""")
        for (i in 1..imageCount) {
            sb.append("""<Relationship Id="rId$i" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/image" Target="media/image$i.jpg"/>""")
        }
        sb.append("</Relationships>")
        return sb.toString()
    }

    private fun documentXml(title: String, body: String): String = """
        <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
        <w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main">
        <w:body>
        <w:p><w:pPr><w:spacing w:after="240"/></w:pPr><w:r><w:rPr><w:b/><w:sz w:val="56"/><w:szCs w:val="56"/></w:rPr><w:t>${esc(title)}</w:t></w:r></w:p>
        $body
        <w:sectPr><w:pgSz w:w="11906" w:h="16838"/><w:pgMar w:top="1134" w:right="1134" w:bottom="1134" w:left="1134"/></w:sectPr>
        </w:body></w:document>
    """.trimIndent()
}
