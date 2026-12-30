'use strict'
// node tools/build.cjs [04 05 …] [--offline]   site/ (loads chapters on demand) and, with --offline, one single file
const fs = require('node:fs'), path = require('node:path'), load = require('./load.cjs'), R = load.root
const nums = process.argv.slice(2).filter(x => /^\d+$/.test(x)).map(Number), offline = process.argv.includes('--offline')
const out = process.env.OUT ? path.resolve(process.env.OUT) : path.join(R,'site')
const list = nums.length ? nums : Array.from({length:15},(_,i) => i+1).filter(n => fs.existsSync(path.join(R,'chapters/c'+String(n).padStart(2,'0'),'story.js')))
const read = f => fs.readFileSync(path.join(R,f),'utf8')
fs.mkdirSync(out,{recursive:true})
const engine = ['model.js','score.js','people.js','echoes.js','ledger.js','more.js','auto.js','fx.js','art.js','meta.js','metadata.js','facts.js','core.js','kit.js','kit2.js','plus.js'].map(f => read('engine/'+f)).join('\n;\n')
const ext = {art:'.webp',movies:'.mp4',audio:'.mp3',fonts:'.ttf'}, mime = {'.webp':'image/webp','.mp4':'video/mp4','.mp3':'audio/mpeg','.ttf':'font/ttf'}
const chapters = {}, sources = {}
for (const n of list) {
  const NN = String(n).padStart(2,'0'), d = 'chapters/c'+NN
  try {
    const TK = load([n]), c = TK.chapters[n], day = /(\d+)\s+([A-Z]\w+)/.exec(c.date[1]) || [0,'',''], cover = typeof c.cover === 'string' ? c.cover : c.cover?.art || 'poster'
    const files = ['story.js','plus.js','context.js','play.js','style.css'].filter(f => fs.existsSync(path.join(R,d,f)))
    chapters[n] = {title:c.title,hook:c.hook,day:day[1],month:day[2].slice(0,3),cover,files:files.map(f => 'chapters/c'+NN+'/'+f)}; sources[n] = files.map(f => [f,read(d+'/'+f)])
  } catch (e) { console.log('chapter '+n+' left out: '+e.message.split('\n')[0]) }
}
const text = engine+Object.values(sources).flat().map(x => x[1]).join('\n')+JSON.stringify(chapters), used = id => text.includes("'"+id+"'") || text.includes('"'+id+'"') || text.includes('`'+id+'`')
const assets = {}, wanted = []
const take = (dir,kind,key) => { if (!fs.existsSync(path.join(R,dir))) return; for (const f of fs.readdirSync(path.join(R,dir)).sort()) { const e = path.extname(f), id = path.basename(f,e); if (e !== ext[kind] || (kind === 'art' && ['offer'].includes(id))) continue; // “offer”: another man's face for Daksh, not used
    if (kind !== 'fonts' && !used(id) && !['prologue','portrait','portrait540','theme','crowd'].includes(id) && !/^face-/.test(id) && !list.includes(+/^(?:shot|clip)-(\d\d)-/.exec(id)?.[1])) continue; if (kind === 'fonts' && id === 'hindi') continue; const rel = (key.endsWith('_en') ? 'en/' : '')+kind+'/'+f; const light = path.join(R,'cache',dir,f); wanted.push([!process.env.LINK && kind === 'art' && fs.existsSync(light) && fs.statSync(light).mtimeMs >= fs.statSync(path.join(R,dir,f)).mtimeMs ? light : path.join(R,dir,f),rel]); (assets[key] ||= {})[id] = rel } }
