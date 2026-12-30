'use strict'
// node tools/wanted.cjs     assets-wanted/shots.txt + people.txt -> the list of pictures and clips to make, each with a prompt that can be pasted as it is
const fs = require('node:fs'), path = require('node:path'), W = 'assets-wanted'
const NN = n => String(n).padStart(2,'0')
const read = R => { const out = []; let n = 0, wear = ''
  for (const l of fs.readFileSync(path.join(R,W,'shots.txt'),'utf8').split('\n')) { if (!l.trim() || l.startsWith('# ')) continue
    const h = /^## (\d+) \| (.+)$/.exec(l); if (h) { n = +h[1]; wear = h[2]; continue }
    const [a,b,c] = l.split(' | ').length === 3 ? l.split(' | ') : [l.split(' | |')[0],'',l.split(' | |')[1]], [kind,rank,ids] = a.trim().split(/\s+/), m = /^([SC])(\d*)$/.exec(kind)
    if (!m || !/^[AB]$/.test(rank) || !c) throw Error('Cannot read: '+l.slice(0,80))
    out.push({n,wear,clip:m[1] === 'C',sec:+m[2] || null,rank,scenes:ids.split(','),people:(b.match(/@\w+/g) || []).map(x => x.slice(1)),brief:c.trim()}) }
  return out }
