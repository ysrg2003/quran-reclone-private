package com.example.quranoffline

import com.example.quranoffline.data.QuranWord
import com.example.quranoffline.data.quranWordMatches
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Stop (waqf) rules as recognition of the CORRECT pronunciation only (user 40785462). Words are exactly as in the bundled data. */
class WaqfStopFormsTest {
    private fun m(text: String, spoken: String, heard: String) = quranWordMatches(QuranWord(0, text, spoken), heard)

    /** final alif with the small rectangular zero (U+06E0): pronounced at the stop, not when reciting on. Both accepted. */
    @Test fun rectangularZeroAlif() {
        val cases = listOf("ٱلظُّنُونَا۠" to "الظنونا", "ٱلسَّبِيلَا۠" to "السبيلا", "وَأَنَا۠" to "وانا", "أَنَا۠" to "انا",
            "لَّٰكِنَّا۠" to "لاكنا", "فَأَنَا۠" to "فانا", "قَوَارِيرَا۠" to "قواريرا", "ٱلرَّسُولَا۠" to "الرسولا")
        for ((t, s) in cases) {
            assertTrue("$t stop form $s", m(t, s, s))
            assertTrue("$t continuing form ${s.dropLast(1)}", m(t, s, s.dropLast(1)))
        }
        assertFalse(m("ٱلظُّنُونَا۠", "الظنونا", "الظنون" + "ت"))
    }

    /** fathatan: alif at the stop, bare when reciting on, nun-spelling by recognizers. */
    @Test fun fathatan() {
        assertTrue(m("عَلِيمًا", "عليما", "عليما")); assertTrue(m("عَلِيمًا", "عليما", "عليم"))
        assertTrue(m("كَثِيرٗا", "كثيرا", "كثيرا")); assertTrue(m("كَثِيرٗا", "كثيرا", "كثير"))
        assertFalse(m("كَثِيرٗا", "كثيرا", "كثيرت"))
    }

    /** ta marbuta read as ha at the stop; mid-word changes stay errors. */
    @Test fun taMarbutaAsHa() {
        assertTrue(m("ٱلرَّحۡمَةِ", "الرحمة", "الرحمه")); assertTrue(m("ٱلصَّلَوٰةَ", "الصلاة", "الصلاه"))
        assertTrue(m("ٱلزَّكَوٰةَ", "الزكاة", "الزكاه")); assertTrue(m("ٱلۡحَيَوٰةُ", "الحياة", "الحياه"))
        assertFalse(m("ٱلرَّحۡمَةِ", "الرحمة", "الرحمت")); assertFalse(m("ٱلرَّحۡمَةِ", "الرحمة", "الرهمة"))
    }
}
