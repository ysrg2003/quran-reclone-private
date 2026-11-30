package com.example.quranoffline

import com.example.quranoffline.data.LineFitCache
import com.example.quranoffline.data.withoutTasmeeMarks
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
    private fun line(keys: List<String>, nums: List<Int>) =
        com.example.quranoffline.data.WordReferenceLine(1, "ayah", "aaa bbb XX", keys, nums.map { com.example.quranoffline.data.WordReferenceAyahNumber(8, 10, "x", it) }, emptyMap())
    @Test fun onlyTheListedAyahEndLinesAreCentered() {
        assertEquals(8, LineFitCache.CENTERED_LINE_AYAHS.size)
        listOf("106:4", "108:3", "110:3", "113:5", "114:5", "114:6", "1:7", "1:1").forEach { k -> assertTrue(k, LineFitCache.isCenteredLine(line(listOf(k), listOf(k.substringAfter(':').toInt())))) }
        assertTrue(!LineFitCache.isCenteredLine(line(listOf("106:3"), listOf(3))))
        // 604 in the downloaded layout: the last Al-Falaq line holds the end of ayah 4 and all of ayah 5 -> centered
        assertTrue(LineFitCache.isCenteredLine(line(listOf("113:4", "113:5"), listOf(4, 5))))
        // An-Nas line with ayahs 3, 4 and the start of 5 (no end mark for 5) stays justified
        assertTrue(!LineFitCache.isCenteredLine(line(listOf("114:3", "114:4", "114:5"), listOf(3, 4))))
        assertTrue(!LineFitCache.isCenteredLine(line(listOf("108:3"), emptyList())))
    }
    @Test fun fitForInkNeverPassesTheRowEvenWhenTheFontStartsFarTooBig() {
        for (natural in listOf(900f, 1500f, 2600f, 5000f)) for (n in listOf(0, 5, 9)) {
            val f = LineFitCache.fitFor(natural, 1000f, n, 2.75f)
            assertTrue("natural=$natural m=${f.m}", LineFitCache.inkWidth(natural * f.m / f.boost * f.boost, f, n) <= 1001f)
        }
    }
    // v25.47: the Falaq last line (centred) was bigger than its neighbours and passed the right border.
    @Test fun centredShortLineStaysInsideTheRowAndMatchesTheJustifiedFontWhenItFits() {
        val w = 1190; val d = 3f
        val boost = LineFitCache.pageBoost(w.toFloat(), d)
        // too wide at the boost: shrunk into the row
        val big = LineFitCache.shortFit(w, d, natural = 1400f)
        assertTrue(1400f * big.m <= w)
        assertEquals(1f, big.sx, 0f)
        // fits at the boost: same multiplier as a justified neighbour whose fs is 1
        val fits = LineFitCache.shortFit(w, d, natural = 500f)
        assertEquals(boost, fits.m, 1e-4f)
        val neighbour = LineFitCache.fitFor(w / boost * 1.02f, w.toFloat(), 8, d)
        assertEquals(fits.m, neighbour.m, 1e-4f)
    }
    @Test fun afterTasmeeEndsNothingStaysHidden() {
        assertTrue(!com.example.quranoffline.data.hiddenAfterStop(true, true))
    }
    @Test fun tasmeeMarksAreDroppedAfterTheEnd() {
        val st = com.example.quranoffline.data.QuranUiState(rawTranscript = "x", transcript = "y", currentSpokenWord = "w", currentSpokenWordIndex = 4, correctionMessage = "m", tasmeeRange = 1 to 5)
        val clean = st.withoutTasmeeMarks()
        assertEquals(null, clean.evaluation); assertEquals("", clean.transcript); assertEquals(null, clean.currentSpokenWord); assertEquals(null, clean.tasmeeRange); assertEquals(null, clean.correctionMessage)
    }

    // v25.53: Fatiha as in the bundled data: only the LAST line (ends with number 7) is centred, not the 1:7 lines before it.
    @Test fun fatihaOnlyLastLineIsCentred() {
        fun l(keys: List<String>, nums: List<Int>) = com.example.quranoffline.data.WordReferenceLine(1, "ayah", "x", keys, nums.map { com.example.quranoffline.data.WordReferenceAyahNumber(0, 1, "x", it) })
        assertTrue(LineFitCache.isCenteredLine(l(listOf("1:7"), listOf(7))))
        assertFalse(LineFitCache.isCenteredLine(l(listOf("1:7"), emptyList())))
        assertFalse(LineFitCache.isCenteredLine(l(listOf("1:6", "1:7"), listOf(6))))
        assertTrue(LineFitCache.isCenteredLine(l(listOf("1:1"), listOf(1))))
        assertFalse(LineFitCache.isCenteredLine(l(listOf("1:2", "1:3"), listOf(2))))
    }
}
