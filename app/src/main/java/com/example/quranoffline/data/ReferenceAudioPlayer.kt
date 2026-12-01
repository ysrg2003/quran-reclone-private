package com.example.quranoffline.data

import android.content.Context
import android.content.res.AssetFileDescriptor
import android.media.MediaPlayer
import android.os.Handler
import android.os.Looper
import org.json.JSONArray
import org.json.JSONObject

/** A contiguous reference segment in milliseconds from the selected reciter's ayah audio. */
data class TimingSegment(
    val wordStart: Int,
    val wordEnd: Int,
    val startMs: Int,
    val endMs: Int,
)

private const val AUTOMATIC_EDGE_GUARD_MS = 120

/**
 * Expands a word clip only into measured inter-word silence. It cannot cross a
 * neighbouring canonical segment, so the correction remains one word.
 */
internal fun TimingSegment.withCorrectionPadding(
    settings: CorrectionSettings,
    previousWord: TimingSegment? = null,
    nextWord: TimingSegment? = null,
): TimingSegment {
    val safeBeforeGap = previousWord?.let { (startMs - it.endMs).coerceAtLeast(0) } ?: 0
    val safeAfterGap = nextWord?.let { (it.startMs - endMs).coerceAtLeast(0) } ?: 0
    val requestedBefore = settings.clipPaddingBeforeMs + (safeBeforeGap / 2).coerceAtMost(AUTOMATIC_EDGE_GUARD_MS)
    val requestedAfter = settings.clipPaddingAfterMs + (safeAfterGap / 2).coerceAtMost(AUTOMATIC_EDGE_GUARD_MS)
    val actualBefore = if (previousWord == null) requestedBefore else requestedBefore.coerceAtMost(safeBeforeGap)
    val actualAfter = if (nextWord == null) requestedAfter else requestedAfter.coerceAtMost(safeAfterGap)
    return copy(
        startMs = (startMs - actualBefore).coerceAtLeast(0),
        endMs = endMs + actualAfter,
    )
}

/**
 * Word timings of the current reciter's own ayah audio, taken from the Quran Foundation API segments
 * (WordTimingRepository). Nothing is bundled in the APK. Filled per surah before playback or correction.
 */
class ReferenceTimingRepository {
    private val cache = java.util.concurrent.ConcurrentHashMap<String, List<TimingSegment>>()
    private val settled = java.util.concurrent.ConcurrentHashMap<String, Long>()

    /** v17: measured Husary windows bundled in the APK (the approved-010 file), used for correction when Husary is the chosen reciter. */
    @Volatile private var bundled: Map<String, List<TimingSegment>> = emptyMap()

    /** True when correction should read the bundled Husary file instead of the API rows. */
    private fun usesBundled(): Boolean = Reciters.currentId == HUSARY_MURATTAL_ID && bundled.isNotEmpty()

    fun loadBundled(context: Context, reciter: String = "Husary_Murattal") {
        val json = context.assets.open("quran/audio_timing/$reciter.json").bufferedReader(Charsets.UTF_8).use { it.readText() }
        val rows = if (json.trimStart().startsWith("[")) JSONArray(json) else JSONObject(json).getJSONArray("ayahs")
        bundled = buildMap {
            for (i in 0 until rows.length()) {
                val row = rows.getJSONObject(i)
                val segmentsJson = row.getJSONArray("segments")
                val segments = buildList(segmentsJson.length()) {
                    for (j in 0 until segmentsJson.length()) {
                        val segment = segmentsJson.getJSONArray(j)
                        add(TimingSegment(segment.getInt(0), segment.getInt(1), segment.getInt(2), segment.getInt(3)))
                    }
                }
                put("${row.getInt("surah")}:${row.getInt("ayah")}", segments)
            }
        }
    }

    private fun key(reciterId: Int, surah: Int) = "$reciterId:$surah"

    fun forAyah(surah: Int, ayah: Int): List<TimingSegment> =
        if (usesBundled()) bundled["$surah:$ayah"].orEmpty() else cache["${Reciters.currentId}:$surah:$ayah"].orEmpty()

    /** True when this surah was loaded for the current reciter, or a failed attempt is less than 30 s old (no retry loop). */
    fun isSettled(surah: Int, nowMs: Long = System.currentTimeMillis()): Boolean {
        if (usesBundled()) return true
        val t = settled[key(Reciters.currentId, surah)] ?: return false
        return t == Long.MAX_VALUE || nowMs - t < 30_000L
    }

