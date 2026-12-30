// Chapter 12 · two plays and two drawings.
// c12_nazar  your thumb is Mysa's eyes: keep them on Ira while a glass of water pulls them down
// c12_dhaaga a red thread on a photograph of the tent floor measures who could reach the crate
;(() => {
  'use strict'
  const clamp = (x,a,b) => Math.max(a,Math.min(b,x)), mix = (a,b,k) => a+(b-a)*k
  const ease = x => x*x*(3-2*x)
  const NS = 'http://www.w3.org/2000/svg'
  const svg = (tag,o = {},...kids) => { const n = document.createElementNS(NS,tag); for (const [k,v] of Object.entries(o)) n.setAttribute(k,v); n.append(...kids); return n }

  // ------------------------------------------------------------------ the gaze
  // Everything is measured in widths of the picture ("world" = 1 wide, 1.3 high), so any screen size works.
  TAREEKH.play('c12_nazar',api => {
    const {frame,controls,data:d,el} = api, page = frame.closest('.t-page'), TALL = 1.3
    const P = p => ({x:p.x/100,y:p.y/100*TALL}), F = P(d.face), G0 = P(d.glass), G1 = P(d.near), R = d.face.r/100, LIGHT = .33
    const lines = d.lines.map(x => api.t(x).split(' ')), last = lines.length-1
    let stage = Math.min(api.part.stage || 0,last), word = api.part.word || 0, acc = 0, pause = 0
    let g = {...G0}, finger = null, touched = false, away = 0, fell = true, slips = 0, cam = null, slide = stage >= 2 ? 1 : 0, tug = 0, t = 0, ending = 0, over = false, shown = -1, idle = 0
    let W = 1, H = 1, S = 1, ox = 0
    if (word >= lines[stage].length) { word = lines[stage].length; pause = .8 }      // reloaded between two lines

    // the picture: a dim world, and the same world lit where she looks
    const world = el('div','n-world'), pic = (id,cls) => api.photo(id,cls)
    const glass = cls => { const n = el('div','n-glass '+cls); n.append(el('i'),pic('c12_gilaas')); return n }
    const dimGlass = glass('dim'), litGlass = glass('lit')
    const eye = el('div','n-eye'), inside = el('div','n-in'); inside.append(pic('c12_nazar'),litGlass); eye.append(inside)
    const full = el('div','n-full'); full.append(pic('c12_nazar'),pic('c12_nazar_dekhe','n-look'),el('div','n-black'))
    const water = el('canvas','n-water'); water.width = 260; water.height = 130; litGlass.append(water); const wg = water.getContext('2d')
    world.append(pic('c12_nazar_andhera'),dimGlass,eye,full)
    const ring = el('div','n-ring'), band = svg('svg',{class:'n-band'}), rope = svg('path'); band.append(rope)
    const ghost = el('div','n-ghost'); ghost.append(el('i'),el('span',null,api.t(d.touch)))
    frame.append(world,band,ring,ghost); if (!api.calm) frame.append(el('div','n-fan'))
    frame.classList.add('n-frame')

    // the words
    const box = el('div','n-words'); box.setAttribute('aria-live','polite')
    const rows = lines.map(ws => { const p = el('p'); ws.forEach((x,i) => { if (i) p.append(' '); p.append(el('span',null,x)) }); box.append(p); return p })
    const slip = el('div','n-slip'); slip.setAttribute('aria-live','polite')
    const pad = el('div','n-pad'); pad.tabIndex = 0; pad.setAttribute('role','application'); pad.setAttribute('aria-label',api.t(api.scene.goal))
    pad.append(box,slip); controls.append(pad)
    const words = () => rows.forEach((p,i) => { p.className = i < stage ? 'past' : i === stage ? 'now' : 'wait'; [...p.children].forEach((x,k) => x.classList.toggle('in',i < stage || i === stage && k < word)) })

    const size = () => { W = frame.clientWidth || 1; H = frame.clientHeight || 1; S = Math.max(W,H*1.13/TALL); ox = clamp(W/2-.55*S,W-S,0); world.style.width = S+'px'; world.style.height = S*TALL+'px'; frame.style.setProperty('--u',S/100+'px') }
    const watch = new ResizeObserver(size); watch.observe(frame); size()
    const target = () => ({x:mix(G0.x,G1.x,ease(slide)),y:mix(G0.y,G1.y,ease(slide))})
    const local = (x,y) => { const b = frame.getBoundingClientRect(); return {x:x-b.x,y:y-b.y} }
    const toWorld = q => ({x:(q.x-ox)/S,y:(q.y+cam)/S})

    // a press on the upper half of the picture looks there; a press lower down, or under the picture, pushes the eyes from where they are.
    // on a phone lying flat the picture is short, so there the same push carries further: the thumb must never run out of glass
    // both hold on to the place in the room, not on the glass of the phone, because the view tilts with her head
    const wake = () => { if (touched) return; touched = true; api.arrive(); api.say(null); page?.classList.add('c12-dekho'); ghost.classList.add('gone') }
    const down = (x,y,push) => { if (over || ending) return; wake(); const q = local(x,y); finger = {q,q0:q,from:push ? {...g} : toWorld(q),gain:push ? Math.max(1.3,.9*S/(H*.78)) : 1}; api.buzz(6) }
    const move = (x,y) => { if (finger) finger.q = local(x,y) }
    const up = () => { finger = null }
    const wants = () => !finger ? null : finger.keys || {x:finger.from.x+(finger.q.x-finger.q0.x)*finger.gain/S,y:finger.from.y+(finger.q.y-finger.q0.y)*finger.gain/S}
    for (const n of [frame,pad]) {
      n.addEventListener('pointerdown',e => { if (e.button) return; e.preventDefault(); try { n.setPointerCapture(e.pointerId) } catch {} down(e.clientX,e.clientY,n === pad || e.pointerType !== 'mouse' && local(e.clientX,e.clientY).y > H*.56) })
      n.addEventListener('pointermove',e => { if (finger && !finger.keys) move(e.clientX,e.clientY) })
      for (const k of ['pointerup','pointercancel','lostpointercapture']) n.addEventListener(k,up)
      n.addEventListener('contextmenu',e => e.preventDefault())
    }
    const key = e => {
      const s = {ArrowUp:[0,-1],ArrowDown:[0,1],ArrowLeft:[-1,0],ArrowRight:[1,0]}[e.key]; if (!s || over || ending) return
      e.preventDefault(); wake(); const from = finger?.keys || {...g}; finger = {keys:{x:clamp(from.x+s[0]*.05,0,1),y:clamp(from.y+s[1]*.07,-.1,TALL)}}
    }
    pad.addEventListener('keydown',key)

    // the water: rings that run out from the middle
    const rings = []
    const drop = n => { if (!api.calm) for (let i=0;i<n;i++) rings.push({at:t+i*.22}) }
    function drawWater() {
      wg.clearRect(0,0,260,130); if (api.calm) return
      while (rings.length && t-rings[0].at > 2.4) rings.shift()
      for (const r of rings) { const a = (t-r.at)/2.4; if (a < 0) continue; for (const [k,c] of [[0,'255,236,200'],[.05,'20,16,12']]) { const q = Math.max(0,a-k); wg.strokeStyle = 'rgba('+c+','+(.55*(1-a))+')'; wg.lineWidth = 3.2-2*a; wg.beginPath(); wg.ellipse(130,65,Math.min(126,q*150),Math.min(62,q*73),0,0,7); wg.stroke() } }
      const s = .5+.5*Math.sin(t*1.7); wg.strokeStyle = 'rgba(255,240,212,'+(.16+.16*s)+')'; wg.lineWidth = 3; wg.beginPath(); wg.ellipse(130,65,84+6*s,40+3*s,0,3.5,4.7); wg.stroke()
    }

    function begin(k) {           // what the glass does when she starts a line
      if (k === 1) { tug = 1; drop(3); api.sound('glass'); litGlass.classList.add('turn') }
      if (k === 2) { tug = 1.25; slide = Math.max(slide,.001); drop(2); api.sound('glass'); api.buzz(8) }
    }
    function fall() {             // her eyes went to the water: silence, and the word is gone
      fell = true; slips++; api.miss(null,{quiet:true}); api.sound('glass'); api.buzz(12); drop(2)
      slip.replaceChildren(api.copy([d.slips[Math.min(slips-1,d.slips.length-1)]])); slip.classList.add('on')
      if (word > 0 && word < lines[stage].length) { word--; api.save({word}); words() }
      acc = 0
    }
    function finish() { if (ending) return; ending = .0001; finger = null; full.classList.add('on'); frame.classList.add('n-still'); page?.classList.add('c12-still'); slip.classList.remove('on') }

    function step(dt) {
      if (over) return
      t += dt
      if (slide > 0 && slide < 1) slide = Math.min(1,slide+dt/.8)
      tug = Math.max(0,tug-dt/.95)
      if (touched && !finger && !ending) { idle += dt; if (idle > 2.6) ghost.classList.remove('gone') } else if (idle) { idle = 0; ghost.classList.add('gone') }
      const T = target(), L = ending ? F : wants(), mercy = slips > 4 ? .5 : slips > 2 ? .72 : 1
      const k = ending || !L ? 0 : (d.pull[stage]*(api.calm ? 1 : .8+.26*Math.sin(t*1.15))+.16*tug)*mercy
      let aim = L ? {x:L.x+(T.x-L.x)*k,y:L.y+(T.y-L.y)*k} : T
      const off = Math.hypot(aim.x-F.x,(aim.y-F.y)*.92)
      if (L && off < R*1.5) { const h = .34*(1-off/(R*1.5)); aim = {x:mix(aim.x,F.x,h),y:mix(aim.y,F.y,h)} }      // a face holds you a little
      const rate = ending ? 3 : L ? 10 : 1.9; g.x += (aim.x-g.x)*(1-Math.exp(-dt*rate)); g.y += (aim.y-g.y)*(1-Math.exp(-dt*rate))
      const on = Math.hypot(g.x-F.x,(g.y-F.y)*.92) < R
      const camTo = clamp(g.y*S-H*mix(.46,.74,clamp((g.y-F.y)/(G0.y-F.y),0,1)),0,Math.max(0,S*TALL-H)); cam = cam == null ? camTo : cam+(camTo-cam)*(1-Math.exp(-dt*6))
      if (ending) { ending += dt; if (ending > 3.1) { over = true; api.win() } return }
      if (!touched) return
      if (on) {
        away = 0
        if (fell) { fell = false; slip.classList.remove('on') }
        if (pause > 0) { pause -= dt; if (pause <= 0) next() }
        else if (word < lines[stage].length) { acc += dt; const each = d.sec/lines[stage].length; if (acc >= each*(word ? 1 : .55)) { acc = 0; word++; words(); api.save({stage,word}); api.buzz(5); if (word === lines[stage].length) pause = stage === last ? 1 : 1.05 } }
      } else { away += dt; if (away > .85 && !fell) fall() }
      page?.classList.toggle('c12-door',!on)
    }
    function next() { if (stage === last) return finish(); stage++; word = 0; acc = 0; pause = 0; api.save({stage,word}); words(); begin(stage) }

    function draw() {
      const E = LIGHT*S, x = g.x*S, y = g.y*S, T = target()
      world.style.transform = 'translate3d('+ox+'px,'+-cam+'px,0)'
      eye.style.width = eye.style.height = E*2+'px'; eye.style.transform = 'translate3d('+(x-E)+'px,'+(y-E)+'px,0)'; inside.style.width = S+'px'; inside.style.height = S*TALL+'px'; inside.style.transform = 'translate3d('+(E-x)+'px,'+(E-y)+'px,0)'
      const gs = 'translate3d('+T.x*S+'px,'+T.y*S+'px,0) scale('+mix(1,1.2,ease(slide))+')'; for (const n of [dimGlass,litGlass]) n.style.transform = gs
      const q = finger && !finger.keys ? finger.q : null, seen = q && q.y < H && q.y > 0; ring.classList.toggle('on',!!seen)
      if (seen) { ring.style.transform = 'translate3d('+q.x+'px,'+q.y+'px,0)'; const ex = x+ox, ey = y-cam, L = wants(), lx = L.x*S+ox, ly = L.y*S-cam, len = Math.hypot(ex-lx,ey-ly); rope.setAttribute('d','M'+lx+' '+ly+'L'+ex+' '+ey); rope.style.opacity = clamp((len-18)/90,0,.75) } else rope.style.opacity = 0
      drawWater()
    }
    let was = 0, fan = 1.2
    step(.0001); words(); draw()
    api.raf(x => { const dt = was ? Math.min(.05,(x-was)/1000) : .016; was = x; step(dt); if (over) return; draw(); if (!ending && (fan -= dt) <= 0) { fan = 3.2; if (touched) api.sound('tick') } if (ending && shown < 0) { shown = 1; api.later(() => api.sound('breath'),700) } })
    return {
      solve() {
        const b = frame.getBoundingClientRect(), T = () => target()
        down(b.x+W*.5,b.y+H*.8,true)
        for (let i=0;i<4000 && !over;i++) {
          if (!ending && finger) { const k = d.pull[stage]*(api.calm ? 1 : .8+.26*Math.sin(t*1.15))+.16*tug, q = T(), want = {x:(F.x-k*q.x)/(1-k),y:(F.y-k*q.y)/(1-k)}; move(b.x+finger.q0.x+(want.x-finger.from.x)*S/finger.gain,b.y+finger.q0.y+(want.y-finger.from.y)*S/finger.gain) }
          step(1/30)
        }
        draw()
      },
      stop() { watch.disconnect(); page?.classList.remove('c12-dekho','c12-still','c12-door') }
    }
  })

  // ------------------------------------------------------------------ the thread
  TAREEKH.play('c12_dhaaga',api => {
    const {frame,controls,data:d,el,t} = api, U = 14, CX = 83                       // one tile is 14 % of the width
    const people = d.people.map(p => ({...p,dx:(p.x-d.crate.x)/12,dy:(p.y-d.crate.y)*.5625/12}))
    const done = new Set(api.part.done || []); let sel = null, drag = null, over = false, W = 1, H = 1, CY = 50, end = null, near = null
    frame.classList.add('d-frame'); const box = el('div','d-floor'); frame.append(box)
    const floor = api.photo('c12_farsh','d-photo'), lay = svg('svg',{class:'d-lines'}); box.append(floor,lay)
    const at = p => ({x:CX+p.dx*U,y:CY+p.dy*U}), pin = () => ({x:CX,y:CY})
    const metres = n => { const cm = Math.round(n*d.tile/10)*10; return cm < 100 ? cm+' cm' : (cm/100).toFixed(1).replace('.0','')+' m' }
    const count = el('b','k-count'), ok = api.button('t-choice main d-ok',d.button,() => check()); controls.append(count,ok); ok.disabled = true
    const knob = el('button','d-knob'); knob.type = 'button'; knob.setAttribute('aria-label',t(api.scene.goal)); knob.append(el('i')); const tag = el('b','d-tag')
    const tokens = people.map(p => { const b = el('button','d-man '+p.id); b.type = 'button'; b.append(el('span',null,t(p.t))); b.setAttribute('aria-label',t(p.t)); b.onclick = () => tap(p); box.append(b); return b })
    const crate = el('b','d-crate',t(d.crate.t)), arm = el('b','d-arm',t(d.arm)); box.append(crate,arm,knob,tag)

    function build() {
      W = frame.clientWidth || 1; H = frame.clientHeight || 1; const h = H/W*100; CY = clamp(h*.53,24,h-22)
      lay.setAttribute('viewBox','0 0 100 '+h); floor.style.top = (CY-56)/h*100+'%'      // in the photograph the corner of the crate is at 83, 56
      people.forEach((p,i) => { const q = at(p); tokens[i].style.left = q.x+'%'; tokens[i].style.top = q.y/h*100+'%' })
      crate.style.left = CX+6+'%'; crate.style.top = (CY-9.500)/h*100+'%'; arm.style.left = CX-1+'%'; arm.style.top = Math.min((CY+d.reach*U+1)/h*100,93)+'%'
      home(); draw()
    }
    const rest = () => ({x:CX+2.500,y:CY+U*1.050}), home = () => { end = rest(); put() }
    const put = () => { knob.style.left = end.x+'%'; knob.style.top = end.y/(H/W*100)*100+'%' }
    const string = (a,b,cls,sag) => { const m = {x:(a.x+b.x)/2,y:(a.y+b.y)/2+sag}, p = 'M'+a.x+' '+a.y+'Q'+m.x+' '+(m.y+sag)+' '+b.x+' '+b.y; const g = svg('g',{class:'d-string '+cls}); g.append(svg('path',{d:p,class:'s'}),svg('path',{d:p,class:'c'}),svg('path',{d:p,class:'w'})); return g }
    function note(p,txt,cls) { const g = svg('g',{class:'d-num '+(cls || ''),transform:'translate('+p.x+' '+p.y+')'}), w = txt.length*1.950+2.400; g.append(svg('rect',{x:-w/2,y:-2.300,width:w,height:4.600,rx:1.200})); const x = svg('text',{y:1.150,'text-anchor':'middle'}); x.textContent = txt; g.append(x); return g }
    function draw() {
      lay.replaceChildren()
      if (done.size) lay.append(svg('circle',{cx:CX,cy:CY,r:d.reach*U,class:'d-reach'}))
      for (const p of people) if (done.has(p.id)) { const q = at(p); lay.append(string(pin(),q,(sel === p.id ? 'sel' : '')+(over ? p.id === d.ok ? ' true' : ' drop' : ''),0)) }
      const e = end || rest(), len = Math.hypot(e.x-CX,e.y-CY)/U, slack = drag ? near ? 0 : clamp(1.800-len*.25,.5,1.800) : 1.600; if (!over && done.size < people.length) lay.append(string(pin(),e,'live',slack))
      lay.append(svg('circle',{cx:CX,cy:CY,r:1.250,fill:'#efbd72',stroke:'#5c3a12','stroke-width':.35}),svg('circle',{cx:CX-.35,cy:CY-.35,r:.4,fill:'#fff3d6'}))
      for (const p of people) if (done.has(p.id)) { const q = at(p), k = .58; lay.append(note(p.id === d.ok ? {x:q.x-9.5,y:q.y-5.5} : {x:mix(CX,q.x,k),y:mix(CY,q.y,k)},metres(p.tiles),over ? p.id === d.ok ? 'true' : 'drop' : '')) }
      tokens.forEach((b,i) => { const p = people[i]; b.classList.toggle('done',done.has(p.id)); b.classList.toggle('near',near === p); b.setAttribute('aria-pressed',String(sel === p.id)) })
      count.textContent = done.size+' / '+d.need; count.hidden = done.size >= d.need; knob.hidden = over || done.size >= people.length; arm.classList.toggle('on',done.size > 0 && !over)
      ok.hidden = done.size < d.need; ok.disabled = !sel
      tag.classList.toggle('on',!!drag && len > .25); if (drag) { tag.textContent = len.toFixed(1)+' · '+metres(len); tag.style.left = clamp(e.x,14,86)+'%'; tag.style.top = clamp(e.y/(H/W*100)*100-13,5,92)+'%' }
    }
    function measure(p) {
      if (over || done.has(p.id)) return
      done.add(p.id); api.save({done:[...done]}); api.sound('latch'); api.buzz(14); drag = near = null; home(); draw(); if (done.size >= d.need) ok.scrollIntoView({block:'nearest',behavior:'instant'})
    }
    function tap(p) { if (over) return; if (!done.has(p.id)) return measure(p); if (done.size < d.need) return api.sound('tick'); sel = p.id; api.say(null); api.sound('click'); draw() }
    function check() {
      if (over || !sel) return; const p = people.find(x => x.id === sel)
      if (p.id !== d.ok) { api.miss(p.why); const b = lay.querySelector('.d-string.sel'); b?.classList.add('slack'); sel = null; ok.disabled = true; api.later(draw,650); return }
      over = true; draw(); frame.classList.add('d-over'); api.sound('sting'); api.buzz([18,60,30]); api.later(() => api.win(),1250)
    }
    const where = e => { const b = frame.getBoundingClientRect(); return {x:(e.clientX-b.x)/b.width*100,y:(e.clientY-b.y)/b.width*100} }
    knob.onpointerdown = e => { if (over) return; e.preventDefault(); drag = true; try { knob.setPointerCapture(e.pointerId) } catch {} knob.classList.add('held'); api.sound('click') }
    knob.onpointermove = e => { if (!drag) return; const q = where(e), h = H/W*100; end = {x:clamp(q.x,2,98),y:clamp(q.y,2,h-2)}; const old = near; near = people.find(p => !done.has(p.id) && Math.hypot(at(p).x-end.x,at(p).y-end.y) < 7) || null; if (near) { end = at(near); if (old !== near) { api.buzz(8); api.sound('tick') } } put(); draw() }
    knob.onpointerup = knob.onpointercancel = () => { if (!drag) return; drag = null; knob.classList.remove('held'); const p = near; near = null; if (p) measure(p); else { home(); draw() } }
    const watch = new ResizeObserver(() => { if (!drag && !over) build() }); watch.observe(frame); build()
    return {solve() { people.forEach(measure); tap(people.find(p => p.id === d.ok)); check() },stop() { watch.disconnect() }}
  })

  // ------------------------------------------------------------------ the flat from above
  // {draw:'c12_ghar', rooms:{kamra:pair, papa:…, rasoi:…, baithak:…, seedhi:…}, who:[{at:'papa',t:pair,x,y,cls}], lit:['rasoi']}
  TAREEKH.art('c12_ghar',(box,s,{t}) => {
    box.classList.add('g-plan'); const n = svg('svg',{viewBox:'4 18 194 142'}), lit = s.lit || []
    const R = {papa:[10,30,66,62],kamra:[10,96,66,58],rasoi:[80,30,52,50],baithak:[80,84,76,70],seedhi:[160,84,32,70]}
    n.innerHTML = '<defs><radialGradient id="g12w"><stop offset="0" stop-color="#ffc877" stop-opacity=".85"/><stop offset="1" stop-color="#ff9d3c" stop-opacity=".06"/></radialGradient><radialGradient id="g12t"><stop offset="0" stop-color="#5ff0dc"/><stop offset=".4" stop-color="#2ec9b5" stop-opacity=".45"/><stop offset="1" stop-color="#0b6" stop-opacity="0"/></radialGradient></defs>'
    for (const [k,[x,y,w,h]] of Object.entries(R)) { n.append(svg('rect',{x,y,width:w,height:h,class:'floor '+k+(lit.includes(k) ? ' lit' : '')})); if (lit.includes(k)) n.append(svg('ellipse',{cx:x+w/2,cy:y+h/2,rx:w*.62,ry:h*.62,fill:'url(#g12w)',class:'lamp'})) }
    const f = svg('g',{class:'things'}); f.innerHTML = '<rect x="13" y="50" width="30" height="38" rx="2"/><rect x="15" y="53" width="11" height="14" rx="3" class="soft"/><rect x="15" y="70" width="11" height="14" rx="3" class="soft"/><rect x="56" y="70" width="10" height="10" rx="1.500"/><rect x="13" y="112" width="30" height="38" rx="2"/><rect x="15" y="115" width="11" height="14" rx="3" class="soft"/><rect x="15" y="132" width="11" height="14" rx="3" class="soft"/><path d="M80 30h52v9H89v26h-9z"/><rect x="101" y="52" width="22" height="15" rx="1.500"/><circle cx="108" cy="59.500" r="2.200" class="soft"/><circle cx="116" cy="59.500" r="2.200" class="soft"/><rect x="84" y="124" width="16" height="24" rx="2.500"/><rect x="118" y="128" width="26" height="20" rx="2"/><rect x="103" y="136" width="9" height="9" rx="1"/>'
    n.append(f); const st = svg('g',{class:'steps'}); for (let i=0;i<8;i++) st.append(svg('path',{d:'M160 '+(92+i*8)+'h32'})); n.append(st)
    n.append(svg('path',{class:'wall',d:'M10 30H132V84H156V154H10ZM76 30V74M76 86V98M76 112V154M10 94H62M80 82H96M112 82H132M156 84V108M156 124V154M160 84H192V154H160'}),svg('path',{class:'door',d:'M76 74L88 78M76 98L88 101M156 108V124'}),svg('path',{class:'bolt',d:'M152 116H161'}))
    for (const w of s.who || []) { const g = svg('g',{class:'who '+(w.cls || ''),transform:'translate('+w.x+' '+w.y+')'}); if (w.cls === 'ring') g.append(svg('circle',{r:17,fill:'url(#g12t)',class:'pulse'})); g.append(svg('circle',{r:4.200})); const x = svg('text',{y:12,'text-anchor':'middle'}); x.textContent = t(w.t); g.append(x); n.append(g) }
    for (const [k,p] of Object.entries(s.rooms || {})) { const [x,y,w] = R[k], e = svg('text',{x:x+w/2,y:k === 'seedhi' ? y+h2(k) : y+9.500,'text-anchor':'middle',class:'room'}); e.textContent = t(p); n.append(e) }
    function h2() { return -4 }
    box.append(n)
  })

  // 23:27, after she has said it. Nothing counts on the screen and nothing beats: only the fan's wire on the wall.
  // The last answer of the scene is "stay silent". A player who gives no answer has given that one, and she goes on by herself.
  // {draw:'c12_chuppi', sec:22}
  TAREEKH.art('c12_chuppi',(box,s,{el,photo,fx}) => {
    box.classList.add('q-chup'); box.append(photo('c12_saamne','t-image')); if (!fx.calm()) box.append(el('i','q-fan'))
    let clock = true; try { clock = JSON.parse(localStorage.getItem('tareekh.season.1')).timer !== false } catch {}
    if (window.TAREEKH_FAST) return
    let t = 0; const id = setInterval(() => {
      if (!box.isConnected || document.hidden || document.querySelector('dialog[open]')) return
      t += .1; if (Math.round(t*10)%32 === 0) fx.sound('tick')
      if (clock && t >= s.sec) { clearInterval(id); box.closest('.t-page')?.querySelector('.t-choices button:last-child')?.click() }
    },100)
    return () => clearInterval(id)
  })

  // A message to Papa. The ticks are drawn, so they are grey for certain; only the word under his name is alive.
  // {draw:'c12_papa', line:pair, at:'22:38', state:pair}
  TAREEKH.art('c12_papa',(box,s,{el,t,photo}) => {
    box.classList.add('p-chat'); box.append(photo('c12_papamez','p-bg')); const n = el('div','p-phone'), h = el('header'), who = el('div'); who.append(el('b',null,t(s.head)),el('small',null,t(s.state))); h.append(el('i',null,t(s.head)[0]),who)
    const b = el('p',null,t(s.line)), foot = el('span'); foot.append(s.at,svg('svg',{viewBox:'0 0 22 12',class:'p-ticks'},svg('path',{d:'M1 6.500L5 10.500L13 1.500M8.500 9.500L9.500 10.500L18 1.500'}))); b.append(foot); n.append(h,b); box.append(n)
  })
})()
