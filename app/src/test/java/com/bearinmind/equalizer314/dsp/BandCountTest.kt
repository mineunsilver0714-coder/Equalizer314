package com.bearinmind.equalizer314.dsp

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** 256 bands per stage (pre-AIDL engines) so one rate slot has the interleave's stair count. */
class BandCountTest {
    @After fun reset() = ParametricToDpConverter.setNumBands(128)

    @Test
    fun tiers() {
        val expect = mapOf(16 to 32, 32 to 32, 100 to 127, 127 to 127, 128 to 128, 200 to 128, 255 to 128, 256 to 256, 1024 to 256)
        for ((asked, got) in expect) {
            ParametricToDpConverter.setNumBands(asked)
            assertEquals("asked $asked", got, ParametricToDpConverter.numBands)
        }
    }

    @Test
    fun twoHundredFiftySixStairsAreStrictlyIncreasingAndInsideTheEngine() {
        ParametricToDpConverter.frameDurationMs = 80f
        ParametricToDpConverter.setNumBands(256)
        val eq = ParametricEqualizer(48000).apply {
            clearBands()
            addBand(27f, -3.8f, BiquadFilter.FilterType.BELL, 0.5)
            addBand(4000f, -20f, BiquadFilter.FilterType.BELL, 10.0)
            addBand(9600f, 6.3f, BiquadFilter.FilterType.BELL, 2.0)
        }
        for (scale in floatArrayOf(1f, 44100f / 48000f)) {
            val c = ParametricToDpConverter.convertFeatureAware(eq, null, false, 48000f, scale).cutoffs
            assertEquals(256, c.size)
            for (i in 1 until c.size) assertTrue("cutoff $i not increasing at scale $scale", c[i] > c[i - 1])
            assertTrue(c.last() <= 24000f)
        }
    }
}
