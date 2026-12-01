import test from 'node:test';
import assert from 'node:assert/strict';
import { tafsirBySurah, verseKeyById, mushafPages } from '../transform.mjs';

test('tafsir: range row, empty rows dropped, sorted', () => {
  const snap = { records: [
    { verse_key: '108:1', group_verse_key_from: '108:1', group_verse_key_to: '108:3', text: 'T123' },
    { verse_key: '1:1', text: 'A' },
    { verse_key: '1:2', text: '' },
    { verse_key: '1:7', group_verse_key_from: '1:3', group_verse_key_to: '1:7', text: 'B' },
  ] };
  const o = tafsirBySurah(snap);
  assert.deepEqual(o[108].rows, [{ from: '108:1', to: '108:3', text: 'T123' }]);
  assert.deepEqual(o[1].rows.map((r) => [r.from, r.to]), [['1:1', '1:1'], ['1:3', '1:7']]);
});

test('mushaf: words grouped by verse in reading order, end marker flagged', () => {
  const keys = verseKeyById({ records: [{ record_type: 'verse', id: 1, verse_key: '1:1' }, { record_type: 'verse', id: 2, verse_key: '1:2' }] });
  const w = (verse_id, line, pos, end) => ({ record_type: 'mushaf_word', verse_id, page_number: 1, line_number: line, position_in_line: pos, position_in_page: pos, position_in_verse: pos, char_type_name: end ? 'end' : 'word' });
  const pages = mushafPages({ records: [w(2, 2, 1), w(1, 1, 2), w(1, 1, 1), w(1, 1, 3, true), w(2, 2, 2, true)] }, keys);
  assert.deepEqual(pages[1].verses, [
    { key: '1:1', words: [[1, 0], [1, 0], [1, 1]] },
    { key: '1:2', words: [[2, 0], [2, 1]] },
  ]);
});

test('mushaf: unknown verse id fails loudly', () => {
  assert.throws(() => mushafPages({ records: [{ record_type: 'mushaf_word', verse_id: 9, page_number: 1, line_number: 1, position_in_line: 1 }] }, new Map()), /unknown verse_id/);
});
