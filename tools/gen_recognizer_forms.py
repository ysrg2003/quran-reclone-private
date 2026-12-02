#!/usr/bin/env python3
"""Regenerate app/src/main/assets/quran/recognizer_forms.json.

What the file is
----------------
For every ayah, the list of words a speech-to-text service writes when a
reciter says that ayah in standard spelling. The app compares what the
recognizer heard against these forms. The Quran text shown on screen is never
changed by this file, and the forms are never displayed.

Where the data comes from
-------------------------
Quran.com API v4, endpoint /api/v4/quran/verses/imlaei (Quran Foundation,
https://api-docs.quran.foundation). The fetch that produced the committed file
was made on 2026-12-02. Text is used under the Quran Foundation Developer
Terms; this is comparison data inside the app, not displayed content.

How the words are made
----------------------
1. Take text_imlaei for the ayah.
2. Strip diacritics, tatweel and waqf marks, and drop tokens that become empty.
3. The imlaei text sometimes splits a word the mushaf keeps as one word. The
   project's own rule joins a standalone vocative or attention particle
   (يا، ويا، فيا، ها، وها، فها، أيا، أيها) to the token after it, and repeats
   at the same place only when there is no other such place, until the token
   count equals the word count of the app's own text
   (assets/quran/word_reference_ayahs.json).
4. An ayah whose token count cannot be brought to the app's word count is left
   out; the app then keeps its previous behaviour for that ayah.

Checked on 2026-12-02: this script reproduces all 6,226 entries of the
committed file exactly, and would add three ayahs the committed file does not
have (37:130, 60:1, 71:2). Seven ayahs cannot be aligned and stay out
(2:181, 8:6, 13:37, 15:7, 27:20, 36:22, 72:16). Because the committed file is
what the app has shipped and tested with, --write is only used on purpose.

Usage
-----
  python3 tools/gen_recognizer_forms.py --check   # compare, do not touch files
  python3 tools/gen_recognizer_forms.py --write   # rewrite the asset
"""

import argparse
import json
import os
import re
import sys
import unicodedata
import urllib.request

FETCH_DATE = '2026-12-02'
API = 'https://api.quran.com/api/v4/quran/verses/imlaei'
SOURCE = ('Quran.com API v4, text_imlaei, diacritics stripped, plus this '
          'app\'s own recognizer rules; comparison only, never displayed')
JOINERS = {'يا', 'ويا', 'فيا', 'ها', 'وها', 'فها', 'أيا', 'أيها'}

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
ASSET = os.path.join(ROOT, 'app/src/main/assets/quran/recognizer_forms.json')
WORDS = os.path.join(ROOT, 'app/src/main/assets/quran/word_reference_ayahs.json')


def strip_marks(text):
    text = ''.join(c for c in text if not unicodedata.combining(c))
    return re.sub('[\u0670\u06D6-\u06ED\u0640]', '', text)


def build_forms(text, word_count):
    """Return the forms for one ayah, or None if it cannot be aligned."""
    tokens = [t for t in (strip_marks(x) for x in text.split()) if t]
    joined = set()
    guard = 0
    while len(tokens) > word_count and guard < 60:
        guard += 1
        spots = [i for i in range(len(tokens) - 1)
                 if tokens[i].split(' ')[0] in JOINERS and i not in joined]
        if not spots:
            spots = [i for i in range(len(tokens) - 1)
                     if tokens[i].split(' ')[0] in JOINERS]
        if not spots:
            return None
        i = spots[0]
        tokens[i] = tokens[i] + ' ' + tokens[i + 1]
        del tokens[i + 1]
        joined = {j if j < i else j - 1 for j in joined if j != i + 1}
        joined.add(i)
    if len(tokens) != word_count:
        return None
    return tokens


def fetch():
    req = urllib.request.Request(API, headers={'User-Agent': 'tarteelak-generator'})
    with urllib.request.urlopen(req, timeout=120) as r:
        data = json.load(r)
    return {v['verse_key']: v['text_imlaei'] for v in data['verses']}


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument('--check', action='store_true', help='compare only')
    ap.add_argument('--write', action='store_true', help='rewrite the asset')
    args = ap.parse_args()
    if not (args.check or args.write):
        ap.error('choose --check or --write')

    counts = {f"{a['surah']}:{a['ayah']}": len(a['words'])
              for a in json.load(open(WORDS, encoding='utf-8'))['ayahs']}
    verses = fetch()
    built, skipped = {}, []
    for key, text in verses.items():
        n = counts.get(key)
        if n is None:
            continue
        forms = build_forms(text, n)
        if forms is None:
            skipped.append(key)
        else:
            built[key] = forms
    out = {'source': SOURCE, 'ayahs': built}

    committed = json.load(open(ASSET, encoding='utf-8'))
    same = sum(1 for k, v in committed['ayahs'].items() if built.get(k) == v)
    extra = sorted(set(built) - set(committed['ayahs']))
    missing = sorted(set(committed['ayahs']) - set(built))
    print(f'fetch date {FETCH_DATE}: {len(verses)} ayahs from the API')
    print(f'built {len(built)} entries, skipped {len(skipped)}: {" ".join(skipped)}')
    print(f'identical to the committed file: {same} of {len(committed["ayahs"])}')
    print(f'in the new build but not committed: {" ".join(extra) or "none"}')
    print(f'committed but not reproduced: {" ".join(missing) or "none"}')

    if args.write:
        with open(ASSET, 'w', encoding='utf-8') as f:
            json.dump(out, f, ensure_ascii=False, separators=(',', ':'))
        print('wrote', ASSET)
    else:
        print('no file changed (use --write)')
    return 0 if not missing else 1


if __name__ == '__main__':
    sys.exit(main())
