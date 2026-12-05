package com.example.quranoffline

import com.example.quranoffline.data.RecognizerForms
import java.io.File
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test

/**
 * The acceptance test for the on-device table: built from the plain (imlaei) text of every ayah, it must reproduce
 * the backed-up recognizer_forms.json row for row, in the same order.
 *
 * Needs the files, so it is skipped unless both are given:
 *   FORMS_BACKUP    the backed-up recognizer_forms.json
 *   IMLAEI_VERSES   {"verses":[{"verse_key","text_imlaei"}, ...]} for all 6,236 ayahs
 * Word counts come from the bundled Quran text, the same source the app uses.
 */
class RecognizerFormsIdentityTest {
    private fun verses(path: String): Map<String, List<String>> {
        val root = JSONObject(File(path).readText())
        val arr = root.getJSONArray("verses")
        val out = LinkedHashMap<String, List<String>>(arr.length() * 2)
        for (i in 0 until arr.length()) {
            val v = arr.getJSONObject(i)
            out[v.getString("verse_key")] = v.getString("text_imlaei").trim().split(Regex("\\s+"))
        }
        return out
    }

    private fun wordCounts(): Map<String, Int> {
        val root = JSONObject(File("src/main/assets/quran/word_reference_ayahs.json").readText())
        val arr = root.getJSONArray("ayahs")
        val out = HashMap<String, Int>(arr.length() * 2)
        for (i in 0 until arr.length()) {
            val a = arr.getJSONObject(i)
            out["${a.getInt("surah")}:${a.getInt("ayah")}"] = a.getJSONArray("words").length()
        }
        return out
    }

    @Test
    fun builtTableMatchesTheBackedUpFile() {
        val backupPath = System.getenv("FORMS_BACKUP")
        val sourcePath = System.getenv("IMLAEI_VERSES")
        assumeTrue("set FORMS_BACKUP and IMLAEI_VERSES to run this", backupPath != null && sourcePath != null &&
            File(backupPath!!).exists() && File(sourcePath!!).exists())

        val backupRoot = JSONObject(File(backupPath!!).readText()).getJSONObject("ayahs")
        val backupKeys = backupRoot.keys().asSequence().toList()
        val built = RecognizerForms.buildAll(verses(sourcePath!!), wordCounts())

        val missing = backupKeys.filter { it !in built }
        val added = built.keys.filter { !backupRoot.has(it) }.sortedBy { k -> k.split(':').let { it[0].toInt() * 1000 + it[1].toInt() } }
        val different = backupKeys.filter { key ->
            val expected = backupRoot.getJSONArray(key)
            val actual = built[key]
            actual == null || actual.size != expected.length() || (0 until expected.length()).any { actual[it] != expected.getString(it) }
        }
        val orderSame = built.keys.filter { backupRoot.has(it) } == backupKeys.filter { it in built }

        println("rows: backup=${backupKeys.size} built=${built.size} missing=${missing.size} added=${added.size} different=${different.size} orderSame=$orderSame")
        if (missing.isNotEmpty()) println("missing: $missing")
        if (added.isNotEmpty()) println("added: $added")
        if (different.isNotEmpty()) println("different: ${different.take(10)}")

        assertEquals("rows of the backed-up file that the runtime table does not build", emptyList<String>(), missing)
        assertEquals("rows that differ from the backed-up file", emptyList<String>(), different)
        assertTrue("order must match the backed-up file", orderSame)
    }
}
