package com.example.quranoffline

import android.speech.SpeechRecognizer
import com.example.quranoffline.data.MicStart
import com.example.quranoffline.data.OnlineSpeechSession
import com.example.quranoffline.data.QuranUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Tapping the microphone with no internet used to blank the page: tasmee hid the text, the recognizer reported a
 * network error, that error was retried forever, and no word was ever revealed. These tests pin the two decisions
 * that prevent it: no session starts offline, and a session that fails returns the text.
 */
class MicOfflineTest {

    @Test
    fun theCodesUnderTestAreThePlatformOnes() {
        assertEquals(1, SpeechRecognizer.ERROR_NETWORK_TIMEOUT)
        assertEquals(2, SpeechRecognizer.ERROR_NETWORK)
        assertEquals(6, SpeechRecognizer.ERROR_SPEECH_TIMEOUT)
        assertEquals(7, SpeechRecognizer.ERROR_NO_MATCH)
    }

    @Test
    fun networkErrorsEndTheSessionInsteadOfRetrying() {
        assertFalse(OnlineSpeechSession.recoverable(SpeechRecognizer.ERROR_NETWORK))
        assertFalse(OnlineSpeechSession.recoverable(SpeechRecognizer.ERROR_NETWORK_TIMEOUT))
    }

    @Test
    fun ordinaryPausesStillRecover() {
        assertTrue(OnlineSpeechSession.recoverable(SpeechRecognizer.ERROR_NO_MATCH))
        assertTrue(OnlineSpeechSession.recoverable(SpeechRecognizer.ERROR_SPEECH_TIMEOUT))
        assertTrue(OnlineSpeechSession.recoverable(SpeechRecognizer.ERROR_SERVER))
        assertTrue(OnlineSpeechSession.recoverable(SpeechRecognizer.ERROR_CLIENT))
    }

    @Test
    fun anOfflineTapAsksForNothingAndStartsNothing() {
        val notice = MicStart.offlineNotice(online = false)
        assertNotNull(notice)
        assertTrue(notice!!.isNotBlank())
        // The caller returns before touching the state, so the page keeps whatever it was showing.
        assertNull(MicStart.offlineNotice(online = true))
    }

    @Test
    fun aFailedSessionBringsTheTextBack() {
        val listening = QuranUiState(listening = true, hidden = true)
        val after = MicStart.afterFailure(listening, hiddenBeforeListening = false, message = "تعذر التعرف")
        assertFalse(after.listening)
        assertFalse(after.hidden)
        assertEquals("تعذر التعرف", after.notice)
    }

    @Test
    fun aFailedSessionKeepsTheTextHiddenOnlyIfTheReaderHadHiddenIt() {
        val after = MicStart.afterFailure(QuranUiState(listening = true, hidden = true), hiddenBeforeListening = true, message = "x")
        assertFalse(after.listening)
        assertTrue(after.hidden)
    }

    @Test
    fun aSessionWithoutNetworkRunsWithoutARecognizerInsteadOfFailing() {
        // Offline from the first tap: the tasmee starts and hides as usual, there is just nothing to recognise.
        assertTrue(MicStart.sessionWithoutRecognizer(online = false, failureNoNetwork = false))
        // A mid-session drop is the same case: the session continues silently instead of restoring the page.
        assertTrue(MicStart.sessionWithoutRecognizer(online = true, failureNoNetwork = true))
        // Online with a real failure keeps the old behaviour (the page is restored).
        assertFalse(MicStart.sessionWithoutRecognizer(online = true, failureNoNetwork = false))
    }
}
