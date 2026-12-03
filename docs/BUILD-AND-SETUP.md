# Build and setup

Everything a new contributor needs to build this app from a fresh clone, with the values checked against the build files on this branch (app/build.gradle.kts, build.gradle.kts, settings.gradle.kts, gradle.properties and .github/workflows/build.yml).

No secret value is written here. Every credential is supplied through an environment variable or a CI secret at build time.

## What the project is

An Android app, Kotlin with Jetpack Compose. One Gradle project, one module (`:app`), two product flavors:

| Flavor | Purpose | applicationId | Notes |
| --- | --- | --- | --- |
| `online` | the published app | `com.example.quranoffline` + suffix `.apiaudioreclone` by default, or `RECLONE_ID_SUFFIX` if set | talks to a content host for tafsir packs; falls back to api.quran.com |
| `offline` | self-contained variant | `com.example.quranoffline.offline` | version name gets `-offline`; expects the reciter audio inside the APK |

## Toolchain

| Item | Version | Where it comes from |
| --- | --- | --- |
| JDK | 21 in CI; Java 17 source/target and Kotlin `jvmTarget = 17` | `.github/workflows/build.yml`, `app/build.gradle.kts` |
| Gradle | 8.7 in CI | `.github/workflows/build.yml` |
| Android Gradle plugin | 8.6.1 | `build.gradle.kts` |
| Kotlin | 2.0.21, with the Compose compiler plugin 2.0.21 | `build.gradle.kts` |
| compileSdk / targetSdk | 35 | `app/build.gradle.kts` |
| minSdk | 26 | `app/build.gradle.kts` |
| Android SDK packages | `platforms;android-35`, `platforms;android-34`, `build-tools;34.0.0` | installed by the CI workflow |

There is no Gradle wrapper in the repository, so use a local Gradle 8.7 (or newer 8.x) and point it at your SDK with `ANDROID_SDK_ROOT` or `local.properties` (`sdk.dir=...`).

## Environment variables

All of these are optional. Unset means the default in the last column.

| Variable | Used by | What it does | If unset |
| --- | --- | --- | --- |
| `RECLONE_APP_ID` | both flavors | sets `applicationId` | `com.example.quranoffline` |
| `RECLONE_ID_SUFFIX` | `online` | applicationId suffix | `.apiaudioreclone` |
| `RECLONE_APP_LABEL` | both | launcher label, plain text | `Quran Memorization Online` |
| `RECLONE_APP_LABEL_HEX` | both | launcher label as the hex of its UTF-8 bytes; wins over `RECLONE_APP_LABEL`. Needed for a non-ASCII label | falls back to `RECLONE_APP_LABEL` |
| `RECLONE_KS` | both | path to your release keystore | release builds are signed with the debug key |
| `RECLONE_KS_PASS` | both | keystore password and key password (the build uses the same value for both; alias is `reclone`) | debug signing |
| `RECLONE_CONTENT_URL` | `online` | base URL of a content host, compiled into `BuildConfig.CONTENT_BASE_URL` | empty, treated as not configured |
| `RECLONE_CONTENT_KEY` | `online` | access key the content host checks, compiled into `BuildConfig.CONTENT_KEY` | empty |

### RECLONE_CONTENT_KEY in plain words

- What it is: the access key that the content host checks before it serves tafsir packs. The app sends it with its requests.
- It is optional. Nothing in the app needs it to build or to run.
- Without it, the host answers 401/403 and the app does not stop: tafsir is fetched from api.quran.com instead, and the tafsir screens still fill with real text. The fallback is in `data/Tafsir.kt` and is covered by `TafsirBackendFallbackTest`.
- CI builds carry no key (the workflow does not set one), so CI builds always exercise that fallback path.
- The value ends up inside `BuildConfig.CONTENT_KEY`, which means it is embedded in the APK you build. Do not commit it, and do not ship a key you would not hand to anyone who installs the app.

## Build commands

Debug, no signing setup needed:

```bash
gradle :app:assembleOnlineDebug
# app/build/outputs/apk/online/debug/app-online-debug.apk
```

