package com.example.quranoffline.data

import android.content.Context

/** HIFZ = tasmee/memorization. READ = reading and listening to a reciter. The two are kept apart. */
enum class SaveMarkKind { HIFZ, READ }

data class SaveMark(
    val id: String,
    val kind: SaveMarkKind,
    val surah: Int,
    val ayah: Int,
    val page: Int,
    val wordIndex: Int,
    val startedAt: Long,
    val updatedAt: Long,
)

/** Pure logic (no Android, no org.json) so it is unit-testable. */
object SaveMarkLogic {
    /** v25.56: history, not a 3-slot overwrite. Large cap only to bound storage. */
    const val KEEP_PER_KIND = 2000

    /**
     * v25.56 (user 38706407): every save ADDS a record (nothing is overwritten) so the user can go back and see progress, newest first.
     * The only exception: saving the exact same place as the newest record of that kind adds nothing (no duplicate rows).
     */
    fun upsert(
        marks: List<SaveMark>,
        kind: SaveMarkKind,
        surah: Int,
        ayah: Int,
        page: Int,
        wordIndex: Int,
        now: Long,
        newId: String,
        keep: Int = KEEP_PER_KIND,
    ): List<SaveMark> {
        val mine = marks.filter { it.kind == kind }.sortedByDescending { it.updatedAt }
        val others = marks.filter { it.kind != kind }
        val latest = mine.firstOrNull()
        if (latest != null && latest.surah == surah && latest.ayah == ayah && latest.page == page && latest.wordIndex == wordIndex) return marks
        val added = listOf(SaveMark(newId, kind, surah, ayah, page, wordIndex, now, now)) + mine
        return others + added.take(keep.coerceAtLeast(1))
    }

    fun forKind(marks: List<SaveMark>, kind: SaveMarkKind) = marks.filter { it.kind == kind }.sortedByDescending { it.updatedAt }

    fun encode(marks: List<SaveMark>): String = marks.joinToString("\n") {
        listOf(it.id, it.kind.name, it.surah, it.ayah, it.page, it.wordIndex, it.startedAt, it.updatedAt).joinToString("\t")
    }

    fun decode(raw: String?): List<SaveMark> = raw.orEmpty().lines().mapNotNull { line ->
        val p = line.split('\t')
        if (p.size != 8) return@mapNotNull null
        runCatching {
            SaveMark(p[0], SaveMarkKind.valueOf(p[1]), p[2].toInt(), p[3].toInt(), p[4].toInt(), p[5].toInt(), p[6].toLong(), p[7].toLong())
        }.getOrNull()
    }
}

class LocalSaveMarkStore(context: Context) {
    private val prefs = context.getSharedPreferences("save_marks", Context.MODE_PRIVATE)
    fun list(): List<SaveMark> = SaveMarkLogic.decode(prefs.getString("marks", null))
    fun save(marks: List<SaveMark>) { prefs.edit().putString("marks", SaveMarkLogic.encode(marks)).apply() }
}

/** v25.58 (user 38886647): the RETENTION cap per kind (hifz marks, reading marks, hifz sessions, reading sessions). Default 4. Records beyond it are dropped on the next save; lowering the number alone deletes nothing. */
object HistoryRowsPref {
    const val DEFAULT = 4
    private fun p(c: Context) = c.getSharedPreferences("history_view", Context.MODE_PRIVATE)
    fun get(c: Context): Int = p(c).getInt("rows", DEFAULT).coerceIn(1, 100)
    /** v25.59 (user 38940327): corrected words are grouped by surah; this many surahs are kept (default 4, adjustable). */
    fun getErrors(c: Context): Int = p(c).getInt("error_surahs", DEFAULT).coerceIn(1, 114)
    fun setErrors(c: Context, n: Int) { p(c).edit().putInt("error_surahs", n.coerceIn(1, 114)).apply() }
    fun set(c: Context, n: Int) { p(c).edit().putInt("rows", n.coerceIn(1, 100)).apply() }
}
