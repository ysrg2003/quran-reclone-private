package com.example.quranoffline

import com.example.quranoffline.data.SetupProgress
import com.example.quranoffline.data.SetupProgress.Layout
import org.junit.Assert.*
import org.junit.Test

class FirstOpenSetupTest {
    private fun close(el: Long, setupDone: Boolean = true, local: Boolean = true, started: Boolean = false, ended: Boolean = false, localAt: Long? = 500) =
        FirstOpenSetup.mayClose(el, setupDone, local, started, ended, localAt)

    @Test fun staysForTheAnimationEvenWhenSetupIsInstant() {
        assertFalse(close(1_000, started = true, ended = true))
        assertTrue(close(2_500, started = true, ended = true))
    }
    @Test fun streamThatNeverStartsIsNotWaitedFor() {
        assertFalse(close(2_900)); assertTrue(close(3_000))
    }
    @Test fun streamThatStartsButStallsIsCutAtEightSeconds() {
        assertFalse(close(7_900, started = true)); assertTrue(close(8_000, started = true))
    }
    @Test fun errorOrOfflineEndsTheWaitAtOnce() { assertTrue(close(2_500, ended = true)) }
    @Test fun doesNotCloseWhileSetupIsStillRunning() {
        assertFalse(close(11_000, setupDone = false, local = false, localAt = null, started = true, ended = true))
        assertFalse(close(9_000, setupDone = false, started = true, ended = true))
    }
    @Test fun slowLayoutDownloadContinuesInTheBackgroundAfter10s() {
        assertFalse(close(9_900, setupDone = false, localAt = 0)); assertTrue(close(10_000, setupDone = false, localAt = 0))
    }
    @Test fun hardCapNeedsNoProgressAtAll() {
        // Nothing started, nothing reported, no audio: still closes at the deadline.
        assertFalse(close(11_900, setupDone = false, local = false, localAt = null)); assertTrue(close(12_000, setupDone = false, local = false, localAt = null))
        assertEquals(FirstOpenSetup.HARD_MAX_MS, FirstOpenSetup.WATCHDOG_MS)
        assertTrue(FirstOpenSetup.WATCHDOG_MS <= 12_000L)
    }

    @Test fun barOnlyMovesWithRealWork() {
        assertEquals(0f, SetupProgress.fraction(0, 0, Layout.UNKNOWN), 0f)
        assertEquals(0.6f, SetupProgress.fraction(5, 0, Layout.UNKNOWN), 0.001f)
        assertEquals(1f, SetupProgress.fraction(5, 0, Layout.NOT_NEEDED), 0.001f)
        assertEquals(0.6f + 0.19f, SetupProgress.fraction(5, 302, Layout.DOWNLOADING), 0.01f)
        assertEquals(1f, SetupProgress.fraction(5, 604, Layout.APPLIED), 0.001f)
        assertTrue(SetupProgress.fraction(5, 604, Layout.DOWNLOADING) < 1f) // not full until the layout is applied
    }
    @Test fun finishedMeansLocalDoneAndLayoutResolved() {
        assertFalse(SetupProgress.finished(4, Layout.NOT_NEEDED))
        assertFalse(SetupProgress.finished(5, Layout.UNKNOWN))
        assertFalse(SetupProgress.finished(5, Layout.DOWNLOADING))
        assertTrue(SetupProgress.finished(5, Layout.APPLIED))
        assertTrue(SetupProgress.finished(5, Layout.FAILED))
    }
}
