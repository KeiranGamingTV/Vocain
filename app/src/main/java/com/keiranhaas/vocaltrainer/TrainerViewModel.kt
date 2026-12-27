package com.keiranhaas.vocaltrainer

import android.app.Application
import android.content.Context
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.SystemClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.keiranhaas.vocaltrainer.audio.MicInput
import com.keiranhaas.vocaltrainer.audio.TonePlayer
import com.keiranhaas.vocaltrainer.music.*
import com.keiranhaas.vocaltrainer.music.Target
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.takeWhile
import kotlinx.coroutines.launch

enum class Phase { IDLE, LISTEN, SING, DONE }

const val LEAD_IN = 2f

data class TrainerState(
    val voice: VoiceType,
    val tolerance: Int,
    val exercise: Exercise? = null,
    val targets: List<Target> = emptyList(),
    val phase: Phase = Phase.IDLE,
    val time: Float = -LEAD_IN,
    val points: List<PitchPoint> = emptyList(),
    val result: Result? = null,
    val runTolerance: Int = tolerance,
    val error: String? = null
)

class TrainerViewModel(app: Application) : AndroidViewModel(app) {
    private val prefs = app.getSharedPreferences("vocain", Context.MODE_PRIVATE)
    private val mic = MicInput()
    private val player = TonePlayer()
    private var job: Job? = null

    var state by mutableStateOf(
        TrainerState(
            voice = VoiceType.entries[prefs.getInt("voice", VoiceType.TENOR.ordinal)],
            tolerance = prefs.getInt("tolerance", 50)
        )
    )
        private set

    fun stars(id: String) = prefs.getInt("stars_$id", 0)

    fun setVoice(voice: VoiceType) {
        prefs.edit().putInt("voice", voice.ordinal).apply()
        state = state.copy(voice = voice)
    }

    fun open(exercise: Exercise) {
        state = TrainerState(
            voice = state.voice,
            tolerance = state.tolerance,
            exercise = exercise,
            targets = exercise.targets(state.voice.root)
        )
    }

    fun close() {
        stop()
        state = TrainerState(voice = state.voice, tolerance = state.tolerance)
    }

    fun stop() {
        job?.cancel()
        player.stop()
        if (state.phase == Phase.LISTEN || state.phase == Phase.SING) {
            state = state.copy(phase = Phase.IDLE, time = -LEAD_IN, points = emptyList())
        }
    }

    fun start() {
        stop()
        val targets = state.targets
        val end = targets.last().end + 0.3f
        val headphones = hasHeadphones()
        state = state.copy(
            result = null, error = null, points = emptyList(), runTolerance = state.tolerance
        )
        job = viewModelScope.launch {
            try {
                if (!headphones) {
                    state = state.copy(phase = Phase.LISTEN, time = -LEAD_IN)
                    player.play(player.render(targets, LEAD_IN, cue = false))
                    val begin = SystemClock.elapsedRealtime()
                    while (elapsed(begin) < end) {
                        state = state.copy(time = elapsed(begin))
                        delay(16)
                    }
                    player.stop()
                }
                state = state.copy(phase = Phase.SING, time = -LEAD_IN)
                if (headphones) player.play(player.render(targets, LEAD_IN, cue = true))
                val begin = SystemClock.elapsedRealtime()
                val points = mutableListOf<PitchPoint>()
                mic.pitches()
                    .takeWhile { elapsed(begin) < end }
                    .collect { hz ->
                        val time = elapsed(begin)
                        points += PitchPoint(time, hz?.let { hzToMidi(it) })
                        state = state.copy(time = time, points = points.toList())
                    }
                player.stop()
                finish(targets, points)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                player.stop()
                state = state.copy(phase = Phase.IDLE, error = e.message ?: "Audio error")
            }
        }
    }

    private fun elapsed(begin: Long) =
        (SystemClock.elapsedRealtime() - begin) / 1000f - LEAD_IN

    private fun finish(targets: List<Target>, points: List<PitchPoint>) {
        val id = state.exercise?.id ?: return
        val result = scoreRun(targets, points, state.runTolerance)
        var tolerance = state.tolerance
        if (result.sang) {
            if (result.score >= 85) tolerance = maxOf(15, tolerance - 5)
            if (result.score < 60) tolerance = minOf(60, tolerance + 5)
        }
        prefs.edit()
            .putInt("tolerance", tolerance)
            .putInt("stars_$id", maxOf(stars(id), result.stars))
            .apply()
        state = state.copy(phase = Phase.DONE, result = result, tolerance = tolerance)
    }

    private fun hasHeadphones(): Boolean {
        val audio = getApplication<Application>().getSystemService(AudioManager::class.java)
        val types = setOf(
            AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
            AudioDeviceInfo.TYPE_WIRED_HEADSET,
            AudioDeviceInfo.TYPE_USB_HEADSET,
            AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
            AudioDeviceInfo.TYPE_BLE_HEADSET
        )
        return audio.getDevices(AudioManager.GET_DEVICES_OUTPUTS).any { it.type in types }
    }

    override fun onCleared() {
        player.stop()
    }
}