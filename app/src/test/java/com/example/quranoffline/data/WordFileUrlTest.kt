package com.example.quranoffline.data
import org.junit.Assert.assertEquals
import org.junit.Test
class WordFileUrlTest {
    @Test fun usesPositionNotShiftedApiNumber() {
        assertEquals("wbw/004_070_005.mp3", QuranComAudio.wordFileUrl("wbw/004_070_006.mp3", 5))
        assertEquals("wbw/004_070_007.mp3", QuranComAudio.wordFileUrl("wbw/004_070_008.mp3", 7))
        assertEquals("wbw/004_070_003.mp3", QuranComAudio.wordFileUrl("wbw/004_070_003.mp3", 3))
    }
    @Test fun fullMediaUrl() {
        assertEquals("https://audio.qurancdn.com/wbw/004_070_005.mp3", QuranComAudio.media(QuranComAudio.wordFileUrl("wbw/004_070_006.mp3", 5), "https://audio.qurancdn.com/"))
        assertEquals("https://audio.qurancdn.com/wbw/001_001_002.mp3", QuranComAudio.media(QuranComAudio.wordFileUrl("wbw/001_001_002.mp3", 2), "https://audio.qurancdn.com/"))
    }
    @Test fun resolveWithoutNetwork() {
        val src = QuranComAudio.word(4, 70, 4, "\u0648\u0643\u0641\u0649", 7) // word 5 (index 4)
        assertEquals("https://audio.qurancdn.com/wbw/004_070_005.mp3", QuranComAudio.resolve(src))
        assertEquals("https://audio.qurancdn.com/wbw/001_002_004.mp3", QuranComAudio.resolve(QuranComAudio.word(1, 2, 3, "x", 4)))
    }
    @Test fun arabicLocaleStillGivesAsciiDigits() {
        val old = java.util.Locale.getDefault()
        try {
            java.util.Locale.setDefault(java.util.Locale("ar", "EG"))
            println("LOCALE-EVIDENCE default-locale format of 5 = " + "%03d".format(5) + " (codepoint " + "%03d".format(5).last().code + ")")
            assertEquals("wbw/001_002_003.mp3", QuranComAudio.wordFileUrl("wbw/001_002_004.mp3", 3))
            assertEquals("https://audio.qurancdn.com/wbw/001_002_003.mp3", QuranComAudio.resolve(QuranComAudio.word(1, 2, 2, "x", 4)))
        } finally { java.util.Locale.setDefault(old) }
    }
}