Release, signed with your own key:

```bash
export RECLONE_KS=/absolute/path/to/release.jks
export RECLONE_KS_PASS="$(cat /absolute/path/to/release.jks.password)"   # never commit either file
gradle :app:assembleOnlineRelease \
  -x lintVitalOnlineRelease -x lintVitalAnalyzeOnlineRelease -x lintVitalReportOnlineRelease
# app/build/outputs/apk/online/release/app-online-release.apk
```

The `-x lintVital...` flags are what CI uses; drop them if you want lint to run. Release builds have R8 minification and resource shrinking on, with `app/proguard-rules.pro` (the app's own classes are kept by name, attributes for readable crash reports are kept).

Offline flavor, same pattern: `gradle :app:assembleOfflineRelease`. It expects 6236 M4A files at `app/src/offline/assets/quran/audio/husary_aac/`; those files are not in the repository (see below).

Unit tests:

```bash
gradle :app:testOnlineDebugUnitTest
```

## Signing and how to check it

- Keystore alias: `reclone`. Both the store password and the key password come from `RECLONE_KS_PASS`.
- If `RECLONE_KS` is unset, the release variant is signed with the debug key. That is fine for local testing and wrong for anything you publish.
- Verify a built APK:

```bash
apksigner verify --print-certs app/build/outputs/apk/online/release/app-online-release.apk
aapt dump badging app/build/outputs/apk/online/release/app-online-release.apk | head -1
sha256sum app/build/outputs/apk/online/release/app-online-release.apk
```

## Files you must supply yourself

| What | Where it goes | In the repo? |
| --- | --- | --- |
| Reciter audio for the offline flavor, 6236 M4A files | `app/src/offline/assets/quran/audio/husary_aac/` | No. The directory is empty here; the source MP3s are kept outside the repository. |
| A release keystore | anywhere outside the repository | No, and it must never be committed |
| A content host, if you want host-served tafsir | `RECLONE_CONTENT_URL` | No. See [CONTENT_SERVER.md](CONTENT_SERVER.md) for how to run one. |

The Quran text, page layout, pronunciation reference, timing data, metadata and the KFGQPC font are in the repository under `app/src/main/assets/quran/` and `app/src/main/res/font/`.

## Derived files kept in the repository

`app/src/main/assets/quran/recognizer_forms.json` (0.95 MB) is generated data that is committed on purpose: it is the exact table the shipped app was built and tested with, and keeping it means a build needs no network. Its only job is to let a correct recitation match when Android's `SpeechRecognizer` writes a word the way speech-to-text normally spells it.

- Regenerate: `python3 tools/gen_recognizer_forms.py --write`
- Compare without touching the file: `python3 tools/gen_recognizer_forms.py --check`
- The build does not generate it. If it is missing the app still compiles and runs: `data/QuranRepository.kt` (`withRecognizerForms`) keeps its previous behaviour when the asset cannot be read.
- Where it came from, the terms that apply and the open question with Quran Foundation are in [THIRD_PARTY_FILES.md](THIRD_PARTY_FILES.md).

## CI

`.github/workflows/build.yml` runs on pushes to `main` and by manual dispatch:

1. JDK 21, Gradle 8.7, Android SDK packages installed, `local.properties` written.
2. `gradle :app:testOnlineDebugUnitTest`.
3. A release build, signed only if the repository has the secrets `RECLONE_KS_B64` (base64 of the keystore) and `RECLONE_KS_PASS`; otherwise it falls back to debug signing.
4. Signature check, sha256, file list and dex hashes, uploaded as the `quran-reclone-release` artifact.

The workflow sets no content key, so a CI build has no host access and takes tafsir from api.quran.com.

## Licensing

The code is MIT, as recorded in the `LICENSE` file on the default branch. That covers the code only. The content files listed in [THIRD_PARTY_FILES.md](THIRD_PARTY_FILES.md) are not covered by it: the KFGQPC font and Madinah Mushaf text, the Husary recording and the QUL-derived timing data each carry their own terms, and for several of them this project holds no written permission. Read that file before you redistribute an APK built from this repository.
