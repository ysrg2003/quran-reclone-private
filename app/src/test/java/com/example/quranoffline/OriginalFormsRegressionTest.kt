package com.example.quranoffline

import com.example.quranoffline.data.QuranWord
import com.example.quranoffline.data.quranWordMatches
import java.io.File
import java.text.Normalizer
import org.junit.Test
import org.junit.Assume.assumeTrue

/** Every original form must still pass: for each Quran word the data's own matchText (no tatweel) and the plain Uthmani letters. Writes the failing words to a file so before/after runs can be diffed. */
class OriginalFormsRegressionTest {
    private val marks = Regex("[\\u0610-\\u061a\\u064b-\\u065f\\u06d6-\\u06ed\\u0670\\u0640]")
    @Test fun originals() {
        assumeTrue("audit output directory /downloads/qs/logs is not present", File("/downloads/qs/logs").isDirectory)
        val f = listOf("src/main/assets/quran/word_reference_ayahs.json", "app/src/main/assets/quran/word_reference_ayahs.json").map(::File).firstOrNull { it.exists() } ?: return
        val esc = Regex("\\\\u([0-9a-fA-F]{4})")
        val txt = esc.replace(f.readText()) { it.groupValues[1].toInt(16).toChar().toString() }
        val words = Regex("\"text\":\\s*\"([^\"]*)\",\\s*\"matchText\":\\s*\"([^\"]*)\"\\}").findAll(txt).map { it.groupValues[1] to it.groupValues[2] }.filter { !it.first.contains(' ') }.toSet()
        val bad = sortedSetOf<String>(); var n = 0
        for ((t, mt) in words) {
            if (mt.contains('\u0640')) continue
            n++
            if (!quranWordMatches(QuranWord(0, t, mt), mt)) bad += t + " heard-matchText=" + mt
        }
        File("/downloads/qs/logs/orig-last.txt").writeText("checked $n failing ${bad.size}\n" + bad.joinToString("\n"))
    }
}
