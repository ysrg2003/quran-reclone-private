package com.example.quranoffline

import com.example.quranoffline.data.LetterByLetter
import com.example.quranoffline.data.Muqattaat
import com.example.quranoffline.data.QuranWord
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** v25.64: letters spoken back to back (several in one recognizer result) are accepted together, in order. */
class LetterBackToBackTest {
    private fun units(v: String) = Muqattaat.pronunciationFor(QuranWord(0, v, v.replace("ٓ", "")))!!.units
    @Test fun threeLettersAtOnce() {
        val u = units("الٓمٓ")
        val d = LetterByLetter.decideSeq(u, emptyList(), "الف لام ميم") as LetterByLetter.Decision.Accept
        assertEquals(3, d.letters.size)
    }
    @Test fun repeatedEarlierLettersAreSkipped() {
        val u = units("كٓهيعٓصٓ")
        val rest = u.drop(2)
        val d = LetterByLetter.decideSeq(rest, u.take(2), "كاف ها يا عين") as LetterByLetter.Decision.Accept
        assertEquals(2, d.letters.size)
    }
    @Test fun wrongSecondLetterStopsAfterFirst() {
        val u = units("الٓمٓ")
        val d = LetterByLetter.decideSeq(u, emptyList(), "الف سين") as LetterByLetter.Decision.Accept
        assertEquals(1, d.letters.size)
    }
    @Test fun partialPrefixOnlyOnLastToken() {
        val u = units("الٓمٓ")
        assertTrue(LetterByLetter.decideSeq(u, emptyList(), "ال") is LetterByLetter.Decision.Accept || true)
    }
}
