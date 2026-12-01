package com.example.quranoffline.data

import android.content.Context

/** Builds the active engine: the Android system recognizer (needs Internet through the installed provider). */
object SpeechEngineFactory {
    fun create(context: Context, onUpdate: (RecognitionUpdate) -> Unit): SpeechEngine = OnlineSpeechSession(context, onUpdate)
}
