# Approved version 05 (النسخة المعتمدة رقم 05)

Approved by the user on Telegram (message 39153536, relayed by the main agent) after he ran v25.60 on his phone: he asked to approve it and upload it to GitHub as the approved version "04"; because approved-v04 (v25.55) already exists and must not be overwritten, it is stored as approved-v05. Approved versions 01 to 04 are unchanged. Anything he did not see on his phone is untested on a phone.

## What it is
- Source: tag approved-v05 = app source of tag apk-v25.60-C (91bc62e3dc74fc04540f5b45fac2de796300a6c7) plus this docs folder.
- APK (release asset): quran-reclone-C-v25.60-private.apk, package com.example.quranoffline.apiaudioreclone.c, versionName 0.1.0-v25.60.
- APK SHA-256: 5ee248a2e1a5f8246eb0cbd7764f3e7db75fff82394c29e75f53ad66164b2155
- Signing cert SHA-256: D3:40:25:B8:CF:2A:58:CC:5E:7C:AE:47:01:16:2C:98:6F:7E:50:9F:7C:FF:12:95:0D:AC:BC:7F:FC:AD:C9:42
- Not in the repo or the release: the signing keystore and its password.

## Spec on top of approved-v04 (docs/approved-v04/APPROVED_V04.md still holds)
- Khatma reminder: channel khatma_reminders_s57_N, phone default notification sound (bundled drum sound if none), direct-play safety net, channel status line in the Khatmas screen.
- Reading: a scroll gesture never changes the page; only a separate swipe at the edge does.
- Save marks: the circle's Save mark saves the exact place; opening a page in Reading auto-saves it.
- History: N (default 4, stepper) is a retention cap per kind (hifz marks, reading marks, tasmee sessions, reading sessions); older dropped on the next save. Corrected words are grouped by surah, N surahs kept (default 4); a just-recorded word is never trimmed.
- Export (Excel/Word/PDF): full history, hifz, reading, corrected words. Backup v5 includes marks, sessions, corrected words, goal, checkpoint, settings; restore adds missing records by id.
