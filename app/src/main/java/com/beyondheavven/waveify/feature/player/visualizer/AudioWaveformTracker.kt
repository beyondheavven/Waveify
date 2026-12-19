package com.beyondheavven.waveify.feature.player.visualizer

import android.media.audiofx.Visualizer
import android.util.Log

/**
 * Thin wrapper over [Visualizer]: captures waveform and FFT of an audio session at the
 * highest rate the device allows. Session 0 means the global output mix, which is the only
 * way to see audio played by another app (Spotify); not every device supports it.
 */
class AudioWaveformTracker {

    private var visualizer: Visualizer? = null
    private var latestWaveform: ByteArray? = null

    var attachedSessionId: Int? = null
        private set

    /** Called with the latest waveform, FFT and sampling rate in milliHertz. */
    var onFrame: ((waveform: ByteArray, fft: ByteArray, samplingRateMilliHz: Int) -> Unit)? = null

    fun attachTo(audioSessionId: Int): Boolean {
        if (audioSessionId < 0) return false
        if (visualizer != null && attachedSessionId == audioSessionId) return true
        release()

        return try {
            visualizer = Visualizer(audioSessionId).apply {
                enabled = false
                val range = Visualizer.getCaptureSizeRange()
                captureSize = CAPTURE_SIZE.coerceIn(range[0], range[1])
                scalingMode = Visualizer.SCALING_MODE_NORMALIZED
                setDataCaptureListener(
                    object : Visualizer.OnDataCaptureListener {
                        override fun onWaveFormDataCapture(
                            visualizer: Visualizer?,
                            data: ByteArray?,
                            rate: Int
                        ) {
                            if (data != null) latestWaveform = data.copyOf()
                        }

                        override fun onFftDataCapture(
                            visualizer: Visualizer?,
                            fft: ByteArray?,
                            samplingRate: Int
                        ) {
                            val waveform = latestWaveform ?: return
                            if (fft != null) onFrame?.invoke(waveform, fft.copyOf(), samplingRate)
                        }
                    },
                    Visualizer.getMaxCaptureRate(),
                    true,
                    true
                )
                enabled = true
            }
            attachedSessionId = audioSessionId
            true
        } catch (e: Exception) {
            Log.e(TAG, "Unable to start Visualizer for session $audioSessionId: ${e.message}")
            release()
            false
        }
    }

    fun release() {
        try {
            visualizer?.enabled = false
            visualizer?.release()
        } catch (e: Exception) {
            Log.e(TAG, "An error occurred ${e.message}")
        } finally {
            visualizer = null
            latestWaveform = null
            attachedSessionId = null
        }
    }

    private companion object {
        const val TAG = "AudioTracker"
        const val CAPTURE_SIZE = 1024
    }
}
