package com.example.quranoffline.data

import android.content.Context
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * Optional offline tafsir (user 41518153), same shape as the audio downloads: pick one book, download per surah or the whole book.
 * Each ayah answer is stored exactly as the API returned it (api.quran.com/api/v4/tafsirs/{book}/by_ayah/{s:a}) in files/tafsir, which is
 * the same cache the Reading page uses, so a downloaded surah opens with no network. "Absent" answers are stored too (counted as resolved).
 */
class TafsirDownloadManager private constructor(private val context: Context) {
    data class JobState(val running: Boolean = false, val done: Int = 0, val total: Int = 0, val message: String = "")
    private val pool = Executors.newFixedThreadPool(1)
    private val cancel = ConcurrentHashMap<Int, Boolean>()
    private val _jobs = MutableStateFlow<Map<Int, JobState>>(emptyMap())
    val jobs: StateFlow<Map<Int, JobState>> = _jobs
    private val _revision = MutableStateFlow(0)
    val revision: StateFlow<Int> = _revision

    val dir: File get() = File(context.filesDir, "tafsir")
    fun key(book: Int, surah: Int) = book * 1000 + surah
    private fun set(k: Int, s: JobState) { _jobs.value = _jobs.value + (k to s) }
    private fun files(book: Int, surah: Int): List<File> = dir.listFiles { f -> f.name.startsWith("t${book}_${surah}_") || f.name == "c${book}_$surah.done" }?.toList().orEmpty()

    fun countsBySurah(book: Int): IntArray {
        val out = IntArray(115)
        dir.listFiles { f -> f.name.startsWith("t${book}_") }?.forEach { f -> f.name.removePrefix("t${book}_").substringBefore('_').toIntOrNull()?.let { if (it in 1..114) out[it]++ } }
        return out
    }
    fun usedBytes(book: Int): Long = dir.listFiles { f -> f.name.startsWith("t${book}_") }?.sumOf { it.length() } ?: 0L

    fun start(book: Int, surah: Int, ayahCount: Int) {
        val k = key(book, surah)
        if (_jobs.value[k]?.running == true) return
        cancel[k] = false
        set(k, JobState(true, files(book, surah).count { it.name.startsWith("t") }, ayahCount, "في الانتظار"))
        pool.execute {
            val audio = AudioDownloadManager.get(context)
            val r = try { Tafsir.downloadSurah(dir, book, surah, ayahCount, { cancel[k] == true }, audio::networkAllowed, { set(k, JobState(true, it, ayahCount, "جارٍ التنزيل")) }) } catch (e: Throwable) { "ERR:${e.message ?: e.javaClass.simpleName}" }
            val msg = when {
                r == "DONE" -> "اكتمل التنزيل"
                r == "PAUSED" -> "موقوف مؤقتًا، يمكن المتابعة"
                r == "NO_NET" -> if (audio.wifiOnly) "بانتظار Wi-Fi (إعداد Wi-Fi فقط). يمكن المتابعة" else "لا يوجد اتصال. يمكن المتابعة"
                r == "FAILED" -> "تعذّر التنزيل (الشبكة أو الخادم). يمكن المتابعة"
                else -> "خطأ غير متوقع: ${r.removePrefix("ERR:")}"
            }
            set(k, JobState(false, files(book, surah).count { it.name.startsWith("t") }, ayahCount, msg))
            _revision.value++
        }
    }
    /**
     * Download several surahs of one book. With the content host this first fetches the archives that cover them (a whole book is 8 requests),
     * then starts the usual per-surah jobs, which find their surahs already complete and finish at once. If an archive fails, the per-surah jobs fetch what is missing.
     */
    fun startMany(book: Int, surahs: List<Pair<Int, Int>>) {
        val todo = surahs.filter { _jobs.value[key(book, it.first)]?.running != true }
        if (todo.isEmpty()) return
        if (ContentBackend.enabled && todo.size > 1) {
            pool.execute {
                runCatching {
                    val audio = AudioDownloadManager.get(context)
                    Tafsir.prefetchPacks(dir, book, todo.map { it.first }, { todo.all { cancel[key(book, it.first)] == true } }, audio::networkAllowed)
                }
                _revision.value++
            }
        }
        todo.forEach { (s, n) -> start(book, s, n) }
    }

    fun pause(book: Int, surah: Int) { cancel[key(book, surah)] = true }
    fun delete(book: Int, surah: Int) { val k = key(book, surah); cancel[k] = true; files(book, surah).forEach { it.delete() }; set(k, JobState()); _revision.value++ }
    fun deleteBook(book: Int) { for (s in 1..114) cancel[key(book, s)] = true; dir.listFiles { f -> f.name.startsWith("t${book}_") || f.name.startsWith("c${book}_") }?.forEach { it.delete() }; _jobs.value = _jobs.value.filterKeys { it / 1000 != book }; _revision.value++ }

    companion object {
        @Volatile private var inst: TafsirDownloadManager? = null
        fun get(ctx: Context): TafsirDownloadManager = inst ?: synchronized(this) { inst ?: TafsirDownloadManager(ctx.applicationContext).also { inst = it; Tafsir.refreshStale(File(ctx.applicationContext.filesDir, "tafsir")) } }
    }
}
