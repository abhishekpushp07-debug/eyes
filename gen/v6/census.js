// Counts every route of the last hour with the Route Lab's own model. Usage: node census.js lab.html
const fs = require('fs');
const html = fs.readFileSync(process.argv[2], 'utf8');
const src = html.slice(html.indexOf('const Tareekh = (() => {'), html.indexOf('window.Tareekh = Tareekh;'));
const Tareekh = new Function(src + '; return Tareekh;')();
const D = {plea:['honest','clever','burn'], consent:[true,false], widow:[true,false], pocket:['empty','own','chairs'],
  lampDay:[true,false], stripDay:[true,false], escort:[true,false], take:[true,false], screw:[true,false], warn:[true,false],
  move:[true,false], fourth:['Sai','Mysa','Abhishek'], draft:[true,false], bond:['forgiven','open','closed'],
  hand:['phone','up','pocket'], act:['haazir','script','ask','confess'], question:['ashok','why']};
const keys = Object.keys(D), seen = new Map(), story = new Map();
(function walk(i, s) {
  if (i === keys.length) {
    const r = Tareekh.resolve(s), k = JSON.stringify(r.state);
    if (!seen.has(k)) seen.set(k, r);
    const {fourth, draft, ...rest} = r.state;           // the two that never change the case
    const k2 = JSON.stringify(rest);
    if (!story.has(k2)) story.set(k2, r);
    return;
  }
  for (const v of D[keys[i]]) walk(i + 1, {...s, [keys[i]]: v});
})(0, {});
const count = (m, f) => { const c = {}; for (const r of m.values()) { const k = f(r); c[k] = (c[k] || 0) + 1; } return c; };
const out = {states: seen.size, routes: story.size, byEnding: count(story, r => r.caseId + ' ' + r.ending), byHeart: count(story, r => String(r.heart)),
  byQuestion: count(story, r => String(r.question))};
// rules the book states
const bad = [];
for (const r of story.values()) {
  const s = r.state, safe = r.lampSafe && r.stripSafe;
  if (r.caseId === 5 && (s.act !== 'script' || safe)) bad.push(['5 without script+exposure', s]);
  if (s.act === 'script' && !safe && r.caseId !== 5) bad.push(['script with exposure not 5', s]);
  if (r.question === 'ashok' && !(s.lampDay && s.stripDay)) bad.push(['ashok without both by day', s]);
  if (['Saath', 'Udhaar'].includes(r.heart) && ![1, 2, 6, 7].includes(r.caseId)) bad.push(['heart on wrong case', s]);
  if (r.caseId === 2 && !(s.plea === 'honest' && s.consent)) bad.push(['name without consent', s]);
  if ([6, 7].includes(r.caseId) && !s.widow) bad.push(['keeper without her name', s]);
  if (r.caseId === 8 && s.plea !== 'burn') bad.push(['8 without burnt pages', s]);
  if (r.caseId === 3 && s.plea === 'burn') bad.push(['3 with burnt pages', s]);
  if (s.take && (s.stripDay || s.escort)) bad.push(['strip taken twice', s]);
}
// how she can die, and what one change saves her
const dead = [...story.values()].filter(r => r.caseId === 5);
const day = dead.filter(r => r.state.lampDay && r.state.stripDay).length;
out.rulesBroken = bad.length; out.taameelWithBothSecuredByDay = day;
out.taameelFromOpening = count(new Map(dead.map((r, i) => [i, r])), r => r.state.hand);
out.presets = Tareekh.presets.slice(1).map((p, i) => (i + 1) + ':' + Tareekh.resolve(p).caseId).join(' ');
console.log(JSON.stringify(out, null, 1));
if (bad.length) console.log(JSON.stringify(bad.slice(0, 5)));
