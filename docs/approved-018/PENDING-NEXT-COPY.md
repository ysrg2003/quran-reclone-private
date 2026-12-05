# Pending for the next copy (not in approved-018)

approved-018 is the build the owner approved on his phone on 5 Dec 2026 (sha b1ce3134, de023f2). It is not rebuilt,
re-tagged or reopened. Everything below is already in the tree and will first appear in the next copy.

## 1. Quran Foundation's credit sentence, in their own words

- What: the exact sentence `Quran data provided by Quran Foundation` added to the credits screen, next to the Arabic
  lines that already name the tafsir editions and the reciters.
- Where: `MainActivity.kt`, the "من أين جاء كل شيء في التطبيق" card, last entry (line ~2093 at the time of writing).
- Why: their letter of 5 Dec 2026 (basit@quran.com) requires the credits screen to show that sentence. The setup screen
  already shows it (SetupScreenContent.kt:89); the credits screen stated the same in Arabic only.
- Status: in the tree, not built. The commit that adds it carries `[skip ci]` on purpose so the APK build does not run
  and approved-018 stays exactly as approved.
- Nothing else about attribution changes: the reciters and the tafsir editions are already named in the same card, and
  the source line naming Quran Foundation (quran.foundation) stays as it is.

## 2. Anything else that lands before the next build

Add it here, with the reason, so the next copy's record can say what changed since approved-018 without anyone having to
diff the tree by hand.

## 3. Speech-recognition wording, decided by the owner on 5 Dec 2026

- The credits said "the system engine on your device, and your voice does not pass through our server". The code uses the
  platform recognizer with no offline preference, so on most phones Google's speech service processes the audio. The
  first half of that sentence was not true on every device.
- His decision: state the honest version and do not change the recognizer call site. The credits now say, in Arabic and
  English, that speech recognition uses the phone's own speech service and that service's privacy policy applies. The
  English line is: "Speech recognition uses your device's built-in speech service, and that service's own privacy policy
  applies to your audio."
- The privacy page served by the content host already said the same thing ("handled by the Android speech recognizer
  service on your device, which may send it to its provider"), so nothing there contradicts the app.

## 4. quran-align credit (CC BY 4.0)

- `app/src/main/assets/quran/pronunciation_reference.json` carries per-word timings from quran-align by Collin Fair,
  licensed CC BY 4.0. The licence permits shipping them in an APK with attribution, and until now the app carried no
  attribution at all, so this is a compliance fix, not a courtesy.
- Added in three places: the credits card in `MainActivity.kt` (one line naming quran-align, Collin Fair and CC BY 4.0),
  the full wording in `app/src/main/assets/third_party_licenses/CREDITS.md` (new section "Word timing data in the
  pronunciation reference (quran-align)"), and the corrected row for that file in `docs/THIRD_PARTY_FILES.md`, which
  previously described it as KFGQPC-derived only.
- The wording credits the author, links the repository and the licence, and states the changes: segments mapped onto this
  app's word tokens, six ayahs reconciled (2:181, 8:6, 13:37, 15:7, 27:20, 36:22), machine-generated and not
  human-reviewed, and not the QUL Husary recording.
