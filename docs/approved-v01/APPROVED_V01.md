# Approved version 01 (النسخة المعتمدة رقم 01)

Approved by the user (Telegram 35407525) after he ran the B build on his phone and said it works.

- Source: this tag, `approved-v01`, same code as `apk-v25.34` (v25.34) plus the build-time options for the B app (commit f1cdc58 "v25.34-B").
- APK: `quran-reclone-B-v25.34-private.apk` (release asset). Package id `com.example.quranoffline.apiaudioreclone.b`, label "Quran Memorization Online B".
- APK SHA-256: 3e4b3f50b7fb6bd8da2664b65acf0d2f885cd95314f51ba75f15f0abcaedbe7a
- Signing cert SHA-256: 89:2C:3C:E3:30:AE:34:44:A3:44:B4:F2:AE:2B:EE:B7:C5:F9:2A:AB:94:39:F2:CD:09:4A:2D:A1:EA:6F:17:ED
- Not in the repo: the signing keystore and its password. They are backed up in the owner's Drive folder only.
- How to build with your own key and id: BUILD_WITH_NEW_KEY.md (no real key or password).
- Docs in this folder: RECOVERY.md (rebuild steps), VERSION_INDEX.md (every APK), REGRESSION_V12.md (regression notes). Per-version changes are in CHANGELOG_V25.md at the repo root.
- Build the B app: `RECLONE_KS=<new keystore> RECLONE_KS_PASS=<password> RECLONE_ID_SUFFIX=.apiaudioreclone.b RECLONE_APP_LABEL="Quran Memorization Online B" gradle :app:assembleOnlineRelease`.
