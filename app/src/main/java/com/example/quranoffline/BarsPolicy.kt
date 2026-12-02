package com.example.quranoffline

/** v25.25: pure rules for the reader's top/bottom bars, so they can be unit-tested without a phone. */
object BarsPolicy {
    /** A tap anywhere toggles the bars while an action runs; with no action it only toggles when nothing is selected (old behaviour). */
    fun afterTap(visible: Boolean, actionBusy: Boolean, selectionEmpty: Boolean): Boolean =
        if (actionBusy || selectionEmpty) !visible else visible

    /** An action starting hides the bars (any entry point: circle, bottom mic, sheets). */
    fun onActionStarted(visible: Boolean): Boolean = false

    /** Bars come back only after the action has stayed finished for this long (ignores brief busy flicker between queue items). */
    const val RESTORE_DELAY_MS = 700L

    /** How long an action may take to actually start before the selection it left behind is released anyway. */
    const val ACTION_START_GRACE_MS = 4_000L

    /**
     * A pending action that never became active (offline microphone, a playback that failed) used to leave the ayah
     * selection in place for good, and with a selection on screen a tap no longer toggles the bars. After the grace
     * period this answers true, and the selection and the bars are released.
     */
    fun pendingActionNeverStarted(actionActive: Boolean, pendingSeen: Boolean): Boolean = !actionActive && !pendingSeen
}
