# Approved version 03 (النسخة المعتمدة رقم 03)

Approved by the user (Telegram 38472665, relayed by the main agent) after he ran app C v25.53 on his phone and said "ممتاز". Approved versions 01 and 02 are unchanged (tags `approved-v01`, `approved-v02`). Everything beyond what he saw on his phone is untested on a phone.

## What it is
- Source: this tag, `approved-v03`, commit of tag `apk-v25.53-C` (a15bd4f468e1ab06b1ed5de2a7bb6ac3e5005768) plus this docs folder.
- APK (release asset): `quran-reclone-C-v25.53-private.apk`, package `com.example.quranoffline.apiaudioreclone.c`, label "Quran Memorization Online C", versionName 0.1.0-v25.53.
- APK SHA-256: ce1471e96c4eefdc09b598f8fee6d44bb60b0c7b14757c8718403065e33637ff
- Signing cert SHA-256: D3:40:25:B8:CF:2A:58:CC:5E:7C:AE:47:01:16:2C:98:6F:7E:50:9F:7C:FF:12:95:0D:AC:BC:7F:FC:AD:C9:42
- Not in the repo or the release: the signing keystore and its password (owner's Drive backup only). To build with your own key see BUILD_WITH_NEW_KEY.md.

## Properties of this version (spec)
- Centered lines (natural size and spacing, `LineFitCache.CENTERED_LINE_AYAHS`, matched by the ayah that ENDS the line): 106:4, 108:3, 110:3, 113:5, 114:5, 114:6, 1:1 (Fatiha first line), 1:7 (Fatiha last line). Every other line is justified, on all pages including 1 and 2.
- Pages 1 and 2 line breaks follow the user's printed mushaf (bundled word_reference_layout.json and the preview json); tests in Page2PrintLinesTest.
- Frame: double thin border (gold 1.5dp outside, green 1dp inside) on all pages.
- Landscape: full screen width, justified lines, no sideways scroll; row target 97.5% of the width so signs stay inside the frame. Fit cache cfg `fit8`, key prefix `v8`.
- Very short justified lines (for example Baqarah page 1 line 3) are stretched by word spacing (no 1.8 cap).
- Tasmee: range sheet hides only the chosen range; stop square stops and clears the selection; at the end of a range the selection, marks and hiding are cleared.
- Earlier decisions still hold (CHANGELOG_V25.md): bars toggle during an action, no new selection during an action, copy format, basmala rules, muqattaat tip, Reading screen unchanged beyond explicit asks.
- Phone locale note: use Locale.ROOT in String.format for URLs and file names. Never use BoxWithConstraints inside an IntrinsicSize.Max column.
