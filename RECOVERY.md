# RECOVERY: Quran study app reclone (private)

No secrets are in this file. Last updated 2026-11-27 (after the build box was wiped once).

App id `com.example.quranoffline.apiaudioreclone`. Flavors: online, offline. Compose UI, whole app RTL.

## What lives where

| Item | Location | How to get it |
|---|---|---|
| Source code, all commits, tags apk-v12 to apk-v20.1 | Public GitHub repo `ysrg2003/tarteelak`, branch `main` (renamed 2026-12-01 from `quran-reclone-private`, which still redirects) | `git clone https://github.com/ysrg2003/tarteelak.git` (public read, no credential; pushing needs a credential, see below). |
| Source bundle (offline copy) | Drive folder `1pPFP2ascGIQfE9uERpv-sgBEMtiiWIAY`, files `quran-reclone-full-v20.1wip.bundle.part00..02` and `SOURCE_BUNDLE_v20.1wip_SHA256.txt` | Download all parts, `cat ...part* > b.bundle`, check the sha256 in the txt, `git clone b.bundle src`. This one is the state at v20.1 work-in-progress. Newer work is only on GitHub. |
| Old v11 bundle | Drive: `quran-reclone-source-20261126-2354.bundle.part00..02` | Same steps. Stops at v11 (old). |
| Release keystore | Drive folder above: `reclone-release.jks` (alias `reclone`) | Download. Never commit it. |
| Keystore password | Drive folder above: `reclone-release.jks.password.txt` | Download. Move it somewhere safer than next to the keystore if you can. |
| Signed APKs, one per release | Drive folder above, `quran-reclone-*-v<N>-private.apk` | Each APK is listed in `VERSION_INDEX.md` with sha256, size, commit and tag. v12 to v20 are signed with the OLD debug key (lost). v20.1 and later use the new release key (cert sha256 `e4c456fc66939c6325619cd5013bd599fbf0da679c9a73fbdc18f769fec9ff5e`). The two keys differ, so v20 to v20.1 needs an uninstall. |
| Release log | Drive: `VERSION_INDEX.md`, `REGRESSION_V12.md` | Download the newest copy (by modified time). |
| Per-surah audio sizes | Generated into `data/AudioPackSizes.kt` (in git) | Source of truth is the file in git. To re-measure: HEAD each `https://mirrors.quranicaudio.com/everyayah/Husary_64kbps/SSSAAA.mp3`, sum `Content-Length` per surah (total 1,229,657,563 bytes). |
| Whisper native lib | `app/src/main/jniLibs/arm64-v8a/libwhisper_jni.so` (in git) | Built once earlier, copied from the v20 APK. Not rebuilt from C++ source. |

## Build tools (not in git; reinstall)

Put them under `/downloads/quran-study/toolchain` (any path works if you edit `gr.sh`).

- JDK 21 (Adoptium Temurin): `https://api.adoptium.net/v3/binary/latest/21/ga/linux/x64/jdk/hotspot/normal/eclipse`
- Gradle 8.7: `https://services.gradle.org/distributions/gradle-8.7-bin.zip`
- Android command line tools 11076708: `https://dl.google.com/android/repository/commandlinetools-linux-11076708_latest.zip`, then `sdkmanager --licenses` and `sdkmanager "platforms;android-35" "platforms;android-34" "build-tools;34.0.0" "platform-tools"` with `JAVA_HOME` set to the JDK.
- Needs about 2 GB RAM. Gradle runs with `--no-daemon -Xmx700m` and the in-process Kotlin compiler.

## Build steps

Write `local.properties` with `sdk.dir=<toolchain>/android-sdk`. Then, with `JAVA_HOME`, `ANDROID_HOME` and `ANDROID_SDK_ROOT` exported:

1. Tests: `gradle -q --no-daemon -Pkotlin.compiler.execution.strategy=in-process :app:testOnlineDebugUnitTest` (193 tests expected).
2. Release APK: `gradle -q --no-daemon -Pkotlin.compiler.execution.strategy=in-process :app:assembleOnlineRelease -x lintVitalOnlineRelease -x lintVitalAnalyzeOnlineRelease -x lintVitalReportOnlineRelease`
3. Output: `app/build/outputs/apk/online/release/app-online-release.apk`
4. Verify: `<sdk>/build-tools/34.0.0/apksigner verify --print-certs <apk>` and compare the cert sha256 below.

