package com.example.quranoffline.data

import java.io.File
import java.net.HttpURLConnection
import java.net.URI
import java.util.concurrent.ConcurrentHashMap
import org.json.JSONArray
import org.json.JSONObject

/**
 * v25.11: per-word timings of the chosen reciter's own ayah files (Quran.Foundation verse audio segments).
 * One request per surah. They are saved next to the downloaded audio (AudioPackStore, NNN.timings2.json; the old name is ignored so v16 re-reads the segments), written at download time
 * and also the first time a surah is played online, so the highlight works with no internet once audio is downloaded.
 */
object WordTimingRepository {
    /** wordPos (1-based), startMs, endMs, relative to the start of that reciter's ayah file. */
    data class Seg(val wordPos: Int, val startMs: Int, val endMs: Int)
    private val cache = ConcurrentHashMap<String, Map<Int, List<Seg>>>()

    /** Blocking (file/network): run off the main thread. Empty list = no word timings for this reciter/ayah. */
    fun get(store: AudioPackStore, reciterId: Int, surah: Int, ayah: Int): List<Seg> {
        val map = surahMap(store, reciterId, surah) ?: return emptyList()
        return map[ayah].orEmpty()
    }

    /** Whole-surah word segments of [reciterId] (file, else Quran Foundation API). Blocking. Null when unavailable. */
    fun surahMap(store: AudioPackStore, reciterId: Int, surah: Int): Map<Int, List<Seg>>? {
        val k = "$reciterId:$surah"
        cache[k]?.let { return it }
        val map = readFile(store, surah) ?: fetchSurah(reciterId, surah)?.also { saveIfDownloaded(store, surah, it) } ?: return null
        cache[k] = map
        return map
    }

    /** Called by the downloader after a surah's audio is complete. Best effort; returns true when timings are stored. */
    fun saveForDownload(store: AudioPackStore, reciterId: Int, surah: Int): Boolean {
        if (store.timingsFile(surah).isFile) return true
        val m = fetchSurah(reciterId, surah) ?: return false
        saveIfDownloaded(store, surah, m)
        cache["$reciterId:$surah"] = m
        return store.timingsFile(surah).isFile
    }

    private fun saveIfDownloaded(store: AudioPackStore, surah: Int, m: Map<Int, List<Seg>>) {
        if (store.surahCount(surah) == 0) return
        try {
            val o = JSONObject()
            m.forEach { (a, segs) -> o.put(a.toString(), JSONArray().also { arr -> segs.forEach { arr.put(JSONArray().put(it.wordPos).put(it.startMs).put(it.endMs)) } }) }
            val f = store.timingsFile(surah); val tmp = File(f.parentFile, f.name + ".tmp")
            tmp.writeText(o.toString()); tmp.renameTo(f)
        } catch (e: Exception) { }
    }

    private fun readFile(store: AudioPackStore, surah: Int): Map<Int, List<Seg>>? = try {
        val f = store.timingsFile(surah)
        if (!f.isFile) null else {
            val o = JSONObject(f.readText()); val out = HashMap<Int, List<Seg>>()
            o.keys().forEach { key -> val arr = o.getJSONArray(key); val l = ArrayList<Seg>(); for (i in 0 until arr.length()) { val a = arr.getJSONArray(i); l.add(Seg(a.getInt(0), a.getInt(1), a.getInt(2))) }; out[key.toInt()] = l }
            out
        }
    } catch (e: Exception) { null }

    /** The host's own copy first (ContentBackend, one file per reciter and surah), the Quran Foundation API as the net. */
    private fun fetchSurah(reciterId: Int, surah: Int): Map<Int, List<Seg>>? =
        hostSurah(reciterId, surah) ?: apiSurah(reciterId, surah)

