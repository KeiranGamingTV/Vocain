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

class MainActivity : ComponentActivity() {
    private val viewModel: TrainerViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            VocainTheme {
                Scaffold(modifier = Modifier.fillMaxSize()) { padding ->
                    val modifier = Modifier.padding(padding)
                    if (viewModel.state.exercise == null) {
                        HomeScreen(viewModel, modifier)
                    } else {
                        PracticeScreen(viewModel, modifier)
                    }
                }
            }
        }
    }

    override fun onStop() {
        super.onStop()
        if (!isChangingConfigurations) viewModel.stop()
    }
}