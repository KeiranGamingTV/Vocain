package com.keiranhaas.vocaltrainer

import android.app.Application
import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.keiranhaas.vocaltrainer.audio.TonePlayer
import com.keiranhaas.vocaltrainer.music.*
import com.keiranhaas.vocaltrainer.music.Target
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class EditorViewModel(app: Application) : AndroidViewModel(app) {
    private val store = MelodyStore(app.getSharedPreferences("vocain", Context.MODE_PRIVATE))
    private val player = TonePlayer()
    private var importName = ""

    var melodies by mutableStateOf(store.load())
        private set
    var draft by mutableStateOf(blank())
        private set
    var selected by mutableStateOf<Int?>(null)
        private set
    var length by mutableStateOf(1f)
        private set
    var octave by mutableStateOf(4)
        private set
    var parts by mutableStateOf<List<MidiPart>>(emptyList())
        private set
    var message by mutableStateOf<String?>(null)
        private set

    private fun blank() = Melody("m${System.currentTimeMillis()}", "My melody", 90, emptyList())

    fun newMelody() = edit(blank())

    fun edit(melody: Melody) {
        draft = melody
        selected = null
        message = null
    }

    fun rename(name: String) {
        draft = draft.copy(name = name)
    }

    fun changeTempo(delta: Int) {
        draft = draft.copy(bpm = (draft.bpm + delta).coerceIn(30, 240))
    }

    fun changeOctave(delta: Int) {
        octave = (octave + delta).coerceIn(2, 6)
    }

    fun select(index: Int) {
        selected = if (selected == index) null else index
    }

    fun chooseLength(beats: Float) {
        length = beats
        val index = selected ?: return
        replace(index, draft.notes[index].copy(beats = beats))
    }

    fun put(midi: Int) {
        val index = selected
        if (index == null) {
            draft = draft.copy(notes = draft.notes + MelodyNote(midi, length))
        } else {
            replace(index, draft.notes[index].copy(midi = midi))
        }
        if (midi != REST) player.play(player.render(listOf(Target(midi, 0f, 0.4f)), 0f, false))
    }

    private fun replace(index: Int, note: MelodyNote) {
        draft = draft.copy(notes = draft.notes.toMutableList().also { it[index] = note })
    }

    fun deleteNote() {
        if (draft.notes.isEmpty()) return
        val index = selected ?: draft.notes.lastIndex
        draft = draft.copy(notes = draft.notes.filterIndexed { i, _ -> i != index })
        selected = null
    }

    fun preview() {
        if (draft.playable) player.play(player.render(draft.targets(), 0.1f, false))
    }

    fun stop() = player.stop()

    fun save(): Boolean {
        if (!draft.playable) {
            message = "Add at least one note."
            return false
        }
        val saved = draft.copy(name = draft.name.ifBlank { "My melody" })
        melodies = melodies.filter { it.id != saved.id } + saved
        store.save(melodies)
        return true
    }

    fun delete() {
        melodies = melodies.filter { it.id != draft.id }
        store.save(melodies)
    }

    fun importMidi(uri: Uri, onReady: () -> Unit) {
        message = null
        viewModelScope.launch {
            try {
                val found = withContext(Dispatchers.IO) { read(uri) }
                when (found.size) {
                    0 -> message = "No melody notes found in that file."
                    1 -> {
                        usePart(found.first())
                        onReady()
                    }
                    else -> parts = found
                }
            } catch (e: Exception) {
                message = "Couldn't read that MIDI file."
            }
        }
    }

    private fun read(uri: Uri): List<MidiPart> {
        val resolver = getApplication<Application>().contentResolver
        resolver.query(uri, null, null, null, null)?.use {
            if (it.moveToFirst()) {
                val name = it.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                val size = it.getColumnIndex(OpenableColumns.SIZE)
                if (name >= 0) importName = it.getString(name).substringBeforeLast('.')
                require(size < 0 || it.getLong(size) < 2_000_000)
            }
        }
        val bytes = requireNotNull(resolver.openInputStream(uri)).use { it.readBytes() }
        return parseMidi(bytes)
    }

    fun usePart(part: MidiPart) {
        edit(blank().copy(name = importName.ifBlank { "Imported" }, bpm = part.bpm, notes = part.notes))
        parts = emptyList()
    }

    fun dismissParts() {
        parts = emptyList()
    }

    override fun onCleared() {
        player.stop()
    }
}