package com.bearinmind.equalizer314.audio

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RateDiagnosticsTest {
    @After fun reset() {
        RateDiagnostics.bands = 0; RateDiagnostics.layout = ""; RateDiagnostics.engineHz = 0f; RateDiagnostics.heardSlotHz = 0f
        RateDiagnostics.switches = 0; RateDiagnostics.startsWatched = 0; RateDiagnostics.guessesUndone = 0
        RateDiagnostics.longestParkedBeforeSwitchMs = -1; RateDiagnostics.lastDetectMs = -1
    }

    @Test
    fun notRunning() {
        assertEquals("—", RateDiagnostics.bandText())
        assertEquals("EQ engine not running.", RateDiagnostics.summary())
    }

    @Test
    fun slotLayoutWithASwitch() {
        RateDiagnostics.bands = 256; RateDiagnostics.layout = "Rate slots"; RateDiagnostics.engineHz = 48000f
        RateDiagnostics.heardSlotHz = 44100f
        RateDiagnostics.lastFromHz = 48000f; RateDiagnostics.lastToHz = 44100f; RateDiagnostics.lastDetectMs = 7
        RateDiagnostics.lastWasSlotFlip = true; RateDiagnostics.switches = 1; RateDiagnostics.startsWatched = 3
        RateDiagnostics.longestParkedBeforeSwitchMs = 21
        val s = RateDiagnostics.summary()
        assertEquals("256", RateDiagnostics.bandText())
        assertTrue(s, s.startsWith("Rate slots (heard: 44.1 kHz) · engine 48 kHz"))
        assertTrue(s, s.contains("Last switch: 48 → 44.1 kHz, slot flip, 7 ms after start"))
        assertTrue(s, s.contains("Starts watched 3 · switches 1 · guesses undone 0"))
        assertTrue(s, s.contains("Longest playing-before-switch: 21 ms"))
    }
}
