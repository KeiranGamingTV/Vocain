package com.keiranhaas.vocaltrainer.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.keiranhaas.vocaltrainer.EditorViewModel
import com.keiranhaas.vocaltrainer.TrainerViewModel
import com.keiranhaas.vocaltrainer.music.REST
import com.keiranhaas.vocaltrainer.music.noteName

private fun beatText(beats: Float) =
    if (beats % 1f == 0f) beats.toInt().toString() else beats.toString()

@Composable
fun EditorScreen(
    viewModel: TrainerViewModel,
    editor: EditorViewModel,
    modifier: Modifier = Modifier
) {
    val draft = editor.draft
    val listState = rememberLazyListState()
    val leave = {
        editor.stop()
        viewModel.close()
    }

    BackHandler { leave() }
    LaunchedEffect(draft.notes.size) {
        if (editor.selected == null && draft.notes.isNotEmpty()) {
            listState.scrollToItem(draft.notes.lastIndex)
        }
    }

    Column(
        modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        TextButton(onClick = leave) { Text("Cancel") }
        OutlinedTextField(
            value = draft.name,
            onValueChange = { editor.rename(it) },
            label = { Text("Name") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedButton(onClick = { editor.changeTempo(-5) }) { Text("−") }
            Text("${draft.bpm} BPM", modifier = Modifier.padding(horizontal = 16.dp))
            OutlinedButton(onClick = { editor.changeTempo(5) }) { Text("+") }
        }

        if (draft.notes.isEmpty()) {
            Text("Tap a note below to add it.")
        } else {
            LazyRow(state = listState, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                itemsIndexed(draft.notes) { index, note ->
                    val name = if (note.midi == REST) "Rest" else noteName(note.midi)
                    FilterChip(
                        selected = editor.selected == index,
                        onClick = { editor.select(index) },
                        label = { Text("$name · ${beatText(note.beats)}") }
                    )
                }
            }
        }

        Text("Length in beats")
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(0.25f, 0.5f, 1f, 2f, 4f).forEach { beats ->
                FilterChip(
                    selected = editor.length == beats,
                    onClick = { editor.chooseLength(beats) },
                    label = { Text(beatText(beats)) }
                )
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedButton(onClick = { editor.changeOctave(-1) }) { Text("Lower") }
            Text("Octave ${editor.octave}", modifier = Modifier.padding(horizontal = 16.dp))
            OutlinedButton(onClick = { editor.changeOctave(1) }) { Text("Higher") }
        }
        (0 until 12).chunked(4).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                row.forEach { step ->
                    val midi = (editor.octave + 1) * 12 + step
                    FilledTonalButton(
                        onClick = { editor.put(midi) },
                        modifier = Modifier.weight(1f)
                    ) { Text(noteName(midi)) }
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { editor.put(REST) }) { Text("Rest") }
            OutlinedButton(onClick = { editor.deleteNote() }) { Text("Delete note") }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { editor.preview() }) { Text("Play") }
            OutlinedButton(onClick = { editor.stop() }) { Text("Stop") }
            Button(onClick = { if (editor.save()) leave() }) { Text("Save") }
        }
        editor.message?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        if (editor.melodies.any { it.id == draft.id }) {
            TextButton(onClick = {
                editor.delete()
                leave()
            }) { Text("Delete melody") }
        }
    }
}