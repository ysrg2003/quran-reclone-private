package com.example.quranoffline

import com.example.quranoffline.data.WordTimingRepository
import com.example.quranoffline.data.WordTimingRepository.Seg
import org.junit.Assert.*
import org.junit.Test

/**
 * v16: Quran.Foundation sends [startWord0, endWordExclusive, startMs, endMs]. In a few ayahs one row covers two
 * words (a word merged with the following pause), and in a few others a word row is missing. Both used to leave a
 * word without any window, which removed the highlight from the whole ayah.
 */
class SegmentExpansionTest {
    @Test fun mergedRowSplitsEvenlyAcrossBothWords() {
        assertEquals(listOf(Seg(1, 0, 500), Seg(2, 500, 1000)), WordTimingRepository.expand(listOf(intArrayOf(0, 2, 0, 1000))))
        assertEquals(listOf(Seg(1, 0, 5487 / 2), Seg(2, 5487 / 2, 5487)), WordTimingRepository.expand(listOf(intArrayOf(0, 2, 0, 5487))))
    }

    @Test fun missingHeadWordTakesTheOpeningGap() {
        assertEquals(listOf(Seg(1, 0, 200), Seg(2, 200, 2850)), WordTimingRepository.expand(listOf(intArrayOf(1, 2, 200, 2850))))
    }

    @Test fun interiorGapIsFilledBetweenNeighbours() {
        val out = WordTimingRepository.expand(listOf(intArrayOf(0, 1, 30, 5900), intArrayOf(2, 3, 6850, 7470)))
        assertEquals(listOf(Seg(1, 30, 5900), Seg(2, 5900, 6850), Seg(3, 6850, 7470)), out)
    }

    @Test fun everyWordHasOneWindowInTheKnownQfRows() {
        // 2:125 word 17 of 22 and 3:154 word 27 of 75 come back merged from the API.
        val tail = WordTimingRepository.expand(listOf(intArrayOf(16, 18, 34280, 37290), intArrayOf(18, 19, 37290, 38000))).filter { it.wordPos >= 17 }
        assertEquals(listOf(17, 18, 19), tail.map { it.wordPos })
        assertEquals(Seg(17, 34280, 35785), tail[0])
        assertEquals(Seg(18, 35785, 37290), tail[1])
        assertEquals(Seg(19, 37290, 38000), tail[2])
    }

    @Test fun malformedAndRepeatedRowsAreDropped() {
        assertTrue(WordTimingRepository.expand(listOf(intArrayOf(2, 2, 0, 100))).isEmpty())
        assertTrue(WordTimingRepository.expand(listOf(intArrayOf(0, 1, 500, 100))).isEmpty())
        assertEquals(1, WordTimingRepository.expand(listOf(intArrayOf(0, 1, 0, 400), intArrayOf(0, 1, 500, 900))).size)
    }
}
