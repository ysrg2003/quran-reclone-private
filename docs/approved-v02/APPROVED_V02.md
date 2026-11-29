# Approved version 02 (النسخة المعتمدة رقم 02)

Approved by the user (Telegram 36406398, relayed by the main agent) after he ran app C v25.41 on his phone and said it is excellent. Approved version 01 is unchanged (tag `approved-v01`).

## What it is
- Source: this tag, `approved-v02`, commit `df15b4684a2a502f5fcdec323ac8c9573da70919` (tag `apk-v25.41-C`) plus this docs folder.
- APK (release asset): `quran-reclone-C-v25.41-private.apk`, package `com.example.quranoffline.apiaudioreclone.c`, label "Quran Memorization Online C".
- APK SHA-256: 185f4d513971517135535032e2447ee2834bee7e31c7814eb8ca7dad7669a2f6
- Signing cert SHA-256: D3:40:25:B8:CF:2A:58:CC:5E:7C:AE:47:01:16:2C:98:6F:7E:50:9F:7C:FF:12:95:0D:AC:BC:7F:FC:AD:C9:42
- Not in the repo or the release: the signing keystore and its password (kept only in the owner's Drive backup folder). To build with your own key, see BUILD_WITH_NEW_KEY.md.

## Settings and properties of this version
- Text scale: one saved setting (`mushafTextScale`), default 1.0, range 0.8 to 1.5, A-/A+ in steps of 0.1. The saved value was reset once in v25.36 (flag `textScaleResetV36`).
- Enlarged text (above 1.02): the page width is fixed up front (no IntrinsicSize.Max), lines are fitted before their first frame, and no whole-Quran pass runs at a non-default scale.
- Page frame: double thin border (gold 1.5dp outside, green 1dp inside) around pages 3 and up, inside the page padding; lines are measured inside it. Pages 1 and 2 keep their own border.
- Fit: each line gets its final fit before its first frame (table value, else a synchronous measure with the v25.15 formula `fitFor`). A one-time silent background pass pre-fills the table (cfg `fit6`, key prefix `v6`). No visible adjustment after a line is drawn.
- Containment (v25.40): each line is measured again at its final font size and, if it would exceed the inner width of the frame minus 2 px, only its horizontal stretch is reduced.
- Justified lines: right-aligned, stretched and spaced to the frame (stretch clamp 0.92 to 1.12, extra word spacing up to a 1.8 ratio).
- Centered lines, natural size and spacing, no stretch (explicit list, `LineFitCache.CENTERED_LINE_AYAHS`): Quraysh 106:4 (page 602 line 5), Al-Kawthar 108:3 (602:15), An-Nasr 110:3 (603:10), Al-Falaq 113:5 (604:9), An-Nas 114:5 (604:14) and 114:6 (604:15). Pages 1 and 2 are centered as before.
- Earlier user decisions still hold (see CHANGELOG_V25.md): bars toggle, selection and tasmee rules, copy format, basmala rules, muqattaat tip.
- Phone locale note: use Locale.ROOT in String.format for URLs and file names. Never use BoxWithConstraints inside an IntrinsicSize.Max column.

## Events since approved version 01 (see EVENTS.md and CHANGELOG_V25.md)
