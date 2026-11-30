package com.example.quranoffline.data

import java.text.Normalizer

private val arabicMarks = Regex("[\\u0610-\\u061a\\u064b-\\u065f\\u06d6-\\u06ed]")
private val smallAlif = 'ٰ'
private val silentAlifMarker = '۟'

// v24.2: these comparison functions are pure and were rebuilding Regex objects and re-normalizing the same Quran words on every
// recognizer update (measured on the JVM: ~96 ms per stable update, mostly here). Results are memoized per input string.
private val WS_RE = Regex("\\s+")
private val SILENT_LETTER_RE = Regex("\\p{L}$silentAlifMarker")
/** v25.64: dagger alif followed by a bare (unvowelled) waw is the rasm of a pronounced alif (ٱلصَّلَٰوةَ = الصلاة). A waw with a vowel (ٱلسَّمَٰوَٰتِ, ٱلۡعَدَٰوَةَ) is a real waw and is not touched. */
private val DAGGER_BARE_WAW_RE = Regex("\u0670\\p{M}*\u0648(?!\\p{M})")
private fun String.daggerWawToAlif(): String = replace(DAGGER_BARE_WAW_RE, "ا")
/** v25.60-dagger: Quran pause signs (U+06D6-U+06DB: ۖ ۗ ۘ ۙ ۚ ۛ) after a word are not letters; they hid the final silent alif (واْ + ۚ) from the end-of-word rule. */
private val PAUSE_SIGN_RE = Regex("[\u06D6-\u06DB]")
/** v25.60-dagger (user 40966967): alif + sukun INSIDE a word is silent (مِاْئَةَ = مئة, تَاْيۡـَٔسُواْ = تيأسو). Drop it; a hamza carried by a tatweel in such a word is the hamza letter. Only words with this pattern are touched. */
private val INNER_SILENT_ALIF_RE = Regex("ا[\u0652\u06E1](?=\\p{L}|\u0640)")
private val TATWEEL_HAMZA_RE = Regex("\u0640\\p{M}*?[\u0654\u0655\u0674]\\p{M}*")
private fun String.innerSilentAlif(): String =
    if (!INNER_SILENT_ALIF_RE.containsMatchIn(this)) this else replace(INNER_SILENT_ALIF_RE, "").replace(TATWEEL_HAMZA_RE, "أ")
private val SILENT_WAW_RE = Regex("وْ(?=ل)")
private val SILENT_ALIF_END_RE = Regex("اْ$")
private class Memo<V>(private val limit: Int = 60000) {
    private val map = java.util.concurrent.ConcurrentHashMap<String, V>()
    fun get(key: String, compute: () -> V): V {
        map[key]?.let { return it }
        val v = compute()
        if (map.size > limit) map.clear()
        map[key] = v
        return v
    }
}
private val removeSilentMemo = Memo<String>()
private val normMatchMemo = Memo<String>()
private val normSmallAlifMemo = Memo<String>()
private val foldMemo = Memo<String>()
private val writtenFormsMemo = Memo<Set<String>>()

/**
 * Removes the base letter that immediately carries the small round zero.
 * It is deliberately not an "all final alifs are silent" rule: in
 * أُو۟لَٰٓئِكَ only the marked waw is removed and the later written alif stays.
 */
private fun removeSilentMarkedLetters(value: String): String = removeSilentMemo.get(value) { removeSilentMarkedLettersRaw(value) }

private fun removeSilentMarkedLettersRaw(value: String): String =
    Normalizer.normalize(value, Normalizer.Form.NFC)
        .replace(PAUSE_SIGN_RE, "")
        .innerSilentAlif()
        .daggerWawToAlif()
        // Word uses the small high dotless head of khah (U+06E1) for sukun;
        // the legacy audio source may use the round-zero marker (U+06DF).
        .replace(SILENT_LETTER_RE, "")
        .replace(SILENT_WAW_RE, "")
        .replace(SILENT_ALIF_END_RE, "")
        .replace(silentAlifMarker.toString(), "")

