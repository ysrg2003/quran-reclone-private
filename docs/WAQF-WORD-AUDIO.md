# Word audio after a drawn waqf mark: what broke, why, and how it was fixed

Written 3 December 2026 from the build line's own records (commits, `REGRESSION_V12.md`, `CHANGELOG_V25.md`, `VERSION_INDEX.md`, the JVM tests) and from the code that ships in 1.0.11 (versionCode 38). This document changes nothing in the app or the release.

Every number in it was re-measured on 3 December 2026 against the live API, the bundled data and the code, except the two items marked **[record, not re-run]**. The script behind the corpus figures is in `docs/waqf-audit/`.

## 1. The report: two symptoms, two different causes

The owner reported it on 27 November 2026, in the evening, using 4:70 as the example:

1. The word carrying the drawn waqf (pause) mark did not play its own clip when it was corrected.
2. The word right after the mark played the audio of the word *after* it.

These looked like one bug and were two. The first was the app refusing the word because of the API's text; the second was the app trusting the API's file numbering.

## 2. Where this audio comes from

When a recitation token is judged wrong, the app plays a reference clip for that word:

- `QuranViewModel` (`playCorrection`, around line 1530) builds `quranapi://word/<surah>/<ayah>/<position>?count=<N>&text=<word>`, where the text is the app's own word text from the bundled data.
- `ReferenceAudioPlayer` resolves it; `QuranComAudio.resolve` returns a media URL.
- The clip is the Quran.com word-by-word file `https://audio.qurancdn.com/wbw/SSS_AAA_WWW.mp3`, served from the on-device `words_v2` pack when the word is there, otherwise fetched from the network.
- If the word clip cannot be played, the player falls back to the ayah clip (`PlaybackItem.fallbackSource`; added in v25.18).

Two things have to be right at once: pick the right **word**, and name the right **file**.

## 3. Defect 1 (v24.6, commit b587010): the word under the mark had no clip

**What the API returns.** The API's word text carries the pause mark separated from the word by a space. Verified live on 3 December 2026, `GET https://api.quran.com/api/v4/verses/by_key/4:70?words=true&word_fields=text_uthmani,text_imlaei,audio_url`: word 4 is `ٱللَّهِ ۚ`, that is, the word, then U+0020, then U+06DA (ARABIC SMALL HIGH JEEM).

**Why it failed.** The app compares its own word text with the API's using `normalized()`, which runs NFKD and deletes every combining mark (`\p{M}`) plus tatweel, then unifies the alef forms. U+06DA is a combining mark, so the mark itself is dropped, but the space the API puts before it is not. `"ٱللَّهِ "` normalises to `الله ` and the app's `ٱللَّهِ` normalises to `الله`; they differ, so `require(...)` threw `Word identity differs; refusing guessed alignment`.

**What the user heard.** The player caught the failure, showed the toast "تعذر جلب الصوت من Quran.com. تحقق من الإنترنت وحاول مجددًا." and moved on. That word simply had no clip.

**Fix.** `normalizedWord()` removes the waqf marks (U+0615, U+06D6..U+06ED) and all whitespace on top of `normalized()`, and folds alif maqsura to ya and ta marbuta to ha. It is used **only** for this identity comparison. `normalized()` is unchanged, so the keys of already-downloaded offline packs still match.

**A correction to the earlier note.** The v24.6 entry in `REGRESSION_V12.md` says the failure path "advanced to the next word". The code does not do that: at v24.6 a failed word reference produced the toast and `onFinished()`, and the sequence moved on to its next item, which is the same word again. The "one word ahead" clip was defect 2, which was still unfixed at v24.6.

## 4. Defect 2 (v25.16, commit b945926): the clip was the next word's

**What the API returns.** After a pause mark the API's word-level `audio_url` drifts ahead of the word's `position`. Verified live on 4:70: word 5 → `wbw/004_070_006.mp3`, word 6 → `007`, word 7 → `008`.

