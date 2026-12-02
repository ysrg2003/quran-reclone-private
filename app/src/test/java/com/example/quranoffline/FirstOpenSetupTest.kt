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
    @Test fun aBarThatHasNotBeenSeenFullKeepsTheScreenUp() {
        // 100% is the local load: the screen waits BAR_SETTLE_MS after it so the bar is actually seen full, then goes.
        assertFalse(close(3_000, localAt = 2_900)); assertTrue(close(3_500, localAt = 2_900))
    }
    @Test fun theBarWeighsTheThreePhasesFiftyTwentyFiveTwentyFive() {
        assertEquals(0f, SetupProgress.fraction(0, 0, Layout.UNKNOWN, 0f), 0f)
        assertEquals(0.5f, SetupProgress.fraction(5, 0, Layout.UNKNOWN, 0f), 0.001f)
        assertEquals(0.75f, SetupProgress.fraction(5, 0, Layout.APPLIED, 0f), 0.001f)
        assertEquals(1f, SetupProgress.fraction(5, 0, Layout.APPLIED, 1f), 0.001f)
        assertEquals(0.5f + 0.25f * 0.5f, SetupProgress.fraction(5, 302, Layout.DOWNLOADING, 0f), 0.01f)
        assertTrue(SetupProgress.fraction(5, 604, Layout.DOWNLOADING, 1f) < 1f) // never full before the layout is applied
    }
    @Test fun allThreeDecideWhenItIsFinished() {
        assertFalse(SetupProgress.finished(4, Layout.APPLIED, 1f))
        assertFalse(SetupProgress.finished(5, Layout.UNKNOWN, 1f))
        assertFalse(SetupProgress.finished(5, Layout.DOWNLOADING, 1f))
        assertFalse(SetupProgress.finished(5, Layout.APPLIED, 0.9f))
        assertTrue(SetupProgress.finished(5, Layout.APPLIED, 1f))
        assertTrue(SetupProgress.finished(5, Layout.NOT_NEEDED, 1f))
        assertTrue(SetupProgress.finished(5, Layout.FAILED, 1f))
    }
    @Test fun theCapLogNamesWhatWasUnfinished() {
        assertEquals("local load 3/5, layout download (DOWNLOADING), line-fit pass 40%", SetupProgress.unfinished(3, Layout.DOWNLOADING, 0.4f))
        assertEquals("nothing", SetupProgress.unfinished(5, Layout.APPLIED, 1f))
    }
    @Test fun hardCapNeedsNoProgressAtAll() {
        // Nothing started, nothing reported, no audio: still closes at the deadline.
        assertFalse(close(19_900, setupDone = false, local = false, localAt = null)); assertTrue(close(20_000, setupDone = false, local = false, localAt = null))
        assertEquals(20_000L, FirstOpenSetup.HARD_MAX_MS)
        // The watchdog is only the backstop: it must sit behind the screen's own cap, never be the normal closer.
        assertTrue(FirstOpenSetup.WATCHDOG_MS > FirstOpenSetup.HARD_MAX_MS)
    }
}
