package com.lectoscan.scan

import android.graphics.Bitmap
import android.graphics.Rect
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Prétraitement des photos avant OCR et avant export : les photos floues ou peu contrastées
 * sont nettoyées (contraste automatique, netteté par masque flou, seuillage adaptatif) pour
 * que la reconnaissance de texte fonctionne vraiment bien.
 */
object ImageProcessor {

    private const val MAX_OCR_DIM = 2400
    private const val MAX_CLEAN_DIM = 1800

    fun downscale(src: Bitmap, maxDim: Int): Bitmap {
        val biggest = max(src.width, src.height)
        if (biggest <= maxDim) return src
        val scale = maxDim.toFloat() / biggest
        return Bitmap.createScaledBitmap(
            src,
            (src.width * scale).roundToInt().coerceAtLeast(1),
            (src.height * scale).roundToInt().coerceAtLeast(1),
            true
        )
    }

    private fun pixels(src: Bitmap): Pair<IntArray, Int> {
        val w = src.width
        val px = IntArray(w * src.height)
        src.getPixels(px, 0, w, 0, 0, w, src.height)
        return px to w
    }

    private fun fromPixels(px: IntArray, w: Int, h: Int): Bitmap {
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        bmp.setPixels(px, 0, w, 0, 0, w, h)
        return bmp
    }

    private fun clamp(v: Int): Int = v.coerceIn(0, 255)

    fun grayscale(src: Bitmap): Bitmap {
        val (px, w) = pixels(src)
        val h = src.height
        for (i in px.indices) {
            val c = px[i]
            val y = (0.299 * ((c shr 16) and 0xFF) + 0.587 * ((c shr 8) and 0xFF) + 0.114 * (c and 0xFF)).roundToInt()
            px[i] = (0xFF shl 24) or (y shl 16) or (y shl 8) or y
        }
        return fromPixels(px, w, h)
    }

    /** Étirement d'histogramme par canal pour corriger les photos sombres ou délavées. */
    fun autoContrast(src: Bitmap): Bitmap {
        val (px, w) = pixels(src)
        val h = src.height
        val histR = IntArray(256); val histG = IntArray(256); val histB = IntArray(256)
        for (c in px) {
            histR[(c shr 16) and 0xFF]++
            histG[(c shr 8) and 0xFF]++
            histB[c and 0xFF]++
        }
        val total = px.size.toLong()
        fun limits(hist: IntArray): Pair<Int, Int> {
            var acc = 0L; var lo = 0
            while (lo < 256 && acc < total / 200) { acc += hist[lo]; lo++ }
            acc = 0L; var hi = 255
            while (hi > 0 && acc < total / 200) { acc += hist[hi]; hi-- }
            return (lo - 1).coerceAtLeast(0) to (hi + 1).coerceAtMost(255)
        }
        val (rLo, rHi) = limits(histR)
        val (gLo, gHi) = limits(histG)
        val (bLo, bHi) = limits(histB)
        fun map(value: Int, lo: Int, hi: Int): Int =
            if (hi <= lo) value else ((value - lo) * 255.0 / (hi - lo)).roundToInt().coerceIn(0, 255)
        for (i in px.indices) {
            val c = px[i]
            val r = map((c shr 16) and 0xFF, rLo, rHi)
            val g = map((c shr 8) and 0xFF, gLo, gHi)
            val b = map(c and 0xFF, bLo, bHi)
            px[i] = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
        }
        return fromPixels(px, w, h)
    }

    /** Netteté par masque flou (noyau 3x3), utile sur les photos légèrement floues. */
    fun sharpen(src: Bitmap): Bitmap {
        val (px, w) = pixels(src)
        val h = src.height
        val out = px.copyOf()
        for (y in 1 until h - 1) {
            for (x in 1 until w - 1) {
                val i = y * w + x
                val c = px[i]
                val up = px[i - w]; val down = px[i + w]; val left = px[i - 1]; val right = px[i + 1]
                fun channel(shift: Int): Int {
                    val v = (c shr shift) and 0xFF
                    val blur = ((up shr shift) and 0xFF) + ((down shr shift) and 0xFF) +
                        ((left shr shift) and 0xFF) + ((right shr shift) and 0xFF)
                    return clamp(5 * v - blur / 4)
                }
                out[i] = (0xFF shl 24) or (channel(16) shl 16) or (channel(8) shl 8) or channel(0)
            }
        }
        return fromPixels(out, w, h)
    }

    /** Pipeline complet pour l'OCR : taille raisonnable + contraste + netteté. */
    fun enhanceForOcr(src: Bitmap): Bitmap {
        val small = downscale(src, MAX_OCR_DIM)
        return sharpen(autoContrast(small))
    }

    /** Version « document propre » noir/blanc utilisée pour l'affichage et l'export PDF. */
    fun cleanDocument(src: Bitmap): Bitmap {
        val small = downscale(src, MAX_CLEAN_DIM)
        return adaptiveThreshold(autoContrast(grayscale(small)))
    }

