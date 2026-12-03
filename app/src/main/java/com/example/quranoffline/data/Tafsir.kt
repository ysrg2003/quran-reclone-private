package com.example.quranoffline.data

import java.io.File
import java.net.HttpURLConnection
import java.net.URI
import org.json.JSONObject

/** Selected Arabic tafsir books of the Quran.Foundation API (api.quran.com/api/v4/resources/tafsirs, checked live 2026-11-30). */
data class TafsirBook(val id: Int, val name: String)

object TafsirBooks {
    // Coverage was measured over all 6,236 ayahs (grouped multi-ayah entries counted as covered). Complete: Baghawi, Qurtubi, Wasit; Muyassar except 6 undetermined ayahs.
    // User 41454320 + 41455381: exactly these five books. Order: complete books first, then Ibn Kathir (31 ayahs absent in the API).
    val all = listOf(
        TafsirBook(16, "التفسير الميسر"),
        TafsirBook(90, "تفسير القرطبي"),
        TafsirBook(94, "تفسير البغوي"),
        TafsirBook(93, "التفسير الوسيط (الطنطاوي)"),
        TafsirBook(14, "تفسير ابن كثير"),
    )
    const val DEFAULT_ID = 16
    fun byId(id: Int) = all.firstOrNull { it.id == id } ?: all.first()
}

/** One API answer for one ayah: [text] is shared by every key in [verses] (grouped entries). */
sealed class TafsirResult {
    data class Found(val text: String, val verses: List<String>) : TafsirResult()
    object Absent : TafsirResult()
    object Failed : TafsirResult()
}

sealed class TafsirRow {
    /** Show the text here. [groupEnd] is the last page ayah that shares it (null when the group has no other page ayah). */
    data class Own(val surah: Int, val ayah: Int, val text: String, val sharedWith: List<String>) : TafsirRow()
    /** Text is shown under [ownerKey] earlier on this page. */
    data class Member(val surah: Int, val ayah: Int, val ownerKey: String) : TafsirRow()
    /** The API has no text for this ayah in this book. */
    data class Missing(val surah: Int, val ayah: Int) : TafsirRow()
    data class Loading(val surah: Int, val ayah: Int) : TafsirRow()
    data class Error(val surah: Int, val ayah: Int) : TafsirRow()
}

/**
 * Ayahs the API returns no entry of their own for, but whose text is covered inside a neighbouring ayah's entry in the
 * same book. Measured against api.quran.com on 3 Dec 2026, reading the neighbouring entries: every الميسر hole is
 * covered by the entry of the ayah before it, and seven of ابن كثير's 31 are quoted inside a neighbouring entry. The
 * rest of ابن كثير's holes have no tafsir in that book at all. Only these two books have holes.
 */
object TafsirCoverage {
    /** book id -> ayah keys ("surah:ayah") covered by the entry of an earlier ayah. */
    val coveredByPrevious: Map<Int, Set<String>> = mapOf(
        16 to setOf("70:29", "70:30", "81:11", "81:12", "81:13", "81:14"),
        14 to setOf("26:104", "26:159", "26:175", "47:28", "53:15", "77:14"),
    )
    /** book id -> ayah keys covered by the entry of the ayah after them. */
    val coveredByNext: Map<Int, Set<String>> = mapOf(14 to setOf("37:137"))
}

object Tafsir {
    private val tags = Regex("<[^>]*>")
    private val spaces = Regex("[ \\t\\u00A0]+")
    private val manyBlank = Regex("\\n{3,}")

    /** The API returns small HTML (span class green/blue, br, p). Keep the text and paragraph breaks only. */
    fun cleanHtml(html: String): String =
        html.replace(Regex("(?i)<br\\s*/?>"), "\n").replace(Regex("(?i)</p>"), "\n")
            .replace(tags, "")
            .replace("&nbsp;", " ").replace("&amp;", "&").replace("&lt;", "<").replace("&gt;", ">").replace("&quot;", "\"")
            .replace(spaces, " ").lines().joinToString("\n") { it.trim() }.replace(manyBlank, "\n\n").trim()

    fun parse(body: String): TafsirResult {
        val t = JSONObject(body).optJSONObject("tafsir") ?: return TafsirResult.Absent
        val text = cleanHtml(t.optString("text", ""))
        val keys = t.optJSONObject("verses")?.keys()?.asSequence()?.toList().orEmpty()
        return if (text.isBlank() || keys.isEmpty()) TafsirResult.Absent else TafsirResult.Found(text, keys.sortedWith(compareBy({ it.substringBefore(':').toInt() }, { it.substringAfter(':').toInt() })))
    }

