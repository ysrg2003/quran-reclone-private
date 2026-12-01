package com.example.quranoffline.data

import android.content.Context
import org.json.JSONObject

/**
 * v19: real download sizes measured once off-device (HEAD Content-Length per file on provider hosts, counted bytes on the owner's host)
 * and shipped in assets/measured_sizes.json, so no phone has to measure anything before a download.
 * A value of null means "not in the table": the UI then says so and never shows a made-up number.
 */
object MeasuredSizes {
    @Volatile private var root: JSONObject? = null
    @Volatile private var loaded = false

    private fun data(ctx: Context): JSONObject? {
        if (!loaded) synchronized(this) {
            if (!loaded) {
                root = runCatching { ctx.applicationContext.assets.open("measured_sizes.json").bufferedReader().use { JSONObject(it.readText()) } }.getOrNull()
                loaded = true
            }
        }
        return root
    }

    private fun arr(ctx: Context, group: String, key: String, surah: Int): Long? {
        val a = data(ctx)?.optJSONObject(group)?.optJSONArray(key) ?: return null
        if (surah < 1 || surah > a.length()) return null
        val v = a.optLong(surah - 1, -1L)
        return if (v >= 0) v else null
    }

    /** Ayah audio bytes of one surah for a reciter (Husary Murattal also has its own older table). */
    fun ayah(ctx: Context, reciter: Int, surah: Int): Long? = arr(ctx, "ayah", reciter.toString(), surah)
    fun ayahTotal(ctx: Context, reciter: Int): Long? {
        var t = 0L
        for (s in 1..114) t += ayah(ctx, reciter, s) ?: return null
        return t
    }
    fun word(ctx: Context, surah: Int): Long? = arr(ctx, "word", "all", surah)
    fun wordTotal(ctx: Context): Long? {
        var t = 0L
        for (s in 1..114) t += word(ctx, s) ?: return null
        return t
    }
    /** Tafsir file sizes: network transfer (the owner's host JSON) and what the files take on the device. */
    fun tafsirNet(ctx: Context, book: Int, surah: Int): Long? = arr(ctx, "tafsirNet", book.toString(), surah)
    fun tafsirDisk(ctx: Context, book: Int, surah: Int): Long? = arr(ctx, "tafsirDisk", book.toString(), surah)
    fun tafsirNetTotal(ctx: Context, book: Int): Long? { var t = 0L; for (s in 1..114) t += tafsirNet(ctx, book, s) ?: return null; return t }
    fun tafsirDiskTotal(ctx: Context, book: Int): Long? { var t = 0L; for (s in 1..114) t += tafsirDisk(ctx, book, s) ?: return null; return t }
    fun pagesBytes(ctx: Context): Long? = data(ctx)?.optLong("pagesBytes", -1L)?.takeIf { it >= 0 }
    fun measuredAt(ctx: Context): String = data(ctx)?.optString("measuredAt", "") ?: ""
}
