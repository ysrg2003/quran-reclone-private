package com.example.quranoffline

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The enlarged-text (A+) page uses a Column with IntrinsicSize.Max. A SubcomposeLayout (BoxWithConstraints) inside it throws. Guard: the line view may use it only when preMeasure is true. */
class NoSubcomposeInIntrinsicTest {
    @Test fun lineViewUsesBoxWithConstraintsOnlyBehindPreMeasure() {
        val f = listOf("src/main/java", "app/src/main/java").map { File(it, "com/example/quranoffline/WordReferenceLineView.kt") }.first { it.isFile }
        val lines = f.readLines().filter { it.contains("BoxWithConstraints(") && !it.trim().startsWith("//") && !it.trim().startsWith("*") }
        assertEquals(1, lines.size)
        assertTrue(lines[0], lines[0].contains("if (preMeasure)"))
    }
    @Test fun sidewaysPageDisablesPreMeasure() {
        val f = listOf("src/main/java", "app/src/main/java").map { File(it, "com/example/quranoffline/MainActivity.kt") }.first { it.isFile }
        assertTrue(f.readText().contains("preMeasure = !sideways"))
    }
}
