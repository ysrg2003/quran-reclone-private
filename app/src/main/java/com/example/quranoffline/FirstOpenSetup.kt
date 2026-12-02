package com.example.quranoffline

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import androidx.compose.animation.core.*
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.quranoffline.data.QuranComAudio
import com.example.quranoffline.data.Reciters
import com.example.quranoffline.data.SetupProgress
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/** First open after a fresh install only. Shows the real setup progress, an entrance animation and the Basmala (ayah 1:1, streamed, never stored). */
object FirstOpenSetup {
    private const val PREFS = "quran_first_run"
    private const val DONE = "setup_screen_done"
    private const val MARKER = "setup_screen_done"

    /** The "already shown" marker lives in noBackupFilesDir. That directory is excluded from Android auto-backup and from
     *  device-to-device transfer by the platform, it survives an in-place app update, and clearing data or uninstalling wipes it.
     *  So the marker answers one question only: has this install shown the screen yet. */
    private fun marker(context: Context) = java.io.File(context.noBackupFilesDir, MARKER)

    /** True until the screen has closed once on this install. Install times and backed-up preferences no longer decide it: a restored
     *  backup used to bring back the old flag and hide the screen for good. */
    fun shouldShow(context: Context): Boolean {
        // The old backed-up preference must never influence the decision again, including when a backup restores it.
        runCatching { context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().remove(DONE).apply() }
        return !marker(context).exists()
    }

    /** Called when the screen closes: by finishing its phases or by its hard cap. Either way it does not come back on this install. */
    fun markDone(context: Context) {
        runCatching { marker(context).writeText("1") }
        runCatching { context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().remove(DONE).apply() }
    }

    /** Status and navigation bars take the screen's own colours (light icons) while it is up; the previous values come back when it closes. */
    class Bars(private val window: android.view.Window) {
        private val oldStatus = window.statusBarColor
        private val oldNav = window.navigationBarColor
        private val oldLight = androidx.core.view.WindowCompat.getInsetsController(window, window.decorView).isAppearanceLightStatusBars
        fun apply() {
            window.statusBarColor = SetupColors.top.toArgb(); window.navigationBarColor = SetupColors.bottom.toArgb()
            androidx.core.view.WindowCompat.getInsetsController(window, window.decorView).apply { isAppearanceLightStatusBars = false; isAppearanceLightNavigationBars = false }
        }
        fun restore() {
            window.statusBarColor = oldStatus; window.navigationBarColor = oldNav
            androidx.core.view.WindowCompat.getInsetsController(window, window.decorView).isAppearanceLightStatusBars = oldLight
        }
    }

    const val MIN_SHOW_MS = 2_500L      // entrance animation always gets this long
    const val AUDIO_START_WAIT_MS = 3_000L // a stream that has not started by now is not waited for
    const val AUDIO_MAX_MS = 8_000L     // the screen never waits longer than this for the Basmala
    const val BAR_SETTLE_MS = 600L      // the bar animates to 100%: the screen waits this long after all three are done so it is seen full
    const val HARD_MAX_MS = 20_000L     // the screen's own cap: if the three are not done by now it closes and the rest carries on in the background
    /** Main-looper watchdog posted by the Activity itself, outside Compose: the backstop behind the screen's own cap, never what closes it in normal use. */
    const val WATCHDOG_MS = 25_000L

    /** Pure decision, tested: may the screen close now? */
    fun mayClose(elapsedMs: Long, setupFinished: Boolean, localFinished: Boolean, audioStarted: Boolean, audioEnded: Boolean, localFinishedAtMs: Long?): Boolean {
        if (elapsedMs >= HARD_MAX_MS) return true
        if (!setupFinished || elapsedMs < MIN_SHOW_MS) return false
        // 100% on the bar means the local load is done, and the screen closes only after the bar has had time to be seen at 100%.
        if (localFinishedAtMs == null || elapsedMs - localFinishedAtMs < BAR_SETTLE_MS) return false
        val audioSettled = audioEnded || (!audioStarted && elapsedMs >= AUDIO_START_WAIT_MS) || elapsedMs >= AUDIO_MAX_MS
        return audioSettled
    }

