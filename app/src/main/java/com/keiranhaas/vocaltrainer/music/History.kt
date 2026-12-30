package com.keiranhaas.vocaltrainer.music

import android.content.SharedPreferences

data class PracticeRun(
    val time: Long,
    val id: String,
    val score: Int,
    val tolerance: Int,
    val notes: List<Pair<Int, Float>>
)

class History(private val prefs: SharedPreferences) {
    fun load(): List<PracticeRun> =
        prefs.getString("history", "").orEmpty().lines().filter { it.isNotBlank() }.map { line ->
            val parts = line.split("|")
            val notes = parts[4].split(";").map {
                val (midi, score) = it.split(":")
                midi.toInt() to score.toFloat()
            }
            PracticeRun(parts[0].toLong(), parts[1], parts[2].toInt(), parts[3].toInt(), notes)
        }

    fun add(run: PracticeRun) {
        val text = (load() + run).takeLast(300).joinToString("\n") { r ->
            val notes = r.notes.joinToString(";") { "${it.first}:${it.second}" }
            "${r.time}|${r.id}|${r.score}|${r.tolerance}|$notes"
        }
        prefs.edit().putString("history", text).apply()
    }
}