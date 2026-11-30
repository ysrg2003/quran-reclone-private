package com.example.quranoffline

import com.example.quranoffline.data.RecognitionLanguage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RecognitionLanguageTest {
    @Test fun defaultIsArPs() { assertEquals("ar-PS", RecognitionLanguage.DEFAULT); assertEquals("ar-PS", RecognitionLanguage.sanitize(null)) }
    @Test fun fallbackOnlyArabicOnLanguageErrors() {
        assertEquals("ar-SA", RecognitionLanguage.fallbackFor("ar-PS", 12))
        assertEquals("ar-SA", RecognitionLanguage.fallbackFor("ar-PS", 13))
        assertEquals(null, RecognitionLanguage.fallbackFor("ar-SA", 12))
        assertEquals(null, RecognitionLanguage.fallbackFor("en-US", 12))
        assertEquals(null, RecognitionLanguage.fallbackFor("ar-PS", 7))
    }
    @Test fun validTagsKept() { assertEquals("ar-EG", RecognitionLanguage.sanitize(" ar-EG ")); assertEquals("en-US", RecognitionLanguage.sanitize("en-US")) }
    @Test fun garbageFallsBack() { assertEquals("ar-PS", RecognitionLanguage.sanitize("x; drop")); assertEquals("ar-PS", RecognitionLanguage.sanitize("")) }
    @Test fun optionsContainDefaultAndAreValid() {
        assertTrue(RecognitionLanguage.OPTIONS.any { it.first == "ar-PS" })
        RecognitionLanguage.OPTIONS.forEach { assertEquals(it.first, RecognitionLanguage.sanitize(it.first)) }
        assertTrue(RecognitionLanguage.isArabic("ar-MA")); assertFalse(RecognitionLanguage.isArabic("en-US"))
    }
}
