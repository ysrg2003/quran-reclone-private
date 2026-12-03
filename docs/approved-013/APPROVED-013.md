# approved-013 (Tarteelak 1.0.10)

Approved by the owner in Telegram, relayed by main, 3 Dec 2026 01:44 Cairo. His words:

> اعتمد اخر نسخة برقم 013 مع ملاحظة شغالة 100% ولا تحتاج الى اي تغييرات ، وقم بالتوثيق

His designation: this build is approved release 013, it works and needs no changes, and it is to be documented. That is his statement, recorded as he gave it. Nothing beyond what he said is claimed here.

## Identity
- App name: ترتيلك: اقرأ وارتق ورتل
- Package: com.tarteelak
- versionCode 32, versionName 1.0.10
- Signing cert SHA-256 (public): 9991c42af435d983bf1b47a4ff0e95f02fb92d2998e6ba71dae3d8b55b08a958 (alias "reclone"), same key as 1.0.9
- APK sha256: ecebe60bd1479801a862cdedccac93b0c7d5021997b429513a28872d65065046 (6,332,934 bytes)
- Installs over the earlier 1.0.x builds: same package and same key.

## Source
- Repo ysrg2003/tarteelak, branch tafsir-v06, commit dc42a621ab32dd54fed4b3db2412e472f90cc817 (the commit that carries the 1.0.10 source changes).
- Public release page: https://github.com/ysrg2003/tarteelak/releases/tag/tarteelak-v1.0.10 - this is the 1.0.10 release itself, not a copy of it. The owner sent this link himself (Telegram 53782594, 3 Dec 2026) and asked for it to be marked as approved release 013 in place instead of creating a duplicate. The release title is now "approved-013 (Tarteelak 1.0.10)" and its body carries the approval note below. The tag name, the commit it points at and the asset are unchanged: asset Tarteelak-1.0.10.apk, sha256 ecebe60bd1479801a862cdedccac93b0c7d5021997b429513a28872d65065046, 6,332,934 bytes, re-checked from the release API after the title and body edit.
- His note on this release, in English as relayed: "works 100%, needs no changes". In his own words from the earlier message: "اعتمد اخر نسخة برقم 013 مع ملاحظة شغالة 100% ولا تحتاج الى اي تغييرات ، وقم بالتوثيق".
- Drive copy: https://drive.google.com/file/d/1wbF0iiWqVunlYZRDH5ZS-CnZ7lM8XDop/view
- The GitHub pre-release test-1.0.10 carries the same APK as a test asset.
- Unit suite at build time: 420 tests, 0 failures, 6 skipped.

## What this build contains (changes against 1.0.9)
- R8 shrinking and unused-resource removal are on. The keep rules keep line numbers and annotations so a crash report still reads, and keep the app's own classes by name; unused library code and the unused icon classes are what goes. The rules are the ones the owner approved on the 1.0.9-r8test build.
- The eye button is gone from the full-screen reader, and so is its "select an ayah first" toast. The dead code went with it: the hide/show card in the reading screen, its `onToggleHidden` parameter, the two visibility icon imports, `QuranViewModel.toggleHidden()` and `keepTextVisibleInTasmee`. Tasmee always hides at the start now; Stop or Back reveals the text.
- Offline, and a network drop mid-session, no longer end the tasmee. The session starts exactly as it does online, with the text hidden, and simply recognises nothing; the page never jumps and nothing hangs. `MicStart.sessionWithoutRecognizer(online, failureNoNetwork)` decides, `RecognitionUpdate.Failed` now carries `noNetwork` (set for ERROR_NETWORK, ERROR_NETWORK_TIMEOUT, ERROR_SERVER, ERROR_SERVER_DISCONNECTED), and the one notice line, shown once per session, is: "لا يوجد اتصال، التسميع يعمل بدون تعرّف صوتي."
- The first-run setup screen carries one line under its progress bar: "شاشة تُعرض مرة واحدة فقط، وتستغرق حتى ٢٠ ثانية لتجهيز التطبيق." It names the existing 20 s cap; the cap itself is unchanged.
- One new unit test: `MicOfflineTest.aSessionWithoutNetworkRunsWithoutARecognizerInsteadOfFailing`, covering offline from the first tap, a mid-session drop, and an online failure that still restores the page.

## Measured
- APK: 6,332,934 bytes against 16,346,822 for 1.0.9 (61% smaller).
- dex: 3,535,468 bytes against 43,511,748 for 1.0.9 (classes.dex 32,455,520 + classes2.dex 11,056,228), 92% smaller.
- Unit suite: 420 tests, 0 failures, 6 skipped, 102 test classes.
- Signing certificate unchanged from 1.0.9.

## What is not claimed
- The phone checks are the owner's. His statement is recorded as his report, not as a test result.
- R8 is expected to be behaviour-neutral; it was exercised on the 1.0.9-r8test build before this one. No behaviour change is claimed beyond the four items listed above.
- Page 1 of the mushaf is unchanged. The bundled layout asset is byte-identical to 1.0.9; no marker, numbering or line arrangement was altered.

## Archive note
Approved numbers so far: v01 to v06, 010 (versionCode 10, tafsir7), 011 (versionCode 17, tafsir14), 012 (versionCode 29, Tarteelak 1.0.9) and this one, 013 (versionCode 32, Tarteelak 1.0.10). approved-012, its docs, the tag tarteelak-v1.0.9 and every earlier tag and asset are unchanged by this build.
