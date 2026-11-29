package com.lectoscan.scan

import android.graphics.Bitmap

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
            if (score(r) > bestScore) {
                bestScore = score(r)
                best = r
            }
        }
        val result = best ?: OcrResult("", emptyList(), 0)
        return PageAnalysis(cropped, result, blur, QualityChecker.evaluate(result, blur))
    }
}
