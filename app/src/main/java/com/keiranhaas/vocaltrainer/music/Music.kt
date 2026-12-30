package com.keiranhaas.vocaltrainer.music

import kotlin.math.log2
import kotlin.math.pow

private val names = listOf("C", "C#", "D", "D#", "E", "F", "F#", "G", "G#", "A", "A#", "B")

private val intervals = listOf(
    "Unison", "Minor 2nd", "Major 2nd", "Minor 3rd", "Major 3rd", "Perfect 4th", "Tritone",
    "Perfect 5th", "Minor 6th", "Major 6th", "Minor 7th", "Major 7th", "Octave"
)

fun noteName(midi: Int) = "${names[midi.mod(12)]}${midi / 12 - 1}"

fun intervalName(semitones: Int) = intervals.getOrElse(semitones) { "$semitones semitones" }

fun hzToMidi(hz: Float) = 69f + 12f * log2(hz / 440f)

fun midiToHz(midi: Int) = 440f * 2f.pow((midi - 69) / 12f)

enum class VoiceType(val label: String, val root: Int) {
    BASS("Bass", 45),
    BARITONE("Baritone", 48),
    TENOR("Tenor", 52),
    ALTO("Alto", 57),
    SOPRANO("Soprano", 62)
}

const val REST_OFFSET = Int.MIN_VALUE
data class Target(val midi: Int, val start: Float, val end: Float)

data class Exercise(
    val id: String,
    val name: String,
    val category: String,
    val bpm: Int,
    val notes: List<Pair<Int, Float>> = emptyList(),
    val ear: Int = 0
) {
    val isEar get() = ear > 0
    val low get() = if (isEar) 0 else notes.filter { it.first != REST_OFFSET }.minOf { it.first }
    val high get() = if (isEar) 12 else notes.filter { it.first != REST_OFFSET }.maxOf { it.first }

    fun targets(root: Int): List<Target> {
        var time = 0f
        val source = if (isEar) randomNotes(ear) else notes
        return source.mapNotNull { (offset, beats) ->
            val length = beats * 60f / bpm
            val start = time
            time += length
            if (offset == REST_OFFSET) null
            else Target(root + offset, start, time - minOf(0.05f, length * 0.1f))
        }
    }
}

private fun randomNotes(count: Int): List<Pair<Int, Float>> {
    val offsets = when (count) {
        1 -> listOf(listOf(0, 2, 4, 5, 7, 9, 11, 12).random())
        2 -> listOf(0, listOf(2, 3, 4, 5, 7, 9, 12).random())
        else -> List(count) { listOf(0, 2, 4, 5, 7, 9).random() }
    }
    return offsets.map { it to 1.5f }
}

private fun even(vararg offsets: Int) = offsets.map { it to 1f }

private fun melody(text: String) = text.split(" ").map {
    val parts = it.split(":")
    parts[0].toInt() to (parts.getOrNull(1)?.toFloat() ?: 1f)
}

val exercises = listOf(
    Exercise("major", "Major scale", "Scales", 80,
        even(0, 2, 4, 5, 7, 9, 11, 12, 11, 9, 7, 5, 4, 2, 0)),
    Exercise("minor", "Natural minor scale", "Scales", 80,
        even(0, 2, 3, 5, 7, 8, 10, 12, 10, 8, 7, 5, 3, 2, 0)),
    Exercise("pentatonic", "Major pentatonic", "Scales", 80,
        even(0, 2, 4, 7, 9, 12, 9, 7, 4, 2, 0)),
    Exercise("arpeggio", "Major arpeggio", "Scales", 72,
        even(0, 4, 7, 12, 7, 4, 0)),
    Exercise("chromatic", "Chromatic steps", "Scales", 70,
        even(0, 1, 2, 3, 4, 5, 6, 7, 6, 5, 4, 3, 2, 1, 0)),
    Exercise("twinkle", "Twinkle Twinkle", "Melodies", 90,
        melody("0 0 7 7 9 9 7:2 5 5 4 4 2 2 0:2")),
    Exercise("ode", "Ode to Joy", "Melodies", 96,
        melody("4 4 5 7 7 5 4 2 0 0 2 4 4:1.5 2:0.5 2:2")),
    Exercise("jacques", "Frère Jacques", "Melodies", 96,
        melody("0 2 4 0 0 2 4 0 4 5 7:2 4 5 7:2")),
    Exercise("hold_low", "Hold a low note", "Hold the note", 60, listOf(0 to 6f)),
    Exercise("hold_mid", "Hold a middle note", "Hold the note", 60, listOf(4 to 6f)),
    Exercise("hold_high", "Hold a high note", "Hold the note", 60, listOf(7 to 6f)),
    Exercise("ear_note", "Echo a note", "Ear training", 70, ear = 1),
    Exercise("ear_interval", "Echo an interval", "Ear training", 70, ear = 2),
    Exercise("ear_phrase", "Echo a phrase", "Ear training", 70, ear = 3)
)