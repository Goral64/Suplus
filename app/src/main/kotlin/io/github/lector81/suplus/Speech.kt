package io.github.lector81.suplus

import android.content.Context
import android.media.AudioAttributes
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import java.util.Locale

/** NONE = jeszcze nie sprawdzono, MISSING = tablet nie ma polskiego glosu. */
enum class SpeechStatus { NONE, STARTING, READY, MISSING }

/** Czyta teksty glosem wbudowanym w tablet. onChange = zaczal albo skonczyl mowic. Metody wolac na glownym watku. */
class Speech(private val context: Context, private val scope: CoroutineScope, private val onChange: () -> Unit) {
    private val state = MutableStateFlow(SpeechStatus.NONE)
    val status: StateFlow<SpeechStatus> get() = state

    private class Line(val text: String, val volume: Int)

    private var tts: TextToSpeech? = null
    private var waiting: Line? = null                        // tekst, ktory czeka na uruchomienie glosu
    private val pending = LinkedHashSet<String>()
    private var number = 0
    val speaking get() = pending.isNotEmpty()
    val queued get() = pending.size

    /** Uruchamia glos; po braku polskiego glosu probuje jeszcze raz, bo uzytkownik mogl go doinstalowac. */
    fun prepare() {
        if (state.value == SpeechStatus.STARTING || state.value == SpeechStatus.READY) return
        shutdown()
        state.value = SpeechStatus.STARTING
        tts = try {
            TextToSpeech(context) { code -> scope.launch { started(code) } }
        } catch (e: Exception) {
            Log.w("Suplus", "mowa", e)
            state.value = SpeechStatus.MISSING
            null
        }
    }

    private fun started(code: Int) {
        val t = tts
        val ok = t != null && code == TextToSpeech.SUCCESS && runCatching { t.setLanguage(Locale("pl", "PL")) }.getOrDefault(TextToSpeech.LANG_NOT_SUPPORTED) >= TextToSpeech.LANG_AVAILABLE
        state.value = if (ok) SpeechStatus.READY else SpeechStatus.MISSING
        val first = waiting
        waiting = null
        if (!ok || t == null) return onChange()
        // ten sam kanal co sygnaly: slychac tez przy wyciszonych multimediach
        t.setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build())
        t.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(id: String) = Unit
            override fun onDone(id: String) = done(id)
            override fun onStop(id: String, interrupted: Boolean) = done(id)
            @Deprecated("Deprecated in Java") override fun onError(id: String) = done(id)
            override fun onError(id: String, code: Int) = done(id)
        })
        if (first != null) say(first.text, first.volume, now = true) else onChange()
    }

    private fun done(id: String) { scope.launch { if (pending.remove(id) && pending.isEmpty()) onChange() } }

    /** now = przerwij to, co jest czytane. */
    fun say(text: String, volume: Int, now: Boolean) {
        if (text.isBlank()) return
        prepare()
        if (state.value == SpeechStatus.STARTING) {
            waiting = Line(text, volume)
            return
        }
        val t = tts ?: return
        if (state.value != SpeechStatus.READY) return
        if (now) pending.clear()
        val id = "suplus-${++number}"
        pending += id
        onChange()
        val v = volume.coerceIn(0, 100) / 100f
        val options = Bundle().apply { putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, v * v) }
        if (t.speak(text, if (now) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD, options, id) != TextToSpeech.SUCCESS) {
            pending -= id
            if (pending.isEmpty()) onChange()
        }
    }

    fun stop() {
        waiting = null
        if (pending.isEmpty()) return
        pending.clear()
        runCatching { tts?.stop() }
        onChange()
    }

    /** Zwalnia usluge mowy, np. gdy panel jest w tle. */
    fun shutdown() {
        waiting = null
        pending.clear()
        runCatching { tts?.shutdown() }
        tts = null
        state.value = SpeechStatus.NONE
    }
}