## How to sign with the same key

The release build reads the key from the environment only (see `signingConfigs` in `app/build.gradle.kts`). Without these variables it falls back to the debug key, which is NOT the release key.

```
export RECLONE_KS=/path/to/reclone-release.jks
export RECLONE_KS_PASS=<contents of reclone-release.jks.password.txt>
```

Alias is `reclone`. Expected cert sha256: `e4c456fc66939c6325619cd5013bd599fbf0da679c9a73fbdc18f769fec9ff5e`. If the cert differs, stop: you are signing with the wrong key and the phone will refuse the update.

## Creating a new signing key (only if the release key is lost)

Use this only if `reclone-release.jks` cannot be recovered from Drive. A new key means Android refuses to install the new APK over the installed app (signature mismatch). The user must uninstall the app first, which deletes its local data (marks, khatmat, progress, downloaded audio).

```
export JAVA_HOME=<toolchain>/jdk21
PW=$(python3 -c "import secrets;print(secrets.token_urlsafe(18))")
echo "$PW" > store.pass && chmod 600 store.pass
$JAVA_HOME/bin/keytool -genkeypair -keystore reclone-release.jks -storepass "$PW" -keypass "$PW" \
  -alias reclone -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=Quran Reclone Private"
$JAVA_HOME/bin/keytool -list -keystore reclone-release.jks -storepass "$PW"   # shows the SHA-256 fingerprint
```

Then:
1. Keep the alias `reclone` (the build expects it) and point `RECLONE_KS` / `RECLONE_KS_PASS` at the new files.
2. Back up `reclone-release.jks` and the password to the private Drive folder right away, before the first build. Never put either in git.
3. Build, run `apksigner verify --print-certs` and write the new cert sha256 into `VERSION_INDEX.md` and this file.
4. Tell the user to uninstall the old app before installing.
The current key (created 2026-11-27) has cert sha256 `e4c456fc66939c6325619cd5013bd599fbf0da679c9a73fbdc18f769fec9ff5e`.

## Clean-build proof (2026-11-27)

A fresh `git clone` of this repo into an empty directory was built with the steps above. Result: 193 tests, 0 failures, 4 skipped. The release APK has the same size (17,297,662 bytes) as the archived v20.1 APK, an identical file list, byte-identical contents for every file outside META-INF (the signature folder), and the same signing cert. So everything the app needs is in this repo (source, assets, fonts, `libwhisper_jni.so`, `AudioPackSizes.kt`).

## Needed only for audits, NOT in the repo (not part of the app)

The 4 skipped tests (`RecognizerSpellingCorpusTest`, `ImlaeiCorpusAuditTest`, `TrackerCorpusAuditTest`, `AsrTranscriptAuditTest`) run only when these environment variables point to data files, and skip otherwise:
- `WORDS_TSV` (words.tsv), `PAIRS_TSV` (pairs_full.tsv, imlaei_pairs.tsv), `ASR_TSV` (recognizer transcripts of Alafasy audio).
- They were generated files on the old build box and were lost in the wipe. They are not backed up. They can be regenerated from the assets in `app/src/main/assets/quran` with the scripts in `scripts/` (word and pair tables) and by running a speech recognizer over reference audio (ASR table). I have not regenerated them. They are large and derived, so they are not stored in git.
- The only effect: these four audit tests do not run until the data is rebuilt. The 189 other tests run.

## Binary pieces and how each is obtained

- `app/src/main/jniLibs/arm64-v8a/libwhisper_jni.so` (3 MB, whisper.cpp, MIT): committed in git (taken from the v20 APK). Its recipe is now in `native/` (JNI source, CMakeLists, `build.sh`, README with what is proven vs reconstructed). A rebuild matches in size and in all 3,817 dynamic symbols but is not byte-identical, so the committed binary stays.
- `AudioPackSizes.kt`: in git; re-measure with HEAD requests if the audio mirror changes (see table above).
- Quran text, layout and timing assets, fonts: in git under `app/src/main/assets`. Quran Foundation content is never redistributed from this repo; users download packs into private storage in the app.

