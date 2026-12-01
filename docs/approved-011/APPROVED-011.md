# approved-011 (tafsir14)

Approved by the user after he installed and used v17 on his phone and reported that it works excellently and behaves like approved-010 (Telegram 44474627, relayed by main, 2026-12-01). This is the first build since approved-010 that he confirmed on a phone himself.

## Identity
- App name: ترتيلك: اقرأ وارتق
- Package: com.tarteelak.quran
- versionCode 17, versionName 0.1.0-v25.60-v06-tafsir14-original-api-audio-reclone-private
- Signing cert SHA-256 (public): 9991c42af435d983bf1b47a4ff0e95f02fb92d2998e6ba71dae3d8b55b08a958 (alias "reclone", 4096-bit RSA)
- APK sha256: a733b5bbe63a9e74df0936ab0265690c9f017f0b59c58add300833f574e38643 (16,440,058 bytes)
- Installs over approved-010: same package and same key.

## Source
- Repo ysrg2003/quran-reclone-private, branch tafsir-v06, commit 6dbea88e63759920408a9501662c3125b12f1a31, tags apk-v06-tafsir14 and approved-011.
- Snapshots of app/build.gradle.kts and AndroidManifest.xml and the sha256 of the bundled timing asset are in this folder.

## What this build contains, against approved-010
- Whisper removed; recitation recognition uses the Android system recognizer (owner decision 2026-11-30).
- Tafsir text and mushaf page layout come from the owner's own content host, https://quran-content.pages.dev, built from Quran Foundation Content Sync and re-synced every three days; the app refreshes stored copies after 7 days and keeps the old copy if a refresh fails.
- Word timing for playback highlighting comes from the Quran Foundation API rows, with merged rows split across the words they cover and missing words filled from the gap between neighbours (v16). This fixes 20 ayahs whose word highlight was skipped, including 30:2, 56:22, 69:2, 12:1 and 74:41.
- Correction (tasmi') playback uses the bundled measured Husary timing file again, exactly as in approved-010, whenever Husary is the chosen reciter; other reciters use the API rows.
- Credits, notices and privacy text are in the app (licenses screen), including the provenance and terms of the bundled Husary timing file.
- Layout setting wording now states the real source.

## Bundled Husary timing file
- Path: app/src/main/assets/quran/audio_timing/Husary_Murattal.json, 6,066,910 bytes, byte-identical to approved-010.
- Source recorded inside the file: Quranic Universal Library (qul.tarteel.ai), recitation resource 112, recitation id 20, segments endpoint /api/v1/audio/ayah_segments/20, audio from audio-cdn.tarteel.ai/quran/husary.
- It is third-party timing data derived from a specific recording, not Quran Foundation Content, and not covered by the Quran Foundation Developer Terms. QUL and Tarteel are credited in CREDITS.md. No written permission specific to this app has been obtained; if QUL or Tarteel ask for removal, delete the file and correction falls back to the API rows.
- History: present in approved-010, removed in v11 during the licensing cleanup, restored in v17 by the owner's decision on 2026-12-01.

## Not included, by design
- The signing keystore and its password (kept separately in the private Drive folder with the owner).

## Open items
- The public content host carries robots.txt Disallow and an X-Robots-Tag noindex header; stronger app-only delivery (a Worker requiring an app header) was offered and not chosen.
- QF written confirmation that the public static host counts as the app's own backend was not requested; the owner chose not to ask for now.
