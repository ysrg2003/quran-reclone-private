package com.example.quranoffline

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import org.junit.Assert.assertEquals
import org.junit.Test

class SelectionMarksTest {
    @Test fun tintSkipsMarkedWords() {
        val green = Color(0xFF5CB889); val yellow = Color(0xFFFFE08A)
        val base = buildAnnotatedString { append("0123456789"); addStyle(SpanStyle(background = green), 3, 5); addStyle(SpanStyle(background = green), 7, 8) }
        val out = buildAnnotatedString { append(base); paintSelectionAroundMarks(this, base, 0, 10, yellow) }
        val tint = out.spanStyles.filter { it.item.background == yellow }.map { it.start to it.end }
        assertEquals(listOf(0 to 3, 5 to 7, 8 to 10), tint)
        // the marks are still there and not covered by a later tint
        assertEquals(listOf(3 to 5, 7 to 8), out.spanStyles.filter { it.item.background == green }.map { it.start to it.end })
    }
    @Test fun noMarksTintsWholeRange() {
        val base = AnnotatedString("abcdef")
        val out = buildAnnotatedString { append(base); paintSelectionAroundMarks(this, base, 1, 5, Color.Yellow) }
        assertEquals(listOf(1 to 5), out.spanStyles.map { it.start to it.end })
    }
}
