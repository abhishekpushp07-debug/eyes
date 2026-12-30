// Chapter 15 · c15_minute (the last sixty seconds), c15_aadat (the hand that goes right), c15_suno (she listens), c15_anpadha (the phone nobody opens),
// and two drawings: c15_haar and c15_mez, the last picture. All words come from story.js.
;(() => {
  'use strict'
  const TK = TAREEKH, fx = TK.fx
  const W = 1168, H = 657, clamp = (x,a = 0,b = 1) => Math.max(a,Math.min(b,x)), mix = (a,b,q) => a+(b-a)*q, soft = q => { q = clamp(q); return q*q*(3-2*q) }
  const dice = seed => () => (seed = (seed*16807)%2147483647)/2147483647
  const two = n => String(n).padStart(2,'0')

  // ------------------------------------------------------------------ three sounds the engine has no name for
  const Ear = (() => {
    let ac, hum
    const on = () => { if (fx.muted()) return null; try { ac ||= new (window.AudioContext || window.webkitAudioContext)(); if (ac.state !== 'running') ac.resume(); return ac } catch { return null } }
    return {
      wake() { on() },
      squeal() {   // a microphone that hears itself
        const a = on(); if (!a) return
        const t = a.currentTime, o = a.createOscillator(), g = a.createGain(), v = a.createOscillator(), d = a.createGain()
        o.type = 'sine'; o.frequency.setValueAtTime(1900,t); o.frequency.exponentialRampToValueAtTime(2850,t+.22); o.frequency.exponentialRampToValueAtTime(2600,t+.75); v.frequency.value = 23; d.gain.value = 60; v.connect(d); d.connect(o.frequency)
        g.gain.setValueAtTime(.0001,t); g.gain.exponentialRampToValueAtTime(.055,t+.12); g.gain.setValueAtTime(.055,t+.42); g.gain.exponentialRampToValueAtTime(.0001,t+.85); o.connect(g); g.connect(a.destination); o.start(t); v.start(t); o.stop(t+.9); v.stop(t+.9)
      },
      hum() {      // the old lamp over the door
        const a = on(); if (!a || hum) return
        const g = a.createGain(), t = a.currentTime; g.gain.setValueAtTime(.0001,t); g.gain.exponentialRampToValueAtTime(.05,t+1.6); g.connect(a.destination)
        const o = [100,200,301].map((f,i) => { const x = a.createOscillator(), y = a.createGain(); x.type = i ? 'sine' : 'triangle'; x.frequency.value = f; y.gain.value = [.6,.34,.12][i]; x.connect(y); y.connect(g); x.start(); return x })
        hum = {g,o,a}
      },
      still() { if (!hum) return; const {g,o,a} = hum; hum = null; try { g.gain.cancelScheduledValues(a.currentTime); g.gain.setValueAtTime(Math.max(.0002,g.gain.value),a.currentTime); g.gain.exponentialRampToValueAtTime(.0001,a.currentTime+.5) } catch {} setTimeout(() => o.forEach(x => { try { x.stop() } catch {} }),700) }
    }
  })()

  // ------------------------------------------------------------------ the room. World = the picture, 1168 x 657.
  // One path from seat 10 to the fifth chair. A thumb only has to go left or right.
  const PATH = [[326,620],[572,622],[650,616],[712,548],[726,500],[732,468],[742,440],[1092,442]]
  const LEN = PATH.slice(1).map((p,i) => Math.hypot(p[0]-PATH[i][0],p[1]-PATH[i][1])), TOTAL = LEN.reduce((a,b) => a+b,0)
  const at = s => { s = clamp(s,0,TOTAL); let i = 0; while (i < LEN.length-1 && s > LEN[i]) s -= LEN[i++]; const q = s/LEN[i]; return [mix(PATH[i][0],PATH[i+1][0],q),mix(PATH[i][1],PATH[i+1][1],q)] }
  const near = (x,y) => { let best = 0, d = 1e9; for (let s = 0;s <= TOTAL;s += 4) { const p = at(s), e = Math.abs(p[0]-x)+Math.abs(p[1]-y)*.12; if (e < d) { d = e; best = s } } return best }
  const tall = y => mix(168,214,clamp((y-440)/180))
  const SPOT = {row:near(346,620),neeche:near(500,620),upar:near(748,440),kursi:near(1080,442)}, TRAY = near(604,620), START = near(572,622)
  const TAGAT = {row:[312,374],neeche:[478,418],upar:[704,268],kursi:[1110,282]}
  const SIDE = {row:.50,neeche:.61,upar:.37,kursi:.27}
  const MIC = {neeche:[476,452],upar:[712,304]}
  // The light that belongs to each ending. The same colours come back in style.css.
  const LIGHT = {c15_anjali:'#ffc864',c15_beti:'#ffe0cc',c15_chaar:'#dbe8ff',c15_row:'#e0a566',c15_kursi:'#5fd2c4',c15_chup:'#ff4a38'}
  const rgba = (hex,a) => { const n = parseInt(hex.slice(1),16); return 'rgba('+(n>>16)+','+(n>>8&255)+','+(n&255)+','+a+')' }
  const sheet = (id,cols,rows = 1) => { const img = TK.photo(id); return {img,cols,rows,ok:() => img.complete && img.naturalWidth > 0} }

  TAREEKH.play('c15_minute', api => {
    const {el,t,frame,controls,data:d,flags} = api, fast = api.fast, calm = api.calm
    // Coming back here from an ending: the minute starts again from its first second.
    if (api.part.gone) api.save({solved:null,gone:false,t:0,s:null,read:false,misses:0,hints:0})
    const saved = api.part.gone ? {} : api.part
    let time = saved.t || 0, s = saved.s ?? START, v = 0, goal = null, face = 1, step = 0, state = 'wait', read = !!saved.read, fired = d.events.filter(e => e.at < time).length
    let speaking = null, said = 0, here = null, cand = null, since = 0, close = 0, zoom = 0, fin = null, beat = 0, lastBeat = 0, squealed = {}, waves = [], ringing = false, lastSave = time, shakeAt = 0, camX = null, begun = 0, closed = false
    const lamp = !flags.c15_batti, garland = !!flags.c15_haar, withKadam = !!flags.c15_kad

    // ---- picture
    const cv = el('canvas','c15-room'), pad = el('button','c15-pad'); pad.type = 'button'; pad.setAttribute('aria-label',t(api.scene.goal))
    const clock = el('b','c15-clock'), call = el('p','c15-call',t(d.call)), strip = el('div','c15-strip'), hand = el('i','c15-hand')
    const face3 = el('div','c15-face'); face3.append(TK.photo('mysa')); const words = el('p','c15-words'); face3.append(words)
    const badge = el('button','c15-badge'); badge.type = 'button'; badge.append(api.icon('seal'),el('span',null,t(d.papa.badge))); badge.hidden = true
    frame.classList.add('c15-minute'); frame.append(cv,pad,call,clock,badge,strip,hand)
    const g = cv.getContext('2d'), dark = document.createElement('canvas'), k = dark.getContext('2d'); dark.width = 292; dark.height = 292
    const room = TK.photo('c15_manch'), row = TK.photo('c15_row'), brass = TK.photo('c15_batti'), her = sheet('c15_chaal',11), log = sheet('c15_log',9), mob = sheet('c15_bheed',10,2)
    const R = dice(41), crowd = [
      ...Array.from({length:12},(_,i) => ({x:300+i*25+R()*8-4,y:452,h:166+R()*14-7,kind:(i*3)%10,far:true})),
      ...Array.from({length:8},(_,i) => ({x:-4+i*47+R()*10-5,y:540,h:250+R()*16-8,kind:(i*7+2)%10}))].map(p => ({...p,phase:R()*6.28,rate:4.4+R()*2,late:R()*.9,look:R() < .5 ? 1 : 0,want:0,due:0,up:time > 3 ? 1 : 0}))
    const maa = {up:time > 31 ? 1 : 0}
    const names = (d.names || []).filter(n => !n.if || TK.test(n.if,flags))

    // ---- four places: one sign each, large before the minute, small during it
    const places = d.places.map(p => {
      const b = el('button','c15-tag '+p.id); b.type = 'button'; const title = el('b'); title.append(el('u',null,t(p.name)),el('s',null,t(p.tag || p.name))); b.append(title,el('span',null,t(p.mean))); b.onclick = () => { begin(); walk(SPOT[p.id]) }
      frame.append(b); return {...p,s:SPOT[p.id],p:at(SPOT[p.id]),tag:b,glow:0}
    })
    frame.append(face3)

    // ---- words and buttons under the picture
    const panel = el('div','c15-panel'), name = el('p','c15-name'), price = el('p','c15-price'), papaLine = el('p','c15-papa'), acts = el('div','c15-acts'); panel.append(name,price,papaLine,acts); controls.append(panel)
    const goalBox = controls.parentElement?.querySelector('.t-goal'), help = controls.parentElement?.querySelector('.t-help')
    const list = api.button('t-tool c15-list',t(api.scene.goal),() => { if (!api.choices.childNodes.length) { api.put(); api.choices.scrollIntoView({block:'nearest'}) } else api.choices.replaceChildren() },'more'); help?.append(list)
    const show = (kind,p) => {
      panel.dataset.at = kind; acts.replaceChildren(); name.textContent = price.textContent = papaLine.textContent = ''
      if (kind === 'wait') price.textContent = t(d.begin)
      if (kind === 'walk') price.textContent = t(d.walk)
      if (kind === 'late') { price.textContent = t(d.walk); acts.append(holder({t:api.scene.actions.at(-1).label,late:true})) }
      if (kind === 'place') { name.textContent = t(p.name); price.textContent = t(p.price); papaLine.textContent = t(p.papa); p.say.forEach(x => acts.append(holder(x))) }
      if (kind === 'papa') { name.textContent = t(d.papa.badge); const b = api.button('t-choice main',t(d.papa.ask),() => open()); acts.append(b) }
    }
    // A button that has to be held until the words are out.
    function holder(x) {
      const b = el('button','t-choice c15-hold'); b.type = 'button'; const small = el('small',null,t(d.hold)); b.append(el('i'),el('span',null,t(x.t)),small)
      const down = e => { if (fin || speaking) return; begin(); speaking = {x,b,text:t(x.t).replace(/[“”]/g,'')}; b.classList.add('on'); goal = null; api.say(null); fx.unlock(); if (here && MIC[here.id]) squeal(here.id); if (e?.pointerId != null) try { b.setPointerCapture(e.pointerId) } catch {} }
      const up = () => { if (!speaking || speaking.b !== b || fin) return; const enough = said > .12; speaking = null; b.classList.remove('on'); if (enough) { api.sound('breath'); api.buzz([10,30,10]); api.say(d.swallow) } }
      b.onpointerdown = down; b.onpointerup = b.onpointercancel = up; b.oncontextmenu = e => e.preventDefault()
      b.onkeydown = e => { if ((e.key === 'Enter' || e.key === ' ') && !e.repeat) { e.preventDefault(); down() } }; b.onkeyup = e => { if (e.key === 'Enter' || e.key === ' ') up() }; b.onblur = up
      b.speak = down; return b
    }

    // ---- the thumb
    function begin() { if (state !== 'wait') return; state = 'live'; begun = performance.now(); if (goalBox) goalBox.hidden = true; frame.classList.add('live'); Ear.wake(); fx.unlock(); api.sound('tick'); api.buzz(14); if (time >= 2 && time < 43) fx.mood('crowd') }
    function walk(to) { if (fin || state === 'papa') return; goal = clamp(to,0,TOTAL) }
    let finger = null, placed = null
    // She goes to the spot under the thumb and stops there; a ring of light pulls a little. At the edge of the picture she walks on.
    function point() { placed = finger; const b = pad.getBoundingClientRect(), [x,y] = toWorld(finger[0]-b.x,finger[1]-b.y), to = near(x,y), p = places.find(p => Math.abs(p.s-to) < 40); goal = p ? p.s : to }
    pad.onpointerdown = e => { if (fin) return; if (state === 'papa') return shut(); begin(); finger = [e.clientX,e.clientY]; point(); try { pad.setPointerCapture(e.pointerId) } catch {} }
    pad.onpointermove = e => { if (finger) { finger = [e.clientX,e.clientY]; if (Math.hypot(finger[0]-placed[0],finger[1]-placed[1]) > 7) point() } }
    pad.onpointerup = pad.onpointercancel = () => { if (!finger) return; finger = null; const p = places.find(p => Math.abs(p.s-(goal ?? s)) < 62); if (p) goal = p.s }
    pad.onkeydown = e => { const q = {ArrowLeft:-1,ArrowRight:1}[e.key]; if (q) { e.preventDefault(); begin(); const next = places.map(p => p.s).filter(x => q > 0 ? x > s+20 : x < s-20); if (next.length) walk(q > 0 ? Math.min(...next) : Math.max(...next)) } }
    badge.onclick = () => { begin(); if (Math.abs(s-TRAY) < 60) open(); else { walk(TRAY-8); badge.wish = true } }

    // ---- Papa's phone: seven of the sixty seconds
    let letter = null
    function open() {
      if (read || fin || state !== 'live' || time > 52) return
      state = 'papa'; goal = null; speaking = null; badge.hidden = true; const text = t(d.papa.text), from = time
      letter = el('div','c15-letter'); const card = el('div','c15-note'), body = el('p'), foot = el('small',null,t(d.papa.after)); card.append(el('header',null,t(['Papa','Papa'])),body,foot); letter.append(card); letter.onpointerdown = () => shut(); frame.append(letter); show('none'); api.sound('paper'); api.buzz(20)
      letter.tick = () => { const n = Math.min(text.length,Math.round((time-from)/5*text.length)); if (n !== body.textContent.length) body.textContent = text.slice(0,n); if (time-from > 4) read = true; foot.classList.toggle('in',time-from > 5.2); if (time-from >= d.papa.cost) shut() }
    }
    function shut() { if (!letter) return; const n = letter; letter = null; n.classList.add('gone'); setTimeout(() => n.remove(),260); state = 'live'; here = null; api.save({read}) }

    // ---- the room answers
    const turn = (quick,to) => crowd.forEach(p => { p.want = to ?? 'her'; p.due = time+(quick ? .06+R()*.22 : R()*1.3) })
    function squeal(id) { if (squealed[id] || time < 2) return; squealed[id] = true; if (!fast) Ear.squeal(); waves.push({p:MIC[id],at:time}); turn(true); shakeAt = time; api.buzz([16,20,40]); line(d.squeal) }
    let lineOff
    function line(pair) { if (!pair) return; strip.replaceChildren(api.copy([pair])); strip.classList.add('in'); lineOff = time+3.4 }
    function event(e) {
      if (e.if && !TK.test(e.if,flags)) return
      if (e.t) line(e.t)
      if (e.kind === 'crowd') { fx.mood('crowd'); api.sound('clap') }
      if (e.kind === 'phone') { if (!read) { ringing = true; badge.hidden = false; api.sound('buzz'); api.buzz([40,60,40]) } }
      if (e.kind === 'maa') api.sound('step')
      if (e.kind === 'hush') { fx.mood('still'); if (!fast) Ear.hum(); turn(false) }
      if (e.kind === 'heart') { Ear.still(); strip.classList.remove('in'); if (!fast) api.pulse(true); lastBeat = time; frame.classList.add('heart') }
    }

    // ---- the end of the minute
    function speak() { fin = {x:speaking.x,set:speaking.x.set,at:performance.now()}; close = 1; finish() }
    function finish() {
      frame.classList.add('over'); badge.hidden = true; strip.classList.remove('in'); api.pulse(false); Ear.still(); fx.mood('still'); clock.textContent = '21:00:00'; api.sound('bell'); api.buzz([30,60,60]); closed = true
      if (help) help.hidden = true; api.choices.replaceChildren(); api.say(null)
      const silent = fin.set === d.silent.set; show('none'); if (silent) line(d.silent.t)
      api.later(() => { if (silent) api.timeout(); else api.win({set:[fin.set,...read ? [d.papa.set] : []]}) },silent ? 1900 : 2300)
    }
    function runOut() { if (fin) return; shut(); fin = {set:d.silent.set,at:performance.now()}; close = 0; finish() }

    // ---- one frame of the minute
    let last = 0
    function live(dt) {
      if (state === 'wait') return
      const limit = d.sec, free = api.timerOn || fast
      if (!speaking || time < limit-.05) time = Math.min(limit-(free ? 0 : 1),time+dt)
      while (fired < d.events.length && d.events[fired].at <= time) event(d.events[fired++])
      if (ringing && !read && time < 50 && Math.floor(time-6)%5 === 0 && Math.floor(time-dt-6)%5 !== 0) { api.sound('buzz'); api.buzz(24); badge.classList.remove('ring'); void badge.offsetWidth; badge.classList.add('ring') }
      if (time > 50 || read) badge.hidden = true
      if (lineOff && time > lineOff) { strip.classList.remove('in'); lineOff = 0 }
      if (time >= 50 && time-lastBeat >= .9) lastBeat += .9
      if (Math.floor(time) !== Math.floor(lastSave)) { lastSave = time; api.save({t:time,s,read}) }
      if (letter) letter.tick()
      // walking
      if (finger && !speaking && state === 'live') { const b = pad.getBoundingClientRect(), q = (finger[0]-b.x)/b.width; if (q < .1 || q > .9) point() }
      if (speaking) goal = null
      const far = goal == null ? 0 : goal-s, want = Math.abs(far) < 2 ? 0 : Math.sign(far)*Math.min(225,30+Math.abs(far)*4.5)
      v += clamp(want-v,-900*dt,900*dt); if (goal == null && Math.abs(v) < 6) v = 0
      if (goal != null && Math.abs(far) < 2) { s = goal; v = 0; goal = null }
      s = clamp(s+v*dt,0,TOTAL); if (Math.abs(v) > 8) { face = v < 0 ? -1 : 1; const before = Math.floor(step*2); step += Math.abs(v)*dt/92; if (Math.floor(step*2) !== before) api.sound('step') }
      // where is she standing?
      let p = places.find(q => Math.abs(q.s-s) < 34) || null; if (p && Math.abs(v) > 60) p = null
      if (p !== cand) { cand = p; since = time }
      if (here && p !== here && !speaking) here = null
      if (p && p !== here && time-since > .22 && !speaking && state === 'live') { here = p; face = p.id === 'row' || p.id === 'kursi' ? 1 : -1; api.say(null); show('place',p); api.buzz(12); api.sound('latch'); if (MIC[p.id]) squeal(p.id); else turn(false) }
      if (!p && !speaking && state === 'live') { const kind = ringing && !read && time < 50 && Math.abs(s-TRAY) < 46 ? 'papa' : !free && time >= 55 ? 'late' : 'walk'; if (panel.dataset.at !== kind) show(kind); if (badge.wish && Math.abs(s-TRAY) < 12) { badge.wish = false; open() } }
      places.forEach(q => { q.glow = mix(q.glow,q === here ? 1 : 0,Math.min(1,dt*8)); q.tag.classList.toggle('here',q === here) })
      // the words come out only while the thumb is down
      said = speaking ? said+dt/d.press : Math.max(0,said-dt*2.4); close = mix(close,speaking ? 1 : 0,Math.min(1,dt*(speaking ? 5 : 7)))
      if (speaking) { speaking.b.style.setProperty('--p',Math.min(1,said)); const n = Math.ceil(clamp(said*1.08)*speaking.text.length); if (words.textContent.length !== n) { words.textContent = speaking.text.slice(0,n); if (n%4 === 0) api.sound('voice') } } else { if (words.textContent) words.textContent = words.textContent.slice(0,Math.floor(words.textContent.length*.8)); acts.querySelectorAll('.c15-hold').forEach(b => b.style.setProperty('--p',said)) }
      face3.style.opacity = close > .97 ? 1 : close; face3.style.setProperty('--z',1.16-.16*Math.min(1,said))
      if (speaking && said >= 1) { if (speaking.x.late) return runOut(); return speak() }
      if (time >= limit && !speaking) runOut()
    }

    // ---- camera
    let view = {k:1,x:0,y:0}, box = {w:0,h:0,d:1}, wide = false
    const toWorld = (x,y) => [(x-view.x)/view.k,(y-view.y)/view.k], toBox = (x,y) => [x*view.k+view.x,y*view.k+view.y]
    function camera(dt) {
      const w = frame.clientWidth, h = frame.clientHeight, dp = Math.min(2,window.devicePixelRatio || 1); if (!w || !h) return false
      if (cv.width !== Math.round(w*dp) || cv.height !== Math.round(h*dp)) { cv.width = Math.round(w*dp); cv.height = Math.round(h*dp) } box = {w,h,d:dp}; wide = w/h > 1.5
      const all = w/W, rest = h-H*all, top = wide ? rest/2 : rest*.46
      const kk = h/H*(wide ? 1.16 : 1.02), z = state === 'wait' && !fin ? 0 : 1; zoom = calm || fast ? z : mix(zoom,z,Math.min(1,dt*3.2)); const q = soft(zoom)
      const [x,y] = at(s); let tx = x+(state === 'live' && !fin ? clamp(v*.28,-60,60) : 0)
      if (fin?.set === 'c15_anjali') tx = 320; if (fin?.set === 'c15_chaar') tx = 880; if (fin?.set === 'c15_kursi') tx = 1000; if (fin?.set === 'c15_row') tx = 300
      const half = w/2/kk; tx = clamp(tx,half,W-half); camX = camX == null || calm ? tx : mix(camX,tx,Math.min(1,dt*(fin ? 2.2 : 4.2)))
      const beatIn = time >= 50 && !calm && !fin ? .012*Math.exp(-(time-lastBeat)*6) : 0, sk = !calm && shakeAt && time-shakeAt < .4 ? (.4-(time-shakeAt))*9 : 0
      const kz = mix(all,kk,q)*(1+beatIn); view = {k:kz,x:mix(0,w/2-camX*kz,q)+Math.sin(time*90)*sk,y:mix(top,h-H*kz+(wide ? 0 : H*kz*.012),q)}
      return true
    }

    // ---- drawing
    const put = (sh,i,x,foot,h,flip,a = 1) => { if (!sh.ok()) return; const w = sh.img.naturalWidth/sh.cols, hh = sh.img.naturalHeight/sh.rows, ww = h*w/hh; g.save(); g.globalAlpha = a; g.translate(x,foot-h*.967); if (flip) g.scale(-1,1); g.drawImage(sh.img,(i%sh.cols)*w+1,Math.floor(i/sh.cols)*hh+2,w-2,hh-3,-ww/2,0,ww,h); g.restore() }
    const oval = (x,y,rx,ry,fill) => { g.fillStyle = fill; g.beginPath(); g.ellipse(x,y,rx,ry,0,0,7); g.fill() }
    const pool = (x,y,r,col,a) => { const m = g.createRadialGradient(x,y,0,x,y,r); m.addColorStop(0,rgba(col,a)); m.addColorStop(1,rgba(col,0)); g.fillStyle = m; g.fillRect(x-r,y-r,r*2,r*2) }
    function people(dt,hx) {
      const clap = time > 2 && time < 43 && !fin && state !== 'wait'
      for (const p of crowd) {
        if (time > 2+p.late || fin) p.up = Math.min(1,p.up+dt*1.7)
        if (p.want && time >= p.due) { p.look = p.want === 'her' ? (hx > p.x+40 ? 1 : hx < p.x-40 ? -1 : 0) : p.want; if (p.want === 'her' && R() < .004) p.due = time+R() }
        const beat = clap && p.up >= 1 ? Math.abs(Math.sin(time*p.rate+p.phase)) : 0, breath = calm ? 0 : Math.sin(time*1.3+p.phase)*.8, foot = p.y+(1-soft(p.up))*(p.far ? 24 : 34)-beat*(p.far ? 1.6 : 2.4)+breath
        put(mob,p.kind+(p.look ? 10 : 0),p.x,foot,p.h,p.look < 0,fin ? 1-.6*clamp((performance.now()-fin.at)/500) : 1)
        if (clap && p.up >= 1 && !p.far) { const a = .10+.12*beat; oval(p.x+(p.look < 0 ? -8 : 8),foot-p.h*.36,7-beat*2,9,'rgba(196,132,82,'+a+')') }
      }
    }
    function draw(dt,now) {
      if (!room.complete || !room.naturalWidth) return
      const [hx,hy] = at(s), b = box.d; g.setTransform(1,0,0,1,0,0); g.globalAlpha = 1; g.fillStyle = '#0b0705'; g.fillRect(0,0,cv.width,cv.height); g.setTransform(view.k*b,0,0,view.k*b,view.x*b,view.y*b)
      if (zoom < .98 && !wide) { g.globalAlpha = .5*(1-zoom); g.drawImage(room,0,0,W,40,0,view.y/-view.k,W,view.y/view.k+1); g.globalAlpha = 1 }
      g.drawImage(room,0,0,W,H)
      const quiet = time >= 43, buzz = quiet && !fin ? .5+.5*Math.sin(now/19)*Math.sin(now/47) : .3+.1*Math.sin(now/300); g.globalCompositeOperation = 'lighter'; pool(141,84,quiet ? 150 : 110,'#ffbf66',.12+.16*buzz); g.globalCompositeOperation = 'source-over'
      people(dt,hx)
      // Maa and whoever holds her hand
      if (time > 30 || fin) maa.up = Math.min(1,maa.up+dt*.9); const up = soft(maa.up)
      put(log,withKadam ? 4 : 5,434,506,172,false); if (up < .5) put(log,0,374,506+up*4,172*(1+up*.03),false,1-up*.4); if (up > .3) put(log,1,378,507+(1-up)*52,178,false,clamp((up-.3)*2.4))
      if (time > 30 && time < 36 && !fin) { g.globalCompositeOperation = 'lighter'; pool(380,400,100,'#ffb868',.22*Math.sin((time-30)/6*Math.PI)); g.globalCompositeOperation = 'source-over' }
      if (withKadam) put(log,6,586,442,152,true)
      if (time > 37 && time < 42 && !fin) { const x = withKadam ? 580 : 452, y = withKadam ? 330 : 382, q = soft((time-37)*2.4)*soft((42-time)*2); g.save(); g.globalAlpha = q; g.strokeStyle = '#1a2436'; g.lineWidth = 11; g.lineCap = 'round'; g.beginPath(); g.moveTo(x-(withKadam ? -4 : 12),y+16); g.lineTo(x,y-34); g.stroke(); g.strokeStyle = '#b07a4c'; g.lineWidth = 4; for (const e of [-5,5]) { g.beginPath(); g.moveTo(x+e*.3,y-38); g.lineTo(x+e,y-60); g.stroke() } g.globalCompositeOperation = 'lighter'; pool(x,y-46,46,'#ffcf8a',.5); g.restore() }
      // Ratan on the stage; the garland is in his hands or already round her neck
      const eager = time > 16 && time < 21 && !fin; put(log,garland ? 8 : 7,806,436+(eager ? Math.sin(now/160)*1.5 : 0),168,true,fin && fin.set !== 'c15_chup' ? 1-.85*clamp((performance.now()-fin.at)/500) : 1); if (eager) { g.globalCompositeOperation = 'lighter'; pool(772,350,80,'#ff9a35',.3); g.globalCompositeOperation = 'source-over' }
      if (lamp) { if (brass.complete) g.drawImage(brass,628,292,51,57) } else { g.strokeStyle = 'rgba(240,206,150,.34)'; g.lineWidth = 2; g.beginPath(); g.ellipse(652,350,17,3.4,0,0,7); g.stroke() }
      // places on the floor
      for (const p of places) { const [x,y] = p.p, a = state === 'wait' ? .75+.25*Math.sin(now/420) : .42+.5*p.glow, rx = 44+6*p.glow, ry = 10+2*p.glow; g.globalCompositeOperation = 'lighter'; pool(x,y-4,70,'#ffcf86',.16+.26*p.glow); g.globalCompositeOperation = 'source-over'; g.strokeStyle = 'rgba(255,214,146,'+a+')'; g.lineWidth = 2.6; g.beginPath(); g.ellipse(x,y,rx,ry,0,0,7); g.stroke() }
      if (row.complete) g.drawImage(row,0,410,510,210)
      const purse = time < 25 && state !== 'fin'; put(log,purse ? 2 : 3,134,580,212,false)
      if (purse) { oval(330,512,17,12,'#3a2417'); g.strokeStyle = '#6b4526'; g.lineWidth = 3; g.beginPath(); g.arc(330,502,10,Math.PI,0); g.stroke() }
      if (time > 25 && time < 30 && !fin) { g.globalCompositeOperation = 'lighter'; pool(330,500,90,'#ffd28c',.34*Math.abs(Math.sin((time-25)*2.6))); g.globalCompositeOperation = 'source-over' }
      if (ringing && !read && !fin && time < 50) { const q = .5+.5*Math.sin(now/90); g.globalCompositeOperation = 'lighter'; pool(612,528,54,'#a8dcff',.35+.35*q); g.globalCompositeOperation = 'source-over'; g.fillStyle = '#dff3ff'; g.beginPath(); g.moveTo(602,534); g.lineTo(619,530); g.lineTo(624,533); g.lineTo(607,537); g.fill() }
      // she
      const h = tall(hy), sat = fin && (fin.set === 'c15_row' || fin.set === 'c15_kursi') ? soft((performance.now()-fin.at-250)/500) : 0
      if (sat > .5) put(her,10,fin.set === 'c15_row' ? 330 : 1116,fin.set === 'c15_row' ? 584 : 438,h*.99,fin.set === 'c15_kursi')
      else {
        g.globalCompositeOperation = 'lighter'; const lit = state === 'wait' ? .26 : .34+.2*said; pool(hx-6,hy-h*.52,h*.62,'#ffb765',lit); pool(hx,hy-4,86,'#ffc77e',lit*.7); g.globalCompositeOperation = 'source-over'; oval(hx,hy+1,38,7,'rgba(0,0,0,.55)'); const moving = Math.abs(v) > 24, i = moving ? Math.floor(((step*8)%8+8)%8) : speaking && here && MIC[here.id] || fin && MIC[here?.id] ? 9 : 8, foot = hy+5; put(her,i,hx,foot,h,face < 0,1-sat)
        if (garland) { const f = face; g.save(); g.globalAlpha = 1-sat; for (let q = 0;q <= 9;q++) { const a = q/9, x = hx+f*(h*.012+Math.sin(a*Math.PI)*h*.055), y = foot-h*.967+h*(.205+a*.2); oval(x,y,h*.016,h*.016,q%2 ? '#e2862a' : '#f0a63c') } g.restore() }
      }
      for (const w of waves) { const q = (time-w.at)/.9; if (q < 1) { g.strokeStyle = 'rgba(255,240,214,'+(1-q)*.8+')'; g.lineWidth = 2.5; for (let i = 0;i < 3;i++) { const r = 10+q*120-i*18; if (r > 0) { g.beginPath(); g.arc(w.p[0],w.p[1],r,0,7); g.stroke() } } } }
      shade(hx,hy-h*.45,now)
      call15(now)
      if (fin) ending(now)
    }
    // the room goes dark round her
    function shade(x,y,now) {
      const hold = clamp(said), beat = time >= 50 && !fin ? Math.exp(-(time-lastBeat)*5) : 0, base = state === 'wait' ? .16 : fin ? .9 : time < 43 ? mix(.12,.42,time/43) : time < 50 ? .62 : .80-.12*beat, a = fin ? mix(.6,.94,clamp((performance.now()-fin.at)/700)) : mix(base,.86,hold)
      k.globalCompositeOperation = 'source-over'; k.clearRect(0,0,292,292); k.fillStyle = 'rgba(6,5,8,'+a+')'; k.fillRect(0,0,292,292); k.globalCompositeOperation = 'destination-out'
      const sx = 292/box.w, sy = 292/box.h, hole = (wx,wy,r,q) => { const [bx,by] = toBox(wx,wy); k.save(); k.translate(bx*sx,by*sy); k.scale(sx*view.k,sy*view.k); const m = k.createRadialGradient(0,0,r*.2,0,0,r); m.addColorStop(0,'rgba(0,0,0,'+q+')'); m.addColorStop(1,'rgba(0,0,0,0)'); k.fillStyle = m; k.fillRect(-r,-r,r*2,r*2); k.restore() }
      hole(x,y+20,mix(time >= 50 ? 190+26*beat : 250,150,hold),.96); if (fin) { const q = soft((performance.now()-fin.at)/1100); if (fin.set === 'c15_anjali') hole(150,500,170,.92*q); if (fin.set === 'c15_chaar') [842,907,972,1037].forEach((x,i) => hole(x,390,66,.8*soft(q*4-i*.8))); if (fin.set === 'c15_row') hole(240,520,220,.9*q); if (fin.set === 'c15_kursi') hole(960,400,190,.5*q) } else { places.forEach(p => hole(p.p[0],p.p[1]-30,110,.5+.2*p.glow)); hole(141,90,130,.55); if (ringing && !read) hole(612,526,60,.8) }
      g.save(); g.setTransform(box.d,0,0,box.d,0,0); g.imageSmoothingEnabled = true; g.drawImage(dark,0,0,box.w,box.h); g.restore()
    }
    // The hall was dark shapes at the start. Everyone who matters gets a name, one after another; the dead have theirs too, colder.
    function call15(now) {
      if (state === 'wait') return
      const ms = fin ? performance.now()-fin.at : 0, px = Math.max(21,13/view.k), strike = fin?.set === 'c15_kursi', out = fin?.set === d.silent.set
      g.save(); g.font = 'italic 700 '+px+'px Title, serif'; g.textAlign = 'center'; g.textBaseline = 'alphabetic'
      names.forEach((n,i) => {
        let a = clamp((time-n.at)/.9); if (strike) a = Math.max(a,clamp((ms-i*30)/260)); if (a <= 0) return
        if (out) a *= 1-clamp((ms-200-i*85)/220); else if (strike) a *= 1-.45*clamp((ms-450-i*80)/300); else if (fin) a *= 1-.8*clamp((ms-300)/900)
        if (a <= .01) return
        const word = t(n.t), breath = calm ? 0 : Math.sin(now/900+i)*.06, col = n.gone ? '#b9d3e8' : '#ffe2ad'
        if (!n.gone && !fin) { g.globalCompositeOperation = 'lighter'; pool(n.x,n.y+34,54,'#ffb765',.17*a); g.globalCompositeOperation = 'source-over' }
        g.globalAlpha = clamp(a*((n.gone ? .74 : .95)+breath)); g.shadowColor = '#000'; g.shadowBlur = 9*box.d; g.fillStyle = col; g.fillText(word,n.x,n.y-(1-a)*7); g.shadowBlur = 0
        if (strike) { const q = clamp((ms-420-i*80)/240); if (q > 0) { const w = g.measureText(word).width+8; g.strokeStyle = '#ff5a42'; g.lineWidth = px*.11; g.beginPath(); g.moveTo(n.x-w/2,n.y-px*.27); g.lineTo(n.x-w/2+w*q,n.y-px*.33); g.stroke() } }
      })
      g.restore()
    }
    // every ending has its own light
    function ending(now) {
      const q = clamp((performance.now()-fin.at)/1500), col = LIGHT[fin.set], [hx,hy] = at(s); g.globalCompositeOperation = 'lighter'
      const beam = (x0,y0,x1,y1,w0,w1,a) => { const m = g.createLinearGradient(x0,y0,x1,y1); m.addColorStop(0,rgba(col,a/6)); m.addColorStop(1,rgba(col,0)); g.fillStyle = m; const n = [y1-y0,x0-x1], L = Math.hypot(...n) || 1; n[0] /= L; n[1] /= L; for (let i = 0;i < 9;i++) { const f = 1.12-i*.1, A = w0*f, B = w1*f; g.beginPath(); g.moveTo(x0+n[0]*A,y0+n[1]*A); g.lineTo(x1+n[0]*B,y1+n[1]*B); g.lineTo(x1-n[0]*B,y1-n[1]*B); g.lineTo(x0-n[0]*A,y0-n[1]*A); g.fill() } }
      if (fin.set === 'c15_anjali') { const x = mix(hx,140,soft(q*1.3)); pool(x,480,210,col,.34); pool(134,440,110,col,.34*soft(q*1.6-.5)); g.globalCompositeOperation = 'source-over'; g.globalCompositeOperation = 'lighter' }
      if (fin.set === 'c15_beti') { beam(hx+40,-40,hx,hy+10,30,120,.62*soft(q*1.5)); pool(hx,hy-90,130,col,.36*soft(q*1.5)); pool(hx,hy,90,col,.3*q) }
      if (fin.set === 'c15_chaar') { [842,907,972,1037].forEach((x,i) => { const a = soft(q*5-i-.4); if (a > 0) { beam(x+10,-30,x,436,14,48,.75*a); pool(x,390,58,col,.3*a) } }); pool(hx,hy-90,120,col,.42) }
      if (fin.set === 'c15_row') { pool(240,500,230,col,.26*soft(q*1.4)); pool(330,470,120,col,.24*soft(q*1.4)) }
      if (fin.set === 'c15_kursi') { pool(1118,430,200,col,.36*soft(q*1.4)); [845,910,975,1040].forEach((x,i) => pool(x,386,30,col,.6*soft(q*4-i*.6))) }
      if (fin.set === 'c15_chup') { if (Math.floor(now/480)%2 === 0) { pool(566,250,60,col,.95); pool(566,250,10,'#ffffff',.9) } pool(hx,hy-90,100,'#9a8a86',.16) }
      g.globalCompositeOperation = 'source-over'
    }

    // ---- signs: always inside the picture, with an arrow when their place is outside it
    function signs() {
      const waiting = state === 'wait', put = []
      for (const p of [...places].reverse()) {
        const b = p.tag, w = b.offsetWidth, h = b.offsetHeight; let x, y, off = ''
        if (waiting) { const [px,py] = toBox(...p.p), i = places.indexOf(p); if (wide) { x = box.w*(.02+.245*i); y = box.h*.16 } else { const low = i < 2; x = i === 0 ? 8 : i === 1 ? box.w-w-8 : i === 2 ? Math.max(8,box.w-24-w-places[3].tag.offsetWidth) : box.w-w-8; y = low ? Math.min(box.h-h-8,view.y+H*view.k+10) : Math.max(62,view.y+H*view.k*.34-h) } p.line = [clamp(px,x+10,x+w-10),y+(i < 2 && !wide ? 0 : h),px,py] }
        else { const [tx,ty] = toBox(...TAGAT[p.id]); x = tx-w/2; y = ty-h; if (tx < 14) { off = 'left'; x = 6; y = box.h*SIDE[p.id] } else if (tx > box.w-14) { off = 'right'; x = box.w-w-6; y = box.h*SIDE[p.id] } x = clamp(x,6,box.w-w-6); const top = Math.min(80,box.h*.3); y = clamp(y,top,box.h-h-6); for (let i = 0;i < 4;i++) { const o = put.find(o => x < o.x+o.w+3 && o.x < x+w+3 && y < o.y+o.h+3 && o.y < y+h+3); if (!o) break; y = o.y-h-4 >= top && p.id === 'upar' ? o.y-h-4 : o.y+o.h+4 } put.push({x,y,w,h}); p.line = null }
        b.style.transform = 'translate('+x.toFixed(1)+'px,'+y.toFixed(1)+'px)'; b.dataset.off = off
      }
      if (waiting && zoom < .2) { g.setTransform(box.d,0,0,box.d,0,0); g.strokeStyle = 'rgba(255,214,146,.8)'; g.fillStyle = '#ffdc9c'; g.lineWidth = 1.4; for (const p of places) { const [x0,y0,x1,y1] = p.line; g.beginPath(); g.moveTo(x0,y0); g.lineTo(x1,y1); g.stroke(); g.beginPath(); g.arc(x1,y1,3,0,7); g.fill() } }
      const [bx,by] = toBox(612,520); badge.style.transform = 'translate('+clamp(bx+30*view.k,6,box.w-badge.offsetWidth-6).toFixed(1)+'px,'+clamp(by-badge.offsetHeight*.3,40,box.h-badge.offsetHeight-6).toFixed(1)+'px)'
      const [fx1,fy1] = toBox(at(s)[0],at(s)[1]-70); hand.style.transform = 'translate('+fx1.toFixed(1)+'px,'+fy1.toFixed(1)+'px)'; hand.hidden = !waiting
    }
    const face2 = () => { const n = Math.floor(time); if (!closed) clock.textContent = time >= 60 ? '21:00:00' : '20:59:'+two(n); clock.classList.toggle('hot',time >= 50) }
    api.raf(now => { const dt = last ? Math.min(.1,(now-last)/1000) : 0; last = now; if (!fin) live(dt); if (!camera(dt)) return; draw(dt,now); signs(); face2() })
    show('wait'); face2()
    // reloaded on the card after the choice: show the room as she left it
    if (saved.solved) { fin = {set:saved.solved.set?.[0] || d.silent.set,at:performance.now()-4000}; state = 'live'; zoom = 1; closed = true; frame.classList.add('live','over'); clock.textContent = '21:00:00'; let tries = 0; const still = () => { if (!frame.isConnected) return; if ((!room.complete || !her.ok() || !mob.ok() || !log.ok()) && tries++ < 60) return void setTimeout(still,60); if (camera(.1)) { draw(.1,performance.now()); signs() } }; setTimeout(still,30) }

    // the test player walks to one of the places like a thumb would, or lets the minute pass
    return {
      solve() {
        begin(); const all = places.flatMap(p => p.say.map(x => [p,x])), n = Math.floor(Math.random()*(all.length+1))
        if (Math.random() < .4) { read = true; ringing = false }
        if (n === all.length) { time = d.sec; return runOut() }
        const [p,x] = all[n]; s = p.s; v = 0; here = p; show('place',p); const b = acts.querySelectorAll('.c15-hold')[p.say.indexOf(x)]; b.speak(); if (fast) { said = 1; speak() } else said = .55
      },
      stop() { Ear.still(); api.pulse(false); if (closed && TK.debug.route.at(-1)?.id !== api.scene.id) api.save({gone:true}) }
    }
  })

  // ================================================================== the phone nobody opens
  TAREEKH.play('c15_anpadha', api => {
    const {el,t,frame,controls,data:d,flags} = api; let n = api.part.n || 0, over = false, told = !!api.part.told, timer
    const back = api.visual(d.art); back.classList.add('c15-ground'); const day = el('i','c15-day'), phone = el('div','c15-phone'), big = el('b','c15-big'), stack = el('div','c15-stack'), pad = el('button','c15-pad'); pad.type = 'button'; pad.setAttribute('aria-label',t(api.scene.goal))
    if (!flags.c15_papa) { const x = el('span','c15-last'); x.append(api.icon('seal'),el('span',null,t(d.last))); phone.append(x) }
    phone.append(big,stack); frame.classList.add('c15-anpadha'); frame.append(back,day,pad,phone)
    const hour = i => { const h = +d.items[Math.min(i,d.items.length-1)].at.slice(0,2); return h >= 6 && h < 12 ? 'dawn' : h >= 12 && h < 18 ? 'day' : +d.items[i].at.replace(':','') >= 2215 ? 'blue' : 'warm' }
    function card(x,quick) {
      const b = el('button','c15-card'+(quick ? '' : ' come')); b.type = 'button'; const head = el('small'); head.append(el('b',null,t(x.who)),el('i',null,x.at)); b.append(head,el('span',null,t(x.t)))
      let x0 = null; const back = () => { if (x0 == null) return; x0 = null; b.style.transform = ''; if (!told) { told = true; api.save({told}); api.say(d.shut) } }
      b.onpointerdown = e => { x0 = e.clientX; try { b.setPointerCapture(e.pointerId) } catch {} }; b.onpointermove = e => { if (x0 != null) b.style.transform = 'translateX('+clamp((e.clientX-x0)*.3,-14,14)+'px)' }; b.onpointerup = b.onpointercancel = back; b.onkeydown = e => { if (e.key === 'Enter') { x0 = 0; back() } }
      stack.prepend(b); while (stack.children.length > 3) stack.lastChild.remove(); big.textContent = x.at; frame.dataset.hour = hour(d.items.indexOf(x))
    }
    function next(quick) { clearTimeout(timer); if (over || n >= d.items.length) return; card(d.items[n++],quick); api.save({n}); if (!quick) { api.sound('buzz'); api.buzz(20) } wait() }
    function wait() { clearTimeout(timer); if (n < d.items.length) timer = api.later(() => next(),n ? 3200 : 1200); else timer = api.later(end,3600) }
    function end() { if (over) return; over = true; api.win() }
    big.textContent = '21:00'; frame.dataset.hour = 'warm'; d.items.slice(0,n).forEach(x => card(x,true)); pad.onclick = () => next(); wait()
    return {solve() { while (n < d.items.length) next(true); end() },stop() { clearTimeout(timer) }}
  })

  // ================================================================== her own hand. Abhishek's torch throws her shadow on the wall; while she tells the truth the hand drifts right.
  // Two ways to stop it: drag the shadow back with a finger, or tap the button.
  TAREEKH.play('c15_aadat', api => {
    const {el,t,frame,controls,data:d,fast,calm} = api, all = d.lines
    const wall = el('div','c15-deewar'), clip = el('div','c15-clip'), arm = api.photo('c15_saaya','c15-arm'), ring = el('i','c15-jagah'), words = el('p','c15-bol',t(d.begin)), pad = el('button','k-pad c15-pakad')
    pad.type = 'button'; pad.setAttribute('aria-label',t(d.button)); clip.append(arm); wall.append(api.photo('c15_deewar','c15-wall'),ring,clip); frame.classList.add('c15-aadat'); frame.append(wall,words,pad)
    const b = api.button('t-choice main c15-wapas',t(d.button),null); controls.append(b)
    let n = api.part.n || 0, sec = 0, p = .1, last = 0, live = false, over = false, grab = null, beat = 0, rest = 0, shown = p, kick = 0
    const text = i => t(all[i].t), dur = i => Math.max(2.9,text(i).length*.072)
    const start = () => { if (live || over) return; live = true; frame.classList.add('live'); words.textContent = ''; api.sound('click') }
    const pull = by => { p = clamp(p-by); kick = .25 }
    pad.onpointerdown = e => { start(); grab = e.clientX; try { pad.setPointerCapture(e.pointerId) } catch {} }
    pad.onpointermove = e => { if (grab == null || !live) return; const dx = e.clientX-grab; grab = e.clientX; p = clamp(p+dx/frame.clientWidth*(dx < 0 ? 1.5 : .8)); if (dx < 0) kick = .2 }
    pad.onpointerup = pad.onpointercancel = () => { grab = null }
    b.onpointerdown = e => { e.preventDefault(); start(); pull(.2); api.buzz(8) }; b.onkeydown = e => { if (e.key === 'Enter' || e.key === ' ') { e.preventDefault(); start(); pull(.2) } }
    const end = () => { over = true; live = false; frame.classList.remove('close'); api.win() }
    const place = () => { arm.style.left = (-54.2+p*47.6)+'%'; arm.style.top = (46.5+(1-p)*7)+'%'; ring.style.setProperty('--n',p) }
    function slip() { p = 1; place(); live = true; rest = 1.25; sec = 0; api.sound('latch'); api.miss(d.miss) }
    api.raf(x => {
      const dt = last ? Math.min(.1,(x-last)/1000) : 0; last = x
      const w = frame.clientWidth, h = frame.clientHeight, W0 = Math.max(w,h*1168/860); wall.style.width = W0+'px'; wall.style.height = W0*860/1168+'px'; wall.style.left = -(W0-w)*.62+'px'; wall.style.top = (h-W0*860/1168)*.45+'px'
      if (!live) { shown = p = .1+(calm ? 0 : .05*Math.sin(x/700)); return place() }
      if (rest > 0) { rest -= dt; if (rest < .75) p = Math.max(.14,p-dt*2.2); if (rest <= 0) words.textContent = ''; return place() }
      sec += dt; const k = clamp(sec/dur(n)), bump = Math.exp(-(((k-all[n].at)/.15)**2)); kick = Math.max(0,kick-dt)
      if (sec > 0) p = clamp(p+(.175+.03*n+.50*bump)*(grab == null ? 1 : .62)*(kick ? .35 : 1)*dt)
      const full = text(n), c = Math.max(0,Math.ceil(k*1.12*full.length)); if (words.textContent.length !== Math.min(full.length,c)) { words.textContent = full.slice(0,c); if (c%4 === 0) api.sound('voice') }
      frame.classList.toggle('close',p > .66); if (p > .3 && x-beat > 1000-740*p) { beat = x; if (p > .66) api.sound('heart'); api.buzz(Math.round(6+22*p)) }
      place(); if (p >= 1) return slip()
      if (sec >= dur(n)) { n++; api.save({n}); if (n >= all.length) return end(); sec = -.55; p = Math.max(.1,p-.12); words.textContent = '' }
    })
    place()
    return {solve() { if (over) return; n = all.length; end() },stop() { live = false }}
  })

  // ================================================================== she listens: Philo speaks, and is seen, only while the thumb is down
  TAREEKH.play('c15_suno', api => {
    const {el,t,frame,controls,data:d} = api, all = d.lines
    const pics = (d.art || [api.scene.art]).map(a => { const v = api.visual(a); v.classList.add('c15-yaad'); frame.append(v); return v }), box = el('div','c15-suno'), dots = el('i','c15-kitna'); frame.classList.add('c15-sunna'); frame.append(box,dots)
    const b = el('button','t-choice main k-press-hold'); b.type = 'button'; b.append(el('span',null,t(d.label))); controls.append(b)
    let n = api.part.n || 0, down = false, sec = 0, last = 0, over = false, row = null
    const text = i => t(all[i]).split('|').at(-1), need = i => 1.5+text(i).length*.052
    const show = () => { box.replaceChildren(); row = el('p'); box.append(row); pics.forEach((v,i) => v.classList.toggle('on',i === Math.min(n,pics.length-1))); dots.style.setProperty('--n',n/all.length) }
    const drop = () => { if (!down || over) return; down = false; b.classList.remove('on'); frame.classList.remove('sun'); if (sec > .5) { sec = 0; api.sound('breath'); api.miss(d.slip,{quiet:true}) } }
    const press = e => { if (over) return; down = true; last = 0; b.classList.add('on'); frame.classList.add('sun'); show(); api.say(null); if (e?.pointerId != null) try { b.setPointerCapture(e.pointerId) } catch {} }
    b.onpointerdown = press; b.onpointerup = b.onpointercancel = drop; b.oncontextmenu = e => e.preventDefault()
    b.onkeydown = e => { if ((e.key === 'Enter' || e.key === ' ') && !e.repeat) { e.preventDefault(); press() } }; b.onkeyup = e => { if (e.key === 'Enter' || e.key === ' ') drop() }; b.onblur = drop
    const end = () => { over = true; down = false; api.win() }
    api.raf(x => { const dt = last ? Math.min(.1,(x-last)/1000) : 0; last = x; if (!down || over) return; sec += dt; const full = text(n), k = Math.min(full.length,Math.ceil(sec/.045)); if (row && row.textContent.length !== k) { row.textContent = full.slice(0,k); if (k%5 === 0) api.sound('voice') } if (sec >= need(n)) { sec = 0; n++; api.save({n}); if (n >= all.length) return end(); show(); api.buzz(8) } })
    show(); if (n < all.length) row.textContent = '…'
    return {solve() { if (over) return; n = all.length; frame.classList.add('sun'); show(); row.textContent = text(all.length-1); end() },stop() { down = false }}
  })

  // ================================================================== Ratan's garland with twelve-year-old words behind it
  TAREEKH.art('c15_haar', (box,s,{el,t,photo,fx}) => {
    box.classList.add('c15-haar'); const pic = photo('tent','c15-flowers'), card = el('div','c15-old'); card.append(el('small',null,t(s.day)),el('p',null,t(s.ask)),el('p','me',t(s.said))); box.append(pic,card); return fx.weather(box,'dust')
  })

  // ================================================================== the last picture. The table from 31 December; a sheet of paper lies on it in real perspective.
  // On an end card it has three states: 1 the picture and its lines, 2 the lamp is off and one line stands in the dark, 3 the score.
  const onto = (w,h,[a,b,c,e]) => {   // the flat sheet w x h, laid on four points of the table
    const x1 = b[0]-c[0], x2 = e[0]-c[0], sx = a[0]-b[0]+c[0]-e[0], y1 = b[1]-c[1], y2 = e[1]-c[1], sy = a[1]-b[1]+c[1]-e[1], det = x1*y2-x2*y1, u = (sx*y2-x2*sy)/det, v = (x1*sy-sx*y1)/det
    return 'matrix3d('+[(b[0]-a[0]+u*b[0])/w,(b[1]-a[1]+u*b[1])/w,0,u/w,(e[0]-a[0]+v*e[0])/h,(e[1]-a[1]+v*e[1])/h,0,v/h,0,0,1,0,a[0],a[1],0,1].map(n => +n.toFixed(9)).join(',')+')'
  }
  const PAGE = ['Do ungliyon se type karte the, madam. Chai bina cheeni ke peete the aur kisi ko batate nahi the. Bhindi se chidh thi. Phir bhi kha li, kyunki maine banayi thi. Sunday ko akhbaar mein laal pen se galtiyaan theek karte the. Ghar kabhi der se nahi aaye. Isliye main khaana garam karti rahi. Solah saal aapki diary sambhaali. Jo likhna tha, hamesha nahi likha.',
    'He typed with two fingers, madam. He took his tea without sugar and told nobody. He hated okra. He ate it because I had made it. On Sundays he corrected the newspaper with a red pen. He never once came home late. That is why I kept the food warm. I looked after your diary for sixteen years. I did not always write in it what I should have.']
  const SHEET = {
    j:[760,400,['small',['Mahim ki patni ka naam?','The wife from Mahim: name?']],['hand',['Naam sahi.','Name correct.']],['sign',['Anjali','Anjali']]],
    m:[760,470,['head',['Court Room 6','Court Room 6']],['row',['1. Nandini Bhave','1. Nandini Bhave']],['row',['2. V. S. Rege','2. V. S. Rege']],['row',['3. Datta Kale','3. Datta Kale']],['row',['4. Philomena Pinto','4. Philomena Pinto']],['row pen',['5. Mysa Sahay','5. Mysa Sahay']],['seal',['Asli court','Real court']]],
    l:[760,470,['head',['Court Room 6','Court Room 6']],['row',['1. Nandini Bhave','1. Nandini Bhave']],['row',['2. V. S. Rege','2. V. S. Rege']],['row',['3. Datta Kale','3. Datta Kale']],['row',['4. Philomena Pinto','4. Philomena Pinto']],['row',['5.','5.']],['seal',['Asli court','Real court']]],
    t:[760,470,['q',['1. Ashok kaisa aadmi tha?','1. What was Ashok like?']],['ink',PAGE],['ask',['2. Aur aap, madam?','2. And you, madam?']]],
    tk:[760,470,['q',['1. Solah saal mere paas kyun ruki?','1. Why did you stay sixteen years?']],['ink',PAGE],['ask',['2. Aur aap, madam?','2. And you, madam?']]],
    ts:[760,470,['q',['1. Mujhse kya sunna chahti ho?','1. What do you want to hear?']],['ink',PAGE],['ask',['2. Aur aap, madam?','2. And you, madam?']]],
    c:[760,430,['mast',['10 March','10 March']],['news',['Revaa ne akele jhooth bola','Revaa lied alone']],['cols',['','']],['mark',['?','?']]],
    b:[800,250,['plate',['Mysa Sahay','Mysa Sahay']]],
    a:[330,640,['clock',['21:00','21:00']],['ping',['Papa · 1 unread','Papa · 1 unread']]]
  }
  const LIE = {a:[[640,790],[812,780],[850,1030],[646,1046]],b:[[520,790],[925,776],[966,914],[494,932]],'-':[[560,752],[906,739],[990,982],[470,1000]]}
  TAREEKH.art('c15_mez',(box,s,{el,t,photo,fx}) => {
    const page = document.querySelector('#app .t-page'), last = !!s.coda, fast = !!window.TAREEKH_FAST, timers = [], later = (f,ms) => timers.push(setTimeout(f,fast ? Math.min(ms,30) : ms))
    page.classList.remove('framed','tall'); page.classList.add('cinema'); box.classList.add('c15-mez',s.state)
    const plate = el('div','c15-plate'); box.append(plate)
    if (s.state === 'ghar') plate.append(photo('dadar','c15-ghar'))
    else {
      const add = (id,cls) => plate.append(photo(id,cls))
      if (s.state === 'thandi') add('c15_mez_thandi','ek')
      else { add('c15_mez','ek'); if (s.state === 'khaali') add('c15_mez_khaali','do'); if (last) add(s.state === 'khaali' ? 'c15_mez_raat' : 'c15_mez_thandi','raat') }
      if (s.state === 'garam' || s.state === 'khaali') plate.append(el('i','c15-bhaap'),el('i','c15-bhaap b'))
      const page1 = SHEET[s.panna]; if (page1) { const [w,h,...rows] = page1, n = el('div','c15-panna '+s.panna[0]); n.style.width = w+'px'; n.style.height = h+'px'; n.style.transform = onto(w,h,LIE[s.panna[0]] || LIE['-']); for (const [cls,words] of rows) n.append(el('p',cls,t(words))); if (s.panna[0] === 'c') n.append(photo('mysa','c15-foto')); const shadow = el('div','c15-panna chhaaya '+s.panna[0]); shadow.style.cssText = n.style.cssText; plate.append(shadow,n) }
    }
    const fit = () => {
      const w = box.clientWidth, h = box.clientHeight; if (!w || !h) return
      const wide = innerWidth/innerHeight >= 1.2 && !(innerWidth <= 635 && innerHeight >= 545), k = wide ? Math.max(.5*w/1168,h/1060) : Math.max(w/1168,Math.min(w/830,h/1097))
      plate.style.transform = 'translate('+(w-1168*k).toFixed(1)+'px,'+(wide ? Math.min(0,(h-1097*k)*.3) : 0).toFixed(1)+'px) scale('+k.toFixed(4)+')'
    }
    const watch = new ResizeObserver(fit); watch.observe(box); fit()
    if (!last) return () => watch.disconnect()
    page.dataset.raat = '1'
    let off, card
    queueMicrotask(() => {
      const content = page.querySelector('.t-content'), lines = content?.querySelector('.t-lines'); if (!lines || !box.isConnected) return
      lines.querySelectorAll('.t-name').forEach(b => b.replaceWith(b.textContent)); lines.querySelectorAll('p,span').forEach(n => n.normalize())   // no links in the last lines
      const ask = el('div','c15-akhir'), coda = el('p','c15-coda',t(s.coda)); if (s.haath) ask.append(el('p',null,t(s.haath)))
      off = () => {
        if (page.dataset.raat !== '1' || content.classList.contains('coming')) return
        page.dataset.raat = '2'; box.classList.add('off'); fx.mood('still'); fx.sound(s.state === 'ghar' ? 'buzz' : 'click'); fx.buzz(s.state === 'ghar' ? [70,90,70] : 22); page.querySelector('.t-story').scrollTop = 0
        later(() => { if (s.state !== 'ghar') fx.sound('breath') },1500); later(() => more.classList.add('in'),3600)
      }
      card = () => { page.dataset.raat = '3'; fx.sound('paper'); page.querySelector('.t-story').scrollTop = 0 }
      const b = TK.button('t-choice main',t(s.bujhao),() => off()), more = TK.button('t-text-btn c15-hisaab',t(s.hisaab),() => card()); ask.append(b); lines.after(ask,coda,more)
      if (s.haath) { const bulb = el('button','c15-bulb'); bulb.type = 'button'; bulb.setAttribute('aria-label',t(s.bujhao)); bulb.onclick = e => { if (!content.classList.contains('coming')) { e.stopPropagation(); off() } }; plate.append(bulb) }
    })
    return () => { watch.disconnect(); timers.forEach(clearTimeout); delete page.dataset.raat }
  })
})()
