package com.example.quranoffline

import android.os.SystemClock
import android.util.Log

/**
 * Startup timing, logcat only: tag "LaunchTiming", one line per mark, in milliseconds since this class was first touched
 * (which is the start of onCreate, before anything else in the launch). Nothing is written to the screen, to prefs or to a
 * file, and it needs no permission. Capture it with:
 *     adb logcat -s LaunchTiming
 * The line "first frame that can accept a tap" is the end of the window main asked for: setup screen closed -> a drawn,
 * tappable frame.
 */
object LaunchTiming {
    private val t0 = SystemClock.elapsedRealtime()
    private val firstTouch = t0

    fun mark(what: String) {
        runCatching { Log.i("LaunchTiming", "${SystemClock.elapsedRealtime() - firstTouch} ms  $what") }
    }

    /**
     * Two frames after the current one: the first one that has actually been drawn and can take a tap. Must be called on the
     * main thread.
     */
    fun firstTappableFrameAfter(what: String) {
        runCatching {
            val ch = android.view.Choreographer.getInstance()
            ch.postFrameCallback {
                ch.postFrameCallback { mark("$what: first frame that can accept a tap") }
            }
        }
    }
}
