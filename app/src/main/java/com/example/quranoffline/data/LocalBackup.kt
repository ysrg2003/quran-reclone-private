package com.example.quranoffline.data

import android.content.Context
import android.net.Uri
import org.json.JSONArray
import org.json.JSONObject

object LocalBackup {
    fun write(
        context: Context,
        uri: Uri,
        sessions: List<SessionSummary>,
        goal: DailyGoal,
        correctionSettings: CorrectionSettings = CorrectionSettings.DEFAULTS,
        checkpoint: MemorizationCheckpoint? = null,
        correctedErrors: List<CorrectedRecitationError> = emptyList(),
        saveMarks: List<SaveMark> = emptyList(),
    ) {
        val payload = JSONObject().apply {
            put("format", "quran-online-backup-v5")
            put("createdAt", System.currentTimeMillis())
            put("goal", JSONObject().apply {
                put("targetAyahs", goal.targetAyahs)
                put("completedAyahs", goal.completedAyahs)
                put("day", goal.day)
            })
            put("correctionSettings", JSONObject().apply {
                val settings = correctionSettings.normalized()
                put("automaticCorrectionEnabled", settings.automaticCorrectionEnabled)
                put("correctWrongWords", settings.correctWrongWords)
                put("correctSkippedWords", settings.correctSkippedWords)
                put("correctAyahJumps", settings.correctAyahJumps)
                put("automaticPreviousAyah", settings.automaticPreviousAyah)
                put("listenForOpeningBasmala", settings.listenForOpeningBasmala)
                put("wholeAyahAfterConsecutiveErrors", settings.wholeAyahAfterConsecutiveErrors)
                put("playFirstErrorBeforeWholeAyah", settings.playFirstErrorBeforeWholeAyah)
                put("wordRepeatCount", settings.wordRepeatCount)
                put("wholeAyahRepeatCount", settings.wholeAyahRepeatCount)
                put("pauseBetweenPartsMs", settings.pauseBetweenPartsMs)
                put("clipPaddingBeforeMs", settings.clipPaddingBeforeMs)
                put("clipPaddingAfterMs", settings.clipPaddingAfterMs)
                put("resumePosition", settings.resumePosition.name)
                put("mushafTextScale", settings.mushafTextScale)
            })
            checkpoint?.let { saved ->
                put("checkpoint", JSONObject().apply {
                    put("surah", saved.surah)
                    put("ayah", saved.ayah)
                    put("wordIndex", saved.wordIndex)
                    put("includeOpeningBasmala", saved.includeOpeningBasmala)
                    put("updatedAt", saved.updatedAt)
                    put("schemaVersion", saved.schemaVersion)
                })
            }
            put("correctedErrors", JSONArray().apply {
                correctedErrors.forEach { error ->
                    put(JSONObject().apply {
                        put("id", error.id)
                        put("surah", error.surah)
                        put("ayah", error.ayah)
                        put("localWordIndex", error.localWordIndex)
                        put("expected", error.expected)
                        put("observed", error.observed)
                        put("correctedWith", error.correctedWith)
                        put("kind", error.kind.name)
                        put("correctedAt", error.correctedAt)
                    })
                }
            })
            // v25.57: hifz and reading history records (append-only list) are part of the backup.
            put("saveMarks", JSONArray().apply {
                saveMarks.forEach { m ->
                    put(JSONObject().apply {
                        put("id", m.id); put("kind", m.kind.name); put("surah", m.surah); put("ayah", m.ayah)
                        put("page", m.page); put("wordIndex", m.wordIndex); put("startedAt", m.startedAt); put("updatedAt", m.updatedAt)
                    })
                }
            })
            put("sessions", JSONArray().apply {
                sessions.forEach { session ->
                    put(JSONObject().apply {
                        put("id", session.id)
                        put("surah", session.surah)
                        put("startAyah", session.startAyah)
                        put("endAyah", session.endAyah)
                        put("matchedWords", session.matchedWords)
                        put("totalWords", session.totalWords)
                        put("uncertainWords", session.uncertainWords)
                        put("createdAt", session.createdAt)
                        put("label", session.label)
                        put("page", session.page)
                        put("wordIndex", session.wordIndex)
                        put("scope", session.scope)
                        session.checkpointSurah?.let { put("checkpointSurah", it) }
                        session.checkpointAyah?.let { put("checkpointAyah", it) }
                        session.checkpointWordIndex?.let { put("checkpointWordIndex", it) }
                        put("includeOpeningBasmala", session.includeOpeningBasmala)
                        put("lastOpenedAt", session.lastOpenedAt)
                    })
                }
            })
        }
        context.contentResolver.openOutputStream(uri)?.use { output ->
            output.write(payload.toString(2).toByteArray(Charsets.UTF_8))
        } ?: error("تعذر فتح ملف النسخ الاحتياطي")
    }

