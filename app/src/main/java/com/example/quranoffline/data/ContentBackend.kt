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

    /** One reciter and surah: per-ayah audio URLs plus the per-word segments, in the same shape api.quran.com returns. */
    fun recitationUrl(reciter: Int, surah: Int) = "$baseUrl/recitation/$reciter/$surah.json"

    /**
     * The plain (imlaei) spelling of one surah, word by word, from the Quran Foundation Content API by way of our own
     * host. The app turns it into its own comparison forms on the device (RecognizerForms); nothing derived is served.
     *
     * Kept separate from [baseUrl] on purpose: the offline build carries its text and audio and has no content host,
     * but it may still fetch these words when a connection happens to exist.
     */
    @Volatile var formsBaseUrl: String = BuildConfig.FORMS_BASE_URL.trim().trimEnd('/')
    @Volatile var formsKey: String = BuildConfig.FORMS_KEY.trim()
    val formsEnabled: Boolean get() = formsBaseUrl.isNotEmpty()
    fun formsUrl(surah: Int) = "$formsBaseUrl/forms/$surah.json"

    /** Opens a forms URL with the forms access key. The host answers 403 without it once enforcement is on. */
    fun openFormsConnection(url: String): HttpURLConnection {
        val c = URI(url).toURL().openConnection() as HttpURLConnection
        if (formsKey.isNotEmpty()) c.setRequestProperty("x-tarteelak-key", formsKey)
        return c
    }

    /**
     * 1.0.3 archives: a full layout is 10 requests instead of 604, a full tafsir book 8 instead of 114.
     * The ranges are the same as TAFSIR_PACKS / MUSHAF_PACK_SIZE in backend/transform.mjs. The per-file URLs above stay in use for single surahs and as the fallback.
     */
    val TAFSIR_PACKS: List<IntRange> = listOf(1..5, 6..11, 12..20, 21..28, 29..39, 40..55, 56..80, 81..114)
    const val MUSHAF_PACK_SIZE = 61
    const val MUSHAF_PAGES = 604
    val MUSHAF_PACK_COUNT: Int get() = (MUSHAF_PAGES + MUSHAF_PACK_SIZE - 1) / MUSHAF_PACK_SIZE
    fun tafsirPackIndex(surah: Int): Int = TAFSIR_PACKS.indexOfFirst { surah in it } + 1
    fun tafsirPackUrl(book: Int, pack: Int) = "$baseUrl/tafsir/$book/pack/$pack.json"
    fun pageRange(pack: Int): IntRange = ((pack - 1) * MUSHAF_PACK_SIZE + 1)..minOf(pack * MUSHAF_PACK_SIZE, MUSHAF_PAGES)
    fun pagePackUrl(pack: Int) = "$baseUrl/mushaf/$MUSHAF_ID/pack/$pack.json"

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

    fun parseTafsirRows(body: String): List<TafsirRow> = parseTafsirRows(JSONObject(body).getJSONArray("rows"))

    fun parseTafsirRows(arr: org.json.JSONArray): List<TafsirRow> {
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

    /** A tafsir archive: surah -> rows. Throws unless it is the expected range and every surah of it is present, so a cut-off or wrong file never gets stored. */
    fun parseTafsirPack(body: String, pack: Int): Map<Int, List<TafsirRow>> {
        val range = TAFSIR_PACKS[pack - 1]
        val o = JSONObject(body)
        check(o.getInt("from") == range.first && o.getInt("to") == range.last) { "archive $pack is not the expected range" }
        val surahs = o.getJSONObject("surahs")
        return range.associateWith { s ->
            check(surahs.has(s.toString())) { "archive $pack misses surah $s" }
            parseTafsirRows(surahs.getJSONObject(s.toString()).getJSONArray("rows")).filter { it.surah == s }
        }
    }

    /** A layout archive: the pages of [pack], in order. Throws unless every page of the range is present. */
    fun parsePagePack(body: String, pack: Int): List<QcPage> {
        val range = pageRange(pack)
        val o = JSONObject(body)
        check(o.getInt("from") == range.first && o.getInt("to") == range.last) { "layout archive $pack is not the expected range" }
        val arr = o.getJSONArray("pages")
        check(arr.length() == range.count()) { "layout archive $pack has ${arr.length()} pages, expected ${range.count()}" }
        return (0 until arr.length()).map { i -> parsePage(arr.getJSONObject(i)).also { check(it.page == range.first + i) { "layout archive $pack: page out of order" } } }
    }

    fun parsePage(body: String): QcPage = parsePage(JSONObject(body))

    fun parsePage(o: JSONObject): QcPage {
        val verses = o.getJSONArray("verses")
        return QcPage(o.getInt("page"), (0 until verses.length()).map { i ->
            val v = verses.getJSONObject(i)
            val key = v.getString("key")
            val w = v.getJSONArray("words")
            QcVerse(key.substringBefore(':').toInt(), key.substringAfter(':').toInt(), (0 until w.length()).map { j -> val a = w.getJSONArray(j); QcWord(a.getInt(0), a.getInt(1) == 1) })
        })
    }
}
