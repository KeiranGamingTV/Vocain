package com.keiranhaas.vocaltrainer.ui

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.keiranhaas.vocaltrainer.RangeStep
import com.keiranhaas.vocaltrainer.TrainerViewModel
import com.keiranhaas.vocaltrainer.music.noteName

@Composable
fun RangeScreen(viewModel: TrainerViewModel, modifier: Modifier = Modifier) {
    val test = viewModel.range
    val context = LocalContext.current
    val permission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted -> if (granted) viewModel.recordRange() }

    BackHandler { viewModel.close() }

    Column(
        modifier = modifier.fillMaxSize().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically)
    ) {
        Text(
            when (test.step) {
                RangeStep.LOW -> "Hold your lowest comfortable note"
                RangeStep.HIGH -> "Now hold your highest comfortable note"
                RangeStep.DONE -> "Your range: ${noteName(viewModel.state.rangeLow)} to " +
                        noteName(viewModel.state.rangeHigh)
            },
            style = MaterialTheme.typography.headlineSmall,
            textAlign = TextAlign.Center
        )
        if (test.recording) {
            Text(test.heard ?: "Listening…", style = MaterialTheme.typography.displayMedium)
            CircularProgressIndicator()
        }
        test.message?.let { Text(it, textAlign = TextAlign.Center) }
        if (test.step != RangeStep.DONE) {
            Button(
                enabled = !test.recording,
                onClick = {
                    val granted = context.checkSelfPermission(Manifest.permission.RECORD_AUDIO) ==
                            PackageManager.PERMISSION_GRANTED
                    if (granted) viewModel.recordRange()
                    else permission.launch(Manifest.permission.RECORD_AUDIO)
                }
            ) { Text("Record for 4 seconds") }
        }
        TextButton(onClick = { viewModel.close() }) {
            Text(if (test.step == RangeStep.DONE) "Done" else "Cancel")
        }
    }
}