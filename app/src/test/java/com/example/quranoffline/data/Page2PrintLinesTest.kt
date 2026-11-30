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

    // v25.52: Al-Fatiha as printed: 7 text lines, ayah number after its ayah, 5/6/6/5/5/5/4 words.
    private fun checkFatiha(json: String) {
        val i = json.indexOf("\"page\":1,")
        val seg = json.substring(i, json.indexOf("\"page\":2,", i))
        val texts = Regex("\"type\":\"ayah\",\"text\":\"([^\"]+)\"").findAll(seg).map { it.groupValues[1] }.toList()
        assertEquals(listOf(5, 6, 6, 5, 5, 5, 4), texts.map { it.split(" ").size })
        assertEquals(true, texts[0].endsWith(" ١"))
        assertEquals("٢", texts[1].split(" ").let { it[it.size - 2] })
        assertEquals(true, texts[2].endsWith(" ٤"))
        assertEquals(true, texts[3].endsWith(" ٥"))
        assertEquals("٦", texts[4].split(" ").let { it[it.size - 2] })
        assertEquals(true, texts[6].endsWith(" ٧"))
    }

    @Test fun bundledFatihaMatchesPrint() = checkFatiha(load("word_reference_layout.json"))
    @Test fun previewFatihaMatchesPrint() = checkFatiha(load("word_reference_preview_layout.json"))
}
