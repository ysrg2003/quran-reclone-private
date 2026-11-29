package com.example.quranoffline

import com.example.quranoffline.data.hiddenAfterStop
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StopRevealTest {
    @Test fun readingTabStopNeverLeavesTextHidden() { assertFalse(hiddenAfterStop(hidden = true, revealText = true)) }
    @Test fun otherTabsKeepTheirHideSetting() { assertTrue(hiddenAfterStop(hidden = true, revealText = false)); assertFalse(hiddenAfterStop(false, false)) }
}
