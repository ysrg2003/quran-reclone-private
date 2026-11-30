package com.example.quranoffline

import com.example.quranoffline.data.LetterByLetter
import com.example.quranoffline.data.Muqattaat
import com.example.quranoffline.data.QuranWord
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LetterByLetterTest {
    private fun word(visual: String) = QuranWord(0, visual, visual.replace("ٓ", ""))
    private fun units(visual: String) = Muqattaat.pronunciationFor(word(visual))!!.units

    @Test fun bareLettersAreAsCorrectAsTheirNames() {
        val kahyaas = word("كٓهيعٓصٓ")
        assertTrue(Muqattaat.matches(kahyaas, "ك ه ي ع ص"))
        assertTrue(Muqattaat.matches(kahyaas, "كاف ها يا عين صاد"))
        assertTrue(Muqattaat.matches(kahyaas, "كاف ه يا ع صاد")) // mixed
        assertFalse(Muqattaat.matches(kahyaas, "ك ه ي ع س"))
    }

    @Test fun twoLetterGroupAndThreeLetterGroupNames() {
        // حي طهر: two-letter names; نقص عسلكم: three-letter names; the bare letter is accepted for both.
        val u = units("حمٓ")
        assertEquals(listOf("حا", "ميم"), u.map { it.shortName })
        assertTrue(Muqattaat.matches(word("حمٓ"), "ح م"))
        assertTrue(Muqattaat.matches(word("حمٓ"), "حا ميم"))
        assertTrue(Muqattaat.matches(word("طه"), "ط ه"))
        assertTrue(Muqattaat.matches(word("طه"), "طا ها"))
        assertTrue(Muqattaat.matches(word("عٓسٓقٓ"), "ع س ق"))
        assertTrue(Muqattaat.matches(word("نٓ"), "نون"))
        assertTrue(Muqattaat.matches(word("نٓ"), "ن"))
    }

    @Test fun gateAcceptsExpectedLetterAsSoonAsHeard() {
        val rem = units("الٓمٓ")
        for (heard in listOf("ا", "الف", "ألف", "الفف", "ال")) {
            val d = LetterByLetter.decide(rem, null, heard)
            assertTrue(heard, d is LetterByLetter.Decision.Accept)
        }
        val d = LetterByLetter.decide(rem, null, "الف") as LetterByLetter.Decision.Accept
        assertEquals(listOf("ألف"), d.letters.map { it.shortName })
    }

    @Test fun gateWaitsOnWrongLetterSoItIsJudgedAsHeard() {
        val rem = units("الٓمٓ")
        assertEquals(LetterByLetter.Decision.Wait, LetterByLetter.decide(rem, null, "ميم"))
        assertEquals(LetterByLetter.Decision.Wait, LetterByLetter.decide(rem, null, ""))
    }

    @Test fun gateSkipsTailOfPreviousLetter() {
        val all = units("الٓمٓ")
        val rem = all.drop(1) // ل م remain, alif was just accepted
        val d = LetterByLetter.decide(rem, all[0], "الف لام") as LetterByLetter.Decision.Accept
        assertEquals(listOf("لام"), d.letters.map { it.shortName })
        assertEquals(LetterByLetter.Decision.Wait, LetterByLetter.decide(rem, all[0], "الف"))
    }

    @Test fun gateAcceptsFusedAndPrefixForms() {
        val d = LetterByLetter.decide(units("الٓمٓ"), null, "الم") as LetterByLetter.Decision.Accept
        assertEquals(3, d.letters.size)
        val k = LetterByLetter.decide(units("كٓهيعٓصٓ"), null, "كا")
        assertTrue(k is LetterByLetter.Decision.Accept)
    }
}
