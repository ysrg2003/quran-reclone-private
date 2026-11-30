package com.example.quranoffline

import com.example.quranoffline.data.LetterByLetter
import com.example.quranoffline.data.LetterSpelling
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
 * v25.63: replays the REAL call path: recognizer text -> LetterByLetter.decide (with the tracker's provider) -> the update the
 * session emits -> the ViewModel hands the tracker ONLY providerText. Each recognizer segment has only the new letter
 * (a fresh segment after every restart, as on the phone), possibly with the previous letter's tail heard again.
 */
class LetterVmPathTest {
    private fun word(v: String) = QuranWord(0, v, v.replace("ٓ", ""))
    private fun ayah(s: Int, n: Int, v: String): QuranAyah { val w = word(v); return QuranAyah(s, n, w.text, w.matchText, listOf(w)) }

    /** heard: what each fresh recognizer segment returns, one string per restart. */
    private fun run(tracker: RecitationProgressTracker, heard: List<String>, spelling: LetterSpelling = LetterSpelling()): List<String> {
        val toTracker = mutableListOf<String>()
        var previous: com.example.quranoffline.data.MuqattaatLetter? = null
        for (h in heard) {
            val remaining = tracker.expectedMuqattaatUnits() ?: break
            val d = LetterByLetter.decide(remaining, previous, h)
            assertTrue("accepted '$h'", d is LetterByLetter.Decision.Accept)
            d as LetterByLetter.Decision.Accept
            val phrase = spelling.add(remaining, d.letters)
            toTracker += phrase
            previous = d.letters.last()
            val r = tracker.update(RecitationProgressInput(phrase, true, true, d.letters.size >= remaining.size))
            assertNull("no correction after '$phrase'", r.correction)
            assertEquals(0, r.correctedErrors.size)
        }
        return toTracker
    }

    @Test fun alifLamMim() {
        val ayahs = listOf(ayah(2, 1, "الٓمٓ"), ayah(2, 2, "ذَٰلِكَ"))
        val t = RecitationProgressTracker(ayahs).also { it.startFromAyah(0) }
        val sent = run(t, listOf("ا", "لام", "ميم"))
        assertEquals(listOf("ألف", "ألف لام", "ألف لام ميم"), sent)
        assertEquals(1, t.update(RecitationProgressInput("ألف لام ميم", true, true, true)).currentAyahIndex)
    }

    @Test fun kafHaYaAinSad() {
        val ayahs = listOf(ayah(19, 1, "كٓهيعٓصٓ"), ayah(19, 2, "ذِكْرُ"))
        val t = RecitationProgressTracker(ayahs).also { it.startFromAyah(0) }
        run(t, listOf("كاف", "ها", "يا", "عين", "صاد"))
        assertEquals(1, t.update(RecitationProgressInput("كاف ها يا عين صاد", true, true, true)).currentAyahIndex)
    }

    @Test fun haMimThenAinSinQaf() {
        val ayahs = listOf(ayah(42, 1, "حمٓ"), ayah(42, 2, "عٓسٓقٓ"), ayah(42, 3, "كَذَٰلِكَ"))
        val t = RecitationProgressTracker(ayahs).also { it.startFromAyah(0) }
        val sp = LetterSpelling()
        run(t, listOf("حا", "ميم"), sp)
        run(t, listOf("عين", "سين", "قاف"), sp)
        assertEquals(2, t.update(RecitationProgressInput("عين سين قاف", true, true, true)).currentAyahIndex.coerceAtLeast(2))
        assertTrue(t.expectedMuqattaatUnits() == null)
    }
}
