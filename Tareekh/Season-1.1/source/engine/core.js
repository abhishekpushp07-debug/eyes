// The season: home screen, scenes, diary, menu, score and saves.
;(() => {
  'use strict'
  const TK = TAREEKH, {el,icon,button,photo,face,t,fx} = TK
  const $ = id => document.getElementById(id)
  const U = TK.words = {
    start:['Khel shuru karo','Start the game'], go:['Jaari rakho','Continue'], film:['Film dekho','Watch the film'], pick:['Chapter chuno','Choose a chapter'],
    chapter:['Chapter','Chapter'], today:['Aaj','Today'], done:['Poora','Done'], undo:['Ek kadam peechhe','Go back one step'], diary:['Diary','Diary'], sound:['Awaaz','Sound'], menu:['Menu','Menu'],
    part:['Hissa','Part'], ask:['Is hisse ka sawaal','The question now'], next:['Aage badho','Carry on'], hint:['Ishara do','Give me a hint'], hint2:['Ek aur ishara','Another hint'],
    learned:['Pata chala','What you found out'], first:['Pehli baar mein!','First try!'], run:['# lagataar, bina galti','# in a row, no mistakes'], secret:['Chhupi cheez mili','You found something hidden'], left:['baaki','left'], now:['waqt ho gaya','time is up'],
    see:['Bada karke dekho','See it bigger'], close:['Band karo','Close'], case:['Case','Case'], clues:['Suraag','Clues'], people:['Log','People'], story:['Kahani','Story'],
    todo:['Abhi kya karna hai','What to do now'], open:['Ye nahi pata','What you don’t know'], known:['Ye pata chal gaya','What you know'], stillopen:['Ye abhi nahi pata','What you still don’t know'],
    none:['Jo suraag milenge, yahaan rahenge.','Every clue you find will be kept here.'], back:['Yahaan lauto','Go back to here'], backq:['Yahaan lautein?','Go back to here?'],
    lose:['Iske baad ke faisle aur suraag hat jaayenge.','You’ll lose the choices and clues that came after this.'], yes:['Haan','Yes'], no:['Nahi','No'], everyone:['Sab log dekho','See everyone'],
    again:['Ye chapter phir se khelo','Play this chapter again'], home:['Saare chapter','All chapters'], keep:['Khel jaari rakho','Keep playing'], lang:['English mein khelo','Hinglish mein khelo'],
    clock:['Ghadi waale faisle','Timed choices'], on2:['chaalu','on'], off2:['band','off'], how:['Kaise khelein','How to play'],
    howto:['Jhande waali line batati hai ki abhi kya karna hai.\nKisi naam ko chhuo, pata chalega woh kaun hai.\nTasveeron mein kuch cheezein chhupi hain. Jahan ajeeb lage, chhuo.\nHar puzzle se pehle upar likha hai ki tum kahan ho aur kya chal raha hai. Bhool jao toh “Kahani dobara padho” dabao.\nHar puzzle mein chuno: aaram, ya khatra. Khatre mein teen guna point, par ek galti aur haath ke point gaye.\nBina galti ke lagataar khelo toh point ×5 tak badhte hain. “Jama karo” dabao toh point safe.\nEk chai se ishara milta hai, ya haare hue point wapas. Do galti ke baad ishara muft hai.\nHar hisse ke baad chai break: teen mein se ek patta chuno. Do jode wale patte saath aayein toh point aur badhte hain.\nPoint se almaari mein auzaar aur band lifaafe khulte hain. Kahani ke faislon par koi point nahi milta.\nGhadi se pareshani ho toh yahaan band kar do.','The line with the flag tells you what to do now.\nTap any name to see who it is.\nSome things in the pictures are hidden. If something looks odd, tap it.\nBefore every puzzle the page tells you where you are and what’s going on. If you forget, press “Read the story again”.\nChoose for each puzzle: play it safe, or take the risk. The risk pays three times as much, but one mistake and the points in your hand are gone.\nKeep going without a mistake and points climb to ×5. Press “Bank it” and they’re safe.\nOne tea buys a hint, or wins back what you lost. After two mistakes the hint is free.\nAfter each part there’s a tea break: pick one card of three. Two cards that go together pay even more.\nPoints open tools and sealed envelopes in the cabinet. Your choices in the story never earn points.\nIf the clock bothers you, turn it off here.'],
    begin:['Shuru karo','Begin'], storyagain:['Kahani dobara padho','Read the story again'], nowwhat:['Abhi kya ho raha hai','What is happening now'], ago:['Ab tak ki kahani','The story so far'], todayh:['Aaj','Today'], cast:['Aaj ke log','People you’ll meet today'], lostq:['Samajh nahi aaya?','Lost?'], reading:['Padh rahe hain','Reading this'], wall:['Deewar','Wall'], about:['lagbhag # minute','about # minutes'], of:['Hissa # / ##','Part # of ##'], unscored:['Yahaan se koi point nahi','Nothing is scored from here'], stopnow:['Aaj yahin roko','Stop here for today'], cards3:['Aage','Next'], past:['Ab tak ki kahani padho','Read the story so far'], who2:['Aaj ke log','Who’s who today'], yournight:['Tumhari raat','Your night'],
    saved:['Khel isi browser mein save hota hai.','Your game is saved in this browser.'], reset:['Poora season mita do','Delete the whole season'], resetq:['Saare chapter shuru se?','Start every chapter again?'],
    skip:['Seedha khelo','Skip'], recap:['Ab tak','So far'], jumpin:['Yahaan se shuru karo','Start from here'], jumpnote:['Tumne isse pehle waale chapter poore nahi khele. Koi baat nahi, ye jaan lo:','You haven’t finished the chapters before this one. That’s fine. Here’s what you need:'],
    rank:['Tumhari nazar','Your eye'], ranks:[['Kabootar','Pigeon'],['Billi','Cat'],['Cheel','Kite'],['Baaz','Hawk']], firsts:['pehli baar mein pakde','solved first time'], secrets:['chhupi cheezein','hidden things'], nohint:['bina ishare','without hints'],
    nextday:['Agla chapter','Next chapter'], tomorrow:['Kal','Tomorrow'], end:['Chapter khatam','End of chapter'], lineend:['Season khatam','End of the season'], bets:['Tumhara band lifaafa','Your sealed guess'], sealed:['Lifaafa band hai. Sach baad mein khulega.','The envelope is sealed. You’ll find out later.'],
    locked:['Jaldi aa raha hai','Coming soon'], loading:['Khul raha hai…','Opening…'], roads:['Jo raaste tumne nahi dekhe','Roads you didn’t take'], roadsnote:['scene is baar nahi dikhe. Doosre faisle, doosri raat.','scenes you didn’t see this time. Other choices, another night.'], more:['Neeche aur hai','More below']
  }
  const u = k => t(U[k])
  // ---------- saves
  const KEY = 'tareekh.season.1'
  let db = {lang:null,muted:false,timer:true,flags:{},ch:{}}
  try { const x = JSON.parse(localStorage.getItem(KEY)); if (x && x.ch) db = {...db,...x} } catch {}
  const store = () => { try { localStorage.setItem(KEY,JSON.stringify(db)) } catch {} }
  const slot = n => db.ch[n] ||= {route:null,done:false,solved:{},secrets:[],best:null}
  TK.lang = db.lang || (/^hi|IN$/i.test(navigator.language || '') ? 'hi' : /^en/i.test(navigator.language || '') ? 'en' : 'hi')
  if (!db.lang) TK.lang = 'hi'
  // ---------- state
  let c = null, route = [], app, hud, page, sheet, story, feedback, stage, frame, active = false, stops = [], suspended, lastScene, revealTimer, clockId, waiting
  const now = () => route[route.length-1]
  const live = () => TK.view(c,now().id,now().flags)
  // A saved step holds only what changed since the step before it: a whole season stays small, and saving stays quick on a slow phone
  const pack = r => r.map((s,i) => { const b = r[i-1]; if (!i || Object.keys(b.flags).some(k => !(k in s.flags))) return s; const {flags,used,...rest} = s; return {...rest,f:Object.fromEntries(Object.entries(flags).filter(([k,v]) => b.flags[k] !== v)),...(used === b.used ? {} : {used})} })
  // an old save may hold a page that a later version folded into the next one: its clues move on, the road stays
  const known = (r,ch) => { if (!r) return r; let lost = []; return r.flatMap(x => { if (!x || !ch.map.has(x.id)) { lost.push(...x?.note || []); return [] } if (lost.length) { x = {...x,note:[...new Set([...lost,...x.note || []])]}; lost = [] } return [x] }) }
  const unpack = r => { let b = null; return r.map(s => { if (!s.flags && b) { const {f,...rest} = s; s = {...rest,flags:{...b.flags,...f},used:s.used || b.used} } return b = s }) }
  let practice = null
  const keep = () => { if (!c || practice) return; slot(c.n).route = pack(route); store() }
  const count = () => Object.keys(window.CHAPTERS || TK.chapters).length
  const cleanup = () => { app?.querySelectorAll('.m-fell,.m-wind,.m-belt,.m-jirah,.m-mem,.m-break').forEach(n => n.remove()); for (const f of stops) try { f?.() } catch {} ; stops = []; clearTimeout(revealTimer); clearInterval(clockId); clockId = null; fx.pulse(false); page?.querySelectorAll('video').forEach(v => v.pause()) }
  // ---------- words with people in them
  let nameTest, nameFor
  function namesIn(text) {
    if (!nameTest || nameFor !== c) {
      nameFor = c
      const all = [...c?.people || [],...TK.people].filter(p => p.link !== false).flatMap(p => p.names)
      nameTest = new RegExp('(^|[^\\p{L}~•\\d])('+[...new Set(all)].sort((a,b) => b.length-a.length).map(x => x.replace(/[.*+?^${}()|[\]\\]/g,'\\$&')).join('|')+')(?!\\p{L})','gu')
    }
    return [...text.matchAll(nameTest)].map(m => ({at:m.index+m[1].length,name:m[2],who:TK.speaker(c,m[2])})).filter(m => m.who)
  }
  function words(node,text,known) {
    let at = 0
    for (const m of namesIn(text)) { if (known.has(m.who.id)) continue; known.add(m.who.id); const b = el('button','t-name',m.name); b.type = 'button'; b.onclick = e => { e.stopPropagation(); who(m.who) }; const end = m.at+m.name.length, tail = /^(?:[’']s\b)?[.,!?:;”’)…]*/.exec(text.slice(end))[0]; node.append(text.slice(at,m.at)); if (tail) { const hold = el('span','t-hold'); hold.append(b,tail); node.append(hold) } else node.append(b); at = end+tail.length }
    node.append(text.slice(at))
  }
  const VIA = {here:['saamne','face to face','people'],call:['phone par','on the phone','phone'],msg:['message','message','chat'],video:['video call par','on video call','phone'],voice:['voice note','voice note','on'],film:['video mein','in the video','play'],rec:['recording mein','in the recording','on'],note:['likha hua','in writing','book'],ear:['kaan mein','in your ear','on'],tv:['TV par','on TV','play'],far:['door se','from a distance','on'],low:['dheere se','under her breath','on'],door:['darwaaze ke us paar','through the door','on']}
  const viaTag = k => { const x = VIA[k]; if (!x) return ''; const n = el('small','t-via '+k); n.append(icon(x[2]),el('span',null,t(x))); return n }
  function line(text,known = new Set(),introduced,via) {
    const p = el('p'), i = text.indexOf('|')
    if (i > 0) {
      const name = text.slice(0,i), person = TK.speaker(c,name), body = el('span','t-words')
      const label = person?.label ? t(person.label) : name
      const tag = person && !person.generic ? el('button','t-speaker',label) : el('strong','t-speaker',label)
      if (person && !person.generic) { tag.type = 'button'; tag.onclick = e => { e.stopPropagation(); who(person) } }
      body.append(tag)
      if (person) known.add(person.id)
      const say = t(person?.say)
      if (say && introduced && !introduced.has(person.id)) { tag.classList.add('new'); body.append(el('small','t-role',say)); introduced.add(person.id) }
      if (via && person?.id !== 'mysa') { const k = via[person?.id] || via[name] || 'here'; if (via.last !== name+k) body.append(viaTag(k)); via.last = name+k }
      words(body,text.slice(i+1),known)
      p.className = 't-say'; p.append(face(person),body)
      if (person?.id === 'mysa') p.classList.add('me')
    } else words(p,text,known)
    return p
  }
  const copy = TK.copy = (pairs,introduced,via) => { via = via && Object.values(via).some(x => x !== 'here') ? {...via} : null; // everybody in the room: no tags needed
    const box = el('div','t-lines'), known = new Set(); for (const x of typeof pairs === 'string' ? pairs.split('\n') : (Array.isArray(pairs) && typeof pairs[0] === 'string' ? [pairs] : pairs || [])) for (const part of t(x).split('\n')) if (part.trim()) box.append(line(part,known,introduced,via)); return box }
  function introduced() {
    const met = new Set(), here = now().id
    for (let i = route.length-1; i >= 0; i--) {
      const v = TK.view(c,route[i].id,route[i].flags)
      if (v.part) break
      if (v.id === here) continue
      for (const x of [...v.text || [],...v.play?.lines?.map?.(l => l.t || l) || []]) { const s = t(x); if (typeof s === 'string' && s.includes('|')) met.add(TK.speaker(c,s.split('|')[0])?.id) }
    }
    return met
  }
  // ---------- time and threat
  const mins = x => { const [h,m] = x.split(':'); return +h*60+ +m }
  function clockWords(time) {
    const h = +time.slice(0,2), m = time.slice(3)
    if (TK.lang === 'en') return h === 0 ? '(12:'+m+' am)' : h < 12 ? 'am' : h === 12 ? 'pm' : '('+(h-12)+':'+m+' pm)'
    return h < 4 ? '('+(h || 12)+':'+m+' raat)' : h < 12 ? 'subah' : h === 12 ? 'dopahar' : '('+(h < 16 ? 'dopahar ' : h < 20 ? 'shaam ' : 'raat ')+(h-12)+':'+m+')'
  }
  function threat(v) {
    const h = v.threat === null ? null : v.threat || c.threat
    if (!h || !v.time || v.end || v.part) return null
    const d = mins(h.time)+(h.day || 0)*1440-mins(v.time)-(v.day || 0)*1440
    if (d < 0) return null
    const hours = Math.floor(d/60), m = d%60
    const n = el('div','t-threat'+(d <= 30 ? ' hot' : '')); n.append(el('b',null,t(h.label)),el('span',null,d ? (hours ? hours+(TK.lang === 'en' ? ' h ' : ' gh ') : '')+m+' min' : u('now')))
    return n
  }
  // ---------- one step
  function act(a,extra) {
    if (!active || !a) return
    const was = now()
    const go = () => {
    const vt = c.map.get(was.id).timer || live().timer; if (vt?.run && was.part?.left > 0) { (slot(c.n).clock ||= {})[vt.run] = was.part.left }
    const next = TK.step(c,was,a,extra)
    if (a.secret && !slot(c.n).secrets.includes(was.id+'/'+TK.key(a))) { slot(c.n).secrets.push(was.id+'/'+TK.key(a)); toast(u('secret'),'star'); TK.meta.secret() }
    if (a.say && !a.goto) { route.push(next); keep(); render(true); return }
    route.push(next)
    fx.sound(next.note.length ? 'note' : 'click'); fx.buzz(12)
    if (a.toast) toast(t(a.toast))
    const s = slot(c.n), first = c.map.get(next.id).part === 1 && !s.opened && !practice && (!window.TAREEKH_FAST || window.TAREEKH_GATE), show = () => first ? (s.opened = 1, opening(c.n,() => render())) : render()
    if (first && c.n === 1 && !db.film && TK.asset('movies','portrait') && !window.TAREEKH_FAST) { db.film = 1; store(); return film(() => { app.hidden = false; show() }) }
    show()
    }
    c.map.get(was.id).part && a.goto && !practice ? TK.meta.breakTime(c.map.get(was.id),go) : go()
  }
  TK.act = act
  function rewind(to) { if (to < 0 || to >= route.length-1) return; route = route.slice(0,to+1); const back = route[to]; if (back.part?.solved) back.part = {hints:back.part.hints || 0,misses:back.part.misses || 0}; fx.sound('paper'); render() }
  function undo() { let i = route.length-2; const here = now().id; while (i > 0 && route[i].id === here && !route[i+1].choice) i--; rewind(i) }
  function toast(text,glyph) { const n = el('div','t-toast'); if (glyph) n.append(icon(glyph)); n.append(el('span',null,text)); app.append(n); if (glyph) fx.sound('note'); setTimeout(() => n.classList.add('gone'),2300); setTimeout(() => n.remove(),2800) }
  function say(pair) {
    feedback.replaceChildren()
    if (!pair) return
    feedback.append(copy(pair)); if (!fx.calm()) feedback.animate([{opacity:0,transform:'translateY(6px)'},{opacity:1,transform:'none'}],{duration:180})
    const f = feedback.getBoundingClientRect(), s = story.getBoundingClientRect()
    if (f.bottom > s.bottom || f.top < s.top) feedback.scrollIntoView({block:'nearest',behavior:'instant'})
  }
  // ---------- the scene
  function mount() {
    app = $('app'); app.replaceChildren()
    hud = el('header','t-hud')
    const logo = el('button','t-logo'); logo.type = 'button'; logo.append(el('span',null,'Tareekh'),el('small')); logo.onclick = () => leave()
    const tools = [button('t-tool undo',u('undo'),undo,'undo'),button('t-tool t-book',u('diary'),() => diary(),'book'),button('t-tool t-mute',u('sound'),mute,'on'),button('t-tool',u('menu'),menu,'menu')]
    hud.append(logo,...tools)
    page = el('main','t-page'); page.tabIndex = -1
    sheet = el('dialog','t-sheet'); sheet.id = 'sheet'
    sheet.oncancel = e => { e.preventDefault(); shut() }
    sheet.onclick = e => { if (e.target !== sheet) return; const r = sheet.getBoundingClientRect(); if (e.clientX < r.left || e.clientY < r.top || e.clientX > r.right || e.clientY > r.bottom) shut() }
    app.append(page,hud,sheet)
  }
  function mute() { fx.unlock(); db.muted = !db.muted; fx.muted(db.muted); store(); const b = hud?.querySelector('.t-mute'); b?.replaceChildren(icon(db.muted ? 'off' : 'on')) }
  const parts = () => c.scenes.filter(s => s.part)
  const partNow = () => { for (let i = route.length-1; i >= 0; i--) { const s = c.map.get(route[i].id); if (s.part) return s } return parts()[0] }
  function timeline(v) {
    const list = el('ol','t-line'); list.style.setProperty('--n',c.line.length)
    c.line.forEach(([time,text],i) => { const li = el('li',i === v.at ? 'here' : i < v.at ? 'past' : ''); li.append(el('b',null,time),el('span',null,t(text))); list.append(li) })
    return list
  }
  // the soft colour behind a scene: the same picture, a few pixels wide, stretched. Costs nothing to draw.
  function glow(id) {
    const cv = el('canvas'), i = new Image(); cv.width = 40; cv.height = 40; const src = TK.asset('art',id)
    i.onload = () => { try { const g = cv.getContext('2d'); if ('filter' in g) g.filter = 'blur(3px) saturate(1.1)'; const w = Math.min(i.width,i.height); g.drawImage(i,(i.width-w)/2,(i.height-w)/2,w,w,-4,-4,48,48) } catch {} }
    if (src) i.src = src; return cv
  }
  // plays that do not depend on places in a photograph get a taller picture on phones
  const TALL = new Set(['confront','line','redact','tear','order','match','pick','link','sort','lock','listen','hold','beat'])
  function render(still = false) {
    if (sheet?.open) shut(false)
    cleanup()
    const state = now(), v = live(), changed = lastScene !== state.id+'@'+route.length
    const spots = (v.spots || []).filter(a => TK.open(state,a)), actions = (v.actions || []).filter(a => TK.open(state,a))
    const custom = v.play && !TK.kit[v.play.type]
    const made = TK.slot(c.n,v.id,v.art,!!v.spots?.length); if (made && !custom) v.art = made // a picture made for this scene, once it is there
    const gate = v.play && !['chat','call','bet','cover'].includes(v.play.type) && !state.part.started && !state.part.solved && (!window.TAREEKH_FAST || window.TAREEKH_GATE)
    const boxed = !v.part && !!(v.play && !['chat','call'].includes(v.play.type) || spots.length || typeof v.art === 'object' && v.art && !TK.visual.wide(v.art))
    hud.querySelector('small').textContent = String(c.n).padStart(2,'0')+' · '+partNow().part+'/'+parts().length
    hud.querySelector('.undo').disabled = route.length < 2
    hud.querySelector('.t-mute').replaceChildren(icon(db.muted ? 'off' : 'on'))
    page.className = 't-page '+(boxed ? 'framed' : 'cinema')+(v.part ? ' card' : '')+(v.end ? ' end' : '')+(v.play ? ' has-play' : '')+(['chat','call'].includes(v.play?.type) ? ' phone' : '')+(gate ? ' gate' : v.play && state.part.started ? ' playing' : '')+(v.ctx ? ' has-ctx' : '')
    if (boxed && v.play && (v.play.tall || TALL.has(v.play.type)) && v.play.tall !== false) page.classList.add('tall')
    page.dataset.scene = v.id; page.dataset.play = v.play?.type || ''; page.dataset.ch = String(c.n).padStart(2,'0'); app.dataset.ch = page.dataset.ch
    stage = el('section','t-stage'); const media = el('div','t-media'); frame = el('div','t-frame'); media.append(frame); stage.append(media)
    const wash = el('div','t-wash'); { const id = typeof v.art === 'string' ? v.art : v.art?.art; if (id) wash.append(glow(id)) }
    story = el('section','t-story'); const content = el('div','t-content')
    const meta = el('div','t-meta')
    if (v.part) { const m = TK.auto?.minutes?.[c.n]?.[v.part], q = TK.auto?.scored?.[c.n]?.[v.part] === 0 && c.n > 1; meta.append(el('strong',null,u('of').replace('##',parts().length).replace('#',v.part)),el('i'),el('span',null,t(v.jump))); if (m) content.dataset.min = u('about').replace('#',m)+(q ? ' · '+u('unscored').toLowerCase() : '') }
    else { if (v.time) meta.append(el('strong',null,v.time),el('small',null,clockWords(v.time)),el('i')); if (v.place) meta.append(el('span',null,t(v.place))) }
    const th = threat(v); if (th) (boxed ? stage : meta).append(th)
    const title = el('h1','t-title',t(v.title))
    if (v.end) content.append(el('div','t-finale',c.n === count() && count() > 1 ? u('lineend') : u('end')))
    content.append(meta,title)
    if (content.dataset.min) title.after(el('p','p-min',content.dataset.min))
    let lines
    if (v.part) { lines = copy(v.text); const q = el('div','t-ask'); q.append(el('small',null,u('ask')),el('p',null,t(v.ask))); content.append(timeline(v),lines,q) }
    else { lines = copy(v.text || [],new Set(),v.via); if (lines.childNodes.length) content.append(lines) }
    if (v.ctx) { const p = el('p','t-ctx'); words(p,t(v.ctx),new Set()); title.after(p) }
    if (v.src && !v.part) { const s = el('p','t-src'); s.append(icon('book'),el('span',null,t(v.src))); (content.querySelector('.t-ctx') || title).after(s) }
    if (v.reveal) content.append(opened(v.reveal,state))
    for (const x of v.reveals || []) if (state.flags['bet_'+x.key] != null && (!x.if || TK.test(x.if,state.flags))) content.append(opened(x,state))
    if (v.suspects) { const row = el('div','p-suspects'), mine = state.flags['bet_'+v.suspects.key]; for (const [id,out] of v.suspects.who) { const p = TK.person(c,id), x = el('span',(TK.test(out,state.flags) ? 'out' : '')+(mine === id ? ' mine' : '')); x.append(face(p),el('small',null,t(p.name).split(' ')[0])); row.append(x) } content.append(row) }
    if (v.ink && (!v.inkIf || TK.test(v.inkIf,state.flags))) { const n = TK.ink.view(v.ink); if (n) content.append(n) }
    { const n = TK.extra2?.margin(c.n,v.id,state.flags); if (n) content.append(n) }
    const goal = el('div','t-goal'); if (v.goal) goal.append(icon('goal'),el('span',null,t(v.goal))); goal.hidden = !v.goal
    const controls = el('div','t-controls'), choices = el('div','t-choices'), help = el('div','t-help')
    feedback = el('div','t-feedback'); feedback.setAttribute('aria-live','polite')
    content.append(goal,controls,feedback,choices,help); story.append(content)
    const more = el('div','t-scroll'); more.append(icon('more')); story.append(more)
    // after a puzzle: if the way forward is just out of sight, bring it in
    if (state.part.solved && !still && !v.end) setTimeout(() => { const over = story.scrollHeight-story.clientHeight; if (content.isConnected && over > 8 && over < 420) story.scrollTo({top:over,behavior:'smooth'}) },window.TAREEKH_FAST ? 0 : 1100)
    const cue = () => { more.hidden = story.scrollHeight-story.clientHeight-story.scrollTop < 26 }
    story.onscroll = cue; const watch = new ResizeObserver(cue); watch.observe(content); watch.observe(story); stops.push(() => watch.disconnect())
    page.replaceChildren(wash,stage,story)
    // picture
    if (!v.play || ['chat','call','bet'].includes(v.play.type) || custom && v.art && v.play.over) {
      const pic = TK.visual(v.art || c.cover?.art || 'poster',c,{move:!boxed}); frame.append(pic); stops.push(pic.stop)
    }
    if (gate) { const pic = TK.visual(made || preview(v),c,{move:true}); frame.append(pic); stops.push(pic.stop) }
    for (const a of spots) frame.append(spot(a))
    // sound and force
    if (changed && !still) {
      fx.mood(v.mood || 'quiet'); if (v.sfx) fx.sound(v.sfx); if (v.voice && TK.lang === 'hi') fx.voice(v.voice); else fx.voice(null)
      const at = stage, into = frame
      if (v.shake) setTimeout(() => at.isConnected && fx.shake(at),80)
      if (v.slam) setTimeout(() => at.isConnected && fx.slam(into,t(v.slam)),380)
    }
    lastScene = state.id+'@'+route.length
    // what the player can do
    const put = () => { for (const a of actions) if (!a.secret) choices.append(option(a,actions.length === 1 && !v.play)) }
    let ready = false
    const arrive = () => {
      if (ready) return
      ready = true; clearTimeout(revealTimer); content.classList.remove('coming'); content.querySelectorAll('.t-lines>p').forEach(p => p.classList.add('in'))
      cue(); if (v.timer && !v.play?.ownTimer) state.part.left != null || !db.timer ? countdown(v,state) : TK.meta.windup(v.timer.sec,() => { if (content.isConnected) countdown(v,state) })
    }
    page.classList.toggle('hushed',!!(v.hush || TK.auto?.scored?.[c.n]?.[partNow().part] === 0))
    if (v.rule || TK.more?.ruleAt?.[c.n+':'+v.id]) setTimeout(() => { const b = hud?.querySelector('.t-book'); if (b) { b.dataset.rule = TK.more.ruleAt[c.n+':'+v.id]; b.classList.remove('ruled'); void b.offsetWidth; b.classList.add('ruled') } },900)
    if (gate) { goal.classList.add('pre'); choices.append(...TK.meta.gate(v,state,opt => { state.part = {...state.part,started:true,...opt}; keep(); fx.sound('whoosh'); fx.buzz(14); render(true) })); lost(help) }
    else if (v.play) play(v,state,{controls,choices,goal,help,media,put,arrive})
    else { put(); if (v.end) finish(v,content,choices) }
    if (state.note.length) for (const id of state.note) { const e = TK.evidence(c,id); if (!e) continue; const b = el('button','t-acquired'); b.type = 'button'; b.append(icon('book'),el('span',null,t(e.title)),icon('next')); b.onclick = () => diary('clues',id); content.append(b) }
    if (state.say) say(state.say)
    // lines arrive one after another; a tap brings them all
    const ps = [...lines.children]
    if (ready || still || fx.calm() || window.TAREEKH_FAST || !gate && v.play && !['chat','call'].includes(v.play.type) || !ps.length && !v.ctx) arrive()
    else {
      content.classList.add('coming')
      let i = 0; const long = n => n.textContent.split(/\s+/).length, step = () => { if (!content.isConnected) return; if (i < ps.length) { ps[i].classList.add('in'); if (ps[i].classList.contains('t-say')) fx.sound('type'); i++; revealTimer = setTimeout(step,i < ps.length ? Math.min(2100,380+long(ps[i-1])*105) : 260) } else arrive() }
      const ctx = content.querySelector('.t-ctx'); revealTimer = setTimeout(step,ctx ? Math.min(2600,300+long(ctx)*85) : 170); page.onclick = e => { if (ready || e.target.closest('button')) return; clearTimeout(revealTimer); step() }
    }
    if (changed && !still && !window.TAREEKH_FAST) { const at = c.n+':'+v.id, w = TK.more.wall, b = w.blanks.find(x => x.from === at), k = w.strings.some(x => x.from === at); if ((b || k) && !db.wallSeen?.[at]) { (db.wallSeen ||= {})[at] = 1; setTimeout(() => page.isConnected && toast(t(b ? ['Deewar par ek khaali pin','A blank pin on the wall'] : ['Deewar par naya dhaaga bandh sakta hai','The wall has a new string to tie']),'book'),1600) } }
    if (!still) page.focus({preventScroll:true})
    keep(); TK.meta.belt(v,state)
    // have the next pictures ready before the player gets there
    const soon = setTimeout(() => { for (const a of [...actions,...spots,...v.win ? [v.win] : []].slice(0,6)) { if (!a.goto) continue; let n; try { n = TK.view(c,a.goto,state.flags) } catch { continue } for (const id of [typeof n?.art === 'string' ? n.art : n?.art?.art,n?.play?.art?.art || n?.play?.art]) { const src = typeof id === 'string' && TK.asset('art',id); if (src && !src.startsWith('data:')) new Image().src = src } } },700)
    stops.push(() => clearTimeout(soon))
  }
  // The picture behind the story before a puzzle opens
  function preview(v) {
    const p = v.play, pic = v.art || p.art || p.frames?.[0]?.art || p.a?.art || (p.type === 'confront' && TK.person(c,p.who)?.face ? {face:p.who} : null)
    if (pic) return pic
    for (let i = route.length-2; i >= 0; i--) { const w = TK.view(c,route[i].id,route[i].flags); if (typeof w.art === 'string' || w.art?.art) return w.art }
    return typeof c.cover === 'string' ? c.cover : c.cover?.art || 'poster'
  }
  function lost(help) { const b = el('button','t-text-btn'); b.type = 'button'; b.append(icon('people'),el('span',null,u('lostq'))); b.onclick = () => diary('case'); help.append(b) }
  function spot(a) {
    const b = el('button',a.secret ? 't-spot secret' : 't-spot'); b.type = 'button'; b.style.left = a.x+'%'; b.style.top = a.y+'%'; b.onclick = e => { e.stopPropagation(); act(a) }
    b.setAttribute('aria-label',t(a.label))
    if (!a.secret) { b.append(el('i'),el('span',null,t(a.label))); if (a.y > 66) b.classList.add('t-above'); if (a.x > 78) b.classList.add('t-lefty'); if (a.x < 22) b.classList.add('t-righty') }
    return b
  }
  function option(a,single) { const b = el('button','t-choice'+(single || a.primary ? ' main' : '')); b.type = 'button'; b.append(el('span',null,t(a.label))); b.onclick = () => act(a); return b }
  function countdown(v,state) {
    if (!db.timer || window.TAREEKH_FAST) return
    const box = el('div','t-clock'), bar = el('i'), num = el('b'); box.append(icon('time'),el('span',null,t(v.timer.say) || ''),num,bar); feedback.before(box)
    const more = v.timer.run && state.part.left == null ? Math.min(v.timer.sec,slot(c.n).clock?.[v.timer.run] || 0) : 0, sec60 = x => { const [h,m] = x.split(':'); return (+h*60+ +m)*60 }
    let left = (state.part.left ?? v.timer.sec+more)*10; const full = Math.max(left,(v.timer.sec+more)*10); let beat = 0; const till = v.timer.till ? sec60(v.timer.till) : 0, from = till ? sec60(v.time) : 0, face24 = () => { const s = Math.round(from+(till-from)*(1-Math.max(0,left)/full)); return [Math.floor(s/3600),Math.floor(s/60)%60,s%60].map(x => String(x).padStart(2,'0')).join(':') }; if (till) box.classList.add('wall')
    clockId = setInterval(() => {
      if (sheet.open || document.hidden || page.classList.contains('solved')) return
      if (['chat','call'].includes(v.play?.type) && !page.querySelector('.t-choices button')) return // the talk comes first
      left--; num.textContent = till ? face24() : Math.ceil(left/10); bar.style.transform = 'scaleX('+Math.max(0,left/full)+')'; box.classList.toggle('hot',left < 80)
      if (left < 80 && !v.timer.quiet && ++beat % 8 === 0) { fx.sound('heart'); fx.buzz(20) }
      if (left % 10 === 0) { state.part.left = left/10; keep() }
      if (left <= 0) { clearInterval(clockId); if (!v.timer.quiet) fx.sound('sting'); act({label:['Waqt nikal gaya','Time ran out'],...v.timer}) }
    },100)
  }
  // ---------- puzzles
  function play(v,state,{controls,choices,goal,help,media,put,arrive}) {
    const p = v.play, id = v.id, rec = () => slot(c.n).solved[id]
    let misses = state.part.misses || 0, over = false
    const save = data => { state.part = {...state.part,...data}; keep() }
    const finishPlay = extra => { if (state !== now() || !active) return; if (practice) { const ok = !misses, back = practice; practice = null; route = back; render(); TK.meta.practised(id,ok); return } TK.meta.after(v,state,() => { if (state === now() && active) act(v.win,extra) }) }
    let earned = null
    const learned = extra => {
      const a = v.win; over = true; stage.inert = true; page.classList.add('solved'); goal.hidden = help.hidden = true; say(null); clearInterval(clockId); app.querySelector('.t-clock')?.remove()
      const nextb = option({label:a.label || U.next},true); nextb.onclick = () => finishPlay(extra)
      const card = el('section','t-learn'), head = el('h2',null,t(a.head) || u('learned')); head.prepend(icon('check')); card.append(head,copy(a.learn))
      if (!a.quiet && rec()?.miss === 0 && !rec()?.hint) { const run = streak(), s = el('b','t-first',run > 1 ? u('run').replace('#',run) : u('first')); s.prepend(icon('star')); card.append(s) }
      if (earned) card.append(earned)
      controls.replaceChildren(card,nextb); choices.replaceChildren(); nextb.scrollIntoView({block:'nearest',behavior:'instant'})
    }
    const win = extra => {
      if (over || state !== now() || !active) return
      if (!v.win) { over = true; return }
      if (!['bet','chat','call'].includes(p.type) && !rec() && !practice) { earned = TK.meta.solve(v,state,{miss:misses,hint:state.part.hints || 0,perfect:state.part.perfect}); slot(c.n).solved[id] = {miss:misses+(state.part.earlier || 0),hint:state.part.hints || 0} }
      if (!v.win.learn) { over = true; fx.sound('note'); return setTimeout(() => finishPlay(extra),window.TAREEKH_FAST ? 0 : 320) }
      save({solved:extra || true}); if (!v.win.quiet) { fx.sound('win'); fx.buzz([14,40,22]) } learned(extra)
    }
    const api = {
      c,frame,media,controls,choices,data:p,scene:v,flags:state.flags,part:state.part,el,icon,t,u,copy,photo,face,button:(cls,label,hit,ic) => button(cls,Array.isArray(label) ? t(label) : label,hit,ic),
      say,save,win,sound:fx.sound,buzz:fx.buzz,shake:() => fx.shake(frame),slam:x => fx.slam(frame,t(x)),pulse:fx.pulse,visual:(s,o) => { const n = TK.visual(s,c,o); stops.push(n.stop); return n },paper:TK.paper,person:x => TK.person(c,x),evidence:x => TK.evidence(c,x),
      miss(pair,{quiet} = {}) { misses++; save({misses}); if (!quiet) { fx.sound('error'); fx.buzz([30,40,30]); fx.shake(controls) } if (pair) say(pair); if (!practice) TK.meta.miss(state,api) },
      near(hi,en) { const n = el('p','t-near',t([hi,en])); feedback.append(n) }, perfect() { state.part.perfect = true; keep(); fx.sound('coin'); fx.buzz([10,20,10,20,40]); const n = el('div','m-perfect','PERFECT'); frame.append(n); setTimeout(() => n.remove(),1300) }, scored:TK.meta.scored(v),
      secret(key) { if (!slot(c.n).secrets.includes(id+'/'+key)) { slot(c.n).secrets.push(id+'/'+key); toast(u('secret'),'star'); store(); TK.meta.secret() } },
      note(ids) { for (const x of TK.list(ids)) if (!state.note.includes(x)) state.note.push(x); keep() },
      raf(fn) { let r; const loop = x => { if (!frame.isConnected || over) return; if (!sheet.open && !document.hidden) fn(x); r = requestAnimationFrame(loop) }; r = requestAnimationFrame(loop); stops.push(() => cancelAnimationFrame(r)); return () => cancelAnimationFrame(r) },
      later(fn,ms) { const x = setTimeout(() => { if (frame.isConnected && !over) fn() },window.TAREEKH_FAST ? Math.min(ms,30) : ms); stops.push(() => clearTimeout(x)); return x },
      put,arrive,count(k,n) { state.flags[k] = n; keep() },ink:TK.ink,choose(i) { const a = (live().actions || []).filter(x => TK.open(state,x))[i]; if (a) { over = true; act(a) } },set(flags) { for (const f of TK.list(flags)) state.flags[f] = true; keep() },timerOn:db.timer && !window.TAREEKH_FAST,timeout() { if (over || state !== now() || !v.timer) return; over = true; fx.sound('sting'); act({label:['Waqt nikal gaya','Time ran out'],...v.timer}) },calm:fx.calm(),lang:TK.lang,fast:!!window.TAREEKH_FAST
    }
    const make = TK.kit[p.type] || TK.plays[p.type]
    let game
    if (!make) { controls.append(el('p','t-missing','[play: '+p.type+']')); const b = option(v.win ? {label:U.next} : actions[0],true); b.onclick = () => win(); controls.append(b); game = {solve:() => win()} }
    else game = make(api) || {}
    if (typeof game === 'function') game = {stop:game}
    if (game.stop) stops.push(game.stop)
    TK.playing = {solve:() => game.solve?.(),miss:() => api.miss(),tool:game.tool,type:p.type,scene:id}; TK.meta.enter(v,state,api)
    stops.push(() => { TK.playing = null })
    if (v.hints?.length) {
      let given = state.part.hints || 0
      const b = el('button','t-text-btn'); b.type = 'button'; const label = el('span'); b.append(icon('light'),label)
      const name = () => { label.textContent = given ? u('hint2') : u('hint') }
      b.onclick = () => { say(v.hints[Math.min(given,v.hints.length-1)]); given++; save({hints:given}); name() }
      name(); help.append(b); TK.meta.hint(b,state,given,run => { b.onclick = run })
    }
    if (state.part.started && !state.part.solved && (v.ctx || v.text?.length)) { const b = el('button','t-text-btn'); b.type = 'button'; b.append(icon('book'),el('span',null,u('storyagain'))); b.onclick = () => page.classList.toggle('reread') || true; help.append(b) }
    if (state.part.solved && v.win?.learn) learned(state.part.solved === true ? undefined : state.part.solved)
  }
  function streak() { let n = 0; for (const x of Object.values(slot(c.n).solved)) n = x.miss || x.hint ? 0 : n+1; return n }
  // ---------- sealed guesses
  function opened(r,state) {
    const guess = state.flags['bet_'+r.key], box = el('section','t-envelope')
    const p = guess && TK.person(c,guess), asked = c.scenes.flatMap(x => [x,...x.variants || []]).find(x => x.play?.type === 'bet' && x.play.key === r.key && x.play.options), right = TK.list(r.right).includes(guess)
    box.append(icon('seal'),el('small',null,u('bets')),el('b',null,guess ? (p ? t(p.name) : asked ? t(asked.play.options[+guess]) || guess : t(TK.auto?.envelopes.find(x => x.key === r.key)?.options?.[+guess]) || guess) : '—'),copy(guess ? right ? r.yes : r.no : r.none || r.no)); box.classList.add(right ? 'right' : 'wrong')
    const past = TK.extra2?.history(r.key); if (past) box.append(past)
    return box
  }
  // ---------- end of a chapter
  function score() {
    const s = slot(c.n), all = Object.values(s.solved), firsts = all.filter(x => !x.miss).length, clean = all.filter(x => !x.hint).length
    const total = c.scenes.filter(x => x.play && !['chat','call','bet'].includes(x.play.type) && route.some(r => r.id === x.id)).length || 1, top = Math.max(total,all.length)
    const secrets = s.secrets.length, max = Math.max(secrets,new Set(c.scenes.flatMap(x => [x,...x.variants || []].flatMap(z => [...z.spots || [],...z.play?.finds || []]).filter(z => z.secret).map((z,i) => x.id+'/'+t(z.label || z.name)))).size+c.scenes.reduce((n,x) => n+(x.play?.secrets || 0),0))
    const share = (firsts*2+clean)/(top*3)*.8+(max ? secrets/max : 1)*.2
    return {firsts,clean,total:top,secrets,max,rank:share > .85 ? 3 : share > .62 ? 2 : share > .38 ? 1 : 0}
  }
  function finish(v,content,choices) {
    const s = slot(c.n), r = score(), flags = now().flags
    s.done = true; s.best = Math.max(s.best ?? 0,r.rank)
    const carry = TK.carry(c,flags)
    for (const k of c.sets || []) delete db.flags[k]
    Object.assign(db.flags,carry); store()
    s.at = Date.now(); TK.extra2.night(c,flags,s)
    const led = TK.extra2.ledger(c,flags); if (led) content.insertBefore(led,choices)
    if (v.next) { const n = el('section','t-tomorrow'); n.append(el('small',null,c.n === count() ? '' : u('tomorrow')),el('p',null,t(v.next))); content.insertBefore(n,choices) }
    const has = (window.CHAPTERS || {})[c.n+1] || TK.chapters[c.n+1]
    if (has) { const b = option({label:U.nextday},true); b.onclick = () => begin(c.n+1); choices.append(b) }
    // everything about the player's own night comes after the way forward
    const after = el('section','p-after'); choices.after(after)
    for (const x of TK.extra2.after(c,flags,s,v)) if (x) after.append(x)
    after.append(el('h2','p-yours',u('yournight')))
    const card = el('section','t-rank'); const rank = U.ranks[r.rank]
    const badge = el('div','t-badge r'+r.rank); badge.append(el('small',null,u('rank')),el('b',null,t(rank)))
    const facts = el('ul'); for (const [n,m,label] of [[r.firsts,r.total,'firsts'],[r.clean,r.total,'nohint'],[r.secrets,r.max,'secrets']]) { const li = el('li'); li.append(el('b',null,n+'/'+m),el('span',null,u(label))); facts.append(li) }
    card.append(badge,facts); after.append(card)
    const end = el('i'); after.append(end); TK.meta.end(after,end,flags); end.remove()
    const {open} = caseNow(); if (open.length) { const box = el('section','t-open'); box.append(el('h2',null,u('stillopen')),questions(open.slice(0,4))); after.append(box) }
    const unseen = c.scenes.filter(x => !x.part && !route.some(z => z.id === x.id)).length
    if (unseen) { const p = el('p','t-roads'); p.append(el('b',null,String(unseen)+' '),u('roadsnote')); after.append(p) }
    const foot = el('div','t-choices')
    if (v.again) { const to = v.again.goto || v.again, at = route.findLastIndex(x => x.id === to); if (at >= 0) { const b = option({label:v.again.label || ['Us pal par wapas jao','Go back to that moment']}); b.onclick = () => rewind(at); foot.append(b) } }
    const again = option({label:U.again}); again.onclick = restart; const homeb = option({label:U.home}); homeb.onclick = () => leave()
    if (!has) choices.append(option({label:U.home},true)), choices.lastChild.onclick = () => leave()
    foot.append(homeb,again); after.append(foot)
  }
  // ---------- diary
  function caseNow() {
    const been = new Set(route.map(s => s.id)), asked = (c.questions || []).filter(q => been.has(q.from))
    return {solved:asked.filter(q => q.to && been.has(q.to)),open:asked.filter(q => !q.to || !been.has(q.to))}
  }
  function hereNow(v) { const ids = new Set(); for (const x of [...v.text || [],...(v.play?.lines || []).map(l => l.t || l)]) { const s = t(x); if (typeof s === 'string' && s.includes('|')) ids.add(TK.speaker(c,s.split('|')[0])?.id) } return [...ids].filter(id => id && id !== 'mysa' && !TK.person(c,id)?.generic) }
  function castList(ids) { const box = el('div','t-cast'); for (const id of ids) { const p = TK.person(c,id); if (!p) continue; const row = el('button','t-castrow'); row.type = 'button'; const x = el('span'); x.append(el('b',null,t(p.name)),el('small',null,t(p.about))); row.append(face(p),x); row.onclick = () => who(p); box.append(row) } return box }
  function questions(items,done) { const list = el('ul','t-questions'+(done ? ' done' : '')); for (const q of items) { const li = el('li'); li.append(done ? icon('check') : el('i',null,'?'),el('span',null,t(q.q))); if (done) li.lastChild.append(el('b',null,t(q.a))); list.append(li) } return list }
  const found = () => { const m = new Map(); for (const s of route) for (const id of s.note) { m.delete(id); m.set(id,TK.evidence(c,id)) } return [...m].filter(x => x[1]).reverse() }
  TK.found = found
  function panel(title) {
    const head = el('header','t-sheet-head'), body = el('div','t-sheet-body'); head.append(el('h2',null,title),button('t-tool',u('close'),() => shut(),'exit'))
    sheet.replaceChildren(head,body); sheet.setAttribute('aria-label',title)
    if (!sheet.open) { sheet.showModal(); suspended = [...page.querySelectorAll('video')].filter(v => !v.paused); suspended.forEach(v => v.pause()) }
    return body
  }
  function shut(resume = true) { sheet.close(); sheet.replaceChildren(); if (app.classList.contains('over')) unready(); if (resume) suspended?.forEach(v => v.play().catch(() => {})); suspended = null }
  const unready = () => { app.classList.remove('over'); app.hidden = true; home() }
  function who(p) {
    if (p.generic) return
    const body = panel(t(p.name)), card = el('div','t-who'); card.append(face(p,'big'),el('p',null,t(p.about))); body.append(card)
    const all = button('t-text-btn',u('everyone'),() => diary('people')); all.prepend(icon('people')); body.append(all)
  }
  function diary(tab = 'case',detail) {
    fx.sound('paper'); const items = found(), body = panel(u('diary')), tabs = el('nav','t-nav')
    for (const [id,name] of [['case',u('case')],['clues',u('clues')+' '+items.length],...(TK.extra2.wallOpen(c) ? [['wall',u('wall')]] : []),['people',u('people')],['story',u('story')]]) { const b = el('button','',name); b.type = 'button'; b.onclick = () => diary(id); if (id === tab) b.setAttribute('aria-current','page'); tabs.append(b) }
    body.before(tabs)
    if (detail) {
      const e = TK.evidence(c,detail), b = button('t-text-btn',u('clues'),() => diary('clues')); b.prepend(icon('back')); body.append(b,el('h3',null,t(e.title)))
      if (e.art) { const f = el('div','t-frame'); f.append(TK.visual(e.art,c)); body.append(f) } body.append(copy(e.text))
    } else if (tab === 'case') {
      const v = live(), {solved,open} = caseNow(); if (v.ctx) body.append(el('h3',null,u('nowwhat')),el('p','t-now',t(v.ctx))); { const here = hereNow(v); if (here.length) body.append(castList(here)) } if (v.goal) body.append(el('h3',null,u('todo')),el('p','t-now',t(v.goal))); { const rules = TK.extra2.rules(c); if (rules) body.append(rules) }
      body.append(el('h3',null,u('open')),open.length ? questions(open) : el('p','t-now',t(partNow().ask))); if (solved.length) body.append(el('h3',null,u('known')),questions(solved.reverse(),true))
    } else if (tab === 'clues') {
      if (!items.length) body.append(el('p',null,u('none')))
      for (const [id,e] of items) { const row = el('button','t-entry'); row.type = 'button'; const th = el('span','t-thumb'); const a = typeof e.art === 'string' ? e.art : e.art?.art; if (a) th.append(photo(a)); else if (e.art) { th.classList.add('live'); const v = TK.visual(e.art,c); th.append(v); v.stop?.() } else th.append(icon('book')); row.append(th,el('span',null,t(e.title)),icon('next')); row.onclick = () => diary('clues',id); body.append(row) }
    } else if (tab === 'wall') { body.classList.add('wide'); TK.extra2.wall(body,c)
    } else if (tab === 'people') {
      const met = new Set(['mysa']); for (const s of route) { const v = TK.view(c,s.id,s.flags); const text = [...v.text || [],...(v.play?.lines || []).map(l => l.t || l),v.goal].filter(Boolean).map(t).join('\n'); for (const m of namesIn(text)) met.add(m.who.id); for (const l of text.split('\n')) if (l.includes('|')) met.add(TK.speaker(c,l.split('|')[0])?.id) }
      for (const id of met) { const p = id && TK.person(c,id); if (!p || p.generic) continue; const row = el('div','t-person'), about = el('div'); about.append(el('strong',null,t(p.name)),el('p',null,t(p.about))); row.append(face(p),about); body.append(row) }
    } else {
      let prev; route.forEach((s,i) => {
        const v = TK.view(c,s.id,s.flags); if (s.choice && i) { const from = TK.view(c,route[i-1].id,route[i-1].flags), a = [...from.actions || [],...from.spots || [],...from.win ? [from.win] : []].find(x => TK.key(x) === s.choice); body.append(el('p','t-decision','› '+(a ? t(a.label) : s.choice))) }
        if (prev !== v.id) { const h = el('article','t-log'); h.append(el('div','t-meta',[v.time,t(v.place) || (v.part ? u('part')+' '+v.part : '')].filter(Boolean).join('  /  ')),el('h3',null,t(v.title)),copy(v.text || [])); if (route[i+1] && (v.part || v.play || (v.actions || []).length > 1 || v.spots)) { const b = button('t-text-btn',u('back'),() => jumpBack(i)); b.prepend(icon('undo')); h.append(b) } body.append(h) }
        prev = v.id
      }); body.scrollTop = body.scrollHeight
    }
  }
  function jumpBack(i) { const body = panel(u('backq')); body.append(el('p',null,u('lose'))); const y = option({label:U.yes},true); y.onclick = () => rewind(i); const no = option({label:U.no}); no.onclick = () => diary('story'); body.append(y,no) }
  function restart() { const body = panel(u('again')); body.append(el('p',null,u('lose'))); const y = option({label:U.yes},true); y.onclick = () => { slot(c.n).route = null; slot(c.n).solved = {}; slot(c.n).secrets = []; shut(false); start(c.n) }; const no = option({label:U.no}); no.onclick = () => shut(); body.append(y,no) }
  function menu() {
    const body = panel(u('menu'))
    const add = (glyph,text,hit) => { const b = el('button','t-choice'); b.type = 'button'; b.append(icon(glyph),el('span',null,text)); b.onclick = hit; body.append(b) }
    add('play',u('keep'),() => shut()); add('book',u('lang'),() => language(TK.lang === 'en' ? 'hi' : 'en')); add('time',u('clock')+': '+u(db.timer ? 'on2' : 'off2'),() => { db.timer = !db.timer; store(); if (!db.timer) { clearInterval(clockId); app.querySelector('.t-clock')?.remove() } menu() })
    add('undo',u('again'),restart); add('home',u('home'),() => leave())
    body.append(el('h3',null,u('how'))); for (const x of u('howto').split('\n')) body.append(el('p','t-how',x)); body.append(el('p','t-save-status',u('saved')))
  }
  // ---------- moving between chapters
  function language(l) { TK.lang = db.lang = l; store(); document.documentElement.lang = l === 'en' ? 'en' : 'hi-Latn'; nameTest = null; if (active) { mount(); render(true) } else home() }
  TK.language = language
  const got = new Set(), broken = new Set()
  function load(n) {
    if (TK.chapters[n] && !broken.has(n)) return Promise.resolve(TK.chapters[n])
    const files = (window.CHAPTERS?.[n]?.files || []).filter(f => !got.has(f)); broken.add(n)
    return Promise.all(files.map(f => new Promise((yes,no) => {
      const ok = () => { got.add(f); yes() }
      if (f.endsWith('.css')) { const l = document.createElement('link'); l.rel = 'stylesheet'; l.href = f; l.onload = l.onerror = ok; document.head.append(l); return }
      const s = document.createElement('script'); s.async = false; s.src = f; s.onload = ok; s.onerror = () => { s.remove(); no() }; document.head.append(s)
    }))).then(() => { broken.delete(n); return TK.chapters[n] })
  }
  async function begin(n,force) {
    fx.unlock(); if (!app) mount()
    const missing = Array.from({length:n-1},(_,i) => i+1).filter(i => !db.ch[i]?.done), fresh = !db.ch[n]?.route
    let ch; const wait = el('div','t-loading'); wait.append(el('i'),el('span',null,t(['Chapter khul raha hai…','Opening the chapter…']))); const slow = setTimeout(() => document.body.append(wait),250)
    try { ch = await load(n) } catch {}
    clearTimeout(slow)
    if (!ch) { document.body.append(wait); wait.classList.add('bad'); wait.replaceChildren(el('span',null,t(['Network kamzor hai. Chapter nahi khula.','The network is weak. The chapter didn’t open.']))); const again = el('button','t-choice main',t(['Phir se','Try again'])); again.type = 'button'; again.onclick = () => { wait.remove(); begin(n,force) }; wait.append(again); return }
    wait.remove()
    if (n > 1 && missing.length && fresh && !force && !TK.info(n).open) return catchUp(ch)
    start(n)
  }
  TK.go = begin
  function catchUp(ch) {
    c = ch; mount(); hideFront(); active = false; const body = panel(u('recap')); body.append(el('p',null,u('jumpnote'))); const l = el('ul','t-recap'); for (const x of ch.recap) l.append(el('li',null,t(x))); body.append(l)
    const go = option({label:U.jumpin},true); go.onclick = () => { shut(false); start(ch.n) }; const no = option({label:U.home}); no.onclick = () => leave(); body.append(go,no); sheet.oncancel = e => { e.preventDefault(); leave() }
  }
  // Every chapter opens with the story so far, today, and who is in it
  function opening(n,then) {
    const o = TK.info(n).open; if (!o || window.TAREEKH_FAST && !window.TAREEKH_GATE) return then()
    const f = {...c.defaults,...db.flags}, ok = x => typeof x[2] === 'undefined' || TK.test(x[2],f)
    cleanup(); active = false; page.className = 't-page opening'; page.dataset.scene = 'opening'; page.dataset.play = ''; page.dataset.ch = String(n).padStart(2,'0'); app.dataset.ch = page.dataset.ch
    hud.querySelector('small').textContent = String(n).padStart(2,'0'); hud.querySelector('.undo').disabled = true
    TK.extra2.cards({n,c,o,ok,f,page,words,castList,theList,option,then:() => { active = true; fx.sound('whoosh'); then() }})
  }
  const hideFront = () => { $('front').hidden = true; $('theatre').hidden = true; app.hidden = false }
  function start(n) {
    c = TK.chapters[n]; mount(); hideFront(); active = true; lastScene = null; db.last = n
    const s = slot(n); let r = Array.isArray(s.route) ? known(unpack(s.route.filter(Boolean)),c) : null
    if (!Array.isArray(r) || !r.length || r.some(x => !x || !c.map.has(x.id) || !x.flags || !Array.isArray(x.used))) r = null
    if (r && c.map.get(r.at(-1).id).end) { s.solved = {}; s.secrets = []; r = null }
    const fresh = !r; if (!r) { r = [TK.start(c,db.flags,n => !!db.ch[n]?.done)]; s.solved = {}; s.secrets = [] }
    route = r.map(x => ({note:[],part:{},...x})); fx.muted(db.muted); TK.meta.chapter(n,fresh); fresh ? (s.opened = 0, s.clock = {}, c.scenes[0].part ? (s.opened = 1, opening(n,() => render())) : render()) : render()
  }
  async function revisit(n,id) {
    const ch = await load(n).catch(() => null), s = slot(n), r = ch && Array.isArray(s.route) ? known(unpack(s.route.filter(Boolean)),ch) : null, at = r ? r.findLastIndex(x => x.id === id) : -1; if (!ch || at < 0) return begin(n)
    if (sheet?.open) shut(false); c = ch; mount(); hideFront(); active = true; lastScene = null; db.last = n; route = r.slice(0,at+1).map(x => ({note:[],part:{},...x})); { const b = route[at]; if (b.part?.solved || b.part?.started) b.part = {} } TK.meta.chapter(n,false); if (s.run) s.run.closed = false; fx.muted(db.muted); render()
  }
  function leave() { if (practice) { route = practice; practice = null } cleanup(); if (sheet?.open) shut(false); active = false; fx.mood(''); app.hidden = true; $('front').hidden = false; home() }
  // ---------- home
  function home() {
    document.documentElement.lang = TK.lang === 'en' ? 'en' : 'hi-Latn'
    const f = $('front'), all = window.CHAPTERS || {}, last = db.last || 1, any = Object.values(db.ch).some(x => x.route || x.done)
    f.replaceChildren(); const bg = el('div','f-bg'); bg.append(photo('poster','f-poster')); f.append(bg); fx.weather(bg,'rain')
    const top = el('div','f-top'); top.append(el('span','f-where','MUMBAI · FEB–MAR 2028')); const lang = el('button','f-lang'); lang.type = 'button'; for (const [k,x] of [['hi','Hinglish'],['en','English']]) lang.append(el('b',TK.lang === k ? 'on' : '',x)); lang.onclick = () => language(TK.lang === 'en' ? 'hi' : 'en'); const m = button('f-round',u('sound'),() => { mute(); m.replaceChildren(icon(db.muted ? 'off' : 'on')) },db.muted ? 'off' : 'on'); top.append(lang,m)
    const mid = el('div','f-mid'); mid.append(el('h1',null,'Tareekh'),el('p',null,t(['Chhe naam. Chhe tareekhein. Aakhri naam tumhara hai.','Six names. Six dates. The last one is yours.'])))
    const row = el('div','f-row'); const n = any ? (db.ch[last]?.done && all[last+1] ? last+1 : last) : 1
    const go = el('button','f-go'); go.type = 'button'; go.append(icon('play'),el('span',null,any ? u('go')+' · '+u('chapter')+' '+n : u('start'))); go.onclick = () => { fx.unlock(); begin(n) }; row.append(go)
    if (TK.asset('movies','portrait')) { const fb = el('button','f-film'); fb.type = 'button'; fb.append(icon('eye'),el('span',null,u('film'))); fb.onclick = () => film(() => { $('front').hidden = false; home() }); row.append(fb) }
    mid.append(row); f.append(top,mid)
    const extra = TK.meta.home(f); if (extra) f.append(extra)
    f.append(TK.extra2.calendar(n)); { const x = TK.extra2.second(); if (x) f.append(x) }
    const cal = el('div','f-cal'); cal.append(el('h2',null,u('pick'))); const grid = el('div','f-grid')
    for (const [k,ch] of Object.entries(all)) {
      const s = db.ch[k] || {}, b = el('button','f-day'+(s.done ? ' done' : '')+(+k === n ? ' now' : '')); b.type = 'button'
      const d = el('span','f-date'); d.append(el('b',null,ch.day),el('small',null,ch.month)); const pic = photo(ch.cover,'f-thumb'); const text = el('span','f-text'); text.append(el('small',null,u('chapter')+' '+k),el('strong',null,t(ch.title)),el('em',null,t(ch.hook)))
      b.append(pic,d,text); if (s.done) { const st = el('span','f-stars'); for (let i=0;i<3;i++) { const x = icon('star'); if (i < (s.stars || 0)) x.classList.add('on'); st.append(x) } b.append(st) } b.onclick = () => begin(+k); grid.append(b)
    }
    cal.append(grid); f.append(cal)
  }
  // The page with six names, as it stands tonight.
  function theList(small) {
    const g = db.flags, d = n => db.ch[n]?.done
    const rows = [
      ['Daksh Raizada','22 Feb',d(1) && ['Chala gaya','Gone']],
      ['Kunal Sethi','25 Feb',d(4) && (g.KUNAL_WROTE ? ['Khud likh diya','Wrote it himself'] : g.KUNAL_HURT ? ['Aspataal mein','In hospital'] : ['Bach gaya','Still alive'])],
      ['Lata Pawar','29 Feb',d(5) && ['Begunaah','Innocent']],
      ['Narmada Salunke','4 Mar',d(10) && ['Nahi bachi','Gone']],
      ['Ratan Bhatia','9 Mar',d(15) && ['Page band','Page closed']],
      ['Mysa Sahay','9 Mar',d(15) && ['Page band','Page closed']]
    ]
    const box = el('section','f-list'+(small ? ' small' : '')), paper = el('div','f-page'); paper.append(el('h2',null,t(['~Khata ki list','~Khata’s list'])))
    for (const [name,date,state] of rows) { const r = el('p',state ? 'gone' : name.startsWith('Mysa') ? 'you' : ''); r.append(el('b',null,date),el('span',null,name),el('em',null,state ? t(state) : name.startsWith('Mysa') ? t(['tum','you']) : '')); paper.append(r) }
    box.append(paper); return box
  }
  function film(then) {
    const box = $('theatre'), v = $('film'), skip = $('skip'); $('front').hidden = true; box.hidden = false; skip.textContent = u('skip'); fx.mood('')
    v.src = innerHeight > innerWidth ? innerWidth < 500 && TK.asset('movies','portrait540') || TK.asset('movies','portrait') : TK.asset('movies','prologue'); v.muted = db.muted; let over = false
    const end = () => { if (over) return; over = true; v.pause(); v.removeAttribute('src'); v.load(); box.hidden = true; then() }
    skip.onclick = end; v.onended = end; v.onerror = () => { if (!over && v.src) end() }; v.play().catch(() => { v.controls = true })
  }
  document.addEventListener('keydown',e => {
    if (!active || e.altKey || e.ctrlKey || e.metaKey || e.target.matches('input,textarea')) return
    const k = e.key.toLowerCase()
    if (k === 'm') mute(); if (sheet.open) return
    if (k === 'd') diary(); if (k === 'escape') { e.preventDefault(); menu() } if (k === 'backspace') undo()
    if (k === 'enter' && !e.target.closest('button')) { const one = story.querySelector('.t-choice.main'); if (one) { e.preventDefault(); one.click() } }
  })
  TK.home = home
  TK.host = {get db() { return db },slot,store,toast:(x,g) => app && !app.hidden && toast(x,g),panel,shut,option,say,home,U,get c() { return c },get route() { return route },get page() { return page },get app() { return app },get sheet() { return sheet },live:() => live(),revisit,rewindTo:id => { const at = route.findLastIndex(x => x.id === id); if (at >= 0) { shut?.call && sheet.open && shut(false); rewind(at) } },begin,diary,words,get now() { return route.length ? now() : null },keep,leave:() => leave(),ready() { if (!app) { c ||= Object.values(TK.chapters)[0]; mount() } $('app').hidden = false; app.classList.add('over') },unready:() => unready(),
    retry(mode) { const s = now(); s.part = {started:true,mode,earlier:(s.part.earlier || 0)+(s.part.misses || 0),hints:s.part.hints}; keep(); render(true) },
    practice(x) { practice = route; route = [{...x,part:{started:true,mode:'safe'},note:[],say:null}]; lastScene = null; render() }}
  TK.debug = {at(state,before) { if (!c || !active) return; route = [...before || [],{note:[],part:{},used:[],...state}].map(x => ({...x})); lastScene = null; render() },get route() { return route },get chapter() { return c },start,live:() => live(),db:() => db,moves:() => TK.moves(c,now())}
  TK.boot = () => { if (window.TAREEKH_FAST) document.documentElement.classList.add('fast'); fx.muted(db.muted); home() }
})()