fun normalizeArabicForMatch(value: String): String = normMatchMemo.get(value) { normalizeArabicForMatchRaw(value) }

private fun normalizeArabicForMatchRaw(value: String): String {
    return removeSilentMarkedLetters(value)
        // Uthmani rasm writes the pronounced alif in words such as
        // ٱلصَّلَوٰةَ and ٱلزَّكَوٰةَ as a superscript alif over waw.
        // Expand that sequence before stripping marks; this is comparison-only
        // and never mutates the canonical displayed Quran text.
        .replace("و$smallAlif", "ا")
        .replace(arabicMarks, "")
        .replace(smallAlif.toString(), "")
        .replace('ٱ', 'ا')
        .replace('آ', 'ا')
        .replace(WS_RE, " ")
        .trim()
}

private fun normalizeArabicWithSmallAlif(value: String): String = normSmallAlifMemo.get(value) { normalizeArabicWithSmallAlifRaw(value) }

private fun normalizeArabicWithSmallAlifRaw(value: String): String {
    return removeSilentMarkedLetters(value)
        .replace("و$smallAlif", "ا")
        .replace("ى$smallAlif", "ى")
        .replace(arabicMarks, "")
        .replace(smallAlif, 'ا')
        .replace('ٱ', 'ا')
        .replace('آ', 'ا')
        .replace('أ', 'ا')
        .replace('إ', 'ا')
        .replace('ؤ', 'و')
        .replace('ئ', 'ي')
        .replace("ء", "")
        .replace(WS_RE, " ")
        .trim()
}

/** Comparison-only spelling normalization; it never changes displayed Quran text. */
fun normalizeArabicForComparison(value: String): String = normalizeArabicForMatch(value)
    .replace('أ', 'ا')
    .replace('إ', 'ا')
    .replace('ؤ', 'و')
    .replace('ئ', 'ي')
    .replace("ء", "")

/**
 * Treats a written dagger alif as a required pronounced carrier. The
 * comparison can therefore accept the spoken alif in "مالك" and "العالمين",
 * but never makes every ordinary alif optional.
 */
fun arabicWordsEquivalent(first: String, second: String): Boolean {
    val firstForms = arabicSpellingForms(first, allowSpeechTaMarbutaSubstitution = first.contains('ة'))
    val secondForms = arabicSpellingForms(second, allowSpeechTaMarbutaSubstitution = false)
    return firstForms.intersect(secondForms).isNotEmpty()
}

/**
 * Android speech providers sometimes transcribe a final ta marbuta as ه.
 * Keep the Quran/reference spelling untouched and allow that substitution only
 * from a canonical word that actually contains ة; never apply it globally.
 */
fun arabicSpellingForms(value: String, allowSpeechTaMarbutaSubstitution: Boolean): Set<String> {
    val base = normalizeArabicForMatch(value)
    val pronounced = normalizeArabicWithSmallAlif(value)
    // Voice comparison keeps the pronunciation form authoritative for drawn
    // alifs. Typed mode opts into the additional canonical Quran spelling via
    // quranWordMatchesAllowCanonicalSpelling below.
    val baseForms = if (pronounced != base) setOf(pronounced) else setOf(base, pronounced)
    return if (allowSpeechTaMarbutaSubstitution) {
        baseForms + baseForms.map { it.replace('ة', 'ه') }
    } else {
        baseForms
    }
}

fun quranWordMatchesAllowCanonicalSpelling(word: QuranWord, observed: String): Boolean {
    if (Muqattaat.pronunciationFor(word) != null) return Muqattaat.matches(word, observed)
    if (quranWordMatches(word, observed)) return true
    val canonical = normalizeArabicForMatch(word.text)
    val actual = normalizeArabicForComparison(observed)
    return canonical.isNotBlank() && canonical == actual
}

private fun foldSpelling(value: String): String = foldMemo.get(value) { foldSpellingRaw(value) }