    /**
     * Pure layout of one page: for each page ayah (in order) the first ayah of a group shows the text; later page ayahs in the
     * same group point to it. An ayah whose group starts on an earlier page shows the text itself (the API returns the whole group).
     */
    fun rows(pageAyahs: List<Pair<Int, Int>>, results: Map<String, TafsirResult?>): List<TafsirRow> {
        val shownBy = HashMap<String, String>() // member key -> key of the page ayah that shows the text
        val textOwner = HashMap<String, String>() // text -> first page ayah that shows it
        val out = ArrayList<TafsirRow>()
        for ((s, a) in pageAyahs) {
            val key = "$s:$a"
            val owner = shownBy[key]
            if (owner != null) { out.add(TafsirRow.Member(s, a, owner)); continue }
            when (val r = results[key]) {
                null -> out.add(TafsirRow.Loading(s, a))
                is TafsirResult.Failed -> out.add(TafsirRow.Error(s, a))
                is TafsirResult.Absent -> out.add(TafsirRow.Missing(s, a))
                is TafsirResult.Found -> {
                    if (key !in r.verses) { out.add(TafsirRow.Missing(s, a)); continue } // the API's group does not list this ayah: do not claim coverage
                    val dup = textOwner[r.text]
                    if (dup != null) { out.add(TafsirRow.Member(s, a, dup)); continue } // same group text already shown above
                    textOwner[r.text] = key
                    val onPage = pageAyahs.map { "${it.first}:${it.second}" }.toSet()
                    val others = r.verses.filter { it != key && it in onPage }
                    others.forEach { shownBy[it] = key }
                    out.add(TafsirRow.Own(s, a, r.text, others))
                }
            }
        }
        return out
    }

    /** Overridable in tests (local server). */
    @Volatile var baseUrl = "https://api.quran.com/api/v4"
    fun url(book: Int, surah: Int, ayah: Int) = "$baseUrl/tafsirs/$book/by_ayah/$surah:$ayah"
    fun chapterUrl(book: Int, surah: Int) = "$baseUrl/tafsirs/$book/by_chapter/$surah?per_page=300"

    /**
     * Set when the content host refuses this build (401/403, which is what a build without the key gets) or cannot be reached.
     * The Quran.Foundation API then serves the tafsir instead of the host, so the reading page still shows text.
     */
    @Volatile private var backendDown = false

    /** One request for a whole surah. Entries with text become per-ayah cache files (verses = that ayah only; group members are resolved by [downloadSurah] with single-ayah requests). Returns entries written, or -1 on failure. */
    fun fetchChapter(dir: File, book: Int, surah: Int): Int {
        if (ContentBackend.enabled && !backendDown) {
            val n = fetchChapterBackend(dir, book, surah)
            if (n >= 0) return n
            if (!backendDown) return -1 // the host answered but has no file for this surah yet: unchanged behaviour
        }
        val c = URI(chapterUrl(book, surah)).toURL().openConnection() as HttpURLConnection
        return try {
            c.connectTimeout = 8000; c.readTimeout = 20000; c.setRequestProperty("Accept", "application/json")
            if (c.responseCode != 200) return -1
            val arr = JSONObject(c.inputStream.bufferedReader().use { it.readText() }).getJSONArray("tafsirs")
            dir.mkdirs(); var n = 0
            for (i in 0 until arr.length()) {
                val e = arr.getJSONObject(i); val key = e.getString("verse_key"); val text = e.optString("text", "")
                if (cleanHtml(text).isBlank()) continue
                val a = key.substringAfter(':').toInt()
                val f = File(dir, "t${book}_${surah}_$a.json")
                if (f.isFile) continue
                f.writeText(JSONObject().put("tafsir", JSONObject().put("verses", JSONObject().put(key, JSONObject())).put("text", text)).toString()); n++
            }
            File(dir, "c${book}_$surah.done").writeText("1"); n
        } catch (e: Exception) { -1 } finally { c.disconnect() }
    }

    /** Backend mode: one file per surah from the owner's host. Writes per-ayah cache files; returns entries written or -1 (also on 404: not published yet, try again later). */
    private fun fetchChapterBackend(dir: File, book: Int, surah: Int): Int {
        val c = ContentBackend.openConnection(ContentBackend.tafsirUrl(book, surah))
        return try {
            c.connectTimeout = 8000; c.readTimeout = 20000
            val code = c.responseCode
            if (code == 401 || code == 403) { backendDown = true; return -1 } // no key in this build, or the key is not accepted
            if (code != 200) return -1
            val rows = ContentBackend.parseTafsirRows(c.inputStream.bufferedReader().use { it.readText() })
            dir.mkdirs(); var n = 0
            for (row in rows) for ((a, content) in ContentBackend.rowToCacheFiles(row)) {
                val f = File(dir, "t${book}_${surah}_$a.json")
                if (f.isFile) continue
                f.writeText(content); n++
            }
            File(dir, "c${book}_$surah.done").writeText("1"); n
        } catch (e: Exception) { backendDown = true; -1 } finally { c.disconnect() }
    }

