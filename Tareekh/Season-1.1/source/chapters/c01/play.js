// Chapter 1 · seven plays of our own and the pictures drawn in code.
;(() => {
  'use strict'
  const TK = TAREEKH, el = (tag,cls,text) => TK.el(tag,cls,text), div = (cls,text) => el('div',cls,text)
  const clamp = (n,a = 0,b = 1) => Math.max(a,Math.min(b,n)), lerp = (a,b,p) => a+(b-a)*p, out = p => 1-Math.pow(1-p,3), smooth = p => p*p*(3-2*p), span = (p,a,b) => clamp((p-a)/(b-a))
  const W = {typing:['likh raha hai…','typing…'], draft:['DRAFT · bheja nahi','DRAFT · not sent'], online:['online','online'], members:['6 log','6 people'], write:['Message likho','Type a message'], kept:['draft saved','draft saved']}
  // A 16:9 photograph that fills its box, with one set of coordinates for everything drawn on it.
  const plate = (x = 50,y = 50,cls = '') => { const hold = div('c01-hold'), p = div('c01-plate '+cls); p.style.left = x+'%'; p.style.top = y+'%'; p.style.translate = '-'+x+'% -'+y+'%'; hold.append(p); hold.plate = p; return hold }
  const canvas = (cls,w,h) => { const c = el('canvas',cls); if (w) { c.width = w; c.height = h } return c }
  // A real picture, dark or out of focus, for a paper or a phone to lie on.
  const ground = (id,x,y,zoom,cls) => { const n = div('c01-ground '+cls), i = TK.photo(id,'t-image'); i.style.objectPosition = i.style.transformOrigin = x+'% '+y+'%'; i.style.setProperty('--z',zoom); n.append(i); return n }
  // The shared paper plays draw their own desk; in this chapter it gets one of these pictures.
  const TABLE = {clocks:() => ground('morning',16,71,1.9,'day'), bill:() => ground('plate',6,96,1.25,'near')}
  for (const k of ['line','redact']) { const was = TK.kit[k]; if (was.c01) continue; TK.kit[k] = api => { const game = was(api); if (api.c.n === 1) { const t = TABLE[api.scene.id]; if (t) api.frame.querySelector('.t-visual.desk')?.prepend(t()) } return game }; TK.kit[k].c01 = true }
  // Runs step(0..1) over ms. Test runs and players who want no motion jump to the end.
  const run = (api,ms,step,done) => {
    let on = true, t0
    if (api.fast || api.calm || ms <= 0) { step(1); done?.(); return () => {} }
    api.raf(t => { if (!on) return; t0 ??= t; const f = clamp((t-t0)/ms); step(f); if (f >= 1) { on = false; done?.() } })
    return () => { on = false }
  }

  // =====================================================================  1 · The curtain
  // Real cloth: every row of it hangs on its own spring. The rows near the thumb follow the thumb, the hem comes late.
  TAREEKH.play('c01_curtain', api => {
    const {frame,data:d} = api, over = !!(api.part.solved || api.part.open), N = 16, BANDS = 46, SEG = 6
    const back = plate(35,60,'c01-behind'); back.plate.append(api.photo(d.back,'t-image'))
    const cv = canvas('c01-cloth'), g = cv.getContext('2d'), cloth = api.photo('c01_velvet')
    const tag = div('c01-tag'); tag.append(api.icon('left'),el('span',null,api.t(d.tag)),api.icon('right'))
    const pad = el('button','k-pad c01-grab'); pad.type = 'button'; pad.setAttribute('aria-label',api.t(d.tag)); frame.append(back,cv,tag,pad)
    const halves = [0,1].map(() => ({x:new Float32Array(N),v:new Float32Array(N)}))
    let w = 0, h = 0, p = over ? 1 : 0, grip = .55, held = false, busy = over, touched = over, heard = over, sx = 0, from = 0, last = 0, far = 0, near = 0
    if (over) halves.forEach(s => s.x.fill(1))
    const size = () => { const r = frame.getBoundingClientRect(), k = Math.min(2,window.devicePixelRatio || 1); if (!r.width) return; w = r.width; h = r.height; cv.width = Math.round(w*k); cv.height = Math.round(h*k); g.setTransform(k,0,0,k,0,0) }
    const at = (s,y) => { const f = clamp(y)*(N-1), i = Math.min(N-2,Math.floor(f)); return lerp(s.x[i],s.x[i+1],f-i) }
    function hang(dt,t) {
      halves.forEach((s,side) => {
        const lead = side === near ? 1 : .82
        for (let k=0;k<N;k++) {
          const y = k/(N-1), close = held ? Math.exp(-Math.pow((y-grip)*3.1,2))*lead : 0
          const breath = touched ? 0 : (.006+.006*Math.sin(t/900+y*2+side))*y
          const K = held ? lerp(70+70*(1-y),2300,close) : lerp(170,40,y), D = held ? lerp(12,96,close) : lerp(17,5.4,y)
          const pull = (k ? s.x[k-1]-s.x[k] : 0)+(k < N-1 ? s.x[k+1]-s.x[k] : 0)
          s.v[k] += (K*(p+breath-s.x[k])-D*s.v[k]+430*pull)*dt; s.x[k] += s.v[k]*dt
          if (s.x[k] < 0) { s.x[k] = 0; s.v[k] *= -.18 } if (s.x[k] > 1.07) { s.x[k] = 1.07; s.v[k] *= -.2 }
        }
      })
    }
    function draw(t = 0) {
      if (!w) return
      g.clearRect(0,0,w,h); const open = (at(halves[0],.4)+at(halves[1],.4))/2, bh = h/BANDS, half = w/2+1
      halves.forEach((s,side) => {
        g.save(); if (side) { g.translate(w,0); g.scale(-1,1) }
        for (let b=0;b<BANDS;b++) {
          const y = (b+.5)/BANDS, r = (half-at(s,y)*w*.42)/half, c = Math.min(.34,r*.46/(1.001-Math.min(1,r))), i = Math.min(N-1,Math.round(y*(N-1))), wind = s.v[i]*.012
          const place = u => half*(u*r+(1-r)*c*(u-u*u)+wind*Math.sin(u*9+y*3)*u*(1-u))
          if (cloth.naturalWidth) { const tw = cloth.naturalWidth, th = cloth.naturalHeight; for (let q=0;q<SEG;q++) { const a = place(q/SEG), z = place((q+1)/SEG); g.drawImage(cloth,q/SEG*tw,b/BANDS*th,tw/SEG,th/BANDS,a-.4,b*bh,z-a+.8,bh+.7) } }
          else { g.fillStyle = '#4a0a10'; g.fillRect(0,b*bh,place(1),bh+1) }
        }
        // shade in the folds as they bunch up, and the light that comes through on the edge
        g.globalCompositeOperation = 'source-atop'; const sh = g.createLinearGradient(0,0,0,h); sh.addColorStop(0,'rgba(8,0,3,'+(.62-.2*open)+')'); sh.addColorStop(.5,'rgba(8,0,3,'+(.12+.22*open)+')'); sh.addColorStop(1,'rgba(8,0,3,'+(.3+.2*open)+')'); g.fillStyle = sh; g.fillRect(0,0,half,h)
        const lit = clamp(open*1.5+.18+.05*Math.sin(t/130)+.03*Math.sin(t/47)); g.globalCompositeOperation = 'lighter'
        for (const [lw,a] of [[34,.05],[17,.08],[7,.16],[2,.55]]) { g.strokeStyle = 'rgba(255,176,98,'+a*lit+')'; g.lineWidth = lw; g.beginPath(); for (let b=0;b<=BANDS;b++) { const y = b/BANDS; g[b ? 'lineTo' : 'moveTo'](half-at(s,y)*w*.42-lw*.42,y*h) } g.stroke() }
        g.restore()
      })
      back.style.setProperty('--lit',(.03+.97*smooth(clamp(open*1.06-.03))).toFixed(3)); tag.style.opacity = clamp(1-p*4)
    }
    const move = q => { p = clamp(q); if (p > .06 && !heard) { heard = true; api.sound('paper') } }
    const finish = () => { api.save({open:true}); api.sound('sting'); api.buzz([20,40,60]); api.later(() => api.win(),1500) }
    function settle(to) {
      busy = true; held = false; const a = p
      if (to) { api.sound('whoosh'); run(api,Math.max(220,650*(1-a)),f => move(lerp(a,1,out(f))),finish) }
      else run(api,Math.max(160,520*Math.sqrt(a)),f => move(a*(1-f*f)),() => { busy = false; heard = false; if (a > .05) { api.sound('door'); api.buzz(16) } })
      if (api.fast || api.calm) { halves.forEach(s => s.x.fill(p)); draw() }
    }
    pad.onpointerdown = e => { if (busy || !e.isPrimary || e.button) return; const r = frame.getBoundingClientRect(); pad.setPointerCapture(e.pointerId); held = touched = true; sx = e.clientX; from = p; far = 0; near = e.clientX < r.x+r.width/2 ? 0 : 1; grip = clamp((e.clientY-r.y)/r.height); api.buzz(8) }
    pad.onpointermove = e => { if (!held) return; const r = frame.getBoundingClientRect(), dx = Math.abs(e.clientX-sx); far = Math.max(far,dx); grip = clamp((e.clientY-r.y)/r.height); move(from+dx/(r.width*.42)); if (p >= 1) settle(1) }
    pad.onpointerup = () => { if (held) settle(p > .31 || far < 9 ? 1 : 0) }; pad.onpointercancel = () => { if (held) settle(0) }
    pad.onkeydown = e => { if ((e.key === 'Enter' || e.key === ' ') && !busy) { e.preventDefault(); e.stopPropagation(); touched = true; settle(1) } }
    const watch = new ResizeObserver(() => { size(); draw() }); watch.observe(frame); cloth.onload = () => draw(); size(); draw()
    if (over) { pad.hidden = tag.hidden = true; if (!api.part.solved) api.later(() => api.win(),400) }
    api.raf(t => { let dt = Math.min(.04,(t-(last || t))/1000); last = t; while (dt > 0) { hang(Math.min(dt,1/120),t); dt -= 1/120 } draw(t) })
    return {solve() { if (!busy) { touched = true; settle(1) } },stop() { watch.disconnect() }}
  })

  // =====================================================================  2 · The fogged window
  TAREEKH.play('c01_window', api => {
    const {frame,controls,data:d} = api, done = !!(api.part.solved || api.part.wiped), w = 720, h = 640, GX = 24, GY = 14
    const hold = plate(30,60), still = api.photo(d.still,'t-image'), v = el('video','t-video'); hold.plate.append(still,v); Object.assign(v,{muted:true,loop:true,playsInline:true,autoplay:true}); v.src = TK.asset('movies',d.film) || ''; v.onplaying = () => { still.hidden = true }; v.onerror = () => { v.hidden = true }; v.play?.().catch(() => {})
    const bars = div('c01-bars'), pane = canvas('c01-fog',w,h), beads = canvas('c01-beads',w,h), g = pane.getContext('2d'), b = beads.getContext('2d'), tray = div('c01-alerts'); pane.tabIndex = 0; pane.setAttribute('role','button'); pane.setAttribute('aria-label',api.t(api.scene.goal)); frame.append(hold,pane,beads,bars,tray)
    let seed = 234; const rnd = () => (seed = (seed*16807)%2147483647)/2147483647
    const wash = g.createLinearGradient(0,0,0,h); wash.addColorStop(0,'#5d7288e8'); wash.addColorStop(.45,'#a9b8c8f0'); wash.addColorStop(1,'#8796a5ee'); g.fillStyle = wash; g.fillRect(0,0,w,h)
    for (let i=0;i<9000;i++) { g.fillStyle = i%2 ? '#fff3d412' : '#142b4014'; g.fillRect(w*rnd(),h*rnd(),1+rnd()*3,1+rnd()*3) }
    for (let i=0;i<760;i++) { const x = w*rnd(), y = h*rnd(), r = .8+7*Math.pow(rnd(),5), q = g.createLinearGradient(x,y-r*1.4,x,y+r*1.4); q.addColorStop(0,'#00193270'); q.addColorStop(.6,'#1d314722'); q.addColorStop(.95,'#e4fbffb0'); g.beginPath(); g.ellipse(x,y,r,r*1.35,.08,0,7); g.fillStyle = q; g.fill() }
    const R = 62, brush = canvas('',R*2,R*2), bg = brush.getContext('2d'), soft = bg.createRadialGradient(R,R,R*.42,R,R,R); soft.addColorStop(0,'#000'); soft.addColorStop(.7,'#000b'); soft.addColorStop(1,'#0000'); bg.fillStyle = soft; bg.fillRect(0,0,R*2,R*2); g.globalCompositeOperation = 'destination-out'
    const cells = new Set(), drips = []; let prev, down = false, stage = 0, ran = 0
    const rub = (x,y) => { const [a,c] = prev || [x,y], n = Math.ceil(Math.hypot(a-x,c-y)/12) || 1; for (let i=1;i<=n;i++) { const px = a+(x-a)*i/n, py = c+(y-c)*i/n; g.drawImage(brush,px-R,py-R); for (let q=-1;q<=1;q++) for (let z=-1;z<=1;z++) cells.add(Math.floor(clamp((px+q*26)/w,0,.999)*GX)+','+Math.floor(clamp((py+z*26)/h,0,.999)*GY)) } prev = [x,y]
      if (++ran%7 === 0 && drips.length < 14) drips.push({x:x+(rnd()-.5)*70,y:y+R*.8,v:.4+rnd()*1.4,r:3+rnd()*3.4,end:y+90+rnd()*300}); if (ran%9 === 0) api.sound('breath')
      if (stage === 0) { stage = 1; api.later(first,600); api.later(second,5200) } if (cells.size > GX*GY*.42) second() }
    const point = e => { const r = pane.getBoundingClientRect(); rub((e.clientX-r.x)/r.width*w,(e.clientY-r.y)/r.height*h) }
    pane.onpointerdown = e => { down = true; prev = null; pane.setPointerCapture(e.pointerId); point(e); if (v.paused) v.play().catch(() => {}) }; pane.onpointermove = e => { if (down) point(e) }; pane.onpointerup = pane.onpointercancel = () => { down = false }
    pane.onkeydown = e => { if (e.key === 'Enter' || e.key === ' ') { e.preventDefault(); e.stopPropagation(); clear(); first(); second() } }
    const clear = () => { g.fillStyle = '#000'; g.fillRect(0,0,w,h) }
    const last = d.alerts.length-1
    const card = (i,quick) => { const text = api.t(d.alerts[i]), k = text.indexOf('|'), n = div('c01-alert'+(quick ? '' : ' in')+(i === last ? ' hot' : '')), p = TK.speaker(api.c,text.slice(0,k)); const f = p ? api.face(p) : el('span','t-face',i === last ? '6' : text.split(/[ |]/)[1].slice(0,2)); const body = div(); body.append(el('b',null,text.slice(0,k)),el('span',null,text.slice(k+1))); n.append(f,body,el('small',null,i === last ? api.scene.time : '06:00')); tray.prepend(n) }
    let shown = 0, called = false, two = false, wanted = false, btn
    // Two small notices, each with time to be read. Nobody comments on them. Then the third one sends them away.
    const small = quick => { if (quick === true) { shown = last; return } if (shown >= last) return; card(shown++); api.sound('note'); api.buzz(16); api.later(shown < last ? small : () => { shown = last+1; if (wanted) second() },2100) }
    const first = quick => { if (quick === true) return small(true); if (called) return; called = true; small() }
    const second = quick => {
      if (two) return; if (quick !== true && !api.fast && shown <= last) { wanted = true; first(); return }
      two = true; const go = () => { for (const x of tray.children) { x.classList.add('gone'); setTimeout(() => x.remove(),420) } card(last,quick === true); if (quick !== true) { api.sound('buzz'); api.buzz([60,90,60]) } api.save({wiped:true}); btn = api.button('t-choice main',d.open,() => api.win()); controls.append(btn); btn.scrollIntoView({block:'nearest',behavior:'instant'}) }
      if (quick === true || api.fast) go(); else api.later(go,350)
    }
    if (done) { clear(); if (api.part.solved) { called = two = true; card(last,true) } else second(true) } else api.later(() => { first(); second() },api.fast ? 4e5 : 8000)
    api.raf(() => { if (!drips.length) return; b.clearRect(0,0,w,h); for (let i=drips.length-1;i>=0;i--) { const q = drips[i]; q.v = Math.min(5,q.v+(rnd()-.42)*.35); q.y += Math.max(.12,q.v); q.x += (rnd()-.5)*.9; g.beginPath(); g.ellipse(q.x,q.y,q.r*.62,q.r*1.5,0,0,7); g.fill(); const z = b.createRadialGradient(q.x-q.r*.3,q.y-q.r*.4,.5,q.x,q.y,q.r*1.4); z.addColorStop(0,'#f4fbffd0'); z.addColorStop(.35,'#9fb7cc66'); z.addColorStop(.85,'#12263a99'); z.addColorStop(1,'#12263a00'); b.fillStyle = z; b.beginPath(); b.ellipse(q.x,q.y,q.r,q.r*1.4,0,0,7); b.fill(); if (q.y > q.end || q.y > h) drips.splice(i,1) } if (!drips.length) b.clearRect(0,0,w,h) })
    return {solve() { rub(w*.3,h*.4); rub(w*.7,h*.6); first(true); second(true); btn.click() },stop() { v.pause() }}
  })

  // =====================================================================  3 and 5 · One phone, twice
  // The same drawing at 20:41 and at 22:28. The space bar carries the keyboard's name, as they do.
  const ROWS = [[...'qwertyuiop'],[...'asdfghjkl'],['⇧',...'zxcvbnm','⌫'],['123',',','Khata','.','⏎']]
  function phone(api,{who,head,sub,time}) {
    const room = plate(66,40,'c01-room'), dev = div('c01-phone'), bar = div('c01-bar'), thread = div('c01-thread'), board = div('c01-board'), keys = []
    room.plate.append(api.photo('screen','t-image'))
    const name = div(); name.append(el('b',null,head),el('small',null,sub || '')); bar.append(api.icon('left'),who ? api.face(who) : el('span','t-face','6'),name,el('time',null,time))
    ROWS.forEach((row,r) => { const line = div('c01-row r'+r); for (const k of row) { const n = el('i',k === 'Khata' ? 'space' : k.length > 1 || /[⇧⌫⏎]/.test(k) ? 'wide' : ''); n.append(el('em',null,k)); n.dataset.k = k; line.append(n); keys.push(n) } board.append(line) })
    dev.append(bar,thread,board); api.frame.append(room,dev)
    const at = (x,y) => { const r = board.getBoundingClientRect(); let best = keys[0], far = 1e9; for (const n of keys) { const q = n.getBoundingClientRect(), dx = Math.max(q.x-x,0,x-q.right), dy = Math.max(q.y-y,0,y-q.bottom), z = Math.hypot(dx,dy); if (z < far) { far = z; best = n } } return {key:best,px:clamp((x-r.x)/r.width)*100,py:clamp((y-r.y)/r.height)*100} }
    const press = (n,ghost) => { n.classList.remove('down'); void n.offsetWidth; n.classList.add('down'); if (ghost) n.classList.add('ghost'); setTimeout(() => n.classList.remove('down','ghost'),ghost ? 260 : 130) }
    const touch = (x,y) => { const n = el('u','c01-touch'); n.style.left = x+'%'; n.style.top = y+'%'; board.append(n); setTimeout(() => n.remove(),700) }
    return {dev,bar,thread,board,keys,at,press,touch,status:x => { bar.querySelector('small').textContent = x }}
  }
  const bubble = (cls,name) => { const n = div('c01-bubble '+cls); if (name) n.append(el('b',null,name)); const text = el('span'); n.append(text); n.text = text; return n }
  const wave = () => { const n = div('c01-wave'); let s = 7; for (let i=0;i<26;i++) { s = (s*16807)%2147483647; const b = el('i'); b.style.height = 18+Math.abs(Math.sin(i*.7))*46+(s%36)+'%'; n.append(b) } return n }
  // The red control. The knob stays under the thumb; letters are tied to it.
  function wiper(api,label,{draw,release,start}) {
    const n = el('button','c01-wipe'); n.type = 'button'; const fill = el('i','fill'), knob = el('i','knob'); knob.append(api.icon('left')); n.append(fill,el('span',null,api.t(label)),knob)
    let sx = null, p = 0, far = 0, busy = false; const set = q => { p = clamp(q); n.style.setProperty('--p',p); draw(p) }
    n.onpointerdown = e => { if (busy || !e.isPrimary || e.button) return; sx = e.clientX; far = 0; n.setPointerCapture(e.pointerId); n.classList.add('on'); start?.() }
    n.onpointermove = e => { if (sx == null) return; const dx = sx-e.clientX; far = Math.max(far,Math.abs(dx)); set(dx/(n.clientWidth*.8)) }
    n.onpointerup = () => { if (sx == null) return; sx = null; n.classList.remove('on'); release(p,far < 9) }; n.onpointercancel = () => { if (sx == null) return; sx = null; n.classList.remove('on'); release(0,false) }
    n.onkeydown = e => { if ((e.key === 'Enter' || e.key === ' ') && !busy) { e.preventDefault(); e.stopPropagation(); start?.(); release(1,true) } }
    return {node:n,set,get p() { return p },lock:x => { busy = x }}
  }

  TAREEKH.play('c01_erase', api => {
    const {data:d} = api, words = api.t(d.draft).split(' '), all = words.length, full = words.join(' '), over = !!api.part.solved
    const who = api.person('daksh'), ph = phone(api,{who,head:api.t(who.name),sub:api.t(W.online),time:'20:41'}); ph.dev.classList.add('c01-one')
    let n = over ? all : api.part.n || 0, gaps = [...api.part.gaps || []], spots = [...api.part.spots || []], last = 0, phase = 0, rep, sent = false
    const note = bubble('in note'); note.text.append(api.icon('play'),wave(),el('small',null,'20:39')); const draft = bubble('me draft',api.t(W.draft)); ph.thread.append(note,draft)
    const letters = text => { draft.text.textContent = text; draft.classList.toggle('empty',!text) }, heat = q => ph.dev.style.setProperty('--heat',q)
    const tray = div('c01-tray'); let shown = full.length, upAt = 0; const early = () => !api.fast && performance.now()-upAt < 800; const kept = el('small','c01-kept',api.t(W.kept)); ph.board.append(kept)
    const wipe = wiper(api,d.wipe,{
      draw(p) { const k = Math.ceil((1-p)*full.length), was = full.slice(0,shown).split(' ').length, now = full.slice(0,k).split(' ').length; if (k !== shown) { letters(full.slice(0,k)); if (now !== was) { api.sound('tick'); api.buzz(5) } shown = k } heat(1-p); ph.dev.classList.toggle('letting',p > .02) },
      release(p,tap) { if (tap && early()) return; if (p > .31 || tap) finish(p); else { wipe.lock(true); run(api,260*p/.31+60,f => wipe.set(p*(1-out(f))),() => wipe.lock(false)) } },
      start() { api.say(null) }
    })
    function finish(p) { if (phase !== 1) return; phase = 2; wipe.lock(true); run(api,(1-p)*1150,f => wipe.set(lerp(p,1,f < .5 ? 2*f*f : 1-Math.pow(-2*f+2,2)/2)),() => { letters(''); heat(0); tray.classList.remove('up'); ph.dev.classList.add('alone'); kept.classList.add('on','last'); api.later(() => api.win({set:{c1_beat:gaps,c1_keys:spots}}),900) }) }
    const send = el('button','c01-send'); send.type = 'button'; send.append(el('span',null,api.t(d.send)),api.icon('next')); send.onclick = () => { if (phase !== 1 || early()) return; send.classList.remove('sunk'); void send.offsetWidth; send.classList.add('sunk'); sent = true; api.sound('heart'); api.buzz([24,120,18]); api.say(d.stop) }
    tray.append(wipe.node,send); ph.board.append(tray)
    const decide = quick => { phase = 1; clearInterval(rep); ph.board.classList.add('dim'); ph.board.tabIndex = -1; const up = () => { upAt = performance.now(); tray.classList.add('up'); if (!quick) api.sound('latch') }; if (quick || api.fast) up(); else api.later(up,520) }
    function type(x,y,forced) {
      if (phase || n >= all) return
      const now = performance.now(), hit = forced || ph.at(x,y), gap = n ? Math.round(clamp(now-last,90,900)) : 0; last = now; gaps[n] = gap; spots[n] = [Math.round(hit.px),Math.round(hit.py)]; n++
      ph.press(hit.key); ph.touch(hit.px,hit.py); letters(words.slice(0,n).join(' ')); heat(Math.max(0,(n-3)/(all-3))); draft.classList.remove('pop'); void draft.offsetWidth; draft.classList.add('pop')
      api.sound('type'); if (n > 3) api.sound('click'); if (n > all-3) api.sound('tick'); api.buzz(n > 3 ? 14 : 8); api.save({n,gaps,spots}); if (n > 3) kept.classList.add('on'); if (n >= all) decide()
    }
    ph.board.tabIndex = 0; ph.board.setAttribute('role','button'); ph.board.setAttribute('aria-label',api.t(api.scene.goal))
    ph.board.onpointerdown = e => { if (phase || e.button) return; e.preventDefault(); ph.board.classList.add('hand'); ph.board.focus({preventScroll:true}); type(e.clientX,e.clientY); clearInterval(rep); const x = e.clientX, y = e.clientY; rep = setInterval(() => ph.board.isConnected && !phase ? type(x,y) : clearInterval(rep),260) }
    ph.board.onpointerup = ph.board.onpointercancel = ph.board.onpointerleave = () => clearInterval(rep)
    ph.board.onkeydown = e => { if (phase || e.ctrlKey || e.metaKey || e.key === 'Tab') return; if (e.key.length > 1 && e.key !== 'Enter' && e.key !== 'Backspace') return; e.stopPropagation(); e.preventDefault(); if (e.repeat || e.key === 'Backspace') return; const k = ph.keys.find(x => x.dataset.k === e.key.toLowerCase()) || ph.keys.find(x => x.dataset.k === 'Khata'), q = k.getBoundingClientRect(); type(q.x+q.width/2,q.y+q.height/2) }
    if (over) { phase = 2; letters(''); ph.board.classList.add('dim'); ph.dev.classList.add('alone') } else { letters(words.slice(0,n).join(' ')); heat(Math.max(0,(n-3)/(all-3))); if (n >= all) decide(true); else if (!api.fast && matchMedia('(hover:hover)').matches) api.later(() => ph.board.focus({preventScroll:true}),60) }
    return {solve() { let i = n; while (n < all) { const k = ph.keys[(i++*7+3)%26], q = k.getBoundingClientRect(); type(q.x+q.width/2,q.y+q.height/2) } if (phase === 1) finish(0) },stop() { clearInterval(rep) }}
  })

  TAREEKH.play('c01_echo', api => {
    const {data:d,controls} = api, khata = api.person('khata'), words = api.t(d.draft).split(' '), all = words.length, over = !!api.part.solved, beat = api.flags.c1_beat, tapped = api.flags.c1_keys
    const ph = phone(api,{who:null,head:'Court Room 6',sub:api.t(W.members),time:'22:28'}); ph.dev.classList.add('c01-two'); ph.board.classList.add('dim')
    const mark = el('small',null,api.t(d.lead))
    const back = bubble('in echo',khata.name), dots = bubble('in dots'); dots.text.append(el('i'),el('i'),el('i')); const seen = div('c01-seen')
    let step = 0, tries = 0, read = 0, nextb, told = false, off = false
    const tray = div('c01-tray'), wipe = wiper(api,d.wipe,{
      draw(p) { back.style.setProperty('--fade',1-.6*p) },
      release(p,tap) { if (off) return; wipe.lock(true); const a = tap ? .001 : p; run(api,tap ? 420 : 0,f => wipe.set(tap ? f*.7 : a),() => { const z = wipe.p; run(api,150,f => wipe.set(z*(1-out(f))),() => { wipe.set(0); wipe.lock(false) }); back.classList.remove('snap'); void back.offsetWidth; back.classList.add('snap'); tries++; api.sound('error'); api.buzz([40,30,60]); api.shake(); api.say(d.stuck); go() }) },
      start() { ph.board.classList.add('try') }
    })
    tray.append(wipe.node); ph.board.append(tray)
    const go = () => { if (nextb || over) return; nextb = api.button('t-choice main',d.next,() => { off = true; api.win() }); controls.append(nextb); nextb.scrollIntoView({block:'nearest',behavior:'instant'}) }
    const reader = quick => { if (read >= d.readers.length) return; const n = el('span',null); n.append(api.icon('check'),d.readers[read]+' '+api.t(d.seen)); seen.append(n); read++; if (!quick) api.sound('tick'); if (read < d.readers.length) quick ? reader(true) : api.later(reader,700); else if (!quick) api.later(() => space.classList.add('glint'),2000) }
    function stuck(quick) { if (step >= 5) return; step = 5; ph.status(api.t(W.members)); if (!over) tray.classList.add('up'); ph.thread.append(seen); reader(quick); if (!over) { if (quick) go(); else api.later(go,2250) } }
    const whole = () => { dots.remove(); back.text.textContent = words.join(' '); back.classList.add('full'); back.append(mark); ph.thread.append(back) }
    // Same words, same gaps, same places on the glass as at 20:41.
    const gapOf = (() => { const g = words.map((_,i) => i >= all-3 ? 650 : i ? clamp(beat?.[i] ?? 240,90,900) : 0), free = g.slice(0,all-3).reduce((a,x) => a+x,0), k = Math.min(1,(7000-1950)/Math.max(1,free)); return g.map((x,i) => i < all-3 ? x*k : x) })()
    function word(i) {
      if (step !== 3) return
      if (i >= all) { back.classList.add('full'); ph.status(api.t(W.members)); api.save({done:true}); step = 4; api.later(() => { api.slam(d.stamp); api.later(() => { back.append(mark); api.sound('note'); api.buzz(16); api.later(() => stuck(false),1300) },1500) },700); return }
      api.later(() => { if (step !== 3) return; const s = tapped?.[i] || [12+i*29%76,14+i*23%54], r = ph.board.getBoundingClientRect(); ph.press(ph.at(r.x+r.width*s[0]/100,r.y+r.height*s[1]/100).key,true); ph.touch(s[0],s[1]); back.text.textContent = words.slice(0,i+1).join(' '); api.sound('type'); if (i > 2) api.sound('click'); if (i >= all-3) { api.sound('heart'); api.buzz(26) } else api.buzz(8); word(i+1) },gapOf[i])
    }
    const space = ph.keys.find(k => k.dataset.k === 'Khata'); space.tabIndex = 0; space.setAttribute('role','button'); space.setAttribute('aria-label','Khata')
    const tell = () => { ph.press(space); if (step < 5 || over) return; space.classList.remove('glint'); space.classList.add('known'); if (!told) { told = true; api.secret('space') } api.say(d.space) }
    ph.board.onpointerdown = e => { if (e.target.closest('.c01-tray')) return; const hit = ph.at(e.clientX,e.clientY); if (hit.key === space) return tell(); ph.press(hit.key); api.sound('tick') }
    space.onkeydown = e => { if (e.key === 'Enter' || e.key === ' ') { e.preventDefault(); e.stopPropagation(); tell() } }
    if (over || api.part.done || api.fast || api.calm) { step = 4; if (!over && !api.part.done && api.calm) api.sound('sting'); whole(); if (!over) api.save({done:true}); stuck(true) }
    else {
      api.later(() => { ph.status(api.t(khata.name)+' '+api.t(W.typing)); ph.thread.append(dots); dots.classList.add('pop') },1100)
      api.later(() => { step = 3; dots.remove(); ph.thread.append(back); back.classList.add('pop'); word(0) },3200)
    }
    return {solve() { if (step < 5) { step = 4; whole(); api.save({done:true}); stuck(true) } go(); nextb?.click() }}
  })

  // =====================================================================  4 · The cap
  // Twice in the chapter. In the morning the seal cracks. At 21:22 the same turn of the thumb finds nothing there.
  TK.fx.add?.('c01_khat',({tone,hiss}) => { hiss(5600,2600,.035,.5,1.4); tone(1500,320,.05,.22,'square'); hiss(4200,2100,.03,.3,2,'bandpass',.045); hiss(3600,1900,.028,.2,2,'bandpass',.085); tone(240,120,.07,.2,'triangle') })
  TAREEKH.play('c01_cap', api => {
    const {frame} = api, over = !!api.part.solved, FULL = 235, VW = 836, VH = 470, cx = 415.7, hold = plate(49.7,36,'c01-close'), p = hold.plate
    const lid = api.photo('c01_lid','c01-lid'), cv = canvas('c01-ridges',VW*2,VH*2), guide = canvas('c01-guide',VW*2,VH*2); p.append(api.photo(api.data.neck,'t-image')); const loud = api.data.click, crack = div('c01-crack',loud ? api.t(loud) : ''); const top = div('c01-top'); top.append(lid,cv); p.append(top,guide); if (loud) frame.append(crack)
    const pad = el('button','k-pad c01-turn'); pad.type = 'button'; pad.setAttribute('aria-label',api.t(api.scene.goal)); frame.append(hold,pad)
    const g = cv.getContext('2d'), u = guide.getContext('2d'); g.scale(2,2); u.scale(2,2)
    let turn = over ? FULL : api.part.turn || 0, held = false, busy = over, ticks = Math.floor(turn/30), quiet = turn > 88, lastA = 0, sum = 0, sx = 0, base = 0, far = 0, spring = 0, wrong = false
    const rad = a => a*Math.PI/180
    function draw(t = 0) {
      const a0 = -turn; g.clearRect(0,0,VW,VH)
      // ridges on the rim go round with the finger
      for (let k=0;k<48;k++) { const a = ((k*7.5+a0)%360+360)%360; if (a > 184 && a < 356) continue; const c = Math.cos(rad(a)), s = Math.sin(rad(a)), x1 = cx+107*c, y1 = 160+96*s, x2 = cx+102.500*c, y2 = 194+93*s, face = clamp(.3+.7*s), glow = Math.max(0,Math.cos(rad(a-38)))*.35+Math.max(0,Math.cos(rad(a-150)))*.4; g.lineCap = 'round'; g.lineWidth = .9+1.5*face; g.strokeStyle = 'rgba(4,10,60,'+(.35+.35*face)+')'; g.beginPath(); g.moveTo(x1+1.1,y1); g.lineTo(x2+1.1,y2); g.stroke(); g.lineWidth = .5+.9*face; g.strokeStyle = 'rgba('+(70+110*glow)+','+(110+100*glow)+',255,'+(.3+.45*glow)+')'; g.beginPath(); g.moveTo(x1-.5,y1); g.lineTo(x2-.5,y2); g.stroke() }
      // fine marks moulded into the top
      for (let k=0;k<36;k++) { const a = rad(k*10+a0), c = Math.cos(a), s = Math.sin(a), long = k%9 === 0 ? .8 : .87; g.lineWidth = .9; g.strokeStyle = 'rgba(150,180,255,.34)'; g.beginPath(); g.moveTo(cx+106*long*c,153.500+93*long*s); g.lineTo(cx+106*.925*c,153.500+93*.925*s); g.stroke(); g.strokeStyle = 'rgba(0,6,60,.4)'; g.beginPath(); g.moveTo(cx+106*long*c+.8,154.300+93*long*s); g.lineTo(cx+106*.925*c+.8,154.300+93*.925*s); g.stroke() }
      u.clearRect(0,0,VW,VH); const f = over || busy && turn >= FULL ? 0 : clamp(1.25-turn/FULL*1.6)*(held ? .55 : 1); if (f <= 0) return
      const start = -52-turn-(held || api.calm ? 0 : 5*Math.sin(t/420)), end = start-108; u.globalAlpha = f; u.strokeStyle = '#ffe9bd'; u.lineWidth = 3; u.lineCap = 'round'; u.shadowColor = '#000b'; u.shadowBlur = 7; u.beginPath(); u.ellipse(cx,166,132,122,0,rad(end),rad(start)); u.stroke()
      const ex = cx+132*Math.cos(rad(end)), ey = 166+122*Math.sin(rad(end)), dir = Math.atan2(-122*Math.cos(rad(end)),132*Math.sin(rad(end))); u.beginPath(); for (const z of [-.55,.55]) { u.moveTo(ex,ey); u.lineTo(ex-15*Math.cos(dir+z),ey-15*Math.sin(dir+z)) } u.stroke(); u.globalAlpha = 1
    }
    // The seal should break at about 90 degrees. Nothing happens there: no sound, no buzz, and the crowd goes away.
    const hear = () => { const k = Math.floor(turn/30); if (k > ticks) { ticks = k; if (k < 3 || loud) { api.sound('tick'); api.buzz(5) } } if (!quiet && turn >= 88) { quiet = true; if (loud) snap(); else TK.fx.mood('still') } }
    const snap = () => { api.sound('c01_khat'); api.buzz([34,24,60]); crack.classList.add('on'); hold.classList.add('c01-jolt') }
    const set = q => { turn = clamp(q,-6,FULL); hear(); draw() }
    const angle = e => { const r = p.getBoundingClientRect(); return Math.atan2(e.clientY-(r.y+r.height*.345),e.clientX-(r.x+r.width*.497))*180/Math.PI }
    const lift = () => { busy = true; held = false; api.save({turn:FULL}); run(api,520,f => { top.style.transform = 'translateY('+(-3.4*out(f))+'%) rotate('+(-1.6*out(f))+'deg)' },() => api.later(() => api.win(),loud ? 900 : 1300)) }
    const settle = () => { busy = true; held = false; const a = turn; run(api,(1-a/FULL)*1050,f => set(lerp(a,FULL,smooth(f))),lift) }
    pad.onpointerdown = e => { if (busy || !e.isPrimary || e.button) return; pad.setPointerCapture(e.pointerId); held = true; spring = 0; lastA = angle(e); sum = 0; far = 0; sx = e.clientX; base = Math.max(0,turn) }
    pad.onpointermove = e => { if (!held) return; const a = angle(e); let q = a-lastA; if (q > 180) q -= 360; if (q < -180) q += 360; lastA = a; sum -= q; const dx = sx-e.clientX, w = p.getBoundingClientRect().width; far = Math.max(far,Math.abs(dx),Math.abs(sum)); const go = Math.max(sum,dx/(w*.36)*FULL); wrong = go < -4 && base+go < base; set(base+(go < 0 ? Math.max(-6,go*.25) : go)); if (turn >= FULL) { set(FULL); lift() } }
    pad.onpointerup = pad.onpointercancel = () => { if (!held) return; if (turn/FULL > .31 || far < 6) return settle(); held = false; const a = turn, b = wrong ? base : turn; api.save({turn:b}); run(api,180,f => set(lerp(a,b,out(f)))) }
    pad.onkeydown = e => { if ((e.key === 'Enter' || e.key === ' ') && !busy) { e.preventDefault(); e.stopPropagation(); settle() } }
    if (over) top.style.transform = 'translateY(-3.4%) rotate(-1.6deg)'; draw(); if (!over) api.raf(t => { if (!busy && !held) draw(t) })
    return {solve() { if (!busy) settle() }}
  })

  // =====================================================================  6 · Zoom through the crowd
  TAREEKH.play('c01_zoom', api => {
    const {frame,controls,data:d} = api, over = !!api.part.solved, SEC = d.sec, hold = div('c01-hold'), cam = div('c01-cam'), x0 = 44.521, y0 = 48.402, ww = 23.288, hh = 23.288
    cam.append(api.photo('c01_lawn','t-image')); const near = ['c01_far1','c01_far2','c01_far3'].map(id => { const i = api.photo(id,'c01-tele'); i.style.left = x0+'%'; i.style.top = y0+'%'; i.style.width = ww+'%'; i.style.height = hh+'%'; cam.append(i); return i }); hold.append(cam)
    const crowd = div('c01-crowd'); crowd.append(api.photo('c01_crowd'))
    const eye = div('c01-eye'), read = el('b',null,'2.0×'), rec = el('span',null,'21:22'), ring = div('c01-dial'); eye.append(el('i'),el('i'),el('i'),el('i'),read,rec,ring); frame.append(hold,crowd,eye)
    const b = el('button','t-choice main k-press-hold'); b.type = 'button'; b.append(el('span',null,api.t(d.label))); controls.append(b); const pad = el('button','k-pad'); pad.type = 'button'; pad.setAttribute('aria-label',api.t(d.label)); frame.append(pad)
    let p = over ? 1 : 0, down = false, last = 0, done = over, sx = 0, sy = 0, block = 0, beat = 0
    const cover = () => { const r = hold.getBoundingClientRect(), W0 = Math.max(r.width,r.height*16/9); return {w:r.width || 1,h:r.height || 1,W0,H0:W0*9/16} }
    const pass = (a,b) => p <= a || p >= b ? null : (p-a)/(b-a)
    function draw(t) {
      const {w,h,W0,H0} = cover(), z = smooth(span(p,0,.34)), wide = {x:.5-w/W0/4,y:Math.max(0,.6-h/H0/4),w:w/W0/2}, tight = {x:.497,y:w/h > 1.5 ? .505 : .487,w:.106}, k = Math.exp(lerp(Math.log(wide.w),Math.log(tight.w),z)), m = (wide.w-k)/(wide.w-tight.w || 1)
      const s = w/(k*W0), shake = down && !api.calm ? 1.5+z*2.2 : 0, jx = shake*(Math.sin(t/170)+.6*Math.sin(t/71)), jy = shake*(Math.sin(t/210+1)+.6*Math.sin(t/93)), vx = lerp(wide.x,tight.x,m), vy = Math.min(lerp(wide.y,tight.y,m),1-h/(H0*s))
      cam.style.width = W0+'px'; cam.style.height = H0+'px'; cam.style.transform = 'translate('+(-vx*W0*s+jx)+'px,'+(-vy*H0*s+jy)+'px) scale('+s+')'
      const layer = p < .45 ? 0 : p < .81 ? 1 : 2; near.forEach((n,i) => { n.style.opacity = i === layer ? span(z,.25,.6) : 0 })
      const c = pass(.36,.54) ?? pass(.72,.9); if (block > 0) block = Math.max(0,block-.02); const q = block > 0 ? 1-block : c; crowd.style.transform = 'translateX('+(q == null ? 130 : lerp(104,-104,q))+'%)'
      read.textContent = (2+8*z).toFixed(1)+'×'; ring.style.setProperty('--p',p)
    }
    const drop = () => { if (!down || done) return; down = false; b.classList.remove('on'); api.pulse(false); if (p > .04) { p = Math.max(0,p-.35); block = 1; api.miss(d.slip) } }
    const grab = e => { if (done || e.button) return; down = true; last = 0; sx = e.clientX; sy = e.clientY; e.currentTarget.setPointerCapture(e.pointerId); b.classList.add('on'); api.pulse(true); api.say(null) }
    for (const n of [b,pad]) { n.onpointerdown = grab; n.onpointermove = e => { if (down && Math.hypot(e.clientX-sx,e.clientY-sy) > 64) drop() }; n.onpointerup = n.onpointercancel = drop; n.oncontextmenu = e => e.preventDefault() }
    b.onkeydown = e => { if (e.key === 'Enter') { e.preventDefault(); e.stopPropagation(); if (!e.repeat && !done) { down = true; last = 0; b.classList.add('on') } } }; b.onkeyup = e => { if (e.key === 'Enter') drop() }
    const end = () => { if (done) return; done = true; down = false; p = 1; api.pulse(false); b.classList.remove('on'); draw(0); api.sound('breath'); api.later(() => api.win(),700) }
    api.raf(t => { if (down && last) { const a = p; p = Math.min(1,p+(t-last)/1000/SEC); for (const k of [.4,.76]) if (a < k && p >= k) api.sound('whoosh'); if (a < .46 && p >= .46) { api.sound('sting'); api.buzz([20,40,20]) } } last = t; if (!done) draw(t); if (p >= 1) end() })
    requestAnimationFrame(() => draw(0)); return {solve() { p = 1; end() },stop() { api.pulse(false) }}
  })

  // =====================================================================  7 · The focus ring
  // Camera 4 shows only colour. The thumb turns the ring of the lens until the colour becomes flowers.
  TAREEKH.play('c01_focus', api => {
    const {frame,controls,data:d} = api, over = !!api.part.solved, SHARP = .31, hold = div('c01-hold c01-lensview'), pic = api.photo(d.art,'t-image'), next = api.visual(d.after), cam = el('b','c01-cam-name',d.cam), at = el('b','c01-cam-time','17:59:02'), word = el('b','c01-word',api.t(d.blind))
    pic.style.objectPosition = pic.style.transformOrigin = '46% 78%'; next.classList.add('c01-next'); hold.append(pic,next); frame.append(hold,cam,at,word)
    const ring = el('button','c01-ring'), rib = el('i'), needle = el('u'); ring.type = 'button'; ring.setAttribute('aria-label',api.t(api.scene.goal)); ring.append(rib,needle); const cap = div('c01-ringcap'); cap.append(el('span',null,'0.4 m'),el('b',null,api.t(d.ring)),el('span',null,'∞')); controls.append(ring,cap)
    let p = over ? SHARP : api.part.p ?? .93, sx = null, base = 0, still = 0, done = over, last = Math.round(p*40), far = 0
    const off = () => Math.abs(p-SHARP)
    const draw = () => { const b = Math.pow(off()/.62,1.15); pic.style.filter = 'grayscale(.12) blur('+(b*34).toFixed(1)+'px) brightness('+(1-.34*Math.min(1,b)).toFixed(3)+')'; pic.style.scale = (1.34+b*.75).toFixed(3); rib.style.backgroundPositionX = (p*520).toFixed(1)+'px'; const near = off() < .022; if (near !== ring.classList.contains('near')) { ring.classList.toggle('near',near); if (near) { api.sound('latch'); api.buzz(22) } } word.textContent = api.t(near ? d.sharp : d.blind); word.classList.toggle('ok',near) }
    const set = q => { p = clamp(q); const k = Math.round(p*40); if (k !== last) { last = k; api.sound('tick'); api.buzz(4) } draw() }
    // nine minutes go by on the camera's own clock, and somebody lifts the flowers
    const clock = f => { const s = Math.round(lerp(17*3600+59*60+2,18*3600+8*60+2,f)); at.textContent = [s/3600,s/60%60,s%60].map(x => String(Math.floor(x)).padStart(2,'0')).join(':') }
    const lift = f => { const y = smooth(span(f,.72,1)); pic.style.translate = '0 '+(-112*y).toFixed(1)+'%' }
    const end = () => { if (done) return; done = true; sx = null; p = SHARP; draw(); api.save({p}); ring.classList.add('done'); api.sound('shutter'); api.buzz([20,30,20]); let sec = 0; api.later(() => run(api,3400,f => { clock(smooth(f)); lift(f); const k = Math.floor(f*14); if (k !== sec) { sec = k; api.sound('tick') } if (f > .7) word.textContent = '' },() => api.later(() => api.win(),650)),700) }
    const grab = e => { if (done || !e.isPrimary || e.button) return; e.currentTarget.setPointerCapture(e.pointerId); sx = e.clientX; base = p; far = 0 }
    const move = e => { if (sx == null) return; far = Math.max(far,Math.abs(e.clientX-sx)); set(base+(e.clientX-sx)/(ring.clientWidth*.8)) }
    const drop = e => { if (sx == null) return; sx = null; if (far < 7) { const r = e.currentTarget.getBoundingClientRect(); set(p+(e.clientX > r.x+r.width/2 ? .06 : -.06)) } api.save({p}); if (off() < .045) end() }
    const pad = el('button','k-pad c01-turnpad'); pad.type = 'button'; pad.tabIndex = -1; pad.setAttribute('aria-hidden','true'); frame.append(pad)
    for (const n of [ring,pad]) { n.onpointerdown = grab; n.onpointermove = move; n.onpointerup = drop; n.onpointercancel = () => { sx = null } }
    ring.onkeydown = e => { const s = {ArrowLeft:-.03,ArrowRight:.03}[e.key]; if (s && !done) { e.preventDefault(); set(p+s); if (off() < .02) end() } }
    api.raf(t => { if (done) return; if (off() < .022) { still ||= t; if (t-still > 650) end() } else still = 0 })
    draw(); if (over) { clock(1); lift(1); ring.classList.add('done'); word.textContent = '' }
    return {solve() { set(.6); set(SHARP); end() }}
  })

  // =====================================================================  Pictures drawn in code
  // Part 1: the bride's hand is out, the light is on, and nobody is in it.
  TAREEKH.art('c01_empty',(box,s,{photo,fx}) => {
    const hold = plate(72,50), cv = canvas('t-fx c01-beam',640,360), g = cv.getContext('2d'); hold.plate.append(photo('dance','t-image'),cv); box.append(hold)
    const P = Array.from({length:26},(_,i) => ({x:Math.random()*640,y:Math.random()*360,z:.5+Math.random()*.8,s:i*1.7})); let id, last = 0
    const draw = t => { if (!cv.isConnected && t > 50) return; id = requestAnimationFrame(draw); if (t-last < 33) return; last = t; g.clearRect(0,0,640,360)
      const look = Math.sin(t/2100)*26+Math.sin(t/900)*6, X = 468+look, Y = 262, a = .8+.06*Math.sin(t/61); let q = g.createLinearGradient(0,0,0,Y); q.addColorStop(0,'rgba(255,238,200,'+.5*a+')'); q.addColorStop(1,'rgba(255,226,170,'+.13*a+')'); g.fillStyle = q; g.beginPath(); g.moveTo(462,-12); g.lineTo(478,-12); g.lineTo(X+62,Y); g.lineTo(X-62,Y); g.fill()
      q = g.createRadialGradient(X,Y/.24,4,X,Y/.24,66); q.addColorStop(0,'rgba(255,240,208,'+.85*a+')'); q.addColorStop(.7,'rgba(255,220,160,'+.5*a+')'); q.addColorStop(1,'rgba(255,214,150,0)'); g.save(); g.scale(1,.24); g.fillStyle = q; g.beginPath(); g.arc(X,Y/.24,66,0,7); g.fill(); g.restore()
      for (const f of P) { f.y += .55*f.z; f.x += Math.sin(t/700+f.s)*.5; if (f.y > 372) { f.y = -8; f.x = Math.random()*640 } g.save(); g.translate(f.x,f.y); g.rotate(t/600*f.z+f.s); g.globalAlpha = .75; g.fillStyle = f.s%3 < 1.2 ? '#ff9a2e' : '#ffd9b0'; g.beginPath(); g.ellipse(0,0,3.300*f.z,1.500*f.z,0,0,7); g.fill(); g.restore() } }
    if (fx.calm()) { draw(100); cancelAnimationFrame(id) } else { draw(40); id = requestAnimationFrame(draw) }
    return () => cancelAnimationFrame(id)
  })
  // A phone with a real thread on it: Yash's message, and Mysa's own chat with Daksh.
  TAREEKH.art('c01_thread',(box,s,{t}) => {
    box.classList.add('c01-hand'); box.append(s.at === '22:28' ? ground('lawn',50,50,1.2,'soft') : ground('mysa',12,55,1.3,'soft')); const dev = div('c01-phone still'), bar = div('c01-bar'), thread = div('c01-thread'), name = div(); name.append(el('b',null,t(s.head)),el('small',null,t(s.sub)))
    const p = TK.speaker(TK.debug?.chapter,TK.t(s.head)); bar.append(TK.icon('left'),TK.face(p || {id:'yash',name:s.head}),name,el('time',null,s.at || '')); dev.append(bar,thread); box.append(dev)
    for (const x of s.lines) { if (x.voice) { const n = bubble('in note'); n.text.append(TK.icon('play'),wave(),el('small',null,x.voice)); thread.append(n) } else { const n = bubble(x.me ? 'me' : x.gone ? 'me gone' : x.sys ? 'sys' : 'in'); n.text.textContent = t(x.me || x.gone || x.sys || x.in); if (x.at) n.append(el('small',null,x.at)); thread.append(n) } }
    const foot = div('c01-foot'); foot.append(el('span',null,t(W.write)),TK.icon('next')); dev.append(foot)
  })
  // 10:09. The last line is crossed out and written again while you look.
  TAREEKH.art('c01_named',(box,s,{t,fx}) => {
    box.classList.add('desk'); const n = TK.paper({style:'court',head:s.head,lines:s.lines,strike:[],mark:[]}); box.append(ground('fort',18,100,1.35,'near'),n); const row = [...n.querySelectorAll('.t-paper-body p')], a = row[5], b = row[6], text = b.textContent, stops = []
    const later = (f,ms) => { const x = setTimeout(() => box.isConnected && f(),ms); stops.push(() => clearTimeout(x)) }; a.classList.add('c01-cut'); b.classList.add('mark')
    if (s.still || window.TAREEKH_FAST || fx.calm()) { a.classList.add('now'); return }
    b.classList.add('c01-blank'); b.firstChild.textContent = ' '
    later(() => { a.classList.add('now'); fx.sound('paper'); fx.buzz(30) },900)
    later(() => { b.classList.remove('c01-blank'); let i = 0; const key = () => { if (!box.isConnected) return; b.firstChild.textContent = text.slice(0,++i); if (text[i-1] !== ' ') { fx.sound('type'); fx.buzz(6) } if (i < text.length) later(key,i < 13 ? 105 : 40); else later(() => { fx.sound('sting'); fx.buzz([30,50,90]); fx.shake(box); b.classList.add('c01-new') },300) }; key() },1700)
    return () => stops.forEach(f => f())
  })
  // 20:54 in the tent. Whoever you tap comes closer.
  let tap = null
  document.addEventListener('click',e => { const b = e.target.closest?.('[data-ch="01"] [data-scene="tent"] .t-spot,[data-ch="01"][data-scene="tent"] .t-spot'); if (b) tap = {x:parseFloat(b.style.left),y:parseFloat(b.style.top),at:performance.now()} },true)
  TAREEKH.art('c01_tent',(box,s,{photo}) => {
    const hold = plate(50,50), p = hold.plate; p.append(photo('ritual1','t-image')); box.append(hold); if (!tap || performance.now()-tap.at > 900) return
    const {x,y} = tap, ira = Math.abs(x-63) < 3 && y > 40, look = {13:[13,13],61:[60.5,14],14:[14,66],93:[92.5,47]}[Math.round(x)] || [x,y]; tap = null
    const lens = div('c01-lens'), pic = photo(ira ? 'c01_peda' : 'ritual1','t-image'); if (ira) pic.style.objectPosition = '64% 50%'; else { pic.style.transformOrigin = look[0]+'% '+look[1]+'%'; pic.style.setProperty('--z',2.9); pic.style.objectPosition = look[0]+'% '+look[1]+'%' }
    lens.append(pic,el('b',null,ira ? '20:56' : '20:54')); lens.style.left = clamp(x,21,79)+'%'; lens.style.top = '50%'; lens.style.setProperty('--fx',(x-clamp(x,21,79))+'cqw'); p.append(lens)
  })
  // The last picture: Kadam's page. Five lines, and a red pencil that finds the same person in each.
  TAREEKH.art('c01_book',(box,s,{t,fx}) => {
    box.classList.add('c01-table'); box.append(ground('phoneVikrant',28,40,1.15,'near')); const book = div('c01-book'), page = div('c01-page'), stops = [], quick = window.TAREEKH_FAST || fx.calm(); page.append(el('header',null,t(s.head))); book.append(page,el('i','strap'),el('i','pen')); box.append(book)
    const NS = 'http://www.w3.org/2000/svg', later = (f,ms) => { if (quick) return f(); const x = setTimeout(() => box.isConnected && f(),ms); stops.push(() => clearTimeout(x)) }
    s.lines.forEach((x,i) => {
      const p = el('p'), text = t(x), a = text.indexOf('['), b = text.indexOf(']'), m = el('em',null,text.slice(a+1,b)), svg = document.createElementNS(NS,'svg'), path = document.createElementNS(NS,'path')
      svg.setAttribute('viewBox','0 0 100 40'); svg.setAttribute('preserveAspectRatio','none'); path.setAttribute('d',i%2 ? 'M12 9C40 1 92 2 96 18 99 34 58 39 30 37 4 35 0 24 5 14 9 7 26 3 46 3' : 'M88 8C62 0 8 2 4 19 1 34 40 39 68 37 95 35 100 25 96 15 92 7 74 2 52 4'); path.setAttribute('pathLength','1'); svg.append(path); m.append(svg); const words = el('span'); words.append(text.slice(0,a),m,text.slice(b+1)); p.append(words); page.append(p)
      later(() => { p.classList.add('in'); if (!quick) fx.sound('paper') },700+i*620); later(() => { m.classList.add('ring'); if (!quick) { fx.sound(i === 4 ? 'heart' : 'type'); fx.buzz(i === 4 ? [30,60,40] : 8) } },4300+i*430+(i === 4 ? 420 : 0))
    })
    return () => stops.forEach(f => f())
  })
})()