private fun foldSpellingRaw(value: String): String = value
    .replace('ٱ', 'ا')
    .replace('آ', 'ا')
    .replace('أ', 'ا')
    .replace('إ', 'ا')
    .replace('ؤ', 'و')
    .replace('ئ', 'ي')
    .replace('ى', 'ي') // alif maqsura and ya are the same sound; recognizers write either
    .replace("ء", "")
    .replace(WS_RE, " ")
    .trim()

/**
 * Ordinary written spellings of a Quran word, as a speech-to-text service
 * writes it: every mark removed, every letter kept (including the final alif
 * that Uthmani script marks as silent, such as كفروا), with the dagger alif
 * written as alif (الصلاة). Comparison only; displayed Quran text is unchanged.
 */
fun writtenSpellingForms(wordText: String): Set<String> = writtenFormsMemo.get(wordText) { writtenSpellingFormsRaw(wordText) }

private fun writtenSpellingFormsRaw(wordText: String): Set<String> {
    val nfc = Normalizer.normalize(wordText, Normalizer.Form.NFC).replace(PAUSE_SIGN_RE, "").innerSilentAlif().daggerWawToAlif()
    // v25.65: waw then dagger (ٱلصَّلَوٰةَ) is also the rasm of a pronounced alif: spoken الصلاة, not a waw plus alif.
    val nfcWawDagger = nfc.replace("و$smallAlif", "ا")
    val dropped = foldSpelling(nfc.replace(smallAlif.toString(), "").replace(arabicMarks, ""))
    val written = foldSpelling(nfcWawDagger.replace(smallAlif, 'ا').replace(arabicMarks, ""))
    // A drawn (dagger) alif is a pronounced long vowel: dropping it stays an
    // error, so only the alif-written form is accepted for such words.
    val forms = if (nfc.contains(smallAlif)) linkedSetOf(written) else linkedSetOf(dropped, written)
    // v25.60-dagger3 (user 41077315): recognizers write a hamza as a plain alif (تيأسو -> تياسو). أ إ آ ٱ were already folded to alif;
    // now a hamza on waw / ya / alone (ؤ ئ ء) and a hamza carried by a tatweel also has the alif spelling. Added as EXTRA forms, nothing is removed.
    if (nfc.any { it in "ؤئء" } || TATWEEL_HAMZA_RE.containsMatchIn(nfcWawDagger)) {
        fun alt(src: String) = foldSpelling(src.replace(smallAlif, 'ا').replace(arabicMarks, "").replace('ؤ', 'ا').replace('ئ', 'ا').replace('ء', 'ا').replace("\u0640", ""))
        val base = if (nfc.contains(smallAlif)) listOf(nfcWawDagger) else listOf(nfcWawDagger, nfcWawDagger.replace(smallAlif.toString(), ""))
        for (b in base) {
            for (r in listOf("ا", "", "ي", "و")) forms += alt(b.replace(TATWEEL_HAMZA_RE, r))
        }
        // a silent final alif (تَسۡـَٔلُواْ) is not pronounced: the spelling without it is the spoken one
        if (Regex("ا[\\u0652\\u06E1]\\p{M}*$").containsMatchIn(nfc)) forms += forms.filter { it.length > 2 && it.endsWith("ا") }.map { it.dropLast(1) }
    }
    // v25.60-dagger3 (user 41101445): a word-final alif is sometimes written as ha by the recognizer and the other way round (مسؤولا / مسؤوله). Both directions, extra forms only.
    // Only a real final ha (not ta marbuta, which has its own rule) gets the alif form.
    val finalHaLetter = nfc.replace(arabicMarks, "").replace(Regex("[\u0670\u0640]"), "").trimEnd().let { it.length > 2 && it.endsWith('ه') }
    forms += forms.filter { it.length > 2 && it.endsWith("ا") }.map { it.dropLast(1) + "ه" }
    if (finalHaLetter) forms += forms.filter { it.length > 2 && it.endsWith("ه") }.map { it.dropLast(1) + "ا" }
    if (nfc.contains('ة')) forms += forms.map { it.replace('ة', 'ه') }
    // Tanween fath (ـًا): the written alif is pronounced only when stopping. Reciting on, the word
    // ends at the consonant, and recognizers often write it that way (عذاب for عذابًا).
    // The Quran asset writes the open tanween fath as U+0657 (كَثِيرٗا) and the plain one as U+064B.
    val fathTanween = "[\\u064B\\u0657\\u08F0]"
    if (Regex("$fathTanween\\p{M}*ا\\p{M}*$").containsMatchIn(nfc) || Regex("ا\\p{M}*$fathTanween\\p{M}*$").containsMatchIn(nfc)) {
        forms += forms.filter { it.length > 2 && it.endsWith("ا") }.map { it.dropLast(1) }
    }
    // Tanween is pronounced as a final nun, and recognizers often spell it that way (عليما -> عليمن).
    if (nfc.any { it in "\u064B\u064C\u064D\u0657\u08F0\u08F1\u08F2" }) {
        forms += forms.map { it + "ن" }
    }
    // A final alif carrying the small round-rectangle zero (أَنَا۠, ٱلظُّنُونَا۠, قَوَارِيرَا۠) is pronounced
    // only when stopping; reciting on, the word ends at the consonant. Accept both readings.
    if (Regex("ا\\p{M}*\u06E0\\p{M}*$").containsMatchIn(nfc)) {
        forms += forms.filter { it.length > 2 && it.endsWith("ا") }.map { it.dropLast(1) }
    }
    // Defective noun/participle with a written final ya (بِهَادِي): the ya is dropped when the next word
    // starts with a sakin (بهاد العمي) and kept when stopping. Accept both.
    if (Regex("[اٰ]\\p{M}*[^\\p{M}ا]\\p{M}*ِ\\p{M}*ي\\p{M}*$").containsMatchIn(nfc)) {
        forms += forms.filter { it.length >= 5 && it.endsWith("ي") }.map { it.dropLast(1) }
    }
    // أَلَّ is the merged rasm of أن لا / أن لو (ألّا, وَأَلَّوِ): recognizers write the two words apart.
    if (Regex("^(?:[وف]\\p{M}*)?[أ]\\p{M}*ل\\p{M}*ّ").containsMatchIn(nfc)) {
        forms += forms.filter { it.startsWith("ال") || it.startsWith("وال") || it.startsWith("فال") }
            .map { it.replaceFirst("ال", "انل") }
    }
    return forms.filter { it.isNotBlank() }.toSet()
}

