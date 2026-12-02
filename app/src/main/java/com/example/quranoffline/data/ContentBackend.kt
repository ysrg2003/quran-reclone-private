package com.example.quranoffline.data

import com.example.quranoffline.BuildConfig
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URI

/**
 * The owner's own content host. It serves files built from Quran Foundation Content Sync (see backend/qf-sync).
 * When it is configured, offline tafsir and the downloaded mushaf layout come from here and never from the regular API.
 */
object ContentBackend {
    const val MUSHAF_ID = 2
    @Volatile var baseUrl: String = BuildConfig.CONTENT_BASE_URL.trim().trimEnd('/')
    val enabled: Boolean get() = baseUrl.isNotEmpty()
    fun tafsirUrl(book: Int, surah: Int) = "$baseUrl/tafsir/$book/$surah.json"
    fun pageUrl(page: Int) = "$baseUrl/mushaf/$MUSHAF_ID/$page.json"

    /** Access key for the host, empty when this build was made without one. Never shown or logged. */
    @Volatile var key: String = BuildConfig.CONTENT_KEY.trim()

    /** Opens a host URL with the access key attached. The host answers 403 without it once enforcement is on. */
    fun openConnection(url: String): HttpURLConnection {
        val c = URI(url).toURL().openConnection() as HttpURLConnection
        if (key.isNotEmpty()) c.setRequestProperty("x-tarteelak-key", key)
        return c
    }

    /** One tafsir row of the backend file: a text that covers ayahs [from]..[to] of one surah. */
    data class TafsirRow(val surah: Int, val from: Int, val to: Int, val text: String)

    fun parseTafsirRows(body: String): List<TafsirRow> {
        val arr = JSONObject(body).getJSONArray("rows")
        return (0 until arr.length()).mapNotNull { i ->
            val o = arr.getJSONObject(i)
            val f = o.getString("from").split(':'); val t = o.getString("to").split(':')
            val text = o.optString("text", "")
            if (f.size != 2 || t.size != 2 || f[0] != t[0] || text.isBlank()) null
            else TafsirRow(f[0].toInt(), f[1].toInt(), t[1].toInt(), text)
        }
    }

    /** Cache file contents in the same shape the Reading page already parses, one file per ayah of the row. */
    fun rowToCacheFiles(row: TafsirRow): Map<Int, String> {
        val verses = JSONObject().also { v -> for (a in row.from..row.to) v.put("${row.surah}:$a", JSONObject()) }
        val content = JSONObject().put("tafsir", JSONObject().put("verses", verses).put("text", row.text)).toString()
        return (row.from..row.to).associateWith { content }
    }

    fun parsePage(body: String): QcPage {
        val o = JSONObject(body)
        val verses = o.getJSONArray("verses")
        return QcPage(o.getInt("page"), (0 until verses.length()).map { i ->
            val v = verses.getJSONObject(i)
            val key = v.getString("key")
            val w = v.getJSONArray("words")
            QcVerse(key.substringBefore(':').toInt(), key.substringAfter(':').toInt(), (0 until w.length()).map { j -> val a = w.getJSONArray(j); QcWord(a.getInt(0), a.getInt(1) == 1) })
        })
    }
}
