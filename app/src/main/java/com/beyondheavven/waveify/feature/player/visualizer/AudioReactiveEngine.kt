package com.beyondheavven.waveify.feature.player.visualizer

import android.content.Context
import android.os.SystemClock
import com.beyondheavven.waveify.core.audio.AudioLevels
import com.beyondheavven.waveify.core.audio.BeatAnalyzer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.sqrt

/**
 * Feeds audio from [AudioWaveformTracker] into [BeatAnalyzer] and exposes the result as
 * [levels] for the oscilloscope and visualizer.
 */
object AudioReactiveEngine {

    private const val OUTPUT_MIX_SESSION = 0

    private val tracker = AudioWaveformTracker()
    private val analyzer = BeatAnalyzer()

    private val _levels = MutableStateFlow(AudioLevels.Silent)
    val levels: StateFlow<AudioLevels> = _levels.asStateFlow()

    init {
        tracker.onFrame = { waveform, fft, samplingRateMilliHz ->
            _levels.value = analyze(waveform, fft, samplingRateMilliHz)
        }
    }

    /** Our own player (ExoPlayer for SoundCloud). */
    fun attachToSession(context: Context, audioSessionId: Int) {
        if (audioSessionId <= 0) return
        attach(context, audioSessionId)
    }

    /** Another app is playing (Spotify App Remote): listen to the global output mix. */
    fun attachToOutputMix(context: Context) {
        attach(context, OUTPUT_MIX_SESSION)
    }

    fun release() {
        tracker.release()
        analyzer.reset()
        _levels.value = AudioLevels.Silent
    }

    private fun attach(context: Context, sessionId: Int) {
        if (tracker.attachedSessionId == sessionId) return
        AudioPermissionManager.request(context) { granted ->
            if (!granted) return@request
            analyzer.reset()
            if (!tracker.attachTo(sessionId)) {
                _levels.value = AudioLevels.Silent
            }
        }
    }

    private fun analyze(waveform: ByteArray, fft: ByteArray, samplingRateMilliHz: Int): AudioLevels {
        val samples = FloatArray(waveform.size) { i ->
            ((waveform[i].toInt() and 0xFF) - 128) / 128f
        }

        // Visualizer FFT layout: [Re0, ReN/2, Re1, Im1, Re2, Im2, ...], signed bytes.
        val n = fft.size
        val magnitudes = FloatArray(n / 2 + 1)
        if (n >= 2) {
            magnitudes[0] = kotlin.math.abs(fft[0].toFloat())
            magnitudes[n / 2] = kotlin.math.abs(fft[1].toFloat())
            for (k in 1 until n / 2) {
                val re = fft[2 * k].toFloat()
                val im = fft[2 * k + 1].toFloat()
                magnitudes[k] = sqrt(re * re + im * im)
            }
        }
        val binHz = if (n > 0) (samplingRateMilliHz / 1000f) / n else 0f

        return analyzer.process(samples, magnitudes, binHz, SystemClock.elapsedRealtime())
    }
}
