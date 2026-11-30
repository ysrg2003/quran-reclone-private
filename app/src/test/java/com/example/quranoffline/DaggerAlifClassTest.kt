package com.example.quranoffline

import com.example.quranoffline.data.QuranAyah
import com.example.quranoffline.data.QuranWord
import com.example.quranoffline.data.RecitationProgressInput
import com.example.quranoffline.data.RecitationProgressTracker
import com.example.quranoffline.data.quranWordMatches
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** v25.64 (user 39949440): a dagger alif is a pronounced alif. The word must match the spoken form with a real alif, and only that. */
class DaggerAlifClassTest {
    // written order as in the bundled data (dagger after waw) and the other common order (dagger before waw)
    private val cases = listOf(
        Triple("ٱلصَّلَوٰةَ", "الصلاة", "الصلوة"),
        Triple("ٱلصَّلَٰوةَ", "الصلاة", "الصلوة"),
        Triple("ٱلزَّكَوٰةَ", "الزكاة", "الزكوة"),
        Triple("ٱلزَّكَٰوةَ", "الزكاة", "الزكوة"),
        Triple("ٱلۡحَيَوٰةُ", "الحياة", "الحيوة"),
        Triple("ٱلۡحَيَٰوةُ", "الحياة", "الحيوة"),
        Triple("كَمِشۡكَوٰةٖ", "كمشكاة", "كمشكوة"),
        Triple("مِشۡكَٰوةٖ", "مشكاة", "مشكوة"),
        Triple("وَمَنَوٰةَ", "ومناة", "ومنوة"),
        Triple("وَمَنَٰوةَ", "ومناة", "ومنوة"),
    )

    @Test fun spokenAlifMatches() {
        for ((text, spoken, _) in cases) {
            val w = QuranWord(0, text, spoken)
            assertTrue("$text vs $spoken", quranWordMatches(w, spoken))
            assertTrue("$text vs ${spoken.dropLast(1)}ه", quranWordMatches(w, spoken.dropLast(1) + "ه"))
        }
    }

    @Test fun writtenWawFormIsNotAccepted() {
        for ((text, spoken, wrong) in cases) {
            assertFalse("$text must not match $wrong", quranWordMatches(QuranWord(0, text, spoken), wrong))
        }
    }

    @Test fun trackerAcceptsSpokenAlifInAyah() {
        for ((text, spoken, _) in cases) {
            val w = QuranWord(0, text, spoken)
            val n = QuranWord(0, "وَمِمَّا", "ومما")
            val ayahs = listOf(QuranAyah(2, 3, "${w.text} ${n.text}", "$spoken ومما", listOf(w, n)))
            val t = RecitationProgressTracker(ayahs).also { it.startFromAyah(0) }
            val r = t.update(RecitationProgressInput("$spoken ومما", true, true, true))
            assertEquals("no correction for $text", null, r.correction)
            assertEquals("both matched for $text", 2, r.evaluation.matched)
        }
    }

    @Test fun realWawWithVowelIsNotTouched() {
        val w = QuranWord(0, "ٱلسَّمَٰوَٰتِ", "السماوات")
        assertTrue(quranWordMatches(w, "السماوات"))
        assertFalse(quranWordMatches(w, "السمات"))
        val d = QuranWord(0, "ٱلۡعَدَٰوَةَ", "العداوة")
        assertTrue(quranWordMatches(d, "العداوة"))
        assertFalse(quranWordMatches(d, "العداة"))
    }

    /** waqf (stopping): final ta marbuta read as ha, tanween read without nun / fatha tanween as alif or bare. Mid-word changes stay errors. */
    @Test fun waqfForms() {
        fun m(text: String, match: String, heard: String) = quranWordMatches(QuranWord(0, text, match), heard)
        assertTrue(m("ٱلصَّلَوٰةَ", "الصلاة", "الصلاه"))
        assertTrue(m("ٱلصَّلَٰوةَ", "الصلاة", "الصلاه"))
        assertTrue(m("ٱلرَّحۡمَةِ", "الرحمة", "الرحمه"))
        assertTrue(m("عَلِيمٗا", "عليما", "عليما"))
        assertTrue(m("عَلِيمٗا", "عليما", "عليم"))
        assertTrue(m("عَلِيمٌ", "عليم", "عليم"))
        assertFalse(m("ٱلصَّلَٰوةَ", "الصلاة", "الصلات"))
        assertFalse(m("ٱلصَّلَٰوةَ", "الصلاة", "الصلا"))
        assertFalse(m("ٱلرَّحۡمَةِ", "الرحمة", "الرحمت"))
    }
}
