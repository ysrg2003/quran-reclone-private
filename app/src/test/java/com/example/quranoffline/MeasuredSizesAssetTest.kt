package com.example.quranoffline

import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import java.io.File

/**
 * v19: the shipped size table must be complete before any screen trusts it.
 * A truncated or hand-edited table would show a wrong size before a download, so this checks shape only (no network).
 */
class MeasuredSizesAssetTest {
    private fun asset(): JSONObject {
        val candidates = listOf("src/main/assets/measured_sizes.json", "app/src/main/assets/measured_sizes.json")
        val file = candidates.map { File(it) }.firstOrNull { it.isFile }
        assertNotNull("measured_sizes.json missing from assets", file)
        return JSONObject(file!!.readText())
    }

    @Test fun everyReciterRowHasAll114SurahsAndNoJunkValues() {
        val ayah = asset().getJSONObject("ayah")
        assertTrue("no reciter rows", ayah.length() > 0)
        for (rid in ayah.keys()) {
            val a = ayah.getJSONArray(rid)
            assertEquals("reciter $rid row length", 114, a.length())
            for (i in 0 until a.length()) {
                val v = a.getLong(i)
                assertTrue("reciter $rid surah ${i + 1} value $v", v == -1L || v > 0L)
            }
        }
    }

    @Test fun wordPagesAndTafsirRowsAreWellFormed() {
        val root = asset()
        val words = root.getJSONObject("word").getJSONArray("all")
        assertEquals(114, words.length())
        assertTrue(root.getLong("pagesBytes") >= 0L)
        assertTrue(root.getString("measuredAt").isNotBlank())
        val tafsirNet = root.getJSONObject("tafsirNet")
        assertTrue(tafsirNet.length() > 0)
        for (book in tafsirNet.keys()) assertEquals("tafsir $book", 114, tafsirNet.getJSONArray(book).length())
        val tafsirDisk = root.optJSONObject("tafsirDisk")
        if (tafsirDisk != null) for (book in tafsirDisk.keys()) assertEquals("disk $book", 114, tafsirDisk.getJSONArray(book).length())
    }
}
