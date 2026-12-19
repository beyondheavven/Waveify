package com.beyondheavven.waveify.core.audio

/**
 * Snapshot of what the music sounds like right now. Pure Kotlin, so it can move to a
 * shared KMP module unchanged.
 *
 * @property waveform downsampled waveform, normalized to roughly -1..1 by automatic gain.
 * @property bass low band level 0..1 (about 30-150 Hz), auto-gained.
 * @property mid mid band level 0..1 (about 150-2000 Hz), auto-gained.
 * @property treble high band level 0..1 (about 2-8 kHz), auto-gained.
 * @property bands spectrum split into log-spaced bands from bass (index 0) to treble,
 * each 0..1, auto-gained and smoothed for drawing bars.
 * @property beatCount grows by one on every detected beat; UI reacts to changes of it.
 * @property beatStrength strength of the last detected beat, 0..1.
 * @property hasSignal false when no real audio is coming in (silence, no permission,
 * capture not supported), so the UI can fall back to a synthetic animation.
 */
class AudioLevels(
    val waveform: FloatArray,
    val bass: Float,
    val mid: Float,
    val treble: Float,
    val bands: FloatArray,
    val beatCount: Int,
    val beatStrength: Float,
    val hasSignal: Boolean,
) {
    companion object {
        val Silent = AudioLevels(
            waveform = FloatArray(0),
            bass = 0f,
            mid = 0f,
            treble = 0f,
            bands = FloatArray(0),
            beatCount = 0,
            beatStrength = 0f,
            hasSignal = false,
        )
    }
}
