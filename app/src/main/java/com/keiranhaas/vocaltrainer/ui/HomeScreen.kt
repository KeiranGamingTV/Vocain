package com.keiranhaas.vocaltrainer.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.keiranhaas.vocaltrainer.EditorViewModel
import com.keiranhaas.vocaltrainer.TrainerViewModel
import com.keiranhaas.vocaltrainer.music.MY_MELODIES
import com.keiranhaas.vocaltrainer.music.VoiceType
import com.keiranhaas.vocaltrainer.music.exercises
import com.keiranhaas.vocaltrainer.music.noteName

fun starText(count: Int) = "★".repeat(count) + "☆".repeat(3 - count)

@Composable
fun HomeScreen(
    viewModel: TrainerViewModel,
    editor: EditorViewModel,
    modifier: Modifier = Modifier
) {
    val state = viewModel.state
    val picker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri -> if (uri != null) editor.importMidi(uri) { viewModel.openEditor() } }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item {
            Text("Vocain", style = MaterialTheme.typography.headlineLarge)
            Text("Current accuracy target: ±${state.tolerance} cents")
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (state.rangeLow >= 0) {
                    FilterChip(
                        selected = state.useRange,
                        onClick = { viewModel.useMyRange() },
                        label = {
                            Text("Mine ${noteName(state.rangeLow)}–${noteName(state.rangeHigh)}")
                        }
                    )
                }
                VoiceType.entries.forEach { voice ->
                    FilterChip(
                        selected = !state.useRange && voice == state.voice,
                        onClick = { viewModel.setVoice(voice) },
                        label = { Text(voice.label) }
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { viewModel.openRange() }) { Text("Test my range") }
                OutlinedButton(onClick = { viewModel.openProgress() }) { Text("Progress") }
            }
        }

        item {
            Text(MY_MELODIES, style = MaterialTheme.typography.titleLarge)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = {
                    editor.newMelody()
                    viewModel.openEditor()
                }) { Text("New melody") }
                OutlinedButton(onClick = { picker.launch(arrayOf("*/*")) }) { Text("Import MIDI") }
            }
            editor.message?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        }
        items(editor.melodies, key = { it.id }) { melody ->
            Card(
                onClick = { viewModel.open(melody.toExercise()) },
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(melody.name, modifier = Modifier.weight(1f))
                    Text(
                        starText(viewModel.stars(melody.id)),
                        color = MaterialTheme.colorScheme.primary
                    )
                    TextButton(onClick = {
                        editor.edit(melody)
                        viewModel.openEditor()
                    }) { Text("Edit") }
                }
            }
        }

        exercises.groupBy { it.category }.forEach { (category, list) ->
            item {
                Text(category, style = MaterialTheme.typography.titleLarge)
            }
            items(list, key = { it.id }) { exercise ->
                val unlocked = viewModel.unlocked(exercise)
                Card(
                    onClick = { viewModel.open(exercise) },
                    enabled = unlocked,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(exercise.name, modifier = Modifier.weight(1f))
                        Text(
                            if (unlocked) starText(viewModel.stars(exercise.id))
                            else "Locked: earn ★ above",
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }
    }

    if (editor.parts.isNotEmpty()) {
        AlertDialog(
            onDismissRequest = { editor.dismissParts() },
            title = { Text("Which part is the melody?") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    editor.parts.forEach { part ->
                        Text(
                            part.label,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    editor.usePart(part)
                                    viewModel.openEditor()
                                }
                                .padding(vertical = 12.dp)
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { editor.dismissParts() }) { Text("Cancel") }
            }
        )
    }
}