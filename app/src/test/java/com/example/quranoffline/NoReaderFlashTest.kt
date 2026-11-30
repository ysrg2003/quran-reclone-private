package com.example.quranoffline

import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Assert.assertFalse
import org.junit.Test

class NoReaderFlashTest {
    private val s = listOf("src/main/java/com/example/quranoffline/MainActivity.kt", "app/src/main/java/com/example/quranoffline/MainActivity.kt").map(::File).first { it.isFile }.readText()

    // v25.55: opening a surah sets tab = 4; the Scaffold (tab row + old reader page) must not draw for that tab, the full-screen reader draws at once.
    @Test fun scaffoldIsNotDrawnForTheReadingTab() { assertTrue(s.contains("if (!immersive && tab != 4) Scaffold(")) }
    @Test fun immersiveReaderDrawsForTheReadingTab() { assertTrue(s.contains("if (immersive || tab == 4) ImmersiveReader(")) }
    @Test fun oldMemorizationScreenIsGone() { assertFalse(s.contains("fun MemorizationScreen(")); assertFalse(s.contains("0 -> MemorizationScreen(")) }
}
