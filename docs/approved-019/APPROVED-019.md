# APPROVED-019 | النسخة المعتمدة 19

Copy 19 of the online flavour (`com.example.quranoffline.apiaudioreclone`, "Quran Memorization Online"), built from
commit 7b6ea0f on 5 December 2026. Copy 18 remains the previous approved copy and is untouched.

## Build identity

| Field | Value |
|---|---|
| versionCode | 39 |
| versionName | 1.0.12 |
| APK | `app-online-release.apk` |
| Bytes | 5,509,250 |
| SHA-256 | `f9871fdc8bc3368074a8c839338979656a802d20fdeb161db237a5374b68fbcf` |
| CI run | 47535976181, success |
| Signed | yes, release keystore from CI secrets |

Copy 18 was 6,112,018 bytes with versionCode 38 / 1.0.11. Copy 19 is 602,768 bytes smaller, which is the QUL timing
file leaving the APK.

## What changed against copy 18

1. `app/src/main/assets/quran/audio_timing/Husary_Murattal.json` is deleted: 6,066,910 bytes, SHA-256
   `ea24ab0a10c7d6f595946bbda777e968746684560f738088a83016a464b346d9`, QUL resource 112 / recitation id 20, no stated
   licence. The owner decided on 5 December 2026 that it comes out.
2. `ReferenceTimingRepository` no longer carries a bundled map, `usesBundled()` or `loadBundled()`, and
   `QuranViewModel` no longer loads the file at startup. Husary now takes the same host-first timing path as every
   other reciter: `/recitation/6/<surah>.json`, then `/verses/by_chapter`, both filled per surah into the same cache.
3. The three credit strings added after copy 18 are in this build: the Quran Foundation sentence, the honest
   speech-recognition wording in Arabic and English, and the quran-align CC BY 4.0 credit.
4. versionCode 39 / versionName 1.0.12, so copy 19 installs as an upgrade over copy 18 and the two builds stay
   distinguishable on a device.

## Why Husary keeps its highlight and its correction clip

The premise was checked against the live host before anything was deleted:

- Host `index.json`, synced 2026-12-05T12:18:47Z: reciter 6 (Husary Murattal) has 114 surahs, 6,236 ayahs, 6,236 ayahs
  with segments, 2,790,017 bytes, 0 skipped records. No ayah lacks segments. Only reciters 8 and 10 have 6,235, the
  missing one being 32:24, where Quran Foundation's own API has no segments either.
- The Husary audio the app plays is `mirrors.quranicaudio.com/everyayah/Husary_64kbps/`, and the host file for reciter
  6 carries exactly those URLs, so the segments describe the audio the app plays. The QUL windows were measured on a
  different file set, `audio-cdn.tarteel.ai/quran/husary/`.
- Word clips never used the bundled file. They use the local `wbw/<surah>_<ayah>_<word>.mp3` path when the word count
  matches, the API path on the seven word-count ayahs, and the ayah clip as the fallback.

## What changes on the phone, measured

Comparing the QUL windows with the host's reciter 6 segments over all 6,236 ayahs: 0 ayahs identical, 21 ayahs where
the segment count itself differs, and the first word's start moves by a median of 550 ms, mean 644 ms, 90th percentile
1,250 ms, worst 4,090 ms. 1,059 ayahs move by more than one second. That shift is the phone test.

## Known limits carried into this copy

- Word timings for every reciter now need the network when a surah is first opened in a session; the bundled file was
  the only offline source, and it was Husary-only. Text, page layout (cached, refreshed every 7 days, bundled fallback)
  and the font still work with no connection.
- The seven word-count ayahs (2:181, 8:6, 13:37, 15:7, 27:20, 36:22, 37:130) still take the deprecated
  `api.quran.com` path for word audio. All seven already refuse on the count check and play the ayah clip, so their
  retirement date changes nothing visible there.
- Nothing in this copy was tested on a physical phone in the build environment.

## Tested and verified before this record

- CI run 47535976181: unit tests green, signed release built, `forms/1.json` with the build key answered HTTP 200.
- APK inspected: `audio_timing` and `Husary_Murattal` appear 0 times in the packaged file list; `1.0.12` is in the dex
  and in the manifest's `versionName`.
