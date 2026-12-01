# v19 (tafsir16, versionCode 19) - test build, untested on a phone

Base: v18 (tag apk-v06-tafsir15). Package com.tarteelak.quran. Cert SHA-256 9991c42af435d983bf1b47a4ff0e95f02fb92d2998e6ba71dae3d8b55b08a958 (same key as approved-011).
App name: "ترتيلك: اقرأ وارتق ورتل" (about 5 characters longer than the old label; may truncate under the icon. Fix if so: launcher label "ترتيلك" only).

## Changes vs v18
- Download settings (audio, words, tafsir) show the size of every download before it starts. Sizes are HEAD/Content-Length measurements (153,580 requests, 0 failures, throttled about 20 req/s, nothing kept or rehosted), stored in assets/measured_sizes.json. Tafsir on-device size is marked "تقدير" (estimate); network size "مقاس فعليًا" (measured).
- About: app name card; dedication; hadith; open-source card with GitHub button; "where everything comes from" card; "what is our work" card; "سبب التسمية" card (Abu Dawud 1464 hadith, source wording, linking line); database and rights card with privacy policy and terms buttons and the Quran Foundation / reciter credit.
- CREDITS.md: KFGQPC line now states only "no written permission obtained".
- Tests: MeasuredSizesAssetTest added; full unit test suite green.
