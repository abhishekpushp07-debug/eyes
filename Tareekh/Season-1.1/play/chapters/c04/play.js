// Chapter 4 · four plays (c04_ring, c04_taal, c04_likho, c04_stage) and the drawings.
// People are cut from the season's own photographs and shown only as dark shapes in light (review/c04/make/cut.py, peaks.py).
;(() => {
  'use strict'
  const T = TAREEKH, TAU = Math.PI*2
  const clamp = (x,a,b) => Math.max(a,Math.min(b,x)), mix = (a,b,k) => a+(b-a)*k, ease = k => k*k*(3-2*k)
  const load = id => { const i = new Image(); i.src = T.asset('art',id) || ''; return i }
  const ready = i => i.complete && i.naturalWidth > 0
  const node = (cls,parent,tag = 'div') => { const n = document.createElement(tag); n.className = cls; parent?.append(n); return n }
  // a 16:9 stage that covers any box, with an SVG on top (160 x 90)
  const fit = (box,id) => { const o = node('c4-box',box), i = node('c4-fit',o); if (id) i.append(T.photo(id,'c4-pic')); return i }
  const draw = (into,html,box = '0 0 160 90') => { into.insertAdjacentHTML('beforeend','<svg class="c4-svg" viewBox="'+box+'" aria-hidden="true">'+html+'</svg>'); return into.lastElementChild }
  const say = (hi,en) => T.lang === 'en' ? en : hi
  // a dark twin of a cut-out picture, to fade light up and down
  const shadeOf = (img,colour,size) => { const c = document.createElement('canvas'); const w = img.naturalWidth, h = img.naturalHeight; c.width = w; c.height = h; const g = c.getContext('2d'); g.drawImage(img,0,0); g.globalCompositeOperation = 'source-atop'; g.fillStyle = colour; g.fillRect(0,0,w,h); return c }

  // ═════════════ 00:11 · a phone that stops twice. You pick it up three times, then you change one word
  TAREEKH.play('c04_ring', api => {
    const {frame,controls,data:d} = api, box = node('c4-seat',frame); box.append(api.visual({art:'view04_1',x:100,y:100,zoom:2.3,tint:'night'}))
    const phone = node('c4-phone',box), clock = node('',phone,'time'); clock.textContent = d.at; const who = node('who',phone); node('c4-q',who).textContent = '?'; const name = node('',who,'b'), state = node('',who,'small'); node('dot',who)
    const log = node('c4-log',controls), b = api.button('t-choice main c4-hold',d.label); controls.append(b)
    const label = x => { b.firstChild.textContent = api.t(x) }, look = (cls,n,st) => { phone.className = 'c4-phone '+cls; name.textContent = api.t(n); state.textContent = api.t(st) }
    let step = api.part.step || 0, mode = '', over = false, sec = 0, tick
    const add = (x,first) => { const n = api.copy([x]); for (const p of n.children) p.classList.add('in'); n.classList.add('pop'); if (first) log.replaceChildren(); log.append(n); n.scrollIntoView({block:'nearest',behavior:'instant'}); if (!/^[^|]*$/.test(api.t(x))) api.sound('voice') }
    let skip = null; const wait = (fn,ms) => { const id = api.later(fn,ms); skip = () => { skip = null; clearTimeout(id); fn() } }   // a tap brings the next line at once
    const say3 = (list,then) => { let i = 0; const go = () => { if (i >= list.length) return wait(() => { skip = null; then() },900); const x = list[i]; add(x,i === 0); if (i === d.clasp && list === d.three) { api.sound('shutter'); api.sound('step'); api.buzz([20,40,20]) } i++; wait(go,Math.min(2900,1000+api.t(x).length*26)) }; go() }
    function ring() { if (over) return; mode = 'ring'; b.hidden = false; label([d.label,d.again,d.third][step]); look('ring',d.who,d.coming); const go = () => { if (mode !== 'ring' || !frame.isConnected) return; api.sound('ring'); api.buzz([60,60,60]); api.later(go,2700) }; go() }
    function answer() {
      if (mode !== 'ring') return; mode = 'talk'; b.hidden = true; sec = 0; look('live',d.who,['00:00','00:00']); clearInterval(tick); tick = setInterval(() => { if (!phone.classList.contains('live')) return; sec++; state.textContent = '00:'+String(sec).padStart(2,'0') },1000); api.sound('click'); api.say(null)
      if (step < 2) { api.later(() => api.sound('breath'),500); api.later(() => { look('gone',d.who,d.gone); api.sound('latch'); api.buzz(30); step++; api.save({step}); say3(step === 1 ? d.one : d.two,ring) },1700) }
      else say3(d.three,() => { step = 3; api.save({step}); mine() })
    }
    // your own phone: he is saved under a warning you typed
    function mine() {
      clearInterval(tick); mode = 'name'; phone.className = 'c4-phone mine'; clock.textContent = api.t(d.mine); who.replaceChildren(); const line = node('c4-name',who); line.append(api.t(d.pre)); const cut = node('',line,'button'); cut.type = 'button'; cut.textContent = api.t(d.cut); line.append(api.t(d.post)); cut.onclick = rub; add(d.ask,true); const goal = frame.closest('.t-page')?.querySelector('.t-goal span'); if (goal) goal.textContent = api.t(d.task); label(d.rub); b.hidden = false; api.sound('paper')
      cut.setAttribute('aria-label',api.t(d.rub))
    }
    function rub() { if (mode !== 'name') return; mode = 'end'; over = true; const cut = who.querySelector('button'); cut.classList.add('gone'); cut.disabled = true; b.hidden = true; api.sound('type'); api.buzz([14,30,14]); api.later(() => { cut.classList.add('shut'); api.sound('note') },620); api.later(() => api.win(),1900) }
    b.onclick = () => mode === 'name' ? rub() : answer(); phone.onclick = e => { if (mode === 'ring' && !e.target.closest('button')) answer(); else skip?.() }; log.onclick = e => { if (!e.target.closest('button')) skip?.() }
    if (step >= 3) mine(); else ring()
    return {solve() { const go = () => { if (over || !frame.isConnected) return; if (mode === 'ring') answer(); else if (mode === 'name') return rub(); setTimeout(go,api.fast ? 40 : 400) }; go() },stop() { clearInterval(tick); mode = 'off' }}
  })

  // ═════════════ 18:05 · one, two, clap: three mirrors, three times, the last in the dark
  TAREEKH.play('c04_taal', api => {
    const {frame,controls,data:d} = api, BEAT = [.95,.80,.80], box = node('c4-taal',frame); box.append(T.photo('view04_2'))
    const lamps = [[0,71],[29,48],[52,25],[75,0]].map(([l,r]) => { const i = T.photo('c04_roshan','lamp'); i.style.clipPath = 'inset(0 '+r+'% 0 '+l+'%)'; box.append(i); return i }), word = node('c4-count',box,'b'), tally = node('k-count',controls,'b')
    let round = api.part.round || 0, t0 = 0, seen = -1, over = false, off = 0, wide = 0
    const show = () => { tally.textContent = round+' / 3' }, dark = () => lamps.forEach(x => x.classList.remove('on')), speak = x => { word.textContent = x; word.classList.remove('in'); void word.offsetWidth; word.classList.add('in') }
    const hit = () => {
      if (over || !t0) return; const p = ((performance.now()-t0)/1000/BEAT[Math.min(round,2)])%4
      if (Math.abs(p-2) > .36+wide) { wide = Math.min(.2,wide+.06); dark(); t0 = 0; off = performance.now()+900; seen = -1; word.textContent = ''; return api.miss(d.miss) }
      good()
    }
    const good = () => { round++; api.save({round}); show(); api.sound('clap'); api.buzz([20,30,40]); lamps.forEach(x => x.classList.add('on')); speak(api.t(d.button)); if (round >= 3) { over = true; return api.later(() => api.win(),900) } api.say(d.good[round-1]); t0 = 0; seen = -1; off = performance.now()+1700 }
    const b = api.button('t-choice main c4-hold',d.button); controls.prepend(b); b.onpointerdown = e => { e.preventDefault(); hit() }; b.onclick = e => { if (!e.detail) hit() }
    // two thumbs landing together are a clap; one thumb alone is only a tap
    const thumbs = new Map(), two = navigator.maxTouchPoints > 1; box.style.touchAction = 'none'; box.onpointerdown = e => { e.preventDefault(); if (!two || e.pointerType === 'mouse') return hit(); const n = performance.now(); thumbs.set(e.pointerId,n); const near = [...thumbs.values()].filter(x => n-x < 240).length; if (near > 1) { thumbs.clear(); hit() } else api.sound('tick') }; box.onpointerup = box.onpointercancel = e => thumbs.delete(e.pointerId)
    show()
    api.raf(() => {
      const now = performance.now(); if (over || now < off) return; if (!t0) { t0 = now+400; dark(); word.textContent = ''; return } if (now < t0) return
      const k = Math.floor((now-t0)/1000/BEAT[round])%4; if (k === seen) return; seen = k
      if (k === 0) dark(); if (k === 3) dark()
      if (k < 2) { if (round < 2) { lamps[k].classList.add('on') } if (round < 2 || k === 0) speak(api.t(d.count[k])); else word.textContent = ''; api.sound('step') } else word.textContent = ''
    })
    return {solve() { while (round < 3 && !over) good() }}
  })

  // ═════════════ 21:14 · two hands, one switch
  TAREEKH.play('c04_stage', api => {
    const {frame,controls,data:d,flags} = api, wrote = d.who === 'seema'
    const brassOn = wrote || !flags.c4_brass, boxOn = !wrote && !flags.c4_box, comes = !wrote && !brassOn && !boxOn
    const IMG = {hand:load(wrote ? 'c04_hand_s' : 'c04_hand_k'),crowd:load('c04_crowd'),brass:load('c04_switch'),box:load('c04_box'),run:load('c04_run')}, DARK = {}
    const shot = node('c4-stage',frame), cv = node('c4-cv',shot,'canvas'), g = cv.getContext('2d'), pad = node('c4-pad',shot)
    pad.setAttribute('role','img'); pad.setAttribute('aria-label',api.t(api.scene.goal))
    const clock = node('c4-clock',shot); const digits = node('',clock,'b'), note = node('',clock,'small')
    const bar = node('k-two',controls), pullL = api.button('t-choice',d.left,() => pull(0)), pullR = api.button('t-choice',d.right,() => pull(1)); bar.append(pullL,pullR)

    let W = 100, H = 60, px = 1, claps = api.part.claps || 0, over = false, dead = false, clapAt = -9, cool = 0, flash = 0, kick = 0, now = 0, last = 0, idle = 0, said = 0, wave = 0, nearSaid = -9, danger = 0, beat = false
    const FULL = api.scene.timer?.sec || 45; let sharp = 2, slow = 0, left = api.part.left ?? FULL, grace = 7, acted = -9
    let light = 0, aim = [.26,.42,.70,1][claps]
    const hands = [0,1].map(i => ({i,x:0,y:0,vx:0,vy:0,a:0,ring:0,grab:null,turn:0,push:0,sh:0})), petals = [], sparks = []
    const home = i => ({x:i ? 76 : 24,y:H*.70}), brass = () => ({x:comes ? mix(116,64,ease(1-left/FULL)) : 50,y:H*.45}), gift = () => ({x:81,y:H*.42})
    // where each hand wants to go, and whether that thing can hurt
    const want = i => {
      const b = brass(), side = i ? 7 : -7
      if (comes) return {x:b.x > 90 ? 50+side*1.6 : b.x+side*1.6,y:b.y+6,live:false}
      if (i && boxOn) return {x:gift().x-7,y:gift().y+5,live:true,box:true}
      return {x:50+side*(brassOn ? 1 : 1.6),y:b.y+4,live:brassOn}
    }
    const hot = (x,y) => { const b = brass(), q = gift(); return (brassOn && Math.hypot(x-b.x,y-b.y) < 15) || (boxOn && Math.hypot(x-q.x+4,y-q.y) < 14) }
    const place = () => hands.forEach((h,i) => { const p = home(i); h.x = p.x; h.y = p.y })

    // ---- the hall: nine rows, an aisle, one empty chair
    let seed = 41; const rnd = () => (seed = (seed*16807)%2147483647)/2147483647
    const HALL = [], F = 75
    for (let r = 0;r < 9;r++) { const D = 36+r*8.5, span = 50/F*D+5; for (let x = -span+rnd()*2;x < span;x += 5.3+rnd()*.5) { if (Math.abs(x+26) < 4) continue; const seat = r === 2 && !HALL.some(p => p.seat) && x > -17 && x < -11; HALL.push({x,D,r,k:Math.floor(rnd()*12),seat,up:0,at:null,ph:rnd(),dy:rnd()*1.1-.5}) } }
    HALL.sort((a,b) => b.D-a.D)
    const rise = (who,from) => HALL.forEach(p => { if (!p.seat && p.at == null && who(p)) p.at = now+from+(Math.abs(p.x+14)*.012+p.r*.035)+p.ph*.22 })
    const first = p => p.r === 2 || (p.x < -13 && p.r < 5 && p.ph < .45)

    const size = () => { const r = shot.getBoundingClientRect(); if (!r.width) return; const k = Math.min(sharp,window.devicePixelRatio || 1), was = H; cv.width = Math.round(r.width*k); cv.height = Math.round(r.height*k); px = cv.width/100; H = cv.height/px; if (was !== H) hands.forEach(h => { h.y *= H/was }) }
    const watch = new ResizeObserver(size); watch.observe(shot); size(); place()
    if (claps) { aim = light = [.26,.42,.70,1][claps]; if (claps > 1) HALL.forEach(p => { if (first(p) && !p.seat) { p.at = -5; p.up = 1 } }) }

    // ---- sound of one pair of hands, of a row, of a hall
    const smack = n => { api.sound('shutter'); api.sound('step'); if (n > 1) { api.sound('clap'); api.later(() => api.sound('clap'),170) } if (n > 2) for (let i=1;i<9;i++) api.later(() => api.sound('clap'),i*210) }
    function boom(x,y) {
      claps++; clapAt = now; cool = .42; flash = api.calm ? .35 : claps > 2 ? 1 : .8; kick = api.calm ? 0 : 1; idle = 0; said = 0; aim = [.26,.42,.70,1][claps]
      smack(claps); api.buzz(claps > 2 ? [50,40,50,40,120] : [35,30,20]); api.say(null)
      for (let i=0;i<10+claps*8;i++) { const a = rnd()*TAU, v = 26+rnd()*46; sparks.push({x,y,vx:Math.cos(a)*v,vy:Math.sin(a)*v*.8,t:0,l:.35+rnd()*.35}) }
      if (claps < d.claps) {
        hands.forEach((h,i) => { h.vx = (i ? 1 : -1)*(api.calm ? 60 : 105); h.vy = 18; h.ring = 0; if (h.grab) h.grab.fresh = true })
        api.save({claps,left})
        if (claps === 1) { api.later(() => api.sound('step'),340); api.say(d.one) } else { rise(first,.12); api.say(d.two) }
        if (api.fast) HALL.forEach(p => { if (p.at != null) p.up = 1 })
        return
      }
      over = true; api.save({claps,left}); api.later(() => api.sound('dhun'),900); api.pulse(false); hands.forEach(h => { h.grab = null }); pullL.disabled = pullR.disabled = true; clock.classList.add('done')
      rise(() => true,.05); if (api.fast) { light = 1; HALL.forEach(p => { if (!p.seat) p.up = 1 }) }
      api.slam(d.three); T.fx.mood?.('crowd')
      if (!api.calm) for (let i=0;i<74;i++) petals.push({x:rnd()*108-4,y:-6-rnd()*H*.9,z:.5+rnd()*.8,r:rnd()*TAU,s:rnd()*4-2,c:['#ffb02e','#ff8a1c','#ffcf5a','#e9591c'][i%4]})
      if (boxOn) { api.later(() => { bite = 1; api.say(d.takes) },2000); api.later(fall,4100) } else api.later(() => api.win(),2300)
    }
    let bite = 0
    const fall = () => { if (bite === 2) return; bite = 2; aim = light = 0; api.sound('glass'); api.sound('door'); api.buzz([160]); T.fx.mood?.('still'); api.say(null); api.later(() => api.win(),1500) }
    // two hands near each other close by themselves; next to live brass they slide past
    let snap = null
    function meet() {
      if (over || snap || cool > 0 || now-acted > 1.1) return
      const [a,b] = hands, x = (a.x+b.x)/2, y = (a.y+b.y)/2
      if (Math.hypot(a.x-b.x,a.y-b.y) > 17) return
      if (hot(x,y)) { if (now-nearSaid > 4 && (a.grab || b.grab)) { nearSaid = now; api.say(d.near); api.sound('tick') } return }
      snap = {t:0,x,y,ax:a.x,ay:a.y,bx:b.x,by:b.y}
    }
    function pull(i) {
      if (over || dead) return
      const h = hands[i], o = hands[1-i], b = want(i), at = Math.hypot(h.x-b.x,h.y-b.y) < 20 && b.live, p = at ? home(i) : o, l = Math.hypot(p.x-h.x,p.y-h.y) || 1, go = Math.min(at ? 20 : 15,l)
      acted = now; grace = 0; h.push = .16; h.px = (p.x-h.x)/l*go/.16; h.py = (p.y-h.y)/l*go/.16; h.ring = 0; api.sound('whoosh'); api.buzz(12)
    }
    // ---- the thumb (or two of them)
    const at = e => { const r = shot.getBoundingClientRect(); return [(e.clientX-r.x)/r.width*100,(e.clientY-r.y)/r.height*H] }
    pad.onpointerdown = e => {
      if (over || dead) return
      const [x,y] = at(e); let h = null, best = 30; for (const k of hands) { if (k.grab) continue; const q = Math.min(Math.hypot(k.x-x,k.y-y),Math.hypot(k.x-x,k.y+14-y)); if (q < best) { best = q; h = k } }
      if (!h) return
      pad.setPointerCapture?.(e.pointerId); h.grab = {id:e.pointerId,ox:h.x-x,oy:h.y-y,x,y}; h.push = 0; acted = now; grace = 0; api.sound(wrote ? 'tick' : 'click'); api.buzz(10); e.preventDefault()
    }
    pad.onpointermove = e => { const h = hands.find(k => k.grab?.id === e.pointerId); if (h) { [h.grab.x,h.grab.y] = at(e); if (h.grab.fresh) { h.grab.ox = h.x-h.grab.x; h.grab.oy = h.y-h.grab.y; h.grab.fresh = now-clapAt < .22 } } }
    pad.onpointerup = pad.onpointercancel = e => { const h = hands.find(k => k.grab?.id === e.pointerId); if (h) h.grab = null }
    pad.oncontextmenu = e => e.preventDefault()

    function touched(h) {
      h.ring = 0; h.grab = null; const p = home(h.i), l = Math.hypot(p.x-h.x,p.y-h.y) || 1; h.push = .2; h.px = (p.x-h.x)/l*130; h.py = (p.y-h.y)/l*130; left = Math.max(4,left-5); danger = 1; api.shake(); api.miss(want(h.i).box ? d.touchBox || d.touch : d.touch)
    }
    function help() {
      // planted before, never named: a lone pair of hands in the dark, a count of two, his own hands twitching towards each other
      if (idle > 7 && said < 1) { said = 1; const p = HALL.find(q => q.r === 2 && q.x > -8 && !q.seat); if (p && p.at == null) { p.solo = now } smack(1) }
      else if (said === 1 && (idle > 13 || left < 22)) { said = 2; api.say(d.nudge[claps ? 1 : 0]); api.sound('voice') }
      else if (said === 2 && (idle > 18 || left < 16)) { said = 3; wave = now; smack(1); const p = HALL.find(q => q.solo); if (p) p.solo = now }
      else if (said === 3 && now-wave > 1.6 && (idle > 23 || left < 13)) { said = 4; wave = now; api.say(d.last) }
      else if (said >= 4 && now-wave > 5) wave = now
    }
    function step(dt) {
      now += dt; cool = Math.max(0,cool-dt); flash = Math.max(0,flash-dt*3.6); kick = Math.max(0,kick-dt*4); danger = Math.max(0,danger-dt*2); light += (aim-light)*Math.min(1,dt*(over ? 5 : 3))
      if (!over && !dead) {
        if (grace > 0) grace -= dt; else { idle += dt; if (api.timerOn) { left -= dt; if (left <= 0) return end() } else left = Math.max(FULL/6,left-dt) }
        help()
      }
      const some = hands.some(h => h.grab); let close = 0; if (some) acted = now
      for (const h of hands) {
        const w = want(h.i), ox = h.x, oy = h.y
        if (over) { const grab = bite && h.i, tx = grab ? gift().x-6 : h.i ? 78 : 22, ty = grab ? gift().y+5 : H*.36+(bite ? 0 : Math.sin(now*7+h.i)*1.2), sp = bite ? 2.6 : 7; if (now-clapAt > .16) { h.x += (tx-h.x)*Math.min(1,dt*sp); h.y += (ty-h.y)*Math.min(1,dt*sp) } }
        else if (snap) { /* moved below */ }
        else if (h.grab && !h.grab.fresh) { const k = Math.min(1,dt*17), tx = clamp(h.grab.x+h.grab.ox,6,94), ty = clamp(h.grab.y+h.grab.oy,H*.2,H*.94); let dx = tx-h.x, dy = ty-h.y; const pullIn = Math.hypot(w.x-tx,w.y-ty) < 18 && w.live ? .22 : 0; h.x += dx*k*(1-pullIn)+(w.x-h.x)*pullIn*k*.5; h.y += dy*k*(1-pullIn)+(w.y-h.y)*pullIn*k*.5; h.vx = h.vy = 0 }
        else if (h.push > 0) { const q = Math.min(dt,h.push); h.push -= dt; h.x += h.px*q; h.y += h.py*q }
        else if (Math.abs(h.vx)+Math.abs(h.vy) > 6) { h.x += h.vx*dt; h.y += h.vy*dt; const f = Math.pow(.0009,dt); h.vx *= f; h.vy *= f; h.x = clamp(h.x,12,88); h.y = clamp(h.y,H*.3,H*.84) }
        else if (!dead) { const dx = w.x-h.x, dy = w.y-h.y, l = Math.hypot(dx,dy), v = (grace > 0 ? .3 : 1)*(left < 15 ? 7.4 : 4.4)*(some ? 1.5 : 1)*Math.pow(1.12,claps)*(.55+.45*Math.sin(now*2.3+h.i*2)); if (l > .6) { h.x += dx/l*Math.min(l,v*dt); h.y += dy/l*Math.min(l,v*dt) } }
        const far = Math.hypot(w.x-h.x,w.y-h.y), risk = w.live && !over && !snap ? clamp(1-(far-7)/14,0,1) : 0; close = Math.max(close,risk)
        if (risk > .98 && !h.grab && h.push <= 0) { h.ring += dt/2.5; if (h.ring >= 1) touched(h) } else h.ring = Math.max(0,h.ring-dt*1.4)
        h.sh = api.calm ? 0 : risk*.55+h.ring*.7
        const sx = h.i ? 90 : 10, lean = Math.atan2(h.x-sx,H+52-h.y); h.a += (lean+clamp((h.x-ox)/Math.max(dt,.008)*.0016,-.16,.16)-h.a)*Math.min(1,dt*14)
      }
      if (snap) { snap.t += dt/.085; const k = Math.min(1,snap.t), q = k*k, [a,b] = hands; a.x = mix(snap.ax,snap.x-4.6,q); a.y = mix(snap.ay,snap.y,q); b.x = mix(snap.bx,snap.x+4.6,q); b.y = mix(snap.by,snap.y,q); if (k >= 1) { const s = snap; snap = null; boom(s.x,s.y) } } else meet()
      const gap = Math.hypot(hands[0].x-hands[1].x,hands[0].y-hands[1].y), nudge = wave && now-wave < 1.5 ? Math.sin((now-wave)/1.5*Math.PI) : 0
      for (const h of hands) h.turn += ((over && now-clapAt > .25 ? bite && h.i ? 1.2 : .25 : Math.max(clamp((46-gap)/28,0,1),nudge*.8))*3-h.turn)*Math.min(1,dt*13)
      if (close > .5 !== beat) { beat = close > .5; if (!over) api.pulse(beat) }
      for (const p of HALL) if (p.at != null && now > p.at) p.up += (1-p.up)*Math.min(1,dt*8)
      for (const s of sparks) { s.t += dt; s.x += s.vx*dt; s.y += s.vy*dt; s.vy += 60*dt; s.vx *= .97 } while (sparks.length && sparks[0].t > sparks[0].l) sparks.shift()
      for (const p of petals) { p.y += (17+p.z*13)*dt; p.x += Math.sin(now*1.6+p.r)*5*dt; p.r += p.s*dt; if (p.y > H+4) { p.y = -4; p.x = rnd()*100 } }
      const t0 = d.clock[0].split(':').reduce((s,x) => s*60+ +x,0), t1 = d.clock[1].split(':').reduce((s,x) => s*60+ +x,0), s = Math.min(t1,Math.floor(mix(t1,t0,left/FULL))); digits.textContent = [Math.floor(s/3600),Math.floor(s/60)%60,s%60].map(x => String(x).padStart(2,'0')).join(':')
      const hotClock = left < 13 && !over; if (hotClock !== clock.classList.contains('hot')) { clock.classList.toggle('hot',hotClock); note.textContent = hotClock ? api.t(api.scene.timer?.say) : '' }
      if (hotClock && Math.floor(left/1.1) !== Math.floor((left+dt)/1.1)) { api.sound('heart'); api.buzz(18) }
      if (!over && Math.floor(left) !== Math.floor(left+dt)) api.save({left})
    }
    function end() { dead = true; left = 0; aim = 0; api.pulse(false); api.sound('door'); digits.textContent = d.clock[1]; clock.classList.add('hot'); setTimeout(() => shot.isConnected && api.timeout(),750) }

    // ---- picture
    const glow = (x,y,r,c,a) => { if (a <= .004) return; const q = g.createRadialGradient(x,y,0,x,y,r); q.addColorStop(0,'rgba('+c+','+a+')'); q.addColorStop(.35,'rgba('+c+','+a*.34+')'); q.addColorStop(1,'rgba('+c+',0)'); g.fillStyle = q; g.fillRect(x-r,y-r,r*2,r*2) }
    const dark = (k,colour) => DARK[k] ||= ready(IMG[k]) ? shadeOf(IMG[k],colour) : null
    function hall(L) {
      const yh = H*.36, q = g.createLinearGradient(0,0,0,H); q.addColorStop(0,'#050305'); q.addColorStop(.30,`rgb(${20+44*L},${10+15*L},${14+10*L})`); q.addColorStop(.42,`rgb(${15+34*L},${8+11*L},${11+8*L})`); q.addColorStop(1,'#050304'); g.fillStyle = q; g.fillRect(-4,-4,108,H+8)
      // the balcony and its small lamps
      g.fillStyle = `rgb(${14+42*L},${7+14*L},${9+8*L})`; g.fillRect(-4,yh-10.5,108,3.4); g.fillStyle = `rgba(255,190,110,${.10+.35*L})`; g.fillRect(-4,yh-10.6,108,.28)
      for (let i=0;i<9;i++) { const x = 4+i*11.5; g.globalCompositeOperation = 'lighter'; glow(x,yh-8.6,4.2,'255,176,96',.16+.40*L); g.globalCompositeOperation = 'source-over' }
      const im = IMG.crowd, dk = dark('crowd','rgba(5,4,10,.86)'); if (!ready(im)) return
      const cw = im.naturalWidth/13, ch = im.naturalHeight/3
      const one = p => {
        const s = F/p.D, w = 6.857*s, h = 12*s, up = p.seat ? 0 : p.up, bounce = up > .5 && over && !api.calm ? Math.abs(Math.sin(now*6.4+p.ph*2))*.45 : 0, Y = 12+p.dy+up*3.6+bounce, x = 50+p.x*s, y = yh+(25.5-Y)*s
        let pose = 0; if (!p.seat && (up > .35 || p.solo && now-p.solo < 1.1)) { const f = over ? 3.1+p.ph*.8 : 1.7, c = p.solo && up < .35 ? (now-p.solo)*2.2 : now*f+(over ? p.ph : p.ph*.10); pose = c%1 < .36 || api.calm ? 2 : 1 }
        const lit = p.seat ? .30+.55*L : p.solo && now-p.solo < 1.1 && up < .35 ? .75 : clamp(up*(.34+.58*L)+(1-up)*(.10+.30*L),0,1), sx = (p.seat ? 12 : p.k)*cw, sy = pose*ch
        const X = x-w/2, Z = y-6.55*s; if (X > 104 || X+w < -4) return
        const body = src => { g.drawImage(src,sx,sy,cw,ch,X,Z,w,h); if (up > .05) g.drawImage(src,sx,sy+ch-5,cw,2,X,Z+h-.12,w,up*5*s+.2) }
        if (dk) body(dk); g.globalAlpha = lit; body(im); g.globalAlpha = 1
      }
      const K = wrote ? mix(flags.c4_brass ? 90 : 104,57,Math.pow(1-left/FULL,.8)) : null; let done = !wrote
      for (const p of HALL) { if (!done && p.D < K) { done = true; runner(K,yh,L) } one(p) }
      if (!done) runner(K,yh,L)
      if (L > .75) { g.globalCompositeOperation = 'lighter'; const q = g.createLinearGradient(0,yh-4,0,yh+34); q.addColorStop(0,'rgba(255,190,110,0)'); q.addColorStop(.4,'rgba(255,176,96,'+(L-.75)*.95+')'); q.addColorStop(1,'rgba(255,150,70,0)'); g.fillStyle = q; g.fillRect(-4,yh-4,108,38); g.globalCompositeOperation = 'source-over' }
      const f = g.createLinearGradient(0,yh+34,0,H); f.addColorStop(0,'rgba(4,2,3,0)'); f.addColorStop(1,'rgba(4,2,3,.94)'); g.fillStyle = f; g.fillRect(-4,yh+30,108,H)
    }
    function runner(D,yh,L) {
      const im = IMG.run; if (!ready(im)) return; const s = F/D, h = 20*s, w = h*200/340, x = 50-26*s, y = yh+(25.5-19.3)*s, f = over || api.calm ? 0 : Math.floor(now*8.5)%4
      g.globalCompositeOperation = 'lighter'; glow(x,y+h*.42,h*.70,'255,214,150',.34+.26*L); g.globalCompositeOperation = 'source-over'; g.drawImage(im,f*200,0,200,340,x-w/2,y,w,h); const dk = dark('run','rgba(12,7,10,.9)'); if (dk) { g.globalAlpha = .12; g.drawImage(dk,f*200,0,200,340,x-w/2,y,w,h); g.globalAlpha = 1 }
    }
    function beams(L) {
      g.globalCompositeOperation = 'lighter'
      for (const [i,x] of [18,50,82].entries()) {
        const y = H*.075, a = (i === 1 ? .30 : .06)+L*L*(i === 1 ? .55 : .75), sw = over && !api.calm ? Math.sin(now*1.7+i*2.1)*9 : 0, tx = 50+(x-50)*.35+sw, q = g.createLinearGradient(x,y,tx,H*1.02); q.addColorStop(0,`rgba(255,226,170,${a*.42})`); q.addColorStop(.5,`rgba(255,205,140,${a*.13})`); q.addColorStop(1,'rgba(255,190,120,0)')
        g.fillStyle = q; g.beginPath(); g.moveTo(x-1.1,y); g.lineTo(x+1.1,y); g.lineTo(tx+23,H*1.05); g.lineTo(tx-23,H*1.05); g.fill(); glow(x,y,7+10*a,'255,240,210',Math.min(1,a*1.3)); glow(x,y,2.2+2*a,'255,255,250',Math.min(1,a*1.9))
      }
      if (!api.calm) for (let i=0;i<34;i++) { const x = (i*37.7+now*(1.1+i%5*.4))%104-2, y = (i*23.3+Math.sin(now*.5+i)*5)%H; glow(x,y,.5+(i%3)*.25,'255,230,180',(.08+.34*L)*Math.abs(Math.sin(now*.7+i))) }
      g.globalCompositeOperation = 'source-over'
    }
    function things(L) {
      const b = brass(), bw = 37, bh = bw*560/520, show = brassOn || comes
      if (!show) { g.globalAlpha = .5; g.fillStyle = '#d9c08a'; for (const x of [45,55]) { g.beginPath(); g.ellipse(x,b.y+9,2.4,.9,0,0,TAU); g.fill() } g.globalAlpha = 1 }
      else if (ready(IMG.brass)) {
        const im = IMG.brass, x = b.x-bw/2, y = b.y-bh*0.369, cut = .62, near = brassOn ? Math.max(...hands.map(h => clamp(1-Math.hypot(h.x-b.x,h.y-b.y)/34,0,1))) : 0
        g.drawImage(im,0,0,520,560*cut,x,y,bw,bh*cut); g.drawImage(im,0,560*cut-4,520,4,x,y+bh*cut-.1,bw,H)
        const dk = dark('brass','rgba(8,4,4,.8)'); if (dk) { g.globalAlpha = over ? .62 : clamp(.42-L*.3-near*.3,0,.5); g.drawImage(dk,0,0,520,560*cut,x,y,bw,bh*cut); g.drawImage(dk,0,560*cut-4,520,4,x,y+bh*cut-.1,bw,H); g.globalAlpha = 1 }
        if (brassOn && !over) { g.globalCompositeOperation = 'lighter'; glow(b.x,b.y-1,17+near*9,'255,170,60',.16+near*.42+.05*Math.sin(now*3)); glow(b.x-2.5,b.y-3.2,3.2,'255,244,210',.5+near*.4); g.globalCompositeOperation = 'source-over' }
      }
      if (boxOn && ready(IMG.box)) { const q = gift(), w = 50, h = w*400/560, sway = api.calm ? 0 : Math.sin(now*1.1)*.5, y0 = 0; g.drawImage(IMG.box,q.x-w*.40+y0,q.y-h*.36+sway,w,h); if (!over || bite === 1) { g.globalCompositeOperation = 'lighter'; glow(q.x+4,q.y,13,'255,60,50',.10+.05*Math.sin(now*3)); g.globalCompositeOperation = 'source-over' } }
    }
    function ring(h) {
      if (h.ring <= .01) return; const w = want(h.i), x = w.box ? gift().x-2 : brass().x, y = w.box ? gift().y : brass().y; g.lineWidth = 1.1; g.strokeStyle = 'rgba(255,60,40,.25)'; g.beginPath(); g.arc(x,y,15,0,TAU); g.stroke(); g.strokeStyle = '#ff4a33'; g.lineCap = 'round'; g.beginPath(); g.arc(x,y,15,-TAU/4,-TAU/4+TAU*h.ring); g.stroke()
    }
    function hand(h,L) {
      const im = IMG.hand; if (!ready(im)) return
      const k = clamp(H/90,.66,1)*(wrote ? .95 : 1), w = 40*k, hh = 64*k, jx = h.sh ? (Math.sin(now*47+h.i)+Math.sin(now*31))*h.sh*.5 : 0, jy = h.sh ? Math.cos(now*41+h.i*2)*h.sh*.5 : 0
      g.save(); g.translate(h.x+jx,h.y+jy); g.rotate(h.a+(snap || cool > .34 ? (h.i ? -.05 : .05) : 0)); if (!h.i) g.scale(-1,1)
      const f = clamp(h.turn,0,2.999), i = Math.floor(f), fr = f-i, dk = dark('hand','rgba(10,5,12,.78)'), put = (src,n) => { g.drawImage(src,n*300,0,300,480,-w/2,-hh*.19,w,hh); g.drawImage(src,n*300,474,300,5,-w/2,hh*.81-.4,w,70) }
      put(im,i); if (fr > .04) { g.globalAlpha = fr; put(im,i+1); g.globalAlpha = 1 }
      const sh = clamp(.55-L*.62,0,.6); if (dk && sh > .02) { g.globalAlpha = sh; put(dk,fr > .5 ? i+1 : i); g.globalAlpha = 1 }
      g.restore()
    }
    function paint() {
      g.setTransform(px,0,0,px,0,0); const L = light; g.save(); if (kick > 0) { const z = 1+.045*kick*kick; g.translate(50,H/2); g.scale(z,z); g.translate(-50,-H/2) }
      hall(L); beams(L); things(L); hands.forEach(ring)
      const [a,b] = hands, mx = (a.x+b.x)/2, my = (a.y+b.y)/2, gap = Math.hypot(a.x-b.x,a.y-b.y), near = over ? 0 : clamp((40-gap)/28,0,1)*(hot(mx,my) ? .25 : 1)
      if (near > 0) { g.globalCompositeOperation = 'lighter'; glow(mx,my,9+13*near,'255,214,130',near*.75); g.globalCompositeOperation = 'source-over' }
      const nudge = wave && now-wave < 1.5 && !over ? Math.sin((now-wave)/1.5*Math.PI) : 0
      if (nudge) { g.save(); g.globalAlpha = nudge*.75; g.strokeStyle = '#ffe0a0'; g.lineWidth = .5; g.setLineDash([1.6,1.6]); g.lineDashOffset = -now*9; g.beginPath(); g.moveTo(a.x+6,a.y); g.quadraticCurveTo(50,Math.max(a.y,b.y)+13,b.x-6,b.y); g.stroke(); g.restore(); a.x += nudge*.05; b.x -= nudge*.05 }
      hands.forEach(h => hand(h,L))
      g.globalCompositeOperation = 'lighter'
      const age = now-clapAt; if (age < .5 && claps) { const k = age/.5; g.strokeStyle = `rgba(255,232,180,${(1-k)*.9})`; g.lineWidth = 1.6*(1-k)+.1; g.beginPath(); g.ellipse(snapAt.x,snapAt.y,6+62*k,5+46*k,0,0,TAU); g.stroke(); glow(snapAt.x,snapAt.y,20+20*k,'255,236,190',(1-k)*.9) }
      for (const s of sparks) { g.strokeStyle = `rgba(255,214,130,${1-s.t/s.l})`; g.lineWidth = .45; g.beginPath(); g.moveTo(s.x,s.y); g.lineTo(s.x-s.vx*.03,s.y-s.vy*.03); g.stroke() }
      g.globalCompositeOperation = 'source-over'
      for (const p of petals) { g.save(); g.translate(p.x,p.y); g.rotate(p.r); g.scale(1,.45+.5*Math.abs(Math.sin(now*2+p.r*3))); g.fillStyle = p.c; g.beginPath(); g.ellipse(0,0,1.35*p.z,.85*p.z,0,0,TAU); g.fill(); g.restore() }
      g.restore()
      if (danger > 0) { g.fillStyle = `rgba(200,20,10,${danger*.35})`; g.fillRect(0,0,100,H) }
      if (bite === 2) { g.fillStyle = 'rgba(2,1,2,.97)'; g.fillRect(0,0,100,H) }
      if (dead) { g.fillStyle = `rgba(0,0,0,${clamp(1-light*4,0,1)})`; g.fillRect(0,0,100,H) }
      if (flash > 0) { g.fillStyle = `rgba(255,248,232,${flash*flash*.95})`; g.fillRect(0,0,100,H) }
      const v = g.createRadialGradient(50,H*.5,H*.4,50,H*.5,Math.max(62,H*.85)); v.addColorStop(0,'rgba(0,0,0,0)'); v.addColorStop(1,'rgba(0,0,0,'+(.6-.3*L)+')'); g.fillStyle = v; g.fillRect(0,0,100,H)
    }
    const snapAt = {x:50,y:H*.7}
    let id; const loop = t => {
      if (!shot.isConnected) return
      id = requestAnimationFrame(loop); const gapMs = last ? t-last : 16, dt = Math.min(.05,last ? gapMs/1000 : 0); last = t; slow = slow*.94+(gapMs > 26 ? .06 : 0); if (slow > .7 && sharp > .8) { sharp *= .7; slow = 0; size() }
      if (document.hidden || document.getElementById('sheet')?.open) return
      if (snap) { snapAt.x = snap.x; snapAt.y = snap.y } step(dt); paint()
    }
    digits.textContent = d.clock[0]; id = requestAnimationFrame(loop)
    if (claps >= d.claps && !api.part.solved) { over = true; api.later(() => api.win(),300) }
    return {
      solve() { while (claps < d.claps && !over) { cool = 0; snap = null; hands[0].x = 42; hands[1].x = 58; hands[0].y = hands[1].y = H*.72; snapAt.x = 50; snapAt.y = H*.72; boom(50,H*.72) } },
      stop() { cancelAnimationFrame(id); watch.disconnect(); api.pulse(false) }
    }
  })

  // ═════════════ 21:00 · hold the page while he writes
  TAREEKH.play('c04_likho', api => {
    const {frame,controls,data:d} = api, SEC = d.sec, en = api.lang === 'en'
    const desk = node('c4-likho',frame); desk.append(api.visual({art:'view04_2',x:74,y:100,zoom:2.3}))
    const page = node('c4-page',desk), head = node('c4-page-head',page); head.textContent = say('Mahim, 3 June 2011','Mahim, 3 June 2011'); const body = node('c4-page-body',page), blots = node('c4-blots',page), chars = []
    d.lines.forEach((l,k) => { const p = node('',body,'p'); api.t(l).split(' ').forEach((w,j,all) => { const s = node('c4-word',p,'span'); for (const c of w) { const x = node('',s,'i'); x.textContent = c; chars.push({n:x,line:k,first:k === 0 && j === 0}) } if (j < all.length-1) p.append(' ') }) })
    const sign = node('c4-sign',page); sign.textContent = api.t(d.sign); sign.insertAdjacentHTML('beforeend','<svg viewBox="0 0 100 14" preserveAspectRatio="none"><path d="M2 9 C 30 2, 62 13, 97 4 C 80 9, 60 12, 44 11" pathLength="1"/></svg>')
    const thumb = node('c4-press',page); thumb.innerHTML = '<b></b>'; const tip = node('',thumb,'span'); tip.textContent = say('Yahaan dabaye rakho','Press here and hold')
    const hand = node('c4-writer',desk); hand.append(T.photo('c04_pen'))
    const big = api.button('t-choice main c4-hold',d.label); controls.append(big)
    // when each letter falls, in seconds of holding: the first word takes three, the last line runs
    const nFirst = chars.filter(c => c.first).length, rest = chars.length-nFirst, tail = 1.3, FIRST = 3; const when = []
    chars.forEach((c,i) => { if (i < nFirst) when.push(nFirst === 1 ? 2.2 : i === 0 ? .8 : 2+(i/(nFirst-1))*.9); else { const k = (i-nFirst+1)/rest; when.push(FIRST+(SEC-FIRST-tail)*(1-Math.pow(1-k,1.0)*(1+.35*k))) } }); for (let i=1;i<when.length;i++) when[i] = Math.max(when[i],when[i-1]+.01)
    const surges = [1.2,4.6,7.4,9.6]
    let p = api.part.p || 0, wrote = 0, down = null, viaButton = false, amp = 1, last = 0, over = false, clock = 0, slide = 0, buzzAt = 0, scratch = 0, pen = null, held = 0, pos = []
    const spots = api.part.blots || []
    const from = n => { let x = 0, y = 0; while (n && n !== page) { x += n.offsetLeft; y += n.offsetTop; n = n.offsetParent } return [x,y] }
    const measure = () => { pos = chars.map(c => { const [x,y] = from(c.n); return [x+c.n.offsetWidth,y+c.n.offsetHeight*.74] }); const [x,y] = from(sign); pos.sign = [x,y+sign.offsetHeight*.62,sign.offsetWidth] }
    const blot = (x,y,quick) => { const b = node('c4-blot'+(quick ? '' : ' grow'),blots); b.style.left = x+'%'; b.style.top = y+'%'; b.style.rotate = (x*37%360)+'deg' }
    spots.forEach(([x,y]) => blot(x,y,true))
    const write = (n,quick) => { for (;wrote < n;wrote++) { const c = chars[wrote], a = quick ? .2 : amp; c.n.classList.add('on'); const r = (Math.sin(wrote*91.7)*43758)%1, q = (Math.sin(wrote*47.3)*24634)%1; c.n.style.transform = 'translate('+(q*a*2.6).toFixed(2)+'px,'+(r*a*4.6).toFixed(2)+'px) rotate('+(q*a*17).toFixed(1)+'deg) scale('+(1+r*a*.10).toFixed(3)+')'; if (!quick && ++scratch % 3 === 0) api.sound('type') } }
    const press = (e,b) => { if (over || down) return; viaButton = b; down = {id:e?.pointerId,x:e?.clientX || 0,y:e?.clientY || 0,cx:e?.clientX || 0,s:slide}; held = 0; thumb.classList.add('on'); big.classList.add('on'); if (!b && e) { const r = page.getBoundingClientRect(); thumb.style.left = clamp((e.clientX-r.x)/r.width*100,6,94)+'%'; thumb.style.top = clamp((e.clientY-r.y)/r.height*100,8,94)+'%' } api.say(null); api.sound('paper'); api.buzz(20) }
    const lift = () => {
      if (!down || over) return; down = null; thumb.classList.remove('on'); big.classList.remove('on')
      if (p < .15 || held < .25) return
      const at = nib(); const q = [at[0]/page.offsetWidth*100,at[1]/page.offsetHeight*100]; spots.push(q); blot(...q); if (p < FIRST) chars.filter(c => c.first).forEach(c => c.n.classList.add('smudge')); api.save({p,blots:spots}); api.miss(d.slip)
    }
    desk.onpointerdown = e => { desk.setPointerCapture?.(e.pointerId); press(e,false); e.preventDefault() }; desk.onpointermove = e => { if (down && !viaButton && e.pointerId === down.id) { down.cx = e.clientX; if (Math.hypot(e.clientX-down.x-(slide-down.s),e.clientY-down.y) > 74) lift() } }; desk.onpointerup = desk.onpointercancel = () => { if (!viaButton) lift() }
    big.onpointerdown = e => { big.setPointerCapture?.(e.pointerId); press(e,true) }; big.onpointerup = big.onpointercancel = () => lift(); big.onclick = null
    big.onkeydown = e => { if ((e.key === 'Enter' || e.key === ' ') && !e.repeat) { e.preventDefault(); press(null,true) } }; big.onkeyup = () => lift(); desk.oncontextmenu = big.oncontextmenu = e => e.preventDefault()
    const nib = () => { if (!pos.length) return [40,60]; if (wrote >= chars.length) { const k = clamp((p-(SEC-tail))/(tail-.15),0,1); return [pos.sign[0]+pos.sign[2]*k,pos.sign[1]] } const q = pos[wrote] || pos.at(-1), o = pos[Math.max(0,wrote-1)]; const k = wrote ? clamp((p-when[wrote-1])/(when[wrote]-when[wrote-1]),0,1) : clamp(p/when[0],0,1); if (!wrote || q[1] > o[1]+4) return [q[0]-chars[wrote].n.offsetWidth*(1-k)-1,q[1]]; return [mix(o[0],q[0],k),mix(o[1],q[1],k)] }
    function done() { if (over) return; over = true; p = SEC; write(chars.length,true); sign.style.setProperty('--k',1); big.classList.remove('on'); thumb.classList.remove('on'); desk.classList.add('done'); api.save({p,blots:spots}); api.later(() => { api.sound('paper'); api.buzz(30) },420); api.later(() => api.win(),1250) }
    const watch = new ResizeObserver(measure); watch.observe(page); measure(); document.fonts?.ready.then(() => desk.isConnected && measure())
    if (p) { write(when.filter(x => x <= p).length,true) }
    api.raf(t => {
      const dt = last ? Math.min(.05,(t-last)/1000) : 0; last = t; clock += dt
      const W = page.offsetWidth, jolt = surges.reduce((s,x) => { const q = p-x; return s+(q > 0 && q < .9 ? Math.sin(q/.9*Math.PI) : 0) },0)
      slide = api.calm ? 0 : (Math.sin(clock*.95)*.035+Math.sin(clock*.41+1)*.022+(down ? Math.sin(p*3.1)*jolt*.05 : 0))*W
      const drift = down && !viaButton ? Math.abs(down.cx-down.x-(slide-down.s)) : 0, aim = down ? .07+clamp((drift-9)/60,0,.42)+jolt*.62 : 1
      amp += (aim-amp)*Math.min(1,dt*(aim > amp ? 7 : 2.1)); held += down ? dt : 0
      if (down && !over) {
        p += dt*clamp(1.2-amp*.75,.35,1.12); write(when.filter(x => x <= p).length)
        if (p > SEC-tail) sign.style.setProperty('--k',clamp((p-(SEC-tail))/(tail-.15),0,1).toFixed(3))
        if (clock > buzzAt) { api.buzz(Math.round(6+amp*26)); buzzAt = clock+(.34-amp*.24)*(.7+Math.random()*.7) }
        if (Math.floor(p*2) !== Math.floor((p-dt)*2)) api.save({p,blots:spots}); if (p >= SEC) done()
      }
      const a = api.calm || over ? 0 : amp, n = clock*TAU, jx = (Math.sin(n*7.3)+Math.sin(n*11.9)*.7)*a, jy = (Math.cos(n*8.7)+Math.sin(n*13.1)*.6)*a
      page.style.transform = 'translate('+(slide+jx*1.7).toFixed(2)+'px,'+(jy*1.3).toFixed(2)+'px) rotate('+(-1.1+jx*.32).toFixed(3)+'deg)'
      const q = nib(), busy = down && !over ? 1 : 0; pen ||= [...q]; pen[0] += (q[0]-pen[0])*Math.min(1,dt*(busy ? 22 : 8)); pen[1] += (q[1]-pen[1])*Math.min(1,dt*(busy ? 22 : 8))
      const wx = busy ? Math.sin(n*3.1)*1.6 : 0, wy = busy ? Math.cos(n*3.7)*2.1 : 0, up = over ? 60 : 0
      hand.style.transform = 'translate('+(page.offsetLeft+pen[0]+slide+wx+jx*3.4+up*2).toFixed(2)+'px,'+(page.offsetTop+pen[1]+wy+jy*3.6+up).toFixed(2)+'px) rotate('+(jx*1.5).toFixed(2)+'deg)'
      thumb.style.setProperty('--a',a.toFixed(2)); thumb.classList.toggle('good',!!down && amp < .22)
    })
    return {solve() { done() },stop() { watch.disconnect() }}
  })

  // ═════════════ Drawings
  const TAPE = (x,w,text) => '<g transform="translate('+x+' 81.8) skewX(-3)"><rect x="'+-w/2+'" y="-3.6" width="'+w+'" height="7.2" rx=".6" fill="#d8c69a" opacity=".93"/><rect x="'+-w/2+'" y="-3.6" width="'+w+'" height="7.2" rx=".6" fill="url(#c4t)" opacity=".5"/><text class="c4-mono" transform="scale(1 .72)" y="2.6" text-anchor="middle" font-size="6.4" font-weight="700" fill="#241509">'+text+'</text></g>'
  TAREEKH.art('c04_tables', (box,s) => {
    if (s.when === 'close') { fit(box,'c04_brass'); return }
    if (s.when === 'film') { const f = fit(box,['c04_f0','c04_f1','c04_f2','c04_f3','c04_f4'][s.hand || 0]); f.classList.add('c4-video'); return }
    const f = fit(box,s.when === 'now' ? 'c04_t_now' : 'c04_t_set')
    draw(f,'<defs><linearGradient id="c4t" x1="0" x2="1"><stop offset="0" stop-color="#000" stop-opacity=".35"/><stop offset=".5" stop-color="#000" stop-opacity="0"/><stop offset="1" stop-color="#000" stop-opacity=".4"/></linearGradient></defs>'+TAPE(44.5,say(38,46),say('MAT CHHUO','DON’T TOUCH'))+TAPE(95.5,27,'PHOTO'))
  })
  const FLOWER = '<g fill="none" stroke="#1d2b66" stroke-width=".75" stroke-linecap="round" stroke-linejoin="round" opacity=".9">'+[0,72,144,216,288].map(a => '<path transform="rotate('+a+')" d="M0-1.7C-3.6-4-3.2-8.6-.2-9.6 3-8.8 3.7-4.2.2-1.6M-.2-3.4C-.5-5-.3-6.4 0-7.4"/>').join('')+'<circle r="1.5"/><circle r=".5" fill="#1d2b66"/><path d="M1.4 8.6C2.4 12 1.6 14.6-.6 17M.9 13C3.6 11.2 5.8 11.6 7 13.2 4.8 14.6 2.6 14.6.9 13"/></g>'
  TAREEKH.art('c04_envelope', (box,s) => {
    const f = fit(box,'c04_envelope')
    const v = draw(f,'<g transform="rotate(2.2 67.2 40.5)"><path d="M20 13 67 43.5Q67.4 43.8 67.9 43.5L114.5 13Z" fill="#6b4522" opacity=".10"/><path d="M20 13 66.6 43.3Q67.3 43.9 68 43.3L114.5 13" fill="none" stroke="#4d2f14" stroke-width=".7" opacity=".75"/><path d="M20 13.7 66.6 44Q67.3 44.6 68 44L114.5 13.7" fill="none" stroke="#fff0cf" stroke-width=".4" opacity=".55"/><path d="M20 68 52 41M114.5 68 82.500 41" stroke="#4d2f14" stroke-width=".35" opacity=".35"/><g transform="translate(66 38.5)">'+FLOWER+'</g><text class="c4-hand" x="26" y="58" font-size="9" fill="#22336f">3,00,000</text><text class="c4-hand" x="27" y="65.500" font-size="6" fill="#22336f">Sethi</text><g transform="translate(97 27) rotate(-13)" fill="none" stroke="#a5281c" opacity=".78"><rect x="'+say(-13,-16)+'" y="-4.6" width="'+say(26,32)+'" height="9.2" rx="1" stroke-width=".8"/><text class="c4-mono" y="2" text-anchor="middle" font-size="5.6" font-weight="700" fill="#a5281c" stroke="none">'+say('WAAPAS','RETURNED')+'</text></g></g>')
    if (s.slip) draw(f,'<g transform="translate(121 66) rotate(4)"><rect x="-23" y="-11" width="49" height="25" fill="#000" opacity=".34" filter="url(#c4b)"/><defs><filter id="c4b" x="-20%" y="-20%" width="140%" height="150%"><feGaussianBlur stdDeviation="1.6"/></filter><linearGradient id="c4p" x1="0" y1="0" x2="1" y2="1"><stop offset="0" stop-color="#fbf3dc"/><stop offset="1" stop-color="#dfcda2"/></linearGradient></defs><path d="M-25-12.500 24-12.500 24 11.500 20 11.900 14 11.400 8 12 1 11.500-6 12-13 11.400-19 12-25 11.600Z" fill="url(#c4p)"/><text class="c4-hand" x="-21" y="-1.6" font-size="'+say(6.5,6)+'" fill="#1d1712">'+say('Ghar bhej do.','Send her home.')+'</text><text class="c4-hand" x="-4" y="7.6" font-size="6" fill="#22336f">M. Sahay</text><path d="M-6 9.400C4 7.600 14 10 21 7.800" fill="none" stroke="#22336f" stroke-width=".55"/></g>')
    if (s.thumb) { const t = node('c4-thumb',f); t.append(T.photo('c04_thumb')) }
  })
  TAREEKH.art('c04_seat', (box,s) => {
    const f = fit(box,'c04_seats'), slip = '<rect x="-13" y="-5.2" width="26" height="10.400" fill="#f4e9cc"/><rect x="-13" y="-5.2" width="26" height="10.400" fill="#8a6231" opacity=".10"/><text class="c4-hand" text-anchor="middle" y="1.600" font-size="5" fill="#22264f">A. Sawant</text>'
    let h = '<circle cx="80" cy="21.400" r="3.300" fill="#c99b4d"/><circle cx="80" cy="21.400" r="3.300" fill="none" stroke="#5e4017" stroke-width=".4"/><text class="c4-mono" x="80" y="23.300" text-anchor="middle" font-size="5.400" font-weight="700" fill="#2a1a08">9</text>'
    h += s.slip ? '<g transform="translate(80 32) rotate(-2)"><rect x="-12" y="-4" width="26" height="10.600" fill="#000" opacity=".35"/>'+slip+'<circle cy="-4" r=".9" fill="#c8352a"/><circle cx="-.25" cy="-4.250" r=".3" fill="#fff" opacity=".7"/></g>' : '<g transform="translate(80 75.500) rotate(9) scale(1.150 .62)"><rect x="-12" y="-3.600" width="27" height="11" fill="#000" opacity=".5"/>'+slip+'</g>'
    if (s.tickets) for (let i=0;i<s.tickets;i++) { const a = (i-(s.tickets-1)/2)*25; h += '<g transform="translate(80 67) rotate('+a+') translate(0 -11)"><rect x="-3.900" y="-6.700" width="8.400" height="14" fill="#000" opacity=".35"/><path d="M-4.200-7H4.200V6.200L3 7.200 1.800 6.200.6 7.200-.6 6.200-1.800 7.200-3 6.200-4.200 7.200Z" fill="'+(i%2 ? '#f0dfb6' : '#e8cf97')+'"/><path d="M-4.200-3.300H4.200" stroke="#a5281c" stroke-width=".5" stroke-dasharray=".9 .6"/><text class="c4-mono" y="2.600" text-anchor="middle" font-size="2" fill="#5b2c17">R3·S9</text><text class="c4-mono" y="-4" text-anchor="middle" font-size="3" font-weight="700" fill="#2a1a08">'+(2023+i)+'</text></g>' }
    draw(f,h)
  })
  TAREEKH.art('c04_box', box => { draw(fit(box,'c04_boxpic'),'<g transform="matrix(.985 .015 .20 .80 124.500 58.500)" fill="#2b2118"><text class="c4-hand" text-anchor="middle" y="-3.200" font-size="5.600">M. Sahay</text><text class="c4-mono" text-anchor="middle" y="2.400" font-size="3.500">'+say('Vakeel, Fort','Advocate, Fort')+'</text><path d="M-12 4.800H12" stroke="#2b2118" stroke-width=".25" opacity=".6"/><text class="c4-mono" text-anchor="middle" y="8.600" font-size="3.100">18.02.28</text></g>') })
  TAREEKH.art('c04_floor', box => { fit(box,'c04_floor') })
  // The lie, three storeys high: one hand holding another. The same two hands you held at 00:04
  TAREEKH.art('c04_poster', box => {
    const f = fit(box); f.append(T.photo('line','c4-wall'))
    const b = node('c4-board',f), m = node('c4-print',b); m.append(T.photo('c04_clasp')); node('c4-lamp',b)
    draw(b,'<text class="c4-mono" x="88" y="15" font-size="4.200" fill="#e3a534">SoberUp Live · 21:15</text>'+say(['Us raat maine','uska haath','pakda.'],['That night','I held','his hand.']).map((x,i) => '<text class="c4-title" x="87.500" y="'+(30+i*12.500)+'" font-size="'+say(10.200,11.600)+'" fill="#f6e7c4">'+x+'</text>').join('')+'<path d="M88 63H146" stroke="#e3a534" stroke-width=".5"/><text class="c4-mono" x="88" y="71" font-size="3.600" fill="#f6e7c4">'+say('Har show mein ek seat khaali','One seat stays empty')+'</text><text class="c4-mono" x="88" y="79" font-size="4.600" fill="#e3a534">Row 3, seat 9</text><text class="c4-hand" x="9" y="15" font-size="4" fill="#d9e2ff" opacity=".78" transform="rotate(-4 9 15)">'+say('Ambulance kisne bulaayi?','Who called the ambulance?')+'</text>')
  })
  // Four of him, telling the same story. Each time you press, the bulbs flinch. When it breaks they go out one by one, and one man is left
  TAREEKH.art('c04_sheeshe', box => {
    const o = node('c4-box',box), f = node('c4-four',o); f.append(T.photo('c04_sheeshe')); const on = [0,1,2,3].map(i => { const n = T.photo('c04_sheeshe4','lamp on m'+i); f.append(n); return n })
    let id, heat = -1, broke = false; const waits = []
    const loop = () => {
      if (!o.isConnected) return; id = requestAnimationFrame(loop); const meter = box.closest('.t-frame')?.querySelector('.k-heat'); if (!meter) return; const h = +(meter.style.getPropertyValue('--h') || 0)
      if (h !== heat) { if (h > heat && heat >= 0 && !broke) { f.classList.remove('flinch'); void f.offsetWidth; f.classList.add('flinch') } heat = h }
      if (!broke && meter.classList.contains('quiet')) { broke = true; [0,1,2].forEach(i => waits.push(setTimeout(() => { on[i].classList.remove('on'); T.fx.sound('latch') },500+i*620))); waits.push(setTimeout(() => f.classList.add('one'),2300)) }
    }
    id = requestAnimationFrame(loop); return () => { cancelAnimationFrame(id); waits.forEach(clearTimeout) }
  })
  // A truck comes down the slope for as long as the hands hold (reads the ring of the shared "hold" play)
  TAREEKH.art('c04_truck', box => {
    const o = node('c4-box',box); o.append(T.visual({art:'view04_1',x:24,y:94,zoom:2.5,tint:'cold'}).firstChild)
    const cv = node('c4-cv',o,'canvas'), g = cv.getContext('2d'), hold = node('c4-clasp',o); hold.append(T.photo('c04_clasp')); const lamp = load('c04_clasp')
    cv.width = 480; cv.height = 270; let id, p = 0, passed = false, last = 0
    const beam = (x,y,r,c,a) => { const q = g.createRadialGradient(x,y,0,x,y,r); q.addColorStop(0,'rgba('+c+','+a+')'); q.addColorStop(.25,'rgba('+c+','+a*.45+')'); q.addColorStop(1,'rgba('+c+',0)'); g.fillStyle = q; g.fillRect(x-r,y-r,r*2,r*2) }
    const loop = t => {
      if (!cv.isConnected) return; id = requestAnimationFrame(loop); if (t-last < 24) return; last = t
      const ring = box.parentNode?.querySelector('.k-hold'), want = +(ring?.style.getPropertyValue('--p') || 0), on = !!box.closest('.t-page')?.querySelector('.k-press-hold.on'); p += (want-p)*.25; hold.classList.toggle('on',on || want > .97)
      g.clearRect(0,0,480,270); const k = p/.72, w = .5+.5*Math.sin(t/420)
      if (k < 1) {
        // coming: two lamps, a row of small ones on the roof, a dark face between them
        const s = .05+.95*Math.pow(k,2.6), x = 372-s*150, y = 52+s*88, d = 14+s*190
        if (s > .1) { g.fillStyle = 'rgba(12,9,10,'+Math.min(.92,s*2)+')'; g.fillRect(x-d*.86,y-d*1.25,d*1.72,d*1.5); g.fillStyle = 'rgba(214,118,30,'+Math.min(.5,s)+')'; g.fillRect(x-d*.80,y-d*1.22,d*1.6,d*.18); g.fillStyle = 'rgba(70,90,110,'+Math.min(.5,s)+')'; g.fillRect(x-d*.66,y-d*.92,d*1.32,d*.44) }
        g.globalCompositeOperation = 'lighter'; for (const m of [-1,1]) { beam(x+m*d*.6,y,16+s*300,'255,238,196',.55+.35*s+.06*w); beam(x+m*d*.6,y,5+s*44,'255,255,246',1) } for (let i=-2;i<3;i++) beam(x+i*d*.3,y-d*1.3,3+s*26,'255,150,40',.55); beam(x-20*s,250,60+s*330,'255,232,190',.10+s*.34); g.globalCompositeOperation = 'source-over'
        if (k > .86) { g.fillStyle = 'rgba(255,250,235,'+(k-.86)/.14*.95+')'; g.fillRect(0,0,480,270) }
      } else {
        // gone past: the painted tail, two red lamps, dust
        if (!passed) { passed = true; T.fx.sound('whoosh'); T.fx.sound('thunder'); T.fx.buzz([60,30,90]); T.fx.shake(box) }
        const q = Math.min(1,(k-1)/.39), s = .82-.52*q, x = 168-q*64, y = 128-q*44, d = 150*s
        g.fillStyle = 'rgba(16,11,12,.96)'; g.fillRect(x-d,y-d*.9,d*2,d*1.6); g.fillStyle = '#b8541d'; g.fillRect(x-d*.94,y-d*.82,d*1.88,d*.62); g.fillStyle = '#f1c14b'; g.fillRect(x-d*.94,y-d*.24,d*1.88,d*.05); g.fillStyle = '#fbeac0'; g.textAlign = 'center'; g.font = '700 '+d*.27+'px Title,serif'; g.fillText('HORN OK',x,y-d*.52); g.fillText('PLEASE',x,y-d*.26-d*.02)
        g.globalCompositeOperation = 'lighter'; for (const m of [-1,1]) { beam(x+m*d*.8,y+d*.42,d*.55,'255,40,20',.9); beam(x+m*d*.8,y+d*.42,d*.12,'255,190,160',1) } g.globalCompositeOperation = 'source-over'
        if (q < .5) { g.fillStyle = 'rgba(255,248,230,'+(1-q*2)*.95+')'; g.fillRect(0,0,480,270) }
      }
    }
    id = requestAnimationFrame(loop); return () => cancelAnimationFrame(id)
  })
  // Behind closed eyes: the street lamps go by red, and you only hear things
  TAREEKH.art('c04_lids', (box,s) => {
    const o = node('c4-box',box); const pic = T.visual({art:'view04_1',x:2,y:26,zoom:1.65,tint:'cold'}).firstChild; pic.classList.add('c4-drift'); o.append(pic)
    const lids = node('c4-lids',o); node('up',lids); node('down',lids); node('lamps',lids); const hear = node('c4-hear',o,'p'); let id, now = -1
    const loop = () => { if (!o.isConnected) return; id = requestAnimationFrame(loop); const page = box.closest('.t-page'), p = +(page?.querySelector('.k-hold')?.style.getPropertyValue('--p') || 0), on = !!page?.querySelector('.k-press-hold.on'); o.classList.toggle('shut',on || p >= 1); const n = !on ? -1 : p < .16 ? -1 : p < .42 ? 0 : p < .70 ? 1 : 2; if (n !== now) { now = n; hear.classList.remove('in'); if (n >= 0 && s.hear?.[n]) setTimeout(() => { hear.textContent = T.t(s.hear[n]); hear.classList.add('in') },160) } }
    id = requestAnimationFrame(loop); return () => cancelAnimationFrame(id)
  })
})()
