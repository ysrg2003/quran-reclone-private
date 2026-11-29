package com.example.quranoffline.data

import android.content.Context
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.createFontFamilyResolver
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.sp
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.yield

/**
 * v25.31 (user 34522796 + 34530625): ONCE EVER (first run, or when the screen width/font config really changes) a background pass measures every ayah line of the whole Quran on this
 * phone (same text, font and size as the line view, via Compose's own TextMeasurer) and saves the result in ONE file in the app's private storage. Later launches read that one file once into memory; pages read memory only; nothing is computed, loaded or corrected per page.
 * The fit formula is the v25.15 one (fitFor), unchanged.
 */
object LineFitCache {
    data class Fit(val m: Float, val sx: Float, val space: Float, val boost: Float)

    /** true once the table for the current width/config is complete. Lines stay invisible until then (never shown unfitted). */
    val ready = mutableStateOf(false)
    /** 0..1 while the startup pass runs, else null. */
    val progress = mutableStateOf<Float?>(null)

    private val table = ConcurrentHashMap<String, Fit>()
    @Volatile private var tableCfg: String? = null
    @Volatile private var tableWidth = 0
    private val running = AtomicBoolean(false)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)


    private val loaded = AtomicBoolean(false)
    private fun file(c: Context) = File(c.filesDir, "linefit3.txt")

    /** One single read of the saved table into memory, once per process. Does nothing when there is no saved table. */
    fun loadSaved(context: Context) {
        if (!loaded.compareAndSet(false, true)) return
        try {
            val f = file(context.applicationContext); if (!f.isFile) return
            val m = HashMap<String, Fit>(8192); var cfg: String? = null; var w = 0
            f.bufferedReader().use { r ->
                val h = r.readLine()?.split(' ') ?: return
                if (h.size != 2) return
                cfg = h[0]; w = h[1].toInt()
                r.forEachLine { l -> val p = l.split(' '); if (p.size == 5) m[p[0]] = Fit(p[1].toFloat(), p[2].toFloat(), p[3].toFloat(), p[4].toFloat()) }
            }
            if (m.isEmpty() || w <= 0) return
            table.putAll(m); tableCfg = cfg; tableWidth = w; ready.value = true
        } catch (e: Exception) { android.util.Log.w("LineFit", "saved table unreadable: $e") }
    }

    private fun save(context: Context, cfg: String, w: Int, t: Map<String, Fit>) {
        try {
            val f = file(context); val tmp = File(f.parentFile, "linefit3.tmp")
            tmp.bufferedWriter().use { o -> o.write("$cfg $w\n"); t.forEach { (k, v) -> o.write("$k ${v.m} ${v.sx} ${v.space} ${v.boost}\n") } }
            tmp.renameTo(f)
        } catch (e: Exception) { }
    }

    fun cfgKey(density: Float, fontScale: Float, textScale: Float) = "fit4-d${(density * 100).toInt()}-f${(fontScale * 100).toInt()}-s${(textScale * 1000).toInt()}"

    /** Full key: everything the fit depends on (line width, density, font scale, the scale the line is drawn at, the text). */
    fun fitKey(widthPx: Int, density: Float, fontScale: Float, drawScale: Float, text: String) =
        "$widthPx|${(density * 100).toInt()}|${(fontScale * 100).toInt()}|${Math.round(drawScale * 10000)}|${text.length}:${text.hashCode()}"

    /** Memory lookup (filled by the one-time pass, by the saved file, or by [initialFit] memoising). */
    fun peek(key: String): Fit? = table[key]
    fun remember(key: String, fit: Fit) { table[key] = fit }

    /**
     * The fit a line gets BEFORE its first frame: the table value if there is one, otherwise computed right now from [natural]
     * (measured with the same measurer) with the same formula, and memoised. The line view applies no later correction, so this is the final value.
     */
    fun initialFit(key: String, widthPx: Int, nSpaces: Int, density: Float, natural: () -> Float): Fit? {
        table[key]?.let { return it }
        val n = natural()
        if (n <= 0f || widthPx <= 0) return null
        return fitFor(n, widthPx.toFloat(), nSpaces, density).also { table[key] = it }
    }

    /** A new pass is needed when nothing is built yet, the config changed, or the width moved by more than 2% (min 6 px). Jitter of a few px never re-runs it. */
    fun needsPass(readyCfg: String?, readyW: Int, cfg: String, widthPx: Int): Boolean {
        if (readyCfg != cfg || readyW <= 0) return true
        return kotlin.math.abs(widthPx - readyW) > maxOf(6, readyW / 50)
    }

    /** Memory only. Null until the pass has finished (or for a line the pass did not cover). */
    
    fun fitFor(natural: Float, widthPx: Float, nSpaces: Int, density: Float): Fit {
        val boost = (widthPx / density / 368f).coerceIn(0.7f, 1.9f)
        val total = widthPx / (natural * boost)
        val sx = total.coerceIn(0.92f, 1.12f)
        val fs = if (total < 0.92f) total / 0.92f else 1f
        val m = boost * fs
        val extra = if (total > 1.12f && nSpaces > 0 && total <= 1.8f) (widthPx / 1.12f - natural * m) / nSpaces else 0f
        return Fit(m, sx, extra, boost)
    }

    /**
     * v25.33: called once at app launch from the ViewModel, whatever section opens (Juz, surah, search, bookmark, last position).
     * Uses the width saved by an earlier run, else an estimate from the screen; the first real line width then corrects it silently if it differs.
     * Lines never wait for this: each one is fitted before its first frame anyway.
     */
    fun startAtLaunch(context: Context, layout: WordReferenceLayout?, density: Float, fontScale: Float, userTextScale: Float, screenWidthPx: Int) {
        loadSaved(context)
        val w = if (tableWidth > 0) tableWidth else (screenWidthPx * 0.96f).toInt()
        android.util.Log.i("LineFit", "launch pass: width=$w saved=${tableWidth > 0}")
        ensure(context, layout, w, density, fontScale, userTextScale)
    }

    /** Called with the real line width (from a line's layout). Starts the single startup pass; later calls only start a new one if the screen config really changed. */
    fun ensure(context: Context, layout: WordReferenceLayout?, widthPx: Int, density: Float, fontScale: Float, textScale: Float) {
        if (layout == null || widthPx <= 0) return
        val cfg = cfgKey(density, fontScale, textScale)
        if (!needsPass(tableCfg, tableWidth, cfg, widthPx)) { if (!ready.value && !running.get()) ready.value = true; return }
        if (!running.compareAndSet(false, true)) return
        ready.value = false
        progress.value = 0f
        val app = context.applicationContext
        scope.launch {
            try {
                val tm = TextMeasurer(createFontFamilyResolver(app), Density(density, fontScale), LayoutDirection.Rtl)
                val fresh = ConcurrentHashMap<String, Fit>()
                val pages = layout.pages
                var done = 0
                pages.forEach { pg ->
                    if (pg.page > 2) {
                        val ayahLines = pg.lines.filter { it.type == "ayah" }
                        // same per-page scale as MainActivity: the page's widest lines are fitted to the width, times the user's text scale
                        val widest = ayahLines.sortedByDescending { it.text.length }.take(3).maxOfOrNull { l ->
                            tm.measure(AnnotatedString(l.text), TextStyle(fontFamily = com.example.quranoffline.WordReferenceFontFamily, fontSize = 22.sp), softWrap = false, maxLines = 1).size.width
                        } ?: 0
                        val pageFit = if (widest <= 0) 1f else (widthPx.toFloat() / widest * 0.97f).coerceIn(0.4f, 2.2f)
                        val style = TextStyle(fontFamily = com.example.quranoffline.WordReferenceFontFamily, fontSize = (22f * pageFit * textScale).sp)
                        ayahLines.forEach { line ->
                            val r = tm.measure(AnnotatedString(line.displayText()), style, softWrap = false, maxLines = 1)
                            val natural = r.getLineRight(0) - r.getLineLeft(0)
                            if (natural > 0f) fresh[fitKey(widthPx, density, fontScale, pageFit * textScale, line.text)] = fitFor(natural, widthPx.toFloat(), line.text.count { it == ' ' }, density)
                        }
                    }
                    done++
                    if (done % 8 == 0) progress.value = done.toFloat() / pages.size
                    yield()
                }
                table.putAll(fresh)
                tableCfg = cfg; tableWidth = widthPx
                save(app, cfg, widthPx, fresh)
                ready.value = true
            } catch (e: Exception) {
                android.util.Log.w("LineFit", "startup pass failed: $e")
                ready.value = true // never block reading; lines then fit live from their own layout
            } finally { progress.value = null; running.set(false) }
        }
    }
}
