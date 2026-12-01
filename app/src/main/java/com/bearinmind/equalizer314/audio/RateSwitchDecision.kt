package com.bearinmind.equalizer314.audio

/**
 * Reads the mixer rate right after a music player starts and decides when a reading can be acted on.
 *
 * MediaTek Hi-Fi mode parks the idle mixer at one rate (48 kHz on the Oilsky M308) and switches it to the track's
 * rate before the track's first sample is mixed (seen 9–28 ms after AudioService logs the player start). So:
 * - a reading other than the parked rate is the track's rate: act on it at once;
 * - a reading of the parked rate may come before the switch: act on it only after [SETTLE_MS], and keep polling
 *   until [WINDOW_MS] so a late switch is still caught.
 */
internal object RateSwitchDecision {
    /** Gap between readings while a start is being watched. */
    const val POLL_MS = 4L
    /**
     * How long a reading of the parked rate must stand before it is taken as the track's rate: longer than the slowest
     * switch seen (28 ms). A wrong guess costs nothing audible — the switch is seen on the next reading, and the engine
     * applies a slot switch to audio that entered up to one hop (~43 ms) before it.
     */
    const val SETTLE_MS = 32L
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

    fun decide(musicActive: Boolean, readHz: Float, parkedHz: Float, sinceStartMs: Long): Step = when {
        !musicActive || readHz <= 0f -> Step.WAIT
        readHz != parkedHz -> Step.FINAL
        sinceStartMs >= SETTLE_MS -> Step.TENTATIVE
        else -> Step.WAIT
    }
}