private fun normalizeArabicForMatchKeepingLetters(value: String): String =
    Normalizer.normalize(value, Normalizer.Form.NFC)
        .replace(smallAlif.toString(), "")
        .replace(arabicMarks, "")

/** True when the recognizer wrote the word in its ordinary written spelling. */
fun matchesWrittenSpelling(word: QuranWord, observed: String): Boolean {
    val observedFolded = foldSpelling(normalizeArabicForMatchKeepingLetters(observed))
    if (observedFolded.isBlank()) return false
    if (observedFolded in writtenSpellingForms(word.text)) return true
    // Two-token recognizer output joined by the tracker (يا أيها = ياايها).
    if (observedFolded.contains(' ') && observedFolded.replace(" ", "") in writtenSpellingForms(word.text)) return true
    // Standard spelling that speech-to-text writes (e.g. ذلك for ذٰلك, يا أيها for يٰٓأيها).
    return word.recognizedForms.any { foldSpelling(it) == observedFolded }
}

fun quranWordMatches(word: QuranWord, observed: String): Boolean =
    if (Muqattaat.pronunciationFor(word) != null) Muqattaat.matches(word, observed) else matchesProvidedForms(word, observed) || matchesWrittenSpelling(word, observed)

private fun matchesProvidedForms(word: QuranWord, observed: String): Boolean {
    val markerIndex = word.text.indexOf(silentAlifMarker)
    val hasSilentMarker = markerIndex >= 0 || word.text.contains("وْل") || word.text.endsWith("اْ")
    val canonicalMatch = arabicWordsEquivalent(word.text, observed)
    // SpeechRecognizer may write the carrier that is marked silent back into
    // Arabic text. The provider spelling is never accepted for a final alif
    // carrying the round-zero marker: كفروا/لقوا/اشتروا must be spoken as
    // كفرو/لقو/اشترو. A written-and-pronounced alif remains required.
    val canonicalSpoken = normalizeArabicWithSmallAlif(word.text)
    val alternateSpelling = arabicWordsEquivalent(word.matchText, observed)
    val hasSilentFinalAlif = word.text.endsWith("ا$silentAlifMarker") || word.text.endsWith("اْ")
    // A provider spelling may preserve a silent non-alif carrier such as the
    // marked waw in Ulaika, but it may not re-introduce a final alif carrying
    // the round-zero marker. A carrier that is written and pronounced remains
    // required in the comparison layer.
    val providerSpelling = hasSilentMarker && !hasSilentFinalAlif && alternateSpelling
    val alternateKeepsPronouncedAlif = normalizeArabicWithSmallAlif(word.matchText) == canonicalSpoken
    val alternateAllowed = alternateSpelling && (canonicalSpoken == normalizeArabicForMatch(word.text) || alternateKeepsPronouncedAlif)
    return if (hasSilentMarker) {
        canonicalMatch || providerSpelling
    } else {
        canonicalMatch || alternateAllowed
    } || Muqattaat.matches(word, observed)
}

