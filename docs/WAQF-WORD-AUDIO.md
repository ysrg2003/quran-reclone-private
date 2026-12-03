# Word audio after a drawn waqf mark: what broke, why, and how it was fixed

Written 3 December 2026 from the build line's own records (commits, `REGRESSION_V12.md`, `CHANGELOG_V25.md`, `VERSION_INDEX.md`, the JVM tests) and from the code that ships in 1.0.11 (versionCode 38). This document changes nothing in the app or the release.

Where a number or a check comes from an earlier build note rather than from something re-run today, the note is marked **[record]**. Everything else was read out of the code and git on 3 Dec 2026.

## 1. The report

The owner reported it on 27 November 2026, in the evening, using 4:70 as the example. Two symptoms:

1. A word that carries a drawn waqf (pause) mark did not give its own audio when it was corrected.
2. The word *after* a waqf mark answered with the audio of the word after the one he had actually said, i.e. the correction played one word ahead.

He had found it by accident and did not know how far it spread.

## 2. Where this audio comes from

When a recitation token is judged wrong, the app plays a reference clip for that word:

- `QuranViewModel` builds a reference `quranapi://word/<surah>/<ayah>/<position>?count=<N>&text=<word>`.
- `ReferenceAudioPlayer` resolves it; `QuranComAudio.resolve` returns a media URL.
- The clip itself is the Quran.com word-by-word file `https://audio.qurancdn.com/wbw/SSS_AAA_WWW.mp3`, served from the on-device `words_v2` pack when it is complete, otherwise fetched from the network.
- If the word clip cannot be played, the player falls back to the ayah clip (`PlaybackItem.fallbackSource`).

So two things have to be right at the same time: the app must pick the **right word**, and it must name the **right file** for that word. Both were wrong, for different reasons, and they were fixed two versions apart.

## 3. Defect 1 - the app picked the wrong word (v24.6, commit b587010)

**Root cause.** The API's word text carries the pause mark, separated from the word by a space. At 4:70 the API returns word 4 as `ٱللَّهِ ۚ` (word, space, U+06DA). The app compared that text against its own bundled text using `normalized()`, which strips diacritics but not the mark and not the space. The comparison failed, the code took its "identity differs" path, and that path advanced the word index instead of refusing. The clip that played therefore belonged to the next word - exactly the reported "one word ahead".

**Fix.** A second normaliser, `QuranComAudio.normalizedWord()`, used **only** for this identity comparison: it strips the waqf marks (`U+0615`, `U+06D6..U+06ED`), removes all whitespace, and folds alif maqsura to ya and ta marbuta to ha. `normalized()` itself is unchanged, so the keys of already-downloaded offline word packs still match. `WordPackStore.localWord` got the same tolerance (spaces stripped on both sides), so packs downloaded by older versions keep working.

**Verification [record].** Every word of all 6,236 ayahs (77,430 words) was compared against `api.quran.com` `verses/by_chapter`. Identity failures went from 4,808 to 57. The remaining 57 sit in 5 ayahs (2:181, 8:6, 13:37, 15:7, 27:20) where the app's word split differs from the API's - the bundled text splits `بَعْدَ مَا` into two words, the API keeps one. Those 5 still refuse rather than play a guessed word. The audit script and its API snapshots lived in `audit/` in the build box and are **not** part of this repository; only the results are recorded, in `REGRESSION_V12.md` and `VERSION_INDEX.md`.

## 4. Defect 2 - the app named the wrong file (v25.16, commit b945926)

**Root cause.** With the identity fixed, the clip was still the wrong word's, and on the last word of some ayahs it was a 404. The official API numbers its word files with a gap after a pause sign. At 4:70 word 4's audio is `004_070_004.mp3`; `005` is skipped and the 5th word's file is `006`. The app was taking the number the API gave it, so every word after a gap pointed one file too far, and the last word of a shifted ayah pointed past the end of the list. **[record]** 27,963 of 77,429 words sat after such a gap.

**Fix.** `QuranComAudio.wordFileUrl(apiUrl, position)` throws away the API's number and rebuilds the trailing `_NNN.mp3` from the word's **position** (`wbw/SSS_AAA_WWW.mp3`, `%03d`, `Locale.ROOT`). `WordDownloader` builds names the same way. The offline pack moved to `audio_packs/words_v2` and the old `words` folder is deleted on first run, because its files had been saved from the shifted URLs.

**Verification [record].** The changelog records a Whisper ASR pass over 4:70 and 2:111 confirming the clip that plays is the word that was asked for. That ASR run was not repeated for this document.

## 5. What the fix itself broke, and the follow-ups (v25.18 - v25.22)

These are part of the same story because they are what made the corrected audio actually work on the owner's phone:

