package br.dev.erick.giro.service

import android.content.Context
import android.media.AudioAttributes
import android.speech.tts.TextToSpeech
import br.dev.erick.giro.config.Format
import java.util.concurrent.atomic.AtomicInteger

/** Spoken updates in pt-BR (RF14, RF34). The engine starts lazily and stays up while recording. */
class VoiceService(private val context: Context) {

    private var tts: TextToSpeech? = null
    private var ready = false
    private val pending = mutableListOf<String>()
    private val ids = AtomicInteger()

    @Synchronized
    fun speak(text: String) {
        val engine = tts
        if (engine == null) {
            pending += text
            tts = TextToSpeech(context.applicationContext) { status -> onInit(status) }
            return
        }
        if (!ready) {
            pending += text
            return
        }
        engine.speak(text, TextToSpeech.QUEUE_ADD, null, "giro-${ids.incrementAndGet()}")
    }

    @Synchronized
    fun shutdown() {
        tts?.shutdown()
        tts = null
        ready = false
        pending.clear()
    }

    @Synchronized
    private fun onInit(status: Int) {
        val engine = tts ?: return
        if (status != TextToSpeech.SUCCESS) {
            pending.clear()
            return
        }
        engine.language = Format.locale
        engine.setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ASSISTANCE_NAVIGATION_GUIDANCE)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                .build(),
        )
        ready = true
        pending.forEach { engine.speak(it, TextToSpeech.QUEUE_ADD, null, "giro-${ids.incrementAndGet()}") }
        pending.clear()
    }

    companion object {
        /** "10 quilômetros. Média de 42 quilômetros por hora. Tempo: 18 minutos." */
        fun distanceUpdate(km: Int, avgKmh: Double, movingMs: Long): String {
            val minutes = movingMs / 60_000
            val time = if (minutes >= 60) "${minutes / 60} hora${if (minutes >= 120) "s" else ""} e ${minutes % 60} minutos" else "$minutes minutos"
            return "$km quilômetros. Média de ${Format.speed(avgKmh)} quilômetros por hora. Tempo: $time."
        }

        /** "Zero a cem: 5,82 segundos. Novo recorde!" */
        fun dragResult(label: String, seconds: Double, record: Boolean): String =
            "$label: ${Format.decimal(seconds, 2)} segundos." + if (record) " Novo recorde!" else ""
    }
}
