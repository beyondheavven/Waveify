package com.beyondheavven.waveify.core.audio

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sqrt

/**
 * Turns raw audio frames (waveform + FFT magnitudes) into [AudioLevels] and detects beats
 * from sudden jumps of bass energy against its recent average.
 *
 * Pure Kotlin with no platform APIs: Android feeds it from `android.media.audiofx.Visualizer`,
 * iOS can feed it from an AVAudioEngine tap.
 */
class BeatAnalyzer(
    private val waveformPoints: Int = 96,
    private val bandCount: Int = 32,
    private val historySize: Int = 43,
    private val sensitivity: Float = 1.35f,
    private val minBeatIntervalMs: Long = 260L,
    private val signalTimeoutMs: Long = 1500L,
) {
    private val bassHistory = FloatArray(historySize)
    private var historyIndex = 0
    private var historyFilled = 0

    private var lastBeatMs: Long? = null
    private var lastSignalMs: Long? = null
    private var beatCount = 0
    private var lastBeatStrength = 0f

    private var waveformPeak = MIN_PEAK
    private var bassMax = MIN_BAND_MAX
    private var midMax = MIN_BAND_MAX
    private var trebleMax = MIN_BAND_MAX

    private val bandMax = FloatArray(bandCount) { MIN_BAND_MAX }
    private val bandLevels = FloatArray(bandCount)

    fun reset() {
        bassHistory.fill(0f)
        historyIndex = 0
        historyFilled = 0
        lastBeatMs = null
        lastSignalMs = null
        lastBeatStrength = 0f
        waveformPeak = MIN_PEAK
        bassMax = MIN_BAND_MAX
        midMax = MIN_BAND_MAX
        trebleMax = MIN_BAND_MAX
        bandMax.fill(MIN_BAND_MAX)
        bandLevels.fill(0f)
    }

    /**
     * @param waveform audio samples in -1..1.
     * @param magnitudes linear FFT magnitudes for bins 0..n/2.
     * @param binHz width of one FFT bin in Hz (sample rate / FFT size).
     * @param timestampMs monotonic time of this frame.
     */
    fun process(
        waveform: FloatArray,
        magnitudes: FloatArray,
        binHz: Float,
        timestampMs: Long,
    ): AudioLevels {
        val rms = rms(waveform)
        if (rms > SILENCE_RMS) lastSignalMs = timestampMs
        val hasSignal = lastSignalMs?.let { timestampMs - it < signalTimeoutMs } ?: false

        val bassRaw = bandEnergy(magnitudes, binHz, 30f, 150f)
        val midRaw = bandEnergy(magnitudes, binHz, 150f, 2000f)
        val trebleRaw = bandEnergy(magnitudes, binHz, 2000f, 8000f)

        bassMax = max(bassRaw, bassMax * BAND_DECAY).coerceAtLeast(MIN_BAND_MAX)
        midMax = max(midRaw, midMax * BAND_DECAY).coerceAtLeast(MIN_BAND_MAX)
        trebleMax = max(trebleRaw, trebleMax * BAND_DECAY).coerceAtLeast(MIN_BAND_MAX)

        detectBeat(bassRaw, timestampMs, hasSignal)

        return AudioLevels(
            waveform = normalizeWaveform(waveform),
            bass = (bassRaw / bassMax).coerceIn(0f, 1f),
            mid = (midRaw / midMax).coerceIn(0f, 1f),
            treble = (trebleRaw / trebleMax).coerceIn(0f, 1f),
            bands = computeBands(magnitudes, binHz, hasSignal),
            beatCount = beatCount,
            beatStrength = lastBeatStrength,
            hasSignal = hasSignal,
        )
    }

    private fun detectBeat(bass: Float, now: Long, hasSignal: Boolean) {
        if (historyFilled >= MIN_HISTORY && hasSignal) {
            var sum = 0f
            for (i in 0 until historyFilled) sum += bassHistory[i]
            val average = sum / historyFilled
            val sinceLast = lastBeatMs?.let { now - it } ?: Long.MAX_VALUE
            val loudEnough = bass > bassMax * MIN_BEAT_SHARE_OF_MAX
            if (average > 0f && loudEnough && bass > average * sensitivity && sinceLast >= minBeatIntervalMs) {
                beatCount++
                lastBeatMs = now
                lastBeatStrength = ((bass / average - sensitivity) / sensitivity + 0.35f).coerceIn(0f, 1f)
            }
        }
        bassHistory[historyIndex] = bass
        historyIndex = (historyIndex + 1) % historySize
        if (historyFilled < historySize) historyFilled++
    }

    /**
     * Log-spaced bands from 40 Hz to 12 kHz. Each band has its own slowly decaying maximum,
     * floored by a share of the loudest band so that quiet highs do not get inflated noise.
     * Rises fast and falls slowly, like a VU meter.
     */
    private fun computeBands(magnitudes: FloatArray, binHz: Float, hasSignal: Boolean): FloatArray {
        val out = FloatArray(bandCount)
        if (magnitudes.isEmpty() || binHz <= 0f) return out
        val minHz = 40f
        val maxHz = 12000f
        val ratio = maxHz / minHz
        val raw = FloatArray(bandCount)
        var loudest = 0f
        for (i in 0 until bandCount) {
            val from = minHz * ratio.pow(i / bandCount.toFloat())
            val to = minHz * ratio.pow((i + 1) / bandCount.toFloat())
            raw[i] = bandPeak(magnitudes, binHz, from, to)
            bandMax[i] = max(raw[i], bandMax[i] * BAND_DECAY).coerceAtLeast(MIN_BAND_MAX)
            loudest = max(loudest, bandMax[i])
        }
        for (i in 0 until bandCount) {
            val target = if (hasSignal) {
                (raw[i] / max(bandMax[i], loudest * BAND_FLOOR_SHARE)).coerceIn(0f, 1f)
            } else {
                0f
            }
            val previous = bandLevels[i]
            val speed = if (target > previous) BAND_ATTACK else BAND_RELEASE
            bandLevels[i] = previous + (target - previous) * speed
            out[i] = bandLevels[i]
        }
        return out
    }

    /** Loudest bin in the range: narrow low bands may hold a single bin. */
    private fun bandPeak(magnitudes: FloatArray, binHz: Float, fromHz: Float, toHz: Float): Float {
        val from = (fromHz / binHz).toInt().coerceIn(1, magnitudes.size - 1)
        val to = (toHz / binHz).toInt().coerceIn(from, magnitudes.size - 1)
        var peak = 0f
        for (i in from..to) peak = max(peak, magnitudes[i])
        return peak
    }

    private fun normalizeWaveform(waveform: FloatArray): FloatArray {
        if (waveform.isEmpty()) return FloatArray(0)
        val points = minOf(waveformPoints, waveform.size)
        val out = FloatArray(points)
        var framePeak = 0f
        for (sample in waveform) framePeak = max(framePeak, abs(sample))
        waveformPeak = max(framePeak, waveformPeak * PEAK_DECAY).coerceAtLeast(MIN_PEAK)
        val stride = waveform.size.toFloat() / points
        for (i in 0 until points) {
            val sample = waveform[(i * stride).toInt().coerceAtMost(waveform.size - 1)]
            out[i] = (sample / waveformPeak).coerceIn(-1f, 1f)
        }
        return out
    }

    private fun rms(waveform: FloatArray): Float {
        if (waveform.isEmpty()) return 0f
        var sum = 0f
        for (sample in waveform) sum += sample * sample
        return sqrt(sum / waveform.size)
    }

    private fun bandEnergy(magnitudes: FloatArray, binHz: Float, fromHz: Float, toHz: Float): Float {
        if (magnitudes.isEmpty() || binHz <= 0f) return 0f
        val from = (fromHz / binHz).toInt().coerceIn(1, magnitudes.size - 1)
        val to = (toHz / binHz).toInt().coerceIn(from, magnitudes.size - 1)
        var sum = 0f
        for (i in from..to) sum += magnitudes[i]
        return sum / (to - from + 1)
    }

    private companion object {
        const val SILENCE_RMS = 0.01f
        const val MIN_HISTORY = 8
        const val MIN_BEAT_SHARE_OF_MAX = 0.3f
        const val BAND_DECAY = 0.995f
        const val PEAK_DECAY = 0.97f
        const val MIN_PEAK = 0.05f
        const val MIN_BAND_MAX = 1e-3f
        const val BAND_FLOOR_SHARE = 0.2f
        const val BAND_ATTACK = 0.7f
        const val BAND_RELEASE = 0.25f
    }
}
