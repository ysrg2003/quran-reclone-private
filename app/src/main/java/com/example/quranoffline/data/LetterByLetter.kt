package com.example.quranoffline.data

/**
 * v25.61 (user 39255249): the muqatta'at ayah is recognized one letter at a time. The recognizer is stopped the
 * moment the expected letter is heard (even while it is still being stretched), the letter is handed to the
 * matcher as its spoken name, and a fresh recognizer segment starts for the next letter.
 */
object LetterByLetter {
    sealed interface Decision {
        /** These expected letters were heard; emit their spoken names. */
        data class Accept(val letters: List<MuqattaatLetter>) : Decision
        /** Nothing decisive yet (empty, a repeat of the previous letter's tail, or something else: a final result is then judged as heard). */
        data object Wait : Decision
    }

    fun decide(remaining: List<MuqattaatLetter>, previous: MuqattaatLetter?, text: String): Decision =
        decideSeq(remaining, listOfNotNull(previous), text)

    /**
     * v25.64: several letters spoken back to back are all accepted at once (greedy, in order). [previous] are the letters
     * already accepted in this recognizer segment (or the tail of the last one): their repeats at the start of the text are skipped.
     */
    fun decideSeq(remaining: List<MuqattaatLetter>, previous: List<MuqattaatLetter>, text: String): Decision {
        if (remaining.isEmpty()) return Decision.Wait
        var tokens = Muqattaat.speechTokens(text)
        val expected = remaining.first()
        for (p in previous) {
            if (tokens.isNotEmpty() && Muqattaat.unitMatchesToken(p, tokens.first()) && !Muqattaat.unitMatchesToken(expected, tokens.first())) tokens = tokens.drop(1)
        }
        if (tokens.isEmpty()) return Decision.Wait
        val accepted = mutableListOf<MuqattaatLetter>()
        var i = 0
        while (i < tokens.size && accepted.size < remaining.size) {
            val rest = remaining.drop(accepted.size)
            val tok = tokens[i]
            val fused = Muqattaat.fusedLetterCount(rest, tok)
            if (fused >= 2) { accepted += rest.take(fused); i++; continue }
            val exp = rest.first()
            val last = i == tokens.lastIndex
            if (Muqattaat.unitMatchesToken(exp, tok) || (last && Muqattaat.isNamePrefix(exp, tok))) { accepted += exp; i++ } else break
        }
        return if (accepted.isEmpty()) Decision.Wait else Decision.Accept(accepted)
    }
}

/**
 * v25.63: the ViewModel hands the tracker only `providerText` of each update (not the accumulated value). In v25.61/62 the
 * per-letter finals carried just the newest letter, so the tracker never saw the letters of one word together and judged
 * the second letter as a wrong word. This keeps the spelled letters of the word being judged and returns them all.
 */
class LetterSpelling {
    private val spelled = mutableListOf<String>()
    private var total = 0
    fun isEmpty() = spelled.isEmpty()
    fun phrase(): String = spelled.joinToString(" ")
    fun clear() { spelled.clear(); total = 0 }
    /** [remaining] is what the provider returned before this accept (tracker view); returns the whole spelled phrase so far. */
    fun add(remaining: List<MuqattaatLetter>, letters: List<MuqattaatLetter>): String {
        if (spelled.isNotEmpty() && spelled.size + remaining.size != total) clear()
        if (spelled.isEmpty()) total = remaining.size
        letters.forEach { spelled.add(it.shortName) }
        val out = phrase()
        if (spelled.size >= total) clear()
        return out
    }
}

/** v25.63: last letter-mode events, shown on screen while a muqatta'at word is being judged (for a screenshot if it still fails). */
object LetterLog {
    private val lines = ArrayDeque<String>()
    @Volatile private var lastAt = 0L
    @Synchronized fun add(line: String) {
        lines.addLast(line.take(70)); while (lines.size > 40) lines.removeFirst()
        lastAt = System.currentTimeMillis()
    }
    @Synchronized fun tail(n: Int = 7): String = lines.toList().takeLast(n).joinToString("\n")
    fun fresh(): Boolean = lastAt != 0L && System.currentTimeMillis() - lastAt < 90_000L
}
