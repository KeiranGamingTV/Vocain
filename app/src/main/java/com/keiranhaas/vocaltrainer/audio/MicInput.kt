package com.keiranhaas.vocaltrainer.audio

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn

class MicInput {
    private val sampleRate = 44100
    private val windowSize = 2048
    private val hop = 1024

    @SuppressLint("MissingPermission")
    fun pitches(): Flow<Float?> = flow {
        val minBytes = AudioRecord.getMinBufferSize(
            sampleRate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_FLOAT
        )
        val record = AudioRecord(
            MediaRecorder.AudioSource.VOICE_RECOGNITION,
            sampleRate,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_FLOAT,
            maxOf(minBytes, windowSize * 8)
        )
        try {
            check(record.state == AudioRecord.STATE_INITIALIZED) { "Microphone unavailable" }
            record.startRecording()
            val detector = YinDetector(sampleRate)
            val window = FloatArray(windowSize)
            val chunk = FloatArray(hop)
            while (true) {
                val read = record.read(chunk, 0, hop, AudioRecord.READ_BLOCKING)
                check(read >= 0) { "Microphone read failed" }
                window.copyInto(window, 0, read, windowSize)
                chunk.copyInto(window, windowSize - read, 0, read)
                emit(detector.detect(window))
            }
        } finally {
            record.release()
        }
    }.flowOn(Dispatchers.Default)
}