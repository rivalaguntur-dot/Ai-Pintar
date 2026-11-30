package com.example.ocr

import android.graphics.Bitmap
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

class OcrProcessor {
    private val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)

    suspend fun extractText(bitmap: Bitmap): Result<String> = suspendCancellableCoroutine { cont ->
        val image = InputImage.fromBitmap(bitmap, 0)
        recognizer.process(image)
            .addOnSuccessListener { visionText ->
                val cleaned = visionText.textBlocks
                    .joinToString("\n") { block -> block.text.trim() }
                    .replace(Regex("[ \\t]+"), " ")
                    .trim()
                if (cont.isActive) {
                    cont.resume(Result.success(cleaned))
                }
            }
            .addOnFailureListener { e ->
                if (cont.isActive) {
                    cont.resume(Result.failure(e))
                }
            }
    }

    fun close() {
        recognizer.close()
    }
}
