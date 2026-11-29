package com.example.quranoffline.data

import android.content.Context
import android.graphics.Paint
import android.graphics.Typeface
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.yield

/**
 * v25.15: fitted size of every Mushaf line, computed once per (line width, density, font scale, mushaf text scale, font version)
 * in the background, kept in memory and on disk, so a page shows already fitted. The line view still checks the real layout and
 * corrects a line only when it is clearly off.
 */
object LineFitCache {
    data class Fit(val m: Float, val sx: Float, val space: Float, val boost: Float)

    private const val FONT_VERSION = "kfgqpc-uthmanic-v20"
    private const val ALGO = "fit1"
    private val mem = ConcurrentHashMap<String, ConcurrentHashMap<String, Fit>>()
    /** v25.25: null when idle or finished; otherwise the one-time preparation progress 0..1 (all pages are fitted once, then reused). */
    val prepProgress = androidx.compose.runtime.mutableStateOf<Float?>(null)
    private val complete = ConcurrentHashMap.newKeySet<String>()
    private val started = ConcurrentHashMap.newKeySet<String>()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    /** Last measured line width in px, so the next page opens with the right key straight away. Persisted. */
    @Volatile var lastWidthPx: Int = 0

    fun key(widthPx: Int, density: Float, fontScale: Float, textScale: Float) =
        "$ALGO-$FONT_VERSION-w$widthPx-d${(density * 100).toInt()}-f${(fontScale * 100).toInt()}-s${(textScale * 1000).toInt()}"

    fun lineKey(text: String) = "${text.length}:${text.hashCode()}"

    fun lookup(context: Context, density: Float, fontScale: Float, textScale: Float, text: String): Fit? {
        if (lastWidthPx == 0) lastWidthPx = context.getSharedPreferences("line_fit", Context.MODE_PRIVATE).getInt("lastWidthPx", 0)
        if (lastWidthPx == 0) return null
        val k = key(lastWidthPx, density, fontScale, textScale)
        val m = loadDisk(context, k) ?: mem[k] ?: return null
        return m[lineKey(text)]
    }

    fun put(key: String, text: String, fit: Fit) { mem.getOrPut(key) { ConcurrentHashMap() }[lineKey(text)] = fit }

    /** v25.25 (user 33822247, option b): stretch very short lines (natural width under about 55% of the row, e.g. last lines of surah ends) to the full width by widening spaces. Set false to go back to option (a): leave them short. */
    const val FORCE_STRETCH_SHORT_LINES = true

    fun fitFor(natural: Float, widthPx: Float, nSpaces: Int, density: Float): Fit {
        val boost = (widthPx / density / 368f).coerceIn(0.7f, 1.9f)
        val total = widthPx / (natural * boost)
        val sx = total.coerceIn(0.92f, 1.12f)
        val fs = if (total < 0.92f) total / 0.92f else 1f
        val m = boost * fs
        val extra = if (total > 1.12f && nSpaces > 0 && (FORCE_STRETCH_SHORT_LINES || total <= 1.8f)) (widthPx / 1.12f - natural * m) / nSpaces else 0f
        return Fit(m, sx, extra, boost)
    }

    /** v25.22: at app start, once the layout is loaded, precompute every page with the width saved from the last run (no need to wait for the first rendered line). */
    fun warmFromSaved(context: Context, layout: WordReferenceLayout?, currentPage: Int, density: Float, fontScale: Float, textScale: Float) {
        val w = context.applicationContext.getSharedPreferences("line_fit", Context.MODE_PRIVATE).getInt("lastWidthPx", 0)
        if (w > 0) ensure(context, layout, currentPage, w, density, fontScale, textScale)
    }

    /** Called when the real line width is known. Starts one background precompute per key; nearby pages first. */
    fun ensure(context: Context, layout: WordReferenceLayout?, currentPage: Int, widthPx: Int, density: Float, fontScale: Float, textScale: Float) {
        if (layout == null || widthPx <= 0) return
        val app = context.applicationContext
        if (lastWidthPx != widthPx) { lastWidthPx = widthPx; app.getSharedPreferences("line_fit", Context.MODE_PRIVATE).edit().putInt("lastWidthPx", widthPx).apply() }
        val k = key(widthPx, density, fontScale, textScale)
        if (k in complete) return
        if (loadDisk(app, k) != null) return
        if (!started.add(k)) return
        scope.launch {
            try {
                val tf = androidx.core.content.res.ResourcesCompat.getFont(app, com.example.quranoffline.R.font.kfgqpc_hafs_uthmanic_script) ?: Typeface.DEFAULT
                val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = tf; textSize = 22f * textScale * density * fontScale }
                val table = mem.getOrPut(k) { ConcurrentHashMap() }
                prepProgress.value = 0f
                val ordered = layout.pages.sortedBy { kotlin.math.abs(it.page - currentPage) }
                var doneCount = 0
                ordered.forEach { pg ->
                    if (pg.page > 2) pg.lines.forEach { line ->
                        if (line.type == "ayah") {
                            val shown = line.displayText()
                            val natural = paint.measureText(shown)
                            if (natural > 0f) table[lineKey(line.text)] = fitFor(natural, widthPx.toFloat(), line.text.count { it == ' ' }, density)
                        }
                    }
                    doneCount++
                    if (doneCount % 8 == 0) prepProgress.value = doneCount.toFloat() / ordered.size
                    yield()
                }
                saveDisk(app, k, table)
                complete.add(k)
            } finally { prepProgress.value = null; started.remove(k) }
        }
    }

    private fun dir(c: Context) = File(c.filesDir, "linefit")

    private fun loadDisk(c: Context, k: String): ConcurrentHashMap<String, Fit>? {
        if (k in complete) return mem[k]
        return try {
            val f = File(dir(c), "$k.txt"); if (!f.isFile) return null
            val m = ConcurrentHashMap<String, Fit>()
            f.forEachLine { l -> val p = l.split(' '); if (p.size == 5) m[p[0]] = Fit(p[1].toFloat(), p[2].toFloat(), p[3].toFloat(), p[4].toFloat()) }
            if (m.isEmpty()) null else { mem.getOrPut(k) { ConcurrentHashMap() }.putAll(m); complete.add(k); mem[k] }
        } catch (e: Exception) { null }
    }

    private fun saveDisk(c: Context, k: String, t: Map<String, Fit>) {
        try {
            val d = dir(c); d.mkdirs()
            val tmp = File(d, "$k.tmp")
            tmp.bufferedWriter().use { w -> t.forEach { (lk, f) -> w.write("$lk ${f.m} ${f.sx} ${f.space} ${f.boost}\n") } }
            tmp.renameTo(File(d, "$k.txt"))
            d.listFiles { x -> x.name.endsWith(".txt") }?.sortedByDescending { it.lastModified() }?.drop(6)?.forEach { it.delete() } // keep the 6 newest widths
        } catch (e: Exception) { }
    }
}
