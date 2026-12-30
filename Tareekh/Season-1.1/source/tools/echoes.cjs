'use strict'
// node tools/echoes.cjs   checks engine/echoes.js: every flag is kept, every line lands, no scene grows past the limits
const load = require('./load.cjs'), TK = load(Array.from({length:15},(_,i) => i+1),{plays:false})
const words = t => (t || '').replace(/^[^|\n]{1,40}\|/,'').split(/\s+/).filter(w => /[\p{L}\d]/u.test(w)).length
const flagsIn = c => c == null || c === true || c === false ? [] : typeof c === 'function' ? [...String(c).matchAll(/\.(\w+)/g)].map(m => m[1]) : Array.isArray(c) ? c.flatMap(flagsIn) : c.any ? c.any.flatMap(flagsIn) : c.not != null ? flagsIn(c.not) : [c.replace(/^-/,'')]
const season = new Set(['far','went','awake','KUNAL_WROTE','KUNAL_SAFE','KUNAL_HURT','DOCTOR','WADHWA_DEAD','LEFT12','HUM13','EARLY11'])
let bad = 0, n = 0; const say = m => { bad++; console.log('FIX  '+m) }
for (const [ch,scenes] of Object.entries(TK.echoes)) for (const [id,list] of Object.entries(scenes)) for (const e of list) {
  n++
  const c = TK.chapters[ch], s = c.map.get(id), w = 'Ch '+ch+' '+id+' '+JSON.stringify(e.if); if (!s) { say(w+': no such scene'); continue }
  const need = TK.list(e.if).filter(f => typeof f === 'string'), num = Object.fromEntries(TK.list(e.if).filter(f => f && f.flag).map(f => [f.flag,f.is ?? f.min])), on = need.filter(f => f[0] !== '-'), head = e.line[0].split('{')[0]
  for (const f of on) { const m = /^c(\d+)_/.exec(f); if (m && +m[1] < +ch && !(TK.chapters[m[1]].keep || []).includes(f)) say(w+': '+f+' is not kept by chapter '+m[1]) }
  const other = [...new Set((s.variants || []).flatMap(v => [...flagsIn(v.if),...flagsIn(v.unless)]))].filter(f => !on.includes(f) && !need.includes('-'+f)).slice(0,9)
  let max = [0,0], lines = 0, landed = false
  for (let b = 0; b < 1 << other.length; b++) {
    const flags = Object.fromEntries([...on,...other.filter((_,i) => b >> i & 1)].map(f => [f,true])); Object.assign(flags,num)
    if (['KUNAL_WROTE','KUNAL_SAFE','KUNAL_HURT'].filter(f => flags[f]).length > 1) continue
    const keep = TK.echoes; TK.echoes = {}; const before = TK.view(c,id,flags); TK.echoes = keep; const after = TK.view(c,id,flags)
    const chat = ['chat','call'].includes(after.play?.type), get = v => chat ? v.play.lines : v.text || [], A = get(after), B = get(before)
    if (!A.some(l => typeof l[0] === 'string' && l[0].startsWith(head))) continue; landed = true
    if (e.swap != null) { const old = B[e.swap]; if (!old) { say(w+': nothing to replace'); continue } if (old[0].split('|')[0] !== e.line[0].split('|')[0]) say(w+': replaces another speaker: '+old[1]) }
    if (!chat && !after.part && !after.end) { lines = Math.max(lines,A.length); for (const k of [0,1]) max[k] = Math.max(max[k],A.reduce((x,p) => x+words((p.t || p)[k]),0)) }
  }
  if (!landed) say(w+': never shown'); if (Math.max(...max) > 45) say(w+': '+max.join(' and ')+' words, limit 45'); if (lines > 5) say(w+': '+lines+' lines, limit 5')
}
console.log(n+' echoes'+(bad ? ', '+bad+' things to fix' : ', all fine')); process.exit(bad ? 1 : 0)
