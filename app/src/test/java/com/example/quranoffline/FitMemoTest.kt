package com.example.quranoffline

import org.junit.Assert.assertEquals
import org.junit.Test

class FitMemoTest {
    // Values below are what the inline v25.14 formula gives (boost=wDp/368, sx clamp .92..1.12, font shrink, space widening).
    @Test fun fullLine() { val v = FitMemo.compute(1000f, 1056f, 6, 2.75f); assertEquals(1.0f * 1056f / (1000f * (1056f / 2.75f / 368f)), 1.0f * 1056f / (1000f * v[3]), 1e-4f); assertEquals(v[3], v[1], 1e-6f); assertEquals(0f, v[2], 1e-6f) }
    @Test fun tooWideShrinksFont() { val v = FitMemo.compute(1500f, 1056f, 6, 2.75f); assertEquals(0.92f, v[0], 1e-6f); assertEquals(true, v[1] < v[3]) }
    @Test fun shortWidensSpaces() { val v = FitMemo.compute(700f, 1056f, 6, 2.75f); assertEquals(1.12f, v[0], 1e-6f); assertEquals(true, v[2] > 0f) }
}
