package com.example.quranoffline

import com.example.quranoffline.data.QuranAyah
import com.example.quranoffline.data.QuranWord
import com.example.quranoffline.data.WordReferenceAyahNumber
import com.example.quranoffline.data.WordReferenceLine
import com.example.quranoffline.data.lineWordSpans
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

class LineWordSpansTest {
    private fun ayah(s: Int, a: Int, ws: List<String>) =
        QuranAyah(s, a, ws.joinToString(" "), ws.joinToString(" "), ws.mapIndexed { i, w -> QuranWord(i, w, w) })

    /** Al-Baqara page 2, line 6: "3 <ayah 4 words>". Ayah 3 (selected) shares the words "الذين يؤمنون" with ayah 4 on this line: they must NOT be matched to ayah 3. */
    @Test fun sharedWordsOfNeighbourAyahAreNotMasked() {
        val a3 = ayah(2, 3, listOf("ٱلَّذِينَ", "يُؤۡمِنُونَ", "بِٱلۡغَيۡبِ", "وَيُقِيمُونَ", "ٱلصَّلَوٰةَ", "وَمِمَّا", "رَزَقۡنَٰهُمۡ", "يُنفِقُونَ"))
        val a4 = ayah(2, 4, listOf("وَٱلَّذِينَ", "يُؤۡمِنُونَ", "بِمَآ", "أُنزِلَ", "إِلَيۡكَ", "وَمَآ", "أُنزِلَ", "مِن", "قَبۡلِكَ", "وَبِٱلۡأٓخِرَةِ", "هُمۡ", "يُوقِنُونَ"))
        val text = "٣ وَٱلَّذِينَ يُؤۡمِنُونَ بِمَآ أُنزِلَ إِلَيۡكَ وَمَآ أُنزِلَ"
        val line = WordReferenceLine(6, "ayah", text, listOf("2:3", "2:4"), listOf(WordReferenceAyahNumber(0, 1, "٣", 3)))
        val spans = lineWordSpans(line, mapOf("2:3" to a3, "2:4" to a4))
        assertNull("ayah 3 has no words on this line", spans["2:3"])
        val s4 = spans.getValue("2:4")
        assertEquals(7, s4.size)
        assertEquals(listOf(0, 1, 2, 3, 4, 5, 6), s4.map { it.first })
        assertEquals("وَٱلَّذِينَ", text.substring(s4[0].second, s4[0].third))
        assertFalse(s4.any { it.second < 2 })
    }

    @Test fun endAlignedWhenTheAyahEndsOnTheLine() {
        val w = listOf("أ", "ب", "ج", "ب", "ج")
        val a = ayah(1, 7, w)
        val text = "ب ج ٧"
        val line = WordReferenceLine(1, "ayah", text, listOf("1:7"), listOf(WordReferenceAyahNumber(4, 5, "٧", 7)))
        val s = lineWordSpans(line, mapOf("1:7" to a)).getValue("1:7")
        assertEquals(listOf(3, 4), s.map { it.first })
    }
}
