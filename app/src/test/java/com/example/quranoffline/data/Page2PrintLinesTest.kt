package com.example.quranoffline.data

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Test

class Page2PrintLinesTest {
    private fun load(name: String) = listOf("src/main/assets/quran/$name", "app/src/main/assets/quran/$name")
        .map(::File).first { it.isFile }.readText()

    // Page 2 of the printed mushaf: 6 text lines, the last one ends with the last ayah (5).
    // word counts per printed line (41 words, ayah numbers included)
    private val counts = listOf(8, 6, 5, 8, 7, 7)

    private fun check(json: String) {
        val i = json.indexOf("\"page\":2,")
        val seg = json.substring(i, json.indexOf("\"page\":3,", i).let { if (it < 0) json.length else it })
        val texts = Regex("\"type\":\"ayah\",\"text\":\"([^\"]+)\"").findAll(seg).map { it.groupValues[1] }.toList()
        assertEquals(6, texts.size)
        assertEquals(counts, texts.map { it.split(" ").size })
        assertEquals(true, texts[2].endsWith(" ٣"))
        assertEquals(true, texts[5].endsWith(" ٥"))
    }

    @Test fun bundledPage2MatchesPrint() = check(load("word_reference_layout.json"))
    @Test fun previewPage2MatchesPrint() = check(load("word_reference_preview_layout.json"))
}
