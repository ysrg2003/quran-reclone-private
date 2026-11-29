package com.example.quranoffline

import com.example.quranoffline.data.displayText
import androidx.compose.foundation.clickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.quranoffline.data.QuranAyah
import com.example.quranoffline.data.QuranUiState
import com.example.quranoffline.data.WordReferenceLine
import com.example.quranoffline.data.WordStatus
import com.example.quranoffline.data.selectionKey

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun WordReferenceLineView(
    line: WordReferenceLine,
    state: QuranUiState,
    pageAyahs: List<QuranAyah>,
    textScale: Float,
    ayahsByKey: Map<String, QuranAyah>,
    pageAyahsByKey: Map<String, QuranAyah>,
    ayahIndexByKey: Map<String, Int>,
    wordOffsets: List<Int>,
    selectedIndices: Set<Int>,
    onPlayBasmala: (Int) -> Unit,
    onSetStart: (Int, Int, Int, Boolean) -> Unit,
    onMemorizeFromHere: (Int, Int) -> Unit,
    onPlayAyah: (Int, Int) -> Unit,
    onReadFromHere: (Int, Int) -> Unit,
    onReadSurahFromHere: (Int, Int) -> Unit,
    onBookmark: (Int, Int) -> Unit,
    onOpenAyahActions: (Int, Int) -> Unit,
    onTapAyah: (Int, Int) -> Unit,
    onLongPressAyah: (Int, Int) -> Unit,
    onPlainTap: (() -> Unit)? = null,
    showCircle: Boolean = false,
    circleDp: Int = 20,
    onClearSelection: () -> Unit = {},
    /** v24.1: pages 1 and 2 only (user 26214871): centred text, no stretch to full width. */
    centered: Boolean = false,
) {
    val ayahs = androidx.compose.runtime.remember(line, ayahsByKey, pageAyahsByKey) {
        line.ayahKeys.mapNotNull { key -> ayahsByKey[key] ?: pageAyahsByKey[key] }
    }
    val primary = ayahs.firstOrNull()
    val background = when {
        else -> Color.Transparent
    }
    val fontSize = (22f * textScale).sp
    val appearance = LocalAppearance.current
    val textColor = appearance.readerText
    val revealJudged = LocalRevealJudgedWhenHidden.current

    when (line.type) {
        "sura" -> Box(
            Modifier.fillMaxWidth().padding(vertical = 4.dp).drawBehind {
                val teal = Color(0xFF1F7A74); val gold = Color(0xFFC9A55B)
                val w = size.width; val h = size.height
                val r = androidx.compose.ui.geometry.CornerRadius(h * 0.22f, h * 0.22f)
                drawRoundRect(Color(0xFFE6F2EF), cornerRadius = r)
                drawRoundRect(teal, cornerRadius = r, style = androidx.compose.ui.graphics.drawscope.Stroke(width = 3.dp.toPx()))
                val inset = 5.dp.toPx()
                drawRoundRect(gold, topLeft = androidx.compose.ui.geometry.Offset(inset, inset), size = androidx.compose.ui.geometry.Size(w - 2 * inset, h - 2 * inset), cornerRadius = r, style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.5.dp.toPx()))
                val rad = h * 0.26f
                drawCircle(teal, rad, androidx.compose.ui.geometry.Offset(h * 0.55f, h / 2))
                drawCircle(gold, rad * 0.55f, androidx.compose.ui.geometry.Offset(h * 0.55f, h / 2))
                drawCircle(teal, rad, androidx.compose.ui.geometry.Offset(w - h * 0.55f, h / 2))
                drawCircle(gold, rad * 0.55f, androidx.compose.ui.geometry.Offset(w - h * 0.55f, h / 2))
            }.padding(vertical = 10.dp),
            contentAlignment = androidx.compose.ui.Alignment.Center,
        ) {
            Text(
                text = line.text,
                fontFamily = WordReferenceFontFamily,
                fontSize = (24f * textScale).sp,
                color = Color(0xFF123F35),
                textAlign = TextAlign.Center,
                softWrap = false,
            )
        }
        "bismillah" -> Box(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
            Text(
                text = line.text,
                modifier = Modifier.fillMaxWidth()
                    .background(if (appearance.darkPaper) Color(0xFF22332D) else Color(0xFFFFF7E8))
                    .combinedClickable(
                        onClick = { pageAyahs.firstOrNull()?.let { onPlayBasmala(it.surah) } },
                        onLongClick = { pageAyahs.firstOrNull()?.let { onPlayBasmala(it.surah) } },
                    )
                    .padding(vertical = 8.dp),
                fontFamily = WordReferenceFontFamily,
                fontSize = fontSize,
                color = textColor,
                textAlign = TextAlign.Center,
                softWrap = false,
            )
        }
        "footer" -> Text(
            text = line.text,
            modifier = Modifier.fillMaxWidth().then(if (onPlainTap != null) Modifier.clickable { onPlainTap() } else Modifier).padding(top = 8.dp),
            fontFamily = WordReferenceFontFamily,
            fontSize = 11.sp,
            color = Color(0xFF8A806D),
            textAlign = TextAlign.Center,
            softWrap = false,
        )
        else -> {
            val segments = androidx.compose.runtime.remember(line) { com.example.quranoffline.data.ayahSegments(line) }
            val layoutHolder = androidx.compose.runtime.remember { arrayOfNulls<androidx.compose.ui.text.TextLayoutResult>(1) }
            val fitState = androidx.compose.runtime.remember(line, textScale) { androidx.compose.runtime.mutableFloatStateOf(1f) }
            // v25.13: full-line fit. fitState = horizontal stretch (0.92..1.12); fontFit shrinks the font when even 0.92 overflows;
            // spacePx widens the spaces between words when the line is still short. Never changes the text or the line breaks.
            val fontFit = androidx.compose.runtime.remember(line, textScale) { androidx.compose.runtime.mutableFloatStateOf(1f) }
            val spacePx = androidx.compose.runtime.remember(line, textScale) { androidx.compose.runtime.mutableFloatStateOf(0f) }
            val boostState = androidx.compose.runtime.remember(line, textScale) { androidx.compose.runtime.mutableFloatStateOf(1f) }
            val nSpaces = androidx.compose.runtime.remember(line) { line.text.count { it == ' ' } }
            val densityNow = androidx.compose.ui.platform.LocalDensity.current
            val tapCb = androidx.compose.runtime.rememberUpdatedState(Triple(onPlainTap, onTapAyah, onOpenAyahActions))
            val anySelected = selectedIndices.isNotEmpty()
            val selNow = androidx.compose.runtime.rememberUpdatedState(anySelected)
            val primaryNow = androidx.compose.runtime.rememberUpdatedState(primary)
            fun hitAyah(x: Float, y: Float, width: Int): QuranAyah? {
                val r = layoutHolder[0]
                val f = fitState.floatValue
                val tx = width - (width - x) / f // undo the right-anchored horizontal stretch
                val off = r?.getOffsetForPosition(androidx.compose.ui.geometry.Offset(tx, y.coerceAtLeast(0f)))
                val key = if (off != null) com.example.quranoffline.data.ayahKeyAtOffset(segments, off) else null
                return key?.let { ayahsByKey[it] ?: pageAyahsByKey[it] } ?: primaryNow.value
            }
            androidx.compose.foundation.layout.BoxWithConstraints(
            Modifier.fillMaxWidth()
                .background(background)
                .pointerInput(line) {
                    detectTapGestures(
                        onTap = { o ->
                            val (plain, tapAyah, openActions) = tapCb.value
                            if (plain != null && !selNow.value) plain()
                            else (hitAyah(o.x, o.y, size.width)?.let { a -> if (selNow.value) tapAyah(a.surah, a.ayah) else openActions(a.surah, a.ayah) } ?: plain?.invoke())
                        },
                        onLongPress = { o -> hitAyah(o.x, o.y, size.width)?.let { onLongPressAyah(it.surah, it.ayah) } },
                    )
                }
                .padding(vertical = 2.dp),
        ) {
            // v25.28: seed the SAME v25.14 fit values before the first frame (memoised per width/scale/text; measured synchronously once), so a page never draws unfitted and then snaps.
            if (!centered) {
                val tm = androidx.compose.ui.text.rememberTextMeasurer()
                val wPx = constraints.maxWidth
                androidx.compose.runtime.remember(line, textScale, wPx, densityNow.density, densityNow.fontScale) {
                    if (wPx > 0 && wPx < 100000) {
                        val mk = "$wPx|${densityNow.density}|${densityNow.fontScale}|$textScale|${line.text}"
                        var v = FitMemo.map[mk]
                        if (v == null) {
                            val nat = runCatching {
                                val r = tm.measure(AnnotatedString(line.text), androidx.compose.ui.text.TextStyle(fontFamily = WordReferenceFontFamily, fontSize = fontSize), softWrap = false, maxLines = 1)
                                r.getLineRight(0) - r.getLineLeft(0)
                            }.getOrDefault(0f)
                            if (nat > 0f) { v = FitMemo.compute(nat, wPx.toFloat(), nSpaces, densityNow.density); FitMemo.map[mk] = v }
                        }
                        if (v != null) { fitState.floatValue = v[0]; fontFit.floatValue = v[1]; spacePx.floatValue = v[2]; boostState.floatValue = v[3] }
                    }
                    0
                }
            }
            // Justify: measure the natural ink width once per line/size and stretch it to the full row width (clamped).
            val selectedKeys = androidx.compose.runtime.remember(selectedIndices, segments, ayahIndexByKey) {
                segments.filter { ayahIndexByKey[it.first]?.let(selectedIndices::contains) == true }
            }
            val playKey = state.readerCurrentKey
            val playing = androidx.compose.runtime.remember(segments, playKey) { if (playKey == null) emptyList() else segments.filter { it.first == playKey } }
            Text(
                text = withSpaceSpacing(androidx.compose.runtime.remember(line, state.evaluation, state.hidden, revealJudged, state.selectedAyahIndices, state.listening, state.currentAyahIndex, state.readerWordIndex, ayahsByKey, ayahIndexByKey, wordOffsets, selectedKeys, playing) {
                    val base = annotatedWordReferenceLine(line, state, ayahsByKey, ayahIndexByKey, wordOffsets, textColor, revealJudged)
                    if (selectedKeys.isEmpty() && playing.isEmpty()) base else buildAnnotatedString {
                        append(base)
                        // v25.18: the selection tint used to be painted OVER the green/red word marks (so tasmee on a selection showed no marks). Paint it only where no mark exists.
                        selectedKeys.forEach { (_, st, en) -> paintSelectionAroundMarks(this, base, st, en, appearance.selectedHighlight) }
                        playing.forEach { (_, st, en) -> if (en > st) addStyle(SpanStyle(background = appearance.playingHighlight), st, en) }
                        // v25.10: same look as tasmee: words already recited in the playing ayah get the tasmee 'matched' colour, following the reciter's audio
                        if (state.readerWordIndex >= 0 && playKey != null) playingWordSpans(line, ayahsByKey[playKey], playKey, state.readerWordIndex).forEach { (st, en) -> addStyle(SpanStyle(background = Color(0xFF5CB889).copy(alpha = 0.34f)), st, en) }
                    }
                }, with(densityNow) { spacePx.floatValue.toSp() }),
                onTextLayout = { r ->
                    layoutHolder[0] = r
                    if (!centered && r.lineCount == 1 && r.size.width > 0) {
                        val ink = r.getLineRight(0) - r.getLineLeft(0)
                        val natural = (ink - spacePx.floatValue * nSpaces) / fontFit.floatValue // ink at font multiplier 1, no extra spacing
                        if (natural > 0f) {
                            // v25.14: the font follows the real available width (measured here, per line, at runtime), so every phone,
                            // tablet, rotation or split-screen starts from the same proportions; the rest is fitted per line.
                            val wDp = r.size.width / densityNow.density
                            val boost = (wDp / 368f).coerceIn(0.7f, 1.9f)
                            val total = r.size.width / (natural * boost)
                            val sx = total.coerceIn(0.92f, 1.12f)
                            val fs = if (total < 0.92f) total / 0.92f else 1f
                            val m = boost * fs
                            if (kotlin.math.abs(boost - boostState.floatValue) > 0.004f) boostState.floatValue = boost
                            val extra = if (total > 1.12f && nSpaces > 0 && total <= 1.8f) (r.size.width / 1.12f - natural * m) / nSpaces else 0f
                            if (kotlin.math.abs(m - fontFit.floatValue) > 0.004f) fontFit.floatValue = m
                            if (kotlin.math.abs(sx - fitState.floatValue) > 0.004f) fitState.floatValue = sx
                            if (kotlin.math.abs(extra - spacePx.floatValue) > 0.5f) spacePx.floatValue = extra
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth().graphicsLayer {
                    scaleX = if (centered) 1f else fitState.floatValue; transformOrigin = androidx.compose.ui.graphics.TransformOrigin(1f, 0.5f)
                },
                fontFamily = WordReferenceFontFamily,
                fontSize = if (centered) fontSize else fontSize * fontFit.floatValue,
                color = if (state.hidden && !revealJudged) Color.Transparent else textColor,
                textAlign = if (centered) TextAlign.Center else TextAlign.Right,
                lineHeight = (34f * textScale * (if (centered) 1f else boostState.floatValue)).sp,
                softWrap = false,
            )
        }
        }
    }
}

/**
 * Adds background spans only; the returned text is byte-for-byte the same as
 * the Word-derived line. Missing word ranges are intentionally skipped because
 * this baseline layout has ayah ranges, not a trusted word-coordinate map.
 */
internal fun annotatedWordReferenceLine(line: WordReferenceLine, state: QuranUiState): AnnotatedString {
    val ayahsByKey = state.allAyahs.associateBy { it.selectionKey() }
    val indexes = state.allAyahs.mapIndexed { index, ayah -> ayah.selectionKey() to index }.toMap()
    return annotatedWordReferenceLine(line, state, ayahsByKey, indexes, buildWordOffsets(state.allAyahs))
}

private fun annotatedWordReferenceLine(
    line: WordReferenceLine,
    state: QuranUiState,
    ayahsByKey: Map<String, QuranAyah>,
    ayahIndexByKey: Map<String, Int>,
    wordOffsets: List<Int>,
    revealColor: Color = Color(0xFF123F35),
    revealJudged: Boolean = false,
): AnnotatedString {
    val shownText = line.displayText()
    if (line.type != "ayah") return AnnotatedString(shownText)
    // Reading tab page and the plain hide keep the old behaviour (whole line transparent by the caller, no colouring).
    if (state.hidden && !revealJudged) return AnnotatedString(shownText)
    val evaluation = state.evaluation
    // v25.3: while tasmee runs on a selection, only the selected ayahs are hidden (judged words reveal); the rest of the page stays visible.
    val selKeys: Set<String>? = if (revealJudged && (state.listening || evaluation != null) && state.selectedAyahIndices.isNotEmpty())
        state.selectedAyahIndices.mapNotNull { state.allAyahs.getOrNull(it)?.selectionKey() }.toSet() else null
    val hiddenMode = state.hidden && selKeys == null
    if (!hiddenMode && selKeys == null) {
        if (evaluation == null) return AnnotatedString(shownText)
    }
    val ranges = mutableListOf<Triple<Int, Int, Color>>()
    val visible = mutableListOf<Pair<Int, Int>>()
    val blank = mutableListOf<Pair<Int, Int>>()   // selection tasmee: only these ranges are hidden, the rest of the page stays visible
    val judgedAll = HashMap<String, Boolean>()
    val spans = com.example.quranoffline.data.lineWordSpans(line, ayahsByKey)
    (line.ayahKeys + spans.keys).distinct().forEach { key ->
        val ayah = ayahsByKey[key] ?: return@forEach
        val ayahIndex = ayahIndexByKey[key] ?: return@forEach
        val inSel = selKeys == null || key in selKeys
        var allJudged = true
        ayah.words.forEachIndexed { localIndex, _ ->
            val st = evaluation?.words?.getOrNull(wordOffsets.getOrNull(ayahIndex)?.plus(localIndex) ?: -1)?.status
            if (!(st != null && st != WordStatus.UNCERTAIN)) allJudged = false
        }
        (spans[key] ?: emptyList()).forEach { (localIndex, start, end) ->
            val word = ayah.words.getOrNull(localIndex) ?: return@forEach
            val wordEval = evaluation?.words?.getOrNull(wordOffsets.getOrNull(ayahIndex)?.plus(localIndex) ?: -1)
            val status = wordEval?.status
            val color = statusHighlightColor(status)
            if (color != null && inSel) ranges += Triple(start, end, color)
            val show = if (selKeys != null) false else (!hiddenMode || com.example.quranoffline.data.WordDisplayRules.pageWordVisible(true, status, wordEval?.observed != null))
            if (show) visible += start to end
            if (selKeys != null && inSel && !com.example.quranoffline.data.WordDisplayRules.pageWordVisible(true, status, wordEval?.observed != null)) blank += start to end
        }
        // The ayah is finished when all its words are judged, or the recitation has moved on past it.
        val passed = (state.listening || evaluation != null) && state.currentAyahIndex > ayahIndex
        judgedAll[key] = allJudged || passed
    }
    // The ayah-end number is always visible, also while the ayah text is hidden.
    val numberSpans = if (selKeys != null) emptyList() else line.ayahNumbers.mapNotNull { n ->
        val key = line.ayahKeys.firstOrNull { it.substringAfter(':').toIntOrNull() == n.number } ?: return@mapNotNull null
        n.start to n.end   // v25.4 (user 28993633): the ayah number is never hidden
    }
    val blankNumbers = emptyList<Pair<Int, Int>>()
    return buildAnnotatedString {
        append(shownText)
        if (hiddenMode) {
            addStyle(SpanStyle(color = Color.Transparent), 0, shownText.length)
            visible.forEach { (a, b) -> addStyle(SpanStyle(color = revealColor), a, b) }
            numberSpans.forEach { (a, b) -> addStyle(SpanStyle(color = revealColor), a.coerceIn(0, shownText.length), b.coerceIn(0, shownText.length)) }
        }
        (blank + blankNumbers).forEach { (a, b) -> addStyle(SpanStyle(color = Color.Transparent), a.coerceIn(0, shownText.length), b.coerceIn(0, shownText.length)) }
        ranges.forEach { (start, end, color) -> addStyle(SpanStyle(background = color.copy(alpha = 0.34f)), start, end) }
    }
}

internal fun buildWordOffsets(ayahs: List<QuranAyah>): List<Int> {
    val offsets = ArrayList<Int>(ayahs.size + 1)
    var offset = 0
    ayahs.forEach { ayah ->
        offsets += offset
        offset += ayah.words.size
    }
    offsets += offset
    return offsets
}

private fun statusHighlightColor(status: WordStatus?): Color? = when (status) {
    WordStatus.MATCHED -> Color(0xFF5CB889)
    WordStatus.MISSING, WordStatus.EXTRA_OR_UNEXPECTED -> Color(0xFFEF767A)
    WordStatus.UNCERTAIN, null -> null
}

/** v23: very small gap between the page text and the four screen edges in the full-screen reader (user, 15:53). 0 gives edge-to-edge text. */
internal const val READER_EDGE_MARGIN_DP = 12

/** True only inside the Hifz/Tasmee tab: a hidden page reveals the words already said or judged. */
val LocalRevealJudgedWhenHidden = androidx.compose.runtime.compositionLocalOf { false }

/** v25.10: character spans of words 0..[wordIndex] of [ayah] that sit on this mushaf line (tasmee-style "already recited" words). */
private fun playingWordSpans(line: WordReferenceLine, ayah: QuranAyah?, key: String, wordIndex: Int): List<Pair<Int, Int>> {
    if (ayah == null) return emptyList()
    return com.example.quranoffline.data.lineWordSpans(line, mapOf(key to ayah))[key].orEmpty().filter { it.first <= wordIndex }.map { it.second to it.third }
}

/** v25.13: widen the spaces between words by [extra] so a short line fills the width. */
private fun withSpaceSpacing(base: androidx.compose.ui.text.AnnotatedString, extra: androidx.compose.ui.unit.TextUnit): androidx.compose.ui.text.AnnotatedString {
    if (extra.value <= 0f) return base
    return androidx.compose.ui.text.buildAnnotatedString {
        append(base)
        base.text.forEachIndexed { i, c -> if (c == ' ') addStyle(SpanStyle(letterSpacing = extra), i, i + 1) }
    }
}

/** v25.22: paints the selection tint on [st, en) only where [base] has no background mark (green/red word marks must stay visible). */
internal fun paintSelectionAroundMarks(b: AnnotatedString.Builder, base: AnnotatedString, st: Int, en: Int, tint: Color) {
    val marked = base.spanStyles.filter { it.item.background != Color.Unspecified }.map { it.start to it.end }.sortedBy { it.first }
    var cur = st
    marked.forEach { (a, e) -> if (e > cur && a < en) { if (a > cur) b.addStyle(SpanStyle(background = tint), cur, a); cur = maxOf(cur, e) } }
    if (cur < en) b.addStyle(SpanStyle(background = tint), cur, en)
}

/** v25.28: the exact v25.14 fit formula, memoised in memory so a revisited page starts from its final values. */
internal object FitMemo {
    val map = java.util.concurrent.ConcurrentHashMap<String, FloatArray>()
    /** returns [sx, fontMultiplier, extraSpacePx, boost] */
    fun compute(natural: Float, wPx: Float, nSpaces: Int, density: Float): FloatArray {
        val boost = (wPx / density / 368f).coerceIn(0.7f, 1.9f)
        val total = wPx / (natural * boost)
        val sx = total.coerceIn(0.92f, 1.12f)
        val fs = if (total < 0.92f) total / 0.92f else 1f
        val m = boost * fs
        val extra = if (total > 1.12f && nSpaces > 0 && total <= 1.8f) (wPx / 1.12f - natural * m) / nSpaces else 0f
        return floatArrayOf(sx, m, extra, boost)
    }
}
