# Third-party files in this repository

One row per file that is not ours. For each: what it is, where it came from,
the licence or terms as they actually read, and whether we hold written
permission. Written 2026-12-02.

Nothing here claims permission we do not have. Where the answer is "no written
permission", it says so.

The code in this repository is MIT (see `LICENSE`). That covers the code only,
not the content files listed below.

## Files bundled in the app

| Path | What it is | Where it came from | Licence or terms, as they read | Written permission |
| --- | --- | --- | --- | --- |
| `app/src/main/res/font/kfgqpc_hafs_uthmanic_script.ttf` (293 KB) | "KFGQPC HAFS Uthmanic Script" version 2.0, the Quran font. Embedded unmodified. | King Fahd Glorious Quran Printing Complex, `http://fonts.qurancomplex.gov.sa/` (name table IDs 11 and 12) | The font carries its own licence in its name table. Copyright line: "(c) 2010 King Fahd Glorious Quran Printing Complex (KFGQPC), AlMadinah AlMunawarrah, Kingdom of Saudi Arabia. All Rights Reserved. KFGQPC retains full title and ownership of this Typeface both as artwork and font software." Grant: "Permission is hereby granted, Free of Cost, to any person obtaining a copy of this Font accompanying this license, the rights to Use, Copy, Distribute, subject to the following conditions: 1. The Font Software cannot be Sold, Modified, Altered, Translated, Reverse Engineered, Decompiled, Disassembled, Reproduced or Attempted to discover the Source Code of this Font in no means. 2. The Font Software is provided 'AS IS' …" The name table also says: "may not be reproduced, modified without the express written approval of King Fahd Glorious Quran Printing Complex." | **No written permission from KFGQPC.** We rely on the licence text embedded in the font file and use it unmodified. |
| `app/src/main/assets/quran/word_reference_ayahs.json` (7.2 MB) | The Quran text, word by word: 6,236 ayahs, 77,430 words, with per-word display text and a comparison spelling. | Prepared by this project from KFGQPC Madinah Mushaf data (Hafs, Uthmanic script) | Same terms as the KFGQPC font and text above: KFGQPC owns the Madinah Mushaf data; the text is used unmodified. | **No written permission from KFGQPC.** |
| `app/src/main/assets/quran/word_reference_layout.json` (2.4 MB) | Page and line layout of the Madinah Mushaf: which words sit on which line of which page. | Derived by this project from the same KFGQPC Madinah Mushaf data | Same as above. | **No written permission from KFGQPC.** |
| `app/src/main/assets/quran/word_reference_preview.json` (42 KB) | Small preview of the word data, used for fast first paint. | Derived from `word_reference_ayahs.json` | Same as above. | **No written permission from KFGQPC.** |
| `app/src/main/assets/quran/word_reference_preview_layout.json` (15 KB) | Small preview of the layout data. | Derived from `word_reference_layout.json` | Same as above. | **No written permission from KFGQPC.** |
| `app/src/main/assets/quran/pronunciation_reference.json` (15.3 MB) | Per-word pronunciation and spelling reference used when checking a recitation. | Derived by this project from the same KFGQPC Madinah Mushaf text, plus per-word timings from quran-align (Collin Fair, `https://github.com/cpfair/quran-align`) | Text and comparison forms: same as above. Timings: CC BY 4.0, `https://creativecommons.org/licenses/by/4.0/` - redistribution is permitted with attribution, and the app credits quran-align and CC BY 4.0 in its credits screen and in `app/src/main/assets/third_party_licenses/CREDITS.md`. | **No written permission from KFGQPC** for the text side; the quran-align side needs no permission, only the credit. |
| `app/src/main/assets/quran/audio_timing/Husary_Murattal.json` (6.1 MB) | Word timing windows for Mahmoud Khalil Al-Husary's ayah-by-ayah Murattal recording, used to play a one-word correction clip. | Quranic Universal Library (QUL), `https://qul.tarteel.ai/resources/recitation/112`, recitation id 20, segments endpoint `https://qul.tarteel.ai/api/v1/audio/ayah_segments/20`. QUL publishes that recording with its own audio at `https://audio-cdn.tarteel.ai/quran/husary`, and the app does not use that audio: at run time Husary is played from `https://mirrors.quranicaudio.com/everyayah/Husary_64kbps/`. These fields are recorded inside the file. | QUL and Tarteel make this publicly available, but no licence is stated for it: QUL's resource 112 page says "Not yet confirmed". It is not Quran Foundation content and is not covered by the Quran Foundation Developer Terms. Rights in the recording belong to the reciter and the publisher. We do not rehost the audio; it is streamed or downloaded from `https://mirrors.quranicaudio.com/everyayah/Husary_64kbps/`. | **No written permission from QUL or Tarteel.** If either asks for the file to be removed, delete it; correction then falls back to the API rows. |
| `app/src/main/assets/quran/quran-meta-data.xml` (77 KB) | Surah, juz and page structure metadata. | Tanzil, `https://tanzil.net` | The file says: `copyright="(C) 2008-2009 Tanzil.info" license="cc-by"`. Creative Commons Attribution 3.0; full text in `app/src/main/assets/third_party_licenses/LICENSE-CC-BY-3.0.txt`. Attribution is given in CREDITS.md. | Not needed: the CC BY 3.0 licence covers this use with attribution, which we give. |
| `app/src/main/assets/measured_sizes.json` (32 KB) | Measured download sizes per surah, used to show real sizes before a download. | Measured by this project from HTTP responses of the Quran Foundation audio and tafsir hosts. Numbers only, no content. | Ours. | n/a |
| Libraries listed in `app/src/main/assets/third_party_licenses/CREDITS.md` | AndroidX, Compose, Kotlin, Okio and others, packaged in the app. | Their own published artifacts | Apache License 2.0; full text in `LICENSE-APACHE-2.0.txt`. Checked from the libraries' own POM metadata on 2026-12-01. | Not needed: Apache 2.0 covers this with the notice we ship. |

