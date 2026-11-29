package com.example.quranoffline

import com.example.quranoffline.data.LineFitCache
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PrepGateTest {
    @Test fun jitterNeverReruns() {
        val cfg = LineFitCache.cfgKey(2.75f, 1.0f, 1.0f)
        var rc: String? = null; var rw = 0; var passes = 0
        for (w in listOf(1056, 1054, 1058, 1060, 1052, 1056)) if (LineFitCache.needsPass(rc, rw, cfg, w)) { passes++; rc = cfg; rw = w }
        assertEquals(1, passes)
    }
    @Test fun realChangeReruns() {
        val cfg = LineFitCache.cfgKey(2.75f, 1.0f, 1.0f)
        assertFalse(LineFitCache.needsPass(cfg, 1056, cfg, 1060))
        assertTrue(LineFitCache.needsPass(cfg, 1056, cfg, 1300))
        assertTrue(LineFitCache.needsPass(cfg, 1056, LineFitCache.cfgKey(2.75f, 1.3f, 1.0f), 1056))
        assertTrue(LineFitCache.needsPass(null, 0, cfg, 1056))
    }
    @Test fun formulaFullLineAndShort() {
        val f = LineFitCache.fitFor(1000f, 1056f, 6, 2.75f); assertEquals(0f, f.space, 1e-6f)
        assertEquals(1.12f, LineFitCache.fitFor(700f, 1056f, 6, 2.75f).sx, 1e-6f)
        assertEquals(0f, LineFitCache.fitFor(400f, 1056f, 6, 2.75f).space, 1e-6f)
    }
}
