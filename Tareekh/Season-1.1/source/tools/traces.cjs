'use strict'
// node tools/traces.cjs [seasons] [seed] > traces.json     whole seasons, played by the web rules. Any other player (Kotlin) must reach the same pages.
// One season = 15 chapters with choices carried on. A step is [move number, extra flags or 0, FNV-1a hash of the page that was shown and of every flag that is set].
const load = require('./load.cjs'), all = Array.from({length:15},(_,i) => i+1), TK = load(all,true), N = +process.argv[2] || 40; let seed = +process.argv[3] || 11
const rnd = () => (seed = (seed*1103515245+12345)%2147483648)/2147483648
const fnv = s => { let h = 0x811c9dc5; for (const b of Buffer.from(s,'utf8')) { h ^= b; h = Math.imul(h,0x01000193) >>> 0 } return h }
const pair = x => Array.isArray(x) ? x.map(y => typeof y === 'string' ? y : pair(y)).join('\u0002') : typeof x === 'string' ? x : ''
const mind = f => Object.keys(f).filter(k => f[k]).sort().map(k => k+'='+f[k]).join(',') // everything the story remembers
// What a player would read: title, context, tags, story lines, spoken lines, goal, every move that is open
const page = exports.page = (c,st) => { const v = TK.view(c,st.id,st.flags)
  return [c.n,st.id,pair(v.title),pair(v.ctx),Object.entries(v.via || {}).sort().join(','),pair(v.src),pair(v.eyes),(v.text || []).map(pair).join('\u0003'),['chat','call'].includes(v.play?.type) ? v.play.lines.map(l => pair(l.t || l)).join('\u0003') : '',v.play?.type || '',pair(v.goal),TK.moves(c,st).map(a => TK.key(a)).join('\u0003')].join('\u0001') }
const start = exports.start = (c,kept,done) => TK.start(c,kept,n => done.has(n))
const carry = exports.carry = (c,flags,kept) => { const out = {...kept}; for (const k of c.sets || []) delete out[k]; return Object.assign(out,TK.carry(c,flags)) }
if (require.main === module) {
  const seasons = [], seen = new Set(); let steps = 0
  for (let i=0;i<N;i++) { let kept = {}; const done = new Set(), chapters = []
    for (const n of all) { const c = TK.chapters[n]; let st = start(c,kept,done); const road = [], first = {...st.flags}
      for (let k=0;k<400;k++) { const h = fnv(page(c,st)+'\u0004'+mind(st.flags)); seen.add(n+':'+st.id); steps++; if (TK.view(c,st.id,st.flags).end) { road.push([-1,0,h]); break }
        const m = TK.moves(c,st), ok = m.map((a,j) => j).filter(j => m[j].goto || !m[j].once || !st.used.includes(TK.used(st.id,m[j]))), j = ok[Math.floor(rnd()*ok.length)], v = TK.view(c,st.id,st.flags)
        const P = v.play || {}, one = v.win && m[j] === v.win, made = !one ? null : P.count ? {[P.count.key]:(P.count.min || 0)+Math.floor(rnd()*(P.count.max-(P.count.min || 0)+1))} : P.gives ? (g => g ? {[g]:true} : null)(P.gives[Math.floor(rnd()*P.chips.length)]) : P.type === 'glimpse' && rnd() < .5 ? {[P.set]:true} : null
        const extra = made || (P.type === 'bet' && one) ? made || {['bet_'+v.play.key]:v.play.who ? v.play.who[Math.floor(rnd()*v.play.who.length)] : String(Math.floor(rnd()*(v.play.options || [0,0]).length))} : 0
        road.push([j,extra,h]); st = TK.step(c,st,m[j],extra ? {set:extra} : null) }
      kept = carry(c,st.flags,kept); const marks = {}; if (n > 3 && rnd() < .3) marks['pin_'+['letter','132','1739'][Math.floor(rnd()*3)]] = ['philo','ira','hira'][Math.floor(rnd()*3)]; if (rnd() < .5) marks['n_cup_'+(rnd() < .5 ? 'philo' : 'ira')] = 1+Math.floor(rnd()*7); if (rnd() < .1 && kept.bet_c1_who) marks.bet_c1_who = 'ira'
      kept = {...kept,...marks}; done.add(n); chapters.push({n,start:first,road,marks,kept}) }
    seasons.push(chapters) }
  const total = all.reduce((a,n) => a+TK.chapters[n].scenes.length,0); process.stderr.write(seasons.length+' seasons, '+steps+' pages, '+seen.size+' of '+total+' scenes reached\n'); process.stdout.write(JSON.stringify({made:'web rules',hash:'fnv1a32 of the page text',seasons}))
}
