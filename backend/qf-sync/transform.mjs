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

// ---- Speech-comparison words (app 1.0.12+). The plain (imlaei) spelling of every ayah, exactly as the snapshot carries it,
// split into words and nothing else. The app builds its own comparison forms from these on the device, so nothing derived
// from this text is published here and no table ships in the APK.
// Only a field whose name says imlaei is accepted. A different text (uthmani, indopak) is NOT a substitute.
/** quran_core snapshot -> { [surah]: { verses: { "1:1": ["word", ...] } } } */
export function imlaeiWordsBySurah(coreSnapshot) {
  const out = {};
  for (const r of coreSnapshot.records || []) {
    if (r.record_type !== 'verse') continue;
    const field = Object.keys(r).find((k) => /imlaei/i.test(k) && typeof r[k] === 'string' && r[k].trim());
    if (!field) continue;
    const key = r.verse_key || (r.chapter_id && r.verse_number ? `${r.chapter_id}:${r.verse_number}` : '');
    const s = Number(String(key).split(':')[0]);
    if (!s || !String(key).includes(':')) continue;
    (out[s] ||= { verses: {} }).verses[key] = r[field].trim().split(/\s+/);
  }
  return out;
}

/** Field names of one verse record, so a sync can say what the snapshot actually carries. Names only, no content. */
export function verseRecordFields(coreSnapshot) {
  const r = (coreSnapshot.records || []).find((x) => x.record_type === 'verse');
  return r ? Object.keys(r).sort() : [];
}
