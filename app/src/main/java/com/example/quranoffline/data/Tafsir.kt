package com.example.quranoffline.data

import java.io.File
import java.net.HttpURLConnection
import java.net.URI
import org.json.JSONObject

/** Selected Arabic tafsir books of the Quran.Foundation API (api.quran.com/api/v4/resources/tafsirs, checked live 2026-11-30). */
data class TafsirBook(val id: Int, val name: String, val gapNote: String? = null)

object TafsirBooks {
    // Coverage was measured over all 6,236 ayahs (grouped multi-ayah entries counted as covered). Complete: Baghawi, Qurtubi, Wasit; Muyassar except 6 undetermined ayahs.
    // User 41454320 + 41455381: exactly these five books. Order: complete books first, then Ibn Kathir (31 ayahs absent in the API).
    val all = listOf(
        TafsirBook(16, "التفسير الميسر", "6 آيات غير محسومة في الـAPI"),
        TafsirBook(90, "تفسير القرطبي"),
        TafsirBook(94, "تفسير البغوي"),
        TafsirBook(93, "التفسير الوسيط (الطنطاوي)"),
        TafsirBook(14, "تفسير ابن كثير", "31 آية بلا تفسير في الـAPI"),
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

    /** One request for a whole surah. Entries with text become per-ayah cache files (verses = that ayah only; group members are resolved by [downloadSurah] with single-ayah requests). Returns entries written, or -1 on failure. */
    fun fetchChapter(dir: File, book: Int, surah: Int): Int {
        if (ContentBackend.enabled) return fetchChapterBackend(dir, book, surah)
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
        val c = URI(ContentBackend.tafsirUrl(book, surah)).toURL().openConnection() as HttpURLConnection
        return try {
            c.connectTimeout = 8000; c.readTimeout = 20000
            if (c.responseCode != 200) return -1
            val rows = ContentBackend.parseTafsirRows(c.inputStream.bufferedReader().use { it.readText() })
            dir.mkdirs(); var n = 0
            for (row in rows) for ((a, content) in ContentBackend.rowToCacheFiles(row)) {
                val f = File(dir, "t${book}_${surah}_$a.json")
                if (f.isFile) continue
                f.writeText(content); n++
            }
            File(dir, "c${book}_$surah.done").writeText("1"); n
        } catch (e: Exception) { -1 } finally { c.disconnect() }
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
                for ((bs, ayahs) in groups) {
                    val (book, surah) = bs
                    val tmp = File(dir.parentFile, "tafsir_refresh_${book}_$surah")
                    tmp.deleteRecursively()
                    if (fetchChapter(tmp, book, surah) < 0) { tmp.deleteRecursively(); return@runCatching }
                    for ((_, _, a) in ayahs) {
                        val name = "t${book}_${surah}_$a.json"
                        val old = File(dir, name); val fresh = File(tmp, name)
                        if (fresh.isFile) { old.writeText(fresh.readText()) }
                        else if (ContentBackend.enabled) old.writeText("ABSENT")
                        else when (val r = fetchRaw(book, surah, a)) { null -> { /* keep the old copy, try again at next start */ } else -> old.writeText(r) }
                    }
                    File(dir, "c${book}_$surah.done").takeIf { it.isFile }?.setLastModified(System.currentTimeMillis())
                    tmp.deleteRecursively()
                }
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
        if (ContentBackend.enabled) {
            if (cacheDir == null) return TafsirResult.Failed
            if (!File(cacheDir, "c${book}_$surah.done").isFile && fetchChapterBackend(cacheDir, book, surah) < 0) return TafsirResult.Failed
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
