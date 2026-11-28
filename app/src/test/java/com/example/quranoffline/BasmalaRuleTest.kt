package com.example.quranoffline

import com.example.quranoffline.data.QuranPresentation
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class BasmalaRuleTest {
    @Test fun basmalaAtSurahCrossingsExceptFatihaAndTawbah() {
        assertNull(QuranPresentation.openingBasmalaForSurah(1))
        assertNull(QuranPresentation.openingBasmalaForSurah(9))
        listOf(2, 3, 8, 10, 112, 114).forEach { assertNotNull(QuranPresentation.openingBasmalaForSurah(it)) }
    }
}
