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
import kotlin.math.roundToInt

enum class Phase { IDLE, LISTEN, SING, DONE }

enum class Screen { HOME, PRACTICE, RANGE, PROGRESS, EDITOR }

enum class RangeStep { LOW, HIGH, DONE }

const val LEAD_IN = 2f

data class RangeTest(
    val step: RangeStep = RangeStep.LOW,
    val recording: Boolean = false,
    val low: Int = 0,
    val heard: String? = null,
    val message: String? = null
)

data class TrainerState(
    val voice: VoiceType,
    val tolerance: Int,
    val rangeLow: Int,
    val rangeHigh: Int,
    val useRange: Boolean,
    val screen: Screen = Screen.HOME,
    val exercise: Exercise? = null,
    val root: Int = 0,
    val targets: List<Target> = emptyList(),
    val phase: Phase = Phase.IDLE,
    val time: Float = -LEAD_IN,
    val points: List<PitchPoint> = emptyList(),
    val result: Result? = null,
    val runTolerance: Int = tolerance,
    val error: String? = null,
    val history: List<PracticeRun> = emptyList()
)

class TrainerViewModel(app: Application) : AndroidViewModel(app) {
    private val prefs = app.getSharedPreferences("vocain", Context.MODE_PRIVATE)
    private val history = History(prefs)
    private val mic = MicInput()
    private val player = TonePlayer()
    private var job: Job? = null

    var state by mutableStateOf(
        TrainerState(
            voice = VoiceType.entries[prefs.getInt("voice", VoiceType.TENOR.ordinal)],
            tolerance = prefs.getInt("tolerance", 50),
            rangeLow = prefs.getInt("range_low", -1),
            rangeHigh = prefs.getInt("range_high", -1),
            useRange = prefs.getBoolean("use_range", false)
        )
    )
        private set

    var range by mutableStateOf(RangeTest())
        private set

    fun stars(id: String) = prefs.getInt("stars_$id", 0)

    fun unlocked(exercise: Exercise): Boolean {
        if (exercise.category == MY_MELODIES) return true
        val group = exercises.filter { it.category == exercise.category }
        val index = group.indexOf(exercise)
        return index == 0 || stars(group[index - 1].id) > 0 || stars(exercise.id) > 0
    }

    fun setVoice(voice: VoiceType) {
        prefs.edit().putInt("voice", voice.ordinal).putBoolean("use_range", false).apply()
        state = state.copy(voice = voice, useRange = false)
    }

    fun useMyRange() {
        prefs.edit().putBoolean("use_range", true).apply()
        state = state.copy(useRange = true)
    }

    fun open(exercise: Exercise) {
        val root = if (state.useRange && state.rangeLow >= 0) {
            (state.rangeLow + state.rangeHigh - exercise.low - exercise.high).floorDiv(2)
        } else {
            state.voice.root - maxOf(0, (exercise.high - 12) / 2)
        }
        state = state.copy(
            screen = Screen.PRACTICE,
            exercise = exercise,
            root = root,
            targets = exercise.targets(root),
            phase = Phase.IDLE,
            time = -LEAD_IN,
            points = emptyList(),
            result = null,
            runTolerance = state.tolerance,
            error = null
        )
    }

    fun openRange() {
        range = RangeTest()
        state = state.copy(screen = Screen.RANGE)
    }

    fun openProgress() {
        state = state.copy(screen = Screen.PROGRESS, history = history.load())
    }

    fun openEditor() {
        stop()
        state = state.copy(screen = Screen.EDITOR)
    }

    fun close() {
        stop()
        state = state.copy(screen = Screen.HOME, exercise = null)
    }

    fun stop() {
        job?.cancel()
        player.stop()
        range = range.copy(recording = false)
        if (state.phase == Phase.LISTEN || state.phase == Phase.SING) {
            state = state.copy(phase = Phase.IDLE, time = -LEAD_IN, points = emptyList())
        }
    }

    fun start() {
        stop()
        val exercise = state.exercise ?: return
        val targets = if (exercise.isEar) exercise.targets(state.root) else state.targets
        val end = targets.last().end + 0.3f
        val headphones = hasHeadphones()
        val listenFirst = exercise.isEar || !headphones
        val guide = headphones && !exercise.isEar
        state = state.copy(
            targets = targets, result = null, error = null,
            points = emptyList(), runTolerance = state.tolerance
        )
        job = viewModelScope.launch {
            try {
                if (listenFirst) {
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
                if (guide) player.play(player.render(targets, LEAD_IN, cue = true))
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

    fun recordRange() {
        stop()
        range = range.copy(recording = true, heard = null, message = null)
        job = viewModelScope.launch {
            try {
                val values = mutableListOf<Float>()
                val begin = SystemClock.elapsedRealtime()
                mic.pitches()
                    .takeWhile { SystemClock.elapsedRealtime() - begin < 4000 }
                    .collect { hz ->
                        if (hz != null) {
                            val midi = hzToMidi(hz)
                            values += midi
                            range = range.copy(heard = noteName(midi.roundToInt()))
                        }
                    }
                saveRange(values)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                range = range.copy(recording = false, message = e.message ?: "Audio error")
            }
        }
    }

    private fun saveRange(values: List<Float>) {
        if (values.size < 30) {
            range = range.copy(recording = false, message = "Hold one steady note and try again.")
            return
        }
        val note = values.sorted()[values.size / 2].roundToInt()
        if (range.step == RangeStep.LOW) {
            range = RangeTest(step = RangeStep.HIGH, low = note)
        } else if (note - range.low < 7) {
            range = range.copy(recording = false, message = "That's close to your low note. Go higher.")
        } else {
            prefs.edit()
                .putInt("range_low", range.low)
                .putInt("range_high", note)
                .putBoolean("use_range", true)
                .apply()
            state = state.copy(rangeLow = range.low, rangeHigh = note, useRange = true)
            range = range.copy(step = RangeStep.DONE, recording = false)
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
            history.add(
                PracticeRun(
                    System.currentTimeMillis(), id, result.score, state.runTolerance, result.notes
                )
            )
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