package io.github.lector81.suplus

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.util.Log
import io.github.lector81.suplus.core.Signals
import kotlin.concurrent.thread

/** Odtwarza sygnaly ostrzezenia. Idzie kanalem alarmu, wiec dziala tez przy wyciszonych multimediach. */
class Sound {
    @Volatile private var turn = 0

    fun play(kind: Int, volume: Int) {
        val my = ++turn
        thread(name = "sygnal", isDaemon = true) {
            try {
                val samples = Signals.render(kind)
                val track = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT).setSampleRate(Signals.RATE)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build()
                    )
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .setBufferSizeInBytes(samples.size * 2)
                    .build()
                try {
                    track.write(samples, 0, samples.size)
                    val v = volume.coerceIn(0, 100) / 100f
                    track.setVolume(v * v)                    // glosnosc odczuwana rowniej niz przy skali liniowej
                    track.play()
                    val steps = samples.size * 10 / Signals.RATE + 2
                    for (i in 0 until steps) {
                        if (my != turn) break
                        Thread.sleep(100)
                    }
                    track.pause()
                } finally {
                    track.release()
                }
            } catch (e: Exception) {
                Log.w("Suplus", "dzwiek", e)
            }
        }
    }

    fun stop() {
        turn++
    }
}