    fun putSurah(reciterId: Int, surah: Int, perAyah: Map<Int, List<TimingSegment>>?, nowMs: Long = System.currentTimeMillis()) {
        if (perAyah != null) perAyah.forEach { (ayah, segs) -> cache["$reciterId:$surah:$ayah"] = segs }
        settled[key(reciterId, surah)] = if (perAyah != null) Long.MAX_VALUE else nowMs
    }

    companion object {
        /** Quran Foundation catalog id of Mahmoud Khalil Al-Husary, Murattal: the reciter the bundled windows were measured for. */
        const val HUSARY_MURATTAL_ID = 6
        /**
         * One window per canonical word, in order. The first segment for a word position wins, segments past the last
         * word (ayah marker) are ignored, and a word with no segment takes the gap between its neighbours or, at the
         * end of the ayah, a window as long as the previous one. Empty only when nothing usable is left (v16: a single
         * missing word no longer drops the whole ayah, which QF does in a few ayahs around a pause mark).
         */
        fun fromSegments(segs: List<WordTimingRepository.Seg>, wordCount: Int): List<TimingSegment> {
            if (wordCount <= 0) return emptyList()
            val byPos = HashMap<Int, WordTimingRepository.Seg>()
            for (s in segs) if (s.wordPos in 1..wordCount && s.endMs > s.startMs) byPos.putIfAbsent(s.wordPos, s)
            if (byPos.isEmpty()) return emptyList()
            val out = ArrayList<TimingSegment>(wordCount)
            var prevEnd = 0
            var prevDur = 0
            for (pos in 1..wordCount) {
                val s = byPos[pos]
                if (s != null) {
                    out += TimingSegment(pos - 1, pos, s.startMs, s.endMs)
                    prevEnd = s.endMs; prevDur = s.endMs - s.startMs
                } else {
                    val next = (pos + 1..wordCount).firstNotNullOfOrNull { byPos[it] }
                    val end = when {
                        next != null && next.startMs > prevEnd -> next.startMs
                        prevDur > 0 -> prevEnd + prevDur
                        else -> prevEnd
                    }
                    out += TimingSegment(pos - 1, pos, prevEnd, end)
                    prevEnd = end
                }
            }
            return out
        }
    }
}

/** Plays a local file or streams a public URL without persisting the streamed media. */
class ReferenceAudioPlayer(private val context: Context) {
    init { Reciters.ensureLoaded(context) }
    private val mainHandler = Handler(Looper.getMainLooper())
    private var player: MediaPlayer? = null
    private val audioWorker=java.util.concurrent.Executors.newSingleThreadExecutor()
    private var audioTask:java.util.concurrent.Future<*>?=null
    @Volatile private var audioGeneration=0L
    private var assetDescriptor: AssetFileDescriptor? = null
    private var stopRunnable: Runnable? = null
    private var nextSequenceRunnable: Runnable? = null

    fun playLocalFile(filePath: String, startMs: Int, endMs: Int, onFinished: () -> Unit = {}) =
        playDataSource(filePath, startMs, endMs, onFinished)

    fun playRemoteUrl(url: String, startMs: Int, endMs: Int, onFinished: () -> Unit = {}) =
        playDataSource(url, startMs, endMs, onFinished)

    fun playWord(source: String, startMs: Int, endMs: Int, onFinished: () -> Unit = {}) =
        playDataSource(source, startMs, endMs, onFinished)

