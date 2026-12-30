'use strict'
// node tools/check.cjs 04     rules, language, fairness of the format and every road
const fs = require('node:fs'), path = require('node:path')
const load = require('./load.cjs'), root = load.root
const n = +process.argv[2], NN = String(n).padStart(2,'0'), dir = path.join(root,'chapters/c'+NN)
const quiet = process.argv.includes('--quiet')
let TK, c
const errors = [], notes = []
const bad = m => { if (!errors.includes(m)) errors.push(m) }
const note = m => { if (!notes.includes(m)) notes.push(m) }
try { TK = load([n]); c = TK.chapters[n] } catch (e) { console.log('CHAPTER '+NN+' does not load: '+(e.stack || e).split('\n').slice(0,6).join('\n')); process.exit(1) }
const list = TK.list, scenes = c.scenes
const files = (d,ext) => fs.existsSync(d) ? fs.readdirSync(d).filter(f => f.endsWith(ext)).map(f => f.slice(0,-ext.length)) : []
const arts = new Set([...files(path.join(root,'art'),'.webp'),...files(path.join(dir,'art'),'.webp')])
const films = new Set([...files(path.join(root,'movies'),'.mp4')])
const playSource = fs.existsSync(path.join(dir,'play.js')) ? fs.readFileSync(path.join(dir,'play.js'),'utf8') : ''
const words = t => (t || '').replace(/^[^|\n]{1,40}\|/,'').split(/\s+/).filter(w => /[\p{L}\d]/u.test(w)).length
const hinglish = /(^|[^\p{L}])(hai|hain|nahi|nahin|kya|kyun|mein|tum|tumne|tumhe|aap|karo|karke|raha|rahi|gaya|gayi|toh|aur|bhi|woh|yeh|kaun|kahaan|kahan|dekho|waqt|abhi|phir|sirf|kuch|mera|meri|uska|uski)(?!\p{L})/iu
const heavy = /(^|[^\p{L}])(mulzim|muwakkil|mukadma|mukadme|taameel|adalat|gawah|gawaah|bari hue|dastavez|vyakti|kripya|atah|evam|sandesa|sandesh|roznama|soochi|jirah|peshi|farz kijiye)(?!\p{L})/iu
function pair(p,where,{max,same} = {}) {
  if (!Array.isArray(p) || p.length !== 2 || p.some(x => typeof x !== 'string')) return bad(where+': needs a pair [hinglish, english], got '+JSON.stringify(p)?.slice(0,60))
  const [hi,en] = p
  if (!hi.trim() !== !en.trim()) bad(where+': one language is empty')
  if (max) for (const [i,x] of p.entries()) if (x.length > max) bad(where+' ('+(i ? 'en' : 'hi')+') is '+x.length+' characters, limit '+max)
  if (hinglish.test(en)) bad(where+': Hinglish words in the English: '+en.slice(0,70))
  const m = heavy.exec(hi); if (m) bad(where+': heavy word “'+m[2]+'”, use what people say')
  if (!same && hi === en && words(hi) > 4) note(where+': same text in both languages: '+hi.slice(0,50))
  if (/[\u0900-\u097f]/.test(hi+en)) bad(where+': Devanagari letters')
  if (/ — |—/.test(hi+en)) note(where+': long dash; people do not type it')
}
const optional = (p,w,o) => { if (p != null) pair(p,w,o) }
function lines(t,where,limit) {
  if (!Array.isArray(t) || t.some(x => !Array.isArray(x))) return bad(where+': text must be a list of pairs')
  if (limit && t.length > 5) bad(where+': '+t.length+' lines, limit 5')
  const speakers = new Set()
  t.forEach((p,i) => {
    pair(p,where+' line '+(i+1))
    if (!Array.isArray(p) || typeof p[0] !== 'string' || typeof p[1] !== 'string') return
    const who = p.map(x => x.includes('|') ? x.split('|')[0] : null)
    if (!who[0] !== !who[1]) bad(where+' line '+(i+1)+': only one language has a speaker')
    for (const w of who) if (w) { const s = TK.speaker(c,w); if (!s) bad(where+': speaker “'+w+'” is not in the people list'); else speakers.add(s.generic ? w : s.id) }
    if (who[0] && who[1] && TK.speaker(c,who[0]) !== TK.speaker(c,who[1])) bad(where+' line '+(i+1)+': different speakers in the two languages')
  })
  if (limit && speakers.size > 3) bad(where+': '+speakers.size+' speakers, limit 3')
  if (limit) for (const k of [0,1]) { const w = t.reduce((s,p) => s+words(p?.[k]),0); if (w > 45) bad(where+' ('+(k ? 'en' : 'hi')+'): '+w+' words, limit 45') }
}
function art(a,where) {
  if (a == null) return
  if (typeof a === 'string') { if (!arts.has(a)) bad(where+': no picture “'+a+'”'); return }
  if (a.art) art(a.art,where)
  if (a.film && !films.has(a.film)) bad(where+': no film “'+a.film+'”')
  if (a.face && !TK.person(c,a.face)) bad(where+': no person “'+a.face+'”')
  if (a.paper) paper(a.paper,where)
  if (a.screen) { optional(a.screen.head,where+' screen head'); optional(a.screen.sub,where+' screen sub'); lines(a.screen.lines || [],where+' screen') }
  if (a.cctv) { if (a.cctv.art) art(a.cctv.art,where); optional(a.cctv.note,where+' cctv note') }
  if (a.draw && !playSource.includes("TAREEKH.art('"+a.draw+"'")) note(where+': custom art '+a.draw+' is not written yet')
  if (!a.art && !a.film && !a.face && !a.paper && !a.screen && !a.cctv && !a.draw) bad(where+': unknown picture '+JSON.stringify(a).slice(0,60))
}
function paper(p,where) {
  if (!p) return bad(where+': paper missing')
  optional(p.head,where+' paper head'); optional(p.foot,where+' paper foot'); optional(p.stamp,where+' paper stamp')
  if (!Array.isArray(p.lines) || !p.lines.length) return bad(where+': paper has no lines')
  p.lines.forEach((x,i) => pair(x,where+' paper line '+i,{same:true}))
  if (p.lines.length > 9) bad(where+': paper has '+p.lines.length+' lines, a phone shows 9')
}
const ev = (id,where) => { if (!TK.evidence(c,id) && !/^c\d+\./.test(id)) bad(where+': evidence “'+id+'” does not exist') }
const kinds = {
  confront(p,w) { if (!TK.person(c,p.who)) bad(w+': who “'+p.who+'”'); p.lines.forEach((l,i) => {pair(l.t,w+' line '+i); optional(l.press,w+' press '+i)}); if (!p.lines[p.lie]) bad(w+': lie index'); list(p.cards).forEach(x => ev(x,w)); list(p.proof).forEach(x => {if (!list(p.cards).includes(x)) bad(w+': proof “'+x+'” is not among the cards')}); pair(p.miss,w+' miss'); lines(p.win,w+' win'); if (list(p.cards).length < 3) bad(w+': give at least 3 cards'); Object.entries(p.wrong || {}).forEach(([k,v]) => pair(v,w+' wrong '+k)); if (p.lines.length < 3) bad(w+': at least 3 lines'); if (p.lines.filter(l => l.press).length < 2) bad(w+': at least 2 lines need a press answer') },
  chat(p,w) { if (p.with && !TK.person(c,p.with)) bad(w+': with “'+p.with+'”'); optional(p.head,w+' head'); lines(p.lines,w); if (p.lines.length > 9) bad(w+': more than 9 bubbles') },
  call(p,w) { if (!TK.person(c,p.with)) bad(w+': with “'+p.with+'”'); lines(p.lines,w); if (p.lines.length > 7) bad(w+': more than 7 lines') },
  search(p,w) { art(p.art,w); if (!p.finds?.some(f => f.must)) bad(w+': nothing must be found'); p.finds.forEach((f,i) => {pair(f.name,w+' find '+i); optional(f.say,w+' find say '+i); if (f.note) list(f.note).forEach(x => ev(x,w)); spotAt(f,w)}) },
  spot(p,w) { for (const k of ['a','b']) {art(p[k].art,w); if (Array.isArray(p[k].label)) pair(p[k].label,w)} const ok = p.spots.filter(s => s.ok).length; if (!ok || ok < (p.need || 1)) bad(w+': not enough right spots'); p.spots.forEach((s,i) => {spotAt(s,w); if (!s.ok) pair(s.why,w+' why '+i)}); optional(p.miss,w+' miss') },
  scrub(p,w) { p.frames.forEach((f,i) => {art(f.art,w); optional(f.t,w+' frame '+i)}); if (p.frames.length < 4) bad(w+': at least 4 frames'); inRange(p.ok,p.frames,w); optional(p.button,w+' button'); optional(p.miss,w+' miss'); Object.values(p.why || {}).forEach(v => pair(v,w+' why')) },
  line(p,w) { paper(p.paper,w); inRange(p.ok,p.paper.lines,w); Object.values(p.why || {}).forEach(v => pair(v,w+' why')); pair(p.miss,w+' miss') },
  redact(p,w) { paper(p.paper,w); inRange(p.hide,p.paper.lines,w) },
  tear(p,w) { paper(p.paper,w); if (!(p.cols*p.rows >= 4 && p.cols*p.rows <= 9)) bad(w+': 4 to 9 pieces') },
  order(p,w) { p.items.forEach((x,i) => pair(x,w+' item '+i)); if (p.items.length < 3 || p.items.length > 6) bad(w+': 3 to 6 items'); optional(p.wrong,w+' wrong') },
  match(p,w) { p.heads.forEach(x => pair(x,w+' head',{same:true})); p.pairs.forEach(([a,b],i) => {pair(a,w+' left '+i,{same:true}); pair(b,w+' right '+i,{same:true})}); optional(p.wrong,w+' wrong'); if (p.pairs.length < 2 || p.pairs.length > 4) bad(w+': 2 to 4 pairs') },
  pick(p,w) { const ok = p.cards.filter(x => x.ok).length; if (ok !== (p.need || 1)) bad(w+': need '+(p.need || 1)+' but '+ok+' cards are right'); p.cards.forEach((x,i) => {pair(x.t,w+' card '+i); if (x.art) art(x.art,w); if (!x.ok) pair(x.why,w+' why '+i)}); optional(p.button,w+' button'); if (p.cards.length < 3 || p.cards.length > 6) bad(w+': 3 to 6 cards') },
  link(p,w) { list(p.cards).forEach(x => ev(x,w)); p.pair.forEach(x => {if (!p.cards.includes(x)) bad(w+': pair card “'+x+'” missing')}); optional(p.wrong,w+' wrong'); optional(p.say,w+' say'); if (p.cards.length < 4) bad(w+': at least 4 cards') },
  sort(p,w) { pair(p.left,w+' left'); pair(p.right,w+' right'); p.cards.forEach((x,i) => {pair(x.t,w+' card '+i); if (!['left','right'].includes(x.side)) bad(w+': side'); optional(x.why,w+' why '+i)}); if (p.cards.length < 4 || p.cards.length > 9) bad(w+': 4 to 9 cards') },
  lock(p,w) { optional(p.label,w+' label'); pair(p.wrong,w+' wrong'); if (p.pad === 'words') {p.words.forEach(x => pair(x,w+' word',{same:true})); inRange(p.answer,p.words,w)} else if (!/^\d{3,6}$/.test(p.answer)) bad(w+': answer must be 3 to 6 digits') },
  listen(p,w) { p.marks.forEach((m,i) => optional(m.t,w+' mark '+i)); inRange(p.ok,p.marks,w); optional(p.miss,w+' miss'); Object.values(p.why || {}).forEach(v => pair(v,w+' why')); if (p.marks.length < 4) bad(w+': at least 4 sounds') },
  hold(p,w) { pair(p.label,w+' label'); pair(p.slip,w+' slip'); if (p.sec > 14) bad(w+': too long to hold') },
  beat(p,w) { pair(p.button,w+' button'); pair(p.miss,w+' miss'); optional(p.label,w+' label') },
  route(p,w) { const ids = p.nodes.map(x => x.id); p.nodes.forEach(x => {optional(x.t,w+' node',{same:true}); spotAt(x,w)}); [...p.edges.flat(),...p.path].forEach(x => {if (!ids.includes(x)) bad(w+': node '+x)}); optional(p.wrong,w+' wrong'); for (let i=1;i<p.path.length;i++) if (!p.edges.some(e => e.includes(p.path[i]) && e.includes(p.path[i-1]))) bad(w+': the path has no edge '+p.path[i-1]+'-'+p.path[i]) },
  pen(p,w) { pair(p.word,w+' word',{same:true}); paper(p.paper,w); if (!p.paper.lines[p.at ?? 0]) bad(w+': at'); for (const k of ['tip','pause','pause2']) optional(p[k],w+' '+k); (p.echo || []).forEach((x,i) => pair(x.t,w+' echo '+i)); if (p.desk) art(p.desk,w) },
  build(p,w) { pair(p.line,w+' line'); const g = p.line.map(x => (x.match(/\{\d\}/g) || []).length); if (g[0] !== g[1] || !g[0]) bad(w+': gaps differ'); p.chips.forEach((x,i) => pair(x,w+' chip '+i,{same:true})); if (p.chips.length < g[0]+1 || p.chips.length > 7) bad(w+': chips'); if (!p.free) { if (p.ok.length !== g[0]) bad(w+': ok'); p.ok.forEach(x => inRange(x,p.chips,w)); pair(p.wrong,w+' wrong') } Object.values(p.why || {}).forEach(v => pair(v,w+' why')); optional(p.button,w+' button') },
  still(p,w) { pair(p.label,w+' label'); pair(p.slip,w+' slip'); if (p.sec > 14) bad(w+': too long') },
  join(p,w) { if (!TK.person(c,p.who)) bad(w+': who'); pair(p.name,w+' name',{same:true}); p.blanks.forEach((x,i) => pair(x.t,w+' blank '+i)); pair(p.tip,w+' tip'); pair(p.first,w+' first'); (p.say || []).forEach((x,i) => pair(x,w+' say '+i)) },
  glimpse(p,w) { paper(p.paper,w); if (!p.paper.lines[p.at]) bad(w+': at'); pair(p.got,w+' got'); pair(p.gone,w+' gone') },
  cover(p,w) { art(p.art,w); pair(p.label,w+' label'); p.reads.forEach((x,i) => pair(x,w+' read '+i)) },
  bet(p,w) { pair(p.ask,w+' ask'); optional(p.seal,w+' seal'); if (p.who) p.who.forEach(x => {if (!TK.person(c,x)) bad(w+': person '+x)}); else p.options.forEach(x => pair(x,w+' option')); if (!p.key) bad(w+': key') }
}
const inRange = (idx,arr,w) => list(idx).forEach(i => { if (!arr[i]) bad(w+': index '+i+' out of range') })
const spotAt = (s,w) => { if (!(s.x > 0 && s.x < 100 && s.y > 0 && s.y < 100)) bad(w+': point outside the picture') }
// chapter
for (const k of ['title','date','hook']) pair(c[k],k,{same:true})
art(c.cover,'cover')
if (c.recap?.length !== 3) bad('recap needs 3 lines'); else c.recap.forEach((x,i) => pair(x,'recap '+i))
if (!(c.line?.length >= 4 && c.line.length <= 6)) bad('line needs 4 to 6 moments'); else c.line.forEach(([t,x]) => {if (!/^\d\d:\d\d$/.test(t)) bad('line time '+t); pair(x,'line '+t,{max:24})})
for (const p of c.people || []) { if (!p.id || !p.names || !p.name || !p.about) bad('person '+(p.id || JSON.stringify(p))+' needs id, names, name, about'); else {pair(p.about,'about '+p.id); optional(p.say,'say '+p.id)} if (p.face && !arts.has(p.face)) bad('face '+p.face) }
for (const [id,e] of Object.entries(c.evidence || {})) { pair(e.title,'evidence '+id+' title',{max:44}); pair(e.text,'evidence '+id); art(e.art,'evidence '+id) }
for (const q of c.questions || []) { pair(q.q,'question'); if (q.to) pair(q.a,'answer to '+q.q[0]); for (const k of ['from','to']) if (q[k] && !c.map.has(q[k])) bad('question points to missing scene '+q[k]) }
if (!(c.questions || []).some(q => !q.to)) bad('no question stays open for the next chapter')
if (new Set(scenes.map(s => s.id)).size !== scenes.length) bad('two scenes share an id')
const action = (a,w) => {
  pair(a.label,w,{max:78}); optional(a.toast,w+' toast',{max:60}); optional(a.learn,w+' learn'); optional(a.head,w+' head'); optional(a.say,w+' say')
  if (a.learn && Math.max(words(a.learn[0]),words(a.learn[1])) > 32) bad(w+': learn is longer than 32 words')
  list(a.note).forEach(x => ev(x,w)); if (a.goto && !c.map.has(a.goto)) bad(w+': goes to missing scene “'+a.goto+'”')
}
const isPuzzle = p => p && !['chat','call','bet','cover'].includes(p.type)
for (const s of scenes) for (const x of [{},...s.variants || []]) {
  const v = {...s,...x}, w = 'scene '+s.id
  if (v.time && !/^\d\d:\d\d$/.test(v.time)) bad(w+': time '+v.time)
  pair(v.title,w+' title',{max:58}); optional(v.place,w+' place',{max:40,same:true}); optional(v.goal,w+' goal',{max:90}); optional(v.slam,w+' slam',{max:22}); optional(v.voiceover,w)
  if (v.text) lines(v.text,w,!v.end && !v.part)
  art(v.art,w)
  for (const [i,h] of (v.hints || []).entries()) pair(h,w+' hint '+i)
  for (const a of v.actions || []) action(a,w+' action “'+TK.key(a)+'”')
  for (const a of v.spots || []) { action(a,w+' spot “'+TK.key(a)+'”'); spotAt(a,w) }
  if (v.win) action(v.win,w+' win')
  if (v.timer) { if (!(v.timer.sec >= 15)) bad(w+': timer shorter than 15 s'); optional(v.timer.say,w+' timer'); if (!v.timer.goto || !c.map.has(v.timer.goto)) bad(w+': timer needs a goto') }
  if (v.reveal) { pair(v.reveal.yes,w+' reveal yes'); pair(v.reveal.no,w+' reveal no') }
  if (v.part) { pair(v.jump,w+' jump',{max:44}); pair(v.ask,w+' ask'); if (v.text?.length !== 3) bad(w+': a part card has 3 lines'); if (!(v.at >= 0 && v.at < c.line.length)) bad(w+': at') }
  if (v.end) pair(v.next,w+' next')
  if (v.play) {
    const p = v.play, k = kinds[p.type]
    if (k) { try { k(p,w+' '+p.type) } catch (e) { bad(w+' '+p.type+': '+e.message) } }
    else if (!playSource.includes("TAREEKH.play('"+p.type+"'")) note(w+': custom play “'+p.type+'” is not built yet')
    if (['chat','call','cover'].includes(p.type) ? !(v.actions?.length || v.win) : !v.win) bad(w+': play has no way out (win, or actions for chat and call)')
    if (isPuzzle(p)) { if (!v.goal) bad(w+': puzzle without a goal'); if ((v.hints || []).length < 2 && k && !['hold','beat','redact','tear','pen','still','join','glimpse'].includes(p.type) && !p.free) bad(w+': puzzle needs 2 hints'); if (!v.win?.learn) bad(w+': puzzle without “learn”') }
  } else if ((v.spots?.filter(a => !a.secret).length || (v.actions || []).length > 1) && !v.goal && !v.end) bad(w+': several things to do, but no goal')
  if (!v.play && !v.end && !(v.actions?.length || v.spots?.length)) bad(w+': nothing to press')
}
// roads
const season = ['RIG','GATE','went','far','sleep','awake','stay','late','yes','delay','no','KUNAL_WROTE','KUNAL_SAFE','KUNAL_HURT','DOCTOR','WADHWA_DEAD','DIYA','LIED9','EARLY11','STAY12','LEFT12','HUM13','LAMP_GONE']
const groups = [['RIG','GATE'],['went','far'],['sleep','awake'],['stay','late'],['yes','delay','no'],['KUNAL_WROTE','KUNAL_SAFE','KUNAL_HURT'],['STAY12','LEFT12']]
const owner = {RIG:1,GATE:1,went:1,far:1,sleep:1,awake:1,stay:1,late:1,yes:1,delay:1,no:1,KUNAL_WROTE:4,KUNAL_SAFE:4,KUNAL_HURT:4,DOCTOR:5,WADHWA_DEAD:7,DIYA:8,LIED9:9,EARLY11:11,STAY12:12,LEFT12:12,HUM13:13,LAMP_GONE:14}
let seed = 7; const rnd = () => (seed = (seed*1103515245+12345)%2147483648)/2147483648
const seenScene = new Set(), seenVariant = new Set(), seenAction = new Set(), playsSeen = [], ends = new Set(), setHere = new Set(), lengths = []
const same = new Map(), read = new Set()
const proxy = flags => new Proxy(flags,{get(t,k) { if (typeof k === 'string') read.add(k); return t[k] }})
const realRoads = 4000
let worst = 0
for (let r = 0; r < realRoads; r++) {
  const start = {}
  if (r) { for (const g of groups) if (owner[g[0]] < n) start[g[Math.floor(rnd()*g.length)]] = true
    for (const f of ['DOCTOR','WADHWA_DEAD','DIYA','EARLY11','HUM13','LAMP_GONE']) if (owner[f] < n && rnd() < .5) start[f] = true
    if (n > 9) start.LIED9 = true
    if (start.WADHWA_DEAD) start.DOCTOR = true }
  const defaults = c.defaults || {}
  const c2 = r ? {...c,defaults:Object.fromEntries(Object.entries(defaults).filter(([k]) => !groups.some(g => g.includes(k) && g.some(x => start[x])) && (groups.some(g => g.includes(k)) || r % 2 === 0 || k === 'LIED9')))} : c
  let st = TK.begin(c2,start), dry = 0, steps = 0, last = null
  while (steps++ < 400) {
    let v; try { v = TK.view(c,st.id,proxy(st.flags)) } catch (e) { bad(e.message); break }
    seenScene.add(st.id); (c.map.get(st.id).variants || []).forEach((x,i) => { if (TK.visible(x,proxy(st.flags))) seenVariant.add(st.id+'#'+i) })
    if (v.end) { ends.add(st.id); break }
    const m = TK.moves(c,{...st,flags:proxy(st.flags)})
    if (!m.length) { bad('dead end in scene '+st.id+' with flags '+Object.keys(st.flags).join(' ')); break }
    if (st.id !== last) {
      const doing = v.play || (v.actions || []).filter(a => TK.open(st,a)).length > 1 || (v.spots || []).some(a => !a.secret)
      if (v.part) {} else if (doing) dry = 0; else { dry++; if (dry > worst) worst = dry; if (dry > 2) bad('three scenes in a row with nothing to do, ending in '+st.id) }
      last = st.id
    }
    const pickable = m.filter(a => a.goto || !a.once || !st.used.includes(TK.used(st.id,a)))
    const fresh = pickable.filter(a => !seenAction.has(st.id+'/'+TK.key(a)))
    const a = (fresh.length && rnd() < .7 ? fresh : pickable)[Math.floor(rnd()*(fresh.length && rnd() < .7 ? fresh.length : pickable.length))] || pickable[0]
    seenAction.add(st.id+'/'+TK.key(a))
    for (const s of TK.list(a.set)) if (typeof s === 'string') setHere.add(s); else if (s) Object.keys(s).forEach(k => setHere.add(k))
    try { st = TK.step(c,st,a) } catch (e) { bad(e.message); break }
  }
  if (steps >= 400) { bad('a road does not end (loop near '+st.id+')'); break }
}
for (const s of scenes) { if (!seenScene.has(s.id)) bad('no road reaches scene '+s.id); (s.variants || []).forEach((x,i) => { if (!seenVariant.has(s.id+'#'+i)) note('variant '+i+' of '+s.id+' was never seen') }) }
// gates
const plays = scenes.filter(s => s.play).map(s => s.play.type), count = k => plays.filter(x => x === k).length
const customs = plays.filter(k => !kinds[k])
const gate = (ok,m) => { if (!ok) bad('GATE '+m) }
const most = n === 15 ? 68 : 54
gate(scenes.length >= 30 && scenes.length <= most,'scenes: '+scenes.length+' (30 to '+most+')')
gate(plays.length >= 12,'plays: '+plays.length+' (12 or more)')
gate(new Set(plays).size >= 8,'kinds of play: '+new Set(plays).size+' (8 or more)')
for (const k of new Set(plays)) if (!['chat','call'].includes(k)) gate(count(k) <= (n === 15 ? 4 : 3),k+' is used '+count(k)+' times')
gate(count('confront') >= 1,'no confront'); gate(count('bet') >= 1,'no bet'); gate(scenes.some(s => s.timer),'no timer'); gate(count('chat')+count('call') >= 2,'fewer than 2 chat or call'); gate(customs.length >= 1,'no custom play')
const early = []; { let st = TK.begin(c); for (let i=0;i<4 && st;i++) { const v = TK.view(c,st.id,st.flags); early.push(v); const m = TK.moves(c,st).find(a => a.goto); if (!m || v.end) break; st = TK.step(c,st,m) } }
gate(early.slice(0,4).some(v => v.play),'the first play comes later than the second scene')
const choices = scenes.filter(s => !s.part && (s.actions || []).filter(a => a.goto && !a.secret).length >= 2).length
gate(choices >= 4,'real choices: '+choices+' (4 or more)')
const own = [...setHere].filter(f => !f.startsWith('bond_')), back = own.filter(f => read.has(f))
gate(back.length >= 3,'flags set here and read again here: '+back.length+' (3 or more): '+back.join(' '))
const secrets = scenes.flatMap(s => [...s.spots || [],...s.play?.finds || []]).filter(x => x.secret).length
gate(secrets >= 3,'secrets: '+secrets+' (3 or more)')
gate(scenes.filter(s => s.part).length >= 4 && scenes.filter(s => s.part).length <= 7,'part cards: '+scenes.filter(s => s.part).length+' (4 to 7)')
for (const f of c.sets || []) if (!setHere.has(f)) bad('season flag '+f+' is never set')
for (const f of setHere) if (!season.includes(f) && !/^(c\d+_|bet_|n_|pin_|papa_|led_)/.test(f)) bad('flag “'+f+'” must start with c'+NN+'_ or be a season flag')
console.log('CHAPTER '+NN+'  '+scenes.length+' scenes, '+plays.length+' plays of '+new Set(plays).size+' kinds ('+[...new Set(plays)].join(' ')+'), '+choices+' choices, '+secrets+' secrets, '+ends.size+' endings, longest dry run '+worst)
if (!quiet) notes.slice(0,25).forEach(x => console.log('  note  '+x))
errors.slice(0,60).forEach(x => console.log('  FIX   '+x))
console.log(errors.length ? errors.length+' things to fix' : 'All rules passed, every road ends.')
process.exit(errors.length ? 1 : 0)
