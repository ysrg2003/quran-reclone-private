package com.example.quranoffline

import com.example.quranoffline.data.LineFitCache
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PrepGateTest {
    /** Simulates opening many pages whose measured width jitters by a few px: the full pass (and its progress gate) may run once. */
    @Test fun gateRunsOnceAcrossManyPages() {
        val cfg = LineFitCache.cfgKey(2.75f, 1.0f, 1.0f)
        var readyCfg: String? = null; var readyW = 0; var gates = 0
        val widths = listOf(1056, 1056, 1054, 1058, 1055, 1056, 1060, 1052, 1056, 1057)
        for (page in 1..60) {
            val w = widths[page % widths.size]
            if (LineFitCache.needsPrep(readyCfg, readyW, cfg, w, fileExists = readyW > 0)) { gates++; readyCfg = cfg; readyW = w }
        }
        assertEquals(1, gates)
    }
    @Test fun rerunsOnlyWhenConfigReallyChanges() {
        val cfg = LineFitCache.cfgKey(2.75f, 1.0f, 1.0f)
        assertFalse(LineFitCache.needsPrep(cfg, 1056, cfg, 1060, true))
        assertTrue(LineFitCache.needsPrep(cfg, 1056, cfg, 1300, true))
        assertTrue(LineFitCache.needsPrep(cfg, 1056, LineFitCache.cfgKey(2.75f, 1.3f, 1.0f), 1056, true))
        assertTrue(LineFitCache.needsPrep(cfg, 1056, cfg, 1056, false))
        assertTrue(LineFitCache.needsPrep(null, 0, cfg, 1056, false))
    }
}