    /**
     * Backend mode, 1.0.3: one archive (several surahs) in one request. Returns the number of surahs completed, -1 on any failure, -2 when the archive is not published (HTTP 404).
     * No half-extracted state: the whole body is read and checked first; files are written into a staging folder; each file is then moved into place with a rename,
     * and a surah's "done" marker is moved in last. A surah with a marker therefore always has all its files; a crash in between leaves no marker and the next run redoes that surah.
     */
    fun fetchPackBackend(dir: File, book: Int, pack: Int): Int {
        val c = ContentBackend.openConnection(ContentBackend.tafsirPackUrl(book, pack))
        val stage = File(dir.parentFile ?: dir, "tafsir_stage_${book}_$pack")
        return try {
            c.connectTimeout = 10000; c.readTimeout = 60000
            val code = c.responseCode
            if (code == 404) return -2
            if (code != 200) return -1
            val bySurah = ContentBackend.parseTafsirPack(c.inputStream.bufferedReader().use { it.readText() }, pack)
            stage.deleteRecursively(); stage.mkdirs(); dir.mkdirs()
            var done = 0
            for ((surah, rows) in bySurah) {
                val staged = ArrayList<File>()
                for (row in rows) for ((a, content) in ContentBackend.rowToCacheFiles(row)) {
                    val name = "t${book}_${surah}_$a.json"
                    if (File(dir, name).isFile) continue
                    File(stage, name).also { it.writeText(content); staged.add(it) }
                }
                for (f in staged) check(f.renameTo(File(dir, f.name))) { "could not move ${f.name}" }
                val marker = File(stage, "c${book}_$surah.done").also { it.writeText("1") }
                check(marker.renameTo(File(dir, marker.name))) { "could not mark surah $surah" }
                done++
            }
            done
        } catch (e: Exception) { -1 } finally { c.disconnect(); stage.deleteRecursively() }
    }

    /** Fetch the archives that cover the not-yet-complete surahs of [surahs]. Failures are ignored here: the per-surah download that follows fills any gap. */
    fun prefetchPacks(dir: File, book: Int, surahs: Collection<Int>, cancelled: () -> Boolean, networkOk: () -> Boolean, requests: java.util.concurrent.atomic.AtomicInteger? = null) {
        if (!ContentBackend.enabled || backendDown) return
        for (pack in surahs.map { ContentBackend.tafsirPackIndex(it) }.filter { it > 0 }.distinct().sorted()) {
            if (cancelled() || !networkOk()) return
            if (ContentBackend.TAFSIR_PACKS[pack - 1].all { File(dir, "c${book}_$it.done").isFile }) continue
            requests?.incrementAndGet()
            if (fetchPackBackend(dir, book, pack) == -2) return
        }
    }

    /** Download one surah: chapter request first (once), then single-ayah requests only for ayahs the chapter list did not give text for. Returns a status message; [requests] counts HTTP calls. */
    fun downloadSurah(dir: File, book: Int, surah: Int, ayahCount: Int, cancelled: () -> Boolean, networkOk: () -> Boolean, progress: (Int) -> Unit, requests: java.util.concurrent.atomic.AtomicInteger? = null): String {
        refreshStale(dir)
        fun have() = (1..ayahCount).count { File(dir, "t${book}_${surah}_$it.json").isFile }
        if (!File(dir, "c${book}_$surah.done").isFile) {
            if (!networkOk()) return "NO_NET"
            requests?.incrementAndGet()
            if (fetchChapter(dir, book, surah) < 0) return "FAILED"
            progress(have())
        }
        for (a in 1..ayahCount) {
            if (cancelled()) return "PAUSED"
            if (File(dir, "t${book}_${surah}_$a.json").isFile) continue
            if (!networkOk()) return "NO_NET"
            requests?.incrementAndGet()
            if (fetch(dir, book, surah, a) is TafsirResult.Failed) return "FAILED"
            progress(have())
        }
        return "DONE"
    }

