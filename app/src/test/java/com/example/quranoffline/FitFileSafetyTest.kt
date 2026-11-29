package com.example.quranoffline

import com.example.quranoffline.data.LineFitCache
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FitFileSafetyTest {
    private fun dir() = java.nio.file.Files.createTempDirectory("fit").toFile()
    private fun load(d: File) { LineFitCache.resetForTest(); LineFitCache.loadFrom(d) }
    private val f1 = LineFitCache.Fit(1.0f, 1.0f, 0f, 1.04f)

    @Test fun roundTrip() {
        val d = dir(); LineFitCache.saveTo(d, "cfg", 1056, mapOf("k1" to f1)); load(d)
        assertEquals(1, LineFitCache.tableSize()); assertEquals(f1, LineFitCache.peek("k1"))
    }
    @Test fun emptyFileIsDeletedAndIgnored() {
        val d = dir(); File(d, "linefit3.txt").writeText(""); load(d)
        assertEquals(0, LineFitCache.tableSize()); assertFalse(File(d, "linefit3.txt").exists())
    }
    @Test fun truncatedLineIsDeletedAndIgnored() {
        val d = dir(); File(d, "linefit3.txt").writeText("cfg 1056\nk1 1.0 1.0 0.0 1.04\nk2 1.0 1.0"); load(d)
        assertEquals(0, LineFitCache.tableSize()); assertFalse(File(d, "linefit3.txt").exists())
    }
    @Test fun garbageIsDeletedAndIgnored() {
        val d = dir(); File(d, "linefit3.txt").writeBytes(ByteArray(5000) { (it * 31).toByte() }); load(d)
        assertEquals(0, LineFitCache.tableSize()); assertFalse(File(d, "linefit3.txt").exists())
    }
    @Test fun nanAndNonNumbersAreRejected() {
        val d = dir(); File(d, "linefit3.txt").writeText("cfg 1056\nk1 NaN 1.0 0.0 1.04\n"); load(d)
        assertEquals(0, LineFitCache.tableSize())
        val d2 = dir(); File(d2, "linefit3.txt").writeText("cfg abc\nk1 1 1 0 1\n"); load(d2)
        assertEquals(0, LineFitCache.tableSize())
    }
    @Test fun leftoverMarkerTwiceDisablesThePass() {
        val d = dir(); File(d, "linefit3.running").writeText("2"); File(d, "linefit3.txt").writeText("cfg 1056\nk1 1 1 0 1\n"); load(d)
        assertTrue(LineFitCache.isPassDisabled()); assertFalse(File(d, "linefit3.txt").exists()); assertTrue(File(d, "linefit3.off").exists())
    }
    @Test fun firstLeftoverMarkerStillAllowsOneMoreTry() {
        val d = dir(); File(d, "linefit3.running").writeText("1"); load(d)
        assertFalse(LineFitCache.isPassDisabled())
    }
}
