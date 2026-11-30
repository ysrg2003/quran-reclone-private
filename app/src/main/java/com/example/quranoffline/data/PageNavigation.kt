package com.example.quranoffline.data

/**
 * Maps physical horizontal movement to mushaf pages.
 * The user's requested reading direction is literal: left/north swipe = previous,
 * right swipe = next, while page numbers still increase from 1 to 604.
 */
fun pageAfterHorizontalSwipe(currentPage: Int, totalPages: Int, dragAmount: Float, threshold: Float = 80f): Int {
    val current = currentPage.coerceIn(1, totalPages.coerceAtLeast(1))
    return when {
        dragAmount <= -threshold -> (current - 1).coerceAtLeast(1)
        dragAmount >= threshold -> (current + 1).coerceAtMost(totalPages.coerceAtLeast(1))
        else -> current
    }
}

/**
 * v25.56: enlarged text scrolls sideways inside the page. Scrolling is one gesture; a page change needs a SEPARATE swipe that starts
 * when there is nothing left to scroll. A gesture that scrolled at all never changes the page, even if it reaches the edge.
 */
class EdgeSwipeTracker {
    private var overshoot = 0f
    private var scrolled = false

    fun onScroll(consumedX: Float, availableX: Float) {
        if (kotlin.math.abs(consumedX) > 0.5f) scrolled = true
        else if (!scrolled) overshoot += availableX
    }

    /** Drag amount to hand to [pageAfterHorizontalSwipe] at the end of the gesture (0 when the gesture scrolled). Resets the gesture. */
    fun finish(): Float {
        val r = if (scrolled) 0f else overshoot
        overshoot = 0f; scrolled = false
        return r
    }
}
