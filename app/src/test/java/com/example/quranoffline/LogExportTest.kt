package com.example.quranoffline

import com.example.quranoffline.data.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.ZipInputStream

class LogExportTest {
    private val t = ExportTable("الأخطاء", listOf("أ", "ب"), listOf(listOf("x<y & \"z\"", 5), listOf("\u0001ok", 7)))
    private fun entries(b: ByteArray): Map<String, String> {
        val m = mutableMapOf<String, String>()
        ZipInputStream(ByteArrayInputStream(b)).use { z -> while (true) { val e = z.nextEntry ?: break; m[e.name] = z.readBytes().toString(Charsets.UTF_8) } }
        return m
    }
    @Test fun xlsxHasPartsAndEscapes() {
        val o = ByteArrayOutputStream(); LogExport.writeXlsx(listOf(t, t.copy(title = "الأخطاء")), o)
        val e = entries(o.toByteArray())
        assertTrue(e.keys.containsAll(listOf("[Content_Types].xml", "_rels/.rels", "xl/workbook.xml", "xl/_rels/workbook.xml.rels", "xl/worksheets/sheet1.xml", "xl/worksheets/sheet2.xml")))
        assertTrue(e["xl/worksheets/sheet1.xml"]!!.contains("x&lt;y &amp; &quot;z&quot;"))
        assertTrue(e["xl/worksheets/sheet1.xml"]!!.contains("<v>5</v>"))
        assertTrue(!e["xl/worksheets/sheet1.xml"]!!.contains("\u0001"))
        assertTrue(e["xl/workbook.xml"]!!.contains("الأخطاء_2"))
    }
    @Test fun docxHasRtlTable() {
        val o = ByteArrayOutputStream(); LogExport.writeDocx("عنوان", listOf(t), o)
        val d = entries(o.toByteArray())["word/document.xml"]!!
        assertTrue(d.contains("<w:bidiVisual/>")); assertTrue(d.contains("عنوان")); assertEquals(3, Regex("<w:tr>").findAll(d).count())
    }
    @Test fun emptyTableDocxStillHasRow() {
        val o = ByteArrayOutputStream(); LogExport.writeDocx("t", listOf(ExportTable("a", listOf("x"), emptyList())), o)
        assertTrue(entries(o.toByteArray())["word/document.xml"]!!.contains("لا توجد بيانات"))
    }
    @Test fun columnNames() { /* via xlsx of 27 columns */
        val o = ByteArrayOutputStream(); LogExport.writeXlsx(listOf(ExportTable("w", (1..28).map { "h$it" }, emptyList())), o)
        val s = entries(o.toByteArray())["xl/worksheets/sheet1.xml"]!!
        assertTrue(s.contains("r=\"Z1\"")); assertTrue(s.contains("r=\"AA1\"")); assertTrue(s.contains("r=\"AB1\""))
    }
}

class LogExportRealDataTest {
    private val name: (Int) -> String = { "س$it" }
    @Test fun logTablesCarryEveryLogSectionWithRows() {
        val sessions = listOf(SessionSummary("a", 2, 30, 37, 90, 100, 4, 1_700_000_000_000L, "جلسة تسميع", 6))
        val marks = listOf(SaveMark("m", SaveMarkKind.HIFZ, 2, 30, 6, 4, 1_700_000_000_000L, 1_700_000_100_000L), SaveMark("r", SaveMarkKind.READ, 3, 1, 50, 0, 1L, 2L))
        val errors = listOf(CorrectedRecitationError("e", 2, 32, 3, "علم", "عالم", null, CorrectionKind.WRONG_WORD, 1_700_000_200_000L))
        val t = LogExport.logTables(sessions, marks, errors, name)
        assertEquals(3, t.size)
        assertEquals(listOf(2, 1, 1), t.map { it.rows.size }.let { listOf(it[0], it[1], it[2]) })
        assertTrue(t[0].title.contains("(2)")); assertTrue(t[2].title.contains("(1)"))
        assertEquals("س2", t[1].rows[0][1]); assertEquals("علم", t[2].rows[0][4])
        val o = ByteArrayOutputStream(); LogExport.writeXlsx(t, o)
        var found = false
        ZipInputStream(ByteArrayInputStream(o.toByteArray())).use { z -> while (true) { val e = z.nextEntry ?: break; if (e.name == "xl/worksheets/sheet1.xml") found = z.readBytes().toString(Charsets.UTF_8).contains("حفظ وتسميع") } }
        assertTrue(found)
    }
}

class ScopedExportTest {
    private val name: (Int) -> String = { "s$it" }
    private fun sess(id: String, label: String) = com.example.quranoffline.data.SessionSummary(id, 1, 1, 1, 0, 0, 0, 1L, label = label)
    private val sessions = listOf(sess("a", "جلسة تسميع 1:1"), sess("b", "مرجع قراءة 2:5"))
    private val marks = listOf(
        com.example.quranoffline.data.SaveMark("m1", com.example.quranoffline.data.SaveMarkKind.HIFZ, 1, 1, 1, 0, 1, 1),
        com.example.quranoffline.data.SaveMark("m2", com.example.quranoffline.data.SaveMarkKind.READ, 2, 5, 3, 0, 1, 2),
    )

    @org.junit.Test fun hifzExportHasOnlyTasmeeRecords() {
        val t = LogExport.scopedTables("hifz", sessions, marks, emptyList(), name)
        org.junit.Assert.assertEquals(1, t[0].rows.size); org.junit.Assert.assertEquals(1, t[1].rows.size)
        org.junit.Assert.assertEquals("جلسة تسميع 1:1", t[1].rows[0].last())
    }

    @org.junit.Test fun readExportHasOnlyReadingRecords() {
        val t = LogExport.scopedTables("read", sessions, marks, emptyList(), name)
        org.junit.Assert.assertEquals(1, t[0].rows.size); org.junit.Assert.assertEquals(1, t[1].rows.size)
        org.junit.Assert.assertEquals("مرجع قراءة 2:5", t[1].rows[0].last())
    }

    @org.junit.Test fun errorsExportIsItsOwnTable() {
        val t = LogExport.scopedTables("errors", sessions, marks, emptyList(), name)
        org.junit.Assert.assertEquals(1, t.size); org.junit.Assert.assertEquals(0, t[0].rows.size)
    }

    @org.junit.Test fun allExportHasEveryKind() {
        val t = LogExport.scopedTables("all", sessions, marks, emptyList(), name)
        org.junit.Assert.assertEquals(5, t.size)
        org.junit.Assert.assertEquals(2, t.sumOf { if (it.title.startsWith("علامات")) it.rows.size else 0 })
    }
}