No other third-party file is bundled. In particular the app bundles **no audio
file of any kind**: reminders use the system notification sound, and there is
no bundled music or sound effect (the four `khatma_duff_*.wav` files were
removed in 1.0.1).

## Content that is not in this repository

- **Quran Foundation tafsir text and mushaf page layout.** Not in git. The app
  downloads them at run time, from the Quran Foundation API or from our own
  content host.
- **Recitation audio.** Not in git and not rehosted. It is streamed or
  downloaded on the device from Quran Foundation audio hosts or, for Husary,
  from `audio-cdn.tarteel.ai`.

## The content host

`https://quran-content.pages.dev` is our own static host. It is built from
Quran Foundation Content Sync (tafsirs 16, 90, 94, 93, 14 and the mushaf page
layout for mushaf 2) by the workflow in
`.github/workflows/qf-content-sync.yml` of the private backend repository. It
holds no files in this repository.

What the Quran Foundation Developer Terms allow, in their own words: "A
Developer may obtain Quran Foundation Content through the Content Sync APIs on
its own backend and refresh the Application's device copies from that backend,
provided that the backend copy meets the synchronization requirements above
and device copies are refreshed from it at least every 7 days when connectivity
permits."

- **Refresh interval.** The host re-syncs from Quran Foundation **every 3
  days** (cron `17 3 */3 * *`), and the app refreshes its device copies from
  the host. The requirement is at least every 7 days. 3 days is inside the
  limit, so the refresh side of the terms is met.
- **Who it serves.** The permission is for serving this app's devices. Open
  public access to the host does not follow from that permission. As of
  2026-12-02 the host answers any request with no credentials. A key check is
  being added: 1.0.2 sends a key header, and the host starts rejecting
  requests without it once 1.0.2 is confirmed working on the owner's phone.

## Correcting the record

`docs/approved-010/licensing-audit-tafsir7.md` item 15 used to say that
`recognizer_forms.json` was "derived from the Word text by the project" and so
carried "same terms as the KFGQPC text". That is wrong: the file states its own
source as Quran.com API v4 `text_imlaei`, and its entries reproduce from that
endpoint (see `tools/gen_recognizer_forms.py`). Item 15 in that file is
corrected in place, with the old wording noted there.

## Comparison forms: what ships now

Changed 2026-12-05. Nothing derived from Quran Foundation text ships in the
app any more.

- **What they are for.** One thing only: to make the match succeed when
  Android's `SpeechRecognizer` writes a word the way speech-to-text normally
  spells it. The app compares what the recognizer heard with the expected Quran
  word; the ordinary written spelling of that word (ذلك for ذٰلك, يا أيها
  written as two tokens) lets a correct recitation match. It is used only by the
  recitation matcher. It is never displayed and changes nothing else: not the
  Quran text, not the layout, not the audio, not the scoring rules.
- **Where the spelling comes from now.** Quran Foundation's plain (imlaei)
  spelling, obtained through Content Sync by our own backend and served per
  surah from the content host as `forms/<surah>.json` (see
  [CONTENT_SERVER.md](CONTENT_SERVER.md)). The app stores the copy in its own
  files folder, refreshes anything older than 7 days, and keeps working from
  the stored copy when there is no internet.
- **What is ours.** One rule, in code, not in data: a standalone vocative or
  attention particle (يا، ويا، فيا، ها، وها، فها، أيا، أيها) that speech-to-text
  writes as its own token is merged with the word after it until the token count
  matches this app's word count. `data/RecognizerForms.kt` holds it. No file of
  merged forms is shipped and none is published to the host.
- **What the APK carries.** No form table at all. The bundled file
  `assets/quran/recognizer_forms.json` (0.95 MB) and its generator
  `tools/gen_recognizer_forms.py` were removed in this change. The
  `assets/quran/recognizer_forms.json` path in earlier commits and in released
  APKs (1.0.11 and earlier) is untouched and still carries the old table; that
  is a known gap, accepted by the owner on 2026-12-05, because the alternative
  was rewriting published history.
- **Ayahs that cannot be aligned.** Ten ayahs (2:181, 8:6, 13:37, 15:7, 27:20,
  36:22, 72:16, and 37:130, 60:1, 71:2 which the current fetch adds) have a
  token count that this rule cannot bring to the app's word count. They are left
  alone: each keeps the comparison forms it already has, so no guess is made
  about which word a token belongs to.
- **Terms.** The plain text is Quran Foundation content under the Quran
  Foundation Developer Terms
  (`https://api-docs.quran.foundation/legal/developer-terms/`), served to this
  app's devices from our own host and refreshed at least every 7 days, as those
  terms require for content kept on a device. We hold no separate written
  permission.
- **What this replaces.** The earlier wording here described
  `recognizer_forms.json` as committed data generated by
  `tools/gen_recognizer_forms.py` from `api.quran.com`. Quran Foundation asked
  for that file to be removed from the repository and rebuilt from a Content
  Sync copy, which is what this change does.
