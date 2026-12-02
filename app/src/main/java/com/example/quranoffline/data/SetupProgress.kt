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

    /** 0..1 of the three things the screen waits for: local load 50%, layout download 25%, line-fit pass 25%. */
    fun fraction(local: Int, pages: Int, layout: Layout, fit: Float): Float {
        val a = 0.50f * (local.coerceIn(0, LOCAL_STEPS) / LOCAL_STEPS.toFloat())
        val b = 0.25f * when (layout) {
            Layout.UNKNOWN -> 0f
            Layout.NOT_NEEDED, Layout.FAILED, Layout.APPLIED -> 1f
            // Never claims the last sliver until the layout is actually applied, so 100% always means all three are done.
            Layout.DOWNLOADING -> (pages.coerceIn(0, 604) / 604f).coerceAtMost(0.98f)
        }
        val c = 0.25f * fit.coerceIn(0f, 1f)
        return (a + b + c).coerceIn(0f, 1f)
    }

    /** All three are done: local load, layout resolved (applied, not needed or failed), line-fit pass finished. */
    fun finished(local: Int, layout: Layout, fit: Float): Boolean =
        local >= LOCAL_STEPS && layout != Layout.UNKNOWN && layout != Layout.DOWNLOADING && fit >= 1f

    /** Names what is still running, for the log line when the screen's cap is what closes it. */
    fun unfinished(local: Int, layout: Layout, fit: Float): String {
        val parts = ArrayList<String>(3)
        if (local < LOCAL_STEPS) parts.add("local load ${local}/${LOCAL_STEPS}")
        if (layout == Layout.UNKNOWN || layout == Layout.DOWNLOADING) parts.add("layout download ($layout)")
        if (fit < 1f) parts.add("line-fit pass ${(fit * 100).toInt()}%")
        return if (parts.isEmpty()) "nothing" else parts.joinToString(", ")
    }

    /**
     * True while the first-open screen is on screen. Background work that used to run at the moment it closed (the layout download, the
     * whole-Quran line-fit pass) waits for this to go false and then a short settle, so the first frame of the real app is not fighting it.
     */
    @Volatile var setupActive: Boolean = false
    /** True if this launch showed the first-open screen at all, even after it closed: that launch defers the layout swap to the next launch. */
    @Volatile var setupShown: Boolean = false
}