    /**
     * Plays a correction according to the user policy. A whole-ayah request is
     * represented by the first-error word followed by the complete ayah when
     * that option is enabled; a word-only request seeks only the first-word
     * window in the ayah source. If firstWordSource is a physical one-word
     * file, it may be different from source and is played without seeking.
     */
    fun playCorrection(
        source: String,
        firstWord: TimingSegment,
        previousWord: TimingSegment? = null,
        nextWord: TimingSegment? = null,
        wholeAyah: TimingSegment?,
        settings: CorrectionSettings,
        firstWordSource: String = source,
        wholeAyahSource: String = source,
        firstWordAssetPath: String? = null,
        wholeAyahAssetPath: String? = null,
        onWholeAyahStarted: () -> Unit = {},
        onFinished: () -> Unit = {},
    ) {
        val normalized = settings.normalized()
        val items = buildList {
            if (wholeAyah == null) {
                repeat(normalized.wordRepeatCount) {
                    val segment = firstWord.takeIf { firstWordSource == source }?.withCorrectionPadding(normalized, previousWord, nextWord)
                    add(PlaybackItem(firstWordSource, segment, isWholeAyah = false, assetPath = firstWordAssetPath, fallbackSource = source.takeIf { firstWordSource != source }, fallbackSegment = firstWord.withCorrectionPadding(normalized, previousWord, nextWord)))
                }
            } else {
                if (normalized.playFirstErrorBeforeWholeAyah) {
                    repeat(normalized.wordRepeatCount) {
                        add(
                            PlaybackItem(
                                firstWordSource,
                                firstWord.takeIf { firstWordSource == source }?.withCorrectionPadding(normalized, previousWord, nextWord),
                                isWholeAyah = false,
                                assetPath = firstWordAssetPath,
                                fallbackSource = source.takeIf { firstWordSource != source },
                                fallbackSegment = firstWord.withCorrectionPadding(normalized, previousWord, nextWord),
                            ),
                        )
                    }
                }
                repeat(normalized.wholeAyahRepeatCount) {
                    add(PlaybackItem(wholeAyahSource, if(wholeAyahAssetPath==null)null else wholeAyah.withCorrectionPadding(normalized), isWholeAyah = true, assetPath = wholeAyahAssetPath))
                }
            }
        }
        playSequence(items, normalized.pauseBetweenPartsMs, onWholeAyahStarted, onFinished)
    }

    /** Backward-compatible default policy used by older callers and tests. */
    fun playWordThenWholeAyah(
        source: String,
        firstWord: TimingSegment,
        wholeAyah: TimingSegment,
        onWholeAyahStarted: () -> Unit = {},
        onFinished: () -> Unit = {},
        ) = playCorrection(
        source = source,
        firstWord = firstWord,
        wholeAyah = wholeAyah,
        settings = CorrectionSettings.DEFAULTS,
        onWholeAyahStarted = onWholeAyahStarted,
        onFinished = onFinished,
    )

    data class QueueItem(
        val source: String,
        val startMs: Int,
        val endMs: Int,
        val key: String,
        val assetPath: String? = null,
    )

    /** Plays a cancellable sequence; it owns no background service and stops on stop(). */
    fun playQueue(
        items: List<QueueItem>,
        pauseBetweenMs: Int = 180,
        onItemStarted: (String) -> Unit = {},
        onFinished: () -> Unit = {},
    ) {
        stop()
        if (items.isEmpty()) { onFinished(); return }
        var index = 0
        fun next() {
            if (index >= items.size) { onFinished(); return }
            val item = items[index++]
            onItemStarted(item.key)
            playDataSource(item.source, item.assetPath, if(item.assetPath==null)null else TimingSegment(0, 0, item.startMs, item.endMs)) {
                if (index < items.size && pauseBetweenMs > 0) {
                    val nextRun = Runnable { nextSequenceRunnable = null; next() }
                    nextSequenceRunnable = nextRun
                    mainHandler.postDelayed(nextRun, pauseBetweenMs.toLong())
                } else next()
            }
        }
        next()
    }

    @Volatile var lastAudioError: String? = null
    private data class PlaybackItem(
        val source: String,
        val segment: TimingSegment?,
        val isWholeAyah: Boolean,
        val assetPath: String? = null,
        val fallbackSource: String? = null,
        val fallbackSegment: TimingSegment? = null,
    )

    private fun playSequence(
        items: List<PlaybackItem>,
        pauseBetweenPartsMs: Int,
        onWholeAyahStarted: () -> Unit,
        onFinished: () -> Unit,
    ) {
        if (items.isEmpty()) {
            onFinished()
            return
        }
        var index = 0
        fun playNext() {
            if (index >= items.size) {
                onFinished()
                return
            }
            val item = items[index++]
            if (item.isWholeAyah) onWholeAyahStarted()
            val after: () -> Unit = {
                if (index < items.size && pauseBetweenPartsMs > 0) {
                    val delayedNext = Runnable {
                        nextSequenceRunnable = null
                        playNext()
                    }
                    nextSequenceRunnable = delayedNext
                    mainHandler.postDelayed(delayedNext, pauseBetweenPartsMs.toLong())
                } else {
                    playNext()
                }
            }
            val fb: (() -> Unit)? = item.fallbackSource?.let { fs -> { playDataSource(fs, null, item.fallbackSegment, after) } }
            playDataSourceFb(item.source, item.assetPath, item.segment, fb, after)
        }
        playNext()
    }

    private fun playDataSource(source: String, startMs: Int, endMs: Int, onFinished: () -> Unit) =
        playDataSource(source, null, TimingSegment(0, 0, startMs, endMs), onFinished)