    /**
     * Seuillage adaptatif (moyenne locale via table intégrale) : transforme la photo en
     * document noir sur blanc, robuste aux ombres et aux éclairages inégaux d'un livre ouvert.
     */
    fun adaptiveThreshold(src: Bitmap, blockSize: Int = 41, c: Int = 10): Bitmap {
        val gray = if (src.width > 1200) downscale(src, 1200) else src
        val w = gray.width; val h = gray.height
        val (px, _) = pixels(gray)
        val lum = IntArray(w * h) { i ->
            val c = px[i]
            ((0.299 * ((c shr 16) and 0xFF) + 0.587 * ((c shr 8) and 0xFF) + 0.114 * (c and 0xFF))).roundToInt()
        }
        val integral = LongArray((w + 1) * (h + 1))
        for (y in 1..h) {
            var rowSum = 0L
            for (x in 1..w) {
                rowSum += lum[(y - 1) * w + (x - 1)]
                integral[y * (w + 1) + x] = integral[(y - 1) * (w + 1) + x] + rowSum
            }
        }
        fun areaSum(x0: Int, y0: Int, x1: Int, y1: Int): Long =
            integral[y1 * (w + 1) + x1] - integral[y0 * (w + 1) + x1] -
                integral[y1 * (w + 1) + x0] + integral[y0 * (w + 1) + x0]

        val half = blockSize / 2
        val out = IntArray(w * h)
        for (y in 0 until h) {
            for (x in 0 until w) {
                val x0 = max(0, x - half); val y0 = max(0, y - half)
                val x1 = min(w, x + half + 1); val y1 = min(h, y + half + 1)
                val count = (x1 - x0) * (y1 - y0)
                val mean = areaSum(x0, y0, x1, y1) / count
                val v = if (lum[y * w + x] > mean - c) 255 else 0
                out[y * w + x] = (0xFF shl 24) or (v shl 16) or (v shl 8) or v
            }
        }
        val resized = fromPixels(out, w, h)
        return if (resized.width == src.width && resized.height == src.height) resized
        else Bitmap.createScaledBitmap(resized, src.width, src.height, true)
    }

    /** Variance du Laplacien : score de netteté (plus c'est haut, plus l'image est nette). */
    fun blurScore(src: Bitmap): Double {
        val small = downscale(src, 320)
        val gray = grayscale(small)
        val (px, w) = pixels(gray)
        val h = small.height
        val lap = ArrayList<Double>()
        for (y in 1 until h - 1) {
            for (x in 1 until w - 1) {
                val i = y * w + x
                val lapVal = 4 * (px[i] and 0xFF) -
                    (px[i - 1] and 0xFF) -
                    (px[i + 1] and 0xFF) -
                    (px[i - w] and 0xFF) -
                    (px[i + w] and 0xFF)
                lap.add(lapVal.toDouble())
            }
        }
        if (lap.isEmpty()) return 0.0
        val mean = lap.sum() / lap.size
        return lap.sumOf { (it - mean) * (it - mean) } / lap.size
    }

    /**
     * Rectangle du contenu pour le recadrage automatique : on seuille la photo de façon
     * adaptative (robuste aux ombres et aux scènes sombres), puis on prend la boîte
     * englobante de l'encre. Si la scène est globalement sombre, on inverse la logique.
     * Retourne le rectangle plein si aucun contenu crédible n'est trouvé.
     */
    fun contentRect(src: Bitmap): Rect {
        val small = downscale(src, 400)
        val bin = adaptiveThreshold(small)
        val (px, w) = pixels(bin)
        val h = small.height
        var darkCount = 0
        for (v in px) if ((v and 0xFF) == 0) darkCount++
        val contentIsInk = darkCount.toFloat() / px.size <= 0.5f
        var minX = w; var minY = h; var maxX = -1; var maxY = -1
        for (y in 0 until h) {
            for (x in 0 until w) {
                val isContent = (px[y * w + x] and 0xFF) == if (contentIsInk) 0 else 255
                if (isContent) {
                    if (x < minX) minX = x
                    if (x > maxX) maxX = x
                    if (y < minY) minY = y
                    if (y > maxY) maxY = y
                }
            }
        }
        if (maxX < 0) return Rect(0, 0, src.width, src.height)
        val bw = maxX - minX + 1
        val bh = maxY - minY + 1
        if (bw < w * 0.1 || bh < h * 0.1) return Rect(0, 0, src.width, src.height)
        val scaleX = src.width.toFloat() / w
        val scaleY = src.height.toFloat() / h
        val marginX = (w * 0.03f * scaleX).toInt()
        val marginY = (h * 0.03f * scaleY).toInt()
        return Rect(
            (minX * scaleX).toInt() - marginX,
            (minY * scaleY).toInt() - marginY,
            (maxX * scaleX).toInt() + marginX,
            (maxY * scaleY).toInt() + marginY
        ).let {
            Rect(
                it.left.coerceIn(0, src.width - 1),
                it.top.coerceIn(0, src.height - 1),
                it.right.coerceIn(it.left + 1, src.width),
                it.bottom.coerceIn(it.top + 1, src.height)
            )
        }
    }

    fun autoCrop(src: Bitmap): Bitmap {
        val r = contentRect(src)
        if (r.width() >= src.width && r.height() >= src.height) return src
        if (r.width() < src.width * 0.2 || r.height() < src.height * 0.2) return src
        return Bitmap.createBitmap(src, r.left, r.top, r.width(), r.height())
    }
}
