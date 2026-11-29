package com.example.quranoffline

import com.example.quranoffline.data.LineFitCache
import org.junit.Assert.assertEquals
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

    @Test fun shortLineIsStretchedToFullWidth() {
        val w = 1000f; val natural = 0.5f * w; val spaces = 4
        val f = LineFitCache.fitFor(natural, w, spaces, 2.75f)
        val ink = (natural * f.m + f.space * spaces) * f.sx
        if (LineFitCache.FORCE_STRETCH_SHORT_LINES) assertTrue("fill=" + ink / w, ink / w in 0.98f..1.02f) else assertEquals(0f, f.space, 0.001f)
    }
    @Test fun normalLineUnchangedByStretchFlag() {
        val w = 1000f; val natural = 0.97f * w
        val f = LineFitCache.fitFor(natural, w, 6, 2.75f)
        assertEquals(0f, f.space, 0.001f)
    }
}