enum class WordStatus { MATCHED, MISSING, EXTRA_OR_UNEXPECTED, UNCERTAIN }

data class WordEvaluation(
    val expected: String,
    val observed: String?,
    val status: WordStatus,
)

data class RecitationEvaluation(
    val words: List<WordEvaluation>,
    val matched: Int,
    val uncertain: Int,
    val missing: Int,
    val unexpected: Int,
) {
    val total: Int get() = words.size
}

/**
 * Converts only successfully matched speech tokens to their canonical Quran
 * spelling for the visible transcript. The raw observed token remains in the
 * evaluation/error log; this function never performs a global ة/ه rewrite.
 */
fun canonicalizeRecognizedTranscript(raw: String, evaluation: List<WordEvaluation>): String {
    val tokens = raw.trim().split(WS_RE).filter(String::isNotBlank).toMutableList()
    if (tokens.isEmpty()) return ""
    var searchFrom = 0
    evaluation.forEach { word ->
        val observed = word.observed ?: return@forEach
        if (word.status != WordStatus.MATCHED) return@forEach
        val matchIndex = tokens.indices.firstOrNull { index ->
            index >= searchFrom && arabicWordsEquivalent(word.expected, tokens[index])
        } ?: return@forEach
        tokens[matchIndex] = word.expected
        searchFrom = matchIndex + 1
    }
    return tokens.joinToString(" ")
}

/** The visible current word uses the Quran spelling once the token matched. */
fun canonicalMatchedWord(expected: QuranWord?, observed: String?): String? =
    if (expected != null && observed != null && quranWordMatches(expected, observed)) expected.text else observed

/**
 * Aligns speech with Quran words. Repeated words are resolved from the
 * current recitation cursor first, not by an unrestricted global search.
 */
object RecitationMatcher {
    private const val DELETE_COST = 1
    private const val INSERT_COST = 1
    private const val SUBSTITUTE_COST = 3

    private enum class AlignmentOp { MATCH, SUBSTITUTE, DELETE, INSERT }

    private data class AlignmentStep(
        val op: AlignmentOp,
        val expectedIndex: Int? = null,
        val observedIndex: Int? = null,
    )

    private data class Candidate(
        val cost: Int,
        val priority: Int,
        val op: AlignmentOp,
    )

