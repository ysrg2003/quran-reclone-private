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

    fun decide(remaining: List<MuqattaatLetter>, previous: MuqattaatLetter?, text: String): Decision {
        if (remaining.isEmpty()) return Decision.Wait
        var tokens = Muqattaat.speechTokens(text)
        val expected = remaining.first()
        // The tail of the letter just accepted can be heard again at the start of the next segment: skip it.
        if (previous != null) {
            while (tokens.isNotEmpty() && Muqattaat.unitMatchesToken(previous, tokens.first()) && !Muqattaat.unitMatchesToken(expected, tokens.first())) tokens = tokens.drop(1)
        }
        val first = tokens.firstOrNull() ?: return Decision.Wait
        val fused = Muqattaat.fusedLetterCount(remaining, first)
        if (fused >= 2) return Decision.Accept(remaining.take(fused))
        if (Muqattaat.unitMatchesToken(expected, first) || Muqattaat.isNamePrefix(expected, first)) return Decision.Accept(listOf(expected))
        return Decision.Wait
    }
}