- **v25.18 (`179c32d`)** - a word clip that fails now falls back to the ayah clip and logs the exact reason, instead of silence.
- **v25.19 (`fc00ef5`)** - the URL is built locally at play time, with no `api.quran.com` round trip (it stalled about 45 s on the owner's network), plus 5 s / 8 s timeouts and a 6 s prepare watchdog before the ayah-clip fallback.
- **v25.21 (`0afdb65`)** - `String.format("%03d")` under an Arabic (Egypt) locale produced Arabic-Indic digits in the URL, so every word clip 404'd on his phone after v25.16. `Locale.ROOT` everywhere; proven by a JVM test running under `ar-EG`.
- **v25.22 (`55a7bbd`)** - the same `Locale.ROOT` rule for the on-device pack file names, plus a one-time migration of Arabic-digit names already written on a device.

## 6. How the word path works in the shipped build (1.0.11, versionCode 38)

`app/src/main/java/com/example/quranoffline/data/QuranComAudio.kt`:

- line 36 - `normalizedWord()`.
- line 43 - `wordFileUrl()`.
- line 44 - `wordCountMismatch = setOf("2:181","8:6","13:37","15:7","27:20","36:22","37:130")`.
- lines 93-96 - the fast path: when the reference carries a word count and the ayah is not in `wordCountMismatch`, the URL is built locally as `wbw/%03d_%03d_%03d.mp3` with `Locale.ROOT`; no network call.
- line 97 - otherwise the API path: it fetches the verse, refuses if the API's word count differs from the app's, refuses unless exactly one word carries the requested position, and requires `normalizedWord(text)` to equal the API's `text_uthmani` or `text_imlaei`; then it uses `wordFileUrl(...)` for the file name.

`ReferenceAudioPlayer` keeps the ayah clip as the fallback source for every word item.

## 7. What the tests cover, and what they do not

- `data/WordFileUrlTest` - the file-naming fix: position replaces the shifted API number, full media URL, resolution with no network, and ASCII digits under `ar-EG`. This is the direct test of Defect 2 and of the v25.21 locale bug.
- `WordPackTest` - the offline pack: a word is served only when count and identity match; a count difference, an identity difference, a missing file or an empty word all return null. This is the direct test of the Defect 1 tolerance at the pack level.
- `WaqfFormsTest`, `WaqfStopFormsTest`, `WaqfCorpusCoverageTest`, `WaqfRealPathTest` - these are about **recognition** of waqf pronunciation forms (ta marbuta to ha, the rectangular zero alif, continuing vs stopping, and the real tracker path), not about which audio file is played. They are not evidence for this fix.

There is no test that asserts the identity comparison against the API text with a waqf mark in it; the evidence for Defect 1 is the audit recorded in `REGRESSION_V12.md`, not a unit test.

## 8. Remaining limits

- 7 ayahs keep the API path because the app's word count differs from the API's: 2:181, 8:6, 13:37, 15:7, 27:20, 36:22, 37:130. There the API decides; if its identity check fails, the app refuses and the ayah clip plays. It never plays a guessed word.
- The local fast path assumes Quran.com keeps numbering `wbw` files by position. If they renumber again, word clips break again; the ayah-clip fallback is the safety net, not a fix.
- The offline pack has to be re-downloaded into `words_v2`; the old `words` folder is deleted, so a device that had the old pack re-fetches it.
- Verification is an audit over the whole corpus plus an ASR check on two ayahs. There was no listening pass over all 77,430 words.
- None of the v24.6 - v25.22 work in this document was tested on a physical phone in the build box; each version's own note says so, and the device evidence is the owner's reports on the APKs he installed.

## 9. Evidence trail

| Version | Commit | What it fixed |
| --- | --- | --- |
| v24.6 | `b5870108dbd58e4384559fa4d43528e99bda6a8d` | word identity: `normalizedWord()` for the API comparison |
| v25.16 | `b945926ba71f45c903678f4e2779ed38fed53bfd` | file name from the word's position; `words_v2` |
| v25.18 | `179c32d` | ayah-clip fallback + logged reason |
| v25.19 | `fc00ef5` | URL built locally, timeouts, watchdog |
| v25.21 | `0afdb65` | `Locale.ROOT` in word-clip URLs |
| v25.22 | `55a7bbd` | `Locale.ROOT` in pack names + migration |

Tags `apk-v24.6` and `apk-v25.16` carry the two APKs of the two main fixes. Files: `app/src/main/java/com/example/quranoffline/data/QuranComAudio.kt`, `data/WordPack.kt`, `data/ReferenceAudioPlayer.kt`, `REGRESSION_V12.md` (v24.6 section), `CHANGELOG_V25.md` (v25.16 - v25.23), `VERSION_INDEX.md`.

## 10. خلاصة بالعربية

كانت مشكلة صوت الكلمة التي عليها علامة وقف ناتجة عن عيبين منفصلين:

1. **اختيار الكلمة (v24.6):** الـ API يرسل نص الكلمة وفيه مسافة ثم علامة الوقف (`ٱللَّهِ ۚ`)، فكانت المقارنة النصية تفشل، ومسار الفشل ينتقل إلى الكلمة التالية، فتُسمعك الكلمة التي بعدها. الحل: مقارنة مستقلة `normalizedWord()` تحذف علامات الوقف والمسافات. بعد الإصلاح نزلت أخطاء مطابقة الكلمات من 4,808 إلى 57 من أصل 77,430 كلمة، والـ 57 الباقية في 5 آيات يختلف فيها تقسيم الكلمات عن الـ API فترفض بدل أن تخمّن.
2. **اسم الملف (v25.16):** ترقيم ملفات الصوت في الـ API يقفز رقمًا بعد كل علامة وقف (27,963 من 77,429 كلمة)، فكان الملف المطلوب لاحقًا أو غير موجود. الحل: يُبنى اسم الملف من رقم موضع الكلمة لا من الرقم القادم من الـ API.

ثم في v25.18 إلى v25.22: الرجوع إلى صوت الآية عند فشل صوت الكلمة، وبناء الرابط محليًا بلا اتصال، وإصلاح الأرقام العربية الهندية في الرابط على أجهزة اللغة العربية (`Locale.ROOT`). تبقى 7 آيات على مسار الـ API لأن عدد كلماتها يختلف، وتبقى الثقة في أن ترقيم Quran.com لا يتغير.

لم يُختبر شيء من هذا على جهاز في صندوق البناء؛ دليل الجهاز هو تقارير المالك على النسخ التي ثبّتها.
