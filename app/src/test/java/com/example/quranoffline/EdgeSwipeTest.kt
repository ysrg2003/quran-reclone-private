package com.example.quranoffline

import com.example.quranoffline.data.EdgeSwipeTracker
import com.example.quranoffline.data.pageAfterHorizontalSwipe
import org.junit.Assert.assertEquals
import org.junit.Test

class EdgeSwipeTest {
    @Test fun gestureThatScrolledThenHitTheEdgeDoesNotChangePage() {
        val t = EdgeSwipeTracker()
        t.onScroll(consumedX = 60f, availableX = 0f)
        t.onScroll(consumedX = 10f, availableX = 90f) // reached the edge in the same gesture
        t.onScroll(consumedX = 0f, availableX = 100f)
        assertEquals(5, pageAfterHorizontalSwipe(5, 604, t.finish()))
    }

    @Test fun separateSwipeAtTheEdgeChangesPage() {
        val t = EdgeSwipeTracker()
        t.onScroll(0f, 50f); t.onScroll(0f, 60f)
        assertEquals(6, pageAfterHorizontalSwipe(5, 604, t.finish()))
        // and the next gesture starts clean
        t.onScroll(20f, 0f)
        assertEquals(5, pageAfterHorizontalSwipe(5, 604, t.finish()))
    }
}
