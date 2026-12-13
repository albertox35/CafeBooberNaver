package com.cafeboober.naver.core.tts

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import java.util.Locale
import java.util.UUID

/**
 * Voz de navegación en español de México.
 * - Pide foco de audio "transient may duck": Spotify/YT Music bajan volumen mientras habla.
 * - Usa USAGE_ASSISTANCE_NAVIGATION_GUIDANCE (sale por Bluetooth del casco si está conectado).
 */
class VoiceGuide(context: Context) : TextToSpeech.OnInitListener {

    private val audio = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val attrs = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_ASSISTANCE_NAVIGATION_GUIDANCE)
        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
        .build()
    private val focusRequest = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
        .setAudioAttributes(attrs)
        .build()

    private val tts = TextToSpeech(context.applicationContext, this)
    @Volatile private var ready = false
    private var pending: String? = null

    var enabled = true
    var lastLanguageStatus: String = "Inicializando voz…"
        private set

    override fun onInit(status: Int) {
        if (status != TextToSpeech.SUCCESS) { lastLanguageStatus = "Motor TTS no disponible"; return }
        val mx = Locale.forLanguageTag("es-MX")
        val r = tts.setLanguage(mx).let {
            if (it == TextToSpeech.LANG_MISSING_DATA || it == TextToSpeech.LANG_NOT_SUPPORTED) tts.setLanguage(Locale.forLanguageTag("es")) else it
        }
        lastLanguageStatus = when (r) {
            TextToSpeech.LANG_MISSING_DATA, TextToSpeech.LANG_NOT_SUPPORTED -> "Instala la voz en español en Ajustes › Texto a voz"
            else -> "Voz: ${tts.voice?.locale ?: mx}"
        }
        tts.setAudioAttributes(attrs)
        tts.setSpeechRate(1.05f)
        tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(id: String?) = Unit
            override fun onDone(id: String?) { audio.abandonAudioFocusRequest(focusRequest) }
            @Deprecated("Deprecated in Java")
            override fun onError(id: String?) { audio.abandonAudioFocusRequest(focusRequest) }
        })
        ready = true
        pending?.let { speak(it) }; pending = null
    }

    /** Habla interrumpiendo lo anterior (una instrucción vieja ya no sirve). */
    fun speak(text: String) {
        if (!enabled) return
        if (!ready) { pending = text; return }
        audio.requestAudioFocus(focusRequest)
        val params = Bundle().apply { putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, 1f) }
        val r = tts.speak(text, TextToSpeech.QUEUE_FLUSH, params, UUID.randomUUID().toString())
        if (r != TextToSpeech.SUCCESS) Log.w("VoiceGuide", "speak() falló: $r")
    }

    fun shutdown() { tts.stop(); tts.shutdown(); audio.abandonAudioFocusRequest(focusRequest) }
}
