package com.pribadi.pdfreader.util

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import java.util.Locale

class TtsController(context: Context) {
    private lateinit var tts: TextToSpeech
    private var ready = false
    private var onFinished: (() -> Unit)? = null

    init {
        tts = TextToSpeech(context.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                val r = tts.setLanguage(Locale("id", "ID"))
                if (r == TextToSpeech.LANG_MISSING_DATA || r == TextToSpeech.LANG_NOT_SUPPORTED) {
                    tts.setLanguage(Locale.getDefault())
                }
                tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(id: String?) {}
                    override fun onDone(id: String?) { if (id == LAST) onFinished?.invoke() }
                    @Deprecated("Deprecated in Java")
                    override fun onError(id: String?) { if (id == LAST) onFinished?.invoke() }
                })
                ready = true
            }
        }
    }

    fun speak(text: String, rate: Float, done: () -> Unit): Boolean {
        if (!ready) return false
        onFinished = done
        tts.setSpeechRate(rate)
        tts.stop()
        val chunks = pack(text)
        chunks.forEachIndexed { i, c ->
            val id = if (i == chunks.lastIndex) LAST else "c$i"
            tts.speak(c, TextToSpeech.QUEUE_ADD, null, id)
        }
        return true
    }

    fun stop() { onFinished = null; if (ready) tts.stop() }
    fun shutdown() { stop(); tts.shutdown() }

    // TTS menolak input terlalu panjang, jadi dipecah per paragraf
    private fun pack(text: String): List<String> {
        val out = mutableListOf<String>()
        val sb = StringBuilder()
        for (para in text.split("\n\n").flatMap { it.chunked(MAX) }) {
            if (sb.isNotEmpty() && sb.length + para.length > MAX) { out += sb.toString(); sb.clear() }
            sb.append(para).append("\n\n")
        }
        if (sb.isNotBlank()) out += sb.toString()
        return out
    }

    private companion object { const val LAST = "last"; const val MAX = 3500 }
}
