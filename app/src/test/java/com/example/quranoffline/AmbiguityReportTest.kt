package com.example.quranoffline

import com.example.quranoffline.data.writtenSpellingForms
import java.io.File
import java.text.Normalizer
import org.junit.Test
import org.junit.Assume.assumeTrue

/** Report only: how many accepted spelling forms are shared by two different Quran words (words that would be confused). */
class AmbiguityReportTest {
    @Test fun report() {
        assumeTrue("audit output directory /downloads/qs/logs is not present", File("/downloads/qs/logs").isDirectory)
        val f = listOf("src/main/assets/quran/word_reference_ayahs.json", "app/src/main/assets/quran/word_reference_ayahs.json").map(::File).firstOrNull { it.exists() } ?: return
        val esc = Regex("\\\\u([0-9a-fA-F]{4})")
        val txt = esc.replace(f.readText()) { it.groupValues[1].toInt(16).toChar().toString() }
        val words = Regex("\"text\":\\s*\"([^\"]*)\",\\s*\"matchText\":").findAll(txt).map { it.groupValues[1] }.filter { !it.contains(' ') }.toSet()
        val byForm = HashMap<String, MutableSet<String>>()
        for (w in words) for (form in writtenSpellingForms(w)) byForm.getOrPut(form) { linkedSetOf() } += Normalizer.normalize(w, Normalizer.Form.NFC)
        val shared = byForm.filter { it.value.size > 1 }
        val sb = StringBuilder("distinct words ${words.size}\nforms ${byForm.size}\nforms shared by >1 word: ${shared.size}\nwords involved: ${shared.values.flatten().toSet().size}\n")
        val all = StringBuilder(); shared.entries.sortedBy { it.key }.forEach { all.append(it.key + "\t" + it.value.sorted().joinToString(" , ") + "\n") }
        File("/downloads/qs/logs/ambig-all-last.txt").writeText(all.toString())
        File("/downloads/qs/logs/ambig-last.txt").writeText(sb.toString())
    }
}
