package com.bearinmind.equalizer314.audio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The engine fixes its bin map at the mixer rate of the moment it is built; MediaTek Hi-Fi mode can switch that
 * rate at any time (on an Oilsky M308 a 44.1 kHz track that dropped out sent the mixer to 48 kHz and back within
 * 61 ms). These tests drive [DynamicsProcessingManager.buildAtStableRate] with a simulated mixer.
 */
class EngineRateTest {

    /** Mixer whose rate is [base] except inside [flips] (ms since creation → rate). */
    private class FakeMixer(private val base: Float, private val flips: List<Triple<Long, Long, Float>> = emptyList()) {
        private val t0 = System.nanoTime()
        fun nowMs() = (System.nanoTime() - t0) / 1_000_000
        fun rate(): Float {
            val t = nowMs()
            return flips.firstOrNull { t in it.first until it.second }?.third ?: base
        }
    }

    private fun sleepBuild(ms: Long): () -> String = { Thread.sleep(ms); "engine" }

    @Test
    fun steadyMixerBuildsOnce() {
        val mixer = FakeMixer(44100f)
        val r = DynamicsProcessingManager.buildAtStableRate({ mixer.rate() }, sleepBuild(30), {})
        assertTrue(r.stable)
        assertEquals(1, r.attempts)
        assertEquals(44100f, r.rateHz)
    }

    @Test
    fun switchDuringBuildIsCaughtAndRebuilt() {
        // 44.1 kHz until 15 ms into the first build, 48 kHz after that.
        val mixer = FakeMixer(48000f, listOf(Triple(0L, 15L, 44100f)))
        var discarded = 0
        val r = DynamicsProcessingManager.buildAtStableRate({ mixer.rate() }, sleepBuild(40), { discarded++ })
        assertTrue(r.stable)
        assertEquals(2, r.attempts)
        assertEquals(1, discarded)
        assertEquals(48000f, r.rateHz)
    }

    @Test
    fun switchAndBackDuringBuildIsCaught() {
        // 48 kHz for 20 ms in the middle of a 60 ms build — the reads before and after both see 44.1 kHz.
        val mixer = FakeMixer(44100f, listOf(Triple(20L, 40L, 48000f)))
        var discarded = 0
        val r = DynamicsProcessingManager.buildAtStableRate({ mixer.rate() }, sleepBuild(60), { discarded++ })
        assertTrue(r.stable)
        assertEquals("the build that straddled the blip must be thrown away", 1, discarded)
        assertEquals(44100f, r.rateHz)
    }

    @Test
    fun mixerThatNeverSettlesIsFlagged() {
        // Flips every 10 ms for the whole test.
        val flips = (0L until 2000L step 20L).map { Triple(it, it + 10L, 48000f) }
        val mixer = FakeMixer(44100f, flips)
        var discarded = 0
        val r = DynamicsProcessingManager.buildAtStableRate({ mixer.rate() }, sleepBuild(30), { discarded++ })
        assertFalse(r.stable)
        assertEquals(3, r.attempts)
        assertEquals(2, discarded)
    }

    @Test
    fun unreadableRateMeansNoCompensation() {
        val r = DynamicsProcessingManager.buildAtStableRate({ null }, sleepBuild(5), {})
        assertTrue(r.stable)
        assertEquals(0f, r.rateHz)
    }

    @Test
    fun mbcTopBandCoversTwentyKilohertzHeard() {
        val scale = 44100f / 48000f            // engine built at 48 kHz, music at 44.1 kHz
        val max = 48000f * 0.49f
        val crossovers = floatArrayOf(200f, 2000f, 19000f)
        // Engine-space cutoff × scale = the frequency actually heard.
        for (i in 0..3) {
            val heard = DynamicsProcessingManager.mbcCutoffHz(i, crossovers, scale, max) * scale
            val want = if (i < crossovers.size) crossovers[i] else 20000f
            assertEquals("band $i", want, heard, 0.5f)
        }
    }

    @Test
    fun mbcCutoffNeverPassesTheEngineNyquist() {
        val scale = 44100f / 48000f
        val max = 44100f * 0.49f              // an engine built at 44.1 kHz: Nyquist 22050 Hz
        val c = DynamicsProcessingManager.mbcCutoffHz(0, floatArrayOf(), scale, max)
        assertTrue(c <= 22050f)
        assertEquals(max, c, 0f)
    }

    @Test
    fun mbcWithoutCompensationIsUnchanged() {
        val crossovers = floatArrayOf(200f, 2000f, 7000f)
        for (i in 0..3) {
            val want = if (i < crossovers.size) crossovers[i] else 20000f
            assertEquals(want, DynamicsProcessingManager.mbcCutoffHz(i, crossovers, 1f, 20000f), 0f)
        }
    }
}
