package com.keiranhaas.vocaltrainer.music

import kotlin.math.abs
import kotlin.math.roundToInt

data class PitchPoint(val time: Float, val midi: Float?)

data class Result(
    val score: Int,
    val stars: Int,
    val biasCents: Int,
    val weakest: String?,
    val sang: Boolean,
    val notes: List<Pair<Int, Float>>
)

fun scoreRun(targets: List<Target>, points: List<PitchPoint>, tolerance: Int): Result {
    var offsetSum = 0f
    var offsetCount = 0
    val noteScores = targets.map { target ->
        val from = target.start + minOf(0.25f, (target.end - target.start) * 0.3f)
        val frames = points.filter { it.time in from..target.end }
        var total = 0f
        for (point in frames) {
            val midi = point.midi ?: continue
            val cents = (midi - target.midi) * 100
            if (abs(cents) <= 200) {
                offsetSum += cents
                offsetCount++
            }
            total += when {
                abs(cents) <= tolerance -> 1f
                abs(cents) <= tolerance * 2 -> 0.5f
                else -> 0f
            }
        }
        target to if (frames.isEmpty()) 0f else total / frames.size
    }
    val score = (noteScores.map { it.second }.average() * 100).roundToInt()
    val stars = when {
        score >= 90 -> 3
        score >= 75 -> 2
        score >= 50 -> 1
        else -> 0
    }
    val weakest = noteScores.minByOrNull { it.second }
        ?.takeIf { it.second < 0.75f }
        ?.let { noteName(it.first.midi) }
    val bias = if (offsetCount == 0) 0 else (offsetSum / offsetCount).roundToInt()
    val notes = noteScores.map { it.first.midi to it.second }
    return Result(score, stars, bias, weakest, points.any { it.midi != null }, notes)
}