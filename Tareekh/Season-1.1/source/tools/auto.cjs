'use strict'
// node tools/auto.cjs   → engine/auto.js: every sealed guess and where it opens, and how long each part takes. Run after a story change.
const fs = require('node:fs'), path = require('node:path'), load = require('./load.cjs'), all = Array.from({length:15},(_,i) => i+1), TK = load(all,true)
const env = []
for (const n of all) for (const s of TK.chapters[n].scenes) { const p = [s,...s.variants || []].find(x => x.play?.type === 'bet')?.play; if (!p) continue
  const opens = []; for (const m of all) for (const z of TK.chapters[m].scenes) if ([z,...z.variants || []].some(v => v.reveal?.key === p.key || v.reveals?.some?.(r => r.key === p.key))) opens.push(m+':'+z.id)
  env.push({key:p.key,n,at:s.id,ask:p.ask,...(p.who ? {who:p.who} : {options:p.options}),opens}) }
let seed = 5; const rnd = () => (seed = (seed*1103515245+12345)%2147483648)/2147483648
const words = x => x == null ? 0 : typeof x === 'string' ? x.split(/\s+/).filter(Boolean).length : Array.isArray(x) ? (x.length === 2 && typeof x[0] === 'string' && typeof x[1] === 'string' ? words(x[1]) : x.reduce((a,y) => a+words(y.t || y),0)) : 0
const minutes = {}, scored = {}
for (const n of all) { const c = TK.chapters[n], sum = {}, pz = {}, runs = 60
  for (let r=0;r<runs;r++) { let st = TK.start(c,{},() => false), part = c.scenes.find(s => s.part).part; for (let k=0;k<300;k++) { const v = TK.view(c,st.id,st.flags); if (v.part) part = v.part
    let sec = words([v.title,v.ctx || '',...(v.text || [])].filter(Boolean))/200*60+(['chat','call'].includes(v.play?.type) ? words(v.play.lines)/200*60 : 0)+4; if (v.play && !['chat','call','bet'].includes(v.play.type)) sec += 35; if (v.win?.learn) sec += words([v.win.learn])/200*60; if (TK.score.scored(n,v)) pz[part] = (pz[part] || 0)+1
    sum[part] = (sum[part] || 0)+sec; if (v.end) break; const m = TK.moves(c,st), ok = m.filter(a => a.goto || !a.once || !st.used.includes(TK.used(st.id,a))); st = TK.step(c,st,ok[Math.floor(rnd()*ok.length)]) } }
  minutes[n] = Object.fromEntries(Object.entries(sum).map(([p,s]) => [p,Math.max(1,Math.round(s/runs/60))])); scored[n] = Object.fromEntries(Object.keys(sum).map(p => [p,Math.round((pz[p] || 0)/runs*10)/10])) }
fs.writeFileSync(path.join(load.root,'engine/auto.js'),'// made by tools/auto.cjs: sealed guesses, minutes in each part, scored puzzles in each part\n;(root => { root.TAREEKH.auto = '+JSON.stringify({envelopes:env,minutes,scored})+' })(typeof window === \'undefined\' ? globalThis : window)\n')
console.log(env.map(e => e.key+' '+e.n+'→'+(e.opens.join(',') || 'NEVER')).join(' | ')); console.log(JSON.stringify(minutes))
