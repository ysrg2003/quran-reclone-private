package com.example.quranoffline

import com.example.quranoffline.data.ReferenceTimingRepository
import com.example.quranoffline.data.TimingSegment
import com.example.quranoffline.data.WordTimingRepository.Seg
import org.junit.Assert.*
import org.junit.Test

class ReferenceTimingFromSegmentsTest {
    @Test fun oneWindowPerWordInOrder() {
        val segs = listOf(Seg(1, 800, 1240), Seg(2, 1570, 1670), Seg(3, 2530, 2630), Seg(4, 2800, 6240))
        val out = ReferenceTimingRepository.fromSegments(segs, 4)
        assertEquals(listOf(TimingSegment(0, 1, 800, 1240), TimingSegment(1, 2, 1570, 1670), TimingSegment(2, 3, 2530, 2630), TimingSegment(3, 4, 2800, 6240)), out)
    }

    @Test fun repeatedWordKeepsFirstAndAyahMarkerIsIgnored() {
        val segs = listOf(Seg(1, 0, 500), Seg(2, 600, 900), Seg(2, 1000, 1300), Seg(3, 1400, 1800), Seg(4, 1900, 2000))
        val out = ReferenceTimingRepository.fromSegments(segs, 3)
        assertEquals(3, out.size)
        assertEquals(TimingSegment(1, 2, 600, 900), out[1])
    }

    /** v16: one word missing from the API no longer drops the whole ayah. */
    @Test fun interiorMissingWordTakesTheGap() {
        val out = ReferenceTimingRepository.fromSegments(listOf(Seg(1, 0, 500), Seg(3, 900, 1200)), 3)
        assertEquals(3, out.size)
        assertEquals(TimingSegment(1, 2, 500, 900), out[1])
        assertEquals(TimingSegment(2, 3, 900, 1200), out[2])
    }

    @Test fun missingHeadStartsAtZeroAndMissingTailExtendsByThePreviousWindow() {
        val head = ReferenceTimingRepository.fromSegments(listOf(Seg(2, 200, 2850)), 2)
        assertEquals(listOf(TimingSegment(0, 1, 0, 200), TimingSegment(1, 2, 200, 2850)), head)
        val tail = ReferenceTimingRepository.fromSegments(listOf(Seg(1, 1550, 2760), Seg(13, 24850, 26940)), 14)
        assertEquals(14, tail.size)
        assertTrue(tail[12].endMs > tail[12].startMs)
        assertEquals(tail[12].endMs, tail[13].startMs)
    }

    @Test fun nothingUsableMeansNoTimings() {
        assertTrue(ReferenceTimingRepository.fromSegments(emptyList(), 2).isEmpty())
        assertTrue(ReferenceTimingRepository.fromSegments(listOf(Seg(1, 500, 100)), 1).isEmpty())
        assertTrue(ReferenceTimingRepository.fromSegments(listOf(Seg(1, 0, 10)), 0).isEmpty())
    }
}