    private fun playDataSource(source: String, assetPath: String?, segment: TimingSegment?, onFinished: () -> Unit) =
        playDataSourceFb(source, assetPath, segment, null, onFinished)

    private fun playDataSourceFb(
        source: String,
        assetPath: String?,
        segment: TimingSegment?,
        fallback: (() -> Unit)?,
        onFinished: () -> Unit,
    ) {
        stop()
        val ticket=audioGeneration
        if(QuranComAudio.isReference(source)){
            // Optional offline pack: a complete private local file wins; otherwise stream as in v11.
            (localAyahFile(source)?:localWordFile(source))?.let{playResolvedDataSource(it.absolutePath,null,null,onFinished);return}
            audioTask=audioWorker.submit{
                val resolved=runCatching{QuranComAudio.resolve(source)}
                mainHandler.post{if(ticket==audioGeneration){resolved.onSuccess{url->
                    // API ayah files and physical word files are played completely.
                    // Old estimated offsets never apply to a different recording.
                    playResolvedDataSource(url,null,null,onFinished,ayahFallback(source,onFinished)?:fallback)
                }.onFailure{e->
                    // v25.18: log the exact reason (class, message, source reference) and fall back to the ayah-file clip when one is available.
                    val why="${e.javaClass.simpleName}: ${e.message?.take(160)} src=${source.substringBefore('?')}"
                    android.util.Log.e("QuranAudio","audio resolve failed $why")
                    lastAudioError=why
                    if(fallback!=null){android.widget.Toast.makeText(context,"تعذر صوت الكلمة المستقل؛ يُشغَّل مقطعها من ملف الآية. ($why)",android.widget.Toast.LENGTH_LONG).show();fallback()}
                    else{android.widget.Toast.makeText(context,"الصوت غير متاح الآن. تحقق من الإنترنت وحاول مجددًا.",android.widget.Toast.LENGTH_LONG).show();onFinished()}}}}
            }
            return
        }
        playResolvedDataSource(source,assetPath,segment,onFinished)
    }

    /** v18: an ayah played from the built-in direct URL falls back to the Quran Foundation metadata API once, then stops with a clear message. */
    private fun ayahFallback(source:String,onFinished:()->Unit):(() -> Unit)? = runCatching{
        val u=java.net.URI(source)
        if(u.host!="ayah") null else ({ retryAyahViaApi(source,onFinished) })
    }.getOrNull()

    private fun retryAyahViaApi(source:String,onFinished:()->Unit){
        audioTask=audioWorker.submit{
            val r=runCatching{QuranComAudio.resolveViaApi(source)}
            mainHandler.post{
                r.onSuccess{url->playResolvedDataSource(url,null,null,onFinished)}
                 .onFailure{e->
                    lastAudioError="${e.javaClass.simpleName}: ${e.message?.take(160)}"
                    android.util.Log.e("QuranAudio","api fallback failed $lastAudioError")
                    android.widget.Toast.makeText(context,"الصوت غير متاح الآن. تحقق من الإنترنت وحاول مجددًا.",android.widget.Toast.LENGTH_LONG).show()
                    onFinished()
                 }
            }
        }
    }

    private fun localWordFile(source:String):java.io.File?=runCatching{
        val u=java.net.URI(source);if(u.host!="word")return null
        val p=u.path.trim('/').split('/')
        val q=u.rawQuery.split("&").associate{val kv=it.split("=",limit=2);kv[0] to java.net.URLDecoder.decode(kv[1],"UTF-8")}
        WordPackStore(context).localWord(p[0].toInt(),p[1].toInt(),p[2].toInt(),q.getValue("count").toInt(),QuranComAudio.normalized(q.getValue("text")))
    }.getOrNull()

    private fun localAyahFile(source:String):java.io.File?=runCatching{
        val u=java.net.URI(source);if(u.host!="ayah")return null
        val p=u.path.trim('/').split('/');AudioPackStore(context, Reciters.currentId).localAyah(p[0].toInt(),p[1].toInt())
    }.getOrNull()

