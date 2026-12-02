package com.example.quranoffline.data

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * Real progress of the work the app does on its first open, read by the first-launch setup screen. Nothing here is a timer:
 * [localDone] counts finished checkpoints of the local load, [layoutPages] counts pages of the quran.com layout that have arrived.
 */
object SetupProgress {
    const val LOCAL_STEPS = 5
    enum class Layout { UNKNOWN, NOT_NEEDED, DOWNLOADING, FAILED, APPLIED }

    private val _localDone = MutableStateFlow(0)
    private val _layoutPages = MutableStateFlow(0)
    private val _layout = MutableStateFlow(Layout.UNKNOWN)
    val localDone: StateFlow<Int> = _localDone
    val layoutPages: StateFlow<Int> = _layoutPages
    val layout: StateFlow<Layout> = _layout

    fun localStep() { _localDone.value = minOf(LOCAL_STEPS, _localDone.value + 1) }
    fun layoutPage(done: Int) { _layoutPages.value = maxOf(_layoutPages.value, done) }
    fun layout(l: Layout) { _layout.value = l }

    /** 0..1. Local load is 60% of the bar, the layout download is the other 40% (or all of it counts as done when no download is needed). */
    fun fraction(local: Int, pages: Int, layout: Layout): Float {
        val a = 0.6f * (local.coerceIn(0, LOCAL_STEPS) / LOCAL_STEPS.toFloat())
        val b = when (layout) {
            Layout.UNKNOWN -> 0f
            Layout.NOT_NEEDED, Layout.FAILED, Layout.APPLIED -> 0.4f
            Layout.DOWNLOADING -> 0.38f * (pages.coerceIn(0, 604) / 604f)
        }
        return (a + b).coerceIn(0f, 1f)
    }

    /** The local part is finished when its last checkpoint is in; the layout part when it is no longer pending or downloading. */
    fun finished(local: Int, layout: Layout): Boolean = local >= LOCAL_STEPS && layout != Layout.UNKNOWN && layout != Layout.DOWNLOADING
}
