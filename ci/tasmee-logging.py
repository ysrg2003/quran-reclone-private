#!/usr/bin/env python3
"""Adds the two verification log lines to a checkout of any 1.0.x tag.

No behaviour change: one line records what reaches RecitationProgressTracker.update(), the other records
the correction the app starts. Idempotent, so it can be applied to a tree that already has them.
"""
import sys, pathlib

root = pathlib.Path(sys.argv[1] if len(sys.argv) > 1 else '.')
tracker = root / 'app/src/main/java/com/example/quranoffline/data/RecitationProgressTracker.kt'
viewmodel = root / 'app/src/main/java/com/example/quranoffline/data/QuranViewModel.kt'

INPUT_MARK = 'TasmeeInput'
CORRECTION_MARK = 'TasmeeCorrection'

s = tracker.read_text(encoding='utf-8')
if INPUT_MARK not in s:
    anchor = '        val tokens = tokenize(input.transcript)\n'
    if anchor not in s:
        sys.exit('tracker anchor not found')
    s = s.replace(anchor, anchor +
                  '        android.util.Log.i("TasmeeInput", "final=${input.isFinal} segmentCompleted=${input.segmentCompleted} ayah=$currentAyahIndex tokens=${tokens.joinToString(\' \')}")\n', 1)
    tracker.write_text(s, encoding='utf-8')
    print('tracker logging added')
else:
    print('tracker logging already present')

s = viewmodel.read_text(encoding='utf-8')
if CORRECTION_MARK not in s:
    anchor = '    private fun playCorrection(request: CorrectionRequest) {\n'
    if anchor not in s:
        sys.exit('viewmodel anchor not found')
    s = s.replace(anchor, anchor +
                  '        android.util.Log.i("TasmeeCorrection", "kind=${request.kind} ayah=${request.ayahIndex} word=${request.localWordIndex} rangeEnd=${request.rangeEndLocalWordIndex} readWholeAyah=${request.readWholeAyah}")\n', 1)
    viewmodel.write_text(s, encoding='utf-8')
    print('correction logging added')
else:
    print('correction logging already present')
