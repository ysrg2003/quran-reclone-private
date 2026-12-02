package com.example.quranoffline

import com.example.quranoffline.data.hiddenAfterExit
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pressing the system back button during tasmee left the page with ayah numbers and no text: the session had hidden
 * the text and leaving the reader never revealed it. These tests pin what the page must look like on the way out.
 */
class RecitationExitTest {

    @Test
    fun leavingTheReaderRevealsTextHiddenByTasmee() {
        assertFalse(hiddenAfterExit(listening = true, hidden = true, tasmeeHidText = true))
    }

    @Test
    fun aSessionThatEndedByItselfIsAlsoRevealed() {
        assertFalse(hiddenAfterExit(listening = false, hidden = true, tasmeeHidText = true))
    }

    @Test
    fun aDeliberateHideSurvivesLeavingTheReader() {
        assertTrue(hiddenAfterExit(listening = false, hidden = true, tasmeeHidText = false))
    }

    @Test
    fun visibleTextStaysVisible() {
        assertFalse(hiddenAfterExit(listening = false, hidden = false, tasmeeHidText = false))
        assertFalse(hiddenAfterExit(listening = true, hidden = false, tasmeeHidText = false))
    }
}
