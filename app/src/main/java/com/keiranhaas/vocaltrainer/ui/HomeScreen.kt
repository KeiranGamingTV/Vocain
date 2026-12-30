package com.keiranhaas.vocaltrainer.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.keiranhaas.vocaltrainer.TrainerViewModel
import com.keiranhaas.vocaltrainer.music.VoiceType
import com.keiranhaas.vocaltrainer.music.exercises
import com.keiranhaas.vocaltrainer.music.noteName

fun starText(count: Int) = "★".repeat(count) + "☆".repeat(3 - count)

@Composable
fun HomeScreen(viewModel: TrainerViewModel, modifier: Modifier = Modifier) {
    val state = viewModel.state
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
}