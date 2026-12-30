package com.keiranhaas.vocaltrainer.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.dp
import com.keiranhaas.vocaltrainer.TrainerViewModel
import com.keiranhaas.vocaltrainer.music.noteName
import kotlin.math.roundToInt

@Composable
fun ProgressScreen(viewModel: TrainerViewModel, modifier: Modifier = Modifier) {
    val runs = viewModel.state.history
    BackHandler { viewModel.close() }

    Column(
        modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        TextButton(onClick = { viewModel.close() }) { Text("Back") }
        Text("Progress", style = MaterialTheme.typography.headlineMedium)
        if (runs.isEmpty()) {
            Text("Finish an exercise to see your progress.")
            return@Column
        }
        val average = runs.takeLast(30).map { it.score }.average().roundToInt()
        Text("${runs.size} runs saved. Recent average: $average%")

        Text("Score, last 30 runs (0–100%)", style = MaterialTheme.typography.titleMedium)
        LineChart(runs.takeLast(30).map { it.score / 100f })

        Text("Accuracy target (higher is stricter)", style = MaterialTheme.typography.titleMedium)
        LineChart(runs.takeLast(30).map { (60 - it.tolerance) / 45f })

        Text("Notes to work on", style = MaterialTheme.typography.titleMedium)
        runs.takeLast(100)
            .flatMap { it.notes }
            .groupBy({ it.first }, { it.second })
            .filterValues { it.size >= 3 }
            .mapValues { it.value.average().toFloat() }
            .entries
            .sortedBy { it.value }
            .take(5)
            .forEach { (midi, score) ->
                Text("${noteName(midi)}: ${(score * 100).roundToInt()}%")
                LinearProgressIndicator(progress = { score }, modifier = Modifier.fillMaxWidth())
            }
    }
}

@Composable
private fun LineChart(values: List<Float>) {
    val line = MaterialTheme.colorScheme.primary
    val grid = MaterialTheme.colorScheme.outlineVariant
    Canvas(Modifier.fillMaxWidth().height(140.dp).padding(8.dp)) {
        for (i in 0..4) {
            val y = size.height * i / 4
            drawLine(grid, Offset(0f, y), Offset(size.width, y))
        }
        val step = size.width / maxOf(values.size - 1, 1)
        val spots = values.mapIndexed { i, v -> Offset(i * step, size.height * (1 - v)) }
        spots.zipWithNext { a, b -> drawLine(line, a, b, 3.dp.toPx()) }
        spots.forEach { drawCircle(line, 4.dp.toPx(), it) }
    }
}