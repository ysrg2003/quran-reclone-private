# Release notes: Tarteelak 1.0.10 (approved-013)

Release 013 of the app, approved by the owner on 3 Dec 2026 (see APPROVED-013.md for the approval record and the APK identity). This file is written for whoever works on the project next: what changed in the source, why, and what was measured.

## Summary

1.0.10 is 1.0.9 plus one packaging change and four behaviour changes. The packaging change is R8. The behaviour changes remove a control the owner did not want, make tasmee always hide, make an offline or dropped-connection tasmee run silently instead of failing, and add one line to the first-run setup screen.

Nothing in the Quran text, the page layouts, the recitation matching rules or the audio paths changed. The bundled layout asset (`app/src/main/assets/quran/`) is byte-identical to 1.0.9.

## Packaging: R8 shrinking and resource shrinking

`app/build.gradle.kts`: `isMinifyEnabled = true`, `isShrinkResources = true`, ProGuard files `proguard-android-optimize.txt` plus the project's own rules.

`app/proguard-rules.pro` keeps:

- `SourceFile`, `LineNumberTable`, annotations, `Signature`, `InnerClasses`, `EnclosingMethod`, so a stack trace still names a line.
- `-keep,allowoptimization class com.example.quranoffline.** { *; }` — the app's own classes stay by name. The app is small next to the libraries, and keeping it removes any chance that a name-based lookup inside a library loses a class it expects.
- `-dontwarn` for kotlin, org.jetbrains.annotations and javax.annotation.

The same configuration was shipped first as the 1.0.9-r8test build (versionCode 31, throwaway key) so the owner could exercise it before it touched a release build. The mapping file for this build is archived outside the repository with the build backups.

## Removed: the eye button

The full-screen reader's eye button is gone, along with its "select an ayah first" toast. The dead code it left behind went with it:

- `ImmersiveReader.kt`: the `IconButton` that called `toggleHidden()`, and the toast.
- `MainActivity.kt`: the hide/show card in `ReaderScreen`, its `onToggleHidden` parameter and the two visibility icon imports.
- `QuranViewModel.kt`: `toggleHidden()` and the `keepTextVisibleInTasmee` flag.

Tasmee now always hides the text when a session starts (`tasmeeHidText = true`, `hidden = true`), and Stop or Back reveals it. The old behaviour, where turning the text back on during a session made later sessions start visible, no longer exists.

## Changed: offline and mid-session network drops

Before 1.0.10 an offline tap refused to start at all, and a session that lost its connection failed and put the page back. Both now run the tasmee normally with no recognizer:

- `MicStart.sessionWithoutRecognizer(online, failureNoNetwork)` — true when there is no connection, or when the recognizer failed for a network reason.
- `RecognitionUpdate.Failed` carries `noNetwork`, set by `OnlineSpeechSession` for `ERROR_NETWORK`, `ERROR_NETWORK_TIMEOUT`, `ERROR_SERVER`, `ERROR_SERVER_DISCONNECTED`.
- `QuranViewModel.startRecognitionOrSilent()` starts the recognizer or runs the session silently; the `Failed` handler keeps a silent session instead of calling `afterFailure` when the reason is the network.
- The notice line, shown once per session and not on every mic press: `لا يوجد اتصال، التسميع يعمل بدون تعرّف صوتي.`

The intent is that a user with no connection can still recite and reveal the page word by word as they tap through, instead of being stopped by a dialog or a notice.

## Added: one line on the first-run screen

`SetupScreenContent.kt` carries `ONCE_ONLY_LINE`: `شاشة تُعرض مرة واحدة فقط، وتستغرق حتى ٢٠ ثانية لتجهيز التطبيق.` It is drawn under the progress line. It names the existing 20 s cap (`FirstOpenSetup.HARD_MAX_MS`); the cap itself is unchanged.

## Tests

One test added, `MicOfflineTest.aSessionWithoutNetworkRunsWithoutARecognizerInsteadOfFailing`, covering three cases: offline from the first tap, online with a mid-session network failure, and online with a real failure (which still restores the page).

Full suite at build time: 420 tests, 0 failures, 6 skipped, 102 test classes.

## Measured

| | 1.0.9 | 1.0.10 |
|---|---|---|
| APK | 16,346,822 bytes | 6,332,934 bytes |
| dex total | 43,511,748 bytes (classes.dex 32,455,520 + classes2.dex 11,056,228) | 3,535,468 bytes (single classes.dex) |
| versionCode | 29 | 32 |
| unit tests | 419 | 420 |

The signing certificate is unchanged (`9991c42a…`), so 1.0.10 installs over 1.0.9.

## Not claimed

- No device testing is claimed here. The phone checks are the owner's, and his report is recorded in APPROVED-013.md as his.
- R8 is treated as behaviour-neutral because the owner exercised the 1.0.9-r8test build, not because of an automated check.
- No release tag or public release page exists for 013 yet.