    data class Restored(
        val sessions: List<SessionSummary>,
        val marks: List<SaveMark>,
        val errors: List<CorrectedRecitationError>,
        val goalTarget: Int?,
        val checkpoint: MemorizationCheckpoint?,
        val settings: CorrectionSettings?,
    )

    fun read(context: Context, uri: Uri): Restored {
        val text = context.contentResolver.openInputStream(uri)?.use { it.readBytes().toString(Charsets.UTF_8) } ?: error("تعذر فتح ملف النسخة")
        return parse(text)
    }

    fun parse(text: String): Restored {
        val root = JSONObject(text)
        require(root.optString("format").startsWith("quran-online-backup")) { "ليس ملف نسخة احتياطية لهذا التطبيق" }
        fun arr(name: String): List<JSONObject> = root.optJSONArray(name)?.let { a -> (0 until a.length()).mapNotNull { a.optJSONObject(it) } } ?: emptyList()
        val sessions = arr("sessions").mapNotNull { SessionSummaryCodec.decode(it.toString()) }
        val marks = arr("saveMarks").mapNotNull { o ->
            runCatching { SaveMark(o.getString("id"), SaveMarkKind.valueOf(o.getString("kind")), o.getInt("surah"), o.getInt("ayah"), o.optInt("page"), o.optInt("wordIndex"), o.optLong("startedAt"), o.optLong("updatedAt")) }.getOrNull()
        }
        val errors = arr("correctedErrors").mapNotNull { o ->
            runCatching {
                CorrectedRecitationError(
                    o.getString("id"), o.getInt("surah"), o.getInt("ayah"), o.getInt("localWordIndex"), o.getString("expected"),
                    if (o.isNull("observed")) null else o.optString("observed"),
                    if (o.isNull("correctedWith")) null else o.optString("correctedWith"),
                    CorrectionKind.valueOf(o.getString("kind")), o.getLong("correctedAt"),
                )
            }.getOrNull()
        }
        val goal = root.optJSONObject("goal")?.optInt("targetAyahs")?.takeIf { it > 0 }
        val cp = root.optJSONObject("checkpoint")?.let { c ->
            runCatching { MemorizationCheckpoint(c.getInt("surah"), c.getInt("ayah"), c.optInt("wordIndex"), c.optBoolean("includeOpeningBasmala"), c.optLong("updatedAt")) }.getOrNull()
        }
        val settings = root.optJSONObject("correctionSettings")?.let { c ->
            runCatching {
                val d = CorrectionSettings.DEFAULTS
                CorrectionSettings(
                    c.optBoolean("automaticCorrectionEnabled", d.automaticCorrectionEnabled), c.optBoolean("correctWrongWords", d.correctWrongWords),
                    c.optBoolean("correctSkippedWords", d.correctSkippedWords), c.optBoolean("correctAyahJumps", d.correctAyahJumps),
                    c.optBoolean("automaticPreviousAyah", d.automaticPreviousAyah), c.optBoolean("listenForOpeningBasmala", d.listenForOpeningBasmala),
                    c.optInt("wholeAyahAfterConsecutiveErrors", d.wholeAyahAfterConsecutiveErrors), c.optBoolean("playFirstErrorBeforeWholeAyah", d.playFirstErrorBeforeWholeAyah),
                    c.optInt("wordRepeatCount", d.wordRepeatCount), c.optInt("wholeAyahRepeatCount", d.wholeAyahRepeatCount),
                    c.optInt("pauseBetweenPartsMs", d.pauseBetweenPartsMs), c.optInt("clipPaddingBeforeMs", d.clipPaddingBeforeMs), c.optInt("clipPaddingAfterMs", d.clipPaddingAfterMs),
                    ResumePosition.valueOf(c.optString("resumePosition", d.resumePosition.name)), c.optDouble("mushafTextScale", d.mushafTextScale.toDouble()).toFloat(),
                    d.selectionCircleDp,
                ).normalized()
            }.getOrNull()
        }
        return Restored(sessions, marks, errors, goal, cp, settings)
    }
}