## After every build (standing rule)

1. Copy the APK to the archive with a new name, never overwrite old ones.
2. Commit, `git tag apk-v<N>`, add a row to `VERSION_INDEX.md` and a section to `REGRESSION_V12.md`.
3. Push `main` and the tag to GitHub (use `git push <url> main apk-v<N>`; pass the token with `http.extraheader`, never put it in a remote URL or a file in the repo).
4. Upload the APK, `VERSION_INDEX.md` and `REGRESSION_V12.md` to the Drive folder. Back up the keystore only when it changes.

## Known gaps

- Old APKs v12 to v20 cannot be re-signed with their original key.
- Unit tests that use ASR and pairs data files (`ASR_TSV`, `PAIRS_TSV`, `WORDS_TSV`) were run without those files after the wipe. They passed (193).
- v12 to v20 source was rebuilt by replaying logged edit commands onto the v11 bundle. The v20.1 APK matches the v20 file list, and the dex differs only by the v20.1 change.
- The original base project is never pushed to its own origin. Only this private repo gets pushes.

## GitHub Actions (`.github/workflows/build.yml`)

Two jobs: `apk` (tests, signed `assembleOnlineRelease`, apksigner verify, uploads APK + file list + dex hashes as an artifact) and `native` (rebuilds `libwhisper_jni.so` with `native/build.sh` pinned to whisper.cpp 79b11911..., compares symbols with the committed binary, uploads the result).
- Repo secrets (set 2026-11-27, values never in git or logs): `RECLONE_KS_B64` (keystore, base64) and `RECLONE_KS_PASS`. To reset them, use the repo's Settings > Secrets and variables > Actions, or the API with a token that has `secrets: write`. The same keystore as in Drive must be used, or the cert sha256 will change.
- Proof run 2026-11-27 (run https://github.com/ysrg2003/tarteelak/actions/runs/45967605533, success): earlier runs failed with no steps because Actions would not start on this private repo (cause not visible; a trivial echo job failed too). The repo was made public for that test with the user's approval and set back to private afterwards. On 2026-12-01 the owner chose to keep it public permanently: the repo is now `ysrg2003/tarteelak`, the code carries an MIT LICENSE, and the README states which assets are not ours (KFGQPC text and font, recitations, QUL timing) and that no written permission has been obtained from KFGQPC or QUL. Pushing still needs a GitHub credential; the sandbox has none by default.
- Result: the Actions APK has the same size (17,297,662 bytes) as the archived v20.1 APK, an identical file list, byte-identical contents for every file outside META-INF (including all dex files), and cert sha256 `e4c456fc66939c6325619cd5013bd599fbf0da679c9a73fbdc18f769fec9ff5e`. The whole-file sha256 differs (the signature block in META-INF carries different data). Tests passed (the job succeeded).
- Native job in the same run: the CI rebuild of libwhisper_jni.so has the identical list of dynamic symbols but is not byte-identical to the committed binary (3,020,552 vs 3,020,584 bytes). The committed binary stays.
- If Actions fails to start again, check Settings > Billing and plans for ysrg2003 first.

## Status
Latest release: v24.5 (tag apk-v24.5, same release key e4c456fc...9ff5e).

## Visibility boundary
- The repo was public from 10:41 to 10:45 on Nov 27 for one CI test, then set back to private.
- Going back to private does not recall clones or forks made in that window. A negative check (0 forks, 0 stars, 0 watchers at 11:55) does not rule out clones.
- Do not make this history public again. Future CI must run privately, or in an asset-free test repo.
- Actions artifacts (private now): quran-reclone-release and libwhisper_jni-rebuilt, retention 90 days, expiring 2027-02-25.

## User decisions (hide ayahs)
- 14:03 Nov 27 (Telegram 25439026, 25402046): in the full-screen reader, hide ayahs hides ONLY the selected ayahs (flag HIDE_ONLY_SELECTED). The memorization tab (tab 0) hide button stays as is: it hides the whole page. Do not change either without asking.
