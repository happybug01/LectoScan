package com.lectoscan.scan

import android.graphics.Bitmap

/**
 * Détecte une double page de livre ouvert : deux colonnes de texte séparées par une
 * gouttière (bande verticale presque vide au centre de la photo).
 */
object SpreadDetector {

    fun findGutterX(blocks: List<TextBlockModel>, width: Int): Int? {
        if (blocks.size < 2 || width <= 0) return null
        val coverage = IntArray(width)
        blocks.forEach { b ->
            val l = b.rect.left.coerceIn(0, width - 1)
            val r = b.rect.right.coerceIn(0, width - 1)
            for (x in l..r) coverage[x]++
        }
        val from = (width * 0.25).toInt()
        val to = (width * 0.75).toInt()
        var bestStart = -1
        var bestLen = 0
        var curStart = -1
        var curLen = 0
        for (x in from..to) {
            if (coverage[x] <= 1) {
                if (curStart < 0) { curStart = x; curLen = 0 }
                curLen++
                if (curLen > bestLen) { bestLen = curLen; bestStart = curStart }
            } else {
                curStart = -1
                curLen = 0
            }
        }
        return if (bestLen > width * 0.03) bestStart + bestLen / 2 else null
    }

    fun isSpread(blocks: List<TextBlockModel>, width: Int): Boolean {
        val gutter = findGutterX(blocks, width) ?: return false
        val leftChars = blocks.filter { it.rect.centerX() < gutter }.sumOf { it.text.length }
        val rightChars = blocks.filter { it.rect.centerX() > gutter }.sumOf { it.text.length }
        return leftChars >= 10 && rightChars >= 10
    }

    /** Coupe la photo de la double page en deux pages (gauche puis droite). */
    fun splitAt(bitmap: Bitmap, x: Int): Pair<Bitmap, Bitmap> {
        val cut = x.coerceIn(1, bitmap.width - 1)
        val left = Bitmap.createBitmap(bitmap, 0, 0, cut, bitmap.height)
        val right = Bitmap.createBitmap(bitmap, cut, 0, bitmap.width - cut, bitmap.height)
        return left to right
    }
}