    fun evaluate(
        expected: List<QuranWord>,
        observedText: String,
        hasFinalResult: Boolean = false,
        preferredExpectedIndex: Int = 0,
    ): RecitationEvaluation {
        val observed = Muqattaat.coalesceSpeechTokens(
            normalizeArabicForMatch(observedText).split(' ').filter(String::isNotBlank)
        )
        if (expected.isEmpty()) return RecitationEvaluation(emptyList(), 0, 0, 0, observed.size)

        val observedNormalized = observed.map(::normalizeArabicForComparison)
        val preferred = preferredExpectedIndex.coerceIn(0, expected.lastIndex)
        val firstObserved = observedNormalized.firstOrNull()
        val matchingCandidates = if (firstObserved == null) emptyList() else expected.indices.filter { quranWordMatches(expected[it], firstObserved) }
        val anchor = matchingCandidates.firstOrNull { it >= preferred }
            ?: matchingCandidates.firstOrNull()
            ?: preferred

        val prefixSteps = (0 until anchor).map { AlignmentStep(AlignmentOp.DELETE, expectedIndex = it) }
        val suffixSteps = alignGreedy(expected.drop(anchor), observedNormalized).map { step ->
            step.copy(expectedIndex = step.expectedIndex?.plus(anchor))
        }
        val steps = prefixSteps + suffixSteps

        val evaluations = arrayOfNulls<WordEvaluation>(expected.size)
        var matched = 0
        var uncertain = 0
        var missing = 0
        var unexpected = 0

        steps.forEachIndexed { stepIndex, step ->
            when (step.op) {
                AlignmentOp.MATCH -> {
                    val expectedIndex = requireNotNull(step.expectedIndex)
                    val observedIndex = requireNotNull(step.observedIndex)
                    evaluations[expectedIndex] = WordEvaluation(expected[expectedIndex].text, observed[observedIndex], WordStatus.MATCHED)
                    matched++
                }
                AlignmentOp.SUBSTITUTE -> {
                    val expectedIndex = requireNotNull(step.expectedIndex)
                    val observedIndex = requireNotNull(step.observedIndex)
                    evaluations[expectedIndex] = WordEvaluation(expected[expectedIndex].text, observed[observedIndex], WordStatus.EXTRA_OR_UNEXPECTED)
                    unexpected++
                }
                AlignmentOp.DELETE -> {
                    val expectedIndex = requireNotNull(step.expectedIndex)
                    val hasLaterObservedToken = steps.drop(stepIndex + 1).any { it.observedIndex != null }
                    val status = if (!hasFinalResult && !hasLaterObservedToken) WordStatus.UNCERTAIN else WordStatus.MISSING
                    evaluations[expectedIndex] = WordEvaluation(expected[expectedIndex].text, null, status)
                    if (status == WordStatus.UNCERTAIN) uncertain++ else missing++
                }
                AlignmentOp.INSERT -> unexpected++
            }
        }

        expected.forEachIndexed { index, word ->
            if (evaluations[index] == null) {
                val status = if (hasFinalResult) WordStatus.MISSING else WordStatus.UNCERTAIN
                evaluations[index] = WordEvaluation(word.text, null, status)
                if (status == WordStatus.MISSING) missing++ else uncertain++
            }
        }

        return RecitationEvaluation(evaluations.map { requireNotNull(it) }, matched, uncertain, missing, unexpected)
    }

    /** Preserve already-judged words when a recognizer returns a shorter/rebased segment. */
    fun mergePrevious(
        previous: RecitationEvaluation?,
        current: RecitationEvaluation,
        preserveBeforeIndex: Int,
    ): RecitationEvaluation {
        if (previous == null || previous.words.size != current.words.size || preserveBeforeIndex <= 0) return current
        val words = current.words.mapIndexed { index, word ->
            if (index < preserveBeforeIndex) previous.words[index] else word
        }
        return summarize(words, current.unexpected)
    }

    private fun summarize(words: List<WordEvaluation>, unexpected: Int): RecitationEvaluation {
        return RecitationEvaluation(
            words = words,
            matched = words.count { it.status == WordStatus.MATCHED },
            uncertain = words.count { it.status == WordStatus.UNCERTAIN },
            missing = words.count { it.status == WordStatus.MISSING },
            unexpected = unexpected + words.count { it.status == WordStatus.EXTRA_OR_UNEXPECTED },
        )
    }

