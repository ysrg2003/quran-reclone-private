package com.example.quranoffline.data

import android.content.Context
import java.io.File

/** Private, app-only storage for user-requested ayah audio (Husary via Quran.com). Never exported. */
class AudioPackStore(private val root: File) {
    constructor(context: Context, reciterId: Int = Reciters.DEFAULT_ID) : this(dirFor(context, reciterId))

    init { migrateLegacyNames(root) }

    fun file(surah: Int, ayah: Int) = File(root, "%03d%03d.mp3".format(java.util.Locale.ROOT, surah, ayah))
    /** v25.11: word timings of a downloaded surah, stored with its audio (deleted with it). */
    fun timingsFile(surah: Int) = File(root, "%03d.timings2.json".format(java.util.Locale.ROOT, surah))
    fun part(surah: Int, ayah: Int) = File(root, "%03d%03d.mp3.part".format(java.util.Locale.ROOT, surah, ayah))
    /** A file counts only when complete; partial downloads live in .part files. */
    fun localAyah(surah: Int, ayah: Int): File? = file(surah, ayah).takeIf { it.isFile && it.length() > 0 }
    fun surahFiles(surah: Int): List<File> =
        root.listFiles { f -> f.name.endsWith(".mp3") && f.name.startsWith("%03d".format(java.util.Locale.ROOT, surah)) }?.toList().orEmpty()
    fun surahBytes(surah: Int): Long = surahFiles(surah).sumOf { it.length() }
    fun surahCount(surah: Int): Int = surahFiles(surah).size
    /** One directory pass for all 114 surahs (index 1..114). Replaces 114 separate directory scans. */
    fun countsBySurah(): IntArray {
        val out = IntArray(115)
        root.list()?.forEach { n -> if (n.endsWith(".mp3") && n.length >= 3) n.substring(0, 3).toIntOrNull()?.let { if (it in 1..114) out[it]++ } }
        return out
    }
    fun usedBytes(): Long = root.listFiles()?.sumOf { it.length() } ?: 0L
    fun deleteSurah(surah: Int) {
        root.listFiles { f -> f.name.startsWith("%03d".format(java.util.Locale.ROOT, surah)) }?.forEach { it.delete() }
    }
    fun deleteAll() { root.listFiles()?.forEach { it.delete() } }
    fun ensureDir() { root.mkdirs() }

    companion object {
        private val migrated = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()
        /** v25.22: names used to be built with the phone's default locale (Arabic-Indic digits on Arabic phones). Rename such files once to ASCII digits so the downloads stay valid. */
        fun migrateLegacyNames(root: File) {
            if (!migrated.add(root.path)) return
            runCatching {
                root.listFiles()?.forEach { f ->
                    val n = f.name
                    if (n.any { it.isDigit() && it !in '0'..'9' }) {
                        val ascii = n.map { if (it.isDigit()) ('0' + Character.digit(it, 10)) else it }.joinToString("")
                        val t = File(root, ascii); if (!t.exists()) f.renameTo(t) else f.delete()
                    }
                }
            }
        }

        /** Reciter 6 keeps the v12 folder name so earlier downloads stay valid. */
        fun dirFor(context: Context, reciterId: Int) = File(context.filesDir, if (reciterId == Reciters.DEFAULT_ID) "audio_packs/husary" else "audio_packs/r$reciterId")
        fun rootAll(context: Context) = File(context.filesDir, "audio_packs")
        fun usedBytesAll(context: Context): Long = rootAll(context).walkTopDown().filter { it.isFile }.sumOf { it.length() }
        fun deleteEverything(context: Context) { rootAll(context).deleteRecursively() }
    }
}
