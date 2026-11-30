package com.example.quranoffline

import com.example.quranoffline.data.Muqattaat
import com.example.quranoffline.data.QuranAyah
import com.example.quranoffline.data.QuranWord
import com.example.quranoffline.data.RecitationProgressInput
import com.example.quranoffline.data.RecitationProgressTracker
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * v25.62 regression: with the per-letter recognizer (v25.61) each letter arrives as its own final update with the
 * accumulated spoken names. The tracker used to accept the first letter, then judge it wrong when the next one came
 * and restart the whole ayah. Here every restart step of a multi-letter ayah is fed and no correction may appear.
 */
class LetterRestartSequenceTest {
    private fun ayah(surah: Int, n: Int, visual: String): QuranAyah {
        val w = QuranWord(0, visual, visual.replace("ٓ", ""))
        return QuranAyah(surah, n, w.text, w.matchText, listOf(w))
    }

    private fun ayahWithNext(surah: Int, visual: String): List<QuranAyah> {
        val a = ayah(surah, 1, visual)
        val next = QuranWord(0, "ذَٰلِكَ", "ذلك")
        return listOf(a, QuranAyah(surah, 2, next.text, next.matchText, listOf(next)))
    }

    private fun feed(visual: String, ayahs: List<QuranAyah>, offset: Int = 0, spoken: StringBuilder = StringBuilder(), tracker: RecitationProgressTracker? = null): RecitationProgressTracker {
        val t = tracker ?: RecitationProgressTracker(ayahs).also { it.startFromAyah(0) }
        val units = Muqattaat.pronunciationFor(QuranWord(0, visual, visual.replace("ٓ", "")))!!.units
        units.forEachIndexed { i, u ->
            if (spoken.isNotEmpty()) spoken.append(' ')
            spoken.append(u.shortName)
            val last = i == units.lastIndex
            // what the provider would ask for before this letter
            val remaining = t.expectedMuqattaatUnits()
            assertTrue("letter mode expected before ${u.shortName}", remaining != null && remaining.first().letter == u.letter)
            val r = t.update(RecitationProgressInput(spoken.toString(), isFinal = true, segmentCompleted = true, endOfUtterance = last))
            assertNull("no correction at ${spoken}", r.correction)
            assertEquals("no error at $spoken", 0, r.correctedErrors.size)
            if (last) assertTrue("word matched after $spoken", r.evaluation.matched >= 1)
        }
        return t
    }

    @Test fun alifLamMimPerLetter() {
        val ayahs = ayahWithNext(2, "الٓمٓ")
        val t = feed("الٓمٓ", ayahs)
        assertEquals(1, t.update(RecitationProgressInput("ألف لام ميم", true, true, true)).currentAyahIndex)
    }

    @Test fun kafHaYaAinSadPerLetter() {
        val ayahs = ayahWithNext(19, "كٓهيعٓصٓ")
        val t = feed("كٓهيعٓصٓ", ayahs)
        assertEquals(1, t.update(RecitationProgressInput("كاف ها يا عين صاد", true, true, true)).currentAyahIndex)
    }

    @Test fun haMimThenAinSinQafAcrossTwoAyahs() {
        val a1 = ayah(42, 1, "حمٓ")
        val a2 = ayah(42, 2, "عٓسٓقٓ")
        val ayahs = listOf(a1, a2)
        val spoken = StringBuilder()
        val t = RecitationProgressTracker(ayahs).also { it.startFromAyah(0) }
        feed("حمٓ", ayahs, spoken = spoken, tracker = t)
        feed("عٓسٓقٓ", ayahs, spoken = spoken, tracker = t)
        assertEquals(2, t.update(RecitationProgressInput(spoken.toString(), true, true, true)).evaluation.matched)
    }

    @Test fun wrongSecondLetterIsStillAnError() {
        val ayahs = ayahWithNext(2, "الٓمٓ")
        val t = RecitationProgressTracker(ayahs).also { it.startFromAyah(0) }
        t.update(RecitationProgressInput("ألف", true, true, false))
        val r = t.update(RecitationProgressInput("ألف ميم", true, true, true))
        assertTrue(r.correction != null || r.evaluation.matched == 0)
    }
}
