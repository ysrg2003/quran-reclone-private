# Approved version 06 (النسخة المعتمدة رقم 06)

Approved by the user on Telegram (message 41292282, relayed by the main agent), replying to the dagger3 delivery. This is dagger3 (v05 base + dagger/waqf + hamza + final alif/ha). It has NOT been tested on a phone yet.

## What it is
- Source: tag approved-v06, branch dagger-v05. Code commit a05afd2a0c6156277e1d04fa2dd4aaeb9432e297 (tag apk-v05-dagger3-waqf) plus this docs folder.
- APK (release asset): quran-v05-dagger3-waqf-D-id-private.apk, package com.example.quranoffline.apiaudioreclone.v05dagger, versionCode 3, versionName 0.1.0-v25.60-dagger3.
- APK SHA-256: 1ed26b1411aab135692927d7f67985a2f93e1bab0c0e8bb5d3f84692a7a4ba85
- Signing cert SHA-256: 97ad57abe7a637f1f94c68ef528ebd47d389c9727d5f5eeeada9fef8a9dcbf50 (D key)
- Not in the repo or the release: any keystore or password.

## Base
approved-v05 (v25.60, commit a5303c4). The v25.61-65 features (muqatta'at letter mode, letters log, held-letters fix, version display) and the recognition-language (ar-PS) option are NOT included.

## Matcher rules added on top of v05 (extra accepted forms only, originals still accepted)
1. Dagger alif (U+0670) and dagger+waw become alif; a silent alif inside a word is dropped; pause signs U+06D6-06DB are ignored.
2. Waqf (stop) forms: ta marbuta as ha, tanween (fathatan) as alif, rectangular zero, silent final alif accepted with or without the alif.
3. Hamza seats ؤ ئ ء also fold to alif; hamza on alif (أ إ آ ٱ) is alif. Examples: يؤمنون=يامنون, سئل=سال, جزء=جزا, تيأسوا=تياسو.
4. About 231 words with the tatweel as hamza placeholder accept alif, nothing, ya or waw in that place (تسئلوا=تسالو, شيئا=شيا).
5. Final alif and final ha accepted in both directions: مسؤولا=مسؤوله (also مسئولا, مسولا), وجهه=وجها. Only a real letter ha at the end, not ta marbuta.
User's explicit list: hamza as alif, final alif/ha both ways, ta marbuta as ha at a stop, tanween as alif, silent alif words. Assumptions about how Google writes Arabic: it drops the hamza or writes it as alif/waw/ya, writes ى as ي, writes ة as ه at a pause.

## Known limits
- Untested on a phone.
- The alif/ha rule makes about 2,400 more word pairs identical to the matcher (709 distinct by bare spelling; shared forms 4657 -> 6711). See colliding-forms-before-hamza.txt and colliding-forms-after.txt.
- Numerals ("100" for مئة) are not covered.
- 14 muqatta'at words (الم, المر, حم, طه, يس, ص, ق, ن ...) fail the "original form" regression test both before and after; they are handled by a separate mechanism (original-forms-failures-muqattaat.txt).
- The ar-PS recognition-language option is not included.

## Files here
waqf-silent-alif-list-v05-dagger.txt (words with a silent alif), waqf-corpus-coverage.txt, colliding-forms-*.txt, original-forms-failures-muqattaat.txt, and the recovery/build docs copied from approved-v05. App settings and config live in the source (app/build.gradle.kts, build-lang.sh, gradle.properties).
