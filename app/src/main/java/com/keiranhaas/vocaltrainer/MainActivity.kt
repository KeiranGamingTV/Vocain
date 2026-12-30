package com.keiranhaas.vocaltrainer

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.ui.Modifier
import com.keiranhaas.vocaltrainer.ui.HomeScreen
import com.keiranhaas.vocaltrainer.ui.PracticeScreen
import com.keiranhaas.vocaltrainer.ui.theme.VocainTheme
import com.keiranhaas.vocaltrainer.ui.ProgressScreen
import com.keiranhaas.vocaltrainer.ui.RangeScreen
import com.keiranhaas.vocaltrainer.ui.EditorScreen

class MainActivity : ComponentActivity() {
    private val viewModel: TrainerViewModel by viewModels()
    private val editor: EditorViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            VocainTheme {
                Scaffold(modifier = Modifier.fillMaxSize()) { padding ->
                    val modifier = Modifier.padding(padding)
                    when (viewModel.state.screen) {
                        Screen.HOME -> HomeScreen(viewModel, editor, modifier)
                        Screen.PRACTICE -> PracticeScreen(viewModel, modifier)
                        Screen.RANGE -> RangeScreen(viewModel, modifier)
                        Screen.PROGRESS -> ProgressScreen(viewModel, modifier)
                        Screen.EDITOR -> EditorScreen(viewModel, editor, modifier)
                    }
                }
            }
        }
    }

    override fun onStop() {
        super.onStop()
        if (!isChangingConfigurations) {
            viewModel.stop()
            editor.stop()
        }
    }
}