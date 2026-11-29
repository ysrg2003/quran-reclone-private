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
}