// Scenes where the player touches things: a drawing made in code keeps its place, and a second scene keeps its own picture
const fit = (list,TK) => list.filter(x => TK.chapters[x.n]).map(x => { const c = TK.chapters[x.n], sp = id => (c.map.get(id)?.spots || []).length || (c.map.get(id)?.variants || []).some(v => v.spots), drawn = id => { const a = c.map.get(id)?.art; return !a || a.draw || a.paper || a.screen }; const kept = x.scenes.filter((id,i) => i ? !sp(id) : !(sp(id) && drawn(id))); return {...x,out:x.scenes.filter(id => !kept.includes(id)),scenes:kept} })
exports.same = (R,TK) => fit(read(R),TK).flatMap(x => x.scenes.slice(1).map(id => [NN(x.n)+'-'+id,NN(x.n)+'-'+x.scenes[0]]))
if (require.main === module) {
  const load = require('./load.cjs'), R = load.root, all = Array.from({length:15},(_,i) => i+1), TK = load(all,true); TK.lang = 'en'
  const looks = Object.fromEntries(fs.readFileSync(path.join(R,W,'people.txt'),'utf8').split('\n').filter(l => l && !l.startsWith('#')).map(l => { const [id,state,look] = l.split(' | '); return [id,{state,look}] }))
  const now = a => typeof a === 'string' ? a : a?.art || (a?.draw ? 'drawn in code' : a?.film ? a.film+' (clip)' : a ? Object.keys(a)[0]+' drawn in code' : 'puzzle picture')
  const STYLE = 'Photo-real still from an Indian thriller, real skin texture, real fabric, light only from sources you can see in the place, 35 mm lens, natural colour with deep shadows. Not a cartoon, not a painting, not glossy.', SAFE = 'Keep every face and the clue inside the middle 55 percent of the width: a phone crops both sides. Leave the bottom fifth calm for captions.', NO = 'No readable text, no logos, no watermark, no blood, no injury, no dead body, no extra fingers, no resemblance to any real public person.'
  const spots = (c,x) => { const l = x.scenes.flatMap(id => (c.map.get(id).spots || []).map(p => '“'+TK.t(p.label)+'” '+p.x+'% from the left and '+p.y+'% from the top')); return l.length ? 'The player touches things in this picture, so they must sit exactly here: '+[...new Set(l)].join('; ')+'.' : '' }
  const rows = [], seen = new Set()
  for (const x of fit(read(R),TK)) { if (!x.scenes.length) { console.log('no scene left for '+x.n+':'+x.out.join(',')+'  '+x.brief.slice(0,70)); continue } const c = TK.chapters[x.n], wear = Object.fromEntries(x.wear.replace(/\.$/,'').split(/\.\s+/).map(y => y.split(': ')).filter(y => y[1]))
    for (const id of x.scenes) { if (!c.map.has(id)) throw Error('No scene '+x.n+':'+id); const k = x.n+':'+id; if (seen.has(k)) throw Error('Twice: '+k); seen.add(k) }
    for (const p of x.people) if (!looks[p]) throw Error('No look for '+p)
    const s = c.map.get(x.scenes[0]), base = NN(x.n)+'-'+x.scenes[0], cast = x.people.map(p => looks[p].look+(wear[p] ? ' In this chapter: '+wear[p]+'.' : '')).join(' ')
    const old = now(s.art), match = /^(view|obj|[a-z])/.test(old) && !/drawn|puzzle|clip/.test(old) ? 'Match the room and the light of '+old+'.webp if it shows the same place.' : ''
    rows.push({id:(x.clip ? 'clip-' : 'shot-')+base,type:x.clip ? 'video' : 'picture',chapter:x.n,first:x.rank === 'A' ? 'yes' : 'later',scenes:x.scenes.join(' '),title:TK.t(s.title),now:old,people:x.people.join(' '),places:x.scenes.flatMap(id => [...c.map.get(id).spots || [],...(c.map.get(id).variants || []).flatMap(v => v.spots || [])].map(p => TK.t(p.label)+' at '+p.x+'% across, '+p.y+'% down')).filter((p,i,a) => a.indexOf(p) === i).join('; '),size:x.clip ? '1280x720, 24 fps, no sound, '+x.sec+' s, under 3 MB' : '1920x1080 webp, under 450 KB',file:x.clip ? 'movies/clip-'+base+'.mp4' : 'art/shot-'+base+'.webp',prompt:[x.clip ? x.sec+'-second silent shot, one take, 16:9.' : 'One picture, 16:9.',x.brief,cast,match,spots(c,x),STYLE,x.clip ? 'Slow, steady camera. No cut, no text. The first frame must work as a still on its own.' : SAFE,NO].filter(Boolean).join(' ')}) }
  const faces = Object.entries(looks).map(([id,l]) => ({id:'face-'+id,type:'face',chapter:'',first:l.state === 'locked' ? 'after the photo shoot' : 'yes',scenes:'',title:TK.t(TK.people.find(p => p.id === id)?.name || all.map(n => TK.chapters[n].people?.find(p => p.id === id)).find(Boolean)?.name || id),now:l.state === 'new' ? 'a letter in a circle' : 'face-'+id+'.webp, too small',people:id,size:'640x640 webp, under 120 KB',file:'art/face-'+id+'.webp',prompt:'Portrait, head and shoulders, eyes level with the lens, plain dark background, soft light from one side, neutral face. '+l.look+' '+STYLE+' '+NO}))
  const list = [...faces,...rows], cols = ['id','type','chapter','first','title','scenes','now','people','size','places','file','prompt'], q = v => '"'+String(v ?? '').replace(/"/g,'""')+'"'
  fs.writeFileSync(path.join(R,W,'WANTED.csv'),'\ufeff'+[cols.join(','),...list.map(r => cols.map(k => q(r[k])).join(','))].join('\r\n')+'\r\n'); fs.writeFileSync(path.join(R,W,'wanted.json'),JSON.stringify(list,null,1))
  // every line somebody says aloud, for a voice recording later
  const voice = []; for (const n of all) for (const s of TK.chapters[n].scenes) if (s.play?.type === 'call') s.play.lines.forEach((l,i) => { const v = l.t || l; if (!Array.isArray(v)) return; const cut = t => { const b = t.indexOf('|'); return b > 0 ? [t.slice(0,b),t.slice(b+1)] : ['',t] }; const [who,hi] = cut(v[0]), [,en] = cut(v[1]); if (who) voice.push([n+'-'+s.id+'-'+(i+1),n,s.id,who,hi,en]) })
  fs.writeFileSync(path.join(R,W,'VOICE-LINES.csv'),'\ufeff'+[['id','chapter','scene','who','hinglish','english'].join(','),...voice.map(r => r.map(q).join(','))].join('\r\n')+'\r\n')
  const cover = all.map(n => { const c = TK.chapters[n], own = c.scenes.filter(s => seen.has(n+':'+s.id)).length; return n+':'+own+'/'+c.scenes.length }).join('  ')
  console.log(faces.length+' faces, '+rows.filter(r => r.type === 'picture').length+' pictures, '+rows.filter(r => r.type === 'video').length+' clips ('+rows.filter(r => r.type === 'video').reduce((a,r) => a+ +/(\d+) s,/.exec(r.size)[1],0)+' s), first: '+list.filter(r => r.first === 'yes').length+', '+voice.length+' spoken lines\nscenes that get a new picture  '+cover)
}
