package com.lectoscan.scan

import android.graphics.Bitmap
import android.graphics.Rect

/**
 * Pipeline complet d'analyse d'une photo de page :
 * 1. amélioration (contraste + netteté) puis recadrage automatique sur le contenu ;
 * 2. OCR lancé sur plusieurs variantes de l'image (couleur améliorée + noir/blanc nettoyé)
 *    et on conserve le meilleur résultat — c'est ce qui rend le scan fiable même sur une
 *    photo un peu floue ou mal éclairée ;
 * 3. évaluation de la qualité (texte extrait + netteté).
 */
object ScanPipeline {

    data class PageAnalysis(
        val bitmap: Bitmap,
        val result: OcrResult,
        val blur: Double,
        val quality: QualityReport,
    )

    private fun score(r: OcrResult): Int = r.charCount + r.blocks.size * 25

    suspend fun analyze(engine: OcrEngine, raw: Bitmap): PageAnalysis {
        val enhanced = ImageProcessor.enhanceForOcr(raw)
        val cropped = ImageProcessor.autoCrop(enhanced)
        val blur = ImageProcessor.blurScore(cropped)

        val variants = listOf(
            cropped,
            ImageProcessor.cleanDocument(cropped),
        )
        var best: OcrResult? = null
        var bestScore = -1
        for (variant in variants) {
            val r = runCatching { engine.recognize(variant) }.getOrNull() ?: continue
            val rescaled = r.rescaled(variant.width, variant.height, cropped.width, cropped.height)
            if (score(rescaled) > bestScore) {
                bestScore = score(rescaled)
                best = rescaled
            }
        }
        val result = best ?: OcrResult("", emptyList(), 0)
        return PageAnalysis(cropped, result, blur, QualityChecker.evaluate(result, blur))
    }

    /** Remet les coordonnées des blocs à l'échelle de l'image de référence (image sauvegardée). */
    internal fun OcrResult.rescaled(srcW: Int, srcH: Int, dstW: Int, dstH: Int): OcrResult {
        if (srcW == dstW && srcH == dstH) return this
        val sx = dstW.toFloat() / srcW
        val sy = dstH.toFloat() / srcH
        fun Rect.scaled() = Rect(
            (left * sx).toInt(), (top * sy).toInt(),
            (right * sx).toInt(), (bottom * sy).toInt()
        )
        return copy(
            blocks = blocks.map { b ->
                b.copy(rect = b.rect.scaled(), lines = b.lines.map { it.copy(rect = it.rect.scaled()) })
            }
        )
    }
}