    /**
     * Walk from the current anchor and prefer the earliest local match. A
     * global edit-distance backtrace can choose a later duplicate when two
     * repeated Quran phrases have the same cost; this local walk cannot skip
     * over an equal current word merely to reach a later duplicate.
     */
    private fun alignGreedy(expected: List<QuranWord>, observed: List<String>): List<AlignmentStep> {
        val steps = mutableListOf<AlignmentStep>()
        var i = 0
        var j = 0
        while (i < expected.size || j < observed.size) {
            when {
                i < expected.size && j < observed.size && quranWordMatches(expected[i], observed[j]) -> {
                    steps += AlignmentStep(AlignmentOp.MATCH, i, j)
                    i++
                    j++
                }
                i + 1 < expected.size && j < observed.size && quranWordMatches(expected[i + 1], observed[j]) -> {
                    steps += AlignmentStep(AlignmentOp.DELETE, expectedIndex = i)
                    i++
                }
                i < expected.size && j + 1 < observed.size && quranWordMatches(expected[i], observed[j + 1]) -> {
                    steps += AlignmentStep(AlignmentOp.INSERT, observedIndex = j)
                    j++
                }
                i < expected.size && j < observed.size -> {
                    steps += AlignmentStep(AlignmentOp.SUBSTITUTE, i, j)
                    i++
                    j++
                }
                i < expected.size -> {
                    steps += AlignmentStep(AlignmentOp.DELETE, expectedIndex = i)
                    i++
                }
                else -> {
                    steps += AlignmentStep(AlignmentOp.INSERT, observedIndex = j)
                    j++
                }
            }
        }
        return steps
    }

    private fun align(expected: List<QuranWord>, observed: List<String>): List<AlignmentStep> {
        val n = expected.size
        val m = observed.size
        val costs = Array(n + 1) { IntArray(m + 1) { Int.MAX_VALUE / 4 } }
        val back = Array(n + 1) { arrayOfNulls<AlignmentOp>(m + 1) }
        costs[0][0] = 0

        for (i in 1..n) {
            costs[i][0] = costs[i - 1][0] + DELETE_COST
            back[i][0] = AlignmentOp.DELETE
        }
        for (j in 1..m) {
            costs[0][j] = costs[0][j - 1] + INSERT_COST
            back[0][j] = AlignmentOp.INSERT
        }

        for (i in 1..n) {
            for (j in 1..m) {
                val diagonalOp = if (quranWordMatches(expected[i - 1], observed[j - 1])) AlignmentOp.MATCH else AlignmentOp.SUBSTITUTE
                val diagonalCost = costs[i - 1][j - 1] + if (diagonalOp == AlignmentOp.MATCH) 0 else SUBSTITUTE_COST
                val candidates = listOf(
                    Candidate(diagonalCost, if (diagonalOp == AlignmentOp.MATCH) 0 else 3, diagonalOp),
                    Candidate(costs[i - 1][j] + DELETE_COST, 1, AlignmentOp.DELETE),
                    Candidate(costs[i][j - 1] + INSERT_COST, 2, AlignmentOp.INSERT),
                )
                val best = candidates.minWith(compareBy<Candidate> { it.cost }.thenBy { it.priority })
                costs[i][j] = best.cost
                back[i][j] = best.op
            }
        }

        val reversed = mutableListOf<AlignmentStep>()
        var i = n
        var j = m
        while (i > 0 || j > 0) {
            val op = back[i][j] ?: error("Alignment backtrace is incomplete")
            when (op) {
                AlignmentOp.MATCH, AlignmentOp.SUBSTITUTE -> {
                    reversed += AlignmentStep(op, i - 1, j - 1)
                    i--
                    j--
                }
                AlignmentOp.DELETE -> {
                    reversed += AlignmentStep(op, expectedIndex = i - 1)
                    i--
                }
                AlignmentOp.INSERT -> {
                    reversed += AlignmentStep(op, observedIndex = j - 1)
                    j--
                }
            }
        }
        return reversed.asReversed()
    }
}
