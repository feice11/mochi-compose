// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.sound

import android.content.Context
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList

private val WaveformCache = ConcurrentHashMap<MochiSoundCue, ImmutableList<Float>>(MochiSoundCue.entries.size)
private val DurationCache = ConcurrentHashMap<MochiSoundCue, Long>(MochiSoundCue.entries.size)

public fun MochiSoundCue.waveformTrace(context: Context, bins: Int = 72): ImmutableList<Float> {
    val targetBins = bins.coerceIn(16, 256)
    if (targetBins == 72) {
        WaveformCache[this]?.let { return it }
    }
    val parsed = readWavWaveformBins(context, "mochi-sound/${assetPrefix}_1.wav", targetBins, this)
    if (targetBins == 72 && parsed.isNotEmpty()) {
        WaveformCache.putIfAbsent(this, parsed)
    }
    return parsed
}

public fun MochiSoundCue.durationMillis(context: Context): Long {
    DurationCache[this]?.let { return it }
    waveformTrace(context, bins = 72)
    return DurationCache[this] ?: durationMillis.toLong()
}

internal fun readWavWaveformBins(
    context: Context,
    assetPath: String,
    bins: Int,
    cueForDuration: MochiSoundCue? = null,
): ImmutableList<Float> = runCatching {
    val bytes = context.assets.open(assetPath).use { it.readBytes() }
    if (bytes.size <= 44) return@runCatching persistentListOf()
    var dataOffset = 12
    var dataLen = bytes.size - 44
    val buf = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
    while (dataOffset + 8 <= bytes.size) {
        val id0 = bytes[dataOffset].toInt().toChar()
        val id1 = bytes[dataOffset + 1].toInt().toChar()
        val id2 = bytes[dataOffset + 2].toInt().toChar()
        val id3 = bytes[dataOffset + 3].toInt().toChar()
        val chunkSize = buf.getInt(dataOffset + 4).coerceAtLeast(0)
        if (id0 == 'd' && id1 == 'a' && id2 == 't' && id3 == 'a') {
            dataOffset += 8
            dataLen = chunkSize.coerceAtMost(bytes.size - dataOffset)
            break
        }
        dataOffset += 8 + chunkSize + (chunkSize and 1)
    }
    val sampleCount = dataLen / 2
    if (sampleCount <= 0) return@runCatching persistentListOf()
    if (cueForDuration != null) {
        DurationCache.putIfAbsent(cueForDuration, (sampleCount * 1000L / 44_100L).coerceAtLeast(1L))
    }
    val out = ArrayList<Float>(bins)
    for (b in 0 until bins) {
        val start = (b.toLong() * sampleCount / bins).toInt()
        val end = (((b + 1L) * sampleCount / bins).toInt()).coerceAtLeast(start + 1).coerceAtMost(sampleCount)
        var peak = 0f
        for (i in start until end) {
            val pos = dataOffset + i * 2
            if (pos + 1 >= bytes.size) break
            val s = buf.getShort(pos) / 32768f
            if (abs(s) > abs(peak)) peak = s
        }
        out.add(peak.coerceIn(-1f, 1f))
    }
    out.toImmutableList()
}.getOrDefault(persistentListOf())
