package com.lectoscan.scan

/**
 * Vérifie qu'une photo contient bien du texte exploitable avant de valider la page :
 * assez de caractères reconnus, au moins un bloc, image pas trop floue.
 */
data class QualityReport(
    val ok: Boolean,
    val score: Int,
    val messages: List<String>,
)

object QualityChecker {

    const val MIN_CHARS = 12
    const val MIN_BLUR = 40.0

    fun evaluate(result: OcrResult, blur: Double): QualityReport {
        val messages = mutableListOf<String>()
        if (result.blocks.isEmpty()) messages += "Aucun bloc de texte reconnu"
        if (result.charCount < MIN_CHARS) messages += "Peu de texte détecté (${result.charCount} caractères)"
        if (blur < MIN_BLUR) messages += "Photo floue (netteté ${blur.toInt()})"

        val textScore = (result.charCount.coerceIn(0, 400) / 400.0 * 60.0).toInt()
        val blurScore = (blur.coerceIn(0.0, 400.0) / 400.0 * 40.0).toInt()
        val score = textScore + blurScore

        val ok = result.blocks.isNotEmpty() && result.charCount >= MIN_CHARS && blur >= MIN_BLUR
        return QualityReport(ok, score.coerceIn(0, 100), messages)
    }
}
