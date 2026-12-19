package com.beyondheavven.waveify.core.color

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CoverColorExtractorTest {

    private fun hue(argb: Int): Float {
        val out = FloatArray(3)
        CoverColorExtractor.toHsl(argb, out)
        return out[0]
    }

    @Test
    fun blueAndYellowCoverGivesBlueThenYellow() {
        val blue = 0xFF1E40FF.toInt()
        val yellow = 0xFFFFD21E.toInt()
        val pixels = IntArray(1000) { if (it < 700) blue else yellow }
        val tint = CoverColorExtractor.extract(pixels)
        assertTrue("primary hue ${hue(tint.primary)}", hue(tint.primary) in 215f..245f)
        assertTrue("secondary hue ${hue(tint.secondary)}", hue(tint.secondary) in 40f..60f)
    }

    @Test
    fun greyCoverFallsBackToDefault() {
        val pixels = IntArray(500) { 0xFF808080.toInt() }
        assertEquals(CoverTint.Default, CoverColorExtractor.extract(pixels))
    }

    @Test
    fun darkColoursAreBrightenedForGlass() {
        val pixels = IntArray(500) { 0xFF301010.toInt() }
        val out = FloatArray(3)
        CoverColorExtractor.toHsl(CoverColorExtractor.extract(pixels).primary, out)
        assertTrue("lightness ${out[2]}", out[2] >= 0.54f)
    }
}
