package com.example.quranoffline.data

/** A live speech-to-text source that reports through RecognitionUpdate. */
interface SpeechEngine {
    fun start()
    fun stop()
}