    /**
     * The host file is the same response the API gives, so the same parser reads it. A 200 that carries nothing usable
     * (no verses, no segments anywhere, another reciter or surah, or a body that is not JSON) counts as a failure and the
     * API is asked instead: an empty file must never look like "this reciter has no timings".
     */
    private fun hostSurah(reciterId: Int, surah: Int): Map<Int, List<Seg>>? {
        if (!ContentBackend.enabled) return null
        return try {
            val c = ContentBackend.openConnection(ContentBackend.recitationUrl(reciterId, surah))
            c.connectTimeout = 15000; c.readTimeout = 30000; c.setRequestProperty("Accept", "application/json")
            if (c.responseCode != 200) null else {
                val o = JSONObject(c.inputStream.bufferedReader().use { it.readText() })
                if (o.optInt("reciter", -1) != reciterId || o.optInt("surah", -1) != surah) null else {
                    val m = parseVerses(o.getJSONArray("verses"))
                    if (m.isEmpty() || m.values.all { it.isEmpty() }) null else m
                }
            }
        } catch (e: Exception) { null }
    }

    private fun apiSurah(reciterId: Int, surah: Int): Map<Int, List<Seg>>? = try {
        val c = URI("https://api.quran.com/api/v4/verses/by_chapter/$surah?audio=$reciterId&per_page=300&fields=verse_key").toURL().openConnection() as HttpURLConnection
        c.connectTimeout = 15000; c.readTimeout = 30000; c.setRequestProperty("Accept", "application/json")
        if (c.responseCode != 200) null else parseVerses(JSONObject(c.inputStream.bufferedReader().use { it.readText() }).getJSONArray("verses")).ifEmpty { null }
    } catch (e: Exception) { null } // network failure is not cached

    /** Shared by the host file and the API response: verse_number -> one window per word (empty lists kept as they are). */
    private fun parseVerses(verses: JSONArray): Map<Int, List<Seg>> {
        val out = HashMap<Int, List<Seg>>()
        for (i in 0 until verses.length()) {
            val v = verses.getJSONObject(i); val seg = v.optJSONObject("audio")?.optJSONArray("segments") ?: continue
            val rows = ArrayList<IntArray>(seg.length())
            for (j in 0 until seg.length()) { val a = seg.getJSONArray(j); if (a.length() >= 4) rows.add(intArrayOf(a.getInt(0), a.getInt(1), a.getInt(2), a.getInt(3))) }
            out[v.getInt("verse_number")] = expand(rows)
        }
        return out
    }

    /**
     * v16: turns Quran.Foundation `[startWord0, endWordExclusive, startMs, endMs]` rows into one window per word
     * (1-based, in order). QF merges a word with the following pause into one row in a few ayahs; that window is
     * split evenly across the words it covers, and a word missing between two known windows takes the gap between
     * them. Only the reciter's own timings are used; nothing is estimated beyond a gap that the API left open.
     */
    fun expand(raw: List<IntArray>): List<Seg> {
        val rows = ArrayList<Seg>(raw.size)
        for (a in raw) {
            if (a.size < 4) continue
            val s = a[0]; val e = a[1]; val st = a[2]; val en = a[3]
            if (e <= s || en <= st) continue
            if (e - s == 1) { rows.add(Seg(s + 1, st, en)); continue }
            for (w in s until e) {
                val from = st + ((en - st).toLong() * (w - s) / (e - s)).toInt()
                val to = st + ((en - st).toLong() * (w - s + 1) / (e - s)).toInt()
                rows.add(Seg(w + 1, from, to))
            }
        }
        rows.sortBy { it.wordPos }
        val out = ArrayList<Seg>(rows.size)
        var prev: Seg? = null
        for (x in rows) {
            val p = prev
            if (p != null && x.wordPos <= p.wordPos) continue // repeated recitation: the first occurrence wins
            if (p == null) {
                if (x.wordPos > 1 && x.startMs > 0) {
                    for (w in 1 until x.wordPos) out.add(Seg(w, x.startMs * (w - 1) / (x.wordPos - 1), x.startMs * w / (x.wordPos - 1)))
                }
            } else if (x.wordPos > p.wordPos + 1 && x.startMs > p.endMs) {
                val n = x.wordPos - p.wordPos - 1
                val gap = x.startMs - p.endMs
                for (i in 1..n) out.add(Seg(p.wordPos + i, p.endMs + gap * (i - 1) / n, p.endMs + gap * i / n))
            }
            out.add(x); prev = x
        }
        return out
    }

    /** Word being recited at [posMs]: the last word that has started (it stays lit through short gaps); null before the first word. */
    fun wordAt(segs: List<Seg>, posMs: Int): Int? = segs.lastOrNull { it.startMs <= posMs }?.wordPos
}
