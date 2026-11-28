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
}
