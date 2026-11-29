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
                val blocks = mapBlocks(visionText)
                cont.resume(OcrResult(visionText.text, blocks, visionText.text.length))
            }
            .addOnFailureListener { e ->
                cont.resumeWithException(e)
            }
    }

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
