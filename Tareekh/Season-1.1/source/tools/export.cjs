'use strict'
// node tools/export.cjs [out folder]      The season as plain data for any other player: Kotlin/Android, iOS, a tool.
// Source of truth stays chapters/cNN/story.js + context.txt. Never edit shared/ by hand; run this again.
const fs = require('node:fs'), path = require('node:path'), vm = require('node:vm'), crypto = require('node:crypto'), {execFileSync,spawnSync} = require('node:child_process')
const load = require('./load.cjs'), R = load.root, OUT = path.resolve(process.argv[2] || path.join(R,'shared')), all = Array.from({length:15},(_,i) => i+1), NN = n => String(n).padStart(2,'0')
const TK = load(all,true), S = TK.score, sha = b => crypto.createHash('sha256').update(b).digest('hex'), files = {}
const write = (f,x) => { const s = JSON.stringify(x)+'\n'; const to = path.join(OUT,f); fs.mkdirSync(path.dirname(to),{recursive:true}); fs.writeFileSync(to,s); files[f] = {bytes:Buffer.byteLength(s),sha256:sha(s)} }
const fn = []; const plain = (x,p) => { if (typeof x === 'function') fn.push(p); else if (x && typeof x === 'object') for (const k in x) plain(x[k],p+'.'+k) }
// ---------- the extra layer (cards, tools, envelopes, circle)
const ctx = vm.createContext({console,Math,Date,JSON,Object,Array,Map,Set}); ctx.window = ctx; ctx.globalThis = ctx; ctx.document = {}
for (const f of ['model.js','score.js','people.js','meta.js','metadata.js','facts.js']) { if (f === 'meta.js') ctx.TAREEKH.fx = {}; vm.runInContext(fs.readFileSync(path.join(R,'engine',f),'utf8'),ctx,{filename:f}) }
const D = JSON.parse(JSON.stringify(ctx.TAREEKH.metaData)), X = JSON.parse(JSON.stringify(ctx.TAREEKH.extra))
const oldDrawn = path.join(OUT,'media/drawn'), keepDrawn = path.join(R,'cache/drawn'); if (!fs.existsSync(path.join(keepDrawn,'index.json')) && fs.existsSync(path.join(oldDrawn,'index.json'))) fs.cpSync(oldDrawn,keepDrawn,{recursive:true})
fs.rmSync(OUT,{recursive:true,force:true}); fs.mkdirSync(OUT,{recursive:true})
// ---------- chapters
const SHARED = ['chat','call','search','spot','line','scrub','redact','confront','pick','link','match','sort','lock','listen','beat','hold','tear','order','bet','route']
const plays = {}
for (const n of all) {
  const {map,first,n:_,...c} = TK.chapters[n]; plain(c,'c'+n)
  for (const s of c.scenes) if (s.play) { const p = plays[s.play.type] ||= {uses:0,shared:SHARED.includes(s.play.type),chapters:[]}; p.uses++; if (!p.chapters.includes(n)) p.chapters.push(n) }
  const {'#':info = {},...context} = TK.contexts[n]
  const scored = c.scenes.filter(v => S.scored(n,v)).map(v => v.id)
  write('chapters/c'+NN(n)+'.json',{format:'tareekh-chapter/1',n,first,...c,context,opening:info.open || null,moods:info.moods || {},echoes:TK.echoes[n] || {},...(TK.books.led[n] ? {ledger:TK.books.led[n]} : {}),...(c.scenes.some(s => s.book) ? {books:{led:TK.books.led,papa:TK.books.papa},days:TK.books.days} : {}),facts:X[n]?.facts || [],memory:X[n]?.memory || null,scored,par:S.par(n,scored.length)})
}
if (fn.length) throw Error('Code inside story data: '+fn.join(', '))
write('more.json',{format:'tareekh-more/1',about:'Around the chapters: opening cards, who pours the tea, the three rules, roads not taken, the wall, notes for a second reading, where each sealed guess opens, minutes in each part, and the chapter in which each system is introduced.',...JSON.parse(JSON.stringify(TK.more)),envelopes:TK.auto.envelopes,minutes:TK.auto.minutes,scoredInPart:TK.auto.scored,introduced:S.FROM,silent:S.SILENT})
write('people.json',{format:'tareekh-people/1',people:TK.people})
write('extras.json',{format:'tareekh-extras/1',spoilers:'Locked until earned. Never put these in a notification, a preview, a search index or a spoken label.',envelopes:D.locks,suspects:D.suspects,cards:D.cards,tools:D.tools,shop:D.shop,packs:D.packs,tags:D.tags,puzzleKind:S.KIND,stars:S.STARS,silent:S.SILENT})
// ---------- media
const site = fs.mkdtempSync('/tmp/share-'); execFileSync('node',[path.join(R,'tools/build.cjs')],{env:{...process.env,OUT:site,PACK:''},stdio:'ignore'})
const probe = f => { const r = spawnSync('ffprobe',['-v','error','-show_entries','stream=width,height,codec_name:format=duration','-of','json',f],{encoding:'utf8'}); const j = JSON.parse(r.stdout || '{}'), v = (j.streams || []).find(s => s.width) || {}; return {...(v.width ? {width:v.width,height:v.height} : {}),...(+j.format?.duration > .2 ? {seconds:Math.round(j.format.duration*1000)/1000} : {}),codec:(j.streams || []).map(s => s.codec_name).join('+')} }
const where = {}; const note = (id,at) => { (where[id] ||= new Set()).add(at) }
const refs = (x,at,ids) => { if (typeof x === 'string') { if (ids.has(x)) note(x,at) } else if (x && typeof x === 'object') for (const k in x) refs(x[k],at,ids) }
const media = [], ids = new Set()
for (const base of ['art','movies','audio','fonts','en/art','en/movies']) if (fs.existsSync(path.join(site,base))) for (const f of fs.readdirSync(path.join(site,base)).sort()) ids.add(path.basename(f,path.extname(f)))
for (const n of all) { const c = TK.chapters[n]; for (const s of c.scenes) refs({...s,ctx:null},n+':'+s.id,ids); refs(c.evidence,n+':diary',ids); refs(c.cover,n+':cover',ids); refs(c.people,n+':people',ids) }
for (const n of all) for (const f of ['play.js','style.css']) { const p = path.join(R,'chapters/c'+NN(n),f); if (!fs.existsSync(p)) continue; const t = fs.readFileSync(p,'utf8'); for (const id of ids) if (new RegExp('[\'"`/]'+id+'[\'"`.]').test(t)) note(id,n+':play') }
for (const f of fs.readdirSync(path.join(R,'engine'))) { const t = fs.readFileSync(path.join(R,'engine',f),'utf8'); for (const id of ids) if (t.includes("'"+id+"'")) note(id,'engine') }
refs(TK.people,'people',ids); refs(D,'extras',ids); refs(X,'extras',ids)
const kind = {art:'picture',movies:'video',audio:'sound',fonts:'font'}
for (const base of ['art','movies','audio','fonts','en/art','en/movies']) { const from = path.join(site,base); if (!fs.existsSync(from)) continue
  for (const f of fs.readdirSync(from).sort()) { const id = path.basename(f,path.extname(f)), rel = 'media/'+base+'/'+f, to = path.join(OUT,rel), b = fs.readFileSync(path.join(from,f)); fs.mkdirSync(path.dirname(to),{recursive:true}); fs.writeFileSync(to,b)
    const k = kind[base.replace('en/','')], x = {id,kind:k,file:rel,language:base.startsWith('en/') ? 'en-IN' : (['cuttings','twinphones','portrait','prologue'].includes(id) ? 'hi-Latn-IN' : null),bytes:b.length,sha256:sha(b),...(k === 'font' ? {} : probe(to)),usedAt:[...where[id] || []]}
    if (k === 'video') { const still = 'media/stills/'+(base.startsWith('en/') ? 'en-' : '')+id+'.webp'; fs.mkdirSync(path.join(OUT,'media/stills'),{recursive:true}); execFileSync('ffmpeg',['-v','error','-y','-ss',String((x.seconds || 2)*.35),'-i',to,'-frames:v','1','-quality','82',path.join(OUT,still)]); x.still = still }
    media.push(x) } }
