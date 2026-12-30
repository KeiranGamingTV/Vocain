package com.keiranhaas.vocaltrainer.ui

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import com.keiranhaas.vocaltrainer.Phase
import com.keiranhaas.vocaltrainer.TrainerViewModel
import com.keiranhaas.vocaltrainer.music.Result
import com.keiranhaas.vocaltrainer.music.noteName
import kotlin.math.abs
import kotlin.math.roundToInt
import com.keiranhaas.vocaltrainer.music.intervalName

@Composable
fun PracticeScreen(viewModel: TrainerViewModel, modifier: Modifier = Modifier) {
    val state = viewModel.state
    val context = LocalContext.current
    val view = LocalView.current
    val running = state.phase == Phase.LISTEN || state.phase == Phase.SING
    val permission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted -> if (granted) viewModel.start() }

    BackHandler { viewModel.close() }
    DisposableEffect(running) {
        view.keepScreenOn = running
        onDispose { view.keepScreenOn = false }
    }

    Column(
        modifier = modifier.fillMaxSize().padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = { viewModel.close() }) { Text("Back") }
            Text(
                state.exercise?.name.orEmpty(),
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.weight(1f)
            )
        }

        val exercise = state.exercise ?: return@Column
        val status = when (state.phase) {
            Phase.IDLE ->
                if (exercise.isEar) "Listen, then sing it back"
                else "Headphones let the guide play while you sing"
            Phase.LISTEN -> "Listen first"
            Phase.SING -> if (state.time < 0) "Get ready" else currentNote(viewModel)
            Phase.DONE -> "Finished"
        }
        Text(state.error ?: status, style = MaterialTheme.typography.titleMedium)

        PitchGraph(
            targets = state.targets,
            points = state.points,
            time = state.time,
            tolerance = state.runTolerance,
            low = state.root + exercise.low - 4,
            high = state.root + exercise.high + 4,
            showTargets = !exercise.isEar || state.phase == Phase.DONE,
            modifier = Modifier.fillMaxWidth().weight(1f)
        )

        if (exercise.isEar && state.phase == Phase.DONE) {
            val notes = state.targets.map { it.midi }
            val interval =
                if (notes.size == 2) " (${intervalName(abs(notes[1] - notes[0]))})" else ""
            Text("It was ${notes.joinToString(" → ") { noteName(it) }}$interval")
        }

        state.result?.let { ResultCard(it, state.tolerance) }

        Button(
            modifier = Modifier.fillMaxWidth(),
            onClick = {
                val granted = context.checkSelfPermission(Manifest.permission.RECORD_AUDIO) ==
                        PackageManager.PERMISSION_GRANTED
                when {
                    running -> viewModel.stop()
                    granted -> viewModel.start()
                    else -> permission.launch(Manifest.permission.RECORD_AUDIO)
                }
            }
        ) {
            Text(
                when {
                    running -> "Stop"
                    state.result == null -> "Start"
                    state.exercise?.isEar == true -> "Next question"
                    else -> "Try again"
                }
            )
        }
    }
}

private fun currentNote(viewModel: TrainerViewModel): String {
    val midi = viewModel.state.points.lastOrNull()?.midi ?: return "Sing!"
    val nearest = midi.roundToInt()
    val cents = ((midi - nearest) * 100).roundToInt()
    val sign = if (cents > 0) "+" else ""
    return "${noteName(nearest)}  $sign$cents cents"
}

@Composable
private fun ResultCard(result: Result, nextTolerance: Int) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                "${result.score}%  ${starText(result.stars)}",
                style = MaterialTheme.typography.headlineMedium
            )
            Text(
                when {
                    !result.sang -> "I didn't hear any singing."
                    result.biasCents > 15 -> "You tend to sing sharp. Relax down a little."
                    result.biasCents < -15 -> "You tend to sing flat. Add more breath support."
                    abs(result.biasCents) <= 5 -> "Nicely centered."
                    else -> "Close to center."
                }
            )
            result.weakest?.let { Text("Practice this note: $it") }
            Text("Next target: ±$nextTolerance cents")
        }
    }
}