package com.example.quranoffline.data

import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URI
import org.json.JSONArray
import org.json.JSONObject

/** Downloads one surah of ayah audio into [AudioPackStore]. Resumes partial files, honors 429/Retry-After. */
class AudioDownloader(
    private val store: AudioPackStore,
    private val reciterId: Int = Reciters.DEFAULT_ID,
    private val networkAllowed: () -> Boolean,
    private val sleeper: (Long) -> Unit = { Thread.sleep(it) },
    private val open: (String) -> HttpURLConnection = { (URI(it).toURL().openConnection() as HttpURLConnection) },
) {
    sealed class Result {
        data class Done(val files: Int, val bytes: Long) : Result()
        object Cancelled : Result()
        data class Failed(val reason: String) : Result()
    }

    /** @param cancelled polled between chunks; true means pause (the .part file is kept for resume). */
    fun downloadSurah(surah: Int, ayahCount: Int, cancelled: () -> Boolean, progress: (done: Int, total: Int) -> Unit): Result {
        require(surah in 1..114)
        store.ensureDir()
        val urls = try { listUrls(surah) } catch (e: Exception) { return Result.Failed("تعذر جلب قائمة الصوت: ${e.message}") }
        var bytes = 0L
        var done = 0
        for (a in 1..ayahCount) {
            if (cancelled()) return Result.Cancelled
            if (!networkAllowed()) return Result.Failed("الشبكة غير متاحة أو الوضع Wi-Fi فقط مفعّل")
            val url = urls[a] ?: return Result.Failed("لا يوجد رابط للآية $a")
            if (store.localAyah(surah, a) == null) {
                val r = try { fetch(url, store.part(surah, a), store.file(surah, a), cancelled) } catch (e: Throwable) { Result.Failed("خطأ: ${e.message ?: e.javaClass.simpleName}") }
                if (r is Result.Cancelled || r is Result.Failed) return r
            }
            bytes += store.file(surah, a).length(); done++; progress(done, ayahCount)
        }
        runCatching { WordTimingRepository.saveForDownload(store, reciterId, surah) } // v25.11: word timings are stored with the audio (best effort)
        return Result.Done(done, bytes)
    }

    fun listUrls(surah: Int): Map<Int, String> {
        hostUrls(surah)?.let { return it }
        val c = open("${QuranComAudio.API}/recitations/$reciterId/by_chapter/$surah?per_page=300")
        try {
            c.connectTimeout = 15000; c.readTimeout = 30000; c.setRequestProperty("Accept", "application/json")
            check(c.responseCode == 200) { "HTTP ${c.responseCode}" }
            val rows = JSONObject(c.inputStream.bufferedReader().use { it.readText() }).getJSONArray("audio_files")
            val out = HashMap<Int, String>()
            for (i in 0 until rows.length()) {
                val r = rows.getJSONObject(i)
                val key = r.getString("verse_key").split(":")
                require(key[0].toInt() == surah)
                out[key[1].toInt()] = QuranComAudio.media(r.getString("url"), "https://verses.quran.com/")
            }
            return out
        } finally { c.disconnect() }
    }

    /**
     * The host's own copy of the same per-surah list. Null when the host is off, or when its file carries nothing usable
     * (no rows, a row without a URL, another reciter or surah, or a body that is not JSON), so the API list is used instead
     * and a half-empty file can never fail a download with "no link for ayah N".
     */
    private fun hostUrls(surah: Int): Map<Int, String>? {
        if (!ContentBackend.enabled) return null
        return try {
            val c = ContentBackend.openConnection(ContentBackend.recitationUrl(reciterId, surah))
            c.connectTimeout = 15000; c.readTimeout = 30000; c.setRequestProperty("Accept", "application/json")
            try {
                if (c.responseCode != 200) null else {
                    val o = JSONObject(c.inputStream.bufferedReader().use { it.readText() })
                    if (o.optInt("reciter", -1) != reciterId || o.optInt("surah", -1) != surah) null else {
                        val rows = o.getJSONArray("audio_files")
                        val out = HashMap<Int, String>()
                        var bad = false
                        for (i in 0 until rows.length()) {
                            val r = rows.getJSONObject(i)
                            val key = r.optString("verse_key", "").split(":")
                            val url = r.optString("url", "")
                            val a = if (key.size == 2 && key[0].toIntOrNull() == surah) key[1].toIntOrNull() else null
                            if (a == null || a < 1 || url.isBlank()) { bad = true; break }
                            out[a] = QuranComAudio.media(url, "https://verses.quran.com/")
                        }
                        if (bad || out.isEmpty()) null else out
                    }
                }
            } finally { c.disconnect() }
        } catch (e: Exception) { null }
    }

    /** Content-Length of one remote file, or null when unavailable. */
    fun contentLength(url: String): Long? {
        val c = open(url)
        return try { c.requestMethod = "HEAD"; c.connectTimeout = 15000; c.readTimeout = 20000; if (c.responseCode == 200) c.getHeaderField("Content-Length")?.toLongOrNull() else null } catch (e: Exception) { null } finally { c.disconnect() }
    }

    internal fun fetch(url: String, part: File, dest: File, cancelled: () -> Boolean): Result {
        var attempts = 0
        while (true) {
            val have = if (part.isFile) part.length() else 0L
            val c = try { open(url) } catch (e: Exception) { if (++attempts > 3) return Result.Failed("تعذر فتح الاتصال: ${e.message ?: e.javaClass.simpleName}"); continue }
            try {
                c.connectTimeout = 15000; c.readTimeout = 30000
                if (have > 0) c.setRequestProperty("Range", "bytes=$have-")
                val code = c.responseCode
                when {
                    code == 429 || code == 503 -> {
                        if (++attempts > 5) return Result.Failed("الخادم يطلب الانتظار (HTTP $code)")
                        val wait = (c.getHeaderField("Retry-After")?.trim()?.toLongOrNull() ?: (2L shl attempts)).coerceIn(1, 120)
                        sleeper(wait * 1000); continue
                    }
                    code == 416 -> { part.delete(); if (++attempts > 2) return Result.Failed("HTTP 416"); continue }
                    code != 200 && code != 206 -> return Result.Failed("HTTP $code")
                }
                val append = code == 206 && have > 0
                if (!append && part.exists()) part.delete()
                val expected = c.getHeaderField("Content-Length")?.toLongOrNull()?.let { if (append) it + have else it }
                FileOutputStream(part, append).use { out ->
                    c.inputStream.use { input ->
                        val buf = ByteArray(16 * 1024)
                        while (true) {
                            if (cancelled()) return Result.Cancelled
                            val n = input.read(buf); if (n < 0) break
                            out.write(buf, 0, n)
                        }
                    }
                }
                if (expected != null && part.length() != expected) {
                    if (++attempts > 3) return Result.Failed("حجم الملف غير مطابق")
                    continue
                }
                if (!part.renameTo(dest)) return Result.Failed("تعذر حفظ الملف")
                return Result.Done(1, dest.length())
            } catch (e: Exception) {
                if (++attempts > 3) return Result.Failed("انقطع الاتصال: ${e.message ?: e.javaClass.simpleName}")
            } finally { c.disconnect() }
        }
    }
}
