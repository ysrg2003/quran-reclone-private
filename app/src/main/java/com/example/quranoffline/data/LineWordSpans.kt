package com.example.quranoffline.data

/**
 * v25.26: exact character span of each word of each ayah on one mushaf line.
 * Root cause fixed: the old code searched each word with indexOf over the WHOLE line text, so a word of ayah 3 ("الذين", "يؤمنون")
 * also matched the same word inside ayah 4 on the same line, and ayah 4's words were masked too. Here the line is cut by its ayah-end
 * markers (ayahSegments) and each segment's tokens are aligned to the ayah's own word list.
 * Result: key -> list of (wordIndexInAyah, start, end).
 */
fun lineWordSpans(line: WordReferenceLine, ayahsByKey: Map<String, QuranAyah>): Map<String, List<Triple<Int, Int, Int>>> {
    val out = LinkedHashMap<String, MutableList<Triple<Int, Int, Int>>>()
    val text = line.text
    ayahSegments(line).forEach { (key, from, to) ->
        val ayah = ayahsByKey[key] ?: return@forEach
        val numberRanges = line.ayahNumbers.map { it.start until it.end }
        // tokens of this segment without the ayah-number markers
        val toks = ArrayList<Triple<String, Int, Int>>()
        var i = from.coerceIn(0, text.length)
        val end = to.coerceIn(0, text.length)
        while (i < end) {
            while (i < end && text[i] == ' ') i++
            if (i >= end) break
            var j = i
            while (j < end && text[j] != ' ') j++
            if (numberRanges.none { r -> i in r || (j - 1) in r } && text.substring(i, j).any { it.isLetter() }) toks += Triple(text.substring(i, j), i, j)
            i = j
        }
        if (toks.isEmpty()) return@forEach
        val words = ayah.words.map { it.text }
        val n = toks.size
        val cands = (0..(words.size - n)).filter { s -> (0 until n).all { k -> words[s + k] == toks[k].first } }
        if (cands.isEmpty()) return@forEach
        val endsHere = line.ayahNumbers.any { it.end == to && key.substringAfter(':').toIntOrNull() == it.number }
        val s = if (endsHere && (words.size - n) in cands) words.size - n else cands.first()
        val list = out.getOrPut(key) { ArrayList() }
        toks.forEachIndexed { k, t -> list += Triple(s + k, t.second, t.third) }
    }
    return out
}
