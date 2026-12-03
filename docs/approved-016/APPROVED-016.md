# approved-016 (Tarteelak 1.0.11, versionCode 38)

Approved by the owner in Telegram, 3 Dec 2026 20:42 Cairo (message 55252743, a reply to the candidate 5 APK). His words, relayed by main: approved as release 016. His phone checks are his; nothing beyond what he reported is claimed here.

## Identity
- App name: ترتيلك: اقرأ وارتق ورتل
- Package: com.tarteelak
- versionCode 38, versionName 1.0.11
- Signing cert SHA-256 (public): 9991c42af435d983bf1b47a4ff0e95f02fb92d2998e6ba71dae3d8b55b08a958, same key as 1.0.10 and as the versionCode 37 build
- APK sha256: a9613cc8e370cf0ce9f852e60643e7f8926cb31b68aa51c9a92d0aeccd2dff08 (6,332,814 bytes)
- Built locally with the content host key baked in (checked by byte presence in the dex, value never printed), R8 on, label "ترتيلك: اقرأ وارتق ورتل".

## Source
- Repo ysrg2003/tarteelak, branch candidate-5-1.0.11, build commit 53a5d277a22927b812970abdae4d16110010b935. Base 0b85a73.
- cc9507b3abc9aecd276d0fbf5dcff9541ff06b34 is the sentence removal, an exact cherry-pick of 929e0a3 from tafsir-v06.
- Release page: https://github.com/ysrg2003/tarteelak/releases/tag/tarteelak-v1.0.11 (title "approved-016 (Tarteelak 1.0.11)", latest).
- Asset: https://github.com/ysrg2003/tarteelak/releases/download/tarteelak-v1.0.11/Tarteelak-1.0.11.apk
- The tag tarteelak-v1.0.11 was moved from 0b85a73 (the approved-015 build) to 53a5d27. The approved-015 APK (sha d0f0f7d8e9800e8a151ef38c254d17810d8c643dbae27a82487d0a7d172325f0) is backed up in /downloads/qs/backup/1.0.11-approved-015/ and in Drive, and its record stays in docs/approved-015/APPROVED-015.md.
- The published asset was downloaded back from the public URL and its sha256, size, versionCode and cert all match.

## What this build contains (the whole change)
- One line: the Online/Offline settings note (MainActivity.kt:862, EngineCard) no longer says typed tasmee works locally in both builds. The rest of that note is unchanged.
- versionCode 37 to 38.
- Nothing else. The typed-tasmee code stays compiled in and stays unreachable; the app has no typed-tasmee screen since a477e3d (27 Nov 2026, full-bleed reader).

## Proof that nothing else changed
- Source diff 0b85a73..53a5d27: two lines in two files, the versionCode and that sentence.
- APK comparison against the approved-015 build: 39 of 42 files inside the APK byte-identical, including resources.arsc and every asset. The three differences are AndroidManifest.xml (aapt xmltree: 102 lines each, only versionCode 0x25 to 0x26), classes.dex (17,274 strings each; exactly one string out and one in, the old note and the new shorter note), and assets/dexopt/baseline.prof (inflated payload 38,800 bytes in both, differing in 4 bytes, the recorded classes.dex checksum).
- The sentence "وضع التسميع بالكتابة يعمل محلياً في الإصدارين" is absent from this build's dex.

## What is not claimed
- No phone test result is claimed beyond the owner's approval.
- No other behaviour change is claimed; the tafsir work and the reader inset are the same code as approved-015.
- The typed-tasmee feature is not restored by this build; only the false sentence is gone.

## Archive note
Approved numbers: v01 to v06, 010, 011, 012, 013 (1.0.10), 015 (1.0.11, versionCode 37) and 016 (1.0.11, versionCode 38). Every earlier tag and asset is unchanged. 015 is superseded by this build, not deleted: its APK is archived and its record stands.
