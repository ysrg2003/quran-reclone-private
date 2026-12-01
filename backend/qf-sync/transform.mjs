// Pure transforms from Quran Foundation Content Sync snapshots to the small JSON files the app reads.
// Output files are NEVER committed to git. They are built at run time and published to the developer's own host.

const parseKey = (k) => { const [s, a] = String(k).split(':').map(Number); return { s, a }; };

/** tafsir snapshot -> { [surah]: { rows: [{from, to, text}] } }. Rows with empty text are dropped (the text-holding row carries the range). */
export function tafsirBySurah(snapshot) {
  const out = {};
  for (const r of snapshot.records || []) {
    if (!r.text || !String(r.text).trim()) continue;
    const from = r.group_verse_key_from || r.verse_key;
    const to = r.group_verse_key_to || r.verse_key;
    const f = parseKey(from), t = parseKey(to);
    if (!f.s || !f.a || !t.a) continue;
    // A range stays inside one surah in QF data. If it ever crosses, clip to the first surah is wrong, so skip it loudly.
    if (f.s !== t.s) { console.error(`range crosses surah, skipped: ${from}-${to}`); continue; }
    (out[f.s] ||= { rows: [] }).rows.push({ from, to, text: r.text });
  }
  for (const s of Object.keys(out)) out[s].rows.sort((x, y) => parseKey(x.from).a - parseKey(y.from).a);
  return out;
}

/** quran_core snapshot -> Map verse_id -> verse_key */
export function verseKeyById(coreSnapshot) {
  const m = new Map();
  for (const r of coreSnapshot.records || []) if (r.record_type === 'verse') m.set(r.id, r.verse_key || `${r.chapter_id}:${r.verse_number}`);
  return m;
}

/** mushaf snapshot -> { [page]: { page, verses: [{key, words: [[line, isEnd]]}] } }, words in reading order. */
export function mushafPages(snapshot, keyById) {
  const byPage = new Map();
  for (const r of snapshot.records || []) {
    if (r.record_type !== 'mushaf_word') continue;
    const key = keyById.get(r.verse_id);
    if (!key) throw new Error(`unknown verse_id ${r.verse_id}`);
    if (!byPage.has(r.page_number)) byPage.set(r.page_number, []);
    byPage.get(r.page_number).push({ key, line: r.line_number, pos: r.position_in_page ?? r.position_in_line, vpos: r.position_in_verse, end: r.char_type_name === 'end' });
  }
  const out = {};
  for (const [page, words] of byPage) {
    words.sort((a, b) => a.line - b.line || a.pos - b.pos);
    const verses = [];
    for (const w of words) {
      const last = verses[verses.length - 1];
      if (last && last.key === w.key) last.words.push([w.line, w.end ? 1 : 0]);
      else verses.push({ key: w.key, words: [[w.line, w.end ? 1 : 0]] });
    }
    out[page] = { page, verses };
  }
  return out;
}
