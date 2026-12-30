'use strict'
// node tools/ctx.cjs [N …]   chapters/cNN/context.txt (plain text, "hi | en") → context.js
const fs = require('fs'), path = require('path'), root = path.resolve(__dirname,'..')
const nums = process.argv.slice(2).map(Number); let bad = 0
const EX = path.join(root,'engine/facts.js'), extra = fs.existsSync(EX) ? JSON.parse(fs.readFileSync(EX,'utf8').split('\n')[1].replace('TAREEKH.extra = ','')) : {}
for (const n of nums.length ? nums : Array.from({length:15},(_,i) => i+1)) {
  const dir = path.join(root,'chapters/c'+String(n).padStart(2,'0')), f = path.join(dir,'context.txt'); if (!fs.existsSync(f)) continue
  const top = {open:{ago:[],today:[],cast:[]},facts:[],moods:{}}, map = {'#':top}; let cur, last
  const pair = (s,ln) => { const p = s.split('|').map(x => x.trim().replace(/'/g,'’')); if (p.length !== 2 || !p[0] || !p[1]) { console.log('c'+n+':'+ln+' needs "hi | en": '+s.slice(0,80)); bad++; return ['',''] } return p }
  fs.readFileSync(f,'utf8').split('\n').forEach((raw,i) => {
    const s = raw.trim(), ln = i+1; if (!s || s[0] === '#') return; let m
    if (m = s.match(/^\[([\w-]+)\]\s*(.*)$/)) { cur = map[m[1]] = ['','',{via:{}}]; last = cur; if (m[2]) cur[2].via = via(m[2]); return }
    if (m = s.match(/^AGO (?:\?(\S+) )?(.*)$/)) return top.open.ago.push([...pair(m[2],ln),...(m[1] ? [cond(m[1])] : [])])
    if (m = s.match(/^TODAY (?:\?(\S+) )?(.*)$/)) return top.open.today.push([...pair(m[2],ln),...(m[1] ? [cond(m[1])] : [])])
    if (m = s.match(/^CAST (.*)$/)) return top.open.cast = m[1].split(',').map(x => x.trim())
    if (m = s.match(/^([TF]) (\w+) (?:\| )?(.*)$/)) return top.facts.push([...pair(m[3],ln),m[1] === 'T',m[2]])
    if (m = s.match(/^MOOD (\w+) ([gac]+)$/)) return top.moods[m[1]] = m[2]
    if (m = s.match(/^MEM (\S+) (.*) :: (.*)$/)) return top.memory = {art:m[1],title:pair(m[2],ln),text:pair(m[3],ln)}
    if (!cur) { console.log('c'+n+':'+ln+' text before a scene'); bad++; return }
    if (m = s.match(/^(src|eyes) (.*)$/)) { const box = last === cur ? cur[2] : (last[3] ??= {}); box[m[1]] = pair(m[2],ln); return }
    if (m = s.match(/^via (.*)$/)) { const box = last === cur ? cur[2] : (last[3] ??= {}); box.via = via(m[1]); return }
    if (m = s.match(/^\?(\S+) (.*)$/)) { last = [cond(m[1]),...pair(m[2],ln)]; (cur[2].alt ??= []).push(last); return }
    ;[cur[0],cur[1]] = pair(s,ln)
  })
  const {facts,memory,...rest} = top; map['#'] = rest; extra[n] = {facts,...(memory ? {memory} : {})}
  fs.writeFileSync(path.join(dir,'context.js'),'// made from context.txt by tools/ctx.cjs\nTAREEKH.context('+n+','+JSON.stringify(map)+')\n')
}
function via(s) { return Object.fromEntries(s.split(',').flatMap(x => { const [ids,v] = x.trim().split('='); return ids.split('+').map(id => [id,v]) })) }
function cond(s) { const p = s.split('&').map(x => x[0] === '!' ? '-'+x.slice(1) : x); return p.length > 1 ? p : p[0] }
fs.writeFileSync(EX,'// true-or-false lines and memories of every chapter, made from context.txt by tools/ctx.cjs\nTAREEKH.extra = '+JSON.stringify(extra)+'\n')
// every scene is covered, every person and scene id exists
if (!bad) for (const n of nums.length ? nums : Array.from({length:15},(_,i) => i+1)) { const T = require('./load.cjs')([n],true), c = T.chapters[n], m = T.contexts[n]; if (!c || !m) continue
  const ids = new Set(c.scenes.map(s => s.id)), miss = c.scenes.filter(s => !m[s.id]).map(s => s.id); if (miss.length) console.log('c'+n+' no context: '+miss.join(' '))
  for (const [id,x] of Object.entries(m)) { if (id === '#') continue; if (!ids.has(id)) { console.log('c'+n+' no such scene '+id); continue }
    const s = c.map.get(id), names = new Set(); for (const v of [s,...s.variants || []]) for (const l of [...v.text || [],...v.play?.lines || []]) for (const q of [].concat(l.t || l)) if (typeof q === 'string') q.split('\n').forEach(q => { if (q.includes('|')) { const w = q.split('|')[0]; names.add(w.toLowerCase()); const p = T.speaker(c,w); if (p) names.add(p.id) } })
    for (const o of [x[2],...(x[2].alt || []).map(a => a[3] || {})]) for (const k of Object.keys(o.via || {})) if (!names.has(k)) console.log('c'+n+' ['+id+'] '+k+' does not speak here. Speakers: '+[...names].join(', '))
    for (const t of [[x[0],x[1]],...(x[2].alt || []).map(a => [a[1],a[2]])]) t.forEach(q => { const w = q.split(/\s+/).length; if (w > 52) console.log('c'+n+' ['+id+'] '+w+' words') }) }
  for (const p of m['#'].open.cast) if (!T.person(c,p)) console.log('c'+n+' cast? '+p)
  for (const f of extra[n].facts) if (!ids.has(f[3])) console.log('c'+n+' fact scene? '+f[3])
  for (const k of Object.keys(m['#'].moods)) { const L = c.map.get(k)?.play?.lines?.length; if (L !== m['#'].moods[k].length) console.log('c'+n+' mood '+k+' needs '+L) } }
process.exit(bad ? 1 : 0)
