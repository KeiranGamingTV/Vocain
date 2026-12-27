package com.keiranhaas.vocaltrainer.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import com.keiranhaas.vocaltrainer.music.Target
import com.keiranhaas.vocaltrainer.music.midiToHz
import kotlin.math.PI
import kotlin.math.sin

class TonePlayer {
    private val sampleRate = 44100
    private var track: AudioTrack? = null

    fun render(targets: List<Target>, leadIn: Float, cue: Boolean): FloatArray {
        val total = leadIn + targets.last().end + 0.3f
        val out = FloatArray((total * sampleRate).toInt())
        if (cue) addTone(out, targets.first().midi, 0.2f, 1.2f)
        for (t in targets) addTone(out, t.midi, leadIn + t.start, leadIn + t.end)
        return out
    }

    private fun addTone(out: FloatArray, midi: Int, start: Float, end: Float) {
        val freq = midiToHz(midi)
        val first = (start * sampleRate).toInt()
        val last = minOf((end * sampleRate).toInt(), out.size)
        val fade = sampleRate / 50
        for (i in first until last) {
            val envelope = minOf(1f, (i - first) / fade.toFloat(), (last - i) / fade.toFloat())
            val phase = 2 * PI * freq * (i - first) / sampleRate
            val wave = sin(phase) + 0.3 * sin(2 * phase) + 0.1 * sin(3 * phase)
            out[i] = (wave * 0.25).toFloat() * envelope
        }
    }

    fun play(samples: FloatArray) {
        stop()
        val newTrack = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setSampleRate(sampleRate)
                    .setEncoding(AudioFormat.ENCODING_PCM_FLOAT)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
            )
            .setTransferMode(AudioTrack.MODE_STATIC)
            .setBufferSizeInBytes(samples.size * 4)
            .build()
        newTrack.write(samples, 0, samples.size, AudioTrack.WRITE_BLOCKING)
        newTrack.play()
        track = newTrack
    }

    fun stop() {
        track?.release()
        track = null
    }
}