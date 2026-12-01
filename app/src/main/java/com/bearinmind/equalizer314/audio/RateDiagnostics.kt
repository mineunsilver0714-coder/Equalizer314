package com.bearinmind.equalizer314.audio

/**
 * Live engine and rate-switch figures for the Experimental screen. The M308 keeps no app logs, so this is the only
 * way to see on the device how the effect is laid out and how fast a rate change is followed.
 */
object RateDiagnostics {
    // Engine (DynamicsProcessingManager)
    @Volatile var bands = 0
    /** "rate slots", "interleave", "single stage", or "" while no effect runs. */
    @Volatile var layout = ""
    @Volatile var engineHz = 0f
    /** Playback rate the heard slot is placed for; 0 outside the slot layout. */
    @Volatile var heardSlotHz = 0f

    // Rate switches (EqService)
    @Volatile var lastFromHz = 0f
    @Volatile var lastToHz = 0f
    /** Music start to the placement switch, ms; -1 = applied by the slower backup check. */
    @Volatile var lastDetectMs = -1L
    @Volatile var lastWasSlotFlip = false
    @Volatile var switches = 0
    /** Music starts (a player newly playing, resumes included) watched; other playback changes are not counted. */
    @Volatile var startsWatched = 0
    /**
     * Longest time a playing track still read the parked rate before Hi-Fi mode switched the mixer, ms (-1 = none
     * seen). The wait before trusting a parked-rate reading must exceed this; it is what tunes that wait.
     */
    @Volatile var longestParkedBeforeSwitchMs = -1L
    /** Parked-rate guesses that a later switch overturned. */
    @Volatile var guessesUndone = 0

    private fun khz(hz: Float) = if (hz <= 0f) "?" else if (hz % 1000f == 0f) "${(hz / 1000f).toInt()}" else "%.1f".format(hz / 1000f)

    fun bandText(): String = if (bands > 0) bands.toString() else "—"

    fun summary(): String {
        if (bands <= 0) return "EQ engine not running."
        val sb = StringBuilder()
        sb.append(layout)
        if (heardSlotHz > 0f) sb.append(" (heard: ${khz(heardSlotHz)} kHz)")
        sb.append(" · engine ${khz(engineHz)} kHz")
        if (switches > 0) {
            sb.append("\nLast switch: ${khz(lastFromHz)} → ${khz(lastToHz)} kHz, ")
            sb.append(if (lastWasSlotFlip) "slot flip" else "rewrite")
            sb.append(if (lastDetectMs >= 0) ", ${lastDetectMs} ms after start" else ", by the backup check")
        }
        sb.append("\nStarts watched $startsWatched · switches $switches · guesses undone $guessesUndone")
        if (longestParkedBeforeSwitchMs >= 0) sb.append("\nLongest playing-before-switch: ${longestParkedBeforeSwitchMs} ms")
        return sb.toString()
    }
}
