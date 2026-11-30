package com.example.quranoffline.data

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import java.util.concurrent.atomic.AtomicBoolean

/** Online recognizer with automatic recovery from normal speech pauses. */
class OnlineSpeechSession(
    context: Context,
    private val onUpdate: (RecognitionUpdate) -> Unit,
) : SpeechEngine {
    private val recognizer = SpeechRecognizer.createSpeechRecognizer(context.applicationContext)
    private val mainHandler = Handler(Looper.getMainLooper())
    private val active = AtomicBoolean(false)
    private var restartScheduled = false
    private var committedText = ""
    private var currentPartialText = ""
    private var lastEmittedCombinedText = ""
    @Volatile private var letterProvider: (() -> List<MuqattaatLetter>?)? = null
    private var segmentLetterMode = false
    private var lastLetter: MuqattaatLetter? = null
    private val spelling = LetterSpelling()
    private val segmentLetters = mutableListOf<MuqattaatLetter>()
    private val cancelRunnable = Runnable {
        runCatching { recognizer.cancel() }
        // v25.65: never queue a second restart when one is already waiting (a final result during the grace queued one):
        // two restarts started the recognizer twice and it stalled ("disconnects").
        if (!restartScheduled) scheduleRestart(LETTER_RESTART_DELAY_MS)
    }
    override fun setLetterProvider(provider: (() -> List<MuqattaatLetter>?)?) { letterProvider = provider }
    private val restartRunnable = Runnable {
        restartScheduled = false
        if (active.get()) startPlatformListening()
    }
    private val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
        putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
        putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ar-SA")
        putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
        putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 5)
        if (android.os.Build.VERSION.SDK_INT >= 33) {
            putStringArrayListExtra(RecognizerIntent.EXTRA_BIASING_STRINGS, ArrayList(Muqattaat.biasingPhrases()))
        }
        // Quranic words can contain deliberately long madd; do not finalize a
        // segment after a short breath while the word is still being extended.
        putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, FINAL_SILENCE_MS)
        putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_MINIMUM_LENGTH_MILLIS, MINIMUM_SPEECH_MS)
        putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, POSSIBLY_COMPLETE_SILENCE_MS)
    }

    init {
        recognizer.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) = onUpdate(RecognitionUpdate.Started)
            override fun onBeginningOfSpeech() = Unit
            override fun onRmsChanged(rmsdB: Float) = Unit
            override fun onBufferReceived(buffer: ByteArray?) = Unit
            override fun onEndOfSpeech() = Unit

            override fun onError(error: Int) {
                if (!active.get()) return
                if (segmentLetterMode) LetterLog.add("err $error -> restart")
                if (error in TRANSIENT_ERRORS) {
                    // ERROR_NO_MATCH and normal speech timeouts are recoverable:
                    // keep the session active and start a fresh provider segment.
                    scheduleRestart(if (segmentLetterMode) LETTER_RESTART_DELAY_MS else RESTART_DELAY_MS)
                } else {
                    active.set(false)
                    onUpdate(RecognitionUpdate.Failed("تعذر التعرف عبر الإنترنت، رمز الخطأ $error."))
                }
            }

            override fun onResults(results: Bundle?) {
                emit(results, isFinal = true)
                if (active.get()) scheduleRestart(if (segmentLetterMode) LETTER_RESTART_DELAY_MS else RESTART_DELAY_MS)
            }

            override fun onPartialResults(partialResults: Bundle?) {
                emit(partialResults, isFinal = false)
            }

            override fun onEvent(eventType: Int, params: Bundle?) = Unit

            private fun emit(bundle: Bundle?, isFinal: Boolean) {
                val alternatives = bundle
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    .orEmpty()
                val text = chooseAlternative(alternatives)
                if (text.isBlank()) return
                if (segmentLetterMode) LetterLog.add((if (isFinal) "F " else "p ") + text)
                if (handleLetterMode(text, isFinal)) return
                // v25.63: a final that is not an expected letter is judged together with the letters already spelled for this word.
                val toTracker = if (segmentLetterMode && isFinal && !spelling.isEmpty()) spelling.phrase() + " " + text else text
                if (isFinal) {
                    committedText = joinTexts(committedText, text)
                    currentPartialText = ""
                } else {
                    currentPartialText = text
                }
                val combined = joinTexts(committedText, currentPartialText)
                if (!isFinal && combined == lastEmittedCombinedText) return
                lastEmittedCombinedText = combined
                // value is the accumulated raw candidate consumed by the state
                // machine; providerText is the exact latest provider candidate
                // used by the raw display layer.
                onUpdate(
                    RecognitionUpdate.Text(
                        value = combined,
                        timestamps = FloatArray(0),
                        isFinal = isFinal,
                        segmentCompleted = isFinal,
                        providerText = toTracker,
                        endOfUtterance = isFinal,
                    ),
                )
            }
        })
    }

    /**
     * Top result unless it looks like a truncated muqatta'at spelling (a long madd that the recognizer
     * cut short) and a lower-ranked alternative carries the complete letter-name sequence.
     */
    private fun chooseAlternative(alternatives: List<String>): String {
        val top = alternatives.firstOrNull().orEmpty()
        if (alternatives.size < 2 || !Muqattaat.looksTruncated(top)) return top
        return alternatives.drop(1).firstOrNull { Muqattaat.startsWithFullSequence(it) } ?: top
    }

    /** Returns true when the update was consumed by the letter-by-letter mode. */
    private fun handleLetterMode(text: String, isFinal: Boolean): Boolean {
        val remaining = letterProvider?.invoke()
        if (remaining == null) { lastLetter = null; spelling.clear(); return false }
        if (!segmentLetterMode) {
            if (isFinal) return false
            // The word to judge just became a muqatta'at word in the middle of a normal segment: commit what was heard, restart per letter.
            committedText = joinTexts(committedText, text)
            currentPartialText = ""
            lastEmittedCombinedText = committedText
            onUpdate(RecognitionUpdate.Text(value = committedText, timestamps = FloatArray(0), isFinal = true, segmentCompleted = true, providerText = text, endOfUtterance = false))
            runCatching { recognizer.cancel() }
            restartScheduled = false
            scheduleRestart(LETTER_RESTART_DELAY_MS)
            return true
        }
        return when (val d = LetterByLetter.decideSeq(remaining, (listOfNotNull(lastLetter) + segmentLetters), text)) {
            is LetterByLetter.Decision.Accept -> {
                val names = d.letters.joinToString(" ") { it.shortName }
                val phrase = spelling.add(remaining, d.letters)
                LetterLog.add("OK ${names} | to tracker: $phrase | left ${remaining.size - d.letters.size}")
                committedText = joinTexts(committedText, names)
                currentPartialText = ""
                lastEmittedCombinedText = committedText
                lastLetter = d.letters.last()
                segmentLetters.addAll(d.letters)
                onUpdate(RecognitionUpdate.Text(value = committedText, timestamps = FloatArray(0), isFinal = true, segmentCompleted = true, providerText = phrase, endOfUtterance = d.letters.size >= remaining.size))
                // Stop listening as soon as the word's letters are all heard. While letters remain, wait a very short grace
                // (letters spoken back to back arrive in the same segment), then cancel and restart at once for the next letter.
                mainHandler.removeCallbacks(cancelRunnable)
                if (d.letters.size >= remaining.size) cancelRunnable.run() else mainHandler.postDelayed(cancelRunnable, LETTER_GRACE_MS)
                true
            }
            // A partial that is not the expected letter is not shown; the final result is judged as heard (so a wrong letter is an error).
            LetterByLetter.Decision.Wait -> { if (isFinal) LetterLog.add("final not expected (want ${remaining.first().shortName}) -> judged"); !isFinal }
        }
    }

    override fun start() {
        if (!active.compareAndSet(false, true)) return
        committedText = ""
        currentPartialText = ""
        lastEmittedCombinedText = ""
        lastLetter = null
        spelling.clear()
        onUpdate(RecognitionUpdate.Started)
        startPlatformListening()
    }

    override fun stop() {
        if (!active.getAndSet(false)) return
        restartScheduled = false
        mainHandler.removeCallbacks(restartRunnable)
        mainHandler.removeCallbacks(cancelRunnable)
        if (currentPartialText.isNotBlank()) {
            onUpdate(
                RecognitionUpdate.Text(
                    value = joinTexts(committedText, currentPartialText),
                    timestamps = FloatArray(0),
                    isFinal = true,
                    segmentCompleted = true,
                    providerText = currentPartialText,
                    endOfUtterance = true,
                ),
            )
        }
        runCatching { recognizer.stopListening() }
        runCatching { recognizer.cancel() }
        runCatching { recognizer.destroy() }
        onUpdate(RecognitionUpdate.Stopped)
    }

    private fun startPlatformListening() {
        if (!active.get()) return
        mainHandler.removeCallbacks(cancelRunnable)
        segmentLetters.clear()
        segmentLetterMode = letterProvider?.invoke() != null
        if (segmentLetterMode) LetterLog.add("listen (letter mode)")
        runCatching { recognizer.startListening(intent) }
            .onFailure {
                active.set(false)
                onUpdate(RecognitionUpdate.Failed("تعذر تشغيل التعرف عبر الإنترنت: ${it.message ?: "خطأ غير معروف"}"))
            }
    }

    private fun scheduleRestart(delayMs: Long = RESTART_DELAY_MS) {
        if (!active.get() || restartScheduled) return
        restartScheduled = true
        mainHandler.postDelayed(restartRunnable, delayMs)
    }

    private fun joinTexts(first: String, second: String): String = listOf(first.trim(), second.trim())
        .filter(String::isNotBlank)
        .joinToString(" ")

    companion object {
        private const val RESTART_DELAY_MS = 280L
        private const val LETTER_RESTART_DELAY_MS = 20L
        private const val LETTER_GRACE_MS = 140L
        private const val MINIMUM_SPEECH_MS = 350L
        private const val POSSIBLY_COMPLETE_SILENCE_MS = 2_000L
        private const val FINAL_SILENCE_MS = 2_400L
        private val TRANSIENT_ERRORS = setOf(
            SpeechRecognizer.ERROR_AUDIO,
            SpeechRecognizer.ERROR_CLIENT,
            SpeechRecognizer.ERROR_NETWORK_TIMEOUT,
            SpeechRecognizer.ERROR_NETWORK,
            SpeechRecognizer.ERROR_NO_MATCH,
            SpeechRecognizer.ERROR_SPEECH_TIMEOUT,
            SpeechRecognizer.ERROR_RECOGNIZER_BUSY,
            SpeechRecognizer.ERROR_SERVER,
            SpeechRecognizer.ERROR_SERVER_DISCONNECTED,
        )
    }
}
