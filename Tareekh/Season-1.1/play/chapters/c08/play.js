// Chapter 8 · Jaal. The trap board, four cameras, the board again, the table with four chairs, a name on a form, a flame, a stone seen from a van.
;(() => {
  'use strict'
  const TK = TAREEKH, {el,t,icon,photo} = TK
  const NS = 'http://www.w3.org/2000/svg'
  const svg = (tag,o = {}) => { const n = document.createElementNS(NS,tag); for (const k in o) n.setAttribute(k,o[k]); return n }
  const clamp = (x,a = 0,b = 1) => Math.max(a,Math.min(b,x)), mix = (a,b,k) => a+(b-a)*k, ease = x => { x = clamp(x); return x*x*(3-2*x) }
  const pic = id => { const i = new Image(); i.src = TK.asset('art',id) || ''; return i }
  const ok = i => i.complete && i.naturalWidth

  const sag = (a,b,tight) => { const mx = (a[0]+b[0])/2, my = (a[1]+b[1])/2+(tight ? 0 : Math.min(26,Math.hypot(a[0]-b[0],a[1]-b[1])*.11)); return `M${a[0]} ${a[1]} Q${mx} ${my} ${b[0]} ${b[1]}` }
  const kraft = () => { const e = el('i','j8-env'); e.append(photo('envelopes')); return e } // a real envelope behind the words

  // ------------------------------------------------------------------ the trap board
  // What each place can see on the map, in per cent. Nobody ever sees the yard behind the canteen.
  const SEES = {
    bench:[[9,43.5],[78,43],[78,55],[9,55]],
    terrace:[[8.5,9.5],[92.5,9.5],[92.5,22],[79,17.5],[19.5,17.5],[19.5,24],[8.5,34]],
    gate:[[8.5,24],[19.5,34],[19.5,70],[8.5,80]],
    parking:[[92.5,14],[78.7,20],[78.7,60],[92.5,70]]
  }
  const SPOTTED = {'tambe/bench':1,'tambe/door':1,'shinde/bench':1}
  TAREEKH.play('c08_jaal', api => {
    const {frame,data:d,button} = api
    const doors = d.lies.map(l => l.id), other = id => doors.find(x => x !== id)
    let lies = api.part.lies || null, put = {...api.part.put}, sel = null, busy = false, over = false, chat = 0
    const board = el('div','j8'), map = el('div','j8-map'), tray = el('div','j8-tray'); board.append(map,tray); frame.append(board)
    map.append(photo('c08_bisaat'))
    const light = svg('svg',{viewBox:'0 0 100 56.25',class:'j8-light',preserveAspectRatio:'none'})
    const defs = svg('defs'), mask = svg('mask',{id:'j8m'}), cones = svg('g'), night = svg('rect',{width:100,height:56.25,class:'j8-night',mask:'url(#j8m)'}), eyes = svg('g')
    mask.append(svg('rect',{width:100,height:56.25,fill:'#fff'})); const holes = svg('g'); mask.append(holes); defs.append(mask); light.append(defs,night,cones,eyes); map.append(light)
    const wires = svg('svg',{class:'j8-wires'}); board.append(wires)
    const poly = (id,cls) => svg('polygon',{points:SEES[id].map(([x,y]) => x+','+y*.5625).join(' '),class:cls})
    // the yard nobody watches: a quiet place to be curious about
    const dark = el('button','j8-dark'); dark.type = 'button'; dark.setAttribute('aria-label',t(d.darkLabel)); map.append(dark)
    dark.onclick = () => { if (!lies) return; talk(d.dark[api.flags.c8_plan ? 1 : 0],4600); api.later(() => api.secret('yard'),4700) }
    const rings = Object.fromEntries(d.places.map(p => { const b = el('button','j8-ring '+p.id); b.type = 'button'; b.style.left = p.x+'%'; b.style.top = p.y+'%'; b.append(el('i'),el('span',null,t(p.t))); b.onclick = () => ring(p.id); map.append(b); return [p.id,b] }))
    const box = photo('c08_s_dabba','j8-box'); rings.bench.append(box)
    const bubble = el('div','j8-say'); bubble.setAttribute('aria-live','polite'); bubble.hidden = true; map.append(bubble)
    function talk(pair,ms = 3800,near) { clearTimeout(chat); bubble.replaceChildren(TK.copy(Array.isArray(pair[0]) ? pair : [pair])); bubble.classList.toggle('low',near != null && near < 45); bubble.hidden = false; bubble.classList.remove('pop'); void bubble.offsetWidth; bubble.classList.add('pop'); chat = api.later(() => { bubble.hidden = true },ms) }
    bubble.onclick = () => { bubble.hidden = true }
    // ---- layout: tray under the map on an upright phone, beside it on a flat one
    const fit = () => { const w = board.clientWidth, h = board.clientHeight; board.classList.toggle('wide',h < w*.68); draw() }
    const ro = new ResizeObserver(fit); ro.observe(board)
    const pos = n => [map.offsetLeft+n.offsetLeft,map.offsetTop+n.offsetTop] // rings are centred on their own corner
    // ---- threads
    let pull = null
    const string = sag
    function draw() {
      wires.replaceChildren(); const tight = board.classList.contains('armed')
      const line = (a,b,cls = '') => { const s = svg('path',{d:string([a[0]+2,a[1]+4],[b[0]+2,b[1]+4],tight),class:'shade'}), p = svg('path',{d:string(a,b,tight),class:'thread '+cls}); wires.append(s,p); return p }
      if (lies) for (const c of ['team','office']) if (src[c]?.isConnected) { const p = line(knot(c),pos(rings[lies[c]])); if (fresh.has(c)) { const n = p.getTotalLength?.() || 300; p.style.strokeDasharray = n; if (!api.calm) p.animate([{strokeDashoffset:n},{strokeDashoffset:0}],{duration:420,delay:c === fresh.first ? 0 : 250,fill:'backwards',easing:'ease-out'}); fresh.delete(c) } }
      if (pull) line(knot(pull.id),pull.at,'live')
    }
    const fresh = new Set(), src = {}
    const knot = c => { const n = src[c]; let x = tray.offsetLeft+n.offsetLeft, y = tray.offsetTop+n.offsetTop; return board.classList.contains('wide') ? [x+2,y+n.offsetHeight/2] : [x+n.offsetWidth/2,y+2] }
    // ---- step 1: who hears which door
    function assign(c,door) {
      if (busy || over || Object.keys(put).length) return
      const o = c === 'team' ? 'office' : 'team'
      lies = {[c]:door,[o]:other(door)}; sel = null; fresh.add(o); fresh.add(c); fresh.first = c; api.save({lies,put}); api.sound('paper'); api.buzz(16); api.later(() => api.sound('latch'),420)
      show(); api.later(() => { if (lies && !over) talk(d.circles.find(x => x.id === 'office').got,2600) },500); api.later(() => { if (lies && !over) talk(d.alone,2600,rings[lies.office].offsetTop/map.clientHeight*100) },3200)
    }
    const nearest = (e,list,far = .17) => { const r = map.getBoundingClientRect(), x = (e.clientX-r.left)/r.width*100, y = (e.clientY-r.top)/r.height*100; let best = null, m = far*100; for (const p of list) { const q = Math.hypot(x-p.x,(y-p.y)*.5625); if (q < m) { m = q; best = p.id } } return best }
    const doorPlaces = d.places.filter(p => doors.includes(p.id))
    function source(c) {
      const b = el('button','j8-src '+c.id); b.type = 'button'; const w = el('span'); w.append(el('b',null,t(c.t))); if (lies) w.append(el('small',null,t(d.lies.find(l => l.id === lies[c.id]).s))); b.append(kraft(),icon(c.id === 'team' ? 'people' : 'eye'),w); src[c.id] = b; let said = null
      let drag = false, x0 = 0, y0 = 0, id = null
      b.onpointerdown = e => { if (lies || over) return; id = e.pointerId; b.setPointerCapture(id); x0 = e.clientX; y0 = e.clientY; drag = false }
      b.onpointermove = e => { if (id !== e.pointerId || lies) return; if (!drag && Math.hypot(e.clientX-x0,e.clientY-y0) < 8) return; drag = true; const r = board.getBoundingClientRect(); pull = {id:c.id,at:[e.clientX-r.left,e.clientY-r.top]}; const n = nearest(e,doorPlaces,.26); doors.forEach(k => rings[k].classList.toggle('near',k === n)); if (n) pull.at = pos(rings[n]); if (n && n !== said) talk(d.lies.find(l => l.id === n).t,2600,60); said = n; draw() }
      const end = e => { if (id !== e.pointerId) return; id = null; const was = drag; pull = null; doors.forEach(k => rings[k].classList.remove('near')); if (was) { const n = e.type === 'pointerup' && nearest(e,doorPlaces,.26); if (n) assign(c.id,n); else { api.sound('tick'); draw() } b.dataset.moved = 1; setTimeout(() => delete b.dataset.moved,40) } }
      b.onpointerup = b.onpointercancel = end
      b.onclick = () => { if (b.dataset.moved || over) return; if (testing()) return answer(c.id); if (lies) { if (!Object.keys(put).length) { lies = null; api.save({lies,put}); api.sound('paper'); bubble.hidden = true; show() } return } sel = sel === c.id ? null : c.id; api.sound('click'); paint() }
      return b
    }
    // ---- step 2: who stands where
    const where = (p,place) => place === lies.office ? 'any/abhishek' : p+'/'+(place === lies.team ? 'door' : place)
    const fits = (p,place) => place !== lies.office && (d.right[p] === 'team-door' ? place === lies.team : d.right[p] === place)
    function preview(p,place) {
      cones.replaceChildren(); eyes.replaceChildren(); for (const [who,pl] of placed()) cones.append(poly(pl,'cone'))
      if (!p || !place || place === lies.office) return
      cones.append(poly(place,'cone try')); const to = d.places.find(q => q.id === place)
      if (SPOTTED[where(p,place)]) for (const q of place === 'bench' ? doorPlaces : [{x:to.x < 50 ? 1 : 99,y:to.y}]) { eyes.append(svg('line',{x1:q.x,y1:q.y*.5625,x2:to.x,y2:to.y*.5625,class:'spotted'})); eyes.append(svg('circle',{cx:mix(q.x,to.x,.12),cy:mix(q.y,to.y,.12)*.5625,r:1.5,class:'eye'})) }
    }
    const full = () => Object.keys(put).length >= d.people.length, testing = () => lies && full() && !!d.test && !tested
    let tested = !!api.part.tested
    function answer(c) {
      if (over || !testing()) return
      if (c !== 'office') { api.miss(null); talk(d.test.no,4200,60); return }
      tested = true; api.save({tested}); api.sound('latch'); api.buzz([16,40,16]); show(); talk(api.flags.c8_plan ? d.test.yesPlan : d.test.yes,6200,rings[lies.office].offsetTop/map.clientHeight*100)
    }
    const placed = () => [...lies ? [['abhishek',lies.office]] : [],...Object.entries(put)]
    let ghost = null
    function lift(p,e) { ghost?.remove(); ghost = el('div','j8-ghost'); ghost.append(TK.face(api.person(p.id))); board.append(ghost); follow(e) }
    function follow(e) { const r = board.getBoundingClientRect(); ghost.style.translate = (e.clientX-r.left)+'px '+(e.clientY-r.top-24)+'px' }
    const all = d.places
    function person(p) {
      const b = el('button','j8-man'); b.type = 'button'; const w = el('span'); w.append(el('b',null,t(p.t)),el('small',null,t(p.note))); b.append(TK.face(api.person(p.id)),w)
      let id = null, drag = false, x0, y0, last = null
      b.onpointerdown = e => { if (over) return; id = e.pointerId; b.setPointerCapture(id); x0 = e.clientX; y0 = e.clientY; drag = false }
      b.onpointermove = e => { if (id !== e.pointerId) return; if (!drag && Math.hypot(e.clientX-x0,e.clientY-y0) < 8) return; if (!drag) { drag = true; sel = p.id; paint(); lift(p,e); b.classList.add('away'); api.sound('tick'); bubble.hidden = true } follow(e); const n = nearest({clientX:e.clientX,clientY:e.clientY-18},all); if (n !== last) { last = n; for (const k in rings) rings[k].classList.toggle('near',k === n); preview(p.id,n); if (n) api.buzz(8) } }
      b.onpointerup = b.onpointercancel = e => { if (id !== e.pointerId) return; id = null; b.classList.remove('away'); if (!drag) return; b.dataset.moved = 1; setTimeout(() => delete b.dataset.moved,40); for (const k in rings) rings[k].classList.remove('near'); const g = ghost; ghost = null; const n = last; last = null; sel = null
        if (n && e.type === 'pointerup' && fits(p.id,n)) { g?.remove(); place(p.id,n) } else { const h = b.getBoundingClientRect(), r = board.getBoundingClientRect(), from = g.style.translate; g.animate([{translate:from,rotate:'0deg'},{translate:from,rotate:'-9deg',offset:.25},{translate:from,rotate:'8deg',offset:.45},{translate:(h.left-r.left+26)+'px '+(h.top-r.top+20)+'px',rotate:'0deg'}],{duration:api.calm ? 1 : 420,easing:'ease-in'}).onfinish = () => g.remove(); if (n && e.type === 'pointerup') place(p.id,n); else preview(); paint() } }
      b.onclick = () => { if (b.dataset.moved || over) return; sel = sel === p.id ? null : p.id; api.sound('click'); bubble.hidden = true; paint() }
      return b
    }
    function place(p,pl) {
      if (over || put[p] || !lies) return; sel = null
      if (!fits(p,pl)) { api.miss(null); preview(p,pl); talk(d.no[where(p,pl)] || d.no['any/abhishek'],4800,d.places.find(q => q.id === pl).y); api.later(() => { if (!over && !sel) preview() },2600); paint(); return }
      put[p] = pl; api.save({lies,put}); api.sound('latch'); api.buzz(18); bubble.hidden = true; show(); rings[pl].classList.add('in')
    }
    function ring(id) { if (over) return; if (!lies) { if (sel && doors.includes(id)) assign(sel,id); else if (doors.includes(id)) api.sound('tick'); return } if (sel && d.people.some(p => p.id === sel)) place(sel,id) }
    // ---- drawing the state
    function paint() { for (const b of tray.querySelectorAll('.j8-src')) b.setAttribute('aria-pressed',String(!lies && sel && b === src[sel])); tray.querySelectorAll('.j8-man').forEach(b => b.setAttribute('aria-pressed',String(b.dataset.id === sel))); board.classList.toggle('aim',!!sel) }
    function pins() {
      for (const p of d.places) { const r = rings[p.id]; r.querySelector(':scope>.t-face')?.remove(); const who = placed().find(x => x[1] === p.id)?.[0]; r.classList.toggle('full',!!who); r.classList.toggle('fixed',who === 'abhishek'); r.classList.toggle('door',doors.includes(p.id)); r.querySelector('.j8-him')?.remove(); if (testing() && p.id === lies.office) { const h = el('i','j8-him'); h.append(TK.face(api.person('datta'))); r.append(h) } if (who) r.prepend(TK.face(api.person(who))) }
      holes.replaceChildren(...placed().map(x => { const h = poly(x[1],'hole'); return h }))
    }
    function show() {
      const step = !lies ? 1 : !full() ? 2 : testing() ? 'test' : 3; board.dataset.step = step; tray.replaceChildren()
      const ears = el('div','j8-ears'); for (const c of d.circles) ears.append(source(c))
      if (step === 1) tray.append(el('p','j8-ask',t(d.ask1)),ears)
      else if (step === 'test') { const ask = el('p','j8-ask'); t(d.test[lies.office]).split(/<\/?b>/).forEach((x,i) => ask.append(i % 2 ? el('b',null,x) : x)); tray.append(ask,ears) }
      else { tray.append(ears); if (step === 2) { const row = el('div','j8-row'); for (const p of d.people) if (!put[p.id]) { const b = person(p); b.dataset.id = p.id; row.append(b) } tray.append(row) } else { const b = button('t-choice main j8-lever',t(d.lever),() => arm()); tray.append(b) } }
      pins(); if (lies) preview(); else { cones.replaceChildren(); eyes.replaceChildren() } paint(); requestAnimationFrame(draw)
    }
    function arm() {
      if (over || !full() || testing()) return; over = true; bubble.hidden = true; board.classList.add('armed'); draw(); api.sound('slam'); api.buzz([30,40,60]); api.shake()
      ;['bench','terrace',lies.team,lies.office].forEach((id,i) => api.later(() => { rings[id].classList.add('beat'); api.sound('tick') },260+i*170))
      api.later(() => api.win(lies.office === 'parking' ? {set:d.parkingFlag} : undefined),1500)
    }
    show(); fit()
    return {
      solve() { if (!lies) { lies = null; assign('office','gate') } for (const p of d.people) if (!put[p.id]) place(p.id,d.right[p.id] === 'team-door' ? lies.team : d.right[p.id]); if (testing()) answer('office'); arm() },
      stop() { ro.disconnect() }
    }
  })

  // ------------------------------------------------------------------ four live cameras
  const noise = (() => { let a; return () => { if (a) return a; a = [0,1,2].map(() => { const c = document.createElement('canvas'); c.width = 200; c.height = 113; const g = c.getContext('2d'), m = g.createImageData(200,113); for (let i=0;i<m.data.length;i+=4) { const v = Math.random()*255; m.data[i] = m.data[i+1] = m.data[i+2] = v; m.data[i+3] = 255 } g.putImageData(m,0,0); return c }); return a } })()
  TAREEKH.play('c08_camera', api => {
    const {frame,data:d,button} = api, W = 400, H = 225, office = api.flags.c8_parking ? 'parking' : 'gate', lied = !!api.flags.c8_jhooth
    let time = api.part.t || 4, last = 0, drawn = -1e9, open = null, over = false, saved = Math.floor(time), calmAt = -9, snow = false, beating = false
    const im = Object.fromEntries(Object.entries({gate:'c08_f_gate',bench:'c08_f_bench',parking:'c08_f_parking',terrace:'c08_f_chhat',shinde:'c08_s_shinde',tambe:'c08_s_tambe',abhi:'c08_s_abhi',gawde:'c08_s_gawde',boy:'c08_s_ladka',van:'c08_s_van',chairs:'c08_s_kursi',box:'c08_s_dabba'}).map(([k,id]) => [k,pic(id)]))
    const wrap = el('div','c8c'), wall = el('div','c8c-wall'), radio = el('div','c8c-radio'); wrap.append(wall,radio); frame.append(wrap); radio.setAttribute('aria-live','polite')
    const base = d.start.split(':').reduce((a,b) => a*60+ +b,0), clock = s => { const x = Math.floor(base+s); return [x/3600,x/60%60,x%60].map(v => String(Math.floor(v)).padStart(2,'0')).join(':') }
    const post = {gate:office === 'gate' ? 'abhishek' : 'shinde',parking:office === 'parking' ? 'abhishek' : 'shinde',bench:'gawde',terrace:'tambe'}
    const tiles = d.feeds.map((f,i) => {
      const b = el('button','c8c-tile'); b.type = 'button'; b.dataset.id = f.id; b.setAttribute('aria-label',f.cam+' '+t(f.t)); const cv = el('canvas'); cv.width = W; cv.height = H; const at = el('b','at'), name = el('b','cam',f.cam+' · '+t(f.t)), chip = el('span','who'); chip.append(TK.face(api.person(post[f.id])))
      b.append(cv,name,at,chip); b.onclick = e => { if (over) return; if (open !== f.id) return zoom(f.id); const r = cv.getBoundingClientRect(); touch(f,(e.clientX-r.left)/r.width*100,(e.clientY-r.top)/r.height*100) }
      wall.append(b); return {f,b,cv,g:cv.getContext('2d'),at,seed:i*7}
    })
    const back = button('t-tool c8c-back',t(d.wallWord),() => { if (!over) { open = null; api.sound('shutter'); lay() } }); back.replaceChildren(); wall.append(back)
    function lay() { wrap.classList.toggle('open',!!open); let k = 0; for (const x of tiles) { const on = x.f.id === open; x.b.dataset.slot = open ? on ? 'main' : 's'+k++ : 'w'+tiles.indexOf(x); x.b.classList.toggle('on',on) } back.hidden = !open }
    function zoom(id) { open = id; api.sound('shutter'); api.buzz(8); lay() }
    const say = (pair,cls) => { radio.replaceChildren(TK.copy([pair])); radio.classList.remove('new','calm'); void radio.offsetWidth; radio.classList.add('new'); if (cls) radio.classList.add(cls); api.sound('note') }
    // ---- who is where, second by second. Every position is a function of the time, so a reload goes on from there.
    const ev = what => d.events.find(e => e.what === what), during = e => time >= e.at && time < (e.until || e.at+6)
    const boy = () => { const s = time-5; return s < 0 || s > 10.5 ? null : s < 3.6 ? {x:mix(-8,46,s/3.6),go:1} : s < 6.2 ? {x:46,go:0} : {x:mix(46,112,(s-6.2)/4.3),go:1} }
    const vanX = () => time < 18 || time > 37 ? null : time < 22 ? mix(128,66,ease((time-18)/4)) : time < 34 ? 66 : mix(66,130,ease((time-34)/3))
    const gawde = () => time < 31.4 ? {sit:1,x:27} : time < 33 ? {rise:ease((time-31.4)/1.5),x:27} : time < 38.8 ? {walk:(time-33)/5.8} : null
    const put = (g,i,x,y,h,o = {}) => { if (!ok(i)) return; const hh = h/100*H, ww = hh*i.naturalWidth/i.naturalHeight; g.save(); g.translate(x/100*W,y/100*H); if (o.flip) g.scale(-1,1); if (o.rot) g.rotate(o.rot); g.globalAlpha = o.a ?? 1; g.drawImage(i,-ww/2,-hh,ww,hh); g.restore() }
    const shade = (g,x,y,w,a = .5) => { g.save(); g.translate(x/100*W,y/100*H); g.scale(1,.22); const r = w/100*W, q = g.createRadialGradient(0,0,0,0,0,r); q.addColorStop(0,`rgba(0,0,0,${a})`); q.addColorStop(1,'rgba(0,0,0,0)'); g.fillStyle = q; g.beginPath(); g.arc(0,0,r,0,7); g.fill(); g.restore() }
    const glow = (g,x,y,r,a) => { const X = x/100*W, Y = y/100*H, R = r/100*W, q = g.createRadialGradient(X,Y,0,X,Y,R); q.addColorStop(0,`rgba(255,255,255,${a})`); q.addColorStop(.25,`rgba(230,240,245,${a*.5})`); q.addColorStop(1,'rgba(220,235,240,0)'); g.fillStyle = q; g.fillRect(X-R,Y-R,R*2,R*2) }
    // the one on duty at a door stands close to the lens, cut by the frame
    function guard(g,who,x) {
      const sway = Math.sin(time*.8+x)*.35
      if (who === 'shinde') { const f = time % 13 > 9.5; put(g,im.shinde,x+sway,103,74,{flip:f}); return }
      put(g,im.abhi,x+sway,102+Math.sin(time*1.1)*.4,78,{rot:Math.sin(time*.5)*.008}); if (time % 9 < 3.4 || !lied) glow(g,x-5.4+sway,60,7,.30+.08*Math.sin(time*9))
    }
    const birds = Array.from({length:11},(_,i) => ({x:47+(i*37%40),y:70+(i*53%19),s:.8+(i*29%10)/22,p:i*1.7}))
    const DRAW = {
      gate(g) { guardBack(g,'gate'); const b = boy(); if (b) { shade(g,b.x,88,9); put(g,im.boy,b.x,89-Math.abs(Math.sin(time*6.4))*b.go*1.2,56,{rot:b.go ? Math.sin(time*6.4)*.02 : Math.sin(time*13)*.012}) } guard(g,post.gate,office === 'gate' ? 80 : 81) },
      parking(g) { const x = vanX(); if (x != null) { shade(g,x,87,19,.6); put(g,im.van,x+(time < 22 || time > 34 ? Math.sin(time*17)*.12 : 0),88,50); const n = Math.floor((time-23.5)/2.6)+1; for (let i=0;i<Math.min(3,n);i++) if (time < 34.6) put(g,im.chairs,x-17-i*7.5,92+i*.8,21) } guard(g,post.parking,office === 'parking' ? 18 : 17) },
      terrace(g) { const up = time-36; put(g,im.tambe,20+Math.sin(time*.6)*.4,103,72,{flip:time % 17 > 12 || up > 0 && up < 5});
        for (const b of birds) { let x = b.x+Math.sin(time*.35+b.p)*2.2, y = b.y, fly = 0; if (up > 0) { const k = up-b.p*.05; if (k > 0) { fly = 1; x -= k*k*3.2+k*(5+b.s*6); y -= k*(17+b.s*11)+k*k*2 } } if (y < -6 || x < -8) continue
          const X = x/100*W, Y = y/100*H, s = b.s*7.2; g.fillStyle = fly ? '#20242a' : '#2b2f35'; g.beginPath(); g.ellipse(X,Y,s,s*.52,fly ? -.5 : -.12,0,7); g.fill(); g.beginPath(); const hx = X+s*.8+(fly ? 0 : Math.sin(time*5+b.p*3)*s*.16); g.arc(hx,Y-s*.55,s*.30,0,7); g.fill()
          if (fly) { const w = Math.sin(time*26+b.p*5); g.beginPath(); g.moveTo(X-s*.3,Y); g.quadraticCurveTo(X-s*.2,Y-s*2.4*w,X-s*1.6,Y-s*2.2*w); g.quadraticCurveTo(X+s*.1,Y-s*.9*w,X+s*.5,Y); g.fill() } else { g.fillStyle = '#0006'; g.beginPath(); g.ellipse(X+1,Y+s*.62,s*.9,s*.18,0,0,7); g.fill() } } },
      bench(g) {
        const w = gawde()
        if (time < 39) { shade(g,d.feeds[1].box.x,d.feeds[1].box.y+9,8,.55); put(g,im.box,d.feeds[1].box.x,d.feeds[1].box.y+9,21) }
        if (w?.walk != null) { const k = w.walk, x = mix(40,75,ease(k*1.05)), y = mix(100,66,ease(k*1.1)); shade(g,x,y-1,mix(11,4,k),.5); put(g,im.gawde,x+Math.sin(time*5.6)*.4,y-Math.abs(Math.sin(time*5.6))*.7,mix(84,27,ease(k*1.1)),{rot:Math.sin(time*5.6)*.018,a:k > .93 ? (1-k)/.07 : 1}) }
        if (w && w.walk == null) { const r = w.rise || 0; g.save(); put(g,im.gawde,w.x+r*10+Math.sin(time*.7)*.25,mix(128,102,r),mix(98,88,r),{rot:Math.sin(time*.45)*.006}); g.restore(); if (!r) arm(g); if (time > 30) glow(g,w.x+8,66-r*8,8,.55+.25*Math.sin(time*14)) }
      }
    }
    // the near arm of the bench is in front of whoever sits there
    function arm(g) { if (!ok(im.bench)) return; g.save(); g.beginPath(); [[8,62],[11,59.5],[20,60.5],[31,64],[36,69],[36.6,74],[35.6,101],[29.6,101],[30,77],[25,70.5],[12,67.5]].forEach(([x,y],i) => g[i ? 'lineTo' : 'moveTo'](x/100*W,y/100*H)); g.clip(); g.drawImage(im.bench,0,0,W,H); g.restore() }
    function guardBack(g) {}
    function paint() {
      for (const x of tiles) {
        const g = x.g, id = x.f.id, dead = snow && id !== 'bench', tear = id === 'bench' && time >= 39 && time < 45
        if (dead || tear && time > 39.22) { const n = noise()[Math.floor(Math.random()*3)]; g.globalAlpha = 1; g.fillStyle = '#050607'; g.fillRect(0,0,W,H); g.globalAlpha = tear ? .16 : .42; g.drawImage(n,0,0,W,H); g.globalAlpha = 1; if (tear) { g.fillStyle = '#cfe0e6'; g.fillRect(0,(time*900)%H,W,3) } continue }
        if (ok(im[id])) g.drawImage(im[id],0,0,W,H); else { g.fillStyle = '#24282a'; g.fillRect(0,0,W,H) }
        DRAW[id](g); if (id === 'bench') x.b.classList.toggle('away',time > 33.5)
        g.globalAlpha = .085; g.drawImage(noise()[Math.floor(Math.random()*3)],-Math.random()*40,-Math.random()*30,W+60,H+40); g.globalAlpha = .07; g.fillStyle = '#dff'; g.fillRect(0,(time*31+x.seed*30)%(H+30)-15,W,9); g.globalAlpha = 1
        if (tear) for (let i=0;i<9;i++) { const y = Math.random()*H, h = 4+Math.random()*16; g.drawImage(x.cv,0,y,W,h,(Math.random()-.5)*90,y,W,h) }
        x.at.textContent = clock(Math.min(time,d.secs))
      }
    }
    // ---- the thumb
    const inside = (x,y,a,b,c,e) => x > a && x < c && y > b && y < e
    function touch(f,x,y) {
      const id = f.id, hit = pair => { api.buzz(16); say(pair) }
      if (id === 'bench') { const b = f.box; if (time >= 45 && Math.hypot(x-b.x,(y-b.y)*.5625) <= 18) return found(); if (time < 39 && Math.hypot(x-b.x,(y-b.y)*.5625) <= b.r) return hit(d.early); const e = ev('gawde_phone'); if (gawde() && time >= e.at) return hit(e.tap); if (time < e.at && inside(x,y,8,8,44,82)) return hit(d.poke.gawde) }
      if (id === 'gate') { const b = boy(), e = ev('man_scarf'); if (b && Math.abs(x-b.x) < 13 && y > 25) return hit(e.tap) }
      if (id === 'parking') { const v = vanX(), e = ev('van'); if (v != null && during(e) && inside(x,y,v-40,30,v+22,98)) { api.secret('van'); return hit(office === 'parking' ? e.tapAlone : e.tap) } }
      if (id === 'terrace' && time >= 36 && time < 46 && x > 30) return hit(ev('pigeons_up').tap)
      if (id === 'terrace' && x < 36) return hit(d.poke.tambe)
      if (id === 'gate' && x > 62 || id === 'parking' && x < 38) return hit(post[id] === 'shinde' ? d.poke.shinde : lied ? d.poke.lied : d.poke.silent)
      if (time-calmAt > 3) { calmAt = time; say(d.calm,'calm') }
    }
    function found() {
      if (over) return; over = true; api.pulse(false); const b = d.feeds[1].box, tile = tiles[1]; const r = el('i','c8c-ring'); r.style.left = b.x+'%'; r.style.top = b.y+'%'; tile.b.append(r)
      paint(); api.slam(d.caught); api.sound('sting'); api.later(() => api.win(time < d.fastBefore ? {set:d.fastFlag} : undefined),1500)
    }
    const heard = new Set(d.events.filter(e => e.line && e.at <= time).map(e => e.at)); if (time) { const e = d.events.filter(q => q.line && q.at <= time).at(-1); if (e) radio.replaceChildren(TK.copy([e.line])) }
    api.raf(x => {
      const dt = last ? Math.min(.25,(x-last)/1000) : 0; last = x; if (over) return
      if (!snow) { time += dt*(api.fast ? 30 : 1); for (const e of d.events) if (e.line && time >= e.at && !heard.has(e.at)) { heard.add(e.at); say(e.line); api.buzz(10) } if (time > 30 && !beating && !api.fast) { beating = true; api.pulse(1150) } if (Math.floor(time) > saved) { saved = Math.floor(time); api.save({t:saved}) } if (time >= d.secs) { time = d.secs; snow = true; wrap.classList.add('last') } }
      if (x-drawn > 66) { drawn = x; paint() }
    })
    if (!radio.childNodes.length) { radio.append(TK.copy([d.calm])); radio.classList.add('calm') }
    lay(); paint()
    return {solve() { time = Math.max(time,46); zoom('bench'); const b = d.feeds[1].box; touch(d.feeds[1],b.x,b.y) },stop() { api.pulse(false) }}
  })

  // ------------------------------------------------------------------ the board again: take away everyone who could not have told him
  TAREEKH.play('c08_ghata', api => {
    const {frame,data:d,flags:f} = api, spots = {bench:[44,49],terrace:[60,17],gate:[12,49],parking:[87,31]}
    const officeDoor = f.c8_parking ? 'parking' : 'gate', teamDoor = f.c8_parking ? 'gate' : 'parking', lied = !!f.c8_jhooth
    const at = {abhishek:officeDoor,shinde:teamDoor,tambe:'terrace',gawde:'bench'}, off = new Set(api.part.off || []); let over = false
    const board = el('div','j8 g8b'), map = el('div','j8-map'), tray = el('div','j8-tray'), say = el('div','g8-say'), ears = el('div','j8-ears'); board.dataset.step = 'g'; board.append(map,tray); frame.append(board)
    map.append(photo('c08_bisaat'),el('div','g8-night')); const wires = svg('svg',{class:'j8-wires'}); board.append(wires); say.append(el('p','j8-ask',t(d.ask))); tray.append(say,ears)
    const nodes = {}, door = {team:teamDoor,office:officeDoor}
    for (const [id,p] of Object.entries(at)) { const b = el('button','j8-ring full '+p+(id === 'abhishek' ? ' fixed' : '')); b.type = 'button'; b.style.left = spots[p][0]+'%'; b.style.top = spots[p][1]+'%'; b.append(el('i'),TK.face(api.person(id)),el('span',null,t(api.person(id).name).replace('Constable ',''))); map.append(b); nodes[id] = b; loose(b,id) }
    for (const id of ['team','office']) { const b = el('button','j8-src '+id), w = el('span'); b.type = 'button'; w.append(el('b',null,t(d[id])),el('small',null,t(id === 'office' && !lied ? d.nothing : d[door[id]]))); b.append(kraft(),icon(id === 'team' ? 'people' : 'eye'),w); ears.append(b); nodes[id] = b; loose(b,id) }
    // tap, or pull it off with a finger: the pull has to go somewhere
    function loose(b,id) {
      let p = null, x0 = 0, y0 = 0, dx = 0, dy = 0
      b.onpointerdown = e => { if (over || off.has(id)) return; p = e.pointerId; b.setPointerCapture(p); x0 = e.clientX; y0 = e.clientY; dx = dy = 0 }
      b.onpointermove = e => { if (p !== e.pointerId) return; dx = e.clientX-x0; dy = e.clientY-y0; b.style.transform = `translate(${dx}px,${dy}px) rotate(${dx/14}deg)`; draw() }
      b.onpointerup = b.onpointercancel = e => { if (p !== e.pointerId) return; p = null; const far = Math.hypot(dx,dy); if (far < 8) return; b.dataset.moved = 1; setTimeout(() => delete b.dataset.moved,60); if (far > 46 && e.type === 'pointerup') take(id,dx,dy); else { b.style.transform = ''; draw() } }
      b.onclick = () => { if (!b.dataset.moved) take(id,0,-60) }
    }
    const tell = pair => { say.replaceChildren(TK.copy([pair])); say.classList.remove('pop'); void say.offsetWidth; say.classList.add('pop') }
    function take(id,dx,dy) {
      if (over || off.has(id)) return; const b = nodes[id]
      if (d.no[id]) { api.miss(null); b.style.transform = ''; b.animate([{translate:'-50% -50%'},{translate:'calc(-50% - 6px) -50%'},{translate:'calc(-50% + 6px) -50%'},{translate:'-50% -50%'}],{duration:api.calm ? 1 : 260}); draw(); return tell(d.no[id]) }
      off.add(id); setTimeout(() => { b.style.visibility = 'hidden' },api.fast ? 0 : 420); api.save({off:[...off]}); api.sound(id === 'abhishek' ? 'paper' : 'whoosh'); api.buzz(18); const k = 260/Math.max(60,Math.hypot(dx,dy)); b.style.transition = api.calm ? 'none' : 'transform .38s ease-in,opacity .38s'; b.style.transform = `translate(${dx*(1+k)}px,${dy*(1+k)}px) rotate(${dx > 0 ? 24 : -24}deg)`; b.style.opacity = 0; b.style.pointerEvents = 'none'
      draw(); tell(d.say[id === 'office' && !lied ? 'silent' : id]); board.style.setProperty('--n',off.size); if (off.size === 3) finish()
    }
    function finish() { over = true; board.classList.add('three'); ;['shinde','tambe','gawde'].forEach((id,i) => api.later(() => { nodes[id].classList.add('beat'); api.sound('heart'); api.buzz(14) },1500+i*420)); api.later(() => { say.replaceChildren(el('p','j8-ask big',t(d.left))) },1500); api.later(() => api.win(),3300) }
    const draw = () => { wires.replaceChildren(); const B = board.getBoundingClientRect(); for (const id of ['team','office']) { if (off.has(id)) continue; const a = nodes[id].getBoundingClientRect(), wide = board.classList.contains('wide'), p = spots[door[id]], A0 = wide ? [a.left-B.left+2,a.top-B.top+a.height/2] : [a.left-B.left+a.width/2,a.top-B.top+2], Z = [map.offsetLeft+p[0]/100*map.clientWidth,map.offsetTop+p[1]/100*map.clientHeight]; wires.append(svg('path',{d:sag([A0[0]+2,A0[1]+4],[Z[0]+2,Z[1]+4]),class:'shade'}),svg('path',{d:sag(A0,Z),class:'thread'})) } }
    const ro = new ResizeObserver(() => { board.classList.toggle('wide',board.clientHeight < board.clientWidth*.68); draw() }); ro.observe(board)
    for (const id of off) nodes[id].style.visibility = 'hidden'; board.style.setProperty('--n',off.size); draw(); if (off.size === 3) finish()
    return {solve() { for (const id of ['team','office','abhishek']) take(id,40,-60) },stop() { ro.disconnect() }}
  })

  // ------------------------------------------------------------------ the table with four chairs
  // One room, one picture. First he stands close and lies while the DCP's clock runs. Then the room opens up and you carry the chairs out yourself.
  TAREEKH.art('c08_khaali',() => {})
  TK.fx?.add?.('c08_ghisat',({tone,hiss}) => { hiss(900,1500,.34,.10,2); hiss(2600,1900,.26,.05,5,'bandpass',.05); tone(310,280,.05,.05,'triangle',.02) }) // iron feet on a stone floor
  TK.fx?.add?.('c08_kursi',({tone,hiss}) => { hiss(5200,2600,.03,.28,2); tone(1480,1390,.10,.07,'triangle'); tone(2310,2240,.07,.05,'triangle',.012); hiss(4300,2100,.03,.18,2,'bandpass',.09); tone(210,120,.06,.14,'triangle',.09) }) // a folding chair put down
  // the room afterwards: nobody sits, the chairs stand outside the door
  TAREEKH.art('c08_baad',(box,o) => {
    const room = el('div','m8-after'), clock = svg('svg',{viewBox:'0 0 1280 720',class:'m8-clock'}), [h,m] = (o.at || '20:04').split(':').map(Number); room.append(photo('c08_mez','m8-bg'))
    for (const [w,len,a] of [[3.2,15,(h%12+m/60)*30],[2.2,23,m*6]]) clock.append(svg('line',{x1:583.2,y1:144.4,x2:583.2,y2:144.4-len,stroke:'#16181a','stroke-width':w,'stroke-linecap':'round',transform:`rotate(${a} 583.2 144.4)`}))
    room.append(clock); for (let n=0;n<4;n++) { const k = photo('c08_k1','m8-far'); k.style.left = 27.2+n*2.5+'%'; k.style.top = 60.5+(n%2)*1.2+'%'; room.append(k) } box.append(room)
  })
  TAREEKH.play('c08_mez', api => {
    const {frame,controls,data:d,flags} = api, pt = api.part, PIC = ['c08_k0','c08_k1','c08_k2','c08_k3'], BOX = [[28.67,53.47,16.33],[42.5,62.08,16.48],[64.77,62.22,14.77],[43.52,78.47,22.27]]
    let stage = pt.stage || 0, min = pt.min ?? (flags.c8_asli ? d.from : d.late), signed = !!pt.signed, live = !!pt.live, out = new Set(pt.out || []), up = !!pt.up, halted = stage > 1, presses = 0, last = 0, shown = -1, waited = 0, game = null, closed = false, busy = false, solving = false, timer
    const box = el('div','m8'), room = el('div','m8-room'), dim = el('i','m8-dim'), chip = el('b','m8-chip'), hall = el('div','m8-hall'), layer = el('div','m8-layer'), talk = el('div','m8-talk'); box.append(room,dim,layer,chip); frame.append(box); room.append(photo('c08_mez','m8-bg'),hall)
    const clock = svg('svg',{viewBox:'0 0 1280 720',class:'m8-clock'}), hand = (w,len,c) => { const l = svg('line',{x1:583.2,y1:144.4,x2:583.2,y2:144.4-len,stroke:c,'stroke-width':w,'stroke-linecap':'round'}); clock.append(l); return l }, hour = hand(3.2,15,'#16181a'), minute = hand(2.2,23,'#16181a'); clock.append(svg('circle',{cx:583.2,cy:144.4,r:2.4,fill:'#16181a'})); room.append(clock)
    const two = x => String(Math.floor(x)).padStart(2,'0'), now = () => min >= 60 ? '20:'+two(min-60) : '19:'+two(min)
    const goal = pair => { const g = controls.parentNode?.querySelector('.t-goal span'); if (g) g.textContent = t(pair) }, hints = list => { api.scene.hints = list }
    const flick = () => { if (!api.calm) dim.animate([{opacity:0},{opacity:.62},{opacity:.1},{opacity:.7},{opacity:0}],{duration:420}) }
    const zoom = () => { const z = stage > 1 ? 1 : 1.62+stage*.12+Math.min(4,presses)*.05; room.style.transform = `scale(${z})`; room.classList.toggle('near',stage < 2); const pg = frame.closest('.t-page'); if (pg) pg.dataset.act = stage < 2 ? 'talk' : 'chairs' }
    function face() { const m = Math.floor(min); if (m === shown) return; shown = m; hour.setAttribute('transform',`rotate(${(7+min/60)*30} 583.2 144.4)`); minute.setAttribute('transform',`rotate(${min%60*6} 583.2 144.4)`); if (!halted) { chip.replaceChildren(el('span',null,now()),t(signed ? ['sign ho gaya','signed'] : d.clock)); chip.classList.toggle('hot',!signed && min >= 53); chip.classList.toggle('dead',signed) } if (!api.fast && !signed && !halted && min >= 55) { api.sound('heart'); api.buzz(18) } api.save({min}) }
    // ---- the clock is real. He keeps quiet for the first minutes if you brought him an empty box
    api.raf(x => {
      const dt = last ? Math.min(.25,(x-last)/1000) : 0; last = x; if (halted || stage > 1) return
      if (stage === 0 && !live) { waited += dt; if (waited > 50) buzz() }
      if (signed || !api.timerOn) return; min += dt/d.pace; if (min >= d.until) sign(); face()
    })
    function sign() { if (signed || halted) return; signed = true; min = d.until; shown = -1; api.set('c8_sign'); api.save({signed,min}); api.sound('slam'); api.shake(); flick(); api.buzz([40,60,90]); api.say([d.signed,d.after]); goal(d.goal2); face() }
    function pay() { if (signed || halted) return; min = Math.min(api.timerOn ? d.until : d.until-1,min+d.fine); chip.classList.remove('hit'); void chip.offsetWidth; chip.classList.add('hit'); shown = -1; if (min >= d.until) return sign(); face() }
    // ---- the message that arrives while he is standing there
    const phone = el('div','m8-phone'); phone.hidden = true; box.append(phone); phone.onclick = () => { phone.classList.toggle('small') }
    let cards = null
    function buzz(quiet,after) { if (live && !quiet) return; if (!live) { live = true; api.save({live}); api.note('live') } if (cards && !cards.includes('live')) cards.unshift('live'); const e = api.evidence('live').art.screen; phone.replaceChildren(el('b',null,t(e.head)),TK.copy(e.lines)); phone.hidden = false; if (quiet) return phone.classList.add('small'); api.sound('buzz'); api.buzz([70,50,70]); phone.classList.add('ring'); api.later(() => { api.say(after ? [after,d.buzz] : d.buzz); phone.classList.remove('ring') },700); api.later(() => phone.classList.add('small'),5200) }
    // ---- chairs. While he lies they only stand there. A curious thumb can offer him one
    const chairs = PIC.map((id,i) => { const b = el('button','m8-chair c'+i); b.type = 'button'; b.setAttribute('aria-label',t(d.seatLabel)); Object.assign(b.style,{left:BOX[i][0]+'%',top:BOX[i][1]+'%',width:BOX[i][2]+'%'}); b.append(el('i'),photo(id)); room.append(b); pull(b,i); return b })
    function seat() { if (stage > 1 || flags.c8_baitho) return; api.set('c8_baitho'); api.secret('baitho'); api.say(d.seat) }
    function pull(b,i) {
      let id = null, x0 = 0, y0 = 0, dx = 0, dy = 0
      b.onpointerdown = e => { if (stage < 2 || busy || out.has(i)) return; id = e.pointerId; b.setPointerCapture(id); x0 = e.clientX; y0 = e.clientY; dx = dy = 0; b.classList.add('held'); api.sound('c08_ghisat') }
      b.onpointermove = e => { if (id !== e.pointerId) return; dx = e.clientX-x0; dy = e.clientY-y0; b.style.transform = `translate(${dx}px,${dy}px) rotate(${clamp(dx/40,-7,7)}deg)`; room.classList.toggle('door',where(e) < 40) }
      b.onpointerup = b.onpointercancel = e => { if (id !== e.pointerId) return; id = null; b.classList.remove('held'); room.classList.remove('door'); const far = Math.hypot(dx,dy); if (far < 8) return; b.dataset.moved = 1; setTimeout(() => delete b.dataset.moved,60); if (e.type === 'pointerup' && where(e) < 41) carry(i,dx,dy); else { b.style.transform = '' } }
      b.onclick = () => { if (b.dataset.moved) return; if (stage < 2) seat(); else carry(i,0,0) }
    }
    const where = e => { const q = room.getBoundingClientRect(); return (e.clientX-q.left)/q.width*100 }
    function small(n) { const k = photo('c08_k1','m8-far'); k.style.left = 27.2+n*2.5+'%'; k.style.top = 60.5+(n%2)*1.2+'%'; k.style.zIndex = n; hall.append(k) }
    function carry(i,dx,dy) {
      if (stage !== 2 || busy || out.has(i) || i === 3 && !up || out.size === 3 && !up) return
      busy = true; const b = chairs[i], W = room.offsetWidth, H = room.offsetHeight, tx = (31.5-(BOX[i][0]+BOX[i][2]/2))/100*W, ty = (66-(BOX[i][1]+18))/100*H, n = out.size; api.sound(dx || dy ? 'step' : 'c08_ghisat'); api.buzz(12)
      const go = b.animate([{transform:`translate(${dx}px,${dy}px)`,opacity:1},{transform:`translate(${tx}px,${ty}px) scale(.66)`,opacity:1,offset:.72},{transform:`translate(${tx-4}px,${ty-6}px) scale(.42)`,opacity:0}],{duration:api.fast || api.calm ? 1 : 760,easing:'ease-in-out',fill:'forwards'})
      out.add(i); b.classList.add('gone'); go.onfinish = () => { b.style.visibility = 'hidden' }
      api.later(() => { small(n); api.sound('c08_kursi'); api.buzz([14,30,14]); busy = false; api.save({out:[...out]}); tell(d.carry[n]); if (out.size === 3) api.later(offer,1500); if (out.size === 4) close() },api.fast ? 20 : 800)
    }
    const tell = lines => { talk.replaceChildren(TK.copy(lines)); [...talk.querySelectorAll('p')].forEach((p,k) => { p.style.setProperty('--k',k); p.classList.add('in') }); api.sound('type') }
    // the fourth chair is the one you are sitting on: the whole room drops as you get up
    function offer() { if (up || closed || talk.querySelector('.t-choice')) return; goal(d.goal4); talk.append(api.button('t-choice main',t(d.stand),stand)) }
    function stand() { if (up) return; up = true; api.save({up}); api.sound('step'); api.buzz(20); room.classList.add('up'); talk.querySelector('.t-choice')?.remove(); goal(d.goal3) }
    function close() { if (closed) return; closed = true; api.pulse(false); api.later(() => { talk.append(api.button('t-choice main',t(d.count),() => api.win())) },api.fast ? 20 : 2600) }
    // ---- two rounds of lying
    function act(n) {
      stage = n; presses = 0; api.save({stage}); zoom(); face(); layer.replaceChildren(); const ground = el('div','m8-ground'); controls.replaceChildren(ground)
      const a = {...d.acts[n],cards:[...d.acts[n].cards]}; cards = a.cards; if (n === 0 && live) { if (!cards.includes('live')) cards.unshift('live') } if (n) { goal(d.goal2); hints(d.hints2) }
      const lie = a.lines[a.lie].press
      game = TK.kit.confront({...api,data:a,frame:layer,controls:ground,part:{},save() {},shake() {},slam() {},
        say(p) { api.say(p); if (!p) return; if (a.lines.some(l => l.press === p)) { presses++; zoom(); flick() } if (n === 0 && p === lie && !live) api.later(() => buzz(false,lie),2300) },
        miss(p) { api.miss(p); pay() },
        sound(x) { if (x !== 'breath') return api.sound(x); api.sound('slam'); api.buzz([30,50,30]); flick(); phone.classList.add('small'); if (n) halt() },
        win() { n ? open() : act(1) }})
    }
    function halt() { if (halted) return; halted = true; api.pulse(false); chip.classList.remove('hot','hit'); if (!signed) { chip.classList.add('calm'); chip.replaceChildren(el('span',null,now()),t(['Kadam: ','Kadam: '])+t(d.stop)) } }
    function open(back) { stage = 2; halted = true; api.save({stage}); phone.hidden = true; layer.replaceChildren(); controls.replaceChildren(talk); zoom(); goal(out.size === 3 && !up ? d.goal4 : d.goal3); hints([d.goal3,d.goal4]); if (!back) { api.sound('breath'); api.later(() => { chip.hidden = true },3200) } else chip.hidden = true; tell(out.size ? d.carry[out.size-1] : [d.lift]); if (up) room.classList.add('up'); if (out.size === 3 && !up) offer(); if (out.size === 4) close() }
    const fit = () => { const W = Math.max(box.clientWidth,box.clientHeight*16/9); room.style.width = W+'px'; room.style.height = W*9/16+'px' }, ro = new ResizeObserver(fit); ro.observe(box); fit()
    ;[...out].forEach((i,n) => { chairs[i].style.visibility = 'hidden'; small(n) })
    if (stage > 1) { min = pt.min || 50; face(); open(true) } else { act(stage); if (live && !stage) buzz(true) }
    return {
      solve() {
        if (solving) return; solving = true; let did = -1
        const go = () => { if (!frame.isConnected || closed && !talk.querySelector('.t-choice')) { timer = setTimeout(go,20); return } if (closed) return talk.querySelector('.t-choice').click(); if (stage < 2) { if (did !== stage) { did = stage; if (!stage && !live) buzz(); game.solve() } } else if (!busy) { if (out.size === 3 && !up) stand(); carry([0,1,2,3].find(i => !out.has(i)),0,0) } timer = setTimeout(go,api.fast ? 15 : 1100) }
        go()
      },
      stop() { clearTimeout(timer); ro.disconnect(); api.pulse(false) }
    }
  })

  // ------------------------------------------------------------------ request number 15: you write the name yourself
  const HAND = {G:[.95,[[.8,.2,.52,.08,.18,.34,.16,.68,.42,.94,.76,.84,.8,.58],[.52,.57,.7,.56,.92,.58]]],a:[.8,[[.66,.52,.44,.41,.2,.62,.28,.9,.52,.86,.67,.58],[.69,.42,.67,.72,.82,.93]]],n:[.8,[[.18,.42,.19,.7,.18,.94],[.19,.62,.4,.42,.6,.5,.61,.74,.66,.95]]],e:[.76,[[.2,.69,.48,.68,.66,.6,.54,.42,.3,.45,.16,.7,.32,.93,.68,.86]]],s:[.7,[[.6,.48,.4,.4,.22,.53,.42,.66,.6,.79,.42,.95,.15,.87]]],h:[.82,[[.2,.05,.19,.5,.18,.94],[.19,.64,.42,.44,.62,.54,.62,.76,.7,.96]]]}
  TAREEKH.play('c08_likho', api => {
    const {frame,controls,data:d} = api, desk = el('div','t-visual desk'), paper = api.paper(d.paper), row = paper.querySelectorAll('.t-paper-body p')[2], cv = el('canvas','l8-ink'), g = cv.getContext('2d'), ghost = el('span','l8-ghost',d.word); paper.classList.add('l8-form'); row.classList.add('l8-row'); row.replaceChildren(ghost,cv); desk.append(paper); frame.append(desk)
    const sign = el('i','l8-sign','V. Kadam'); paper.querySelector('footer')?.append(sign)
    controls.append(el('p','k-tip',t(d.tip))); const bar = el('div','k-two'), wipe = api.button('t-choice',t(d.wipe),() => { if (!over) { ink = []; api.save({ink}); api.sound('paper'); paint() } }), auto = api.button('t-choice',t(d.auto),() => write()); bar.append(wipe,auto); controls.append(bar)
    let ink = api.part.ink || [], cur = null, over = false, idle, W = 300, H = 60, k = 1
    const size = () => { k = Math.min(2,devicePixelRatio || 1); W = cv.clientWidth || 300; H = cv.clientHeight || 60; cv.width = W*k; cv.height = H*k; g.setTransform(k,0,0,k,0,0); paint() }
    // strokes are kept as shares of the line, so they survive a turn of the phone
    function paint(upto) { g.clearRect(0,0,W,H); g.lineCap = g.lineJoin = 'round'; let left = upto ?? 1e9; for (const s of ink) { for (let i=1;i<s.length;i++) { if (left-- <= 0) return; const a = s[i-1], b = s[i], c = s[i+1] || b, v = Math.hypot((b[0]-a[0])*W,(b[1]-a[1])*H); g.strokeStyle = 'rgba(30,46,120,.93)'; g.lineWidth = clamp(4.3-v*.16,1.7,4)*H/64; g.beginPath(); g.moveTo((a[0]+b[0])/2*W,(a[1]+b[1])/2*H); g.quadraticCurveTo(b[0]*W,b[1]*H,(b[0]+c[0])/2*W,(b[1]+c[1])/2*H); g.stroke() } if (s.length === 1) { g.fillStyle = 'rgba(30,46,120,.93)'; g.beginPath(); g.arc(s[0][0]*W,s[0][1]*H,1.7,0,7); g.fill() } } }
    const at = e => { const r = cv.getBoundingClientRect(); return [clamp((e.clientX-r.left)/r.width),clamp((e.clientY-r.top)/r.height)] }
    const enough = () => { const seen = new Set(); let len = 0; for (const s of ink) for (let i=0;i<s.length;i++) { const x = (s[i][0]-.06)/.88; if (x >= 0 && x < 1) seen.add(Math.floor(x*12)); if (i) len += Math.hypot((s[i][0]-s[i-1][0])*W,(s[i][1]-s[i-1][1])*H) } return seen.size >= 8 && len > W*1.35 }
    cv.onpointerdown = e => { if (over) return; clearTimeout(idle); cv.setPointerCapture(e.pointerId); cur = [at(e)]; ink.push(cur); ghost.classList.add('faint'); api.sound('tick'); paint() }
    cv.onpointermove = e => { if (!cur) return; const p = at(e), q = cur[cur.length-1]; if (Math.hypot((p[0]-q[0])*W,(p[1]-q[1])*H) < 2.2) return; cur.push(p); if (cur.length % 14 === 0) api.sound('type'); paint() }
    cv.onpointerup = cv.onpointercancel = () => { if (!cur) return; cur = null; api.save({ink:ink.map(s => s.map(p => p.map(v => +v.toFixed(3))))}); if (enough()) idle = setTimeout(done,1300) }
    function spell() { const o = [], w = [...d.word].reduce((n,c) => n+HAND[c][0],0); let x = 0; for (const c of d.word) { const [adv,st] = HAND[c]; for (const q of st) { const P = []; for (let i=0;i<q.length;i+=2) P.push([q[i],q[i+1]]); const s = [], E = [P[0],...P,P[P.length-1]]; for (let i=1;i<E.length-2;i++) for (let u=0;u<1;u+=.1) { const f = j => .5*(2*E[i][j]+(E[i+1][j]-E[i-1][j])*u+(2*E[i-1][j]-5*E[i][j]+4*E[i+1][j]-E[i+2][j])*u*u+(3*E[i][j]-E[i-1][j]-3*E[i+1][j]+E[i+2][j])*u*u*u); s.push([.09+(x+f(0))/w*.82,.06+f(1)*.84]) } s.push([.09+(x+P[P.length-1][0])/w*.82,.06+P[P.length-1][1]*.84]); o.push(s) } x += adv } return o }
    function write(fast) { if (over || auto.disabled) return; auto.disabled = true; clearTimeout(idle); ink = spell(); ghost.classList.add('faint'); if (fast || api.calm || api.fast) { paint(); return done() } let n = 0; const all = ink.reduce((a,s) => a+s.length-1,0); api.raf(() => { if (over || n > all) return; n += 1.6; paint(Math.floor(n)); if (Math.floor(n) % 16 === 0) api.sound('type'); if (n > all) { paint(); done() } }) }
    function done() { if (over) return; over = true; bar.hidden = true; controls.querySelector('.k-tip').hidden = true; api.sound('note'); api.buzz(16); paper.classList.add('signed'); api.later(() => api.sound('paper'),500); api.later(() => api.win(),1700) }
    const ro = new ResizeObserver(size); ro.observe(cv); size(); if (ink.length) ghost.classList.add('faint')
    return {solve() { write(true) },stop() { ro.disconnect(); clearTimeout(idle) }}
  })


  // ------------------------------------------------------------------ eleven seconds of cupped hands. No score, no way to lose.
  TAREEKH.play('c08_lau', api => {
    const {frame,controls,data:d} = api, bg = pic('c08_lau'), hand = pic('c08_haath'), cv = el('canvas','l8'), g = cv.getContext('2d'); frame.append(cv)
    const pad = el('button','k-pad l8-pad'); pad.type = 'button'; pad.setAttribute('aria-label',t(api.scene.goal)); frame.append(pad)
    const b = el('button','t-choice main k-press-hold'); b.type = 'button'; b.append(el('span',null,t(d.label))); controls.append(b)
    let W = 390, H = 350, sc = 1, ox = 0, oy = 0; const size = () => { const k = Math.min(1.6,devicePixelRatio || 1); W = frame.clientWidth; H = frame.clientHeight; cv.width = W*k; cv.height = H*k; g.setTransform(k,0,0,k,0,0); const f = Math.max(W/1000,H/562); sc = f; ox = clamp(W*.62-d.flame.x*10*f,W-1000*f,0); oy = clamp(H*.64-d.flame.y*5.62*f,H-562*f,0) }
    const ro = new ResizeObserver(size); ro.observe(frame); size()
    const F = () => [ox+d.flame.x*10*sc,oy+d.flame.y*5.62*sc]
    const touch = new Map(); let both = false, p = api.part.p || 0, last = 0, lean = 0, tall = 1, L = 0, R = 0, lx = -96, rx = 96, over = false, slipAt = -9, saved = 0, bad = 0
    const at = e => { const r = pad.getBoundingClientRect(); return [e.clientX-r.left,e.clientY-r.top] }
    pad.onpointerdown = e => { pad.setPointerCapture(e.pointerId); touch.set(e.pointerId,at(e)); api.say(null) }; pad.onpointermove = e => { if (touch.has(e.pointerId)) touch.set(e.pointerId,at(e)) }; pad.onpointerup = pad.onpointercancel = e => touch.delete(e.pointerId); pad.oncontextmenu = b.oncontextmenu = e => e.preventDefault()
    b.onpointerdown = e => { b.setPointerCapture(e.pointerId); both = true; b.classList.add('on'); api.say(null) }; b.onpointerup = b.onpointercancel = () => { both = false; b.classList.remove('on') }
    for (const n of [b,pad]) { n.onkeydown = e => { if (e.key === 'Enter' || e.key === ' ') { e.preventDefault(); e.stopPropagation(); both = true; b.classList.add('on') } }; n.onkeyup = () => { both = false; b.classList.remove('on') } }
    // the wind: from the left, a lull, from the right, from the left again
    const wind = (s,x) => { const k = s < 3.4 ? 1 : s < 4.6 ? .25 : s < 7.8 ? -1 : s < 8.6 ? -.2 : 1.15; return k*(.78+.22*Math.sin(x*2.1)+.12*Math.sin(x*7.3)) }
    const glints = Array.from({length:11},(_,i) => { const a = i*2.4; return [Math.cos(a)*(54+i*7.5),46+Math.sin(a)*13+(i%3)*7] })
    const sparks = Array.from({length:16},(_,i) => ({x:(i*61)%100/100,y:(i*37)%100/100,s:.4+(i%5)*.16}))
    function flame(x,y,h,ln,now) {
      const f = Math.sin(now*11)*.03+Math.sin(now*17.3)*.025, tip = [x+ln*h*.95+f*h,y-h*(1-Math.abs(ln)*.42)], w = h*.17
      const body = (k,c0,c1) => { const hh = h*k, ty = y-(y-tip[1])*k, tx = mix(x,tip[0],k), ww = w*k; const q = g.createLinearGradient(x,y,tx,ty); q.addColorStop(0,c0); q.addColorStop(1,c1); g.fillStyle = q; g.beginPath(); g.moveTo(x,y+ww*.35); g.bezierCurveTo(x-ww*1.5,y-hh*.08,x-ww*.95+ln*hh*.22,y-hh*.52,tx,ty); g.bezierCurveTo(x+ww*.95+ln*hh*.34,y-hh*.50,x+ww*1.5,y-hh*.08,x,y+ww*.35); g.fill() }
      g.save(); g.globalCompositeOperation = 'lighter'; const q = g.createRadialGradient(x,y-h*.4,0,x,y-h*.4,h*2.5); q.addColorStop(0,'rgba(255,170,70,.50)'); q.addColorStop(.3,'rgba(255,120,35,.17)'); q.addColorStop(1,'rgba(255,90,20,0)'); g.fillStyle = q; g.fillRect(x-h*2.6,y-h*3,h*5.2,h*5.2); g.restore()
      g.save(); g.shadowColor = '#ff9a3c'; g.shadowBlur = 14; body(1,'rgba(255,120,24,.55)','rgba(255,176,64,.92)'); g.shadowBlur = 0; body(.80,'rgba(255,190,90,.9)','rgba(255,226,150,.98)'); body(.52,'rgba(120,130,220,.35)','rgba(255,250,228,1)'); g.restore()
    }
    function draw(now) {
      const [fx,fy] = F(), warm = mix(.60,1,p/d.sec)*mix(.55,1,tall)
      g.fillStyle = '#070504'; g.fillRect(0,0,W,H); if (ok(bg)) { g.drawImage(bg,ox,oy,1000*sc,562*sc); g.fillStyle = `rgba(5,4,8,${clamp(1-warm+.03*Math.sin(now*9)*Math.abs(lean))})`; g.fillRect(0,0,W,H) }
      g.save(); g.globalCompositeOperation = 'lighter'; const n = Math.floor(p+.001); for (let i=0;i<Math.min(11,n);i++) { const [x,y] = glints[i], X = fx+x*sc*1.35, Y = fy+y*sc*1.35, a = clamp(p-i)*(.30+.05*Math.sin(now*3+i)); const q = g.createRadialGradient(X,Y,0,X,Y,19*sc*1.4); q.addColorStop(0,`rgba(255,186,84,${a})`); q.addColorStop(1,'rgba(255,140,40,0)'); g.fillStyle = q; g.fillRect(X-30,Y-30,60,60) }
      const w = over ? 0 : wind(p,now); for (const s of sparks) { s.x += w*.0062*s.s; s.y += .0007*s.s+.0009*Math.sin(now*2+s.s*20); if (s.x > 1.05) s.x = -.05; if (s.x < -.05) s.x = 1.05; if (s.y > 1) s.y = 0; g.strokeStyle = `rgba(255,205,140,${.20*s.s+.05})`; g.lineWidth = 1.1; g.beginPath(); g.moveTo(s.x*W,s.y*H); g.lineTo(s.x*W-w*17*s.s,s.y*H+1); g.stroke() } g.restore()
      const h = 74*sc*1.2*mix(.42,1,tall)*(1+.04*Math.sin(now*6))
      const palm = (side,k,x) => { if (k < .01 || !ok(hand)) return; const hh = 330*sc*1.18, ww = hh*hand.naturalWidth/hand.naturalHeight; g.save(); g.globalAlpha = k; g.translate(fx+side*(Math.abs(x)+(1-k)*110),fy+70*sc+(1-k)*60); if (side < 0) g.scale(-1,1); g.rotate(-.10+.05*(1-k)); g.drawImage(hand,-ww*.05,-hh*.60,ww,hh); g.restore() }
      palm(-1,L,lx); palm(1,R,rx); flame(fx,fy,h,lean,now)
    }
    api.raf(ms => {
      const now = ms/1000, dt = last ? Math.min(.05,now-last) : 0; last = now; const [fx] = F(); let wl = both ? 1 : 0, wr = wl; if (both) { lx = mix(lx,-46,.1); rx = mix(rx,46,.1) }
      for (const [x] of touch.values()) { const q = x-fx; if (q < 0) { wl = 1; lx = mix(lx,clamp(q,-120,-42),.25) } else { wr = 1; rx = mix(rx,clamp(q,42,120),.25) } }
      L += (wl-L)*Math.min(1,dt*9); R += (wr-R)*Math.min(1,dt*9)
      if (over) { lean *= .92; tall = mix(tall,1.12,.04); draw(now); return }
      const w = wind(p,now), cover = w > 0 ? L : R, push = w*(1-cover*.94), calm = Math.abs(push) < .34 && L+R > .5
      lean += (clamp(push,-1.1,1.1)-lean)*Math.min(1,dt*5.5); tall += ((calm ? 1 : L+R > .5 ? .5 : .32)-tall)*Math.min(1,dt*2.2)
      if (calm) { p += dt; if (p-saved > 1) { saved = Math.floor(p); api.save({p}); api.buzz(6) } } else if (L+R > .5 && Math.abs(push) > .6) { bad += dt; if (bad > 1 && now-slipAt > 4.5) { slipAt = now; bad = 0; api.say(d.slip) } }
      draw(now); if (p >= d.sec) end()
    })
    function end() { if (over) return; over = true; p = d.sec; b.disabled = true; api.say(null); api.sound('breath'); api.later(() => api.win(),1700) }
    return {solve() { L = R = 1; end() },stop() { ro.disconnect() }}
  })

  // ------------------------------------------------------------------ the name on the stone, read from a moving van
  TAREEKH.play('c08_khidki', api => {
    const {frame,controls,data:d,button} = api, frameArt = pic('c08_jaali'), sheet = pic('c08_patthar'), cv = el('canvas','l8'), g = cv.getContext('2d'); frame.append(cv)
    const pad = el('button','k-pad'); pad.type = 'button'; pad.setAttribute('aria-label',t(api.scene.goal)); frame.append(pad); const b = button('t-choice main',t(d.button),() => hit()); controls.append(b)
    let W = 390, H = 350; const size = () => { const k = Math.min(1.6,devicePixelRatio || 1); W = frame.clientWidth; H = frame.clientHeight; cv.width = W*k; cv.height = H*k; g.setTransform(k,0,0,k,0,0) }; const ro = new ResizeObserver(size); ro.observe(frame); size()
    let s = 0, last = 0, wide = .13, over = false, hold = 0, dim = null, note = null
    const CELL = 3, order = [1,2,1,0,2,1,2,1], gap = .40 // stone 3 has the name
    const nameX = () => 1.02-.62*(1-Math.exp(-s/5.2)) // the van crawls; the stone never leaves the window
    const beam = () => { if (over) return nameX(); const k = (s % 2.7)/2.7; return mix(-.45,1.55,k) }
    const lit = x => { const q = (x-beam())/.20; return Math.exp(-q*q) }
    const darkSheet = () => { if (dim || !ok(sheet)) return dim; dim = document.createElement('canvas'); dim.width = sheet.naturalWidth; dim.height = sheet.naturalHeight; const c = dim.getContext('2d'); c.drawImage(sheet,0,0); c.globalCompositeOperation = 'source-atop'; c.fillStyle = 'rgba(9,13,22,.985)'; c.fillRect(0,0,dim.width,dim.height); return dim }
    const lamps = Array.from({length:15},(_,i) => ({x:(i*.173)%1.4,y:.16+(i*.37%1)*.17,r:3+(i*7%6),c:['255,176,84','160,196,255','255,214,150'][i%3]}))
    function draw() {
      const sky = g.createLinearGradient(0,0,0,H); sky.addColorStop(0,'#070a13'); sky.addColorStop(.40,'#1b1c2c'); sky.addColorStop(.46,'#0f1016'); sky.addColorStop(1,'#08080a'); g.fillStyle = sky; g.fillRect(0,0,W,H)
      const far = s*.012; for (const l of lamps) { const x = ((l.x-far)%1.4+1.4)%1.4*W-.2*W, y = l.y*H; const q = g.createRadialGradient(x,y,0,x,y,l.r*1.4); q.addColorStop(0,`rgba(${l.c},.50)`); q.addColorStop(.7,`rgba(${l.c},.34)`); q.addColorStop(1,`rgba(${l.c},0)`); g.fillStyle = q; g.fillRect(x-12,y-12,24,24) }
      const bx = beam()*W; g.save(); g.globalCompositeOperation = 'lighter'; const by = .60*H; g.translate(bx,by); g.scale(1,.42); let q = g.createRadialGradient(0,0,0,0,0,W*.46); q.addColorStop(0,'rgba(255,232,190,.30)'); q.addColorStop(.5,'rgba(255,220,170,.10)'); q.addColorStop(1,'rgba(255,220,170,0)'); g.fillStyle = q; g.fillRect(-W*.5,-W*.5,W,W); g.restore()
      if (ok(sheet)) { const cw = sheet.naturalWidth/CELL, ch = sheet.naturalHeight, D = darkSheet(); order.forEach((k,i) => { const x = nameX()+(i-3)*gap*(1+(i%2)*.10); if (x < -.35 || x > 1.35) return; const big = k === 0, h = H*(big ? .47 : .30+.05*(i%3)), w = h*cw/ch, y = H*(big ? .765 : .70+.02*(i%2)), a = big && over ? 1 : lit(x)*(big ? 1 : .8); const px = x*W-w/2; g.drawImage(D,k*cw,0,cw,ch,px,y-h,w,h); if (a > .02) { g.globalAlpha = a; g.drawImage(sheet,k*cw,0,cw,ch,px,y-h,w,h); g.globalAlpha = 1 } }) }
      // grass in front, then the van's own window
      g.strokeStyle = '#040505'; g.lineWidth = 1.6; g.beginPath(); for (let i=0;i<70;i++) { const x = ((i*.0211-s*.03)%1.1+1.1)%1.1*W-.05*W, y = H*.775; g.moveTo(x,y+14); g.quadraticCurveTo(x+2,y-3,x+((i*13)%9)-4,y-7-(i*7%13)) } g.stroke()
      if (ok(frameArt)) { const f = Math.max(W/1000,H/562)*1.02, jx = Math.sin(s*9)*.7, jy = Math.sin(s*13)*.8; g.drawImage(frameArt,(W-1000*f)/2+jx,(H-562*f)/2+jy,1000*f,562*f) }
    }
    api.raf(ms => { const now = ms/1000; if (last) s += Math.min(.05,now-last); last = now; if (over) hold += .02; draw() })
    function hit(force) { if (over) return; if (force === true || Math.abs(nameX()-beam()) < wide) { over = true; api.sound('note'); api.buzz([16,40,16]); b.disabled = true; api.later(() => api.win(),1500) } else { wide = Math.min(.19,wide+.015); api.miss(d.miss) } }
    pad.onclick = () => hit()
    return {solve() { s = Math.max(s,6); hit(true) },stop() { ro.disconnect() }}
  })

  // ------------------------------------------------------------------ the gate that really swings (picture for the shared "beat")
  TAREEKH.art('c08_jhoola',(box) => {
    const cover = el('div','g8'), bg = photo('c08_gatebg'), leaf = photo('c08_leaf','g8-leaf'), glint = el('i','g8-glint'); cover.append(bg,leaf,glint); box.append(cover); let id, mark
    const tick = () => { if (!box.isConnected && mark) return; id = requestAnimationFrame(tick); mark ||= box.closest('.t-frame')?.querySelector('.k-beat .mark'); if (!mark) return; const pos = parseFloat(mark.style.left || 50)/100, done = mark.parentNode.classList.contains('good'), a = done ? 0 : (pos-.5)*118; leaf.style.transform = `perspective(150cqw) rotateY(${a.toFixed(2)}deg)`; leaf.style.filter = `brightness(${(1-.25*Math.abs(a)/60).toFixed(2)})`; glint.style.opacity = Math.abs(a) < 10 ? 1 : 0 }
    id = requestAnimationFrame(tick); return () => cancelAnimationFrame(id)
  })
})()
