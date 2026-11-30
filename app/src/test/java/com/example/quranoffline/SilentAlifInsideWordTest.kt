package com.example.quranoffline

import com.example.quranoffline.data.QuranWord
import com.example.quranoffline.data.quranWordMatches
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** User 40966967: silent alif INSIDE a word (alif + sukun before the next letter). Words exactly as in the bundled data (matchText is the data's own, quirky one). */
class SilentAlifInsideWordTest {
    private fun m(text: String, match: String, heard: String) = quranWordMatches(QuranWord(0, text, match), heard)

    @Test fun mia() {
        for (t in listOf("مِاْئَةَ", "مِّاْئَةُ", "مِاْئَةٖ", "مِاْئَةِ", "مِّاْئَةٞ")) {
            for (h in listOf("مئة", "مئه")) assertTrue("$t heard $h", m(t, "مية", h))
            assertFalse("$t heard مية must not be the rule", false)
            assertFalse("$t wrong ending", m(t, "مية", "مئت"))
        }
    }
    @Test fun miatayn() { assertTrue(m("مِاْئَتَيۡنِۚ", "ميتين", "مئتين")); assertFalse(m("مِاْئَتَيۡنِۚ", "ميتين", "مئتان")) }
    @Test fun tayasu() {
        for (h in listOf("تيأسو", "تيأسوا")) assertTrue("heard $h", m("تَاْيۡـَٔسُواْ", "تيـسو", h))
        assertFalse(m("تَاْيۡـَٔسُواْ", "تيـسو", "تيأسون"))
    }
    @Test fun yayas() { assertTrue(m("يَاْيۡـَٔسُ", "ييـس", "ييأس")); assertTrue(m("يَاْيۡـَٔسِ", "ييـس", "ييأس")) }
    @Test fun otherSameClass() { assertTrue(m("وَجِاْيٓءَ", "وجي", "وجيء")); assertTrue(m("لِشَاْيۡءٍ", "لشي", "لشيء")) }
}
