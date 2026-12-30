// Chapter 5: the six calls, the seventh phone, cutting in on the doctor, the stamp, the pen, the hook. And the drawings that belong to them.
;(() => {
  'use strict'
  const NS = 'http://www.w3.org/2000/svg'
  const svg = (tag,o = {},kids = []) => { const n = document.createElementNS(NS,tag); for (const [k,v] of Object.entries(o)) n.setAttribute(k,v); n.append(...kids); return n }
  const el = (...a) => TAREEKH.el(...a), t = x => TAREEKH.t(x)

  // ───────── The six calls
  TAREEKH.play('c05_ring', api => {
    const {frame,controls,data:d} = api, N = d.calls.length, page = frame.closest('.t-page')
    const HOLD = [2.2,2,3,2.6,2.4,16], LAMP = [1,.88,.74,.6,.46,.34,.16]
    let n = Math.min(N,api.part.done || d.from || 0), phase = 'idle', p = 0, last = 0, since = 0, beat = 0, downAt = 0, extra = 0, told = {}, sx = 0, sy = 0, lamp = LAMP[n], over = false

    // The ward: one photograph and four lights that can be turned up and down.
    const room = el('div','c05w'), inn = el('div','c05w-in'); room.append(inn); frame.append(room)
    const layer = (id,cls) => { const i = api.photo(id,cls); inn.append(i); return i }
    layer('c05_ward','w0'); const batti = layer('c05_batti','lit'), daftar = layer('c05_daftar','lit'), darwaza = layer('c05_darwaza','lit'), spot = el('i','c05w-spot'); inn.append(spot)
    const hand = (w,l,c) => svg('line',{x1:0,y1:l*.16,x2:0,y2:-l,stroke:c,'stroke-width':w,'stroke-linecap':'round'})
    const hh = hand(5.5,27,'#15161a'), mm = hand(3.8,41,'#15161a'), ss = hand(1.3,43,'#c8402c')
    inn.append(svg('svg',{viewBox:'-50 -50 100 100',class:'c05w-clock'},[hh,mm,ss,svg('circle',{r:3.4,fill:'#15161a'})]))
    const cord = svg('path',{class:'c05w-cord'}), shine = svg('path',{class:'c05w-cord shine'}); inn.append(svg('svg',{viewBox:'0 0 1000 562.5',class:'c05w-wire'},[cord,shine]))
    const chonga = layer('c05_chonga','c05w-hand'), rings = el('div','c05w-rings'); inn.append(rings)
    const num = el('div','c05w-num'), numb = el('b',null,''), nums = el('small',null,'sec'); num.append(numb,nums); frame.append(num)
    const dead = el('div','c05w-dead',t(d.dead)); frame.append(dead)
    const bill = el('div','c05w-bill'), slots = d.calls.map(() => { const s = el('span'); bill.append(s); return s }); frame.append(bill)

    // Under the picture: her words, then one button.
    const lata = el('div','c05-lata'), b = el('button','t-choice main k-press-hold'); b.type = 'button'; const label = el('span',null,t(d.button)); b.append(label); lata.hidden = true; controls.append(lata,b)
    const say = pair => { lata.hidden = !pair; lata.replaceChildren(); if (pair) { const c = api.copy([pair]); c.firstChild.classList.add('in'); lata.append(c) } }

    const fit = () => { const all = frame.getBoundingClientRect(); if (!all.width) return; const r = {width:all.width,height:all.height-bill.getBoundingClientRect().height}; room.style.height = r.height+'px'; const w = Math.max(r.width,r.height*16/9), h = w*9/16; inn.style.width = w+'px'; inn.style.height = h+'px'; inn.style.left = Math.min(0,Math.max(r.width-w,r.width/2-w*.51))+'px'; inn.style.top = (r.height-h)/2+'px' }
    const eye = new ResizeObserver(fit); eye.observe(frame); fit()

    let turnH = 0, turnM = 0, secs = 0
    const clock = (at,ms) => { const [h,m] = at.split(':').map(Number); for (const x of [hh,mm]) x.style.transition = 'transform '+(api.fast ? 0 : ms)+'ms cubic-bezier(.4,0,.2,1)'; turnH = (h%12+m/60)*30; turnM = h*360+m*6; hh.style.transform = 'rotate('+turnH+'deg)'; mm.style.transform = 'rotate('+turnM+'deg)' }
    // Receiver: x, y in per cent of the picture, r in degrees.
    let pos = {x:0,y:0,r:0}, want = {x:0,y:0,r:0}, slow = .16
    const lift = to => { want = to }
    const wire = () => {
      const ax = 246+pos.x*10, ay = 418+pos.y*5.625+Math.sin(pos.r/57)*-60, bx = 243, by = 512, len = Math.hypot(ax-bx,ay-by), sag = Math.max(8,150-len*.42), cx = (ax+bx)/2-sag*.75, cy = (ay+by)/2+sag*.9
      let s = ''; const K = 150, R = Math.max(2.4,8.5-len*.012)
      for (let i=0;i<=K;i++) { const k = i/K, u = 1-k, x = u*u*bx+2*u*k*cx+k*k*ax, y = u*u*by+2*u*k*cy+k*k*ay, a = k*Math.PI*2*25; s += (i ? 'L' : 'M')+(x+Math.cos(a)*R*.8).toFixed(1)+' '+(y+Math.sin(a)*R).toFixed(1) }
      cord.setAttribute('d',s); shine.setAttribute('d',s)
    }
    const pose = () => { const jx = phase === 'ring' || phase === 'let' ? shake*(Math.random()-.5) : 0; chonga.style.transform = 'translate('+(pos.x/28.27*100+jx)+'%,'+(pos.y/14.19*100+jx*2)+'%) rotate('+(pos.r+jx*.5)+'deg)'; wire() }
    let shake = 0
    const lampTo = x => { lamp = x }
    const show = () => { slots.forEach((s,i) => { const c = d.calls[i], on = i < n; if (on && !s.childNodes.length) s.append(el('b',null,c.at),el('i',null,c.sec+' sec'),el('i',null,'Rs 0')); s.classList.toggle('on',on) }); inn.style.setProperty('--near',1+n*.026) }
    const ringOnce = quiet => { api.sound('ringback'); api.buzz(quiet ? 18 : 30); shake = 2.6; const r = el('i'); rings.append(r); setTimeout(() => r.remove(),1500); if (n === 5) lamp = Math.max(.2,lamp-.012) }
    const mood = k => { room.className = 'c05w'+(k ? ' q'+k : '') }

    // First press: the page becomes the ward, and the button must not move under the thumb.
    const enter = y => {
      if (page.classList.contains('c05-live')) return
      page.classList.add('c05-live'); lata.style.minHeight = '0px'; const h = lata.getBoundingClientRect().height; lata.style.minHeight = Math.max(60,h+y-b.getBoundingClientRect().top)+'px'
    }

    const press = () => {
      if (over || phase !== 'idle' || n >= N) return
      const c = d.calls[n], six = n === 5, y = b.getBoundingClientRect().top
      say(c.say); enter(y); api.say(null); phase = 'ring'; last = 0; since = 99; downAt = performance.now(); extra = 0; if (!six) p = 0
      b.classList.add('on'); clock(c.at,400); mood(n+1); dead.classList.remove('on'); num.classList.add('on'); numb.textContent = Math.floor(p*c.sec); slow = .16
      lift(n === 2 ? {x:21,y:-21,r:-17} : n === 1 ? {x:3,y:-27,r:-24} : {x:4,y:-16,r:-13})
      if (n === 1) api.sound('breath')
      if (n === 2) { api.sound('step'); api.later(() => api.sound('step'),420); api.later(() => api.sound('step'),840) }
      if (n === 3) { daftar.style.opacity = 1; api.later(() => api.sound('voice'),380) }
      if (n === 4) { api.sound('bell'); api.later(() => api.sound('bell'),850); spot.classList.add('on') }
      if (six) api.pulse(1100)
    }
    const release = () => {
      if (phase === 'let') return finish()
      if (phase !== 'ring') return
      b.classList.remove('on'); api.pulse(false); lift({x:0,y:0,r:0}); num.classList.remove('on'); shake = 0
      if (n === 5) { phase = 'idle'; say(d.early); return }
      const tap = performance.now()-downAt < 350; phase = 'idle'; p = 0; mood(0); daftar.style.opacity = 0; spot.classList.remove('on')
      if (tap) api.say(d.slip); else api.miss(d.slip)
    }
    const finish = () => {
      if (over) return
      const i = n, six = i === 5; phase = 'dead'; shake = 0; p = 0; api.pulse(false); b.classList.remove('on'); b.disabled = true; label.textContent = t(d.button)
      api.sound(six ? 'latch' : 'click'); slow = six ? .05 : .2; lift({x:0,y:0,r:0}); num.classList.remove('on'); daftar.style.opacity = 0; spot.classList.remove('on'); mood(six ? 6 : 0)
      n++; api.save({done:n}); lamp = LAMP[n]; show(); if (!six) dead.classList.add('on')
      if (n >= N) return api.later(end,six ? 1500 : 200)
      api.later(() => { phase = 'idle'; b.disabled = false; dead.classList.remove('on') },i === 4 ? 1500 : i === 3 ? 1100 : 620)
    }
    const end = () => {
      if (over) return
      over = true; b.hidden = true; mood(7); clock('02:16',1700); say(null)
      api.later(() => { darwaza.style.opacity = 1; api.sound('door'); say(d.over); api.later(() => api.win(),2300) },api.fast ? 10 : 1500)
    }

    api.raf(x => {
      const dt = last ? Math.min(.1,(x-last)/1000) : 0; last = x
      for (const k of ['x','y','r']) pos[k] += (want[k]-pos[k])*slow
      shake *= .93; pose()
      const flick = n === 5 && phase !== 'idle' ? .92+.08*Math.sin(x/90)*Math.sin(x/37) : 1; const now = +(batti.dataset.o || lamp), to = now+(lamp-now)*.06; batti.dataset.o = to; batti.style.opacity = to*flick
      if (phase !== 'ring' && phase !== 'let') return
      const c = d.calls[n], six = n === 5
      if (!c) return
      since += dt
      const gap = phase === 'let' ? 2.6 : six ? 2.4 : .9, quietNow = six && p*16 > 7.6 && p*16 < 11.4
      if (since >= gap && !quietNow && !(n === 4 && p < .3)) { since = 0; ringOnce(six) }
      if (phase === 'ring') {
        const was = Math.floor(p*c.sec); p += dt/HOLD[n]; const now = Math.min(c.sec,Math.floor(p*c.sec)); numb.textContent = now
        secs += six ? dt*6 : dt*6*c.sec/HOLD[n]; ss.style.transform = 'rotate('+secs+'deg)'
        if (six && now !== was) api.sound('tick')
        if (six && now >= 9 && !told.hope) { told.hope = true; api.sound('click'); say(d.hope); lamp = .62 }
        if (six && now >= 12 && !told.no) { told.no = true; lamp = .3 }
        if (p >= 1) { if (!six) return finish(); phase = 'let'; p = 1; numb.textContent = c.sec; api.buzz(60); say(d.sixteen); label.textContent = t(d.let); extra = 0 }
      } else { extra += dt; if (extra > 5 && !told.stay) { told.stay = true; say(d.stay) } if (extra > 13) finish() }
    })

    b.onpointerdown = e => { sx = e.clientX; sy = e.clientY; try { b.setPointerCapture(e.pointerId) } catch {} press() }
    b.onpointermove = e => { if (phase === 'ring' && Math.hypot(e.clientX-sx,e.clientY-sy) > 90) release() }
    b.onpointerup = b.onpointercancel = release; b.oncontextmenu = e => e.preventDefault()
    b.onkeydown = e => { if ((e.key === 'Enter' || e.key === ' ')) { e.preventDefault(); if (!e.repeat) press() } }; b.onkeyup = e => { if (e.key === 'Enter' || e.key === ' ') release() }
    b.onblur = release

    clock(n ? d.calls[Math.min(N,n)-1].at : '01:38',0); show(); pose(); batti.style.opacity = lamp
    if (n >= N) api.later(end,200); else if (n) { say(d.calls[n-1].say); enter(b.getBoundingClientRect().top); label.textContent = t(d.button) }
    return {solve() { if (over) return; phase = 'dead'; lift({x:0,y:0,r:0}); num.classList.remove('on'); n = N; api.save({done:n}); lamp = LAMP[N]; show(); end() },stop() { eye.disconnect(); api.pulse(false); page.classList.remove('c05-live') }}
  })

  // ───────── The list on paper. Shared by the pen and by five pictures.
  const leaf = cls => { const box = el('div','c05k '+cls), p = el('div','c05k-p'); box.append(p); p.append(el('b','c05k-head','Court Room 6')); return [box,p] }
  const row = (no,name,date,cls = '') => { const r = el('div','c05k-row '+cls); r.append(el('i',null,no),el('span',null,name),el('em',null,date)); return r }
  const nib = () => { const s = svg('svg',{viewBox:'0 0 120 120',class:'c05-nib'}); s.innerHTML = '<defs><linearGradient id="c05g" x1="0" y1="0" x2="1" y2="1"><stop offset="0" stop-color="#fff0bd"/><stop offset=".45" stop-color="#d79d43"/><stop offset="1" stop-color="#7a4c16"/></linearGradient><linearGradient id="c05h" x1="0" y1="0" x2="1" y2="1"><stop offset="0" stop-color="#4b5058"/><stop offset=".4" stop-color="#14161a"/><stop offset="1" stop-color="#000"/></linearGradient></defs><path d="M2 118 L16 82 Q30 62 47 55 L65 73 Q58 90 38 104 Z" fill="url(#c05g)"/><path d="M2 118 L38 82" stroke="#3a240a" stroke-width="1.6"/><circle cx="39" cy="81" r="3.4" fill="#2a1a08"/><path d="M45 53 L67 75 L80 66 L54 40 Z" fill="#caa15a"/><path d="M52 42 L78 68 L128 26 L128 -14 Z" fill="url(#c05h)"/>'; return s }

  TAREEKH.play('c05_pen', api => {
    const {frame,controls,data:d} = api, page = frame.closest('.t-page'), chars = [...d.name]
    let p = Math.min(.999,api.part.p || 0), down = false, last = 0, over = false, shown = -1, saved = 0, heart = false; const heard = new Set(d.echo.map((e,i) => p > e.at ? i : -1))
    const [box,paper] = leaf('pen'); frame.append(box)
    const old = row('3.','Lata Pawar','29 Feb','gone'), mine = row(t(d.line),'',t(d.date),'mine'), below = row('4.','Narmada Salunke','4 March','far'); paper.append(old,mine,below)
    const line = mine.querySelector('span'), letters = chars.map(c => { const s = el('u',null,c === ' ' ? '\u00a0' : c); line.append(s); return s })
    const echo = el('div','c05k-echo'); box.append(echo); const pen = nib(), dark = el('i','c05-nibshade'); box.append(dark,pen)
    const b = el('button','t-choice main k-press-hold c05-write'); b.type = 'button'; const label = el('span',null,t(p ? d.more : d.button)); b.append(label); controls.append(b)
    api.put(); setTimeout(() => { if (frame.isConnected) api.arrive() },60)
    const place = up => {
      const k = Math.min(chars.length-1e-4,p*chars.length), i = Math.floor(k), f = k-i, a = letters[i].getBoundingClientRect(), r = box.getBoundingClientRect(); if (!r.width) return
      const w = Math.sin(k*9.5)*a.height*.13+Math.sin(k*4.1)*a.height*.05, x = a.x-r.x+a.width*f, y = a.y-r.y+a.height*.70+(down ? w : 0), h = up ? r.width*.035 : 0
      pen.style.transform = 'translate('+(x+h*.5)+'px,'+(y-h)+'px)'; dark.style.transform = 'translate('+x+'px,'+y+'px) scale('+(up ? 1.25 : 1)+')'
      letters.forEach((s,j) => { s.style.clipPath = j < i ? 'none' : j > i ? 'inset(0 100% 0 0)' : 'inset(-20% '+(100-f*100)+'% -20% -10%)'; s.classList.toggle('dry',j < i-1) })
    }
    const think = i => { heard.add(i); echo.textContent = t(d.echo[i].t); echo.classList.remove('on'); void echo.offsetWidth; echo.classList.add('on') }
    const advance = x => {
      p = Math.min(1,x); const i = Math.floor(p*chars.length); if (i !== shown) { shown = i; if (chars[i-1] && chars[i-1] !== ' ') { api.sound('type'); api.buzz(9) } if (p > .02 && !api.flags.c5_shuru) api.set('c5_shuru') }
      d.echo.forEach((e,k) => { if (!heard.has(k) && p >= e.at) think(k) })
      if (!heart && p > .5) { heart = true; api.pulse(true) }
      if (p >= 1) finish()
    }
    const finish = () => { if (over) return; over = true; down = false; b.disabled = true; api.choices.replaceChildren(); api.pulse(false); line.append(el('u','dot','.')); letters.forEach(s => { s.style.clipPath = 'none' }); pen.classList.add('off'); dark.classList.add('off'); api.save({p:1}); api.sound('slam'); api.later(() => api.win(),900) }
    const press = () => { if (over || down) return; down = true; last = 0; b.classList.add('on'); api.say(null) }
    const drop = () => { if (!down || over) return; down = false; b.classList.remove('on'); heart = false; api.pulse(false); label.textContent = t(d.more); api.save({p}); api.say(d.pause) }
    b.onpointerdown = e => { try { b.setPointerCapture(e.pointerId) } catch {} press() }; b.onpointerup = b.onpointercancel = b.onblur = drop; b.oncontextmenu = e => e.preventDefault()
    b.onkeydown = e => { if (e.key === 'Enter' || e.key === ' ') { e.preventDefault(); if (!e.repeat) press() } }; b.onkeyup = e => { if (e.key === 'Enter' || e.key === ' ') drop() }
    api.raf(x => { if (down && last) { advance(p+(x-last)/1000/d.sec); if (x-saved > 500 && !over) { saved = x; api.save({p}) } } last = x; if (!over) place(!down) })
    shown = Math.floor(p*chars.length); place(true)
    return {solve() { advance(1) },stop() { api.pulse(false) }}
  })

  // ───────── 11:07. The same sixteen seconds, and this time the phone is yours.
  TAREEKH.play('c05_ghanti', api => {
    const {frame,controls,data:d} = api
    const room = el('div','c05g'), pic = api.photo('c05_lata','c05g-pic'), glow = el('i','c05g-glow'), num = el('div','c05w-num on'), numb = el('b',null,'0'); num.append(numb,el('small',null,'sec')); const dead = el('div','c05w-dead',t(d.dead)); const who = api.person('lata'), call = el('div','c05g-call'); call.append(el('small',null,t(['Phone aa raha hai','Incoming call'])),api.face(who,'mid'),el('b',null,t(who.name))); room.append(pic,glow); frame.append(room,call,num,dead); frame.closest('.t-page').classList.add('c05-call')
    let sec = 0, last = 0, since = 9, state = 'ring', jolt = 0, light = 0
    api.put(); const later = el('button','t-choice'); later.type = 'button'; later.append(el('span',null,t(d.later))); api.choices.append(later); setTimeout(() => { if (frame.isConnected) api.arrive() },60)
    const stop = () => { if (state === 'dead') return; state = 'dead'; api.choices.replaceChildren(); num.classList.remove('on'); room.classList.add('dead'); call.classList.add('down'); dead.classList.add('on'); api.sound('click'); api.later(() => api.win(),1700) }
    later.onclick = () => { if (state !== 'ring') return; state = 'down'; sec = Math.max(sec,d.sec-3); room.classList.add('down'); call.classList.add('down'); api.sound('latch'); api.choices.replaceChildren() }
    api.raf(x => {
      const dt = last ? Math.min(.1,(x-last)/1000) : 0; last = x; jolt *= .9; light *= .955
      pic.style.transform = 'translate('+((Math.random()-.5)*jolt).toFixed(2)+'px,'+((Math.random()-.5)*jolt).toFixed(2)+'px)'; glow.style.opacity = light
      if (state === 'dead') return
      sec += dt; since += dt; numb.textContent = Math.min(d.sec,Math.floor(sec))
      if (since >= 2 && sec < d.sec-.5) { since = 0; jolt = state === 'down' ? 1.6 : 5; light = state === 'down' ? .15 : 1; if (state === 'ring') api.sound('ring'); api.buzz([50,60,50]) }
      if (sec >= d.sec && (api.timerOn || state === 'down')) stop()
    })
    return {solve() { if (state === 'dead') return; if (Math.random() < .5) api.choose(0); else stop() }}
  })

  // ───────── 19:16. He does not stop talking. Cut in while the lie is still in the air.
  TAREEKH.play('c05_kaato', api => {
    const {frame,controls,data:d,button} = api, who = api.person(d.who)
    let i = api.part.line || 0, p = 0, last = 0, rest = 0, over = false
    const box = el('div','c05s'), inn = el('div','c05s-in'); inn.append(api.photo('c05_speaker')); const wave = el('i','c05s-wave'); inn.append(wave); box.append(inn); frame.append(box,el('b','c05s-name',t(who.name)))
    const say = el('div','c05s-say'), words = el('p'), bar = el('i'), dots = el('div','c05s-dots'); d.lines.forEach(() => dots.append(el('i'))); say.append(words,bar,dots); frame.append(say)
    const grid = el('div','c05s-cards'), cards = d.cards.map(id => { const e = api.evidence(id), b = el('button','c05s-card'), th = el('span','k-thumb live'); b.type = 'button'; b.dataset.id = id; th.append(api.visual(e.art)); b.append(th,el('span',null,t(e.title))); b.onclick = () => slam(id,b); grid.append(b); return b })
    const skip = button('t-text-btn',t(d.next),() => { if (!over) { rest = 0; api.say(null); go(i+1) } }); controls.append(grid,skip)
    const go = k => { i = k%d.lines.length; p = 0; api.save({line:i}); words.textContent = '“'+t(d.lines[i].t)+'”'; words.classList.remove('in'); void words.offsetWidth; words.classList.add('in'); [...dots.children].forEach((x,j) => x.classList.toggle('on',j === i)); api.sound('voice') }
    const slam = (id,b) => {
      if (over) return
      const line = d.lines[i]
      if (id === d.proof && line.lie) return win(b)
      b.classList.remove('no'); void b.offsetWidth; b.classList.add('no'); rest = 4.5; api.miss(id === d.proof ? line.no : d.wrong[id])
    }
    const win = b => {
      over = true; api.say(null); frame.closest('.t-page').classList.add('c05-cut'); say.classList.add('cut'); box.classList.add('hit'); bar.style.transform = 'scaleX(0)'; b.classList.add('fly'); api.slam(d.stamp); api.buzz([40,40,90])
      const out = el('div','t-lines k-out'); api.later(() => { controls.replaceChildren(out); let k = 0
        const next = () => { if (k < d.win.length) { const l = api.copy([d.win[k]]).firstChild; l.classList.add('in'); out.append(l); api.sound(k === d.win.length-2 ? 'sting' : 'type'); l.scrollIntoView({block:'nearest',behavior:'instant'}); k++; api.later(next,k === d.win.length-1 ? 1900 : 1150) } else { const n = button('t-choice main k-next',TAREEKH.words.next,() => api.win()); controls.append(n); n.scrollIntoView({block:'nearest',behavior:'instant'}) } }; next() },900)
    }
    api.raf(x => { const dt = last ? Math.min(.1,(x-last)/1000) : 0; last = x; if (over) return; if (rest > 0) { rest -= dt; box.classList.toggle('laugh',rest > 0); return } if (!api.timerOn) return; p += dt/d.sec; bar.style.transform = 'scaleX('+Math.max(0,1-p)+')'; if (p >= 1) { api.say(null); go(i+1) } })
    go(i); if (!api.timerOn) bar.hidden = true
    return {solve() { if (over) return; go(d.lines.findIndex(x => x.lie)); slam(d.proof,cards[d.cards.indexOf(d.proof)]); const press = () => { const b = controls.querySelector('.k-next'); if (b) b.click(); else if (frame.isConnected) setTimeout(press,60) }; press() }}
  })

  // ───────── 19:22. The red stamp that you used on him.
  TAREEKH.play('c05_thappa', api => {
    const {frame,controls,data:d} = api, done = new Set(api.part.done || []); let sel = null, over = false
    const desk = el('div','t-visual desk photo c05t'); desk.style.isolation = 'isolate'; desk.append(api.visual({art:'phoneMysa',x:6,y:96,zoom:1.9})); const paper = api.paper(d.paper); paper.classList.add('tap'); desk.append(paper); frame.append(desk)
    const rows = [...paper.querySelectorAll('.t-paper-body p')], foot = paper.querySelector('footer'), n = el('b','k-count'), grid = el('div','c05t-cards')
    const cards = d.cards.map(id => { const e = api.evidence(id), b = el('button','c05s-card'), th = el('span','k-thumb live'); b.type = 'button'; th.append(api.visual(e.art)); b.append(th,el('span',null,t(e.title))); b.onclick = () => take(id); grid.append(b); return b }); frame.append(n); controls.append(grid)
    const mark = (i,fast) => { const m = el('b','c05t-mark'+(fast ? ' still' : ''),t(d.stamp)); rows[i].classList.add('hit'); rows[i].append(m) }
    const draw = () => { n.textContent = done.size+' / '+d.need; paper.classList.toggle('armed',!!sel); cards.forEach((b,k) => { const id = d.cards[k], used = [...done].some(i => d.proof[i] === id); b.disabled = used; b.classList.toggle('used',used); b.setAttribute('aria-pressed',String(sel === id)) }) }
    const take = id => { if (over) return; sel = sel === id ? null : id; api.sound('paper'); api.buzz(10); api.say(null); draw() }
    const hit = i => {
      if (over || done.has(i)) return
      if (!sel) { api.sound('tick'); return api.say(d.first) }
      if (d.proof[i] !== sel) { rows[i].classList.add('no'); setTimeout(() => rows[i].classList.remove('no'),500); return api.miss(d.why[i] || d.miss) }
      done.add(i); sel = null; api.save({done:[...done]}); mark(i); api.sound('slam'); api.buzz([30,30,70]); api.shake(); api.say(d.hit[i]); draw()
      if (done.size >= d.need) { over = true; api.later(() => api.win(),2600) }
    }
    rows.forEach((r,i) => { r.tabIndex = 0; r.setAttribute('role','button'); r.onclick = () => hit(i); r.onkeydown = e => { if (e.key === 'Enter') hit(i) } })
    if (foot) foot.onclick = () => { api.secret('sahi'); api.sound('tick'); api.say(d.sign) }
    ;[...done].forEach(i => mark(i,true)); draw(); if (done.size >= d.need) { over = true; api.later(() => api.win(),300) }
    return {solve() { for (const [i,id] of Object.entries(d.proof)) if (!done.has(+i)) { sel = null; take(id); hit(+i) } }}
  })

  // ───────── 21:26. Reach out to do up a hook that is already done up.
  TAREEKH.play('c05_hook', api => {
    const {frame,controls,data:d} = api, REACH = .248, SPOT = [56.8,64]
    let v = api.part.open ? 0 : 1, open = !!api.part.open, over = false, from = null, moved = 0
    const box = el('div','c05h'); box.append(api.photo('c05_peeth','c05h-base')); const shade = api.photo('c05_saaya','c05h-cloth'), cloth = api.photo('c05_pallu','c05h-cloth'); box.append(shade,cloth); const ring = el('i','c05h-ring'); ring.style.left = SPOT[0]+'%'; ring.style.top = SPOT[1]+'%'; box.append(ring)
    const was = el('div','c05h-was'); was.append(api.visual({art:'c05_mandir',x:32,y:73,zoom:3.3}),el('b',null,t(d.was))); box.append(was); frame.append(box)
    const pad = el('button','k-pad'); pad.type = 'button'; pad.setAttribute('aria-label',t(d.hold)); frame.append(pad); const tip = el('p','k-tip',t(open ? d.touch : d.hold)); controls.append(tip)
    const lay = () => { const tr = 'translateX('+(-v*19.755).toFixed(3)+'%)'; cloth.style.transform = tr; shade.style.transform = tr }
    const slide = to => { box.classList.add('ease'); v = to; lay(); setTimeout(() => box.classList.remove('ease'),420) }
    const reveal = () => { if (open) return; open = true; slide(0); api.save({open:true}); api.sound('paper'); api.buzz(14); tip.textContent = t(d.touch); api.later(() => ring.classList.add('on'),3200) }
    const touch = (x,y) => { if (over || !open) return; if (Math.hypot(x-SPOT[0],(y-SPOT[1])*.5625) > 11) { api.sound('tick'); return ring.classList.add('on') } over = true; ring.classList.add('on','cold'); box.classList.add('seen'); tip.hidden = true; api.sound('click'); api.buzz(30); api.say(d.found); api.later(() => api.sound('heart'),700); api.later(() => api.win(),2600) }
    pad.onpointerdown = e => { try { pad.setPointerCapture(e.pointerId) } catch {} from = {x:e.clientX,v,open}; moved = 0 }
    pad.onpointermove = e => { if (!from || open) return; const dx = e.clientX-from.x; moved = Math.max(moved,Math.abs(dx)); v = Math.max(0,Math.min(1,from.v-dx/(frame.clientWidth*REACH))); lay(); if (v < .12) reveal() }
    pad.onpointerup = e => { const f = from; from = null; if (!f) return; if (!open) { if (moved < 7) slide(Math.max(0,v-.36)); if (v < .3) reveal(); return } if (!f.open) return; const r = frame.getBoundingClientRect(); touch((e.clientX-r.x)/r.width*100,(e.clientY-r.y)/r.height*100) }
    pad.onpointercancel = () => { from = null }
    pad.onkeydown = e => { if (e.key !== 'Enter' && e.key !== ' ') return; e.preventDefault(); if (open) touch(...SPOT); else reveal() }
    lay(); if (open) ring.classList.add('on')
    return {solve() { reveal(); touch(...SPOT) }}
  })

  // ───────── Drawings
  // The list, five different moments: adhoora, kata, jagah, likha, nahi.
  TAREEKH.art('c05_kagaz',(box,s) => {
    const [n,p] = leaf(s.mode); box.append(n)
    if (s.mode === 'adhoora') { p.append(row('3.','Lata Pawar','29 Feb','mine flat'),row('4.','Narmada Salunke','4 March','far')); p.append(el('b','c05k-stamp',t(['ADHOORA','INCOMPLETE']))) }
    if (s.mode === 'kata') { p.append(row('3.','Lata Pawar','29 Feb','mine flat'),row('4.','Narmada Salunke','4 March','far')); const w = svg('svg',{viewBox:'0 0 400 60',preserveAspectRatio:'none',class:'c05k-cut'},[svg('path',{d:'M4 36 C70 20 120 40 190 27 S320 34 396 20',pathLength:1})]); p.querySelector('.mine').append(w) }
    if (s.mode === 'jagah') p.append(row('3.','Lata Pawar','29 Feb','gone'),row('3.','','29 Feb','mine empty'),row('4.','Narmada Salunke','4 March','far'))
    if (s.mode === 'likha') p.append(row('3.','Lata Pawar','29 Feb','gone'),row('3.','Dr Hemant Wadhwa.','29 Feb','mine ink'),row('4.','Narmada Salunke','4 March','far'))
    if (s.mode === 'nahi') {
      const was = TAREEKH.debug?.route?.filter(x => x.id === 'pen').at(-1)?.part?.p || 0, half = 'Dr Hemant Wadhwa'.slice(0,Math.max(0,Math.floor(was*16))).trim()
      p.append(row('3.','Lata Pawar','29 Feb','gone'),row('3.',s.half ? half || 'Dr Hem' : '','29 Feb','mine ink'+(s.half ? ' cut' : ' empty'))); const pen = nib(); pen.classList.add('lying'); n.append(pen)
    }
  })
  // A whole picture in the 16:9 box, with a very slow push.
  TAREEKH.art('c05_shot',(box,s,c) => { const i = c.photo(s.id,'t-image c05-shot'); i.style.setProperty('--ox',(s.x ?? 50)+'%'); i.style.setProperty('--oy',(s.y ?? 50)+'%'); i.style.setProperty('--z',s.zoom || 1); box.append(i); if (s.fx) return c.fx.weather(box,s.fx) })
  // A photograph in the upper part of a card, so that the words below do not cover what matters in it.
  TAREEKH.art('c05_top',(box,s,c) => { const w = el('div','c05-top'), i = c.photo(s.id,'c05-topimg'); i.style.objectPosition = s.x+'% '+s.y+'%'; i.style.transformOrigin = s.x+'% '+s.y+'%'; i.style.setProperty('--z',s.zoom || 1); w.append(i); box.append(w) })
  // A paper that lies on a photograph.
  TAREEKH.art('c05_mez',(box,s) => { box.classList.add('desk','photo'); box.style.isolation = 'isolate'; box.append(TAREEKH.visual(s.on),TAREEKH.paper(s.paper)) })
  // His photo and the visitors' book on the white cloth.
  TAREEKH.art('c05_kitaab',(box,s,c) => {
    const i = c.photo('c05_haar','t-image'); i.classList.add('c05-near'); box.append(i)
    const b = el('div','c05-book'); b.append(el('header',null,t(s.head))); s.lines.forEach(x => { const [a,w] = t(x).split('|'), p = el('p'); p.append(a,el('b',null,w)); b.append(p) }); box.append(b)
  })
  // Four cameras at the gate: dark in the middle, white at both ends of the bar.
  TAREEKH.art('c05_flash',(box,s,c) => {
    const i = c.photo('view05_2','t-image'); box.append(i); const night = el('i','c05f-dark'), white = el('i','c05f-white'); box.append(night,white)
    const crew = el('div','c05f-crew'); for (const [x,y] of [[20.5,66],[82.5,67]]) { const b = el('i','bulb'); b.style.left = x+'%'; b.style.top = y+'%'; crew.append(b) } crew.append(c.photo('c05_crew')); box.append(crew)
    let id, on = true; const loop = () => { if (!on) return; const m = box.closest('.t-frame')?.querySelector('.k-beat .mark'), x = m ? parseFloat(m.style.left || 50)/100 : .5, e = Math.abs(x-.5)*2, f = Math.max(0,(e-.55)/.45); night.style.opacity = .74-.7*f; white.style.opacity = f > .9 ? (f-.9)*6 : 0; crew.style.setProperty('--f',f); id = requestAnimationFrame(loop) }; loop()
    return () => { on = false; cancelAnimationFrame(id) }
  })
  // A puri on a page of geometry. It swells while the player holds.
  TAREEKH.art('c05_puri',box => {
    const n = el('div','c05p'), head = el('b',null,'D. Raizada · 3 B · Geometry'), mark = el('b','c05p-mark','10/10'); const s = svg('svg',{viewBox:'0 0 400 300'}); s.innerHTML = '<circle cx="200" cy="158" r="88" class="pen"/><path d="M200 158 L288 158 M200 154 v8" class="pen"/><text x="236" y="150">r</text>'; const puri = svg('g',{class:'puri'},[svg('image',{href:TAREEKH.asset('art','c05_puri') || '',x:122,y:80,width:156,height:156})]); s.append(puri); const guru = svg('svg',{viewBox:'0 0 200 300',class:'c05p-guru'}); guru.innerHTML = '<path d="M78 300 L70 150 Q70 112 96 108 Q80 96 82 72 Q84 44 104 44 Q126 46 124 74 Q123 96 110 108 Q138 112 140 150 L134 300Z M136 140 L176 214 L186 40 L191 40 L190 222 L178 228 L128 170Z"/>'
    n.append(head,s,mark,guru); box.append(n)
    let on = true, id; const loop = () => { if (!on) return; const r = box.closest('.t-frame')?.querySelector('.k-hold'), p = r ? parseFloat(r.style.getPropertyValue('--p')) || 0 : 0; n.style.setProperty('--p',p); id = requestAnimationFrame(loop) }; loop()
    return () => { on = false; cancelAnimationFrame(id) }
  })
})()
