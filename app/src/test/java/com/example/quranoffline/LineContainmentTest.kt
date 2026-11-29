package com.example.quranoffline

import com.example.quranoffline.data.LineFitCache
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** v25.40: no line may draw wider than the inner width of the frame. */
class LineContainmentTest {
    private val W = 1000
    @Test fun fitForNeverExceedsWidthWhenMeasurementIsLinear() {
        var natural = 300f
        while (natural < 2400f) {
            for (n in listOf(0, 3, 8)) {
                val f = LineFitCache.fitFor(natural, W.toFloat(), n, 2.75f)
                // ink at the final font size is natural * (m / boost) * boost-scaled model: natural*boost*fs
                val inkAtFont = natural * f.m
                assertTrue("natural=$natural", LineFitCache.inkWidth(inkAtFont, f, n) <= W + 1f)
            }
            natural += 37f
        }
    }
    @Test fun containShrinksOverwideLineAndLeavesFittingLine() {
        LineFitCache.resetForTest()
        val f = LineFitCache.fitFor(900f, W.toFloat(), 5, 2.75f)
        // measured 4% wider at the final size than the model predicted
        val g = LineFitCache.contain("k1", f, W, 5) { m -> 900f * m * 1.04f }
        assertTrue(LineFitCache.inkWidth(900f * f.m * 1.04f, g, 5) <= W - 2f + 0.5f)
        assertTrue(g.sx < f.sx)
        val ok = LineFitCache.contain("k2", f, W, 5) { m -> 900f * m * 0.9f }
        assertEquals(f, ok)
    }
    @Test fun lineViewUsesContainBeforeFirstFrame() {
        val src = java.io.File("src/main/java/com/example/quranoffline/WordReferenceLineView.kt").takeIf { it.isFile } ?: java.io.File("app/src/main/java/com/example/quranoffline/WordReferenceLineView.kt")
        assertTrue(src.readText().contains("LineFitCache.contain(key, f, wPx, nSpaces)"))
    }
}

class CenteredLinesTest {
    private fun line(keys: List<String>, marks: Int) =
        com.example.quranoffline.data.WordReferenceLine(1, "ayah", "aaa bbb XX", keys, (0 until marks).map { com.example.quranoffline.data.WordReferenceAyahNumber(8, 10, "x", 1) }, emptyMap())
    @Test fun onlyTheListedSingleAyahEndLinesAreCentered() {
        assertEquals(6, LineFitCache.CENTERED_LINE_AYAHS.size)
        listOf("106:4", "108:3", "110:3", "113:5", "114:5", "114:6").forEach { assertTrue(it, LineFitCache.isCenteredLine(line(listOf(it), 1))) }
        assertTrue(!LineFitCache.isCenteredLine(line(listOf("106:3"), 1)))
        assertTrue(!LineFitCache.isCenteredLine(line(listOf("114:4", "114:5"), 1)))
        assertTrue(!LineFitCache.isCenteredLine(line(listOf("108:3"), 0)))
    }
}
