package com.example.quranoffline

import com.example.quranoffline.data.LineFitCache
import com.example.quranoffline.data.WordReferenceLine
import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OpeningPageJustifyTest {
    private fun src(name: String) = listOf("src/main/java/com/example/quranoffline/$name", "app/src/main/java/com/example/quranoffline/$name").map(::File).first { it.isFile }.readText()

    // v25.51: pages 1-2 were drawn with centered = (page <= 2): natural size, centred, no fit. Baqarah p1 line 3 stayed short.
    @Test fun pageSurfaceNeverCentersWholePages() {
        val s = src("MainActivity.kt")
        assertFalse(Regex("centered\\s*=\\s*isOpeningPage").containsMatchIn(s))
        assertTrue(Regex("centered\\s*=\\s*false").containsMatchIn(s))
    }

    @Test fun landscapeScaleHasNoOpeningPageSpecialCase() {
        assertFalse(src("MainActivity.kt").contains("isOpeningPage) fit * 0.97f"))
    }

    @Test fun baqarahLine3IsNotACenteredLine() {
        val line = WordReferenceLine(5, "ayah", "ٱلصَّلَوٰةَ وَمِمَّا رَزَقۡنَٰهُمۡ يُنفِقُونَ ٣", listOf("2:3"), listOf(com.example.quranoffline.data.WordReferenceAyahNumber(0, 1, "٣", 3)))
        assertFalse(LineFitCache.isCenteredLine(line))
    }
}
