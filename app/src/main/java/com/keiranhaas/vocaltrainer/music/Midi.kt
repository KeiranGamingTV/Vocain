package com.keiranhaas.vocaltrainer.music

import kotlin.math.roundToInt

data class MidiPart(val label: String, val bpm: Int, val notes: List<MelodyNote>)

private data class RawNote(val pitch: Int, val start: Long, val end: Long)

fun parseMidi(bytes: ByteArray): List<MidiPart> {
    var pos = 0
    fun u8() = bytes[pos++].toInt() and 0xFF
    fun u16() = (u8() shl 8) or u8()
    fun u32() = (u16() shl 16) or u16()
    fun tag() = String(bytes, pos, 4, Charsets.US_ASCII).also { pos += 4 }
    fun variable(): Int {
        var value = 0
        do {
            val b = u8()
            value = (value shl 7) or (b and 0x7F)
        } while (b and 0x80 != 0)
        return value
    }

    require(tag() == "MThd") { "Not a MIDI file" }
    val headerLength = u32()
    val headerStart = pos
    u16()
    val trackCount = u16()
    val division = u16()
    require(division > 0 && division and 0x8000 == 0) { "Unsupported MIDI timing" }
    pos = headerStart + headerLength

    val tempos = mutableListOf<Pair<Long, Int>>()
    val parts = linkedMapOf<Pair<Int, Int>, MutableList<RawNote>>()
    val trackNames = mutableMapOf<Int, String>()
    var track = 0

    while (track < trackCount && pos + 8 <= bytes.size) {
        val id = tag()
        val length = u32().coerceIn(0, bytes.size - pos - 4)
        val end = pos + length
        if (id != "MTrk") {
            pos = end
            continue
        }
        var tick = 0L
        var status = 0
        val held = mutableMapOf<Pair<Int, Int>, Long>()
        while (pos < end) {
            tick += variable()
            var event = u8()
            if (event < 0x80) {
                pos--
                event = status
            }
            when (event) {
                0xFF -> {
                    val type = u8()
                    val size = variable().coerceIn(0, end - pos)
                    val next = pos + size
                    if (type == 0x51 && size == 3) {
                        tempos += tick to ((u8() shl 16) or u16())
                    } else if (type == 0x03) {
                        trackNames[track] = String(bytes, pos, size).trim()
                    }
                    pos = next
                }
                0xF0, 0xF7 -> {
                    val size = variable().coerceIn(0, end - pos)
                    pos += size
                }
                else -> {
                    status = event
                    val kind = event and 0xF0
                    val channel = event and 0x0F
                    val first = u8()
                    val second = if (kind == 0xC0 || kind == 0xD0) 0 else u8()
                    if (channel != 9 && (kind == 0x90 || kind == 0x80)) {
                        val key = channel to first
                        held.remove(key)?.let {
                            parts.getOrPut(track to channel) { mutableListOf() }
                                .add(RawNote(first, it, tick))
                        }
                        if (kind == 0x90 && second > 0) held[key] = tick
                    }
                }
            }
        }
        pos = end
        track++
    }

    val sorted = tempos.sortedBy { it.first }
    val bpm = (60_000_000 / (sorted.firstOrNull()?.second ?: 500_000).coerceAtLeast(1))
        .coerceIn(30, 240)

    fun seconds(tick: Long): Double {
        var time = 0.0
        var last = 0L
        var tempo = 500_000
        for ((at, value) in sorted) {
            if (at >= tick) break
            time += (at - last) * tempo / 1e6 / division
            last = at
            tempo = value
        }
        return time + (tick - last) * tempo / 1e6 / division
    }

    fun grid(tick: Long) = (seconds(tick) * bpm / 60 * 4).roundToInt()

    return parts.map { (key, raw) ->
        val top = raw.groupBy { grid(it.start) }
            .mapValues { entry -> entry.value.maxBy { it.pitch } }
            .toList()
            .sortedBy { it.first }
        val offset = top.first().first
        val notes = mutableListOf<MelodyNote>()
        var cursor = 0
        var total = 0f
        for ((index, pair) in top.withIndex()) {
            val (gridStart, note) = pair
            val next = top.getOrNull(index + 1)?.first ?: Int.MAX_VALUE
            val start = gridStart - offset
            val end = maxOf(start + 1, minOf(grid(note.end), next) - offset)
            if (start > cursor) {
                val rest = minOf((start - cursor) / 4f, 4f)
                notes += MelodyNote(REST, rest)
                total += rest
            }
            notes += MelodyNote(note.pitch, (end - start) / 4f)
            total += (end - start) / 4f
            cursor = end
            if (total * 60f / bpm >= 90f) break
        }
        val name = trackNames[key.first].orEmpty().ifEmpty { "Track ${key.first + 1}" }
        val low = raw.minOf { it.pitch }
        val high = raw.maxOf { it.pitch }
        MidiPart(
            "$name, channel ${key.second + 1}: ${raw.size} notes, " +
                    "${noteName(low)}–${noteName(high)}",
            bpm,
            notes
        )
    }
}