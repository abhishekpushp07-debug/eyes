// The shared plays. Each one gets the api from core.js and returns {solve, stop}.
// solve() finishes the play through the same handlers a thumb uses.
;(() => {
  'use strict'
  const TK = TAREEKH, K = TK.kit = {}, {el,icon,t,face} = TK
  const W = {
    narmi:['Narmi','Gently'], dabaav:['Dabaav','Push'], chuppi:['Chuppi','Silence'],
    tellg:['Nazar jhuki hai, awaaz dheemi. Ye darr hai.','Eyes down, voice low. That’s fear.'], tellc:['Muskura kar baat ghumayi. Ye chaalaaki hai.','A smile, and a change of subject. That’s cunning.'], tella:['Awaaz oonchi ho gayi. Ye akad hai.','The voice has gone up. That’s pride.'],
    ruleg:['Darr ho: narmi se poochho','Fear: ask gently'], rulec:['Chaalaaki ho: dabaav daalo','Cunning: push'], rulea:['Akad ho: chup raho, khud bol denge','Pride: stay silent, they’ll fill the gap'],
    badg:['Galat tareeka. Darr aur badh gaya, ye line band.','Wrong way in. More fear, and this line is closed.'], badc:['Galat tareeka. Jawab mein bas muskaan, ye line band.','Wrong way in. All you got was a smile. This line is closed.'], bada:['Galat tareeka. Awaaz aur oonchi, ye line band.','Wrong way in. They only got louder. This line is closed.'],
    press:['Zor do','Press'], show:['Saboot dikhao','Show proof'], choose:['Kaunsa saboot?','Which proof?'], back:['Rehne do','Never mind'], lie:['JHOOTH!','LIE!'], pickline:['Pehle uski ek baat chuno.','Pick one of the lines first.'],
    nothing:['Woh apni baat par tika raha.','They stuck to the story.'], typing:['likh raha hai…','typing…'], calling:['Call chal rahi hai','On a call'], found:['Mila','Found'], here:['Ye wala frame','This frame'], check:['Pakka','Check'],
    rub:['Ungli se ragdo','Rub with your finger'], swap:['Do tukde chhuo, jagah badal jaayegi','Tap two pieces to swap them'], order:['Sahi order mein chhuo','Tap them in the right order'], play:['Suno','Play'], stop:['Roko','Stop'], thisone:['Ye awaaz','This sound'],
    hold:['Dabaye rakho','Keep holding'], seal:['Lifaafa band karo','Seal the envelope'], again:['Phir se','Again'], look:['Tasveer dekho','Look at the picture'], see:['Doosri tasveer bhi dekho.','Look at the other picture too.'], none:['Yahaan kuch nahi.','Nothing here.'], two:['Do cheezein chuno.','Pick two.'], left:['baaki','left']
  }
  const w = k => t(W[k])
  const shuffle = (a,seed) => { const b = a.map((x,i) => [x,i]); let s = seed || 11; for (let i=b.length-1;i>0;i--) { s = (s*1103515245+12345)%2147483648; const j = s%(i+1); [b[i],b[j]] = [b[j],b[i]] } return b }
  const mixed = (n,seed) => { let o = shuffle(Array.from({length:n},(_,i) => i),seed).map(x => x[0]); if (o.every((x,i) => x === i)) o = [...o.slice(1),o[0]]; return o }
  const at = (e,box) => { const b = box.getBoundingClientRect(); return [(e.clientX-b.x)/b.width*100,(e.clientY-b.y)/b.height*100] }
  const near = (x,y,s) => Math.hypot(x-s.x,(y-s.y)*.5625) <= (s.r || 8)
  const thumb = e => { const a = typeof e.art === 'string' ? e.art : e.art?.art; const n = el('span','k-thumb'); if (a) n.append(TK.photo(a)); else if (e.art) { n.classList.add('live'); n.append(TK.visual(e.art)) } else n.append(icon('book')); return n }
  const many = s => s.split(/\s+/).length
  const lead = api => api.scene.ctx && !(api.part.read > 0) ? Math.min(5200,500+many(t(api.scene.ctx))*150) : 350 // time to read the setup first
  const eyes = (api,who) => { const s = api.scene, x = s.eyes || (s.play.head ? null : who ? [ 'Tum aur '+t(who.name),'You and '+t(who.name)] : null), n = el('small','k-eyes'); if (x) n.append(icon('eye'),el('span',null,t(x))); return n }
  const tapper = (api,box) => { if (api.fast) return; const n = el('small','k-tapnext',t(['chhuo: agla','tap: next'])); box.append(n); const w = setInterval(() => { if (!box.isConnected) clearInterval(w); else if (api.choices.childNodes.length) { n.remove(); clearInterval(w) } },250) }
  // Abhishek's lens: a soft ring round the area where an answer is
  const lens = (frame,x) => { const m = el('i','m-lens'); m.style.left = Math.max(16,Math.min(84,x.x+(x.x % 7)-3))+'%'; m.style.top = Math.max(20,Math.min(80,x.y+(x.y % 5)-2))+'%'; frame.append(m); return true }
  const progress = (n,m) => n+' / '+m

  // ---- Catch the lie
  K.confront = api => {
    const {frame,controls,data:d,button} = api, who = api.person(d.who), pressed = new Set(api.part.pressed || [])
    let cur = null, hand = null, heat = api.part.heat || 0, over = false
    const box = el('div','k-face'); box.append(api.visual(d.art || (who.face ? {face:d.who} : {face:d.who}))); frame.append(box)
    const name = el('b','k-name',t(who.name)); const meter = el('div','k-heat'); for (let i=0;i<5;i++) meter.append(el('i')); frame.append(name,meter)
    const quote = el('div','k-quote'); frame.append(quote)
    const list = el('div','k-lines'), bar = el('div','k-two'), cards = el('div','k-hand')
    const rows = d.lines.map((l,i) => { const b = el('button','k-line'); b.type = 'button'; b.append(el('span',null,t(l.t))); b.onclick = () => pick(i); list.append(b); return b })
    const tones = api.scored && !d.quiet && TK.meta.tones() && TK.meta.mood(api.scene,d.lie), mood = i => tones ? TK.meta.mood(api.scene,i) : null, NEED = {g:'narmi',c:'dabaav',a:'chuppi'}; let crack = 0
    const press = button('t-choice k-press',w('press'),() => doPress(),null), show = button('t-choice main k-show',w('show'),() => openHand())
    const tell = el('p','k-tell'), three = el('div','k-three'); tell.hidden = true
    if (tones) { bar.className = 'k-one'; for (const k of ['narmi','dabaav','chuppi']) { const b = button('t-choice k-tone '+k,w(k),() => ask(k)); b.prepend(el('i')); three.append(b) } bar.append(show); three.hidden = true; list.append(tell,three); controls.append(list,bar,cards) }
    else { bar.append(press,show); controls.append(list,bar,cards) }
    // The right way in: a true line drops out, or the lie cracks for a moment. The wrong way: they close up.
    function ask(k) {
      if (cur == null) return api.say(W.pickline); if (pressed.has(cur)) return; const m = mood(cur), good = NEED[m] === k, i = cur; doPress(); tell.hidden = true; three.hidden = true
      if (!good) { rows[i].classList.add('shut'); heat = Math.max(0,heat-1); warm(); api.sound('door'); return api.near(W['bad'+m][0],W['bad'+m][1]) }
      if (i === d.lie) { crack = Date.now(); rows[i].classList.add('crack'); api.sound('glass'); api.near('Awaaz hil gayi. Abhi saboot dikhao!','That shook them. Show the proof now!'); setTimeout(() => rows[i].classList.remove('crack'),6000) }
      else { clear(i); if (TK.meta.sakht()) { const j = rows.findIndex((x,n) => n !== d.lie && n !== i && !x.classList.contains('true')); if (j >= 0) clear(j) } api.near('Ye sach nikla. Ek line kam.','That one is true. One line fewer.') }
    }
    const clear = i => { rows[i].classList.add('true'); rows[i].disabled = true; api.sound('latch') }
    const warm = () => { meter.style.setProperty('--h',heat); [...meter.children].forEach((x,i) => x.classList.toggle('on',i < heat)); box.classList.toggle('sweat',heat >= 3) }
    function pick(i) { if (over) return; cur = i; rows.forEach((r,j) => r.setAttribute('aria-pressed',String(i === j))); bar.hidden = false; cards.hidden = true; hand = null; api.say(null); api.sound('click'); if (d.tap && i === d.lie) api.later(() => { api.sound(d.tap.sound); api.say(d.tap.t) },700); press.disabled = pressed.has(i) || !d.lines[i].press; if (tones) { const m = mood(i); three.hidden = pressed.has(i); tell.hidden = pressed.has(i) || !m; tell.className = 'k-tell '+m; tell.replaceChildren(el('i'),el('span',null,w('tell'+m))); rows[i].after(tell,three) } }
    function doPress() { if (cur == null) return api.say(W.pickline); const l = d.lines[cur]; api.sound('whoosh'); pressed.add(cur); heat = Math.min(4,heat+1); api.save({pressed:[...pressed],heat}); warm(); press.disabled = true; rows[cur].classList.add('pressed'); quote.textContent = ''; if (!d.quiet) api.shake(); api.say(l.press || W.nothing) }
    function openHand() { if (cur == null) return api.say(W.pickline); if (hand) { cards.hidden = true; hand = null; return } hand = true; cards.replaceChildren(el('p','k-ask',w('choose'))); const strip = el('div','k-strip'); for (const id of TK.list(d.cards)) { const e = api.evidence(id); if (!e) continue; const b = el('button','k-card'); b.type = 'button'; b.dataset.id = id; b.append(thumb(e),el('span',null,t(e.title))); b.onclick = () => present(id); strip.append(b) } cards.append(strip); cards.hidden = false; api.sound('paper'); cards.scrollIntoView({block:'nearest',behavior:'instant'}) }
    function present(id) {
      if (over || cur == null) return
      if (cur === d.lie && TK.list(d.proof).includes(id)) {
        over = true; heat = 5; warm(); if (crack && Date.now()-crack < 6000) api.perfect(); tell.hidden = true; rows[cur].classList.add('broken'); bar.hidden = cards.hidden = true; rows.forEach((r,i) => { if (i !== cur) r.hidden = true }); if (d.quiet) { api.sound('breath'); meter.classList.add('quiet') } else { api.slam(d.stamp || W.lie); box.classList.add('broke') }
        const out = api.copy(d.win); out.classList.add('k-out'); const lines = [...out.children]; lines.forEach(x => x.classList.add('in')); api.later(() => { list.after(out); if (!api.fast && !d.quiet) api.sound('sting') },900); api.later(() => { const b = button('t-choice main k-next',TK.words.next,() => api.win()); out.after(b); b.scrollIntoView({block:'nearest'}) },1500)
        return
      }
      const e = (cur === d.lie ? d.wrong?.[id] : null) || d.wrong?.[id] || d.miss
      api.miss(e,{quiet:d.quiet}); heat = Math.max(0,heat-1); warm(); cards.hidden = true; hand = null
    }
    bar.hidden = cards.hidden = true; warm(); [...pressed].forEach(i => rows[i]?.classList.add('pressed'))
    if (tones && TK.host && !api.fast && !TK.host.db.own?.seen?.tone) { TK.host.db.own.seen.tone = 1; const n = el('div','m-coach three'); for (const m of 'gca') { const p = el('p','k-tell '+m); p.append(el('i'),el('span',null,w('rule'+m))); n.append(p) } list.before(n) }
    return {solve() { if (!over) { pick(d.lie); if (d.lines[d.lie].press && !pressed.has(d.lie)) doPress(); openHand(); cards.querySelector('[data-id="'+TK.list(d.proof)[0]+'"]').click() } setTimeout(() => controls.querySelector('.k-next')?.click(),api.fast ? 90 : 1700) }}
  }

  // ---- Live thread
  K.chat = api => {
    const {controls,data:d} = api, box = el('div','k-chat'), who = d.with && api.person(d.with)
    const head = el('header'), names = el('div'); names.append(el('b',null,t(d.head) || t(who?.name)),eyes(api,who)); head.append(who ? face(who) : el('span'),names,el('small','k-dots','')); const dots = head.lastChild, met = new Set()
    const thread = el('div','k-thread'); box.append(head,thread); controls.append(box)
    let i = api.part.read || 0, timer, over = false
    const bubble = (pair,quick) => {
      const text = t(pair), k = text.indexOf('|'), name = k > 0 ? text.slice(0,k) : null, p = name && TK.speaker(api.c,name), me = p?.id === 'mysa'
      const b = el('div','k-bubble '+(me ? 'me' : name ? 'in' : 'sys')); if (name && !me) { const f = face(p); b.append(f); const s = el('small',null,name); const role = t(p?.say); if (role && !met.has(name)) s.append(el('i',null,role)); met.add(name); const inner = el('span'); inner.append(s,document.createTextNode(text.slice(k+1))); b.append(inner) } else b.append(el('span',null,name ? text.slice(k+1) : text))
      thread.append(b); if (!quick) { b.classList.add('pop'); api.sound(me ? 'click' : name ? 'note' : 'tick'); if (!me && name) api.buzz(16) } b.scrollIntoView({block:'nearest',behavior:'instant'})
    }
    d.lines.slice(0,i).forEach(x => bubble(x,true))
    const done = () => { if (over) return; over = true; clearTimeout(timer); dots.textContent = ''; api.put(); api.arrive(); if (api.scene.win && !(api.scene.actions || []).length) { const b = api.button('t-choice main',api.scene.win.label,() => api.win()); api.choices.append(b) } api.choices.scrollIntoView({block:'nearest',behavior:'instant'}) }
    const next = () => {
      if (i >= d.lines.length) return done()
      const line = t(d.lines[i]), who = line.includes('|') && !/^Mysa\|/.test(line)
      dots.textContent = who ? w('typing') : ''
      timer = setTimeout(() => { bubble(d.lines[i]); i++; api.save({read:i}); next() },api.fast ? 0 : (d.waits?.[i] ?? 0)*1000+(d.quick ? 260 : i ? Math.min(3800,650+many(t(d.lines[i-1]))*190) : 300))
    }
    const all = () => { clearTimeout(timer); while (i < d.lines.length) bubble(d.lines[i++],true); api.save({read:i}); done() }
    box.onclick = e => { if (!over && !e.target.closest('button')) { clearTimeout(timer); if (i < d.lines.length) { bubble(d.lines[i++]); api.save({read:i}) } next() } }
    tapper(api,box); if (api.fast) all(); else timer = setTimeout(next,lead(api))
    return {solve() { all(); if (api.scene.win && !(api.scene.actions || []).length) api.win() },stop() { clearTimeout(timer) }}
  }
  K.call = api => {
    const {controls,data:d} = api, who = api.person(d.with), box = el('div','k-call'), top = el('header'); let sec = 0
    const time = el('small',null,'00:00'); const label = el('div'), met = new Set([who.id]); label.append(el('b',null,t(who.name)),el('small','k-role',t(who.say)),time); if (d.kind) label.append(el('small',null,t(d.kind))); top.append(face(who,'mid'),label); const cv = el('canvas','k-wave'); cv.width = 320; cv.height = 46; top.append(cv)
    const body = el('div','k-talk'); box.append(top,body); controls.append(box); const g = cv.getContext('2d'); let level = 0, i = api.part.read || 0, timer, over = false
    const clock = setInterval(() => { if (over && sec > 599) return; sec++; time.textContent = String(Math.floor(sec/60)).padStart(2,'0')+':'+String(sec%60).padStart(2,'0') },1000)
    api.raf(x => { level *= .965; g.clearRect(0,0,320,46); g.strokeStyle = '#f0c27b'; g.lineWidth = 2; g.beginPath(); for (let k=0;k<=80;k++) { const a = (2+20*level)*Math.sin(k*.55+x/90)*Math.sin(k/80*Math.PI)*(.6+.4*Math.sin(k*1.7+x/170)); g[k ? 'lineTo' : 'moveTo'](k*4,23+a) } g.stroke() })
    const line = (x,quick) => { const n = api.copy([x],met); n.firstChild.classList.add('in'); if (!quick) { n.classList.add('pop'); level = 1; api.sound('voice') } body.append(n); n.scrollIntoView({block:'nearest',behavior:'instant'}) }
    d.lines.slice(0,i).forEach(x => line(x,true))
    const done = () => { if (over) return; over = true; clearTimeout(timer); api.put(); api.arrive(); if (api.scene.win && !(api.scene.actions || []).length) api.choices.append(api.button('t-choice main',api.scene.win.label,() => api.win())); api.choices.scrollIntoView({block:'nearest',behavior:'instant'}) }
    const next = () => { if (i >= d.lines.length) return done(); timer = setTimeout(() => { line(d.lines[i++]); api.save({read:i}); next() },api.fast ? 0 : i ? Math.min(4200,750+many(t(d.lines[i-1]))*215) : 500) }
    const all = () => { clearTimeout(timer); while (i < d.lines.length) line(d.lines[i++],true); api.save({read:i}); done() }
    box.onclick = e => { if (!over && !e.target.closest('button')) { clearTimeout(timer); if (i < d.lines.length) { line(d.lines[i++]); api.save({read:i}) } next() } }
    if (api.fast) all(); else { if (d.ring !== false) api.sound('ring'); timer = setTimeout(next,Math.max(700,lead(api))) } tapper(api,box)
    return {solve() { all(); if (api.scene.win && !(api.scene.actions || []).length) api.win() },stop() { clearTimeout(timer); clearInterval(clock) }}
  }

  // ---- Sweep a torch over a picture
  K.search = api => {
    const {frame,controls,data:d} = api, got = new Set(api.part.got || []), need = d.finds.filter(f => f.must).length
    const pic = api.visual(d.art); frame.append(pic); const dark = el('div','k-dark'); if (d.dark !== false) frame.append(dark)
    const pad = el('button','k-pad'); pad.type = 'button'; pad.setAttribute('aria-label',t(api.scene.goal)); frame.append(pad)
    const chips = el('div','k-chips'), left = el('b','k-count'); controls.append(left,chips)
    let x = 50, y = 50
    const lamp = () => { dark.style.setProperty('--x',x+'%'); dark.style.setProperty('--y',y+'%') }
    const marks = d.finds.map((f,i) => { const m = el('i','k-find'+(f.secret ? ' secret' : '')); m.style.left = f.x+'%'; m.style.top = f.y+'%'; m.style.setProperty('--r',(f.r || 8)*2+'%'); frame.insertBefore(m,pad); return m })
    const show = () => { const n = d.finds.filter((f,i) => f.must && got.has(i)).length; left.textContent = w('found')+' '+progress(n,need); chips.replaceChildren(); for (const i of got) chips.append(el('span','k-chip',t(d.finds[i].name))); marks.forEach((m,i) => m.classList.toggle('got',got.has(i))); return n }
    const glint = () => marks.forEach((m,i) => m.classList.toggle('near',!got.has(i) && near(x,y,{...d.finds[i],r:(d.finds[i].r || 8)*1.500})))
    const move = e => { [x,y] = at(e,frame); lamp(); glint() }
    const take = i => { if (got.has(i)) return; const f = d.finds[i]; got.add(i); api.save({got:[...got]}); if (f.secret) api.secret(i); else { api.sound('note'); api.buzz(20) } if (f.note) api.note(f.note); api.say(f.say || f.name); if (show() >= need) api.later(() => api.win(f.set ? {set:f.set} : undefined),900) }
    pad.onpointerdown = e => { pad.setPointerCapture(e.pointerId); move(e) }; pad.onpointermove = move
    pad.onpointerup = e => { move(e); const i = d.finds.findIndex((f,j) => !got.has(j) && near(x,y,f)); if (i >= 0) take(i); else { api.sound('tick'); if (d.miss) api.say(d.miss) } }
    // the circle of light closes in five steps; a hot streak opens it up again
    const wide = TK.meta.torch(); let step = 0; dark.style.setProperty('--w',wide)
    if (api.scored && d.dark !== false && api.timerOn && TK.meta.drain()) { const tick = setInterval(() => { if (!frame.isConnected || step >= 5) return clearInterval(tick); if (TK.host.sheet.open || document.hidden) return; step++; dark.style.setProperty('--w',wide*(1-step*.09)); if (step === 1 || step === 4) api.near(step === 1 ? 'Torch ki battery gir rahi hai.' : 'Battery khatam hone waali hai.',step === 1 ? 'The torch is getting weaker.' : 'The torch is nearly dead.') },12000) }
    lamp(); show(); if ([...got].filter(i => d.finds[i].must).length >= need) api.later(() => api.win(),200)
    return {solve() { d.finds.forEach((f,i) => { if (f.must) take(i) }) },tool() { const f = d.finds.find((f,i) => f.must && !got.has(i)); return f && lens(frame,f) }}
  }

  // ---- What changed between two pictures
  K.spot = api => {
    const {frame,controls,data:d,button} = api, need = d.need || 1, got = new Set(api.part.got || []); let side = 0, both = api.part.both || false
    const layers = [d.a,d.b].map(x => { const n = el('div','k-layer'); n.append(api.visual(x.art)); frame.append(n); return n })
    const pad = el('button','k-pad'); pad.type = 'button'; frame.append(pad); const stamp = el('b','k-when'); frame.append(stamp)
    const bar = el('div','k-two'), tabs = [d.a,d.b].map((x,i) => { const b = button('k-tab',t(x.label),() => flip(i)); bar.append(b); return b }); const n = el('b','k-count'); controls.append(bar,n)
    const flip = i => { if (i !== side) { both = true; api.save({both}); api.sound('shutter') } side = i; layers.forEach((l,j) => l.classList.toggle('on',j === i)); tabs.forEach((b,j) => b.setAttribute('aria-pressed',String(j === i))); stamp.textContent = t([d.a,d.b][i].label) }
    const ring = s => { const m = el('i','k-ring'); m.style.left = s.x+'%'; m.style.top = s.y+'%'; m.style.width = (s.r || 8)*2+'%'; frame.insertBefore(m,pad) }
    const count = () => { n.textContent = w('found')+' '+progress(got.size,need); n.hidden = need < 2 }
    const hit = (x,y) => { const i = d.spots.findIndex(s => near(x,y,s)); if (!both) return api.say(W.see); if (i < 0) { api.miss(d.miss || W.none); return } const s = d.spots[i]; if (!s.ok) return api.miss(s.why); if (got.has(i)) return; got.add(i); ring(s); api.save({got:[...got]}); api.sound('latch'); api.buzz(20); count(); if (got.size >= need) api.later(() => api.win(),600) }
    pad.onclick = e => { const [x,y] = at(e,frame); hit(x,y) }
    flip(0); if (api.part.both) both = true; [...got].forEach(i => ring(d.spots[i])); count()
    return {solve() { flip(1); flip(0); flip(1); d.spots.filter(s => s.ok).slice(0,need).forEach(s => hit(s.x,s.y)) },tool() { const s = d.spots.find((s,i) => s.ok && !got.has(i)); return s && lens(frame,s) }}
  }

  // ---- Run footage back and forth
  K.scrub = api => {
    const {frame,controls,data:d,button} = api; let i = api.part.at || 0
    const layers = d.frames.map(f => { const n = el('div','k-layer'); const pic = api.visual(f.art); n.append(pic); frame.append(n); return n }); const stamp = el('b','k-when rec'); frame.append(stamp)
    const strip = el('div','k-strip film'), cap = el('p','k-cap'); const thumbs = d.frames.map((f,j) => { const b = el('button','k-frame'); b.type = 'button'; b.append(el('small',null,f.at)); b.onclick = () => go(j); strip.append(b); return b })
    const row = el('div','k-row'), prev = button('t-tool','<',() => go(i-1),'left'), range = el('input','t-range'), nxt = button('t-tool','>',() => go(i+1),'right'); Object.assign(range,{type:'range',min:0,max:d.frames.length-1,step:1}); range.setAttribute('aria-label',t(api.scene.goal)); range.oninput = () => go(+range.value); row.append(prev,range,nxt)
    const ok = button('t-choice main',d.button ? t(d.button) : w('here'),() => check()); controls.append(row,strip,cap,ok)
    function go(j) { j = Math.max(0,Math.min(d.frames.length-1,j)); if (j !== i) api.sound('tick'); i = j; api.save({at:i}); range.value = i; range.style.setProperty('--spent',i/(d.frames.length-1)*100+'%'); layers.forEach((l,k) => l.classList.toggle('on',k === i)); thumbs.forEach((b,k) => b.setAttribute('aria-pressed',String(k === i))); stamp.textContent = d.frames[i].at; cap.textContent = t(d.frames[i].t); cap.hidden = !d.frames[i].t; thumbs[i].scrollIntoView({block:'nearest',inline:'nearest',behavior:'instant'}) }
    function check() { if (TK.list(d.ok).includes(i)) { api.sound('shutter'); layers[i].classList.add('caught'); api.later(() => api.win(),420) } else { api.miss(d.why?.[i] || d.miss || W.none); if (TK.list(d.ok).some(x => Math.abs(x-i) === 1)) api.near('Bas ek frame door!','Just one frame away!') } }
    go(i); return {solve() { go(TK.list(d.ok)[0]); check() },tool() { const bad = thumbs.filter((b,k) => !TK.list(d.ok).includes(k)).filter((_,k) => k % 2 === 0); bad.forEach(b => { b.disabled = true; b.classList.add('m-out') }); return bad.length }}
  }

  // ---- Papers
  const paperIn = (api,p) => { const n = api.paper(p); const desk = el('div','t-visual desk'); if (api.data.desk) { desk.classList.add('photo'); desk.style.isolation = 'isolate'; desk.append(api.visual(api.data.desk)) } desk.append(n); api.frame.append(desk); return n }
  K.line = api => {
    const {controls,data:d} = api, need = d.need || TK.list(d.ok).length, got = new Set(api.part.got || []), n = paperIn(api,d.paper); n.classList.add('tap'); const c = el('b','k-count'); if (need > 1) controls.append(c)
    const rows = [...n.querySelectorAll('.t-paper-body p')]
    const count = () => { c.textContent = progress(got.size,need); rows.forEach((r,i) => r.classList.toggle('mark',got.has(i) || (d.paper.mark || []).includes(i))) }
    const tap = i => { if (got.has(i)) return; if (!TK.list(d.ok).includes(i)) { rows[i].classList.add('no'); setTimeout(() => rows[i].classList.remove('no'),500); return api.miss(d.why?.[i] || d.miss) } got.add(i); api.save({got:[...got]}); api.sound('paper'); api.buzz(16); count(); if (got.size >= need) api.later(() => api.win(),650) }
    rows.forEach((r,i) => { r.tabIndex = 0; r.setAttribute('role','button'); r.onclick = () => tap(i); r.onkeydown = e => { if (e.key === 'Enter') tap(i) } }); count()
    return {solve() { TK.list(d.ok).slice(0,need).forEach(tap) },tool() { const bad = rows.filter((x,i) => !TK.list(d.ok).includes(i)); bad.filter((_,k) => k % 2 === 0).forEach(x => x.classList.add('m-out')); return bad.length }}
  }
  K.redact = api => {
    const {controls,data:d} = api, n = paperIn(api,d.paper), done = new Set(api.part.done || []); controls.append(el('p','k-tip',w('rub')))
    const strips = TK.list(d.hide).map(i => {
      const row = n.querySelector('[data-i="'+i+'"]'), cv = el('canvas','k-ink'); row.classList.add('covered'); row.append(cv); if (done.has(i)) { cv.remove(); return {i,open() {}} }
      cv.width = 400; cv.height = 40; const g = cv.getContext('2d'); g.fillStyle = '#17130f'; g.fillRect(0,0,400,40); g.fillStyle = '#2b241d'; for (let k=0;k<90;k++) g.fillRect(Math.random()*400,Math.random()*40,Math.random()*26,1.200)
      g.globalCompositeOperation = 'destination-out'; const cells = new Set(); let down = false
      const rub = e => { const b = cv.getBoundingClientRect(), x = (e.clientX-b.x)/b.width*400, y = (e.clientY-b.y)/b.height*40; g.beginPath(); g.ellipse(x,y,24,24,0,0,7); g.fill(); cells.add(Math.floor(x/25)); if (cells.size % 3 === 0) api.sound('type'); if (cells.size >= 12) open() }
      const open = () => { if (done.has(i)) return; done.add(i); api.save({done:[...done]}); cv.classList.add('gone'); setTimeout(() => cv.remove(),350); api.sound('note'); api.buzz(18); if (done.size >= TK.list(d.hide).length) api.later(() => api.win(),900) }
      cv.onpointerdown = e => { down = true; cv.setPointerCapture(e.pointerId); rub(e) }; cv.onpointermove = e => { if (down) rub(e) }; cv.onpointerup = cv.onpointercancel = () => { down = false }
      cv.tabIndex = 0; cv.onkeydown = e => { if (e.key === 'Enter') open() }
      return {i,open}
    })
    return {solve() { strips.forEach(s => s.open()) },tool() { const s = strips.find(s => !done.has(s.i)); if (!s) return false; s.open(); return true }}
  }
  K.tear = api => {
    const {frame,controls,data:d} = api, N = d.cols*d.rows; let place = api.part.place || mixed(N,N*7+3), sel = null, over = false
    const desk = el('div','t-visual desk'), grid = el('div','k-tear'); grid.style.setProperty('--c',d.cols); grid.style.setProperty('--w',d.rows); desk.append(grid); frame.append(desk); controls.append(el('p','k-tip',w('swap')))
    const jag = i => { let s = i*37+5; const r = () => (s = (s*16807)%2147483647)/2147483647*2.600; const p = []; for (let k=0;k<=8;k++) p.push(k*12.500+'% '+r()+'%'); for (let k=0;k<=8;k++) p.push(100-r()+'% '+k*12.500+'%'); for (let k=8;k>=0;k--) p.push(k*12.500+'% '+(100-r())+'%'); for (let k=8;k>=0;k--) p.push(r()+'% '+k*12.500+'%'); return 'polygon('+p.join(',')+')' }
    const pieces = Array.from({length:N},(_,i) => { const b = el('button','k-piece'); b.type = 'button'; b.style.clipPath = jag(i); const inner = el('div','k-inner'); inner.style.left = -(i%d.cols)*100+'%'; inner.style.top = -Math.floor(i/d.cols)*100+'%'; inner.append(api.paper(d.paper)); b.append(inner); b.setAttribute('aria-label',String(i+1)); b.onclick = () => tap(i); return b })
    const draw = () => { grid.replaceChildren(...place.map((p,k) => { const b = pieces[p]; b.classList.toggle('sel',sel === p); b.style.rotate = over ? '0deg' : ((p*53)%5-2)*.6+'deg'; return b })); grid.classList.toggle('whole',over) }
    const tap = p => { if (over) return; if (sel == null) { sel = p; api.sound('click') } else if (sel === p) sel = null; else { const a = place.indexOf(sel), b = place.indexOf(p); [place[a],place[b]] = [place[b],place[a]]; sel = null; api.save({place}); api.sound('paper'); api.buzz(12); if (place.every((x,i) => x === i)) { over = true; api.sound('latch'); api.later(() => api.win(),900) } } draw() }
    draw(); if (place.every((x,i) => x === i)) { over = true; draw(); api.later(() => api.win(),200) }
    return {solve() { for (let i=0;i<N;i++) if (place[i] !== i) { tap(place[i]); tap(i) } },tool() { const i = place.findIndex((x,k) => x !== k); if (i < 0) return false; sel = null; const p = place[i]; tap(p); tap(i); return true }}
  }

  // ---- Put it together
  K.order = api => {
    const {frame,controls,data:d} = api, N = d.items.length, mix = mixed(N,N*13+7); let put = api.part.put || [], over = false
    if (api.scene.art) { frame.append(api.visual(api.scene.art)); frame.append(el('div','k-shade')) }
    const track = el('ol','k-track'), pool = el('div','k-pool'); frame.append(track); const tip = el('p','k-tip',w('order')); controls.append(tip,pool); if (api.scene.art) { const eye = api.button('t-tool k-look',w('look'),() => { const on = frame.classList.toggle('peek'); eye.setAttribute('aria-pressed',String(on)) },'eye'); frame.append(eye) }
    const cards = mix.map(i => { const b = el('button','k-item'); b.type = 'button'; b.append(el('span',null,t(d.items[i]))); b.onclick = () => add(i); pool.append(b); return [i,b] })
    const draw = () => { track.replaceChildren(...Array.from({length:N},(_,k) => { const li = el('li',put[k] != null ? 'on' : ''); li.append(el('b',null,over && d.times ? d.times[k] : String(k+1)),el('span',null,put[k] != null ? t(d.items[put[k]]) : '')); if (put[k] != null && !over) li.onclick = () => { put.splice(k); api.sound('paper'); draw() }; return li })); cards.forEach(([i,b]) => { b.disabled = put.includes(i); b.classList.toggle('used',put.includes(i)) }) }
    const add = i => { if (over || put.includes(i)) return; put.push(i); api.sound('click'); api.save({put}); draw(); if (put.length === N) { const bad = put.findIndex((x,k) => x !== k); if (bad < 0) { over = true; tip.hidden = true; pool.hidden = true; draw(); api.sound('latch'); api.later(() => api.win(),1100) } else api.later(() => { put = put.slice(0,bad); api.save({put}); draw(); api.miss(d.wrong || W.nothing); if (bad) api.near(N+' mein se '+bad+' sahi jagah thi.',bad+' of '+N+' were in the right place.') },420) } }
    draw(); return {solve() { put = []; draw(); d.items.forEach((_,i) => add(i)) },tool() { if (over) return false; const bad = put.findIndex((x,k) => x !== k); if (bad >= 0) put = put.slice(0,bad); draw(); add(put.length); return true }}
  }
  K.match = api => {
    const {frame,data:d} = api, N = d.pairs.length, done = new Set(api.part.done || []), sel = [null,null]
    if (api.scene.art) frame.append(api.visual(api.scene.art)); const board = el('div','k-match'); board.style.setProperty('--n',N); frame.append(board)
    const orders = [mixed(N,5),mixed(N,29)], cols = [0,1].map(side => { const col = el('div'); col.append(el('strong',null,t(d.heads[side]))); const bs = []; for (const i of orders[side]) { const b = el('button','k-rec s'+side); b.type = 'button'; b.append(el('span',null,t(d.pairs[i][side])),icon('check')); b.onclick = () => tap(side,i); bs[i] = b; col.append(b) } board.append(col); return bs })
    const draw = () => cols.forEach((bs,side) => bs.forEach((b,i) => { b.disabled = done.has(i); b.setAttribute('aria-pressed',String(sel[side] === i)) }))
    const tap = (side,i) => { sel[side] = sel[side] === i ? null : i; api.sound('click'); if (sel[0] != null && sel[1] != null) { if (sel[0] === sel[1]) { done.add(i); api.save({done:[...done]}); api.say(null); api.sound('latch'); api.buzz(18); if (done.size === N) api.later(() => api.win(),600) } else api.miss(d.wrong || W.nothing); sel.fill(null) } draw() }
    draw(); return {solve() { d.pairs.forEach((_,i) => { if (!done.has(i)) { sel.fill(null); tap(0,i); tap(1,i) } }) },tool() { const i = d.pairs.findIndex((_,k) => !done.has(k)); if (i < 0) return false; sel.fill(null); tap(0,i); tap(1,i); return true }}
  }
  K.pick = api => {
    const {frame,controls,data:d,button} = api, need = d.need || 1, on = new Set(api.part.on || []), pics = d.cards.every(x => x.art), box = el('div',pics ? 'k-tiles' : 'k-list'); box.style.setProperty('--n',d.cards.length)
    if (!pics && api.scene.art) frame.append(api.visual(api.scene.art))
    const tiles = d.cards.map((x,i) => { const b = el('button',pics ? 'k-tile' : 'k-line'); b.type = 'button'; if (pics) b.append(api.visual(x.art)); b.append(el('span',null,t(x.t))); b.onclick = () => tap(i); box.append(b); return b })
    ;(pics ? frame : controls).append(box); const ok = button('t-choice main',d.button ? t(d.button) : w('check'),() => check()), n = el('b','k-num'); ok.append(n); controls.append(ok)
    const draw = () => { tiles.forEach((b,i) => b.setAttribute('aria-pressed',String(on.has(i)))); n.textContent = on.size+'/'+need; ok.classList.toggle('main',on.size === need) }
    const tap = i => { if (on.has(i)) on.delete(i); else { if (on.size === need) on.delete([...on][0]); on.add(i) } api.sound('click'); api.say(null); api.save({on:[...on]}); draw() }
    const check = () => { if (on.size < need) return api.say(need === 2 ? W.two : ['Pehle chuno: '+on.size+'/'+need,'Choose first: '+on.size+'/'+need]); const bad = [...on].find(i => !d.cards[i].ok); if (bad == null) { api.sound('latch'); api.win() } else { api.miss(d.cards[bad].why); on.delete(bad); draw() } }
    draw(); return {solve() { on.clear(); d.cards.forEach((x,i) => { if (x.ok) tap(i) }); check() },tool() { const i = d.cards.findIndex((x,k) => !x.ok && !tiles[k].disabled); if (i < 0) return false; if (on.has(i)) tap(i); tiles[i].disabled = true; tiles[i].classList.add('m-out'); return true }}
  }
  K.link = api => {
    const {frame,data:d} = api, ids = d.cards, box = el('div','k-board'+(ids.length === 4 || ids.length === 2 ? ' four' : '')); box.style.setProperty('--n',ids.length); frame.append(box); const NS = 'http://www.w3.org/2000/svg', svg = document.createElementNS(NS,'svg'); svg.setAttribute('class','k-thread-line'); let sel = null, over = false
    const cards = ids.map((id,i) => { const e = api.evidence(id), b = el('button','k-pin'); b.type = 'button'; b.style.rotate = [-2,1.500,-1,2,-1.500,1][i%6]+'deg'; if (e) b.append(thumb(e),el('span',null,t(e.title))); b.onclick = () => tap(i); box.append(b); return b }); box.append(svg)
    const thread = (a,b,good) => { const r = box.getBoundingClientRect(), p = [a,b].map(i => { const q = cards[i].getBoundingClientRect(); return [q.x-r.x+q.width/2,q.y-r.y+8] }), l = document.createElementNS(NS,'path'); l.setAttribute('d','M'+p[0]+' Q'+[(p[0][0]+p[1][0])/2,(p[0][1]+p[1][1])/2+16]+' '+p[1]); l.setAttribute('class',good ? 'good' : 'bad'); svg.append(l); if (!good) setTimeout(() => l.remove(),700) }
    const tap = i => { if (over) return; if (sel === i) sel = null; else if (sel == null) sel = i; else { const good = d.pair.includes(ids[i]) && d.pair.includes(ids[sel]); thread(sel,i,good); if (good) { over = true; api.sound('sting'); if (d.say) api.say(d.say); api.later(() => api.win(),1000) } else api.miss(d.wrong || W.nothing); sel = null } if (!over) api.sound('click'); cards.forEach((b,k) => b.setAttribute('aria-pressed',String(k === sel || over && d.pair.includes(ids[k])))) }
    return {solve() { sel = null; tap(ids.indexOf(d.pair[0])); tap(ids.indexOf(d.pair[1])) },tool() { const i = ids.findIndex((x,k) => !d.pair.includes(x) && !cards[k].disabled); if (i < 0) return false; cards[i].disabled = true; cards[i].classList.add('m-out'); return true }}
  }
  K.sort = api => {
    const {frame,controls,data:d,button} = api; let line = api.part.line || d.cards.map((_,i) => i), done = api.part.done || 0
    if (api.scene.art) frame.append(api.visual(api.scene.art)); const zone = el('div','k-sort'); zone.append(el('b','l',t(d.left)),el('b','r',t(d.right))); frame.append(zone); const stack = el('div','k-stack'); zone.append(stack); const row = el('div','k-two'); row.append(button('t-choice','‹ '+t(d.left),() => send('left')),button('t-choice',t(d.right)+' ›',() => send('right'))); const n = el('b','k-count'); controls.append(row,n)
    let card
    const deal = () => { n.textContent = progress(done,d.cards.length); stack.replaceChildren(); if (!line.length) { api.later(() => api.win(),350); return } if (line[1] != null) stack.append(el('div','k-slip under')); card = el('div','k-slip'); card.append(el('span',null,t(d.cards[line[0]].t))); stack.append(card); let x0 = null, dx = 0; card.onpointerdown = e => { x0 = e.clientX; card.setPointerCapture(e.pointerId) }; card.onpointermove = e => { if (x0 == null) return; dx = e.clientX-x0; card.style.transform = 'translateX('+dx+'px) rotate('+dx/18+'deg)'; zone.dataset.lean = dx < -28 ? 'left' : dx > 28 ? 'right' : '' }; card.onpointerup = () => { zone.dataset.lean = ''; if (Math.abs(dx) > 52) send(dx < 0 ? 'left' : 'right'); else card.style.transform = ''; x0 = null; dx = 0 } }
    const send = side => { if (!line.length) return; const i = line[0], x = d.cards[i], good = x.side === side; card.classList.add('fly-'+side); if (good) { line = line.slice(1); done++; api.sound('whoosh'); api.buzz(10); api.say(null) } else { line = [...line.slice(1),i]; api.miss(x.why || W.nothing) } api.save({line,done}); if (api.fast) deal(); else setTimeout(() => frame.isConnected && deal(),190) }
    deal(); return {solve() { let guard = 0; while (line.length && guard++ < 40) send(d.cards[line[0]].side) },tool() { if (!line.length) return false; send(d.cards[line[0]].side); return true }}
  }
  K.lock = api => {
    const {frame,controls,data:d,button} = api; if (d.paper) paperIn(api,d.paper); else frame.append(api.visual(api.scene.art || {art:'phoneMysa'})); let code = ''
    if (d.pad === 'words') { const box = el('div','k-list'); const bs = d.words.map((x,i) => { const b = el('button','k-line'); b.type = 'button'; b.append(el('span',null,t(x))); b.onclick = () => { if (i === d.answer) { b.classList.add('good'); api.sound('latch'); api.later(() => api.win(),500) } else api.miss(d.why?.[i] || d.wrong) }; box.append(b); return b }); if (d.label) controls.append(el('p','k-tip',t(d.label))); controls.append(box); return {solve() { bs[d.answer].click() },tool() { const i = bs.findIndex((b,k) => k !== d.answer && !b.disabled); if (i < 0) return false; bs[i].disabled = true; bs[i].classList.add('m-out'); return true }} }
    const len = d.answer.length, view = el('div','k-code'); if (d.label) view.append(el('small',null,t(d.label))); const cells = Array.from({length:len},() => { const i = el('i'); view.append(i); return i }); frame.append(view)
    const pad = el('div','k-keys'); for (const k of '123456789×0✓') { const b = el('button',''); b.type = 'button'; b.textContent = k; b.onclick = () => key(k); pad.append(b) } controls.append(pad)
    const draw = () => cells.forEach((x,i) => { x.textContent = code[i] || '' })
    const key = k => { if (k === '×') code = code.slice(0,-1); else if (k !== '✓' && code.length < len) code += k; api.sound('click'); api.buzz(8); draw(); if (code.length === len) { if (code === d.answer) { view.classList.add('open'); api.sound('latch'); api.later(() => api.win(),500) } else { view.classList.add('no'); api.miss(d.wrong); setTimeout(() => { code = ''; draw(); view.classList.remove('no') },420) } } }
    return {solve() { code = ''; [...d.answer].forEach(key) },tool() { code = d.answer[0]; draw(); return true }}
  }

  // ---- Ears and nerves
  K.listen = api => {
    const {frame,controls,data:d,button} = api; let sel = api.part.sel ?? null, on = false, pos = 0, last = 0; if (api.scene.art) { frame.append(api.visual(api.scene.art)); frame.append(el('div','k-shade')) }
    const cv = el('canvas','k-sound'); cv.width = 800; cv.height = 300; frame.append(cv); const g = cv.getContext('2d'), cap = el('p','k-cap'); cap.textContent = ' '
    const pins = el('div','k-pins'); d.marks.forEach((m,i) => { const b = el('button',''); b.type = 'button'; b.style.left = 6+m.at/d.len*88+'%'; b.textContent = i+1; b.setAttribute('aria-label',t(m.t) || String(i+1)); b.onclick = () => choose(i); pins.append(b) }); frame.append(pins)
    const go = button('t-choice',w('play'),() => { on = !on; if (on && pos >= d.len) pos = 0; last = 0; go.firstChild.textContent = w(on ? 'stop' : 'play') }), ok = button('t-choice main',w('thisone'),() => check()); const row = el('div','k-two'); row.append(go,ok); controls.append(cap,row)
    const shape = Array.from({length:200},(_,i) => { const x = i/200*d.len; return .05+.03*Math.abs(Math.sin(i*2.300))+d.marks.reduce((s,m) => s+Math.exp(-(((x-m.at)/(d.len*.012))**2))*(m.loud || .7)*(.55+.45*Math.abs(Math.sin(i*1.900))),0) })
    const choose = i => { sel = i; api.save({sel}); pos = Math.max(0,d.marks[i].at-.25); api.sound(d.marks[i].kind); cap.textContent = (i+1)+'. '+(t(d.marks[i].t) || ''); [...pins.children].forEach((b,j) => b.setAttribute('aria-pressed',String(i === j))) }
    const check = () => { if (sel == null) return api.say(['Pehle koi awaaz chuno.','Pick a sound first.']); if (TK.list(d.ok).includes(sel)) { api.sound('latch'); api.win() } else api.miss(d.why?.[sel] || d.miss) }
    api.raf(x => { if (on) { if (last) { const old = pos; pos += (x-last)/1000; d.marks.forEach((m,i) => { if (m.at > old && m.at <= pos) { api.sound(m.kind); if (m.kind === 'buzz') api.later(() => api.buzz([140,90,140]),1000); cap.textContent = (i+1)+'. '+(t(m.t) || '') } }); if (pos >= d.len) { on = false; go.firstChild.textContent = w('play') } } last = x } g.clearRect(0,0,800,300); for (let i=0;i<200;i++) { const h = Math.min(1,shape[i])*230, px = 48+i*3.520; g.fillStyle = i/200*d.len < pos ? '#f3bf72' : '#ffffff55'; g.fillRect(px,150-h/2,2.200,h) } const px = 48+pos/d.len*704; g.fillStyle = '#ffe3ae'; g.fillRect(px,20,2,260) })
    if (sel != null) choose(sel)
    return {solve() { choose(TK.list(d.ok)[0]); check() },tool() { const i = d.marks.findIndex((_,k) => !TK.list(d.ok).includes(k) && !pins.children[k].disabled); if (i < 0) return false; pins.children[i].disabled = true; pins.children[i].classList.add('m-out'); if (sel === i) sel = null; return true }}
  }
  K.hold = api => {
    const {frame,controls,data:d} = api; if (api.scene.art) frame.append(api.visual(api.scene.art)); const ring = el('div','k-hold'); ring.append(el('b')); frame.append(ring); if (d.breath) frame.classList.add('k-breath'); const marks = (d.marks || []).map(m => { const i = el('i','k-mark'); i.style.rotate = m.at*360+'deg'; ring.append(i); return {...m} }); let beat = 0; const b = el('button','t-choice main k-press-hold'); b.type = 'button'; b.append(el('span',null,t(d.label) || w('hold'))); controls.append(b)
    let down = false, p = 0, last = 0, over = false, sx = 0, sy = 0
    const drop = () => { if (!down || over) return; down = false; b.classList.remove('on'); api.pulse(false); if (p > .04) { for (const m of marks) m.hit = false; p = Math.max(0,p-.35); api.miss(d.slip) } }
    b.onpointerdown = e => { if (over) return; down = true; last = 0; sx = e.clientX; sy = e.clientY; b.setPointerCapture(e.pointerId); b.classList.add('on'); api.pulse(true); api.say(null) }
    b.onpointermove = e => { if (down && Math.hypot(e.clientX-sx,e.clientY-sy) > 64) drop() }; b.onpointerup = b.onpointercancel = drop; b.oncontextmenu = e => e.preventDefault()
    if (api.scene.actions?.length) api.put()
    b.onkeydown = e => { if (e.key === 'Enter' && !e.repeat) { down = true; last = 0; b.classList.add('on') } }; b.onkeyup = e => { if (e.key === 'Enter') drop() }
    const end = () => { over = true; down = false; api.pulse(false); ring.classList.add('done'); if (d.burst) { for (let i=0;i<34;i++) api.later(() => { api.sound('note'); api.buzz(12); frame.style.translate = (i%2 ? 2 : -2)+'px 0' },2900*Math.pow(i/34,.55)); api.later(() => { frame.style.translate = '' },3000); return api.later(() => { api.sound('note'); api.buzz(60); api.win() },4300) } api.sound('breath'); if (d.breath) { api.buzz([90,40,60,40,30,60,16]); frame.style.setProperty('--in',0) } api.win() }
    api.raf(x => { if (down && last) p += (x-last)/1000/d.sec; if (down && d.breath) { beat += last ? x-last : 0; if (beat > 1050+p*500) { beat = 0; api.sound('heart'); api.buzz(18) } } for (const m of marks) if (!m.hit && p >= m.at) { m.hit = true; api.say(m.t); frame.classList.add('k-dim'); api.later(() => frame.classList.remove('k-dim'),900) } last = x; ring.style.setProperty('--p',Math.min(1,p)); if (d.breath) frame.style.setProperty('--in',down ? Math.min(1,p*1.15) : 0); if (p >= 1 && !over) end() })
    return {solve() { p = 1; if (!over) end() },stop() { api.pulse(false) }}
  }
  K.beat = api => {
    const {frame,controls,data:d,button} = api; if (api.scene.art) frame.append(api.visual(api.scene.art)); let zone = [...d.zone], pos = 0, over = false, tries = 0
    const bar = el('div','k-beat'), z = el('i','zone'), m = el('i','mark'); bar.append(z,m); if (d.label) bar.append(el('small',null,t(d.label))); frame.append(bar); const b = button('t-choice main',t(d.button),() => hit()); controls.append(b)
    const gold = el('i','gold'), mid = () => { const c = (zone[0]+zone[1])/2, h = Math.min((zone[1]-zone[0])/2,(zone[1]-zone[0])*.13*TK.meta.perfectWide()); return [c-h,c+h] }; if (api.scored) bar.insertBefore(gold,m)
    const draw = () => { z.style.left = zone[0]*100+'%'; z.style.width = (zone[1]-zone[0])*100+'%'; const g = mid(); gold.style.left = g[0]*100+'%'; gold.style.width = (g[1]-g[0])*100+'%' }
    api.raf(x => { pos = .5-.5*Math.cos(x/1000*(d.speed || 1.200)*(1-.12*Math.min(4,tries))*Math.PI/1.200); m.style.left = pos*100+'%' })
    const hit = force => { if (over) return; if (force === true || pos >= zone[0] && pos <= zone[1]) { over = true; bar.classList.add('good'); api.sound('latch'); api.buzz([20,30,40]); const g = mid(); if (api.scored && force !== true && pos >= g[0] && pos <= g[1]) { api.perfect(); api.later(() => api.win(),1100) } else api.win() } else { const early = pos < zone[0], off = early ? zone[0]-pos : pos-zone[1]; tries++; zone = [Math.max(0,zone[0]-.035),Math.min(1,zone[1]+.035)]; draw(); api.miss(d.miss); if (off < .12) api.near('Bas zara sa chook gaya!','So close!') } }
    draw(); return {solve() { hit(true) }}
  }
  K.route = api => {
    const {frame,controls,data:d,button} = api, NS = 'http://www.w3.org/2000/svg'; if (api.scene.art) { frame.append(api.visual(api.scene.art)); frame.append(el('div','k-shade')) } const box = el('div','k-map'), svg = document.createElementNS(NS,'svg'); svg.setAttribute('viewBox','0 0 100 56.25'); box.append(svg); frame.append(box)
    const by = Object.fromEntries(d.nodes.map(n => [n.id,n])); const path = (a,b,cls) => { const l = document.createElementNS(NS,'line'); l.setAttribute('x1',by[a].x); l.setAttribute('y1',by[a].y*.5625); l.setAttribute('x2',by[b].x); l.setAttribute('y2',by[b].y*.5625); l.setAttribute('class',cls); svg.append(l); return l }
    d.edges.forEach(([a,b]) => path(a,b,'road')); let walk = api.part.walk || [d.path[0]], over = false, drawn = []
    const dots = d.nodes.map(n => { const b = el('button','k-node'); b.type = 'button'; b.style.left = n.x+'%'; b.style.top = n.y+'%'; b.append(el('i'),el('span',null,t(n.t))); if (n.y > 70) b.classList.add('up'); if (n.x > 80) b.classList.add('lefty'); if (n.x < 18) b.classList.add('righty'); b.onclick = () => tap(n.id); box.append(b); return b })
    const draw = () => { drawn.forEach(x => x.remove()); drawn = []; for (let i=1;i<walk.length;i++) drawn.push(path(walk[i-1],walk[i],'walk')); dots.forEach((b,i) => { b.classList.toggle('on',walk.includes(d.nodes[i].id)); b.classList.toggle('here',walk.at(-1) === d.nodes[i].id) }) }
    const tap = id => { if (over) return; const last = walk.at(-1); if (id === last) { if (walk.length > 1) walk.pop() } else if (!d.edges.some(e => e.includes(id) && e.includes(last))) return api.sound('tick'); else walk.push(id); api.sound('step'); api.save({walk}); draw(); if (id === d.path.at(-1)) { if (walk.join() === d.path.join()) { over = true; api.sound('latch'); api.later(() => api.win(),600) } else { api.later(() => { walk = [d.path[0]]; api.save({walk}); draw(); api.miss(d.wrong || W.nothing) },350) } } }
    draw(); return {solve() { walk = [d.path[0]]; d.path.slice(1).forEach(tap) }}
  }

  // ---- Seal a guess
  K.bet = api => {
    const {controls,data:d,button} = api; let pick = null; const box = el('div','k-bet'); box.append(el('p','k-tip',t(d.ask))); const list = el('div','k-suspects'); const items = d.who ? d.who.map(id => [id,api.person(id)]) : d.options.map((x,i) => [String(i),{name:x,opt:true}])
    const bs = items.map(([id,p]) => { const b = el('button','k-suspect'+(p.opt ? ' wide' : '')); b.type = 'button'; if (!p.opt) b.append(face(p,'mid')); b.append(el('span',null,t(p.name))); b.onclick = () => { pick = id; api.sound('click'); bs.forEach(x => x.setAttribute('aria-pressed',String(x === b))); ok.disabled = false }; list.append(b); return b })
    const ok = button('t-choice main',w('seal'),() => { if (pick == null) return; box.classList.add('sealed'); api.sound('slam'); api.buzz(40); api.say(d.seal || TK.words.sealed); ok.hidden = true; api.later(() => api.win({set:{['bet_'+d.key]:pick}}),1100) },'seal'); ok.append(el('span',null,w('seal'))); ok.disabled = true; box.append(list,ok); controls.append(box)
    return {solve() { bs[0].click(); ok.click() }}
  }
})()
