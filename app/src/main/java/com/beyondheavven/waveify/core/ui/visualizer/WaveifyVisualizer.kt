package com.beyondheavven.waveify.core.ui.visualizer

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.beyondheavven.waveify.core.audio.AudioLevels
import com.beyondheavven.waveify.core.color.CoverTint

/** Visualizer of the full player: mirrored spectrum bars on a frosted panel. */
@Composable
fun WaveifyVisualizer(
    isPlaying: Boolean,
    levels: () -> AudioLevels,
    tint: CoverTint,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(20.dp)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(76.dp)
            .clip(shape)
            .background(Color.White.copy(alpha = 0.06f))
            .border(1.dp, Color.White.copy(alpha = 0.10f), shape)
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        SpectrumBars(
            levels = levels,
            isPlaying = isPlaying,
            tint = tint,
            barCount = 32,
            barSpacing = 3.dp,
            modifier = Modifier.fillMaxSize()
        )
    }
}
