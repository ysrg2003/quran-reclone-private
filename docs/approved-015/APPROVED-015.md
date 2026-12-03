# approved-015 (Tarteelak 1.0.11)

Approved by the owner in Telegram, relayed by main, 3 Dec 2026 19:10 Cairo (message 54853017, a reply to the message that carried the candidate 4 APK). His words:

> اعتمد ك نسخه رقم 015 ثم ارفعي ريليز ووثقه

His designation: the candidate 4 build is approved release 015, to be published and documented. Nothing beyond what he said is claimed here; the phone checks are his.

## Identity
- App name: ترتيلك: اقرأ وارتق ورتل
- Package: com.tarteelak
- versionCode 37, versionName 1.0.11
- Signing cert SHA-256 (public): 9991c42af435d983bf1b47a4ff0e95f02fb92d2998e6ba71dae3d8b55b08a958, same key as 1.0.10
- APK sha256: d0f0f7d8e9800e8a151ef38c254d17810d8c643dbae27a82487d0a7d172325f0 (6,332,926 bytes)
- This is the exact file the owner received as candidate 4. The published asset was downloaded back from the release and its sha256 matches.
- Built locally with the content host key baked in (checked by string presence in the dex, value never printed), R8 on, label "ترتيلك: اقرأ وارتق ورتل".

## Source
- Repo ysrg2003/tarteelak, branch candidate-4-1.0.11, build commit 0b85a732cd8fff4c3207cae2a20432a989973464. Later commits on the branch only change the CI capture script and these docs.
- Release page: https://github.com/ysrg2003/tarteelak/releases/tag/tarteelak-v1.0.11 (title "approved-015 (Tarteelak 1.0.11)", set as latest).
- Asset: https://github.com/ysrg2003/tarteelak/releases/download/tarteelak-v1.0.11/Tarteelak-1.0.11.apk
- Tag tarteelak-v1.0.11 was deleted and recreated on 0b85a73 (it pointed at 74b863e, the retired 1.0.11; see docs/retired-releases/1.0.11.md). Old ref and the retired APK are backed up in /downloads/qs/backup/1.0.11-approved-015/ and /downloads/qs/backup/1.0.11/.
- Unit tests: 22 Tafsir tests pass, including the new TafsirBackendFallbackTest (two local servers, host 403 and API 200).

## What this build contains (changes against 1.0.10)
- Per-ayah tafsir lines replace the global coverage note. Covered by a neighbour: "تفسيرها ضمن تفسير الآية السابقة." / "التالية". Nothing in the book: "لا يوجد تفسير لهذه الآية في هذا الكتاب من الخادم (API)." Table in data/Tafsir.kt (TafsirCoverage): الميسر 6 ayahs, ابن كثير 7, measured against api.quran.com on 3 Dec 2026. 24 ابن كثير ayahs have no tafsir in the API.
- Fallback: Tafsir.fetchChapter, fetch and prefetchPacks use api.quran.com when the content host answers 401/403 or cannot be reached. A missing ayah after a refused host is fetched from the API, not cached as ABSENT. A working host is still used first.
- The reader reserves the top bar height above the page while the bars show (ImmersiveReader.kt).
- One sentence added to the Online/Offline note in TafsirDownloadSettings.kt.

## Measured (emulator, CI, keyless build so the host really answered 403)
- Run 47146060852, commit 3a444ae: page 586, الميسر shows real text; page 406, ابن كثير shows the amber missing line for 30:16 and real text for 30:17 and 30:18. The fallback served both.
- Host check: with key HTTP 200, without key 403, api.quran.com 200.
- Why 1.0.11 first failed: the earlier candidates were built without the content key, so every host request got 403 and the row said it needed internet. 1.0.8 to 1.0.10 carry the key; this build does.

## What is not claimed
- No phone test result is claimed beyond the owner's approval.
- No external tafsir source was added. No book's words sit under another book's name.
- The CI build has no key (the repo Actions secret RECLONE_CONTENT_KEY does not exist yet), so CI stills show the fallback path, not host text.

## Archive note
Approved numbers: v01 to v06, 010, 011, 012, 013 (1.0.10) and this one, 015 (versionCode 37, Tarteelak 1.0.11). approved-v01..v06, 010..013 docs and every earlier tag and asset are unchanged. The 1.0.11 number was reused for this fixed build.

## Known issues / leftover text (owner's decision, 3 Dec 2026)
- The Online/Offline settings note still says typed tasmee works locally in both builds (MainActivity.kt:862, inside EngineCard, Settings section 3 "محرك التعرف ومحرك التسميع"). The claim is false.
- Typed tasmee has no reachable UI. Its only screen is RecitationCard (MainActivity.kt:1045), called only from ReaderScreen (:1416); ReaderScreen's only call site is `4 -> ReaderScreen(...)` (:374) inside the Scaffold guarded by `if (!immersive && tab != 4)` (:264), and since a477e3d (27 Nov 2026, "v20: full-bleed reader") `LaunchedEffect(tab) { if (tab == 4) immersive = true }` (:248) with `if (immersive || tab == 4) ImmersiveReader(...)` (:432) means tab 4 always draws ImmersiveReader. ImmersiveReader.kt has no typed input. The typed code is still compiled in (QuranViewModel.kt:255, :896, :902, :906; typed flags in RecitationMatcher.kt:124 and PronunciationSpeechMatcher.kt); only its screen is unreachable.
- The same sentence was in the 1.0.10 build (tag tarteelak-v1.0.10, commit dc42a62, line 862) and 1.0.10's release notes did not mention it. It is not new in 1.0.11 and not caused by candidate 4; candidate 4 branched from dc42a62, before the removal commit.
- The fix is one line, deleting that sentence from EngineCard. It is already written as commit 929e0a3 on tafsir-v06 (3 Dec 2026 04:43), which is not an ancestor of 0b85a73 and so is not in this build.
- The owner's decision on 3 Dec 2026: leave the line in the app, no new build, and record it here and in the release notes so the mistake is not repeated.

## Superseded, 3 Dec 2026 20:44 Cairo
The owner approved the one-line fix as approved-016 (Telegram 55252743) and it is now the published 1.0.11: versionCode 38, sha256 a9613cc8e370cf0ce9f852e60643e7f8926cb31b68aa51c9a92d0aeccd2dff08. The tag tarteelak-v1.0.11 and the release asset now carry that build; this versionCode 37 APK is archived at /downloads/qs/backup/1.0.11-approved-015/ and in Drive. See docs/approved-016/APPROVED-016.md on branch candidate-5-1.0.11. Nothing in this document is retracted.