take('art','art','art'); take('art_en','art','art_en'); take('movies','movies','movies'); take('movies_en','movies','movies_en'); take('audio','audio','audio'); take('fonts','fonts','fonts')
for (const n of list) take('chapters/c'+String(n).padStart(2,'0')+'/art','art','art')
// One new picture can serve several scenes: assets-wanted/shots.txt says which
if (fs.existsSync(path.join(R,'assets-wanted/shots.txt'))) for (const [ids,main] of require('./wanted.cjs').same(R,load(list))) if (assets.art?.['shot-'+main] || assets.movies?.['clip-'+main]) (assets.same ||= {})[ids] = main
// PACK=1: a picture used by one chapter only travels inside that chapter's pictures.js (one line each), so the page has fewer files
if (process.env.PACK) {
  const has = (t,id) => t.includes("'"+id+"'") || t.includes('"'+id+'"') || t.includes('`'+id+'`'), covers = new Set(Object.values(chapters).map(c => c.cover)), packs = {}
  for (let i = wanted.length-1; i >= 0; i--) {
    const [from,rel] = wanted[i], id = path.basename(rel,'.webp'); if (!rel.startsWith('art/') || covers.has(id) || has(engine,id)) continue
    const who = list.filter(n => sources[n]?.some(x => has(x[1],id))); if (who.length !== 1) continue
    ;(packs[who[0]] ||= []).push('  '+JSON.stringify(id)+':"data:image/webp;base64,'+fs.readFileSync(from).toString('base64')+'"'); wanted.splice(i,1); delete assets.art[id]
  }
  for (const [n,rows] of Object.entries(packs)) { sources[n].push(['pictures.js','TAREEKH.pictures({\n'+rows.reverse().join(',\n')+'\n})\n']); chapters[n].files.unshift('chapters/c'+String(n).padStart(2,'0')+'/pictures.js') }
}
for (const [from,rel] of wanted) { const to = path.join(out,rel); fs.mkdirSync(path.dirname(to),{recursive:true}); if (!fs.existsSync(to) || fs.statSync(to).size !== fs.statSync(from).size || fs.statSync(to).mtimeMs < fs.statSync(from).mtimeMs) { fs.rmSync(to,{force:true}); if (process.env.LINK) try { fs.linkSync(from,to); continue } catch {} fs.copyFileSync(from,to) } }
const face = {heading:['Title',400],reader:['Reader',400],'reader-bold':['Reader',700],mono:['Mono',400]}
const page = inline => {
  const src = rel => inline ? 'data:'+mime[path.extname(rel)]+';base64,'+fs.readFileSync(path.join(out,rel)).toString('base64') : rel
  const fonts = Object.entries(assets.fonts).map(([id,rel]) => face[id] ? '@font-face{font-display:swap;font-family:'+face[id][0]+';font-weight:'+face[id][1]+';src:url('+src(rel)+')}' : '').join('')
  const A = {}; if (assets.same) A.same = assets.same
  for (const k of Object.keys(assets)) if (k !== 'fonts' && k !== 'same') A[k] = Object.fromEntries(Object.entries(assets[k]).map(([id,rel]) => [id,src(rel)]))
  const css = fonts+read('engine/ui.css')+read('engine/season.css')+read('engine/meta.css')+read('engine/plus.css')+(inline ? Object.values(sources).flat().filter(x => x[0].endsWith('.css')).map(x => x[1]).join('\n') : '')
  const head = inline ? '' : '<meta name="claude:search" content="A detective thriller you play with your thumb, in Hinglish and English. Six names, six dates. A lawyer in Mumbai has to find who is keeping the list before it reaches her own name. Fifteen chapters with pictures, calls, chats, evidence and choices.">'
  const safe = s => s.replace(/<\/script/gi,'<\\/script')
  return read('engine/shell.html').replace('__HEAD__',() => head).replace('__STYLE__',() => css).replace('__DATA__',() => '<script>window.ASSETS='+JSON.stringify(A)+';window.CHAPTERS='+safe(JSON.stringify(chapters))+'</script>').replace('__ENGINE__',() => safe(engine)).replace('__CHAPTERS__',() => inline ? Object.values(sources).flat().filter(x => x[0].endsWith('.js')).map(x => '<script>'+safe(x[1])+'</script>').join('\n') : '')
}
for (const [n,files] of Object.entries(sources)) for (const [f,s] of files) { const to = path.join(out,'chapters/c'+String(n).padStart(2,'0'),f); fs.mkdirSync(path.dirname(to),{recursive:true}); fs.writeFileSync(to,s) }
fs.writeFileSync(path.join(out,'index.html'),page(false))
if (offline) fs.writeFileSync(path.join(R,'Tareekh.html'),page(true))
console.log('built '+Object.keys(chapters).join(' ')+'  →  '+out+'  '+wanted.length+' files')