    private fun playResolvedDataSource(source:String,assetPath:String?,segment:TimingSegment?,onFinished:()->Unit,onError:(()->Unit)?=null){
        val mediaPlayer = MediaPlayer()
        try {
            val openedDescriptor = assetPath?.let { context.assets.openFd(it) }
            assetDescriptor = openedDescriptor
            val closeDescriptor = {
                openedDescriptor?.close()
                if (assetDescriptor === openedDescriptor) assetDescriptor = null
            }
            if (openedDescriptor != null) {
                val descriptor = openedDescriptor
                mediaPlayer.setDataSource(descriptor.fileDescriptor, descriptor.startOffset, descriptor.length)
            } else {
                mediaPlayer.setDataSource(source)
            }
            val preparedFlag = BooleanArray(1)
            mediaPlayer.setOnPreparedListener { prepared ->
                preparedFlag[0] = true
                if (player !== prepared) {
                    runCatching { prepared.release() }
                    closeDescriptor()
                    return@setOnPreparedListener
                }
                if (segment == null) {
                    prepared.setOnCompletionListener {
                        if (player === prepared) {
                            player = null
                            stopRunnable = null
                            prepared.release()
                            closeDescriptor()
                            onFinished()
                        }
                    }
                    prepared.start()
                    return@setOnPreparedListener
                }
                val durationMs = prepared.duration.coerceAtLeast(1)
                val rawStart = segment.startMs.coerceAtLeast(0)
                val rawEnd = segment.endMs.coerceAtLeast(0)
                // QUL timestamps are integer millisecond cues and a transcoded
                // AAC container can be a few milliseconds shorter than the MP3
                // source. Clamp both bounds to the actual prepared file so a
                // stale end cue cannot schedule a late stop or an invalid seek.
                val safeStart = minOf(rawStart, rawEnd, (durationMs - 1).coerceAtLeast(0))
                val safeEnd = minOf(
                    durationMs,
                    maxOf(rawStart, rawEnd, safeStart + 80),
                )
                if (safeEnd <= safeStart) {
                    prepared.release()
                    closeDescriptor()
                    player = null
                    onFinished()
                    return@setOnPreparedListener
                }
                // API 26+ supports closest-frame seeking. The old one-argument
                // seek may choose a previous MP3 sync frame and play adjacent
                // words before the requested window.
                prepared.seekTo(safeStart.toLong(), MediaPlayer.SEEK_CLOSEST)
                prepared.start()
                val stop = Runnable {
                    if (player === prepared) {
                        try { prepared.stop() } catch (_: IllegalStateException) { }
                        prepared.release()
                        closeDescriptor()
                        player = null
                        stopRunnable = null
                        onFinished()
                    }
                }
                stopRunnable = stop
                mainHandler.postDelayed(stop, (safeEnd - safeStart).toLong() + 80L)
            }
            mediaPlayer.setOnErrorListener { _, what, extra ->
                android.util.Log.e("QuranAudio", "MediaPlayer error what=$what extra=$extra src=${source.substringBefore('?')}")
                lastAudioError = "MediaPlayer what=$what extra=$extra src=${source.substringBefore('?')}"
                if (player === mediaPlayer) player = null
                stopRunnable = null
                mediaPlayer.release()
                closeDescriptor()
                if (onError != null) onError() else onFinished()
                true
            }
            player = mediaPlayer
            if (onError != null) {
                // v25.19: a word clip that does not become ready in 6 s is abandoned and the ayah-file clip plays instead.
                val wd = Runnable {
                    if (player === mediaPlayer && !preparedFlag[0]) {
                        android.util.Log.e("QuranAudio", "word clip not ready in 6 s src=${source.substringBefore('?')}")
                        lastAudioError = "timeout 6s src=${source.substringBefore('?')}"
                        player = null; stopRunnable = null
                        runCatching { mediaPlayer.release() }
                        closeDescriptor()
                        onError()
                    }
                }
                mainHandler.postDelayed(wd, 6000)
            }
            mediaPlayer.prepareAsync()
        } catch (_: Throwable) {
            mediaPlayer.release()
            assetDescriptor?.close()
            assetDescriptor = null
            onFinished()
        }
    }

    /** v25.9: playback position of the current ayah file in ms, or -1 when nothing is playing. */
    fun positionMs(): Int = runCatching { player?.takeIf { it.isPlaying }?.currentPosition }.getOrNull() ?: -1

    fun stop() {
        audioGeneration++;audioTask?.cancel(true);audioTask=null
        stopRunnable?.let(mainHandler::removeCallbacks)
        stopRunnable = null
        nextSequenceRunnable?.let(mainHandler::removeCallbacks)
        nextSequenceRunnable = null
        player?.let { active ->
            try { if (active.isPlaying) active.stop() } catch (_: IllegalStateException) { }
            active.release()
        }
        assetDescriptor?.close()
        assetDescriptor = null
        player = null
    }
}
