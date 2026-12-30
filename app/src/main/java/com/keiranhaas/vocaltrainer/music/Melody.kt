package com.keiranhaas.vocaltrainer.music

import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject

const val REST = -1
const val MY_MELODIES = "My melodies"

data class MelodyNote(val midi: Int, val beats: Float)

data class Melody(val id: String, val name: String, val bpm: Int, val notes: List<MelodyNote>) {
    val playable get() = notes.any { it.midi != REST }

    private val lowest get() = notes.filter { it.midi != REST }.minOf { it.midi }

    fun toExercise() = Exercise(
        id, name, MY_MELODIES, bpm,
        notes.map { (if (it.midi == REST) REST_OFFSET else it.midi - lowest) to it.beats }
    )

    fun targets() = toExercise().targets(lowest)
}

class MelodyStore(private val prefs: SharedPreferences) {
    fun load(): List<Melody> {
        val array = JSONArray(prefs.getString("melodies", "[]") ?: "[]")
        return List(array.length()) { i ->
            val item = array.getJSONObject(i)
            val notes = item.getJSONArray("notes")
            Melody(
                item.getString("id"),
                item.getString("name"),
                item.getInt("bpm"),
                List(notes.length()) { n ->
                    val note = notes.getJSONArray(n)
                    MelodyNote(note.getInt(0), note.getDouble(1).toFloat())
                }
            )
        }
    }

    fun save(melodies: List<Melody>) {
        val array = JSONArray()
        melodies.forEach { melody ->
            val notes = JSONArray()
            melody.notes.forEach { notes.put(JSONArray().put(it.midi).put(it.beats.toDouble())) }
            array.put(
                JSONObject()
                    .put("id", melody.id)
                    .put("name", melody.name)
                    .put("bpm", melody.bpm)
                    .put("notes", notes)
            )
        }
        prefs.edit().putString("melodies", array.toString()).apply()
    }
}