package com.lectoscan.scan

import android.graphics.Bitmap
import android.graphics.Rect
import com.google.android.gms.tasks.Task
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.Text
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * OCR embarqué (ML Kit, modèle Latin embarqué dans l'APK donc 100 % hors-ligne).
 * Le script latin reconnaît le français et ses accents.
 */
class OcrEngine {

    private val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)

    /** Version basée sur Task, utilisée par l'analyseur de frames caméra (non suspend). */
    fun recognizeTask(bitmap: Bitmap): Task<Text> =
        recognizer.process(InputImage.fromBitmap(bitmap, 0))

    suspend fun recognize(bitmap: Bitmap): OcrResult = suspendCancellableCoroutine { cont ->
        recognizeTask(bitmap)
            .addOnSuccessListener { visionText ->
                cont.resume(toResult(visionText))
            }
            .addOnFailureListener { e ->
                cont.resumeWithException(e)
            }
    }

    /** Convertit un résultat ML Kit en modèle interne (réutilisable hors coroutine). */
    fun toResult(visionText: Text): OcrResult = OcrResult(
        visionText.text,
        mapBlocks(visionText),
        visionText.text.length
    )

    private fun mapBlocks(visionText: Text): List<TextBlockModel> =
        visionText.textBlocks.map { block ->
            TextBlockModel(
                rect = block.boundingBox ?: Rect(),
                text = block.text,
                lines = block.lines.map { line ->
                    LineModel(line.boundingBox ?: Rect(), line.text)
                }
            )
        }

    fun close() {
        recognizer.close()
    }
}
