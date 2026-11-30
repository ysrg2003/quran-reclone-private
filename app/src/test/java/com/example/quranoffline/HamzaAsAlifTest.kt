package com.example.quranoffline

import com.example.quranoffline.data.QuranWord
import com.example.quranoffline.data.quranWordMatches
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** User 41077315: a hamza written by the recognizer as a plain alif is accepted. Extra forms only; the earlier forms keep working. */
class HamzaAsAlifTest {
    private fun m(text: String, match: String, heard: String) = quranWordMatches(QuranWord(0, text, match), heard)

    @Test fun hamzaOnAlif() {
        assertTrue(m("تَاْيۡـَٔسُواْ", "تيـسو", "تياسو")); assertTrue(m("تَاْيۡـَٔسُواْ", "تيـسو", "تيأسو"))
        assertTrue(m("ٱلۡأَرۡضِ", "الارض", "الارض")); assertTrue(m("ٱلۡأَرۡضِ", "الارض", "الأرض"))
        assertTrue(m("إِبۡلِيسَ", "ابليس", "ابليس")); assertTrue(m("إِبۡلِيسَ", "ابليس", "إبليس"))
    }
    @Test fun hamzaOnWaw() {
        assertTrue(m("يُؤۡمِنُونَ", "يومنون", "يامنون")); assertTrue(m("يُؤۡمِنُونَ", "يومنون", "يؤمنون")); assertTrue(m("يُؤۡمِنُونَ", "يومنون", "يومنون"))
    }
    @Test fun hamzaOnYa() {
        assertTrue(m("سُئِلَ", "سيل", "سال")); assertTrue(m("سُئِلَ", "سيل", "سئل")); assertTrue(m("سُئِلَ", "سيل", "سيل"))
    }
    @Test fun hamzaAlone() {
        assertTrue(m("جُزۡءٞ", "جزء", "جزا")); assertTrue(m("جُزۡءٞ", "جزء", "جزء")); assertTrue(m("جُزۡءٞ", "جزء", "جز"))
    }
    @Test fun hamzaOnTatweel() {
        assertTrue(m("تَسۡـَٔلُواْ", "تسـلو", "تسالو")); assertTrue(m("تَسۡـَٔلُواْ", "تسـلو", "تسلو"))
        assertTrue(m("شَيۡـٔٗا", "شيـا", "شيا")); assertTrue(m("شَيۡـٔٗا", "شيـا", "شيئا"))
    }
    @Test fun stillRejectsWrong() {
        assertFalse(m("تَسۡـَٔلُواْ", "تسـلو", "تسابو")); assertFalse(m("يُؤۡمِنُونَ", "يومنون", "يامنوم")); assertFalse(m("ٱلۡأَرۡضِ", "الارض", "الاره"))
    }
    @Test fun masuulan() {
        val t = "مَّسۡـُٔولٗا"; val mt = "مسـولا"
        for (h in listOf("مسؤولا","مسؤوله","مسولا","مسوله","مسئولا","مسئوله")) assertTrue(h, m(t, mt, h))
        assertFalse(m(t, mt, "مسبولا"))
    }
    @Test fun finalAlifHa() {
        assertTrue(m("وَجۡهَهُۥ", "وجهه", "وجها")); assertTrue(m("وَجۡهَهُۥ", "وجهه", "وجهه"))
        assertTrue(m("رَحۡمَتٗا", "رحمتا", "رحمته"))
    }
}
