package com.bearinmind.equalizer314.dsp

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * AOSP 9 DynamicsProcessing keeps the bin map of the rate it was created at. These tests render the
 * converter's stairs the way that engine does (bins mapped with the creation rate) while the audio
 * actually plays at another rate, and check where a narrow notch is heard.
 *
 * Device measurement this mirrors (Oilsky M308, Hi-Fi mode): a 4 kHz notch built while the mixer ran
 * at 48 kHz cut 3675 Hz once 44.1 kHz played, and cut 4 kHz again after the effect was recreated.
 */
class RateCompensationTest {

    private val engineFs = 48000f
    private val playbackFs = 44100f

    private fun notchEq() = ParametricEqualizer(48000).apply {
        clearBands()
        addBand(4000f, -20f, BiquadFilter.FilterType.BELL, 10.0)
    }

    /** dB the engine applies at bin [k] — band i covers prevStop+1..stop, stop = round(cutoff·n/engineFs). */
    private fun engineGainAtBin(cutoffs: FloatArray, gains: FloatArray, n: Int, k: Int): Float {
        var prev = -1
        for (i in cutoffs.indices) {
            val stop = (0.5f + cutoffs[i] * n / engineFs).toInt().coerceAtMost(n / 2)
            if (k in (prev + 1)..stop) return gains[i]
            if (prev + 1 <= stop) prev = stop
        }
        return gains.last()
    }

    /** dB heard at [hz] while audio plays at [playbackFs]: the bin nearest [hz] at the real rate. */
    private fun heardDb(bands: ParametricToDpConverter.ConvertedBands, hz: Float): Float {
        val n = 2048 // frameDurationMs 40 ms at 48 kHz → 1920 samples → next power of two
        val k = (hz * n / playbackFs + 0.5f).toInt()
        return engineGainAtBin(bands.cutoffs, bands.gains, n, k)
    }

    @Test
    fun uncompensatedNotchSlidesDownLikeOnTheDevice() {
        ParametricToDpConverter.frameDurationMs = 40f
        val bands = ParametricToDpConverter.convertFeatureAware(
            notchEq(), overlay = null, freeze = false, engineFs = engineFs, freqScale = 1f,
        )
        val at4000 = heardDb(bands, 4000f)
        val at3675 = heardDb(bands, 3675f)
        assertTrue("notch should be heard at ~3675 Hz, got $at3675 dB", at3675 < -15f)
        assertTrue("4 kHz should be mostly untouched, got $at4000 dB", at4000 > -10f)
    }

    @Test
    fun compensatedNotchIsHeardAtFourKilohertz() {
        ParametricToDpConverter.frameDurationMs = 40f
        val bands = ParametricToDpConverter.convertFeatureAware(
            notchEq(), overlay = null, freeze = false, engineFs = engineFs, freqScale = playbackFs / engineFs,
        )
        val at4000 = heardDb(bands, 4000f)
        val at3675 = heardDb(bands, 3675f)
        assertTrue("notch should be heard at 4 kHz, got $at4000 dB", at4000 < -15f)
        assertTrue("3675 Hz should be mostly untouched, got $at3675 dB", at3675 > -10f)
    }

    @Test
    fun scaleOneMatchesTheOldConversion() {
        ParametricToDpConverter.frameDurationMs = 40f
        val eq = notchEq()
        val before = ParametricToDpConverter.convertFeatureAware(eq, overlay = null, freeze = false)
        val after = ParametricToDpConverter.convertFeatureAware(
            eq, overlay = null, freeze = false, engineFs = ParametricToDpConverter.deviceSampleRateHz, freqScale = 1f,
        )
        assertEquals(before.cutoffs.size, after.cutoffs.size)
        for (i in before.cutoffs.indices) {
            assertEquals(before.cutoffs[i], after.cutoffs[i], 0f)
            assertEquals(before.gains[i], after.gains[i], 0f)
        }
    }
}
