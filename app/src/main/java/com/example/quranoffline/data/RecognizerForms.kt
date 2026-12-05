package com.example.quranoffline.data

import android.content.Context
import org.json.JSONObject
import java.io.File
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.flow.MutableStateFlow

/**
 * The ordinary written spelling of each word, used only to compare what a speech recogniser heard with the Quran
 * word on screen (ذلك for ذَٰلِكَ, يا أيها written as two tokens). Never displayed, never part of the Quran text.
 *
 * Where it comes from: the plain (imlaei) spelling is Quran Foundation content. Our own backend gets it through
 * Content Sync and serves it per surah at `forms/<surah>.json`; this app keeps a copy in its own files folder,
 * refreshes anything older than [CACHE_MS], and turns it into comparison forms when the Quran text loads.
 *
 * Nothing derived from it is shipped in the APK and nothing derived from it is published: the merge rule below is
 * this app's own rule and lives only in this file.
 */
object RecognizerForms {
    /** Quran Foundation terms: a stored copy is refreshed at least every 7 days. */
    const val CACHE_MS = 7L * 24 * 3600_000L
    const val SURAH_COUNT = 114

    /**
     * Particles that a speech recogniser writes as their own token (يا أيها, يا قوم, ها أنتم). When the plain text of
     * an ayah has more tokens than the app has words, the first token that starts with one of these is merged with
     * the token after it, until the counts agree.
     */
    private val JOINERS = setOf("يا", "ويا", "فيا", "ها", "وها", "فها", "أيا", "أيها")

    /** Bumped when the stored copy changes, so a running app can apply new forms without a restart. */
    val revision = MutableStateFlow(0)

    fun dir(context: Context): File =
        File(context.applicationContext.filesDir, "recognizer_forms").also { it.mkdirs() }

    fun file(context: Context, surah: Int): File = File(dir(context), "$surah.json")

    /** Changes when the stored copy changes, so the parsed Quran cache is rebuilt with the new forms. */
    fun signature(context: Context): Long {
        val files = dir(context).listFiles()?.filter { it.name.endsWith(".json") } ?: return 0L
        if (files.isEmpty()) return 0L
        var latest = 0L
        files.forEach { latest = maxOf(latest, it.lastModified()) }
        return files.size * 1_000_003L + latest
    }

    /** True when any surah is missing or older than [CACHE_MS]. Cheap: file checks only. */
    fun needsRefresh(context: Context, nowMs: Long = System.currentTimeMillis()): Boolean =
        (1..SURAH_COUNT).any { s ->
            val f = file(context, s)
            !f.isFile || nowMs - f.lastModified() > CACHE_MS
        }

    /** Marks and Quranic annotation signs a recogniser never writes. */
    fun stripMarks(text: String): String = buildString(text.length) {
        for (c in text) {
            val type = Character.getType(c)
            if (type == Character.NON_SPACING_MARK.toInt() || type == Character.ENCLOSING_MARK.toInt()) continue
            if (c == '\u0670' || c == '\u0640' || (c >= '\u06D6' && c <= '\u06ED')) continue
            append(c)
        }
    }

    /**
     * One form per word of [wordCount], or null when the ayah cannot be aligned.
     *
     * The join rule is ours, not Quran Foundation's: their plain text is the input, and the particles above are
     * merged into the following word until the token count matches this app's words. An ayah whose token count
     * cannot be brought to [wordCount] this way (10 of 6,236 today) returns null and keeps the forms it already
     * has from the bundled comparison data, so a guess is never made about which word a token belongs to.
     */
    fun buildForms(text: String, wordCount: Int): List<String>? {
        if (wordCount <= 0) return null
        val tokens = text.split(Regex("\\s+")).map { stripMarks(it) }.filter { it.isNotEmpty() }.toMutableList()
        var joined = mutableSetOf<Int>()
        var guard = 0
        while (tokens.size > wordCount && guard < 60) {
            guard++
            var spots = (0 until tokens.size - 1).filter { tokens[it].substringBefore(' ') in JOINERS && it !in joined }
            if (spots.isEmpty()) spots = (0 until tokens.size - 1).filter { tokens[it].substringBefore(' ') in JOINERS }
            if (spots.isEmpty()) return null
            val i = spots.first()
            tokens[i] = tokens[i] + " " + tokens[i + 1]
            tokens.removeAt(i + 1)
            joined = joined.filter { it != i + 1 }.mapTo(mutableSetOf()) { if (it < i) it else it - 1 }
            joined.add(i)
        }
        return if (tokens.size == wordCount) tokens.toList() else null
    }

    /** ayah key -> word count of this app's text. */
    fun wordCounts(ayahs: List<QuranAyah>): Map<String, Int> =
        HashMap<String, Int>(ayahs.size * 2).also { map -> ayahs.forEach { map["${it.surah}:${it.ayah}"] = it.words.size } }