fs.rmSync(site,{recursive:true,force:true})
// Pictures the web game draws in code, photographed by tools/drawn.py. Key = FNV-1a of the picture's data, so another player finds them without knowing the drawing.
const fnv = s => { let h = 0x811c9dc5; for (const b of Buffer.from(s,'utf8')) { h ^= b; h = Math.imul(h,0x01000193) >>> 0 } return h.toString(16).padStart(8,'0') }
const drawn = {}, DR = path.join(R,'cache/drawn'), ix = JSON.parse(fs.readFileSync(path.join(DR,'index.json'),'utf8')), need = new Set(), want = a => { if (a && typeof a === 'object' && !a.art && !a.film) need.add(fnv(JSON.stringify(a))) }
for (const n of all) { const c = TK.chapters[n]; for (const s of c.scenes) { want(s.art); for (const v of s.variants || []) want(v.art) } for (const e of Object.values(c.evidence || {})) want(e.art) }
fs.mkdirSync(path.join(OUT,'media/drawn'),{recursive:true}); fs.copyFileSync(path.join(DR,'index.json'),path.join(OUT,'media/drawn/index.json'))
for (const k of need) { if (!ix[k]) throw Error('Not photographed yet: '+k+'. Run: python3 tools/drawn.py'); drawn[k] = {}; for (const l of ['hi','en']) { const f = ix[k].files[l], rel = 'media/drawn/'+f; fs.mkdirSync(path.join(OUT,'media/drawn'),{recursive:true}); fs.copyFileSync(path.join(DR,f),path.join(OUT,rel)); drawn[k][l] = rel
  if (!media.some(x => x.file === rel)) { const b = fs.readFileSync(path.join(DR,f)); media.push({id:f.replace('.webp',''),kind:'drawn',file:rel,language:ix[k].files.hi === ix[k].files.en ? null : l === 'en' ? 'en-IN' : 'hi-Latn-IN',bytes:b.length,sha256:sha(b),width:1200,height:900,codec:'webp',usedAt:[ix[k].chapter+':'+ix[k].at]}) } } }
