package com.example.quranoffline

import com.example.quranoffline.data.QuranWord
import com.example.quranoffline.data.quranWordMatches
import java.io.File
import java.text.Normalizer
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.Assume.assumeTrue

/** Runs every word of the bundled Quran data through the stop (waqf) rules and writes a coverage report. */
class WaqfCorpusCoverageTest {
    private val marks = Regex("[\\u0610-\\u061a\\u064b-\\u065f\\u06d6-\\u06ed\\u0670\\u0640]")
    private fun find(): File? = listOf("src/main/assets/quran/word_reference_ayahs.json", "app/src/main/assets/quran/word_reference_ayahs.json").map(::File).firstOrNull { it.exists() }

    @Test fun coverage() {
        assumeTrue("audit output directory /downloads/qs/logs is not present", File("/downloads/qs/logs").isDirectory)
        val f = find() ?: return
        val re = Regex("\"text\":\\s*\"([^\"]*)\",\\s*\"matchText\":\\s*\"([^\"]*)\"\\}")
        val esc = Regex("\\\\u([0-9a-fA-F]{4})")
        val txt = esc.replace(f.readText()) { it.groupValues[1].toInt(16).toChar().toString() }
        val words = re.findAll(txt).map { it.groupValues[1] to it.groupValues[2] }.filter { !it.first.contains(' ') }.toList()
        val rep = StringBuilder("total words ${words.size}\n")
        var totalFail = 0
        fun check(name: String, pick: (String, String) -> List<String>?, mustFail: List<(String, String) -> String?> = emptyList()) {
            var n = 0; var fail = 0; val examples = linkedSetOf<String>(); val bad = linkedSetOf<String>()
            val seen = HashSet<String>()
            for ((t, mt) in words) {
                // words whose data matchText has a tatweel (hamza placeholder, e.g. تَسۡـَٔلُواْ) are NOT checked here: no recognizer writes a tatweel; they go through the pronunciation reference
                if (mt.contains('\u0640')) continue
                val mtc = mt
                val heardList = pick(Normalizer.normalize(t, Normalizer.Form.NFC), mtc) ?: continue
                if (!seen.add(t)) continue
                n++
                var ok = true
                for (h in heardList) if (!quranWordMatches(QuranWord(0, t, mtc), h)) { ok = false; bad += "$t heard=$h" }
                if (ok) { if (examples.size < 12) examples += "$t=${marks.replace(t, "")}" } else fail++
            }
            totalFail += fail
            rep.append("$name: distinct=$n failing=$fail\n  ok examples: ${examples.joinToString(" | ")}\n  failing: ${bad.take(15).joinToString(" | ")}\n")
        }
        // 1. dagger alif (pronounced alif): heard = matchText form
        check("dagger-alif", { t, mt -> if (t.contains('\u0670') && !t.contains('\u06DF') && !t.contains('\u06E0')) listOf(mt) else null })
        // 2. ta marbuta as ha at the stop
        check("ta-marbuta->ha", { t, mt -> if (marks.replace(t, "").endsWith("ة") && mt.endsWith("ة")) listOf(mt, mt.dropLast(1) + "ه") else null })
        // 3. fathatan: alif at the stop (and bare when reciting on)
        check("fathatan", { t, mt -> if (Regex("[\\u064B\\u0657\\u08F0]\\p{M}*ا\\p{M}*$|ا\\p{M}*[\\u064B\\u0657\\u08F0]\\p{M}*$").containsMatchIn(t) && mt.endsWith("ا") && mt.length > 2) listOf(mt, mt.dropLast(1)) else null })
        // 4. final alif with rectangular zero (U+06E0): both
        check("alif+rectangular-zero", { t, mt -> if (Regex("ا\\p{M}*\u06E0\\p{M}*$").containsMatchIn(t) && mt.endsWith("ا")) listOf(mt, mt.dropLast(1)) else null })
        // 6. silent final alif written as alif+sukun (the round-zero class in this data), also with a pause sign after it
        check("silent-final-alif(alif+sukun)", { t, mt -> if (Regex("ا[\u0652\u06E1]\\p{M}*$").containsMatchIn(t) && mt.length > 2) listOf(mt) else null })
        // 5. final alif with round zero (U+06DF): silent, must be accepted WITHOUT alif
        check("alif+round-zero(silent)", { t, mt -> if (Regex("ا\\p{M}*\u06DF\\p{M}*$").containsMatchIn(t) && mt.endsWith("ا") && mt.length > 2) listOf(mt.dropLast(1)) else null })
        // full listing: every distinct word of the zero-mark categories with every candidate form and whether it is accepted
        fun listing(name: String, sel: (String) -> Boolean) {
            val seen = HashSet<String>(); val lines = ArrayList<String>()
            for ((t0, mt) in words) {
                val t = Normalizer.normalize(t0, Normalizer.Form.NFC)
                if (!sel(t) || !seen.add(t)) continue
                val base = mt
                val cands = linkedSetOf(base, base.dropLast(1), base.dropLast(1) + "ه", base + "ا", base + "ن")
                val acc = cands.filter { quranWordMatches(QuranWord(0, t0, mt), it) }
                lines += t0 + "\t" + mt + "\t" + "accepted: " + acc.joinToString(" ، ") + "\t" + "rejected: " + cands.filter { it !in acc }.joinToString(" ، ")
            }
            File("/downloads/qs/logs/waqf-list-" + name + ".tsv").writeText(lines.joinToString("\n"))
        }
        listing("round") { Regex("ا\\p{M}*\u06DF").containsMatchIn(it) }
        listing("rect") { Regex("ا\\p{M}*\u06E0").containsMatchIn(it) }
        listing("sukun") { Regex("ا[\u0652\u06E1]\\p{M}*$").containsMatchIn(it) }
        File("/downloads/qs/logs/waqf-corpus.txt").writeText(rep.toString())
        assertEquals(rep.toString(), 0, totalFail)
    }
}
