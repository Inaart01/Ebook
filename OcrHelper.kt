package com.pribadi.pdfreader.util

import android.graphics.Bitmap
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.Text
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/** OCR offline (model ML Kit ikut terpasang di aplikasi). Mendukung aksara Latin, termasuk bahasa Indonesia. */
object OcrHelper {
    private val recognizer by lazy { TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS) }

    suspend fun recognize(bitmap: Bitmap): String = suspendCancellableCoroutine { cont ->
        recognizer.process(InputImage.fromBitmap(bitmap, 0))
            .addOnSuccessListener { cont.resume(toParagraphs(it)) }
            .addOnFailureListener { cont.resumeWithException(it) }
    }

    /** Satu blok teks = satu paragraf; baris disambung dan kata yang terpotong tanda hubung digabung. */
    private fun toParagraphs(t: Text): String =
        t.textBlocks
            .map { b -> b.lines.joinToString(" ") { it.text }.replace(Regex("-\\s(?=\\p{Ll})"), "").trim() }
            .filter { it.isNotBlank() }
            .joinToString("\n\n")
}
