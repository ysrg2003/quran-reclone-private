package com.example.quranoffline

import com.example.quranoffline.data.hiddenAfterStop
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StopRevealTest {
    @Test fun readingTabStopNeverLeavesTextHidden() { assertFalse(hiddenAfterStop(hidden = true, revealText = true)) }
    @Test fun otherTabsKeepTheirHideSetting() { assertTrue(hiddenAfterStop(hidden = true, revealText = false)); assertFalse(hiddenAfterStop(false, false)) }

    /** Stopping a tasmee session must return the page to how it was before the microphone was tapped. */
    @Test fun stoppingASessionRestoresThePageItStartedFrom() {
        assertFalse(hiddenAfterStop(hidden = true, revealText = false, wasListening = true, hiddenBeforeListening = false))
        assertTrue(hiddenAfterStop(hidden = true, revealText = false, wasListening = true, hiddenBeforeListening = true))
    }

    /** A stop with no session running changes nothing: the reader's own hide is not ours to undo. */
    @Test fun aStopWithoutASessionLeavesTheHideSettingAlone() {
        assertTrue(hiddenAfterStop(hidden = true, revealText = false, wasListening = false, hiddenBeforeListening = false))
        assertFalse(hiddenAfterStop(hidden = false, revealText = false, wasListening = false, hiddenBeforeListening = true))
    }
}