    /** Builds forms for every ayah of [verses] that can be aligned to [wordCounts]. Ayah key is "surah:ayah". */
    fun buildAll(verses: Map<String, List<String>>, wordCounts: Map<String, Int>): Map<String, List<String>> {
        val out = HashMap<String, List<String>>(verses.size)
        for ((key, tokens) in verses) {
            val n = wordCounts[key] ?: continue
            buildForms(tokens.joinToString(" "), n)?.let { out[key] = it }
        }
        return out
    }

    /** Forms from the stored copy, for the ayahs [wordCounts] describes. Empty when nothing is stored yet. Never throws. */
    fun readCached(context: Context, wordCounts: Map<String, Int>): Map<String, List<String>> = runCatching {
        val verses = HashMap<String, List<String>>(wordCounts.size * 2)
        val files = dir(context).listFiles()?.sortedBy { it.name } ?: return@runCatching emptyMap<String, List<String>>()
        for (f in files) {
            if (!f.name.endsWith(".json")) continue
            val root = runCatching { JSONObject(f.readText()) }.getOrNull() ?: continue
            val stored = root.optJSONObject("verses") ?: continue
            for (key in stored.keys()) {
                val arr = stored.optJSONArray(key) ?: continue
                val tokens = ArrayList<String>(arr.length())
                for (i in 0 until arr.length()) arr.optString(i, "").takeIf { it.isNotEmpty() }?.let { tokens.add(it) }
                if (tokens.isNotEmpty()) verses[key] = tokens
            }
        }
        buildAll(verses, wordCounts)
    }.getOrDefault(emptyMap())

    /**
     * Downloads the surahs that are missing or older than [CACHE_MS] and stores them. Blocking: call off the main
     * thread. A surah is stored only after its whole file arrived and passed its checks, so a cut-off download never
     * replaces a good copy. Returns how many files were written.
     */
    fun refresh(context: Context, nowMs: Long = System.currentTimeMillis()): Int {
        if (!ContentBackend.formsEnabled) return 0
        val appContext = context.applicationContext
        val todo = (1..SURAH_COUNT).filter { s ->
            val f = file(appContext, s)
            !f.isFile || nowMs - f.lastModified() > CACHE_MS
        }
        if (todo.isEmpty()) return 0
        val done = AtomicInteger(0)
        val pool = Executors.newFixedThreadPool(3)
        try {
            val futures = todo.map { s -> pool.submit { if (fetchSurah(appContext, s)) done.incrementAndGet() } }
            futures.forEach { runCatching { it.get(120, TimeUnit.SECONDS) } }
        } finally {
            pool.shutdownNow()
        }
        val written = done.get()
        if (written > 0) revision.value = revision.value + 1
        return written
    }

    private fun fetchSurah(context: Context, surah: Int): Boolean = runCatching {
        val c = ContentBackend.openFormsConnection(ContentBackend.formsUrl(surah))
        c.connectTimeout = 15_000
        c.readTimeout = 30_000
        val body = c.inputStream.use { it.bufferedReader(Charsets.UTF_8).readText() }
        val root = JSONObject(body)
        check(root.optInt("surah", -1) == surah) { "file is not surah $surah" }
        val verses = root.optJSONObject("verses") ?: error("no verses")
        check(verses.length() > 0) { "no verses" }
        for (key in verses.keys()) {
            val arr = verses.optJSONArray(key) ?: error("ayah $key is not a word list")
            check(arr.length() > 0) { "ayah $key has no words" }
        }
        val target = file(context, surah)
        val tmp = File(target.path + ".part")
        tmp.writeText(body)
        check(tmp.renameTo(target)) { "could not store surah $surah" }
        true
    }.getOrDefault(false)

    /**
     * Adds [forms] to the loaded ayahs and registers the multi-token ones with the recogniser. Ayahs without a form,
     * or whose form does not line up with the word count, keep exactly what they had.
     */
    fun applyTo(ayahs: List<QuranAyah>, forms: Map<String, List<String>>): List<QuranAyah> {
        if (forms.isEmpty()) return ayahs
        registerSpaced(forms)
        return ayahs.map { ayah ->
            val list = forms["${ayah.surah}:${ayah.ayah}"]
            if (list == null || list.size != ayah.words.size) ayah
            else ayah.copy(words = ayah.words.mapIndexed { i, w -> w.copy(recognizedForms = w.recognizedForms + list[i]) })
        }
    }

    /** The joined forms are process state in [RecognizerSpacedForms]; every launch and every refresh refills it. */
    fun registerSpaced(forms: Map<String, List<String>>) {
        RecognizerSpacedForms.register(forms.values.flatten().filter { it.contains(' ') })
    }
}
