package com.example.quranoffline

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import androidx.compose.animation.core.*
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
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

    /** True only on a fresh install that has not shown the screen yet. An app updated from an earlier version never sees it. */
    fun shouldShow(context: Context): Boolean {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (prefs.getBoolean(DONE, false)) return false
        val fresh = runCatching {
            val i = context.packageManager.getPackageInfo(context.packageName, 0)
            i.firstInstallTime == i.lastUpdateTime && !prefs.getBoolean("word_pack_prompt_done", false)
        }.getOrDefault(false)
        if (!fresh) prefs.edit().putBoolean(DONE, true).apply()
        return fresh
    }
    fun markDone(context: Context) { context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(DONE, true).apply() }

    const val MIN_SHOW_MS = 2_500L      // entrance animation always gets this long
    const val AUDIO_START_WAIT_MS = 3_000L // a stream that has not started by now is not waited for
    const val AUDIO_MAX_MS = 8_000L     // the screen never waits longer than this for the Basmala
    const val SETUP_MAX_MS = 25_000L    // after local load, a slow layout download continues in the background
    const val HARD_MAX_MS = 60_000L     // the screen never holds the app longer than this, whatever is still running

    /** Pure decision, tested: may the screen close now? */
    fun mayClose(elapsedMs: Long, setupFinished: Boolean, localFinished: Boolean, audioStarted: Boolean, audioEnded: Boolean, localFinishedAtMs: Long?): Boolean {
        if (elapsedMs >= HARD_MAX_MS) return true
        if (localFinished && localFinishedAtMs != null && elapsedMs - localFinishedAtMs >= SETUP_MAX_MS) return true
        if (!setupFinished || elapsedMs < MIN_SHOW_MS) return false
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
    val local by SetupProgress.localDone.collectAsState()
    val pages by SetupProgress.layoutPages.collectAsState()
    val layout by SetupProgress.layout.collectAsState()
    var audioStarted by remember { mutableStateOf(false) }
    var audioEnded by remember { mutableStateOf(false) }
    val target = SetupProgress.fraction(local, pages, layout)
    var shown by remember { mutableFloatStateOf(0f) }
    shown = maxOf(shown, target) // never goes backwards
    val animated by animateFloatAsState(shown, tween(350), label = "setup-progress")

    // Entrance: icon scales and fades in, text follows.
    val enter = remember { Animatable(0f) }
    val textIn = remember { Animatable(0f) }
    LaunchedEffect(Unit) { enter.animateTo(1f, spring(dampingRatio = 0.62f, stiffness = 120f)) }
    LaunchedEffect(Unit) { delay(350); textIn.animateTo(1f, tween(600)) }

    val basmala = remember { FirstOpenSetup.Basmala(context, { audioStarted = true }, { audioEnded = true }) }
    LaunchedEffect(Unit) { basmala.start() }
    DisposableEffect(Unit) { onDispose { basmala.stop() } }

    var localAt by remember { mutableStateOf<Long?>(null) }
    LaunchedEffect(Unit) {
        val t0 = System.currentTimeMillis()
        while (true) {
            delay(100)
            val el = System.currentTimeMillis() - t0
            val l = SetupProgress.localDone.value; val lay = SetupProgress.layout.value
            if (l >= SetupProgress.LOCAL_STEPS && localAt == null) localAt = el
            if (FirstOpenSetup.mayClose(el, SetupProgress.finished(l, lay), l >= SetupProgress.LOCAL_STEPS, audioStarted, audioEnded, localAt)) break
        }
        basmala.stop()
        FirstOpenSetup.markDone(context)
        onFinished()
    }

    val g = Color(0xFF1F5045)
    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF276456), g, Color(0xFF183D33)))), contentAlignment = Alignment.Center) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 40.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.size(132.dp).scale(0.6f + 0.4f * enter.value).alpha(enter.value.coerceIn(0f, 1f)).clip(RoundedCornerShape(30.dp))) {
                Image(painterResource(R.drawable.ic_launcher_bg), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                Image(painterResource(R.drawable.ic_launcher_fg), null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
            }
            Spacer(Modifier.height(28.dp))
            Column(Modifier.alpha(textIn.value), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("ترتيلك", color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Bold)
                Text("اقرأ وارتق ورتل", color = Color(0xFFD6EEE5), fontSize = 16.sp)
            }
            Spacer(Modifier.height(40.dp))
            LinearProgressIndicator(progress = { animated }, modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)), color = Color(0xFFE8D9A0), trackColor = Color(0x33FFFFFF))
            Spacer(Modifier.height(10.dp))
            Text("جارٍ تجهيز التطبيق… ${(animated * 100).toInt()}٪".replace(Regex("[0-9]")) { ('٠' + it.value.toInt() - '0'.code).toString() }, color = Color(0xFFD6EEE5), fontSize = 13.sp, textAlign = TextAlign.Center)
            Spacer(Modifier.height(28.dp))
            val credit = if (audioStarted) "التلاوة: ${Reciters.byId(Reciters.currentId).label}\nQuran data provided by Quran Foundation" else "Quran data provided by Quran Foundation"
            Text(credit, color = Color(0x99FFFFFF), fontSize = 11.sp, textAlign = TextAlign.Center)
        }
    }
}
