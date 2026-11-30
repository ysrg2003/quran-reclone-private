package com.example.quranoffline

import com.example.quranoffline.data.PronunciationAyah
import com.example.quranoffline.data.PronunciationReference
import com.example.quranoffline.data.PronunciationWord
import com.example.quranoffline.data.QuranAyah
import com.example.quranoffline.data.QuranWord
import com.example.quranoffline.data.RecitationProgressInput
import com.example.quranoffline.data.RecitationProgressTracker
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** v25.65 (user 40126494): the real path has the pronunciation reference (the app always injects it); earlier tests omitted it. Ayah 2:3 exactly as in the bundled data. */
class WaqfRealPathTest {
    private val words = listOf(
        QuranWord(0, "ٱلَّذِينَ", "الذين"), QuranWord(1, "يُؤۡمِنُونَ", "يومنون"), QuranWord(2, "بِٱلۡغَيۡبِ", "بالغيب"),
        QuranWord(3, "وَيُقِيمُونَ", "ويقيمون"), QuranWord(4, "ٱلصَّلَوٰةَ", "الصلاة"), QuranWord(5, "وَمِمَّا", "ومما"),
        QuranWord(6, "رَزَقۡنَٰهُمۡ", "رزقناهم"), QuranWord(7, "يُنفِقُونَ", "ينفقون"),
    )
    private val ayah = QuranAyah(2, 3, words.joinToString(" ") { it.text }, words.joinToString(" ") { it.matchText }, words)
    private val ref = PronunciationReference.fromAyahs(listOf(PronunciationAyah(2, 3, words.joinToString(" ") { it.matchText },
        words.map { PronunciationWord(it.index, it.matchText, listOf(it.matchText), emptySet(), null, null, null, null) })))

    private fun run(spoken: String, lastWord: Boolean = false): Pair<Int, Boolean> {
        val t = RecitationProgressTracker(listOf(ayah), pronunciationReference = ref).also { it.startFromAyah(0) }
        var correction = false
        for (tok in spoken.split(" ")) {
            val r = t.update(RecitationProgressInput(tok, true, true, false)); if (r.correction != null) correction = true
        }
        return t.update(RecitationProgressInput("", true, true, true)).evaluation.matched to correction
    }

    @Test fun finalHaMidAyah() {
        val (matched, corr) = run("الذين يومنون بالغيب ويقيمون الصلاه ومما رزقناهم ينفقون")
        assertEquals(false, corr); assertEquals(8, matched)
    }
    @Test fun taMarbutaMidAyah() {
        val (matched, corr) = run("الذين يومنون بالغيب ويقيمون الصلاة ومما رزقناهم ينفقون")
        assertEquals(false, corr); assertEquals(8, matched)
    }
    @Test fun wrongEndingStillError() {
        for (bad in listOf("الصلات", "الصلا", "الصلوة")) {
            val (_, corr) = run("الذين يومنون بالغيب ويقيمون $bad ومما")
            assertEquals("$bad must stay an error", true, corr)
        }
    }
}