**What the files actually are.** The CDN files are numbered by position. Verified 3 December 2026: `wbw/004_070_001.mp3` through `007.mp3` all return 200; `008.mp3` returns 404. So the correct file for word 5 (`005`) exists and the API does not point at it, the clip the app played for word 5 was word 6's audio, and the last word's URL was a 404.

**How big it is.** Measured over all 6,236 ayahs (77,429 word rows returned by the API): 27,962 word rows carry an `audio_url` number different from their position, 4,455 of those point past the last word of the ayah, and one word row (36:52 word 7) has no `audio_url` at all. The largest drift in one verse is 16 positions.

**Fix.** `QuranComAudio.wordFileUrl(apiUrl, position)` throws away the API's number and rebuilds the trailing `_NNN.mp3` from the word's position (`%03d`, `Locale.ROOT`); `WordDownloader` builds names the same way. The offline pack moved to `audio_packs/words_v2`, and the old `words` folder is deleted on first run because its files had been saved from the shifted URLs.

**Verification [record, not re-run].** `CHANGELOG_V25.md` records a Whisper ASR pass on 4:70 and 2:111 confirming the clip that plays is the word that was asked for. That run was not repeated for this document.

## 5. What the fix itself broke, and the follow-ups (v25.18 - v25.22)

- **v25.18 (`179c32d`)** - a word clip that fails now falls back to the ayah clip and logs the exact reason, instead of a toast and silence.
- **v25.19 (`fc00ef5`)** - the URL is built locally at play time, with no `api.quran.com` round trip (it stalled about 45 s on the owner's network), plus short timeouts and a 6 s prepare watchdog before the ayah-clip fallback.
- **v25.21 (`0afdb65`)** - `String.format("%03d")` under an Arabic (Egypt) locale produced Arabic-Indic digits in the URL, so every word clip failed on his phone after v25.16. `Locale.ROOT` everywhere; proven by a JVM test running under `ar-EG`.
- **v25.22 (`55a7bbd`)** - the same `Locale.ROOT` rule for the on-device pack file names, plus a one-time migration of Arabic-digit names already written on a device.

## 6. How the word path works in the shipped build (1.0.11, versionCode 38)

`app/src/main/java/com/example/quranoffline/data/QuranComAudio.kt`:

- line 36 - `normalizedWord()`.
- line 43 - `wordFileUrl()`.
- line 44 - `wordCountMismatch = setOf("2:181","8:6","13:37","15:7","27:20","36:22","37:130")`.
- lines 93-96 - the fast path: when the reference carries a word count and the ayah is not in `wordCountMismatch`, the URL is built locally as `wbw/%03d_%03d_%03d.mp3` with `Locale.ROOT`; no network call.
- line 97 - otherwise the API path: fetch the verse, refuse if the API's word count differs from the app's, refuse unless exactly one word carries the requested position, require `normalizedWord(text)` to equal the API's `text_uthmani` or `text_imlaei`, then use `wordFileUrl(...)` for the file name.

`ReferenceAudioPlayer` keeps the ayah clip as the fallback source for every word item.

## 7. Verification run on 3 December 2026

**7.1 Live reproduction.** The 4:70 payload above, and the eight CDN status codes for `004_070_001..008`, were fetched live on 3 December 2026 with the exact URLs quoted.

**7.2 Full-corpus comparison against api.quran.com.** Method: all 114 chapters through `/verses/by_chapter/{n}?words=true&word_fields=text_uthmani,text_imlaei,audio_url&per_page=50`, compared word by word against `app/src/main/assets/quran/word_reference_ayahs.json` using the same two normalisers the code uses, accepting either `text_uthmani` or `text_imlaei`. Script: `docs/waqf-audit/reverify.py`.

- The API returns 77,429 word rows over 6,236 ayahs; the bundled data has 77,430 words.
- Word counts differ in exactly 7 ayahs, the same 7 the code skips: 2:181 (14 vs 13), 8:6 (12 vs 11), 13:37 (20 vs 19), 15:7 (7 vs 8), 27:20 (11 vs 12), 36:22 (7 vs 8), 37:130 (4 vs 3).
- Identity over the 77,355 words of the other ayahs: with the old `normalized()` 4,753 words fail; with `normalizedWord()` 3 fail - 2:72 word 4, 11:13 word 3, 27:26 word 8. Those 3 are genuine orthographic differences between the bundled text and the API (a small alef written as a plain alef, a U+200F direction mark inside the API's text, a hamza seat), not the waqf space. In the API path they still refuse and the ayah clip plays.
- Numbering: 27,962 word rows with an `audio_url` number different from their position, 4,455 pointing past the last word of the ayah, 1 word row with no `audio_url`.

The v24.6 note recorded different totals for the identity check (4,808 before, 57 after). That audit's script is not in the repository, its method is not recorded, and I could not reproduce those two figures with the code's own comparison; the figures above are the ones I measured, and they are what this document relies on.

**7.3 JVM tests.** Run on 3 December 2026 at 19:29:40 with `:app:testOnlineDebugUnitTest --tests "*WordFileUrlTest*" --tests "*WordPackTest*"`: `WordFileUrlTest` 4 tests, `WordPackTest` 3 tests, 0 failures, 0 errors, build successful.

## 8. What the tests cover, and what they do not

- `data/WordFileUrlTest` - the file-naming fix: position replaces the shifted API number, full media URL, resolution with no network, and ASCII digits under `ar-EG`. Direct test of defect 2 and of the v25.21 locale bug.
- `WordPackTest` - the offline pack: a word is served only when count and identity match; a count difference, an identity difference, a missing file or an empty word all return null. Direct test of the defect 1 tolerance at the pack level.
- `WaqfFormsTest`, `WaqfStopFormsTest`, `WaqfCorpusCoverageTest`, `WaqfRealPathTest` - about **recognition** of waqf pronunciation forms, not about which audio file plays. They are not evidence for this fix.
- No unit test asserts the identity comparison against an API text that carries a waqf mark; the evidence for defect 1 is the corpus comparison in 7.2 and the live 4:70 payload.

## 9. Remaining limits

- 7 ayahs keep the API path because the app's word count differs from the API's: 2:181, 8:6, 13:37, 15:7, 27:20, 36:22, 37:130. There the API decides; if its identity check fails, the app refuses and the ayah clip plays. It never plays a guessed word.
- 3 words whose bundled text differs orthographically from the API (2:72 word 4, 11:13 word 3, 27:26 word 8) also end at the ayah clip in the API path, and 36:52 word 7 has no word audio in the API at all. The local fast path covers these ayahs only if they are not in `wordCountMismatch`.
- The local fast path assumes the CDN keeps numbering `wbw` files by position. If that changes, word clips break again; the ayah-clip fallback is the safety net, not a fix.
- The offline pack has to be re-downloaded into `words_v2`; the old `words` folder is deleted, so a device that had the old pack re-fetches it.
- Verification is a full-corpus comparison plus an ASR check on two ayahs. There was no listening pass over all 77,430 words.
- Nothing in v24.6 - v25.22 was tested on a physical phone in the build environment; each version's own note says so, and the device evidence is the owner's reports on the APKs he installed.

## 10. Independent corroboration from outside this repository

The same defect is documented by others, which is why this is a data defect and not a misreading of the API:

- `furqan-app/web` pull request #104, merged 2026-07-15, "fix(audio): correct word audio offset in verses with fused Rub/waqf marks": it states that the source data fuses rub-el-hizb and waqf marks into the adjacent word's `text_uthmani` while its internal audio numbering still counts them as separate tracks, so `audio_url` drifts ahead of `position`; its fix forces every word row's `audio_url` number to equal its `position`. It also notes `char_type_name` is only ever `"word"` or `"end"`, which the 4:70 payload above confirms.
- `quran/quran.com-frontend-next` issue #3317 (open since 2026-07-14) sweeps all 77,429 clips named by word position and finds only 26 missing files, later 7. A CDN numbered with gaps could not produce that result; a CDN numbered by position does.
- The official field reference at `api-docs.quran.foundation/docs/api/field-reference/` lists the usable `word_fields` and does **not** list `audio_url` at all, and documents no numbering convention for it.

## 11. Evidence trail

| Version | Commit | What it fixed |
| --- | --- | --- |
| v24.6 | `b5870108dbd58e4384559fa4d43528e99bda6a8d` | word identity: `normalizedWord()` for the API comparison |
| v25.16 | `b945926ba71f45c903678f4e2779ed38fed53bfd` | file name from the word's position; `words_v2` |
| v25.18 | `179c32d` | ayah-clip fallback + logged reason |
| v25.19 | `fc00ef5` | URL built locally, timeouts, watchdog |
| v25.21 | `0afdb65` | `Locale.ROOT` in word-clip URLs |
| v25.22 | `55a7bbd` | `Locale.ROOT` in pack names + migration |

Tags `apk-v24.6` and `apk-v25.16` carry the two APKs of the two main fixes. Files: `app/src/main/java/com/example/quranoffline/data/QuranComAudio.kt`, `data/WordPack.kt`, `data/ReferenceAudioPlayer.kt`, `REGRESSION_V12.md` (v24.6 section), `CHANGELOG_V25.md` (v25.16 - v25.23), `VERSION_INDEX.md`, and `docs/waqf-audit/reverify.py` for the corpus numbers.

## 12. خلاصة بالعربية

مشكلة صوت الكلمة التي عليها علامة وقف كانت عيبين منفصلين، لا عيبًا واحدًا:

1. **الكلمة التي عليها العلامة لم يُشغَّل لها مقطع أصلًا (v24.6):** الـ API يرسل نص الكلمة ثم مسافة ثم علامة الوقف (`ٱللَّهِ ۚ`). المقارنة القديمة `normalized()` تحذف العلامات المدمجة لكنها تُبقي المسافة، فتفشل المطابقة، فيرفض التطبيق تشغيل المقطع. الحل: `normalizedWord()` تحذف علامات الوقف والمسافات أيضًا، للمقارنة فقط.
2. **الكلمة التي بعد العلامة كانت تُسمع بصوت الكلمة التالية (v25.16):** رقم ملف الصوت في الـ API يسبق موضع الكلمة بعد علامة الوقف (الكلمة 5 في 4:70 يشير الـ API إلى الملف 006)، بينما ملفات الموقع مرقّمة بالموضع: 001 إلى 007 موجودة و008 غير موجودة. الحل: يُبنى اسم الملف من موضع الكلمة. القياس اليوم على 6,236 آية: 27,962 كلمة رقمها في الـ API يخالف موضعها، و4,455 منها يشير إلى ما بعد آخر كلمة في الآية.

ثم في v25.18 إلى v25.22: الرجوع إلى صوت الآية عند فشل صوت الكلمة، وبناء الرابط محليًا بلا اتصال، وإصلاح الأرقام العربية الهندية في الرابط على أجهزة اللغة العربية (`Locale.ROOT`). يبقى 7 آيات على مسار الـ API لاختلاف عدد الكلمات، و3 كلمات يختلف رسمها عن الـ API فتصل إلى صوت الآية.

القياس الكامل والاختبارات في القسم 7. ما لم يُعَد تشغيله اليوم: فحص Whisper ASR على 4:70 و2:111 المسجَّل في `CHANGELOG_V25.md`، وأرقام الفحص القديم (4,808 و57) التي لم أستطع إعادة إنتاجها. ولم يُختبر شيء على هاتف في بيئة البناء؛ دليل الجهاز هو تقارير المالك.
