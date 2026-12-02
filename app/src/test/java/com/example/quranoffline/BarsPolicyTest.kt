package com.example.quranoffline

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BarsPolicyTest {
    @Test fun tapAnywhereDuringActionTogglesByCurrentState() {
        var v = true
        v = BarsPolicy.afterTap(v, actionBusy = true, selectionEmpty = false); assertFalse(v)
        v = BarsPolicy.afterTap(v, actionBusy = true, selectionEmpty = false); assertTrue(v)
        v = BarsPolicy.afterTap(v, actionBusy = true, selectionEmpty = true); assertFalse(v)
    }
    @Test fun tapWithSelectionAndNoActionDoesNotToggle() {
        assertTrue(BarsPolicy.afterTap(true, actionBusy = false, selectionEmpty = false))
        assertFalse(BarsPolicy.afterTap(true, actionBusy = false, selectionEmpty = true))
    }
    @Test fun actionStartHidesBars() { assertFalse(BarsPolicy.onActionStarted(true)) }

    /**
     * An action that never became active (offline microphone) used to leave the ayah selection in place for good, and
     * with a selection on screen a tap no longer toggles the bars. That is the stuck state he hit.
     */
    @Test fun anActionThatNeverStartedIsDetectedSoItCanBeReleased() {
        assertTrue(BarsPolicy.pendingActionNeverStarted(actionActive = false, pendingSeen = false))
        assertFalse(BarsPolicy.pendingActionNeverStarted(actionActive = true, pendingSeen = false))
        assertFalse(BarsPolicy.pendingActionNeverStarted(actionActive = false, pendingSeen = true))
    }

    /** The stuck-state sequence: with a selection and no action, a tap cannot toggle; once released, it toggles again. */
    @Test fun tapsWorkAgainOnceTheStuckSelectionIsReleased() {
        assertFalse(BarsPolicy.afterTap(visible = false, actionBusy = false, selectionEmpty = false))
        assertTrue(BarsPolicy.afterTap(visible = false, actionBusy = false, selectionEmpty = true))
    }

}
