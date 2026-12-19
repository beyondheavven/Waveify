package com.beyondheavven.waveify.core.audio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.sin

class BeatAnalyzerTest {

    private val binHz = 44100f / 1024f
    private val frameMs = 50L

    private fun waveform(amplitude: Float) = FloatArray(1024) { i ->
        amplitude * sin(2.0 * PI * i / 64.0).toFloat()
    }

    private fun spectrum(bass: Float) = FloatArray(513) { k ->
        if (k in 1..3) bass else 1f
    }

    @Test
    fun detectsBassKicksAtTheirTempo() {
        val analyzer = BeatAnalyzer()
        var lastCount = 0
        val beatFrames = mutableListOf<Int>()
        // 120 BPM = a kick every 500 ms = every 10 frames at 20 fps, for 8 seconds.
        for (frame in 0 until 160) {
            val kick = frame % 10 == 0
            val levels = analyzer.process(
                waveform = waveform(0.5f),
                magnitudes = spectrum(if (kick) 40f else 8f),
                binHz = binHz,
                timestampMs = frame * frameMs,
            )
            if (levels.beatCount != lastCount) {
                beatFrames += frame
                lastCount = levels.beatCount
            }
        }
        assertTrue("expected beats, got $beatFrames", beatFrames.size >= 14)
        assertTrue("beats must land on kicks: $beatFrames", beatFrames.all { it % 10 == 0 })
    }

    @Test
    fun steadyBassIsNotABeat() {
        val analyzer = BeatAnalyzer()
        var levels = AudioLevels.Silent
        for (frame in 0 until 100) {
            levels = analyzer.process(waveform(0.5f), spectrum(20f), binHz, frame * frameMs)
        }
        assertEquals(0, levels.beatCount)
        assertTrue(levels.hasSignal)
    }

    @Test
    fun silenceReportsNoSignalAndNoBeats() {
        val analyzer = BeatAnalyzer()
        var levels = AudioLevels.Silent
        for (frame in 0 until 60) {
            val kick = frame % 10 == 0
            levels = analyzer.process(FloatArray(1024), spectrum(if (kick) 40f else 8f), binHz, frame * frameMs)
        }
        assertFalse(levels.hasSignal)
        assertEquals(0, levels.beatCount)
    }

    @Test
    fun quietWaveformIsNormalizedForDrawing() {
        val analyzer = BeatAnalyzer(waveformPoints = 96)
        var levels = AudioLevels.Silent
        for (frame in 0 until 20) {
            levels = analyzer.process(waveform(0.08f), spectrum(8f), binHz, frame * frameMs)
        }
        assertEquals(96, levels.waveform.size)
        assertTrue(levels.waveform.maxOrNull()!! > 0.8f)
    }

    @Test
    fun bassKickLightsUpLowBandsMoreThanHighOnes() {
        val analyzer = BeatAnalyzer(bandCount = 32)
        var levels = AudioLevels.Silent
        for (frame in 0 until 30) {
            val kick = frame == 29
            levels = analyzer.process(waveform(0.5f), spectrum(if (kick) 60f else 8f), binHz, frame * frameMs)
        }
        assertEquals(32, levels.bands.size)
        val low = levels.bands.take(8).maxOrNull()!!
        val high = levels.bands.takeLast(8).maxOrNull()!!
        assertTrue("low=$low high=$high", low > 0.5f && low > high)
    }

    @Test
    fun bandsFallToZeroWithoutSignal() {
        val analyzer = BeatAnalyzer()
        var levels = AudioLevels.Silent
        for (frame in 0 until 80) {
            val amp = if (frame < 20) 0.5f else 0f
            levels = analyzer.process(waveform(amp), spectrum(20f), binHz, frame * frameMs)
        }
        assertTrue(levels.bands.all { it < 0.01f })
    }
}
