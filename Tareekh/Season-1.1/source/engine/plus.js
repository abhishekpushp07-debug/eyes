// The season around the chapters: opening cards, the ledger, envelopes, roads, the calendar, the wall, the card to share, the second reading.
// Data comes from ledger.js, more.js and auto.js. Nothing here changes the rules of the story.
;(() => {
  'use strict'
  const TK = TAREEKH, {el,icon,button,face,photo,t,fx} = TK, T = (hi,en) => t([hi,en]), H = () => TK.host, M = TK.more, X = TK.extra2 = {}
  const db = () => H().db, done = n => !!db().ch[n]?.done, MON = {Feb:2,March:3,Mar:3}, dayOf = n => (window.CHAPTERS || {})[n]
  const split = x => { const [n,s] = x.split(':'); return [+n,s] }
  // has the player been at this scene, in this chapter or in one they finished?
  const been = at => { const [n,id] = split(at), c = H().c; if (c && c.n === n && H().route.some(x => x.id === id)) return true; return done(n) && (!c || c.n !== n) || done(n) && n < (c?.n || 99) }
  const choice = (hi,en,hit,main) => { const b = H().option({label:[hi,en]},main); b.onclick = hit; return b }
  const small = (ic,hi,en,hit) => { const b = el('button','t-text-btn'); b.type = 'button'; b.append(icon(ic),el('span',null,T(hi,en))); b.onclick = hit; return b }
  const nameOf = (e,v) => e.who ? t(TK.person(H().c,v)?.name || v) : t(e.options?.[+v] || v)

  // ---------- the story so far, as cards
  X.cards = ({n,c,o,ok,f,page,words,castList,theList,option,then}) => {
    const art = M.cards[n] || [], ago = o.ago.filter(ok), today = o.today.filter(ok), cover = typeof c.cover === 'string' ? c.cover : c.cover?.art || 'poster', prev = db().ch[n-1], fresh = n > 1 && prev?.at && Date.now()-prev.at < 3600e3
    const led = n > 1 ? TK.wrote({name:'led',from:n-1,to:n-1},f)[0] : null, yours = led ? [{own:true,head:['~Khata ne tumhare baare mein likha','~Khata wrote about you'],x:TK.fill(led,f),pic:'P01f0'}] : []
    const past = ago.map((x,i) => ({x,pic:art[i % Math.max(1,art.length-1)] || cover,head:n === 1 ? ['Tum kaun ho','Who you are'] : ['Ab tak','So far']})), now = {today:true,x:today,pic:art.at(-1) || cover,head:['Aaj','Today']}
    let list = fresh ? [...yours,now] : [...past,...yours,now], i = 0
    const box = el('section','p-cards'), pics = el('div','p-pics'), dots = el('div','p-dots'), body = el('div','p-card'), dock = el('div','o-go'); page.replaceChildren(pics,box); box.append(dots,body,dock); fx.mood('quiet')
    const go = option({label:H().U.cards3},true); go.onclick = e => { e.stopPropagation(); if (i < list.length-1) return show(i+1); page.onclick = null; then() }; dock.append(go)
    page.onclick = e => { if (!e.target.closest('button') && i < list.length-1) show(i+1) }
    function show(k) {
      i = k; const x = list[i]; const p = photo(x.pic); p.className = 'p-pic'; pics.append(p); while (pics.children.length > 2) pics.firstChild.remove(); if (!fx.calm()) p.animate([{opacity:0,transform:'scale(1.06)'},{opacity:1,transform:'scale(1)'}],{duration:520,easing:'ease-out'})
      dots.replaceChildren(...list.map((_,j) => el('i',j <= i ? 'on' : ''))); body.replaceChildren(); body.className = 'p-card'+(x.own ? ' own' : '')+(x.today ? ' today' : '')
      if (!i || x.today) body.append(el('div','o-date',t(c.date)+(x.today ? ' · '+t(H().U.chapter)+' '+n : ''))); if (x.today) body.append(el('h1','t-title',t(c.title))); else body.append(el('small','m-over',t(x.head)))
      for (const y of x.today ? x.x : [x.x]) { const q = el('p'); words(q,t(y),new Set()); body.append(q) }
      if (x.today) { const more = el('div','p-more'); if (fresh) { const b = small('book','Ab tak ki kahani padho','Read the story so far',() => { list = [...past,...yours,now]; show(0) }); more.append(b) } if (o.cast) { const b = small('people','Aaj ke log','Who’s who today',() => { b.remove(); const cl = castList(o.cast); body.append(cl); cl.scrollIntoView({block:'nearest'}) }); more.append(b) } if (more.childNodes.length) body.append(more) }
      go.firstChild.textContent = t(i < list.length-1 ? H().U.cards3 : H().U.begin); fx.sound('paper'); if (!fx.calm()) body.animate([{opacity:0,transform:'translateY(14px)'},{opacity:1,transform:'none'}],{duration:320})
    }
    show(0)
  }

  // ---------- a warm little tune that plays in every break and nowhere else
  let tune; X.tea = on => { clearInterval(tune); tune = null; if (!on) return; const notes = [0,4,7,9,12,9,7,4], base = 220; let k = 0; const play = () => fx.pluck?.(base*2**(notes[k++ % notes.length]/12)); play(); tune = setInterval(play,620) }

  // ---------- 23:40. What ~Khata writes down about this player tonight
  X.ledger = (c,flags) => {
    const page = TK.books.led?.[c.n], ids = TK.ledger(c.n,flags); if (!page || !ids.length) return null
    const box = el('section','p-ledger'), lies = ids.filter(i => page[i].lie).length; box.append(el('small',null,'~Khata · 23:40'),el('b',null,t(c.date).replace(/^[^,]*, */,'')))
    for (const i of ids.slice(0,3)) box.append(el('p',page[i].lie ? 'lie' : '',t(TK.fill(page[i].line,flags)))); box.append(el('em',null,(lies ? T('Jhooth: '+lies+'. ','Lies: '+lies+'. ') : '')+T('Darj.','Recorded.'))); return box
  }
  // what the season keeps about tonight: which road, which envelope, what was pinned
  X.night = (c,flags,s) => { const d = M.doors[c.n]; if (d) { s.roads ||= {}; d.doors.forEach((x,i) => { if (TK.test(x.if,flags)) s.roads[i] = 1 }) } for (const e of TK.auto.envelopes) if (e.n === c.n && flags['bet_'+e.key] != null) { const log = (db().env ||= {})[e.key] ||= []; if (!log.length || log[0].n === c.n && log.length === 1) log[0] = {n:c.n,v:flags['bet_'+e.key]} } }

  // ---------- sealed guesses
  const when = n => { const d = dayOf(n); return d ? d.day+' '+d.month : 'C'+n }
  X.history = key => { const log = db().env?.[key], e = TK.auto.envelopes.find(x => x.key === key); if (!log?.length || !e || log[0].n === H().c?.n && log.length < 2) return null; const p = el('p','p-stamps'); log.forEach((x,i) => p.append(el('span',null,(i ? T('badla ','changed ') : T('band kiya ','sealed '))+when(x.n)+' · '+nameOf(e,x.v)))); return p }
  X.envelopes = (c,flags) => {
    const open = TK.auto.envelopes.filter(e => e.n <= c.n && flags['bet_'+e.key] != null && e.opens.length && !e.opens.some(o => { const [n,id] = split(o); return n < c.n || n === c.n && H().route.some(x => x.id === id) })); if (!open.length) return null
    const box = el('section','p-envs'); box.append(el('h2',null,T('Band lifaafe','Sealed envelopes')))
    for (const e of open) { const row = el('div','p-env'), v = flags['bet_'+e.key], x = el('div'); row.append(icon('seal')); x.append(el('small',null,when(e.n)),el('b',null,t(e.ask)),el('span','p-guess',T('Tumne likha: ','You wrote: ')+nameOf(e,v))); const h = X.history(e.key); if (h && db().env[e.key].length > 1) x.append(h); row.append(x); box.append(row)
      if (M.rethink[e.key]?.includes(c.n)) { const b = small('seal','Naam badalna hai?','Change the name?',() => { b.remove(); const r = el('div','p-faces'); for (const id of e.who || []) { const p = TK.person(c,id); if (!p) continue; const f = el('button',id === v ? 'on' : ''); f.type = 'button'; f.append(face(p),el('span',null,t(p.name))); f.onclick = () => { const log = (db().env ||= {})[e.key] ||= []; if (log.at(-1)?.v !== id) { const l = log.findIndex(z => z.n === c.n && z !== log[0]); if (l > 0) log[l].v = id; else log.push({n:c.n,v:id}) } H().now.flags['bet_'+e.key] = id; db().flags['bet_'+e.key] = id; H().keep(); H().store(); fx.sound('slam'); fx.buzz([20,30,40]); box.replaceWith(X.envelopes(c,H().now.flags)) }; r.append(f) } x.append(r) }); x.append(b) } }
    return box
  }

  // ---------- roads not taken
  X.doors = (c,flags,s) => {
    const d = M.doors[c.n]; if (!d) return null; const seen = s.roads || {}, here = d.doors.findIndex(x => TK.test(x.if,flags)), total = d.doors.length, open = Object.keys(seen).length
    const box = el('section','p-doors'); box.append(el('h2',null,d.room ? T('Us kamre mein saat jagah thi','There were seven places in that room') : T('Is raat ke '+total+' raaste','This night had '+total+' roads')))
    const back = () => { const [n,id] = d.back.includes(':') ? split(d.back) : [c.n,d.back]; n === c.n ? H().rewindTo(id) : H().revisit(n,id) }, say = el('p','p-doorsay',here >= 0 ? t(d.doors[here].t) : '')
    const tap = i => { fx.sound(seen[i] ? 'click' : 'door'); say.replaceChildren(t(seen[i] ? d.doors[i].t : d.doors[i].q)); if (!seen[i]) { const b = choice('Us pal par wapas jao','Go back to that moment',back); b.classList.add('p-back'); say.append(b) } all.forEach((z,k) => z.setAttribute('aria-pressed',String(k === i))) }
    let all; if (d.room) { const plan = el('div','p-room'); plan.innerHTML = '<svg viewBox="0 0 100 100" aria-hidden="true"><path d="M8 6H92V94H58M42 94H8Z"/><path d="M20 14H80V30H20Z"/><path d="M18 46H82M18 56H82M18 66H82M18 76H82" class="rows"/><path d="M42 94H58" class="door"/></svg>'; all = d.doors.map((x,i) => { const b = el('button','p-ring'+(seen[i] ? ' lit' : '')+(i === here ? ' here' : '')); b.type = 'button'; b.style.left = M.room[i][0]+'%'; b.style.top = M.room[i][1]+'%'; b.setAttribute('aria-label',t(seen[i] ? x.t : x.q)); b.onclick = () => tap(i); plan.append(b); return b }); box.append(plan) }
    else { const row = el('div','p-doorrow'); all = d.doors.map((x,i) => { const b = el('button','p-door'+(seen[i] ? ' open' : '')+(i === here ? ' here' : '')); b.type = 'button'; b.append(el('i'),el('span',null,seen[i] ? t(x.t) : '?')); b.onclick = () => tap(i); row.append(b); return b }); box.append(row) }
    box.append(say,el('p','m-note',open+' / '+total+' '+T('dekhe','seen'))); return box
  }
  X.after = (c,flags,s) => [X.envelopes(c,flags),X.doors(c,flags,s),X.share(c,flags,s)]

  // ---------- something to show a friend, with nothing given away
  const drawCard = (c,flags,s) => {
    const W = 1080, HH = 1350, cv = el('canvas'), g = cv.getContext('2d'); cv.width = W; cv.height = HH; const bg = g.createRadialGradient(W/2,480,60,W/2,600,900); bg.addColorStop(0,'#3a1711'); bg.addColorStop(1,'#0b0c0d'); g.fillStyle = bg; g.fillRect(0,0,W,HH)
    const n = c.n, date = t(c.date).replace(/^[^,]*, */,''), gold = '#efbd72', paper = '#f0e2c2', text = (x,y,size,col = '#fff2dd',f = 'Title,serif') => { g.fillStyle = col; g.font = size+'px '+f; g.textAlign = 'center'; const w = x.split(' '); let l = '', yy = y; for (const q of w) { if (g.measureText(l+q).width > W-190 && l) { g.fillText(l.trim(),W/2,yy); l = ''; yy += size*1.25 } l += q+' ' } g.fillText(l.trim(),W/2,yy); return yy }
    text('Tareekh',150,84,gold); text(date,230,40,'#d9c7a8','Reader,sans-serif')
    const env = (y,open) => { g.save(); g.translate(W/2,y); g.rotate(-.03); g.shadowColor = '#000a'; g.shadowBlur = 40; g.fillStyle = paper; g.fillRect(-300,-190,600,380); g.shadowBlur = 0; g.strokeStyle = '#b79f73'; g.lineWidth = 5; g.beginPath(); g.moveTo(-300,-190); g.lineTo(0,open ? -330 : 40); g.lineTo(300,-190); g.stroke(); if (!open) { g.fillStyle = '#9a3323'; g.beginPath(); g.arc(0,30,52,0,7); g.fill(); g.fillStyle = '#e8b9a9'; g.font = '56px Title,serif'; g.textAlign = 'center'; g.fillText('?',0,50) } g.restore() }
    const doors = (k,open) => { for (let i=0;i<k;i++) { const x = W/2+(i-(k-1)/2)*(k > 4 ? 130 : 240), w = k > 4 ? 90 : 170, h = k > 4 ? 200 : 340; g.fillStyle = open[i] ? '#ffcf86' : '#1b1512'; g.strokeStyle = gold; g.lineWidth = 6; g.fillRect(x-w/2,640-h/2,w,h); g.strokeRect(x-w/2,640-h/2,w,h); if (!open[i]) { g.fillStyle = gold; g.beginPath(); g.arc(x+w/2-20,640,7,0,7); g.fill() } } }
    let say
    if (M.doors[n] && n !== 11) { const k = M.doors[n].doors.length; doors(k,Array.from({length:k},(_,i) => !!s.roads?.[i])); say = n === 15 ? T('Saat jagah. Maine kahaan khadi hui, nahi bataungi.','Seven places to stand. I’m not saying which was mine.') : n === 7 ? T('Chaar saal mein ek baar aane waali tareekh.','A date that comes once in four years.') : T('Is raat ke teen darwaaze the. Ek khula.','This night had three doors. One is open.') }
    else if (n === 8) { g.strokeStyle = gold; g.lineWidth = 10; g.lineCap = 'round'; g.beginPath(); for (const [a,b,x,y] of [[-110,-170,-90,180],[110,-170,90,180],[-105,-60,105,-60],[-100,10,150,60],[-100,10,-150,190],[150,60,150,190],[-108,-120,108,-120]]) { g.moveTo(W/2+a,640+b); g.lineTo(W/2+x,640+y) } g.stroke(); say = T('9 March. Ek kursi rakhi hui hai.','9 March. A chair is being kept.') }
    else if (n === 12) { const right = TK.list(H().c.map.get('end')?.reveal?.right).includes(flags.bet_c1_who); env(660,true); g.fillStyle = right ? '#7fc08a' : '#d0705e'; g.font = '190px Title,serif'; g.textAlign = 'center'; g.fillText(right ? '✓' : '✗',W/2,740); say = T('22 February ko band kiya tha. Aaj khula.','Sealed on 22 February. Opened today.') }
    else if (n === 14) { for (let i=2;i>=0;i--) { g.save(); g.translate(W/2+(i-1)*70,640+i*26); g.rotate((i-1)*.09); g.shadowColor = '#000a'; g.shadowBlur = 26; g.fillStyle = i ? '#d9c9a4' : paper; g.fillRect(-190,-240,380,480); g.restore() } say = T('9 March · 20:00 · Maine chun liya hai.','9 March · 20:00 · I have chosen.') }
    else { env(660,false); say = T('Mujhe pata hai kisne kiya. Lifaafa band hai.','I know who did it. It’s sealed.') }
    text(say,1010,56); text(T('Chhe naam. Chhe tareekhein.','Six names. Six dates.'),1230,36,'#bda98a','Reader,sans-serif'); return cv
  }
  // The finished wall with every name left blank
  const drawWall = () => {
    const W = 1080, HH = 1350, cv = el('canvas'), g = cv.getContext('2d'); cv.width = W; cv.height = HH; g.fillStyle = '#1a120d'; g.fillRect(0,0,W,HH); const q = g.createRadialGradient(W/2,520,80,W/2,620,900); q.addColorStop(0,'#5a3a22'); q.addColorStop(1,'#150d09'); g.fillStyle = q; g.fillRect(0,0,W,HH)
    const cards = M.wall.cards, st = db().wall?.s || {}, pos = Object.fromEntries(cards.map((x,i) => [x.id,[190+(i%4)*235+((i*37)%23)-10,330+Math.floor(i/4)*205+((i*53)%31)-15,((i*29)%11-5)*.012]])), ok = k => { const [a,z] = k.split('|'); return M.wall.strings.find(x => x.pair.includes(a) && x.pair.includes(z)) }
    let good = 0; for (const k of Object.keys(st)) { const [a,z] = k.split('|'), A = pos[a], Z = pos[z]; if (!A || !Z) continue; const y = ok(k); if (y) good++; g.strokeStyle = y ? '#d8432f' : '#7d5a48'; g.lineWidth = y ? 6 : 4; g.setLineDash(y ? [] : [14,30]); g.beginPath(); g.moveTo(A[0],A[1]-54); g.quadraticCurveTo((A[0]+Z[0])/2,(A[1]+Z[1])/2+20,Z[0],Z[1]-54); g.stroke() } g.setLineDash([])
    for (const [x,y,r] of Object.values(pos)) { g.save(); g.translate(x,y); g.rotate(r); g.shadowColor = '#000a'; g.shadowBlur = 18; g.fillStyle = '#f0e2c2'; g.fillRect(-82,-66,164,132); g.shadowBlur = 0; g.fillStyle = '#d3bf94'; g.fillRect(-60,20,120,12); g.fillStyle = '#c33a28'; g.beginPath(); g.arc(0,-56,10,0,7); g.fill(); g.restore() }
    g.textAlign = 'center'; g.fillStyle = '#efbd72'; g.font = '84px Title,serif'; g.fillText('Tareekh',W/2,150); g.fillStyle = '#fff2dd'; g.font = '46px Title,serif'; g.fillText(T('Meri deewar. Naam nahi bataungi.','My wall. No names from me.'),W/2,1110); g.fillStyle = '#d9c7a8'; g.font = '36px Reader,sans-serif'; g.fillText(T('16 din · '+good+' dhaage · '+Object.keys(db().env || {}).length+' lifaafe','16 days · '+good+' strings · '+Object.keys(db().env || {}).length+' envelopes'),W/2,1190); return cv
  }
  X.share = (c,flags,s) => { const one = shareBtn('Ye raat dost ko dikhao','Show a friend this night',() => drawCard(c,flags,s),c); if (c.n !== 15 || !Object.keys(db().wall?.s || {}).length) return one; const box = el('div'); box.append(one,shareBtn('Apni deewar dikhao, bina naam ke','Show your wall, with no names',drawWall,c)); return box }
  const shareBtn = (hi,en,make,c) => small('seal',hi,en,async () => {
    const cv = make(), blob = await new Promise(y => cv.toBlob(y,'image/png')).catch(() => null), file = blob && new File([blob],'tareekh-'+c.n+'.png',{type:'image/png'})
    if (file && navigator.canShare?.({files:[file]})) try { return await navigator.share({files:[file],title:'Tareekh'}) } catch (e) { if (e.name === 'AbortError') return }
    const body = H().panel(T('Ye raat','This night')), img = new Image(); img.src = cv.toDataURL('image/png'); img.alt = T('Share card','Share card'); img.className = 'p-shared'; body.append(img,el('p','t-now',T('Tasveer ko dabaye rakho, save ho jaayegi. Isme kahani ka koi raaz nahi hai.','Press and hold the picture to save it. It gives nothing away.')))
  })

  // ---------- home: the calendar
  X.calendar = now => {
    const all = window.CHAPTERS || {}, by = {}; for (const [k,ch] of Object.entries(all)) (by[ch.day+' '+ch.month.slice(0,3)] ||= []).push(+k)
    const box = el('section','p-cal'), strip = el('ol','p-strip'), g = db().flags; box.append(el('h2',null,T('Chhe naam, chhe tareekhein','Six names, six dates')))
    for (let i=0;i<17;i++) { const d = i < 8 ? 22+i : i-7, m = i < 8 ? 'Feb' : 'Mar', key = d+' '+m, ch = by[key] || [], n = ch.find(k => k === now) || ch.find(k => !done(k)) || ch[0], li = el('li'), b = el('button','p-day'); b.type = 'button'; const s = n && db().ch[n] || {}, isNow = ch.includes(now), all_ = ch.length && ch.every(done)
      const who = M.days.list[key], notes = M.days.notes.filter(x => x.day === key && (!x.after || done(x.after)) && (!x.if || TK.test(x.if,g))), note = notes.at(-1)
      b.append(el('b',null,String(d)),el('small',null,t(m === 'Feb' ? ['Feb','Feb'] : ['March','March'])))
      if (all_) b.classList.add('done'); if (isNow) b.classList.add('now'); if (!ch.length) b.classList.add('empty')
      const mark = el('span','p-mark'); if (all_) { const st = el('span','p-stars'); for (let k=0;k<3;k++) { const x = icon('star'); if (k < (s.stars || 0)) x.classList.add('on'); st.append(x) } mark.append(st) } else if (who) mark.append(el('em',null,who[0]),el('i',null,who[1])); if (note && (!all_ || note.chair)) mark.append(el('em',note.chair ? 'chair' : 'note',t(note.t)))
      if (all_) { const e = TK.auto.envelopes.filter(x => ch.includes(x.n) && db().env?.[x.key] && x.opens.length && !x.opens.some(o => done(split(o)[0]))); if (e.length) mark.append(icon('seal')); const r = M.doors[n]; if (r && s.roads) { const w = el('span','p-mini'); r.doors.forEach((_,k) => w.append(el('i',s.roads[k] ? 'on' : ''))); mark.append(w) } }
      if (who) b.classList.add('named'); if (key === '9 Mar' && done(8)) b.classList.add('kept'); b.append(mark); if (n && (all_ || isNow || done(n-1) || s.route)) b.onclick = () => { fx.unlock(); H().begin(n) }; else b.disabled = true; b.setAttribute('aria-label',[d,m,who?.join(' '),note && t(note.t)].filter(Boolean).join(' ')); li.append(b); strip.append(li) }
    box.append(strip); setTimeout(() => { const x = strip.querySelector('.now'); if (x) strip.scrollLeft = Math.max(0,x.parentNode.offsetLeft-strip.clientWidth/2+x.offsetWidth/2) },0)
    if (done(1) && !done(15)) box.append(el('p','p-2340',T('~Khata har raat 23:40 par likhta hai.','~Khata writes at 23:40 every night.')))
    return box
  }

  // ---------- the second reading: their notes in the margin
  X.second = () => { if (!done(15)) return null; const on = !!db().again, b = el('button','m-way p-again'+(on ? ' on' : '')); b.type = 'button'; const x = el('span'); x.append(el('b',null,on ? T('Doosri baar: unke note on hain','Second reading: their notes are on') : T('Phir se padho, unki nazar se','Read it again, through their eyes')),el('small',null,on ? T('Koi bhi chapter kholo. Haashiye mein Ira aur Philo ki likhaai milegi.','Open any chapter. Ira’s and Philo’s notes are in the margin.') : T('Do log poore waqt likh rahe the. Ab tum bhi padh sakti ho.','Two people were writing all along. Now you can read it.'))); b.append(icon('book'),x); b.onclick = () => { db().again = !on; H().store(); fx.sound('paper'); H().home() }; const w = el('section','m-home'); w.append(b); return w }
  X.margin = (n,id,flags) => { if (!db().again || !done(15)) return null; const m = M.margins[n]?.[id]; if (!m) return null; const p = el('p','p-margin '+m[0]); p.append(el('b',null,m[0] === 'ira' ? 'Ira' : 'Philo'),document.createTextNode(t(TK.fill([m[1],m[2]],flags)))); return p }

  // ---------- the rules, in ~Khata's words
  X.rules = c => { const list = M.rules.filter(r => been(r.at)); if (!list.length) return null; const box = el('section','p-rules'), hot = document.querySelector('#app .t-book')?.dataset.rule; box.append(el('h3',null,T('Teen niyam','The three rules'))); M.rules.forEach((r,i) => { if (list.includes(r)) { const p = el('p',String(i+1) === hot ? 'hot' : ''); p.append(el('b',null,String(i+1)),t(r.t)); box.append(p) } }); return box }

  // ---------- one wall for the whole season
  const W = M.wall; X.wallOpen = () => been(W.strings[0].from)
  X.wall = (body,c) => {
    const state = db().wall ||= {s:{}}, pins = db().pins ||= {}, cards = W.cards.filter(x => been(x.from)), truth = (a,b) => W.strings.find(x => x.pair.includes(a) && x.pair.includes(b)), key = (a,b) => [a,b].sort().join('|'); let sel = null
    body.append(el('p','t-now',T('Do card chhuo, dhaaga bandh jaayega. Galat bhi bandh sakta hai.','Tap two cards to tie a string. You can be wrong.')))
    const board = el('div','p-board'), svg = document.createElementNS('http://www.w3.org/2000/svg','svg'), say = el('p','p-wallsay'), nodes = {}; board.append(svg)
    for (const x of cards) { const b = el('button','p-pin'); b.type = 'button'; b.append(photo(x.art),el('span',null,t(x.t))); b.onclick = () => tap(x.id); nodes[x.id] = b; board.append(b) }
    const proven = s => { const [a,b] = s.split('|'), q = truth(a,b); return q && been(q.from) ? q : null }, cut = s => !truth(...s.split('|')) && c && c.n >= state.s[s]+2
    const draw = () => { if (!board.isConnected) return; const r = board.getBoundingClientRect(); svg.setAttribute('viewBox','0 0 '+r.width+' '+r.height); svg.replaceChildren(); for (const s of Object.keys(state.s)) { const [a,b] = s.split('|'); if (!nodes[a] || !nodes[b]) continue; const p = [a,b].map(k => { const q = nodes[k].getBoundingClientRect(); return [q.x-r.x+q.width/2,q.y-r.y+10] }), l = document.createElementNS(svg.namespaceURI,'path'); l.setAttribute('d','M'+p[0]+' Q'+[(p[0][0]+p[1][0])/2,(p[0][1]+p[1][1])/2+22]+' '+p[1]); l.setAttribute('class',proven(s) ? 'good' : cut(s) ? 'cut' : 'maybe'); svg.append(l) } for (const [k,n] of Object.entries(nodes)) n.setAttribute('aria-pressed',String(sel === k)) }
    const tap = id => { if (sel === id) sel = null; else if (!sel) { sel = id; fx.sound('click') } else { const s = key(sel,id); if (state.s[s]) { delete state.s[s]; fx.sound('paper'); say.textContent = T('Dhaaga khol diya.','String taken down.') } else { state.s[s] = c?.n || 1; const p = proven(s); fx.sound(p ? 'latch' : 'click'); fx.buzz(p ? [14,30,14] : 10); say.textContent = p ? t(p.t) : T('Bandh diya. Iska saboot abhi nahi hai.','Tied. You have no proof of this yet.') } sel = null; H().store(); count() } draw() }
    const tally = el('b','p-tally'), known = W.strings.filter(x => been(x.from)), count = () => { tally.textContent = Object.keys(state.s).filter(proven).length+' / '+known.length+' '+T('sahi dhaage','strings proven') }
    body.append(board,say,tally); count(); requestAnimationFrame(draw); const ro = new ResizeObserver(draw); ro.observe(board)
    const blanks = W.blanks.filter(x => been(x.from)); if (blanks.length) { body.append(el('h3',null,T('Khaali pin','Blank pins')))
      const over = been(W.opened); for (const x of blanks) { const row = el('div','p-blank'), v = H().now?.flags?.[x.key] ?? db().flags[x.key], p = v && TK.person(c,v); row.append(el('b',null,t(x.t))); const f = el('div','p-faces'); const faces = over ? [W.answer] : W.faces; for (const id of faces) { const q = TK.person(c,id); if (!q) continue; const b = el('button',v === id ? 'on' : ''); b.type = 'button'; b.append(face(q),el('span',null,t(q.name).replace(/^(Constable|Inspector) /,''))); b.disabled = over; b.onclick = () => { const same = (H().now?.flags || db().flags)[x.key] === id; if (H().now) { if (same) delete H().now.flags[x.key]; else H().now.flags[x.key] = id; H().keep() } if (same) { delete db().flags[x.key]; delete pins[x.key] } else { db().flags[x.key] = id; pins[x.key] = {v:id,n:c.n,d:when(c.n)} } H().store(); fx.sound('latch'); H().diary('wall') }; f.append(b) } row.append(f); if (p) row.append(el('small',null,T('Tumne lagaya: ','You pinned: ')+t(p.name)+(pins[x.key]?.d ? ' · '+pins[x.key].d : ''))); body.append(row) } }
  }
})()
