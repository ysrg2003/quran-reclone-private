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

    @Test fun missingWordMeansNoTimingsAtAll() {
        assertTrue(ReferenceTimingRepository.fromSegments(listOf(Seg(1, 0, 500), Seg(3, 900, 1200)), 3).isEmpty())
        assertTrue(ReferenceTimingRepository.fromSegments(emptyList(), 2).isEmpty())
        assertTrue(ReferenceTimingRepository.fromSegments(listOf(Seg(1, 500, 100)), 1).isEmpty())
        assertTrue(ReferenceTimingRepository.fromSegments(listOf(Seg(1, 0, 10)), 0).isEmpty())
    }
}
