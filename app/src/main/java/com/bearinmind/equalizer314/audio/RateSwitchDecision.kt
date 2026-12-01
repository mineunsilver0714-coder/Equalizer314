package com.bearinmind.equalizer314.audio

/**
 * Reads the mixer rate right after a music player starts and decides when a reading can be acted on.
 *
 * MediaTek Hi-Fi mode parks the idle mixer at one rate (48 kHz on the Oilsky M308) and switches it to the track's
 * rate before the track's first sample is mixed. Measured on the M308 (0.0.23.5 readout + bugreport, 25 starts):
 * 44.1 kHz tracks — switch 18–34 ms after AudioService's player start, track added 1–2 ms after the switch;
 * 48 kHz tracks — no switch, track added 1–3 ms after the player start; and music never read as playing while the
 * mixer still showed the parked rate before a switch. So:
 * - a reading other than the parked rate is the track's rate: act on it at once;
 * - a reading of the parked rate while music plays is a parked-rate track: act on it at once too ([SETTLE_MS] = 0),
 *   and keep polling until [WINDOW_MS] so that a switch arriving anyway still wins (counted as a guess undone).
 */
internal object RateSwitchDecision {
    /** Gap between readings while a start is being watched. */
    const val POLL_MS = 4L
    /**
     * How long a reading of the parked rate must stand before it is taken as the track's rate. 0: on the M308 the
     * switch always came before music read as playing. Was 32 ms; simulated on the AOSP engine with the measured
     * timings, the first 4 kHz burst of a 48 kHz track after a 44.1 kHz one passed 2 of 16 track-start phases with the
     * wait and 14 of 16 without it.
     */
    const val SETTLE_MS = 0L
    /** How long after a start the mixer is watched. */
    const val WINDOW_MS = 300L
    /** Silence after which a reading is taken as the parked rate (the mixer parks ~40 ms after the last track ends). */
    const val PARK_LEARN_MS = 300L

    enum class Step {
        /** Nothing to act on yet. */
        WAIT,
        /** Act on the reading; a later reading may still replace it. */
        TENTATIVE,
        /** Act on the reading and stop watching. */
        FINAL,
    }

    /**
     * A music player is active now that was not at the previous playback callback: a track start or a resume. A
     * callback for anything else while music plays (a system sound, a player released) is not a start.
     */
    fun isNewStart(previous: Set<String>, current: Set<String>): Boolean = current.any { it !in previous }

    fun decide(musicActive: Boolean, readHz: Float, parkedHz: Float, sinceStartMs: Long): Step = when {
        !musicActive || readHz <= 0f -> Step.WAIT
        readHz != parkedHz -> Step.FINAL
        sinceStartMs >= SETTLE_MS -> Step.TENTATIVE
        else -> Step.WAIT
    }
}
