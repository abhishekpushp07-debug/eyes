'use strict';
const fs = require('node:fs');
const path = require('node:path');
const manifest = require('../data/chapters.json');
function verifySource(c, raw) {
  const events = raw.ev;
  const questions = events.filter(e => e.k === 'q');
  const observed = {
    events: events.length,
    questions: questions.length,
    questionsById: questions.map(e => String(e.i)),
    retries: questions.filter(e => e.retry).length,
    retryIds: questions.filter(e => e.retry).map(e => String(e.i)),
    options: questions.reduce((n,e) => n + e.o.length, 0),
    mediaKeys: Object.keys(raw.media).sort(),
    endingEvents: events.filter(e => e.k === 'ending').length,
    endingLabels: raw.shelf?.items?.length || 0
  };
  const errors = Object.keys(observed).filter(k => JSON.stringify(observed[k]) !== JSON.stringify(c[k]));
  if (new Set(events.map(e => String(e.i))).size !== events.length) errors.push('duplicate event IDs');
  if (events.some(e => e.i === undefined || e.i === null)) errors.push('missing event IDs');
  return errors;
}
if (!process.argv[2]) {
  console.error('Pass the local path of Tareekh/Complete-Edition');
  process.exit(2);
}
let failed = 0;
for (const c of manifest.chapters) {
  try {
    const file = path.join(process.argv[2], c.source);
    const raw = JSON.parse(fs.readFileSync(file, 'utf8').replace(/^\uFEFF/, ''));
    const errors = verifySource(c, raw);
    if (errors.length) throw new Error(errors.join(', '));
    console.log(c.id, 'structure matches');
  } catch (error) {
    console.error(c.id, error.message);
    failed++;
  }
}
console.log(manifest.chapters.length - failed, 'of', manifest.chapters.length, 'structures matched. Verify content, revision and play separately.');
if (failed) process.exitCode = 1;
