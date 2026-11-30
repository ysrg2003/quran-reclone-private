package com.example.quranoffline

import com.example.quranoffline.data.LetterByLetter
import com.example.quranoffline.data.LetterSpelling
import com.example.quranoffline.data.Muqattaat
import com.example.quranoffline.data.PronunciationAyah
import com.example.quranoffline.data.PronunciationReference
import com.example.quranoffline.data.PronunciationWord
import com.example.quranoffline.data.QuranAyah
import com.example.quranoffline.data.QuranWord
import com.example.quranoffline.data.RecitationProgressInput
import com.example.quranoffline.data.RecitationProgressTracker
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * v25.65 (user 40163960): each letter and its spoken name are both correct, for all 14 letters, through the real path
 * (fresh recognizer segment per letter -> LetterByLetter.decideSeq -> LetterSpelling -> tracker with the pronunciation reference),
 * and letter mode must also be on again after a correction / restart from the ayah start (awaitingResume).
 */
class LetterTableRealPathTest {
    // letter, spoken name
    private val table = listOf("ن" to "نون", "ق" to "قاف", "ص" to "صاد", "ع" to "عين", "س" to "سين", "ل" to "لام", "ك" to "كاف",
        "م" to "ميم", "ح" to "حا", "ي" to "يا", "ط" to "طا", "ه" to "ها", "ر" to "را", "ا" to "ألف")

    private fun ayahFor(visual: String, nextVisual: String = "ذَٰلِكَ"): Pair<List<QuranAyah>, PronunciationReference> {
        val w = QuranWord(0, visual, visual.replace("ٓ", ""))
        val n = QuranWord(0, nextVisual, "ذلك")
        val a1 = QuranAyah(2, 1, w.text, w.matchText, listOf(w))
        val a2 = QuranAyah(2, 2, n.text, n.matchText, listOf(n))
        fun pa(a: QuranAyah) = PronunciationAyah(a.surah, a.ayah, a.matchText, a.words.map { PronunciationWord(it.index, it.matchText, listOf(it.matchText), emptySet(), null, null, null, null) })
        return listOf(a1, a2) to PronunciationReference.fromAyahs(listOf(pa(a1), pa(a2)))
    }

    private fun play(visual: String, heard: (Int, String) -> String, resume: Boolean = false): Triple<Boolean, Int, String> {
        val (ayahs, ref) = ayahFor(visual)
        val t = RecitationProgressTracker(ayahs, pronunciationReference = ref).also { it.startFromAyah(0) }
        if (resume) t.resumeFrom(0, 0)
        val spelling = LetterSpelling()
        var prev: com.example.quranoffline.data.MuqattaatLetter? = null
        var corr = false
        var log = ""
        var step = 0
        while (true) {
            val remaining = t.expectedMuqattaatUnits() ?: break
            val h = heard(step, remaining.first().letter)
            val d = LetterByLetter.decideSeq(remaining, listOfNotNull(prev), h)
            if (d !is LetterByLetter.Decision.Accept) return Triple(false, step, "not accepted: '$h' wanted ${remaining.first().shortName}")
            val phrase = spelling.add(remaining, d.letters)
            prev = d.letters.last()
            val r = t.update(RecitationProgressInput(phrase, true, true, d.letters.size >= remaining.size))
            if (r.correction != null) corr = true
            log += "$phrase|"
            step++
        }
        val adv = t.update(RecitationProgressInput("", true, true, true)).currentAyahIndex
        return Triple(!corr, adv, log)
    }

    @Test fun everyLetterAndNameInEveryWord() {
        val words = listOf("الٓمٓ", "المص".let { "الٓمٓصٓ" }, "الٓر", "الٓمٓر", "كٓهيعٓصٓ", "طه", "طسٓمٓ", "طسٓ", "يسٓ", "صٓ", "حمٓ", "عٓسٓقٓ", "قٓ", "نٓ")
        val byLetter = table.toMap()
        for (w in words) {
            val letters = Muqattaat.pronunciationFor(QuranWord(0, w, w.replace("ٓ", "")))!!.units.map { it.letter }
            // bare letter, then spoken name, then a mix
            for (mode in 0..2) {
                val (ok, adv, log) = play(w, { i, l -> if (mode == 0 || (mode == 2 && i % 2 == 0)) l else byLetter.getValue(l) })
                assertTrue("$w mode $mode no correction ($log)", ok)
                assertEquals("$w mode $mode moved to next ayah ($log)", 1, adv)
            }
            assertTrue(letters.all { byLetter.containsKey(it) })
        }
    }

    @Test fun letterModeIsOnAfterCorrectionRestart() {
        val (ok, adv, log) = play("الٓمٓ", { _, l -> l }, resume = true)
        assertTrue("restart from ayah start: $log", ok)
        assertEquals(1, adv)
    }

    @Test fun providerNotNullWhileAwaitingResume() {
        val (ayahs, ref) = ayahFor("حمٓ")
        val t = RecitationProgressTracker(ayahs, pronunciationReference = ref).also { it.startFromAyah(0) }
        t.resumeFrom(0, 0)
        assertEquals(2, t.expectedMuqattaatUnits()?.size)
    }
}