const MB = x => Math.round(x/1048576*10)/10, sum = k => media.filter(x => k === '*' || x.kind === k).reduce((a,x) => a+x.bytes,0)
write('assets.json',{format:'tareekh-assets/1',rule:'A picture or clip that is missing must never stop the game: show the still, then the chapter cover, then only the words.',slots:{picture:'media/art/shot-NN-scene.webp',video:'media/movies/clip-NN-scene.mp4',face:'media/art/face-person.webp'},totals:{files:media.length,picturesMB:MB(sum('picture')),videosMB:MB(sum('video')),soundsMB:MB(sum('sound')),drawnMB:MB(sum('drawn')),allMB:MB(sum('*'))},drawn,same:Object.fromEntries(require('./wanted.cjs').same(R,TK)),media})
// ---------- proof: the same runs for every player
const tr = execFileSync('node',[path.join(R,'tools/traces.cjs'),'24','2612'],{maxBuffer:1<<28,stdio:['ignore','pipe','ignore']}).toString(); fs.mkdirSync(path.join(OUT,'proof'),{recursive:true}); fs.writeFileSync(path.join(OUT,'proof/story-runs.json'),tr); files['proof/story-runs.json'] = {bytes:Buffer.byteLength(tr),sha256:sha(tr)}
let seed = 77; const rnd = () => (seed = (seed*1103515245+12345)%2147483648)/2147483648, types = [...Object.keys(S.KIND),'tear','c07_glass'], cards = Object.keys(S.TAGS), runs = []
for (let g=0;g<400;g++) { const cup = 3+Math.floor(rnd()*4), n = 1+Math.floor(rnd()*15), r = S.fresh(cup), ops = []; let fall = null
  for (let k=0;k<16;k++) { if (rnd() < .25) { const free = cards.filter(x => !S.has(r,x)); if (free.length) { const id = free[Math.floor(rnd()*free.length)]; S.take(r,id); ops.push(['take',id]) } }
    const risk = rnd() < .5, type = types[Math.floor(rnd()*types.length)], part = 1+Math.floor(k/4); let misses = rnd() < .4 ? 1+Math.floor(rnd()*3) : 0, st = {fell:false,dropped:false}, back = false
    for (let m=0;m<misses;m++) { const o = S.miss(r,{part,risk,fell:st.fell,dropped:st.dropped}); ops.push(['miss',part,risk,st.fell,st.dropped,o.kind,o.lost]); if (o.dropped) st.dropped = true; if (o.kind === 'fall') { st.fell = true; if (o.pot && r.chai > 0 && rnd() < .5) { S.back(r,o.pot,o.m); ops.push(['back',o.pot,o.m]); back = true; break } } }
    const x = {n,id:'s'+k,type,risk:risk && !st.fell && !back,miss:misses > 0 && !back,perfect:rnd() < .3,cup}; const got = S.earn(r,x); ops.push(['earn',x.id,type,x.risk,x.miss,x.perfect,got.points,got.why]); if (rnd() < .2) ops.push(['bank',S.bank(r)]) }
  runs.push({n,cup,ops,end:{pot:r.pot,score:r.score,m:r.m,chai:r.chai,wapsi:r.wapsi,big:r.big,count:r.count},stars:S.stars(r.score,TK.chapters[n] ? S.par(n,S.total(TK.chapters[n])) : 1)}) }
write('proof/score-runs.json',{made:'engine/score.js',runs})
// ---------- the door: safe to read before anything is earned
write('season.json',{format:'tareekh-season/1',id:'tareekh-s1',title:['Tareekh','Tareekh'],languages:['hi-Latn-IN','en-IN'],text:'Every text is a pair: [Hinglish, English].',rules:TK.rules,plays,chapters:all.map(n => { const c = TK.chapters[n]; return {n,title:c.title,date:c.date,hook:c.hook,cover:c.cover,scenes:c.scenes.length,file:'chapters/c'+NN(n)+'.json'} }),files})
const words = all.reduce((a,n) => a+TK.chapters[n].scenes.length,0)
console.log(words+' scenes, '+Object.values(plays).reduce((a,p) => a+p.uses,0)+' plays of '+Object.keys(plays).length+' kinds, '+media.length+' media files, '+MB(sum('*'))+' MB, data '+MB(Object.values(files).reduce((a,x) => a+x.bytes,0))+' MB')
