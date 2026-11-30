package com.example.quranoffline.data

import android.content.Context

/** v25.66: language tag passed to the system recognizer (EXTRA_LANGUAGE). Default ar-PS (user request); was ar-SA. Whisper ignores it (fixed ar). */
object RecognitionLanguage {
    const val DEFAULT = "ar-PS"
    const val FALLBACK = "ar-SA"
    private const val KEY = "recog_lang"
    /** tag to Arabic label. Arabic variants first; en-US is offered but cannot match Quran text. */
    val OPTIONS: List<Pair<String, String>> = listOf(
        "ar-PS" to "العربية (فلسطين) الافتراضي", "ar-SA" to "العربية (السعودية)", "ar-EG" to "العربية (مصر)", "ar-AE" to "العربية (الإمارات)",
        "ar-JO" to "العربية (الأردن)", "ar-MA" to "العربية (المغرب)", "ar-DZ" to "العربية (الجزائر)",
        "ar-IQ" to "العربية (العراق)", "ar-KW" to "العربية (الكويت)", "ar-LB" to "العربية (لبنان)",
        "ar-QA" to "العربية (قطر)", "ar-TN" to "العربية (تونس)", "en-US" to "English (US) غير مناسب للتلاوة",
    )
    private val TAG = Regex("^[a-z]{2,3}(-[A-Za-z0-9]{2,8}){0,2}$")
    fun sanitize(raw: String?): String = raw?.trim()?.takeIf { TAG.matches(it) } ?: DEFAULT
    /** ERROR_LANGUAGE_NOT_SUPPORTED (12) / ERROR_LANGUAGE_UNAVAILABLE (13): fall back to ar-SA only when the failing tag is Arabic and not already ar-SA. */
    fun fallbackFor(tag: String?, error: Int): String? =
        if ((error == 12 || error == 13) && tag != null && isArabic(tag) && tag != FALLBACK) FALLBACK else null
    fun isArabic(tag: String) = tag.startsWith("ar")
    fun get(context: Context): String =
        sanitize(context.applicationContext.getSharedPreferences("quran_engine", Context.MODE_PRIVATE).getString(KEY, DEFAULT))
    fun set(context: Context, tag: String) {
        context.applicationContext.getSharedPreferences("quran_engine", Context.MODE_PRIVATE).edit().putString(KEY, sanitize(tag)).apply()
    }
}
