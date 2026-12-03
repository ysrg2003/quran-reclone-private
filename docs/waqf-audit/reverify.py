#!/usr/bin/env python3
"""Re-derive the numbers in docs/WAQF-WORD-AUDIO.md against the live API.

Reads the app's bundled word data, fetches every chapter from api.quran.com, and reports:
  1. how many word rows the API returns, and where its word count differs from the bundled data;
  2. how many words fail the word-identity comparison, using the two normalisers the app uses
     (normalized() before v24.6, normalizedWord() after it), accepting either text_uthmani or text_imlaei;
  3. how many word rows carry an audio_url whose file number differs from the word's position,
     and how many of those point past the last word of the ayah.

Standard library only. No writes outside stdout. Results are cached in .cache/ so re-runs are cheap.

    python3 docs/waqf-audit/reverify.py [--no-cache]

Measured 2026-12-03: api_words 77429, local_words 77430, count_mismatch 7 ayahs,
old_normalized_failures 4753, normalized_word_failures 3, shifted_words 27962,
words_numbered_past_end 4455, words_without_audio 1.
"""
import json, os, re, sys, time, unicodedata, urllib.request

CACHE = os.path.join(os.path.dirname(os.path.abspath(__file__)), '.cache')
ASSET = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', '..',
                     'app', 'src', 'main', 'assets', 'quran', 'word_reference_ayahs.json')
WAQF_MARKS = re.compile('[\u0615\u06D6-\u06ED]')
USE_CACHE = '--no-cache' not in sys.argv


def get(url):
    name = re.sub(r'[^A-Za-z0-9]+', '_', url.split('/api/v4/')[-1]) + '.json'
    path = os.path.join(CACHE, name)
    if USE_CACHE and os.path.exists(path):
        return json.load(open(path))
    req = urllib.request.Request(url, headers={'User-Agent': 'tarteelak-waqf-audit/1.0'})
    for attempt in range(4):
        try:
            with urllib.request.urlopen(req, timeout=30) as r:
                data = json.load(r)
            os.makedirs(CACHE, exist_ok=True)
            json.dump(data, open(path, 'w'))
            time.sleep(0.05)
            return data
        except Exception:
            if attempt == 3:
                raise
            time.sleep(1.5 * (attempt + 1))


def normalized(text):
    """Mirror of QuranComAudio.normalized(): NFKD, drop every combining mark and tatweel, unify alef forms."""
    text = unicodedata.normalize('NFKD', text)
    text = ''.join(c for c in text
                   if unicodedata.category(c) not in ('Mn', 'Me', 'Mc') and c != '\u0640')
    for a, b in (('\u0671', '\u0627'), ('\u0623', '\u0627'), ('\u0625', '\u0627'), ('\u0622', '\u0627')):
        text = text.replace(a, b)
    return text


def normalized_word(text):
    """Mirror of QuranComAudio.normalizedWord(): normalized() plus waqf marks and whitespace, with two folds."""
    text = WAQF_MARKS.sub('', text)
    text = normalized(text)
    text = re.sub(r'\s', '', text)
    return text.replace('\u0649', '\u064A').replace('\u0629', '\u0647')


def main():
    asset = json.load(open(ASSET))
    local = {(a['surah'], a['ayah']): [w['text'] for w in a['words']] for a in asset['ayahs']}

    api = {}
    for chapter in range(1, 115):
        page = 1
        while True:
            url = ('https://api.quran.com/api/v4/verses/by_chapter/%d?words=true'
                   '&word_fields=text_uthmani,text_imlaei,audio_url&per_page=50&page=%d' % (chapter, page))
            data = get(url)
            for verse in data['verses']:
                c, a = verse['verse_key'].split(':')
                api[(int(c), int(a))] = [w for w in verse['words'] if w.get('char_type_name') == 'word']
            nxt = (data.get('pagination') or {}).get('next_page')
            if not nxt:
                break
            page = nxt

    count_mismatch, old_fail, new_fail, new_fail_words = [], 0, 0, []
    for key, words in sorted(local.items()):
        theirs = api.get(key)
        if theirs is None or len(theirs) != len(words):
            count_mismatch.append(('%d:%d' % key, len(words), 0 if theirs is None else len(theirs)))
            continue
        for i, text in enumerate(words):
            row = theirs[i]
            if normalized(text) not in (normalized(row['text_uthmani']), normalized(row['text_imlaei'])):
                old_fail += 1
            if normalized_word(text) not in (normalized_word(row['text_uthmani']), normalized_word(row['text_imlaei'])):
                new_fail += 1
                new_fail_words.append(('%d:%d' % key, i + 1, text, row['text_uthmani']))

    shifted = past_end = without_audio = 0
    for key, words in api.items():
        n = len(words)
        for row in words:
            m = re.search(r'_(\d+)\.mp3$', row.get('audio_url') or '')
            if not m:
                without_audio += 1
                continue
            number = int(m.group(1))
            if number != row['position']:
                shifted += 1
            if number > n:
                past_end += 1

    print(json.dumps({
        'local_words': sum(len(v) for v in local.values()),
        'api_words': sum(len(v) for v in api.values()),
        'api_ayahs': len(api),
        'count_mismatch': count_mismatch,
        'old_normalized_failures': old_fail,
        'normalized_word_failures': new_fail,
        'normalized_word_fail_samples': new_fail_words[:10],
        'shifted_words': shifted,
        'words_numbered_past_end': past_end,
        'words_without_audio': without_audio,
    }, ensure_ascii=False, indent=1))


if __name__ == '__main__':
    main()
