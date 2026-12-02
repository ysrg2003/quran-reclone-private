package com.example.quranoffline.data

sealed interface RecognitionUpdate {
    data object Started : RecognitionUpdate
    data class Text(
        /** Text accumulated for the recitation state machine. */
        val value: String,
        val timestamps: FloatArray,
        val isFinal: Boolean = false,
        val segmentCompleted: Boolean = false,
        /** The exact primary candidate from the most recent recognizer callback. */
        val providerText: String = value,
        /** True only when the recognizer finished an utterance (not a mid-speech cut): a trailing partial word is then judged, not held back. */
        val endOfUtterance: Boolean = false,
    ) : RecognitionUpdate
    data class Failed(val message: String, /** True when the recognizer failed because there is no network, not because of the app. */ val noNetwork: Boolean = false) : RecognitionUpdate
    data object Stopped : RecognitionUpdate
}
