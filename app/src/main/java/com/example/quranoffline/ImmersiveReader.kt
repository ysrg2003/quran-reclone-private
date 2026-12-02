package com.example.quranoffline

import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import android.app.Activity
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.example.quranoffline.data.CorrectionSettings
import com.example.quranoffline.data.QuranUiState
import com.example.quranoffline.data.QuranViewModel
import com.example.quranoffline.data.RecitationInputMode

/**
 * Optional full-screen reader drawn over the normal app. Tap the page to show or hide the two bars.
 * Exit with the X button or Back; the normal screens underneath are untouched.
 */
@Composable
internal fun ImmersiveReader(
    state: QuranUiState,
    viewModel: QuranViewModel,
    onStartListening: () -> Unit,
    onExit: () -> Unit,
) {
    var barsVisible by rememberSaveable { mutableStateOf(true) }
    var pendingClear by remember { mutableStateOf<String?>(null) }
    var pendingSeen by remember { mutableStateOf(false) }
    var circleClosedFor by remember { mutableStateOf<List<Int>?>(null) }
    var radialCenter by remember { mutableStateOf(androidx.compose.ui.geometry.Offset.Zero) }
    var listenAnchor by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    var tasmeeRange by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    var infoAyah by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    var tafsirOpen by rememberSaveable { mutableStateOf(false) }
    val rootOrigin = remember { floatArrayOf(0f, 0f) } // v25.17: window position of the reader box
    val lastTouch = remember { floatArrayOf(0f, 0f) } // plain array: updating it never recomposes
    val clipboard = androidx.compose.ui.platform.LocalClipboardManager.current
    val context = LocalContext.current
    BackHandler {
        when {
            // An action that is running owns the first back press: it ends the action and puts the page back. Exiting the
            // reader here used to leave the text hidden with only the ayah numbers drawn, and the microphone running.
            infoAyah != null -> infoAyah = null
            tafsirOpen -> tafsirOpen = false
            state.listening || state.correctionPlaying || state.readerPlaying -> { viewModel.stopActiveAction(); barsVisible = true }
            state.selectedAyahIndices.isNotEmpty() -> viewModel.clearAyahSelection()
            else -> onExit()
        }
    }
    val view = LocalView.current
    val activity = LocalContext.current as? Activity
    DisposableEffect(Unit) {
        val window = activity?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }
        controller?.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller?.hide(WindowInsetsCompat.Type.systemBars())
        onDispose { controller?.show(WindowInsetsCompat.Type.systemBars()) }
    }
    val toggle = { barsVisible = !barsVisible }
    // v25.12: while an action runs (play, tasmee, info) a tap anywhere toggles the bars, and no new selection can start.
    // v25.15: only a REAL running action blocks a new selection. A stale pendingClear (action that never started) used to block long-press, so the circle never appeared.
    val actionBusy = infoAyah != null || tafsirOpen || state.readerPlaying || state.listening || state.correctionPlaying || state.openingBasmalaActive
    // v25.23 (user 31582294): the bars come back automatically when the action ends or is stopped.
    var wasBusy by remember { mutableStateOf(false) }
    // v25.25: any action start hides the bars; they return once the action has stayed finished for RESTORE_DELAY_MS (a brief busy->idle flicker no longer shows them).
    LaunchedEffect(actionBusy) {
        if (actionBusy) { barsVisible = BarsPolicy.onActionStarted(barsVisible); wasBusy = true }
        else if (wasBusy) { kotlinx.coroutines.delay(BarsPolicy.RESTORE_DELAY_MS); barsVisible = true; wasBusy = false }
    }
    val scroll = rememberScrollState()
    val ayahY = remember { HashMap<String, Int>() }
    // v25.26: when listening stops, return the page to its top so the surah header is not left clipped under the top bar (user 33950678).
    var wasListeningForScroll by remember { mutableStateOf(false) }
    LaunchedEffect(state.listening) {
        if (!state.listening && wasListeningForScroll) scroll.animateScrollTo(0)
        wasListeningForScroll = state.listening
    }
    // The shown page follows tasmee; start each new page at its top, then bring the ayah being recited into view.
    LaunchedEffect(state.currentPage) { scroll.scrollTo(0) }
    LaunchedEffect(state.currentAyahIndex, state.currentPage, state.listening) {
        if (!state.listening) return@LaunchedEffect
        val cur = state.allAyahs.getOrNull(state.currentAyahIndex) ?: return@LaunchedEffect
        kotlinx.coroutines.delay(80)
        ayahY["${cur.surah}:${cur.ayah}"]?.let { scroll.animateScrollTo((it - 260).coerceAtLeast(0)) }
    }
    val scale = state.correctionSettings.mushafTextScale
    Box(
        Modifier.fillMaxSize().onGloballyPositioned { val p = it.positionInWindow(); rootOrigin[0] = p.x; rootOrigin[1] = p.y }.background(LocalAppearance.current.paper).pointerInput(Unit) {
            awaitPointerEventScope {
                while (true) {
                    val e = awaitPointerEvent(androidx.compose.ui.input.pointer.PointerEventPass.Initial)
                    e.changes.firstOrNull()?.takeIf { it.pressed }?.let { lastTouch[0] = it.position.x + rootOrigin[0]; lastTouch[1] = it.position.y + rootOrigin[1] }
                }
            }
        },
    ) {
        Column(
            Modifier.fillMaxSize()
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { toggle() }
                .verticalScroll(scroll)
                .padding(horizontal = 2.dp),
        ) {
            // Tasmee/hide/results use the same word view as the memorization section, so colours, hide-ayahs,
            // only-spoken-words, opening basmala and long-press options follow exactly the same rules.
            val tasmeeView = state.listening || state.hidden || state.evaluation != null || state.openingBasmalaActive
            // v25.2: the mic-launched tasmee (listening, results, opening basmala) shows the current Hifz/Tasmee tab view (mushaf page);
            // the Reading screen's own hide with a selection keeps its old per-ayah view exactly as before.
            val tasmeeRunning = state.listening || state.evaluation != null || state.openingBasmalaActive
            if (tasmeeRunning) {
                MuqattaatOpeningCard(state, viewModel::startMemorizationFrom, viewModel::startMemorizationAfterOpening)
                if (state.hidden && state.listening && !state.currentSpokenWord.isNullOrBlank()) {
                    Text(
                        state.currentSpokenWord.orEmpty(),
                        modifier = Modifier.fillMaxWidth(), textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = LocalAppearance.current.readerText,
                    )
                }
                androidx.compose.runtime.CompositionLocalProvider(LocalRevealJudgedWhenHidden provides true) {
                MushafPageSurface(
                    pageAyahs = state.ayahs,
                    state = state,
                    onSetStart = viewModel::setMemorizationStart,
                    onMemorizeFromHere = viewModel::startMemorizationFrom,
                    onStartAfterOpening = viewModel::startMemorizationAfterOpening,
                    onPlayAyah = viewModel::playAyah,
                    onPlayBasmala = viewModel::playOpeningBasmala,
                    onReadFromHere = viewModel::playFromHere,
                    onReadSurahFromHere = viewModel::playSurahFromHere,
                    onPageChanged = viewModel::goToPage,
                    onBookmark = viewModel::saveBookmark,
                    onOpenReaderActions = {},
                    onOpenAyahActions = { _, _ -> },
                    textScale = scale,
                    onTapAyah = { s0, a0 -> if (actionBusy) toggle() else if (state.selectedAyahIndices.isEmpty() || circleClosedFor != state.selectedAyahIndices) viewModel.tapAyahSelection(s0, a0) },
                    onLongPressAyah = { surah, ayah -> if (!actionBusy) {
                        viewModel.beginAyahSelection(surah, ayah)
                        circleClosedFor = null; pendingClear = null; pendingSeen = false
                        radialCenter = androidx.compose.ui.geometry.Offset(lastTouch[0], lastTouch[1])
                    } },
                    onPlainTap = { barsVisible = BarsPolicy.afterTap(barsVisible, actionBusy, state.selectedAyahIndices.isEmpty()) },
                    onClearSelection = viewModel::clearAyahSelection,
                    fullBleed = true,
                    minHeightDp = (view.height / LocalDensity.current.density).toInt().coerceAtLeast(LocalConfiguration.current.screenHeightDp),
                )
                }
            } else if (LEGACY_PER_AYAH_TASMEE_VIEW && tasmeeView) { // v25.12 (user 30267678): the old per-ayah tasmee interface is gone; the reading interface is the only one
                val offsets = remember(state.ayahs) {
                    IntArray(state.ayahs.size).also { arr -> var o = 0; state.ayahs.forEachIndexed { k, a -> arr[k] = o; o += a.words.size } }
                }
                Column(
                    Modifier.fillMaxWidth().pointerInput(state.currentPage, state.totalPages) {
                        var drag = 0f
                        detectHorizontalDragGestures(
                            onDragStart = { drag = 0f },
                            onHorizontalDrag = { _, d -> drag += d },
                            onDragEnd = {
                                val t = com.example.quranoffline.data.pageAfterHorizontalSwipe(state.currentPage, state.totalPages, drag)
                                if (t != state.currentPage) viewModel.goToPage(t)
                                drag = 0f
                            },
                        )
                    },
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    MuqattaatOpeningCard(state, viewModel::startMemorizationFrom, viewModel::startMemorizationAfterOpening)
                    if (state.hidden && state.listening && !state.currentSpokenWord.isNullOrBlank()) {
                        Text(
                            state.currentSpokenWord.orEmpty(),
                            modifier = Modifier.fillMaxWidth(), textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                            style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = LocalAppearance.current.readerText,
                        )
                    }
                    val selKeys = remember(state.selectedAyahIndices, state.allAyahs) { state.selectedAyahIndices.mapNotNull { state.allAyahs.getOrNull(it)?.let { a -> a.surah to a.ayah } }.toSet() }
                    val tasmeeActive = state.listening || state.evaluation != null
                    // v23: with a selection the tasmee view shows only the selected ayahs (a copy of the tasmee tab for them).
                    val onlySelected = tasmeeActive && selKeys.isNotEmpty() && state.ayahs.any { (it.surah to it.ayah) in selKeys }
                    val pageKeys = remember(state.ayahs) { state.ayahs.map { it.surah to it.ayah } }
                    state.ayahs.forEachIndexed { index, ayah ->
                      if (onlySelected && (ayah.surah to ayah.ayah) !in selKeys) return@forEachIndexed
                      val blockStart = state.pageWordOffset + offsets.getOrElse(index) { 0 }
                      val holdsLive = ayah.ayah == 1 || state.currentSpokenWordIndex in blockStart until (blockStart + ayah.words.size)
                      Box(Modifier.onGloballyPositioned { ayahY["${ayah.surah}:${ayah.ayah}"] = it.positionInParent().y.toInt() }) {
                        AyahBlock(
                            ayah = ayah,
                            // With a selection, tasmee hides only the selected ayahs; the rest stay visible.
                            hidden = com.example.quranoffline.data.ayahHiddenInTasmee(state.hidden, selKeys, pageKeys, ayah.surah to ayah.ayah, tasmeeActive),
                            evaluation = state.evaluation,
                            openingBasmalaEvaluation = state.openingBasmalaEvaluation,
                            openingBasmalaWordIndex = state.openingBasmalaWordIndex,
                            wordOffset = state.pageWordOffset + offsets.getOrElse(index) { 0 },
                            listening = state.listening,
                            // v23.3: only the ayah that holds the word being said (and surah openings, for the basmala) gets the live word,
                            // so a recognizer update recomposes one block instead of every block on the page.
                            currentSpokenWord = if (holdsLive) state.currentSpokenWord else null,
                            currentSpokenWordIndex = if (holdsLive) state.currentSpokenWordIndex else -1,
                            onSetStart = viewModel::setMemorizationStart,
                            onMemorizeFromHere = viewModel::startMemorizationFrom,
                            onStartAfterOpening = viewModel::startMemorizationAfterOpening,
                            onPlayAyah = viewModel::playAyah,
                            onPlayBasmala = viewModel::playOpeningBasmala,
                            onReadFromHere = viewModel::playFromHere,
                            onPlainTap = { barsVisible = BarsPolicy.afterTap(barsVisible, actionBusy, state.selectedAyahIndices.isEmpty()) },
                        )
                      }
                    }
                }
            } else MushafPageSurface(
                pageAyahs = state.ayahs,
                state = state,
                onSetStart = viewModel::setMemorizationStart,
                onMemorizeFromHere = viewModel::startMemorizationFrom,
                onPlayAyah = viewModel::playAyah,
                onPlayBasmala = viewModel::playOpeningBasmala,
                onReadFromHere = viewModel::playFromHere,
                onReadSurahFromHere = viewModel::playSurahFromHere,
                onPageChanged = viewModel::goToPage,
                onBookmark = viewModel::saveBookmark,
                onOpenReaderActions = {},
                onOpenAyahActions = { _, _ -> },
                textScale = scale,
                onTapAyah = { s0, a0 -> if (actionBusy) toggle() else if (state.selectedAyahIndices.isEmpty() || circleClosedFor != state.selectedAyahIndices) viewModel.tapAyahSelection(s0, a0) },
                onLongPressAyah = { surah, ayah -> if (!actionBusy) {
                    viewModel.beginAyahSelection(surah, ayah)
                    circleClosedFor = null; pendingClear = null; pendingSeen = false
                        radialCenter = androidx.compose.ui.geometry.Offset(lastTouch[0], lastTouch[1])
                } },
                onPlainTap = { barsVisible = BarsPolicy.afterTap(barsVisible, actionBusy, state.selectedAyahIndices.isEmpty()) },
                onClearSelection = viewModel::clearAyahSelection,
                fullBleed = true,
                minHeightDp = (view.height / LocalDensity.current.density).toInt().coerceAtLeast(LocalConfiguration.current.screenHeightDp),
            )
        }
        // Selection stays while the chosen action runs and clears when it completes (user, v25.5).
        val actionActive = when (pendingClear) {
            "play" -> state.readerPlaying
            "tasmee" -> state.listening || state.evaluation != null || state.openingBasmalaEvaluation != null
            "info" -> infoAyah != null
            else -> false
        }
        LaunchedEffect(pendingClear, actionActive) {
            if (pendingClear == null) return@LaunchedEffect
            if (actionActive) pendingSeen = true
            else if (pendingSeen) { viewModel.clearAyahSelection(); pendingClear = null; pendingSeen = false }
            else if (BarsPolicy.pendingActionNeverStarted(actionActive, pendingSeen)) {
                // The action never started (offline microphone, failed playback): release the selection and the bars.
                kotlinx.coroutines.delay(BarsPolicy.ACTION_START_GRACE_MS)
                if (pendingClear != null && !actionActive) {
                    viewModel.clearAyahSelectionSilently(); pendingClear = null; pendingSeen = false; barsVisible = true
                }
            }
        }
        val firstSel = state.selectedAyahIndices.firstOrNull()?.let { state.allAyahs.getOrNull(it) }
        if (firstSel != null && circleClosedFor != state.selectedAyahIndices) {
            val rs = firstSel.surah; val ra = firstSel.ayah
            val shown = if (radialCenter == androidx.compose.ui.geometry.Offset.Zero) androidx.compose.ui.geometry.Offset(view.width * 0.85f + rootOrigin[0], view.height * 0.5f + rootOrigin[1]) else radialCenter
            // Actions use the whole selection (first to last selected ayah). The circle stays until its middle button is tapped.
            ActionsCircle(
                center = shown,
                btnDp = state.correctionSettings.selectionCircleDp,
                onMove = { radialCenter = it },
                onCloseAll = viewModel::clearAyahSelection,
                actions = listOf<Triple<androidx.compose.ui.graphics.vector.ImageVector, String, () -> Unit>>(
                    Triple(Icons.Default.PlayArrow, "استماع المحدد فقط") { viewModel.playSelectionOrAyah(rs, ra) },
                    Triple(Icons.Default.ContentCopy, "نسخ المحدد") { viewModel.ayahShareText(rs, ra)?.let { clipboard.setText(androidx.compose.ui.text.AnnotatedString(it)) } },
                    Triple(Icons.Default.Share, "مشاركة المحدد") {
                        viewModel.ayahShareText(rs, ra)?.let { t ->
                            val send = android.content.Intent(android.content.Intent.ACTION_SEND).setType("text/plain").putExtra(android.content.Intent.EXTRA_TEXT, t)
                            context.startActivity(android.content.Intent.createChooser(send, null))
                        }
                    },
                    Triple(Icons.Default.Bookmark, "حفظ علامة") { viewModel.saveBookmark(rs, ra) },
                    Triple(Icons.Default.Mic, "تسميع المحدد فقط") { if (state.listening) { viewModel.stopListening(revealText = true); if (state.readerPlaying) viewModel.stopReader(); viewModel.clearAyahSelection(); viewModel.clearTasmeeMarks(); pendingClear = null; pendingSeen = false } else { viewModel.prepareTasmeeForSelection(rs, ra); onStartListening() } },
                    Triple(Icons.Default.Info, "معلومات الآية") { infoAyah = rs to ra },
                    Triple(Icons.Default.MenuBook, "التفسير") { tafsirOpen = true },
                ).map { (ic, d, a) -> Triple(ic, d) {
                    circleClosedFor = state.selectedAyahIndices
                    barsVisible = false // user 29460087: top and bottom bars hide once an action is taken
                    a()
                    when (d) {
                        "استماع المحدد فقط" -> { pendingClear = "play"; pendingSeen = false }
                        "تسميع المحدد فقط" -> { pendingClear = "tasmee"; pendingSeen = false }
                        "معلومات الآية" -> { pendingClear = "info"; pendingSeen = true }
                        else -> { viewModel.clearAyahSelection(); pendingClear = null }
                    }
                } },
            )
        }
        tasmeeRange?.let { (ts, ta) ->
            TasmeeRangeSheet(
                state = state, surah = ts, ayah = ta, onDismiss = { tasmeeRange = null },
                onScope = { sc -> viewModel.prepareTasmeeRange(sc, ts, if (sc == com.example.quranoffline.data.ReaderScope.SURAH) 1 else ta); onStartListening() }, pageMode = true,
                onCustom = { s1, a1, s2, a2 -> viewModel.prepareTasmeeCustom(s1, a1, s2, a2); onStartListening() },
            )
        }
        infoAyah?.let { (s0, a0) -> AyahInfoDialog(state, s0, a0, onDismiss = { infoAyah = null }) }
        if (tafsirOpen) TafsirPageScreen(state = state, onDismiss = { tafsirOpen = false })
        listenAnchor?.let { (ls, la) ->
            ListenToSheet(
                state = state, surah = ls, ayah = la, onDismiss = { listenAnchor = null },
                onPlayAyah = viewModel::playAyah, onPlayScope = viewModel::playReaderScopeFromHere, onCustom = viewModel::playCustomRange,
            )
        }
        if (barsVisible) {
            Surface(
                color = LocalAppearance.current.primary.copy(alpha = 0.95f), contentColor = Color.White,
                modifier = Modifier.align(Alignment.TopCenter).fillMaxWidth().statusBarsPadding(),
            ) {
                Column(Modifier.padding(horizontal = 8.dp, vertical = 4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = onExit) { Icon(Icons.Default.FullscreenExit, "خروج من ملء الشاشة", tint = Color.White) }
                        Text(
                            "سورة ${state.metadata?.sura(state.selectedSurah)?.arabicName ?: state.selectedSurah} • صفحة ${state.currentPage} من ${state.totalPages}",
                            Modifier.weight(1f), fontWeight = FontWeight.Bold, color = Color.White,
                        )
                        IconButton(onClick = {
                            if (!state.hidden && state.selectedAyahIndices.isEmpty() && !state.listening && state.evaluation == null) {
                                android.widget.Toast.makeText(context, "حدّد آية أو أكثر أولاً (اضغط مطولاً على آية) ثم اضغط إخفاء", android.widget.Toast.LENGTH_LONG).show()
                            } else viewModel.toggleHidden()
                        }) {
                            Icon(if (state.hidden) Icons.Default.Visibility else Icons.Default.VisibilityOff, if (state.hidden) "إظهار الآيات" else "إخفاء الآيات", tint = Color.White)
                        }
                        IconButton(
                            enabled = scale > CorrectionSettings.MIN_MUSHAF_TEXT_SCALE,
                            onClick = { viewModel.updateCorrectionSettings { it.copy(mushafTextScale = scale - 0.1f) } },
                        ) { Text("A-", color = Color.White, fontWeight = FontWeight.Bold) }
                        IconButton(
                            enabled = scale < CorrectionSettings.MAX_MUSHAF_TEXT_SCALE,
                            onClick = { viewModel.updateCorrectionSettings { it.copy(mushafTextScale = scale + 0.1f) } },
                        ) { Text("A+", color = Color.White, fontWeight = FontWeight.Bold) }
                    }
                    Surface(color = Color.White, shape = androidx.compose.foundation.shape.RoundedCornerShape(12.dp)) { ReciterPicker(pageAyahs = state.ayahs.map { it.surah to it.ayah }) }
                }
            }
            Surface(
                color = LocalAppearance.current.primary.copy(alpha = 0.95f), contentColor = Color.White,
                modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().navigationBarsPadding(),
            ) {
                Column(Modifier.padding(horizontal = 8.dp, vertical = 4.dp)) {
                    if (state.notice.isNotBlank()) Text(state.notice, color = Color(0xFFD6EEE5), style = MaterialTheme.typography.labelMedium)
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceEvenly) {
                        IconButton(onClick = viewModel::nextPage, enabled = state.currentPage < state.totalPages) { Icon(Icons.Default.ChevronLeft, "الصفحة التالية", tint = Color.White) }
                        IconButton(onClick = {
                            if (state.readerPlaying) viewModel.stopReader()
                            else if (state.selectedAyahIndices.isNotEmpty()) viewModel.playSelectedAyahs()
                            else state.ayahs.firstOrNull()?.let { listenAnchor = it.surah to it.ayah }
                        }) {
                            Icon(if (state.readerPlaying) Icons.Default.Pause else Icons.Default.PlayArrow, if (state.readerPlaying) "إيقاف القراءة" else "تشغيل القراءة", tint = Color.White)
                        }
                        IconButton(onClick = {
                            if (state.listening) { viewModel.stopListening(revealText = true); if (state.readerPlaying) viewModel.stopReader(); viewModel.clearAyahSelection(); viewModel.clearTasmeeMarks(); circleClosedFor = null; pendingClear = null; pendingSeen = false }
                            else if (state.selectedAyahIndices.isNotEmpty()) {
                                state.allAyahs.getOrNull(state.selectedAyahIndices.first())?.let { viewModel.prepareTasmeeForSelection(it.surah, it.ayah); onStartListening() }
                            } else tasmeeRange = state.ayahs.firstOrNull()?.let { it.surah to it.ayah } ?: viewModel.tasmeeAnchor()
                        }) {
                            Icon(if (state.listening) Icons.Default.Stop else Icons.Default.Mic, if (state.listening) "إيقاف التسميع" else "بدء التسميع", tint = Color.White)
                        }
                        IconButton(onClick = viewModel::previousPage, enabled = state.currentPage > 1) { Icon(Icons.Default.ChevronRight, "الصفحة السابقة", tint = Color.White) }
                    }
                }
            }
        }
    }
}

/** v25.12: the old per-ayah tasmee view (AyahBlock list). Kept behind this switch only so the change is reversible. */
private const val LEGACY_PER_AYAH_TASMEE_VIEW = false
