package com.example.quranoffline

import com.example.quranoffline.data.LineFitCache
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ShortLineJustifyTest {
    @Test fun veryShortJustifiedLineIsStretchedByWordSpacingToTheRow() {
        val w = 1056f; val d = 2.75f
        val boost = LineFitCache.pageBoost(w, d)
        val natural = w / boost / 2.2f  // total ~2.2, used to stay unstretched (cap 1.8)
        val f = LineFitCache.fitFor(natural, w, 4, d)
        assertTrue(f.space > 0f)
        assertEquals(w / 1.12f, natural * f.m + f.space * 4, 1f)
    }

    @Test fun landscapeKeepsMarginFromTheFrame() {
        val w = 2000f; val d = 2.75f
        val boost = LineFitCache.pageBoost(w, d)
        val natural = w / boost * 1.05f
        val f = LineFitCache.fitFor(natural, w, 8, d)
        assertTrue(natural * f.m * f.sx <= w * 0.976f)
    }
}
