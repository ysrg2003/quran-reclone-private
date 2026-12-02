# 1.0.1 (versionCode 21) - test build, untested on a phone

Base: 1.0.0 (tag tarteelak-v1.0.0, versionCode 20). Same package `com.tarteelak`,
same signing key.

## What changed

### 1. Tafsir sizes are measured, not estimated
Every tafsir download size the app shows is now the measured size of the files
the app actually writes for that book, per surah, for all five tafsir books
(16, 90, 94, 93, 14). The word "تقدير" (estimate) and "نحو" (about) are gone
from every place a size is shown.

- `app/src/main/assets/measured_sizes.json`: `tafsirDisk` replaced with the new
  per-surah measurements (114 values per book, exact bytes of the files the app
  writes).
- `TafsirDownloadSettings.kt`: the size line and the disk line now read
  "يشغل على الجهاز: …" and "المتبقي بعد ما نُزِّل سابقًا: …" with the measured
  numbers.
- `AudioDownloadSettings.kt`: the fallback text when the size table cannot be
  loaded no longer says "نحو"; the word-pack size now reads
  "(3.74 جيجابايت، مقاس فعليًا)".
- `MainActivity.kt`: the word-pack dialog uses the same measured wording.

The figure is the exact byte size of the cache files the app writes, computed
from the app's own writer format. It is not a reading taken from a phone, and
it does not count filesystem block rounding.

### 2. The four reminder sounds are gone
- `app/src/main/res/raw/khatma_duff_1.wav` … `_4.wav` deleted, and
  `tools/gen_duff.py` (the generator) deleted with them.
- `KhatmaReminders.kt` no longer loads a bundled sound. Every reminder uses the
  system notification sound (`Settings.System.DEFAULT_NOTIFICATION_URI`).
- No replacement sound was generated. The app now bundles no audio file at all.

### 3. Third-party files documented (no behaviour change)
- `docs/THIRD_PARTY_FILES.md`: one row per third-party file - path, what it is,
  where it came from, the licence or terms as they read, and whether written
  permission exists. It states plainly that there is no written permission from
  KFGQPC or from QUL/Tarteel.
- `docs/CONTENT_SERVER.md`: how to run your own content host - file layout, the
  Content Sync job, the 3-day refresh against the 7-day rule, how the app points
  at it, and the access-key step for 1.0.2.
- `app/src/main/assets/third_party_licenses/CREDITS.md` and `NOTICE.md`:
  speech-matching forms and the no-bundled-audio fact added; content host
  refresh stated as 3 days.
- `docs/approved-010/licensing-audit-tafsir7.md` item 15 corrected: it said
  `recognizer_forms.json` was derived from the Word text under KFGQPC terms. It
  is not; the file states its own source as Quran.com API v4 `text_imlaei`.
- `tools/gen_recognizer_forms.py`: regenerates
  `app/src/main/assets/quran/recognizer_forms.json` from that endpoint and
  reproduces all 6,226 committed entries. `--check` compares, `--write`
  rewrites. Fetch date of the committed file: 2026-12-02.
- `recognizer_forms.json`: the `source` field now reads "Quran.com API v4,
  text_imlaei, diacritics stripped, plus this app's own recognizer rules;
  comparison only, never displayed". Only that string changed; the forms are
  identical.

## Not in this build
The content-host access key is 1.0.2, after this build is installed and
confirmed on the phone. Nothing in 1.0.1 sends or checks that key.

## Build facts
- versionCode 21, versionName "1.0.1", package `com.tarteelak`.
- Signing key: `tarteelak.jks`, certificate SHA-256 9991c42a…a958.
- Content base URL: `https://quran-content.pages.dev`.
- Flavor: online release.
