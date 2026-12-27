package com.keiranhaas.vocaltrainer.audio

import kotlin.math.sqrt

class YinDetector(private val sampleRate: Int) {
    private val minTau = sampleRate / 1200
    private val maxTau = sampleRate / 60
    private val diff = FloatArray(maxTau + 1)

    fun detect(samples: FloatArray): Float? {
        var energy = 0f
        for (s in samples) energy += s * s
        if (sqrt(energy / samples.size) < 0.01f) return null

        val window = samples.size - maxTau
        var runningSum = 0f
        diff[0] = 1f
        for (tau in 1..maxTau) {
            var sum = 0f
            for (i in 0 until window) {
                val d = samples[i] - samples[i + tau]
                sum += d * d
            }
            runningSum += sum
            diff[tau] = if (runningSum == 0f) 1f else sum * tau / runningSum
        }

        var tau = minTau
        while (tau < maxTau && diff[tau] >= 0.15f) tau++
        if (tau >= maxTau) return null
        while (tau + 1 < maxTau && diff[tau + 1] < diff[tau]) tau++

        val a = diff[tau - 1]
        val b = diff[tau]
        val c = diff[tau + 1]
        val denom = a - 2 * b + c
        val shift = if (denom == 0f) 0f else 0.5f * (a - c) / denom
        return sampleRate / (tau + shift)
    }
}