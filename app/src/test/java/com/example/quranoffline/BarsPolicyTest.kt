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

}
