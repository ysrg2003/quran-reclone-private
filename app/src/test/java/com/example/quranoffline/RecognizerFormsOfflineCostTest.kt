package com.example.quranoffline

import com.example.quranoffline.data.QuranWord
import com.example.quranoffline.data.RecognizerForms
import com.example.quranoffline.data.quranWordMatches
import java.io.File
import org.junit.Assume.assumeTrue
import org.junit.Test

/**
 * What the bundled table actually bought us: for every word, does the matcher accept the ordinary written spelling
 * when the word carries no recognizedForms (the offline build after the asset is gone), and when it carries the form
 * the runtime table builds?
 *
 * IMLAEI_WORDS: TSV of ayah, wordIndex, uthmaniText, matchText, imlaeiWord.
 */
class RecognizerFormsOfflineCostTest {
    @Test
    fun costOfDroppingTheTable() {
        val path = System.getenv("IMLAEI_WORDS")
        assumeTrue("set IMLAEI_WORDS to run this", path != null && File(path).exists())
        var total = 0
        var lostWithout = 0
        var lostWith = 0
        val examples = mutableListOf<String>()
        File(path!!).forEachLine { line ->
            val c = line.split('\t')
            if (c.size < 5) return@forEachLine
            val text = c[2]
            val matchText = c[3]
            val plain = c[4]
            val index = c[1].toInt()
            val without = QuranWord(index, text, matchText)
            val with = QuranWord(index, text, matchText, recognizedForms = setOf(RecognizerForms.stripMarks(plain)))
            total++
            if (!quranWordMatches(without, plain)) {
                lostWithout++
                if (examples.size < 12) examples += "${c[0]}:$index observed=$plain uthmani=$text"
            }
            if (!quranWordMatches(with, plain)) lostWith++
        }
        println("offline cost: words=$total rejectedWithoutTable=$lostWithout rejectedWithTable=$lostWith")
        examples.forEach { println("  example $it") }
    }
}
