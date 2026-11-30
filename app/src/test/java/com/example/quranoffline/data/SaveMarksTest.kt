package com.example.quranoffline.data

import org.junit.Assert.assertEquals
import org.junit.Test

class SaveMarksTest {
    private fun up(m: List<SaveMark>, k: SaveMarkKind, ayah: Int, now: Long, id: String) =
        SaveMarkLogic.upsert(m, k, 2, ayah, 3, 0, now, id)

    @Test fun everySaveAddsARecordNewestFirst() {
        var m = SaveMarkLogic.upsert(emptyList(), SaveMarkKind.READ, 1, 1, 1, 0, 1000, "p1")
        m = SaveMarkLogic.upsert(m, SaveMarkKind.READ, 2, 1, 2, 0, 2000, "p2")
        val r = SaveMarkLogic.forKind(m, SaveMarkKind.READ)
        assertEquals(listOf(2, 1), r.map { it.page }); assertEquals(listOf("p2", "p1"), r.map { it.id })
    }

    @Test fun sameSessionDoesNotOverwrite() {
        var m = up(emptyList(), SaveMarkKind.HIFZ, 1, 1000, "a")
        m = up(m, SaveMarkKind.HIFZ, 5, 2000, "b")
        assertEquals(2, m.size); assertEquals(listOf(5, 1), SaveMarkLogic.forKind(m, SaveMarkKind.HIFZ).map { it.ayah })
        assertEquals(1000L, SaveMarkLogic.forKind(m, SaveMarkKind.HIFZ)[1].updatedAt)
    }

    @Test fun samePlaceAsNewestAddsNothing() {
        val m = up(emptyList(), SaveMarkKind.READ, 1, 1000, "a")
        assertEquals(m, up(m, SaveMarkKind.READ, 1, 5000, "b"))
    }

    @Test fun kindsAreSeparateAndNotCappedAtThree() {
        var m = emptyList<SaveMark>()
        for (i in 0 until 5) m = up(m, SaveMarkKind.HIFZ, i + 1, i * 3_600_000L, "h$i")
        m = up(m, SaveMarkKind.READ, 9, 10_000_000L, "r0")
        assertEquals(listOf(5, 4, 3, 2, 1), SaveMarkLogic.forKind(m, SaveMarkKind.HIFZ).map { it.ayah })
        assertEquals(1, SaveMarkLogic.forKind(m, SaveMarkKind.READ).size)
    }

    @Test fun codecRoundTrip() {
        val m = up(up(emptyList(), SaveMarkKind.HIFZ, 1, 1, "a"), SaveMarkKind.READ, 2, 2, "b")
        assertEquals(m, SaveMarkLogic.decode(SaveMarkLogic.encode(m)))
    }

    @org.junit.Test fun retentionCapDropsOldestPerKindOnSave() {
        var m = emptyList<SaveMark>()
        for (i in 1..6) m = SaveMarkLogic.upsert(m, SaveMarkKind.READ, 1, i, i, 0, i * 1000L, "r$i", keep = 4)
        m = SaveMarkLogic.upsert(m, SaveMarkKind.HIFZ, 2, 1, 2, 0, 9000L, "h1", keep = 4)
        val read = SaveMarkLogic.forKind(m, SaveMarkKind.READ)
        org.junit.Assert.assertEquals(listOf("r6", "r5", "r4", "r3"), read.map { it.id })
        org.junit.Assert.assertEquals(1, SaveMarkLogic.forKind(m, SaveMarkKind.HIFZ).size)
        // lowering the cap alone deletes nothing: only the next save trims
        org.junit.Assert.assertEquals(4, read.size)
    }
}

class CorrectedErrorGroupsTest {
    private fun e(id: String, surah: Int, t: Long) = CorrectedRecitationError(id, surah, 1, 0, "x", null, null, CorrectionKind.WRONG_WORD, t)

    @org.junit.Test fun groupsBySurahNewestFirstAndKeepsNewestSurahsWithAllTheirWords() {
        val all = listOf(e("a", 2, 1), e("b", 2, 2), e("c", 3, 3), e("d", 4, 4), e("f", 5, 5), e("g", 6, 6), e("h", 2, 7))
        val g = CorrectedErrorGroups.bySurah(all)
        org.junit.Assert.assertEquals(listOf(2, 6, 5, 4, 3), g.map { it.first })
        org.junit.Assert.assertEquals(3, g[0].second.size)
        val kept = CorrectedErrorGroups.keepNewestSurahs(all, 4)
        org.junit.Assert.assertEquals(setOf(2, 6, 5, 4), kept.map { it.surah }.toSet())
        org.junit.Assert.assertEquals(6, kept.size)
    }
}

class CorrectedErrorRecordingTest {
    private fun e(id: String, surah: Int, t: Long) = CorrectedRecitationError(id, surah, 1, 0, "x", "y", "x", CorrectionKind.WRONG_WORD, t)

    @org.junit.Test fun newTasmeeErrorIsRecordedAndShownUnderItsSurah() {
        val old = (1..4).map { e("o$it", it + 10, 100L + it) }
        val fresh = listOf(e("n1", 2, 5000), e("n2", 2, 5001))
        val merged = CorrectedErrorGroups.merge(old, fresh, 4, 20000)
        val g = CorrectedErrorGroups.bySurah(merged)
        org.junit.Assert.assertEquals(2, g.first().first)
        org.junit.Assert.assertEquals(listOf("n2", "n1"), g.first().second.map { it.id })
    }

    @org.junit.Test fun newErrorSurvivesEvenWithClockSkewAndSmallCap() {
        val old = (1..4).map { e("o$it", it + 10, 9_000_000L + it) } // "newer" than the new word
        val merged = CorrectedErrorGroups.merge(old, listOf(e("n1", 2, 5)), 1, 20000)
        org.junit.Assert.assertTrue(merged.any { it.id == "n1" })
    }

    @org.junit.Test fun repeatedAppendOfSameResultAddsNothing() {
        val a = listOf(e("n1", 2, 5))
        val m1 = CorrectedErrorGroups.merge(emptyList(), a, 4, 20000)
        org.junit.Assert.assertEquals(1, CorrectedErrorGroups.merge(m1, a, 4, 20000).size)
    }
}
