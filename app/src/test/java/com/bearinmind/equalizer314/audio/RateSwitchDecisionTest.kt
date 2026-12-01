package com.bearinmind.equalizer314.audio

import com.bearinmind.equalizer314.audio.RateSwitchDecision.Step
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Hi-Fi mode parks the idle mixer at 48 kHz and switches it to the track's rate before the track plays.
 * Timings below are the ones seen in the Oilsky M308 bugreports.
 */
class RateSwitchDecisionTest {
    private val parked = 48000f

    @Test
    fun nothingPlayingIsNeverActedOn() {
        assertEquals(Step.WAIT, RateSwitchDecision.decide(false, 44100f, parked, 500))
        assertEquals(Step.WAIT, RateSwitchDecision.decide(true, 0f, parked, 500))
    }

    @Test
    fun aRateOtherThanTheParkedOneIsFinalAtOnce() {
        // 44.1 kHz track after the mixer parked at 48 kHz: the switch already happened.
        assertEquals(Step.FINAL, RateSwitchDecision.decide(true, 44100f, parked, 0))
        assertEquals(Step.FINAL, RateSwitchDecision.decide(true, 96000f, parked, 3))
    }

    @Test
    fun theParkedRateWaitsForAPossibleSwitch() {
        // Reading 48 kHz 10 ms after the start may be the parked mixer before a switch to 44.1 kHz (seen up to 28 ms).
        assertEquals(Step.WAIT, RateSwitchDecision.decide(true, 48000f, parked, 10))
        assertEquals(Step.WAIT, RateSwitchDecision.decide(true, 48000f, parked, RateSwitchDecision.SETTLE_MS - 1))
        assertEquals(Step.TENTATIVE, RateSwitchDecision.decide(true, 48000f, parked, RateSwitchDecision.SETTLE_MS))
    }

    @Test
    fun aLateSwitchStillWinsAfterATentativeDecision() {
        assertEquals(Step.TENTATIVE, RateSwitchDecision.decide(true, 48000f, parked, 80))
        assertEquals(Step.FINAL, RateSwitchDecision.decide(true, 44100f, parked, 120))
    }

    @Test
    fun theSettleWindowCoversTheSlowestSwitchSeen() {
        // 28 ms from player start to switch on the M308; a later switch is still caught within the window.
        assert(RateSwitchDecision.SETTLE_MS > 28)
        assert(RateSwitchDecision.WINDOW_MS >= 4 * RateSwitchDecision.SETTLE_MS)
    }

    @Test
    fun theSecondSlotIsPreparedForTheOtherCommonRate() {
        assertEquals(48000f, DynamicsProcessingManager.otherSlotRate(44100f))
        assertEquals(44100f, DynamicsProcessingManager.otherSlotRate(48000f))
        assertEquals(44100f, DynamicsProcessingManager.otherSlotRate(96000f))
    }
}