    /** Streams ayah 1:1 of the current reciter. Nothing is written to disk. Calls [onStarted] when sound starts and [onEnded] when it ends or fails. */
    class Basmala(private val context: Context, private val onStarted: () -> Unit, private val onEnded: () -> Unit) {
        @Volatile private var player: MediaPlayer? = null
        @Volatile private var stopped = false
        suspend fun start() {
            val url = withContext(Dispatchers.IO) { runCatching { Reciters.ensureLoaded(context); QuranComAudio.directAyahUrl(1, 1) }.getOrNull() }
            if (url == null || stopped) { onEnded(); return }
            runCatching {
                val p = MediaPlayer()
                player = p
                p.setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build())
                p.setDataSource(url)
                p.setOnPreparedListener { if (!stopped) { it.start(); onStarted() } else release() }
                p.setOnCompletionListener { release(); onEnded() }
                p.setOnErrorListener { _, _, _ -> release(); onEnded(); true }
                p.prepareAsync()
            }.onFailure { release(); onEnded() }
        }
        fun stop() { stopped = true; release() }
        private fun release() { runCatching { player?.release() }; player = null }
    }
}

@Composable
fun FirstOpenSetupScreen(onFinished: () -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    // The reciter of the streamed ayah is credited from the first frame, so the bottom block never shifts when sound starts.
    val reciterLine = remember { Reciters.ensureLoaded(context); "التلاوة: ${Reciters.byId(Reciters.currentId).label}" }
    val local by SetupProgress.localDone.collectAsState()
    val pages by SetupProgress.layoutPages.collectAsState()
    val layoutState by SetupProgress.layout.collectAsState()
    val fit = if (com.example.quranoffline.data.LineFitCache.ready.value) 1f else (com.example.quranoffline.data.LineFitCache.progress.value ?: 0f)
    var audioStarted by remember { mutableStateOf(false) }
    var audioEnded by remember { mutableStateOf(false) }
    var shown by remember { mutableFloatStateOf(0f) }
    shown = maxOf(shown, SetupProgress.fraction(local, pages, layoutState, fit)) // never goes backwards
    val animated by animateFloatAsState(shown, tween(350, easing = FastOutSlowInEasing), label = "setup-progress")

    val basmala = remember { FirstOpenSetup.Basmala(context, { audioStarted = true }, { audioEnded = true }) }
    LaunchedEffect(Unit) { basmala.start() }
    DisposableEffect(Unit) { onDispose { basmala.stop() } }

    var localAt by remember { mutableStateOf<Long?>(null) }
    LaunchedEffect(Unit) {
        val t0 = System.currentTimeMillis()
        while (true) {
            delay(100)
            val el = System.currentTimeMillis() - t0
            val l = SetupProgress.localDone.value
            val lay = SetupProgress.layout.value
            val fitNow = if (com.example.quranoffline.data.LineFitCache.ready.value) 1f else (com.example.quranoffline.data.LineFitCache.progress.value ?: 0f)
            if (SetupProgress.finished(l, lay, fitNow) && localAt == null) localAt = el
            if (FirstOpenSetup.mayClose(el, SetupProgress.finished(l, lay, fitNow), l >= SetupProgress.LOCAL_STEPS, audioStarted, audioEnded, localAt)) {
                LaunchTiming.mark(if (el >= FirstOpenSetup.HARD_MAX_MS) "setup closed by its ${FirstOpenSetup.HARD_MAX_MS} ms cap, unfinished: " + SetupProgress.unfinished(l, lay, fitNow)
                                  else "setup closed itself: all three done, bar at 100%, audio settled")
                break
            }
        }
        basmala.stop()
        FirstOpenSetup.markDone(context)
        onFinished()
    }
    SetupScreenContent(
        fraction = animated,
        reciterLine = reciterLine,
        iconBg = painterResource(R.drawable.ic_launcher_bg),
        iconFg = painterResource(R.drawable.ic_launcher_fg),
        iconFades = android.os.Build.VERSION.SDK_INT < 31,
    )
}