    @Volatile private var refreshStarted = false
    private const val WEEK_MS = 7L * 24 * 60 * 60 * 1000
    /**
     * Quran Foundation terms: a stored copy must be refreshed at least every 7 days. Once per process, in the background: for every surah with files older than a week,
     * fetch the current text and replace the old files with it. If the network or server fails, the old files stay in use and the next start tries again.
     */
    fun refreshStale(dir: File?) {
        if (refreshStarted || dir == null) return
        refreshStarted = true
        Thread {
            runCatching {
                val limit = System.currentTimeMillis() - WEEK_MS
                val stale = dir.listFiles { f -> f.isFile && f.lastModified() < limit && f.name.startsWith("t") && f.name.endsWith(".json") }?.toList().orEmpty()
                val groups = stale.mapNotNull { f -> val p = f.name.removePrefix("t").removeSuffix(".json").split('_'); if (p.size == 3) Triple(p[0].toIntOrNull() ?: return@mapNotNull null, p[1].toIntOrNull() ?: return@mapNotNull null, p[2].toIntOrNull() ?: return@mapNotNull null) else null }
                    .groupBy { it.first to it.second }
                val packTmp = HashMap<Pair<Int, Int>, File>()
                try {
                for ((bs, ayahs) in groups) {
                    val (book, surah) = bs
                    // Backend mode: one archive covers several surahs, so a weekly refresh of a whole book is a handful of requests, not 114.
                    val pack = if (ContentBackend.enabled) ContentBackend.tafsirPackIndex(surah) else 0
                    val tmp = if (pack > 0) packTmp.getOrPut(book to pack) {
                        File(dir.parentFile, "tafsir_refresh_${book}_p$pack").also { it.deleteRecursively(); fetchPackBackend(it, book, pack) }
                    } else File(dir.parentFile, "tafsir_refresh_${book}_$surah").also { it.deleteRecursively() }
                    if (!File(tmp, "c${book}_$surah.done").isFile && fetchChapter(tmp, book, surah) < 0) { tmp.deleteRecursively(); return@runCatching }
                    for ((_, _, a) in ayahs) {
                        val name = "t${book}_${surah}_$a.json"
                        val old = File(dir, name); val fresh = File(tmp, name)
                        if (fresh.isFile) { old.writeText(fresh.readText()) }
                        else if (ContentBackend.enabled) old.writeText("ABSENT")
                        else when (val r = fetchRaw(book, surah, a)) { null -> { /* keep the old copy, try again at next start */ } else -> old.writeText(r) }
                    }
                    File(dir, "c${book}_$surah.done").takeIf { it.isFile }?.setLastModified(System.currentTimeMillis())
                    if (pack == 0) tmp.deleteRecursively()
                }
                } finally { packTmp.values.forEach { it.deleteRecursively() } }
            }
        }.start()
    }

    /** Raw single-ayah answer to store: the response body, "ABSENT" for 404, or null on any failure (keep the old copy). */
    private fun fetchRaw(book: Int, surah: Int, ayah: Int): String? {
        val c = URI(url(book, surah, ayah)).toURL().openConnection() as HttpURLConnection
        return try {
            c.connectTimeout = 8000; c.readTimeout = 12000; c.setRequestProperty("Accept", "application/json")
            when (c.responseCode) { 200 -> c.inputStream.bufferedReader().use { it.readText() }.let { raw -> if (parse(raw) is TafsirResult.Absent) "ABSENT" else raw }; 404 -> "ABSENT"; else -> null }
        } catch (e: Exception) { null } finally { c.disconnect() }
    }

    /** Disk cache (Found and Absent only, never a failure). Blocking: call off the main thread. */
    fun fetch(cacheDir: File?, book: Int, surah: Int, ayah: Int): TafsirResult {
        refreshStale(cacheDir)
        val f = cacheDir?.let { File(it, "t${book}_${surah}_$ayah.json") }
        if (f != null && f.isFile) runCatching { return if (f.readText() == "ABSENT") TafsirResult.Absent else parse(f.readText()) }
        if (ContentBackend.enabled && !backendDown) {
            if (cacheDir == null) return TafsirResult.Failed
            if (!File(cacheDir, "c${book}_$surah.done").isFile && fetchChapter(cacheDir, book, surah) < 0) return TafsirResult.Failed
            if (backendDown) return fetch(cacheDir, book, surah, ayah) // the host refused: ask the API for this ayah, do not store ABSENT
            if (f != null && f.isFile) runCatching { return parse(f.readText()) }
            f?.writeText("ABSENT")
            return TafsirResult.Absent
        }
        val c = URI(url(book, surah, ayah)).toURL().openConnection() as HttpURLConnection
        return try {
            c.connectTimeout = 8000; c.readTimeout = 12000; c.setRequestProperty("Accept", "application/json")
            when (c.responseCode) {
                200 -> { val raw = c.inputStream.bufferedReader().use { it.readText() }; val r = parse(raw); f?.let { runCatching { it.parentFile?.mkdirs(); it.writeText(if (r is TafsirResult.Absent) "ABSENT" else raw) } }; r }
                404 -> { f?.let { runCatching { it.parentFile?.mkdirs(); it.writeText("ABSENT") } }; TafsirResult.Absent }
                else -> TafsirResult.Failed
            }
        } catch (e: Exception) { TafsirResult.Failed } finally { c.disconnect() }
    }
}
