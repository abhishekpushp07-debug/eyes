'use strict';
const fs = require('node:fs');
const sample = require('../templates/receipt.json');
const {chapters} = require('../data/chapters.json');
function checkReceipt(r, sample, chapters) {
  const c = chapters.find(x => x.id === r.chapter);
  if (!c) return ['unknown chapter'];
  const missing = [];
  const filled = v => typeof v === 'string' && v.trim().length > 0;
  if (r.scope !== 'chapter') missing.push('chapter scope');
  if (r.maker !== c.roleIDs[2] || r.qa !== c.roleIDs[3] || r.editor !== 'R01') missing.push('role separation');
  for (const k of ['unit','revision','nextOwner','nextAction']) if (!filled(r[k])) missing.push(k);
  for (const k of Object.keys(sample.proof)) if (!filled(r.proof?.[k])) missing.push('proof.' + k);
  for (const k of Object.keys(sample.checks)) if (r.checks?.[k] !== true) missing.push('checks.' + k);
  if (!Array.isArray(r.openBlockers) || r.openBlockers.length) missing.push('unresolved blockers');
  if (r.decision !== 'ACCEPTED') missing.push('editor acceptance');
  return missing;
}
if (!process.argv[2]) {
  console.error('Pass a private chapter receipt in JSON format');
  process.exit(2);
}
const r = JSON.parse(fs.readFileSync(process.argv[2], 'utf8'));
const errors = checkReceipt(r, sample, chapters);
if (errors.length) {
  console.error('Incomplete', errors.join(', '));
  process.exitCode = 1;
} else {
  console.log('Required fields present. The editor must independently open and verify evidence.');
}
