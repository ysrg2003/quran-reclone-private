package com.example.quranoffline.data

/**
 * The microphone's two offline decisions, kept pure so they can be tested without Android.
 *
 * The page used to go blank when the microphone was tapped with no internet: the session entered its hidden
 * tasmee mode, Android SpeechRecognizer reported a network error, that error was treated as transient, and the
 * session retried forever while nothing was ever recognised, so no word was ever revealed. Now an offline tap
 * does not start a session at all, and a session that fails puts the page back the way it was.
 */
internal object MicStart {
    const val OFFLINE_NOTICE = "لا يوجد اتصال، التسميع يعمل بدون تعرّف صوتي."

    /** Non-null when there is no connection: this session runs without a recognizer (the tasmee itself is unchanged). */
    fun offlineNotice(online: Boolean): String? = if (online) null else OFFLINE_NOTICE

    /**
     * True when this session must run without a recognizer. Offline and a mid-session network drop are the same case:
     * the tasmee keeps its hidden text and simply recognises nothing, so the page never jumps and nothing hangs.
     */
    fun sessionWithoutRecognizer(online: Boolean, failureNoNetwork: Boolean): Boolean = !online || failureNoNetwork

    /** A session that ended by itself: listening stops and the text returns to how it was before the microphone was tapped. */
    fun afterFailure(state: QuranUiState, hiddenBeforeListening: Boolean, message: String): QuranUiState =
        state.copy(listening = false, hidden = hiddenBeforeListening, openingBasmalaActive = false, notice = message)
}
