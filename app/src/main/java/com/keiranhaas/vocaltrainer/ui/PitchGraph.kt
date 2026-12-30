package com.keiranhaas.vocaltrainer.ui

import androidx.compose.foundation.Canvas
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.keiranhaas.vocaltrainer.music.PitchPoint
import com.keiranhaas.vocaltrainer.music.Target
import com.keiranhaas.vocaltrainer.music.noteName
import kotlin.math.abs

@Composable
fun PitchGraph(
    targets: List<Target>,
    points: List<PitchPoint>,
    time: Float,
    tolerance: Int,
    low: Int,
    high: Int,
    showTargets: Boolean,
    modifier: Modifier = Modifier
) {
    val measurer = rememberTextMeasurer()
    val colors = MaterialTheme.colorScheme
    val labelStyle = TextStyle(color = colors.onSurfaceVariant, fontSize = 11.sp)
    val good = Color(0xFF2E9E5B)

    Canvas(modifier.clipToBounds()) {
        if (targets.isEmpty()) return@Canvas
        val semitone = size.height / (high - low)
        val cursor = size.width * 0.35f
        val perSecond = size.width / 6f
        fun x(t: Float) = cursor + (t - time) * perSecond
        fun y(midi: Float) = size.height - (midi - low) * semitone

        for (midi in low + 1 until high) {
            val lineY = y(midi.toFloat())
            drawLine(colors.outlineVariant, Offset(0f, lineY), Offset(size.width, lineY))
            drawText(measurer, noteName(midi), Offset(4f, lineY - 8.dp.toPx()), labelStyle)
        }

        val half = maxOf(semitone * tolerance / 100f, 3.dp.toPx())
        for (target in if (showTargets) targets else emptyList()) {
            drawRoundRect(
                color = colors.primary.copy(alpha = 0.35f),
                topLeft = Offset(x(target.start), y(target.midi.toFloat()) - half),
                size = Size((target.end - target.start) * perSecond, half * 2),
                cornerRadius = CornerRadius(6.dp.toPx())
            )
        }

        drawLine(colors.primary, Offset(cursor, 0f), Offset(cursor, size.height), 2.dp.toPx())

        var previous: PitchPoint? = null
        for (point in points) {
            val midi = point.midi
            val lastMidi = previous?.midi
            if (midi != null && lastMidi != null && abs(midi - lastMidi) < 3) {
                val target = targets.firstOrNull { point.time in it.start..it.end }
                val onPitch = showTargets && target != null &&
                        abs(midi - target.midi) * 100 <= tolerance
                drawLine(
                    color = if (onPitch) good else colors.tertiary,
                    start = Offset(x(previous!!.time), y(lastMidi)),
                    end = Offset(x(point.time), y(midi)),
                    strokeWidth = 5.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }
            previous = point
        }

        points.lastOrNull()?.midi?.let {
            drawCircle(colors.tertiary, 8.dp.toPx(), Offset(cursor, y(it).coerceIn(0f, size.height)))
        }
    }
}