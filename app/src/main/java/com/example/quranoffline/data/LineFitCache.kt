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
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default + kotlinx.coroutines.CoroutineExceptionHandler { _, t -> try { android.util.Log.w("LineFit", "pass crashed (contained): $t") } catch (x: Throwable) { } })


    private val loaded = AtomicBoolean(false)
    private const val MAX_FILE_BYTES = 8L * 1024 * 1024
    private const val MAX_ENTRIES = 60000
    private fun safeLog(m: String) { try { android.util.Log.w("LineFit", m) } catch (t: Throwable) { } }
    private fun tableFile(d: File) = File(d, "linefit3.txt")
    private fun markerFile(d: File) = File(d, "linefit3.running")
    private fun offFile(d: File) = File(d, "linefit3.off")
    /** v25.34: true when an earlier pass died mid-way (crash/kill) or failed; the background pass never runs again, lines are still fitted before their first frame. */
    @Volatile private var passDisabled = false

    /** One single read of the saved table into memory, once per process. Any failure (corrupt, truncated, empty, too big) deletes the file and continues. */
    fun loadSaved(context: Context) { try { loadFrom(context.applicationContext.filesDir) } catch (t: Throwable) { safeLog("loadSaved failed: $t") } }

    internal fun loadFrom(dir: File) {
        if (!loaded.compareAndSet(false, true)) return
        try {
            if (offFile(dir).exists()) { passDisabled = true }
            if (markerFile(dir).exists()) { // the last pass never finished (crash or kill)
                val n = try { markerFile(dir).readText().trim().toInt() } catch (t: Throwable) { 99 }
                if (n >= 2) { // twice in a row: stop trying, never run the pass again; lines are still fitted before their first frame
                    passDisabled = true; try { offFile(dir).createNewFile() } catch (t: Throwable) { }
                    markerFile(dir).delete(); tableFile(dir).delete(); safeLog("previous passes did not finish: background pass disabled"); return
                }
            }
            val f = tableFile(dir); if (!f.isFile) return
            if (f.length() > MAX_FILE_BYTES || f.length() == 0L) { f.delete(); return }
            val m = HashMap<String, Fit>(8192); var cfg: String? = null; var w = 0
            var bad = false
            f.bufferedReader().use { r ->
                val h = r.readLine()?.split(' ')
                if (h == null || h.size != 2) { bad = true; return@use }
                cfg = h[0]; w = h[1].toInt()
                var n = 0
                while (true) {
                    val l = r.readLine() ?: break
                    val p = l.split(' ')
                    if (p.size != 5) { bad = true; break }
                    val fit = Fit(p[1].toFloat(), p[2].toFloat(), p[3].toFloat(), p[4].toFloat())
                    if (!(fit.m > 0f && fit.sx > 0f && fit.boost > 0f && fit.m.isFinite() && fit.sx.isFinite() && fit.space.isFinite() && fit.boost.isFinite())) { bad = true; break }
                    m[p[0]] = fit
                    if (++n > MAX_ENTRIES) { bad = true; break }
                }
            }
            if (bad || m.isEmpty() || w <= 0) { f.delete(); safeLog("saved table invalid: deleted"); return }
            table.putAll(m); tableCfg = cfg; tableWidth = w; ready.value = true
        } catch (t: Throwable) {
            safeLog("saved table unreadable: $t")
            try { tableFile(dir).delete() } catch (x: Throwable) { }
            table.clear(); tableCfg = null; tableWidth = 0
        }
    }

    /** Atomic: written to a temp file, then renamed over the real one. */
    internal fun saveTo(dir: File, cfg: String, w: Int, t: Map<String, Fit>) {
        try {
            dir.mkdirs()
            val tmp = File(dir, "linefit3.tmp")
            tmp.bufferedWriter().use { o -> o.write("$cfg $w\n"); t.forEach { (k, v) -> o.write("$k ${v.m} ${v.sx} ${v.space} ${v.boost}\n") } }
            val f = tableFile(dir)
            if (!tmp.renameTo(f)) { f.delete(); if (!tmp.renameTo(f)) tmp.delete() }
        } catch (t2: Throwable) { safeLog("save failed: $t2") }
    }

    /** test hook */
    internal fun resetForTest() { loaded.set(false); table.clear(); tableCfg = null; tableWidth = 0; passDisabled = false; ready.value = false }
    internal fun tableSize() = table.size
    internal fun isPassDisabled() = passDisabled

    fun cfgKey(density: Float, fontScale: Float, textScale: Float) = "fit8-d${(density * 100).toInt()}-f${(fontScale * 100).toInt()}-s${(textScale * 1000).toInt()}"

    /** Full key: everything the fit depends on (line width, density, font scale, the scale the line is drawn at, the text). */
    fun fitKey(widthPx: Int, density: Float, fontScale: Float, drawScale: Float, text: String) =
        "v8|$widthPx|${(density * 100).toInt()}|${(fontScale * 100).toInt()}|${Math.round(drawScale * 10000)}|${text.length}:${text.hashCode()}"

    /** Memory lookup (filled by the one-time pass, by the saved file, or by [initialFit] memoising). */
    fun peek(key: String): Fit? = table[key]
    fun remember(key: String, fit: Fit) { table[key] = fit }

    private val verifiedKeys: MutableSet<String> = ConcurrentHashMap.newKeySet()

    /** Final ink width of a fit (what is drawn), given the ink of the plain line at the fit's font size. */
    fun inkWidth(inkAtFontSize: Float, f: Fit, nSpaces: Int): Float = (inkAtFontSize + f.space * nSpaces) * f.sx

    /**
     * v25.40: containment. The fit is extrapolated from one measurement; here the line is measured again at its FINAL font size and, if the drawn ink would exceed the row (minus 2 px),
     * only the horizontal stretch is reduced so it fits. Runs before the first frame (never after). A fit is verified once per key.
     */
    fun contain(key: String, f: Fit, widthPx: Int, nSpaces: Int, inkAt: (Float) -> Float): Fit {
        if (!verifiedKeys.add(key)) return table[key] ?: f
        val ink0 = try { inkAt(f.m) } catch (t: Throwable) { 0f }
        val limit = widthPx - 2f
        if (ink0 <= 0f || limit <= 0f) return f
        val total = inkWidth(ink0, f, nSpaces)
        if (total <= limit) return f
        val g = f.copy(sx = f.sx * limit / total)
        table[key] = g
        return g
    }

    /**
     * The fit a line gets BEFORE its first frame: the table value if there is one, otherwise computed right now from [natural]
     * (measured with the same measurer) with the same formula, and memoised. The line view applies no later correction, so this is the final value.
     */
    fun initialFit(key: String, widthPx: Int, nSpaces: Int, density: Float, natural: () -> Float): Fit? {
        table[key]?.let { return it }
        val n = natural()
        if (n <= 0f || widthPx <= 0) return null
        return fitFor(n, widthPx.toFloat(), nSpaces, density).also { if (table.size > MAX_ENTRIES) table.clear(); table[key] = it }
    }

    /** A new pass is needed when nothing is built yet, the config changed, or the width moved by more than 2% (min 6 px). Jitter of a few px never re-runs it. */
    fun needsPass(readyCfg: String?, readyW: Int, cfg: String, widthPx: Int): Boolean {
        if (readyCfg != cfg || readyW <= 0) return true
        return kotlin.math.abs(widthPx - readyW) > maxOf(6, readyW / 50)
    }

    /** Memory only. Null until the pass has finished (or for a line the pass did not cover). */
    
    /**
     * v25.41 (user 36226467/68/72, from his mushaf photos): the ONLY centred lines. Each is the end line of one ayah, alone on its line
     * (checked against the bundled layout: page:line = 602:5, 602:15, 603:10, 604:9, 604:14, 604:15).
     * Key "surah:ayah" of the ayah that ends on that line. To change the set, edit this list only.
     */
    val CENTERED_LINE_AYAHS: Set<String> = setOf(
        "106:4",  // Quraysh, last line
        "108:3",  // Al-Kawthar, last line
        "110:3",  // An-Nasr, last line
        "113:5",  // Al-Falaq, last line
        "114:5",  // An-Nas, second to last line
        "114:6",  // An-Nas, last line
        "1:1",    // v25.53 (user 38423534): Al-Fatiha, first line
        "1:7",    // v25.53 (user 38420579): Al-Fatiha, last line
    )

    /** A line is centred only if it is an ayah line holding exactly one ayah, ending there (has its end marker), and that ayah is in the list. */
    fun isCenteredLine(line: WordReferenceLine): Boolean =
        line.type == "ayah" && line.ayahNumbers.isNotEmpty() && line.ayahKeys.lastOrNull().let { k ->
            // v25.46: the downloaded (quran.com) layout can start the line with the tail of the previous ayah (113:4 then 113:5 on one line), so the line is decided by the ayah that ENDS on it.
            k != null && k in CENTERED_LINE_AYAHS && line.ayahNumbers.last().number == k.substringAfter(':').toIntOrNull()
        }

    /** Natural size and spacing, no stretch (the view centres it). */
    fun pageBoost(widthPx: Float, density: Float): Float = (widthPx / density / 368f).coerceIn(0.7f, 1.9f)

    /**
     * v25.47: the centred (short) line uses the SAME font multiplier as its justified neighbours (the boost), but never wider than the row:
     * [natural] is its ink at multiplier 1 (0 = unknown). The neighbours' fit also stops at the row, so the two sizes agree.
     */
    fun shortFit(widthPx: Int, density: Float, natural: Float = 0f): Fit {
        val boost = pageBoost(widthPx.toFloat(), density)
        val fs = if (natural > 0f && widthPx > 0) minOf(1f, widthPx / (natural * boost) * 0.97f) else 1f
        return Fit(boost * fs, 1f, 0f, boost)
    }

    fun fitFor(natural: Float, widthPx: Float, nSpaces: Int, density: Float): Fit {
        val boost = (widthPx / density / 368f).coerceIn(0.7f, 1.9f)
        // v25.50: landscape keeps 2.5% of the row free: glyph signs overhang the measured ink and crossed the frame.
        val total = widthPx * (if (widthPx / density > 480f) 0.975f else 1f) / (natural * boost)
        val sx = if (total < 0.92f) 1f else total.coerceIn(0.92f, 1.12f)
        // v25.46: below 0.92 the text is shrunk so its ink equals the row (it used to be 8% wider and squeezed afterwards, which pushed it past the frame when the page scale was large).
        val fs = if (total < 0.92f) total * 0.98f else 1f
        val m = boost * fs
        val extra = if (total > 1.12f && nSpaces > 0) (widthPx * (if (widthPx / density > 480f) 0.975f else 1f) / 1.12f - natural * m) / nSpaces else 0f
        return Fit(m, sx, extra, boost)
    }

    /**
     * v25.33: called once at app launch from the ViewModel, whatever section opens (Juz, surah, search, bookmark, last position).
     * Uses the width saved by an earlier run, else an estimate from the screen; the first real line width then corrects it silently if it differs.
     * Lines never wait for this: each one is fitted before its first frame anyway.
     */
    fun startAtLaunch(context: Context, layout: WordReferenceLayout?, density: Float, fontScale: Float, userTextScale: Float, screenWidthPx: Int) {
        try {
            loadSaved(context)
            if (tableWidth > 0) ensure(context, layout, tableWidth, density, fontScale, userTextScale) // validates the saved table against this screen config
        } catch (t: Throwable) { safeLog("startAtLaunch failed: $t") }
    }

    /** Called with the real line width (from a line's layout). Starts the single startup pass; later calls only start a new one if the screen config really changed. */
    fun ensure(context: Context, layout: WordReferenceLayout?, widthPx: Int, density: Float, fontScale: Float, textScale: Float) {
        try {
            if (layout == null || widthPx <= 0 || passDisabled) return
            if (kotlin.math.abs(textScale - 1f) > 0.001f) return // v25.35: enlarged/shrunk text: lines are fitted synchronously and memoised; no whole-Quran pass per zoom step
            val cfg = cfgKey(density, fontScale, textScale)
            if (!needsPass(tableCfg, tableWidth, cfg, widthPx)) { if (!ready.value && !running.get()) ready.value = true; return }
            if (!running.compareAndSet(false, true)) return
            val app = context.applicationContext
            val dir = app.filesDir
            val attempts = try { markerFile(dir).readText().trim().toInt() } catch (t: Throwable) { 0 }
            try { markerFile(dir).writeText((attempts + 1).toString()) } catch (t: Throwable) { }
            ready.value = false
            progress.value = 0f
            scope.launch {
                try {
                    val fresh = runPass(app, layout, widthPx, density, fontScale, textScale)
                    table.putAll(fresh); verifiedKeys.clear()
                    if (table.size > MAX_ENTRIES) { table.clear(); table.putAll(fresh) }
                    tableCfg = cfg; tableWidth = widthPx
                    saveTo(dir, cfg, widthPx, fresh)
                } catch (t: Throwable) {
                    safeLog("startup pass failed (contained, pass disabled): $t")
                    passDisabled = true; try { offFile(dir).createNewFile() } catch (x: Throwable) { }
                } finally {
                    try { markerFile(dir).delete() } catch (x: Throwable) { }
                    ready.value = true; progress.value = null; running.set(false)
                }
            }
        } catch (t: Throwable) { safeLog("ensure failed: $t"); running.set(false) }
    }

    private suspend fun runPass(app: Context, layout: WordReferenceLayout, widthPx: Int, density: Float, fontScale: Float, textScale: Float): Map<String, Fit> {
        val restorePriority = runCatching { android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_BACKGROUND) }.isSuccess
        val tm = TextMeasurer(createFontFamilyResolver(app), Density(density, fontScale), LayoutDirection.Rtl)
        val fresh = HashMap<String, Fit>(8192)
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
            // Under the setup screen there is no UI to protect, only a bar: no sleep there, and the pass runs at background priority
            // so it cannot make the entrance animation stutter. Everywhere else the 2 ms keeps the CPU free for the reader.
            kotlinx.coroutines.delay(if (SetupProgress.setupActive) 0L else 2L)
        }
        if (restorePriority) runCatching { android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_DEFAULT) }
        return fresh
    }
}
