# approved-010 (tafsir7)

Approved by the user in Telegram 43265154 ("save this version as approved version number 010"), relayed by main. This is the user's designation, recorded 2026-12-01. Tested by the user on a phone: NOT confirmed for the changes since tafsir3 (multi-surah picker, name, icon, new package). The designation is the user's decision, not a test result.

## Identity
- App name: ترتيلك: اقرأ وارتق
- Package: com.tarteelak.quran
- versionCode 10, versionName 0.1.0-v25.60-v06-tafsir7-original-api-audio-reclone-private
- Signing cert SHA-256 (public): 9991c42af435d983bf1b47a4ff0e95f02fb92d2998e6ba71dae3d8b55b08a958 (alias "reclone", 4096-bit RSA)
- APK sha256: d68522cb87d14336d55b8bee31f1a15b26cd71cda4067365b39440cfba2b7fb6 (17,759,055 bytes)
- Installs as a separate app from all earlier builds (new package and new key). It cannot update them.

## Source
- Repo ysrg2003/quran-reclone-private, branch tafsir-v06, commit dddca110dee8018f50384fb9f517dabe86e28220, tags apk-v06-tafsir7 and approved-010 (approved-010 is local only until the user decides on repo visibility; not pushed).
- Source snapshot in this archive: approved-010-source-dddca11.tar.gz (git archive, no keystore or password files, checked).

## Build configuration (no secrets)
- compileSdk 35, targetSdk 35, minSdk 26. AGP 8.6.1, Kotlin 2.0.21, Gradle 8.7, JDK 21.0.13 (build box toolchain).
- Flavor online, release build, small heap, run on a 2 GB box.
- Environment variables read by app/build.gradle.kts: RECLONE_APP_ID=com.tarteelak.quran, RECLONE_ID_SUFFIX="" (empty), RECLONE_APP_LABEL_HEX (hex of the UTF-8 app name), RECLONE_KS (keystore path), RECLONE_KS_PASS (password, never stored here).
- Build script: build-lang.sh KEYNAME IDSUFFIX LABEL OUTTAG, invoked as: build-lang.sh tarteelak "" x v06tafsir7
- Launcher icon: user's artwork as an adaptive icon (art scaled into the safe zone on a dark-blue gradient). Source art is 574 px. Rights of this artwork are unclear (see licensing audit).
- Snapshots of app/build.gradle.kts and AndroidManifest.xml are in this archive.

## Features included (all untested on a phone since tafsir3 unless the user says otherwise)
- Tafsir in the reading actions (5 books, Muyassar default), tafsir downloads per book.
- Settings > Downloads: surah picker dialog with filter, range, select all, group buttons, progress outside the picker (ayah audio, word audio, tafsir).

## Not included, by design
- The signing keystore and its password. They are stored separately: keystore and password file in the private Drive folder quran-signing-keys-backup-PRIVATE (owner-only), plus the build box. Not in this archive and not in the repo.

## Known open items (from the licensing audit, see licensing-audit-tafsir7.md)
- QF developer account, credits screen, privacy policy; tafsir offline copy vs Content Sync; KFGQPC Word/text permission; bundled QUL Husary timing file; icon rights. The credits build was cancelled by the user.
