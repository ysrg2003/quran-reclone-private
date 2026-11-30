package com.example.quranoffline

import com.example.quranoffline.data.*
import org.junit.Assert.*
import org.junit.Test

class TafsirRowsTest {
    private val page = listOf(4 to 65, 4 to 66, 4 to 67, 4 to 68, 4 to 69)
    @Test fun groupShownOnceThenMembers() {
        val g = TafsirResult.Found("text", listOf("4:66", "4:67", "4:68"))
        val res = mapOf<String, TafsirResult?>("4:65" to TafsirResult.Found("a", listOf("4:65")), "4:66" to g, "4:67" to g, "4:68" to g, "4:69" to TafsirResult.Absent)
        val rows = Tafsir.rows(page, res)
        assertTrue(rows[0] is TafsirRow.Own)
        assertTrue(rows[1] is TafsirRow.Own); assertEquals(listOf("4:67", "4:68"), (rows[1] as TafsirRow.Own).sharedWith)
        assertEquals("4:66", (rows[2] as TafsirRow.Member).ownerKey); assertEquals("4:66", (rows[3] as TafsirRow.Member).ownerKey)
        assertTrue(rows[4] is TafsirRow.Missing)
    }
    @Test fun groupStartingOnEarlierPageStillShowsText() {
        val g = TafsirResult.Found("t", listOf("4:60", "4:61", "4:65"))
        val rows = Tafsir.rows(listOf(4 to 65), mapOf("4:65" to g))
        assertEquals("t", (rows[0] as TafsirRow.Own).text)
    }
    @Test fun groupNotListingAyahIsNotCovered() {
        val rows = Tafsir.rows(listOf(70 to 29), mapOf("70:29" to TafsirResult.Found("t", listOf("70:19", "70:28"))))
        assertTrue(rows[0] is TafsirRow.Missing)
    }
    @Test fun loadingAndFailure() {
        val rows = Tafsir.rows(listOf(1 to 1, 1 to 2), mapOf("1:2" to TafsirResult.Failed))
        assertTrue(rows[0] is TafsirRow.Loading); assertTrue(rows[1] is TafsirRow.Error)
    }
    @Test fun cleansHtml() {
        assertEquals("(اللهِ) علم\nثاني", Tafsir.cleanHtml("<span class=\"green\">(اللهِ)</span> علم<br/>ثاني"))
    }
    @Test fun fiveSelectedBooksWithDefault() {
        assertEquals(5, TafsirBooks.all.size); assertEquals(setOf(16, 90, 94, 93, 14), TafsirBooks.all.map { it.id }.toSet())
        assertEquals(16, TafsirBooks.byId(999).id)
    }
}
