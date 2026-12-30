// Chapter 13 · Rahi · the custom plays (c13_awaaz, c13_ilzaam, c13_milaan) and every drawing of the chapter.
// One alphabet of marks for all of them: a habit always has the same shape, by day, on the call and in the lane.
;(() => {
  'use strict'
  const TK = TAREEKH
  const GREY = [143,163,155], BRASS = [239,189,114], WHITE = [255,246,226], RED = [255,90,66], COLD = [150,190,214]
  const rgba = (c,a) => 'rgba('+c[0]+','+c[1]+','+c[2]+','+Math.max(0,Math.min(1,a)).toFixed(3)+')'
  const mixc = (a,b,k) => [0,1,2].map(i => Math.round(a[i]+(b[i]-a[i])*k))
  const clamp = (v,a = 0,b = 1) => Math.max(a,Math.min(b,v)), lerp = (a,b,k) => a+(b-a)*k
  const ease = k => 1-Math.pow(1-clamp(k),3), smooth = k => { k = clamp(k); return k*k*(3-2*k) }
  const rand = (a,b = 0) => { const s = Math.sin(a*127.1+b*311.7+7.3)*43758.5453; return s-Math.floor(s) }
  const round = (g,x,y,w,h,r) => { g.beginPath(); if (g.roundRect) g.roundRect(x,y,w,h,r); else g.rect(x,y,w,h) }
  const el = (tag,cls,text) => { const n = document.createElement(tag); if (cls) n.className = cls; if (text != null) n.textContent = text; return n }

  // A canvas that fits its box, redraws itself and stops when it leaves the page.
  const board = (box,draw,fps = 40) => {
    const cv = el('canvas','c13-cv'), g = cv.getContext('2d'); box.append(cv)
    let w = 0, h = 0, id, last = 0, seen = false, dead = false; const born = performance.now()
    const tick = now => {
      if (dead) return
      if (cv.isConnected) seen = true; else if (seen || now-born > 9000) { dead = true; return }
      id = requestAnimationFrame(tick)
      if (!cv.isConnected || document.hidden || now-last < 1000/fps-3) return
      const layer = cv.closest('.k-layer'); if (layer && w && !layer.classList.contains('on')) return
      const W = cv.clientWidth, H = cv.clientHeight, d = Math.min(2.5,window.devicePixelRatio || 1); if (!W || !H) return
      const fresh = W !== w || H !== h; if (fresh) { w = W; h = H; cv.width = Math.round(W*d); cv.height = Math.round(H*d) }
      const dt = Math.min(.1,(now-(last || now))/1000); last = now
      g.setTransform(d,0,0,d,0,0); g.clearRect(0,0,w,h); draw(g,w,h,now/1000,dt,fresh,d)
    }
    id = requestAnimationFrame(tick)
    return {cv,first() { cancelAnimationFrame(id); last = 0; tick(performance.now()) },stop() { dead = true; cancelAnimationFrame(id) }}
  }
  // A still layer painted once and kept.
  const layer = (w,h,d,paint) => { const cv = document.createElement('canvas'); cv.width = Math.max(1,Math.round(w*d)); cv.height = Math.max(1,Math.round(h*d)); const g = cv.getContext('2d'); g.setTransform(d,0,0,d,0,0); paint(g,w,h); return cv }

  // ================================================================ Sound
  // Voices you can put a mask on and take off again. Nothing here is needed to play.
  const Snd = (() => {
    let ac, out, pan, noiseBuf, live = []
    const ready = () => {
      if (TK.fx.muted() || document.hidden) return null
      try {
        ac ||= new (window.AudioContext || window.webkitAudioContext)()
        if (!out) { out = ac.createGain(); out.gain.value = .6; const c = ac.createDynamicsCompressor(); out.connect(c); pan = ac.createStereoPanner ? ac.createStereoPanner() : null; if (pan) { c.connect(pan); pan.connect(ac.destination) } else c.connect(ac.destination) }
        if (ac.state !== 'running') ac.resume()
      } catch { return null }
      return ac.state === 'running' ? ac : null
    }
    const env = (t,d,v,rise = .006) => { const g = ac.createGain(); g.gain.setValueAtTime(.0001,t); g.gain.exponentialRampToValueAtTime(Math.max(.0002,v),t+rise); g.gain.exponentialRampToValueAtTime(.0001,t+Math.max(rise+.01,d)); g.connect(out); return g }
    const tone = (f,to,d,v,type = 'sine',at = 0) => { const t = ac.currentTime+at, o = ac.createOscillator(); o.type = type; o.frequency.setValueAtTime(f,t); o.frequency.exponentialRampToValueAtTime(Math.max(20,to),t+d); o.connect(env(t,d,v)); o.start(t); o.stop(t+d+.05) }
    const hiss = (f,d,v,q = 1,type = 'bandpass',at = 0,rise = .006) => {
      if (!noiseBuf) { noiseBuf = ac.createBuffer(1,ac.sampleRate,ac.sampleRate); const x = noiseBuf.getChannelData(0); for (let i=0;i<x.length;i++) x[i] = Math.random()*2-1 }
      const t = ac.currentTime+at, n = ac.createBufferSource(), b = ac.createBiquadFilter(); n.buffer = noiseBuf; n.loop = true; b.type = type; b.frequency.value = f; b.Q.value = q; n.connect(b); b.connect(env(t,d,v,rise)); n.start(t,Math.random()*.5); n.stop(t+d+.05)
    }
    const vowels = [[730,1090,2440],[530,1840,2480],[300,2290,3010],[570,840,2410],[440,1020,2240]]
    // peel: the machine is pulled off the voice while it speaks
    const voice = (len,{f0 = 170,human = true,peel = false,seed = 1,vol = .5} = {}) => {
      const t = ac.currentTime+.01, src = ac.createOscillator(), bus = ac.createGain(), ring = ac.createGain(), lfo = ac.createOscillator(), depth = ac.createGain()
      src.type = 'sawtooth'; const n = Math.max(1,Math.round(len*4.4)), step = len/n, robot = 104
      src.frequency.setValueAtTime(human && !peel ? f0*1.08 : robot,t)
      const bands = [0,1,2].map(i => { const b = ac.createBiquadFilter(), a = ac.createGain(); b.type = 'bandpass'; b.Q.value = 7+i*2; a.gain.value = [1,.55,.22][i]; src.connect(b); b.connect(a); a.connect(bus); return b })
      bus.gain.setValueAtTime(.0001,t)
      for (let i=0;i<n;i++) {
        const at = t+i*step, v = vowels[Math.floor(rand(seed,i)*vowels.length)], loud = vol*(.6+.4*rand(seed,i+50)), free = human && (!peel || i/n > .35)
        bands.forEach((b,k) => { if (free) b.frequency.linearRampToValueAtTime(v[k]*(f0 > 160 ? 1.12 : 1),at+step*.35); else b.frequency.setValueAtTime(v[k],at) })
        if (free) src.frequency.linearRampToValueAtTime(f0*(1.1-.22*i/n+.1*(rand(seed,i+9)-.5)),at+step*.5); else src.frequency.setValueAtTime(robot,at)
        bus.gain.exponentialRampToValueAtTime(loud,at+step*.22); bus.gain.exponentialRampToValueAtTime(Math.max(.012,loud*.16),at+step*.96)
      }
      bus.gain.exponentialRampToValueAtTime(.0001,t+len+.12)
      lfo.type = 'square'; lfo.frequency.value = 38; ring.gain.value = human && !peel ? 1 : .55; depth.gain.setValueAtTime(human && !peel ? .0001 : .45,t); if (peel) { depth.gain.linearRampToValueAtTime(.0001,t+len*.45); ring.gain.linearRampToValueAtTime(1,t+len*.45) }
      lfo.connect(depth); depth.connect(ring.gain); bus.connect(ring); ring.connect(out); src.start(t); lfo.start(t); src.stop(t+len+.2); lfo.stop(t+len+.2)
      const me = {t:t+len,cut() { try { const x = ac.currentTime; bus.gain.cancelScheduledValues(x); bus.gain.setTargetAtTime(.0001,x,.03); src.stop(x+.2); lfo.stop(x+.2) } catch {} }}; live = live.filter(x => x.t > ac.currentTime); live.push(me)
    }
    const S = {
      type() { hiss(2300,.03,.34,1.6); tone(210,150,.035,.12,'triangle') }, glass() { for (const [f,v,d] of [[2637,.2,.62],[4180,.1,.44],[6390,.05,.3]]) tone(f,f*.997,d,v); hiss(5200,.02,.12,2) },
      coin() { for (const [f,v] of [[1180,.16],[1870,.1],[2960,.05]]) tone(f,f*.99,.16,v,'triangle') }, pearl() { tone(3300,2900,.03,.07,'triangle') }, tick() { tone(1250,900,.03,.09,'square') },
      paper(e) { hiss(3200,Math.max(.2,typeof e === 'number' ? e : e?.len || .6),.09,.6,'bandpass',0,.08) }, cough() { hiss(620,.16,.4,.8); hiss(480,.24,.28,.8,'bandpass',.2) }, thamba() { tone(120,70,.18,.5); voice(.55,{f0:112,seed:4}) },
      ladder(e = {}) { const v = e.amp || 1; hiss(900,.35*v+.08,.6*v,.5,'lowpass'); for (const [f,k] of [[187,.34],[311,.24],[523,.2],[811,.13],[1244,.08]]) tone(f,f*.985,.25+.8*v,k*v,'triangle'); tone(70,38,.3,.5*v) },
      stamp() { tone(130,44,.22,.6); hiss(700,.09,.3,.6,'lowpass') }, hiss() { hiss(2600,.55,.2,.5) }, rip() { hiss(1500,.34,.26,.7,'bandpass',0,.2); hiss(4300,.22,.12,.8,'bandpass',.12,.1) },
      cold() { tone(58,41,2.4,.34); for (const f of [1870,1983,2101]) tone(f,f*.94,2.2,.022,'sine',.12); hiss(380,2,.07,.7,'bandpass',.1,1.2) }, hum(k = 1) { tone(82,82,.16,.1*k) }
    }
    return {
      play(k,e) { const a = ready(); if (a && S[k]) try { S[k](e) } catch {} },
      voice(len,o) { const a = ready(); if (a) try { voice(len,o) } catch {} },
      side(x) { try { if (ready() && pan) pan.pan.setTargetAtTime(x,ac.currentTime,.05) } catch {} },
      cut() { live.forEach(x => x.cut()); live = [] }
    }
  })()

  // ================================================================ The alphabet of marks
  const span = e => e.len || (e.n ? (e.n-1)*(e.step || .2)+.14 : e.k === 'glass' ? .35 : e.k === 'cough' ? .5 : e.k === 'ladder' ? .45 : .2)
  const beats = e => e.k === 'voice' ? Array.from({length:Math.max(1,Math.round(e.len/.23))},(_,i) => i*.23) : e.k === 'gap' ? Array.from({length:Math.floor(e.len)},(_,i) => i+1) : e.n ? Array.from({length:e.n},(_,i) => i*(e.step || .2)) : [0]
  const force = {voice:.5,type:.55,glass:1,coin:.8,pearl:.35,tick:.3,paper:.2,cough:.6,thamba:1,ladder:1,gap:0,ask:.3}
  // o: ink colour, look machine|human, a alpha, amp 0..1, to right limit in px, hot(i) 0..1 light on beat i, u size of the pen
  function mark(g,e,x,pps,mid,H,o) {
    const {ink = BRASS,look = 'human',a = 1,amp = 1,to = 1e9,hot = () => 0,u = 1,dots = false} = o, m = look === 'machine'
    if (a < .01 || amp < .02 && e.k !== 'gap') return
    const bar = (bx,h,wd,k = 0,al = 1) => {
      if (bx > to || bx < -30 || h < .5) return
      if (k > .02) { g.fillStyle = rgba(ink,.24*k*a); g.fillRect(bx-wd/2-3.5,mid-h/2-3,wd+7,h+6) }
      g.fillStyle = rgba(k > .02 ? mixc(ink,WHITE,k) : ink,a*al)
      if (m || wd < 2) g.fillRect(bx-wd/2,mid-h/2,wd,h); else { round(g,bx-wd/2,mid-h/2,wd,h,wd/2); g.fill() }
    }
    const step = e.step || .2
    if (e.k === 'voice') {
      const st = (m ? 5.4 : 4.3)*Math.max(.72,u), N = Math.max(2,Math.floor(e.len*pps/st)), now = hot(-1)
      for (let i=0;i<N;i++) {
        const bx = x+(i+.5)*st; if (bx > to) break; if (bx < -10) continue
        const f = i/N, edge = Math.min(1,f*7+.25)*Math.min(1,(1-f)*5+.2), syl = .5+.5*Math.sin(f*e.len*12.5+e.at*5), h = (.3+.55*syl*(.55+.45*rand(e.at,i)))*edge*amp*H
        if (m) { const q = Math.max(2.6,3.6*u), n = Math.max(0,Math.round(h/2/(q+1.1))); g.fillStyle = rgba(ink,a); for (let k=-n;k<=n;k++) g.fillRect(bx-st*.38,mid+k*(q+1.1)-q/2,st*.76,q) }
        else bar(bx,Math.max(2.4,h),Math.max(1.8,2.5*u),now*.5)
      }
    } else if (e.k === 'type') for (let i=0;i<e.n;i++) { const k = hot(i), bx = x+i*step*pps; bar(bx,(.3+.3*k)*amp*H,Math.max(1.7,2.1*u),k); if (bx <= to && bx > -20) { g.fillStyle = rgba(mixc(ink,WHITE,k),a); g.fillRect(bx-2.1*u,mid-(.15+.15*k)*amp*H-4.6*u,4.2*u,2.6*u) } }
    else if (e.k === 'glass') for (let i=0;i<e.n;i++) {
      const bx = x+i*step*pps, k = hot(i); if (bx > to) break
      const room = e.n > 1 ? step*pps*.92 : 24*u; [3,6,10,15,21].forEach((d,j) => { const dx = d*Math.min(1.1*u,i < e.n-1 ? room/22 : 9); bar(bx+dx,[.56,.4,.28,.17,.09][j]*amp*H,1,0,.5-.07*j) })
      bar(bx,.95*amp*H,Math.max(1.5,1.7*u),k)
      if (bx > -10) { const r = 3*u+2*k; g.fillStyle = rgba(WHITE,a*(.5+.5*k)); g.beginPath(); g.moveTo(bx,mid-.475*amp*H-r*1.6); g.lineTo(bx+r*.7,mid-.475*amp*H); g.lineTo(bx,mid-.475*amp*H+r*1.6); g.lineTo(bx-r*.7,mid-.475*amp*H); g.fill() }
      if (k > .02 && bx > -30) for (const s of [1,.6]) { g.strokeStyle = rgba(WHITE,a*k*.5*s); g.lineWidth = 1; g.beginPath(); g.ellipse(bx,mid,(1-k)*H*.72*s+4,(1-k)*H*.4*s+2,0,0,7); g.stroke() }
    }
    else if (e.k === 'coin') for (let i=0;i<e.n;i++) { const k = hot(i); bar(x+i*step*pps,.45*amp*H*(1+.2*k),7*u,k) }
    else if (e.k === 'pearl') for (let i=0;i<e.n;i++) { const bx = x+i*step*pps, k = hot(i); if (bx > to) break; g.fillStyle = rgba(mixc(ink,WHITE,.25+k*.75),a); g.beginPath(); g.arc(bx,mid,(2.3+k)*Math.max(.8,u),0,7); g.fill() }
    else if (e.k === 'tick') for (let i=0;i<e.n;i++) { const k = hot(i); bar(x+i*step*pps,.2*amp*H,Math.max(1.6,2*u),k,.8) }
    else if (e.k === 'ask') { if (x < to && x > -20) { g.fillStyle = rgba(o.ask || BRASS,a); g.font = '700 '+Math.round(clamp(H*.34,12,26))+'px Title,serif'; g.textAlign = 'center'; g.fillText('?',x,mid-H*.17) } }
    else if (e.k === 'gap') { if (dots) for (let s=1;s<=e.len;s++) { const bx = x+s*pps; if (bx > to) break; const k = hot(s-1); g.fillStyle = rgba(mixc(ink,WHITE,.4+.6*k),a); g.beginPath(); g.arc(bx,mid+(o.dotY ?? 0),(2.1+2.4*k)*Math.max(.85,u),0,7); g.fill() } }
    else if (e.k === 'paper') { const N = Math.floor(e.len*pps/2.2); for (let i=0;i<N;i++) bar(x+i*2.2,(.05+.12*rand(e.at,i))*amp*H,1.2,0,.7) }
    else if (e.k === 'cough') { const W = .5*pps; if (x <= to) { g.fillStyle = rgba(ink,a*.85); g.beginPath(); g.moveTo(x,mid); g.bezierCurveTo(x+W*.12,mid-.5*amp*H,x+W*.4,mid-.34*amp*H,Math.min(to,x+W),mid); g.bezierCurveTo(x+W*.4,mid+.34*amp*H,x+W*.12,mid+.5*amp*H,x,mid); g.fill() } }
    else if (e.k === 'thamba') { const W = Math.min(to,x+e.len*pps)-x, k = hot(0); if (W > 0) { if (k > .02) { g.fillStyle = rgba(ink,.25*k*a); g.fillRect(x-5,mid-.4*H*amp-5,W+10,.8*H*amp+10) } g.fillStyle = rgba(mixc(ink,WHITE,k),a); g.fillRect(x,mid-.4*H*amp,W,.8*H*amp) } }
    else if (e.k === 'ladder') { const W = Math.max(9,.44*pps), k = hot(0), s = Math.max(1.6,2.1*u), A = (e.amp || 1)*amp*H; if (k > .02) { g.fillStyle = rgba(ink,.2*k*a); g.fillRect(x-6,mid-A/2-6,W+12,A+12) } for (let i=0;i*s<W;i++) { const f = i*s/W, h = i ? A*Math.exp(-f*3.1)*(.55+.45*rand(i,3)) : A; bar(x+i*s,h,s*.82,k*(1-f*.4)) } }
  }
  // The line itself. A line with somebody on it trembles.
  function wire(g,x1,x2,mid,t,{ink = GREY,a = .5,shake = 1,wide = 1,seed = 0} = {}) {
    g.strokeStyle = rgba(ink,a); g.lineWidth = wide; g.beginPath()
    for (let x=x1;x<=x2;x+=3) { const y = shake ? shake*(Math.sin(x*.31+t*11+seed)+Math.sin(x*.173-t*17.3+seed*2)+.8*Math.sin(x*.83+t*29))*.42*(.65+.35*Math.sin(t*1.9+seed)) : 0; g[x === x1 ? 'moveTo' : 'lineTo'](x,mid+y) }
    g.stroke()
  }
  // A live track that has already been running for T seconds. The pen stands at penX.
  function strand(g,track,T,len,x0,penX,pps,mid,H,o) {
    const from = T-(penX-x0)/pps-1
    for (let k = Math.max(0,Math.floor(from/len)); k*len <= T; k++) for (const e of track) {
      const s = k*len+e.at; if (s > T || s+span(e)+.6 < from) continue
      const at = beats(e), hot = i => { const age = T-s-(i < 0 ? 0 : at[i] ?? 0); if (i < 0) return age < e.len ? .6 : 0; return age < 0 ? 0 : clamp(1-age/(e.k === 'gap' ? .9 : .42)) }
      mark(g,e,penX-(T-s)*pps,pps,mid,H,{...o,to:penX,hot})
    }
  }
  // The same habit, small, on a card.
  const sketch = (cv,shape,o = {}) => {
    const draw = () => { const w = cv.clientWidth, h = cv.clientHeight; if (!w) return requestAnimationFrame(() => cv.isConnected && draw()); const d = Math.min(3,window.devicePixelRatio || 1); cv.width = w*d; cv.height = h*d; const g = cv.getContext('2d'); g.setTransform(d,0,0,d,0,0)
      const a = Math.min(...shape.map(e => e.at)), z = Math.max(...shape.map(e => e.at+span(e)+(e.k === 'glass' ? .3 : 0))), long = Math.max(z-a,1.5), pad = 5, pps = (w-pad*2)/long, x0 = pad+((w-pad*2)-(z-a)*pps)/2, ink = o.ink || [74,48,20]
      g.strokeStyle = rgba(ink,.35); g.lineWidth = 1; g.beginPath(); g.moveTo(2,h/2); g.lineTo(w-2,h/2); g.stroke()
      for (const e of shape) mark(g,e,x0+(e.at-a)*pps,pps,h/2,Math.min(h*.92,w*.95)*(e.k === 'type' ? 1.7 : 1),{ink,ask:ink,look:'human',u:clamp(w/62,.6,1.5)*(e.k === 'type' ? 1.3 : 1),dots:true}) }
    draw()
  }
  const cardOf = (x,t) => { const b = el('span','c13-face'), cv = el('canvas','c13-shape'); b.append(cv,el('b',null,t(x.name))); b.draw = () => sketch(cv,x.shape); return b }
  // On the call the card has no picture: words only, so the ear (or the count) has to do the work.
  const wordsOf = (x,t) => { const b = el('span','c13-face words'); b.append(el('b',null,t(x.name)),el('small',null,t(x.tell))); b.draw = () => {}; return b }
  const local = (e,box) => { const r = box.getBoundingClientRect(); return [e.clientX-r.x,e.clientY-r.y] }
  const pitch = {judge:98,bhave:205,mugdha:245,kadam:112}

  // ================================================================ c13_awaaz
  TAREEKH.play('c13_awaaz',api => api.data.mode === 'aadat' ? learn(api) : court(api))

  // ---- By day: two strips, one habit
  function learn(api) {
    const {frame,data:d,t} = api, L = d.len; frame.classList.add('c13-mid','c13-play')
    let ri = api.part.round || 0, phase = 'in', at = 0, hit = null, head = null, touched = ri > 0, auto = false, over = false, prev = null, shakes = [], flash = new Map()
    const wait = (fn,ms) => api.later(fn,auto ? ms*.2 : ms), since = () => (performance.now()-at)/1000, go = p => { phase = p; at = performance.now() }
    let geo = null
    const pic = board(frame,(g,w,h,now,dt) => paint(g,w,h,now,dt),50)
    const top = el('div','c13-top'), name = el('b'), got = el('div','c13-got'); top.append(name,got)
    const labels = [el('small','c13-lab a'),el('small','c13-lab b')], cap = el('div','c13-cap'); frame.append(top,...labels,cap)
    const slots = d.rounds.map((r,i) => { const s = el('span','c13-slot'), cv = el('canvas','c13-shape'); s.append(cv); got.append(s); s.fill = () => { s.classList.add('on'); sketch(cv,shapeOf(r)) }; return s })
    const shapeOf = r => d.keep[r.who]?.shape || r.a.filter(e => r.ok.includes(e.k)).map(e => ({...e,at:.2}))
    const right = (r,e) => r.ok.includes(e.k) && (e.k !== 'gap' || e.len >= (r.min || 0))
    const group = (list,e) => { if (e.k !== 'type') return [e]; const i = list.indexOf(e), a = e.n > 1 ? i : i-1; return [list[a],list[a+1]].filter(Boolean) }
    const say = x => { cap.textContent = x || ''; cap.classList.toggle('on',!!x) }
    const show = () => { const r = d.rounds[ri]; name.textContent = t(r.name); name.classList.remove('pop'); void name.offsetWidth; name.classList.add('pop'); frame.classList.remove('turning'); labels[0].textContent = t(r.now); labels[1].textContent = t(r.old); hit = null; head = null; say(''); go('in'); if (!api.fast) Snd.play('paper',.3); if (auto) wait(() => answer(),700) }
    const layout = (w,h) => { const y0 = 40, capH = clamp(h*.13,38,58), hs = (h-y0-capH-16)/2; geo = {w,h,x0:12,pps:(w-24)/L,hs,y:[y0,y0+hs+capH],capY:y0+hs+capH/2}; cap.style.top = geo.capY+'px'; labels.forEach((n,i) => { n.style.top = geo.y[i]+5+'px' }) }
    const X = s => geo.x0+s*geo.pps
    function paint(g,w,h,now,dt) {
      if (!geo || geo.w !== w || geo.h !== h) layout(w,h)
      const r = d.rounds[ri], T = since(), slide = phase === 'in' ? (1-ease(T/.32))*w*.5 : phase === 'out' ? ease(T/.28)*-w : 0, sweep = phase === 'in' ? smooth(T/.95)*L : 1e9
      if (phase === 'in' && T > 1) go('play')
      g.fillStyle = '#090b0c'; g.fillRect(0,0,w,h)
      ;[r.a,r.b].forEach((list,s) => {
        const y = geo.y[s], hs = geo.hs, mid = y+hs*.56, H = hs*.7, x = slide, ink = s ? [214,190,150] : BRASS
        const wash = g.createLinearGradient(0,y,0,y+hs); wash.addColorStop(0,s ? '#231a10' : '#12211f'); wash.addColorStop(1,s ? '#17110a' : '#0c1615'); g.fillStyle = wash; round(g,5+x,y,w-10,hs,8); g.fill(); g.strokeStyle = s ? '#5a452a' : '#2f4d48'; g.lineWidth = 1; g.stroke()
        g.fillStyle = 'rgba(255,240,210,.16)'; for (let i=1;i<L;i++) g.fillRect(X(i)+x,y+hs-(i%4 ? 5 : 9),1,i%4 ? 3 : 7)
        wire(g,8+x,w-8+x,mid,now,{ink,a:.42,shake:.6,seed:s})
        for (const e of list) {
          const on = hit && hit.marks[s].includes(e), sh = shakes.find(q => q.e === e), k = sh ? 1-(now-sh.t)/.45 : 0, dx = k > 0 ? Math.sin(now*70)*5*k : 0
          const a = hit && !on ? lerp(1,.16,ease(T/.25)) : 1, light = i => on ? glow(e,i,hit.marks[s]) : flash.get(e)?.[Math.max(0,i)] ? clamp(1-(now-flash.get(e)[Math.max(0,i)])/.45) : 0
          if (e.at <= sweep) mark(g,e,X(e.at)+x+dx,geo.pps,mid,H,{ink:k > 0 ? RED : on ? mixc(ink,WHITE,.35) : ink,a,amp:phase === 'in' ? ease((sweep-e.at)/1.6) : 1,hot:light,u:clamp(hs/130,.72,1.15),dots:true,to:X(Math.min(sweep,99))+x})
        }
        if (phase === 'in') { const hx = X(sweep)+x; g.fillStyle = rgba(BRASS,.8); g.fillRect(hx,y+2,1.6,hs-4) }
        if (head && head.s === s && phase === 'play') { const hx = X(head.at); const gl = g.createLinearGradient(hx-26,0,hx+26,0); gl.addColorStop(0,rgba(BRASS,0)); gl.addColorStop(.5,rgba(BRASS,.2)); gl.addColorStop(1,rgba(BRASS,0)); g.fillStyle = gl; g.fillRect(hx-26,y+1,52,hs-2); g.fillStyle = rgba(WHITE,.95); g.fillRect(hx-1,y+1,2,hs-2); g.beginPath(); g.arc(hx,y+4,5,0,7); g.fill() }
      })
      // A fingertip shows what to do, until a real one arrives
      if (!touched && phase === 'play' && !hit) { const k = (now%2.6)/2.6, x = lerp(w*.12,w*.62,smooth(k*1.25)), y = geo.y[0]+geo.hs*.56, a = k > .82 ? (1-k)/.18 : Math.min(1,k*8); g.strokeStyle = rgba(WHITE,.8*a); g.lineWidth = 2; g.beginPath(); g.arc(x,y,15,0,7); g.stroke(); g.fillStyle = rgba(WHITE,.2*a); g.fill(); g.fillStyle = rgba(WHITE,.5*a); g.fillRect(x-.7,geo.y[0]+4,1.4,geo.hs-8) }
      if (hit) { // the thread between the two
        const c = [0,1].map(s => { const m = hit.marks[s]; return X((m[0].at+m.at(-1).at+span(m.at(-1)))/2) }), y1 = geo.y[0]+geo.hs*.9, y2 = geo.y[1]+geo.hs*.2, k = ease(T/.3), bend = (geo.capY-y1)
        g.strokeStyle = rgba(BRASS,.95); g.lineWidth = 2; g.setLineDash([1000]); g.lineDashOffset = 1000*(1-k); g.beginPath(); g.moveTo(c[0],y1); g.bezierCurveTo(c[0],y1+bend,c[1],y2-bend,c[1],y2); g.stroke(); g.setLineDash([])
        ;[0,1].forEach(s => { const m = hit.marks[s], a = X(m[0].at)-9, b = X(m.at(-1).at+span(m.at(-1)))+9, y = geo.y[s]+geo.hs*.17; g.strokeStyle = rgba(WHITE,.75*k); g.lineWidth = 1.4; g.setLineDash([5,4]); g.lineDashOffset = -now*18; g.strokeRect(a,y,b-a,geo.hs*.78); g.setLineDash([]) })
      }
    }
    // After a right answer both strips play the habit once, in step. That is the lesson.
    const tempo = {gap:.13,type:.12,glass:.36,thamba:.4}
    const run = m => { const list = []; m.forEach((e,j) => beats(e).forEach((_,i) => list.push([e,i,e.k === 'type' && j ? 7*tempo.type+.34 : i*(tempo[e.k] || .2)]))); return list }
    const glow = (e,i,m) => { const q = run(m).find(z => z[0] === e && z[1] === Math.max(0,i)); if (!q) return .25; const age = since()-.35-q[2]; return age < 0 ? .1 : Math.max(.3,1-age/.5) }
    function answer() { const r = d.rounds[ri], e = r.a.find(x => right(r,x)); choose(0,e) }
    function choose(s,e) {
      if (phase !== 'play' && !(auto || api.fast) || hit || over) return
      const r = d.rounds[ri], list = [r.a,r.b][s]
      if (!right(r,e)) {
        const both = [r.a,r.b][1-s].some(x => x.k === e.k); shakes = [{e,t:performance.now()/1000}]
        return api.miss(e.k === 'voice' && both && d.talk ? r.who === 'kadam' ? r.no : d.talk : r.no)
      }
      const other = [r.a,r.b][1-s].find(x => right(r,x) && (x.k !== 'type' || x.n > 1)), marks = []; marks[s] = group(list,e); marks[1-s] = group([r.a,r.b][1-s],other)
      hit = {marks}; go('hit'); touched = true; api.sound('latch'); api.buzz(20); api.say(r.yes)
      const line = run(marks[0]), end = line.at(-1)[2]
      for (const [x,i,z] of line) wait(() => { say(x.k === 'thamba' ? t(x.t) : String(x.k === 'type' && x.n === 1 ? 1 : i+1)); if (x.k === 'gap') Snd.play('pearl'); else Snd.play(x.k,x); api.buzz(8) },350+z*1000)
      wait(cut,350+end*1000+520)
    }
    function cut() { // the habit leaves the strips and becomes a card
      if (!hit) return
      const m = hit.marks[0], a = X(m[0].at), slot = slots[ri], r = d.rounds[ri], c = el('span','c13-cut'), cv = el('canvas','c13-shape'); c.append(cv); frame.append(c)
      const F = frame.getBoundingClientRect(), S = slot.getBoundingClientRect(), W = Math.max(64,(m.at(-1).at+span(m.at(-1))-m[0].at)*geo.pps+18), H = geo.hs*.62; Object.assign(c.style,{width:W+'px',height:H+'px',left:clamp(a-9,6,geo.w-W-6)+'px',top:geo.y[0]+geo.hs*.22+'px'}); sketch(cv,shapeOf(r))
      const dx = S.x-F.x-parseFloat(c.style.left), dy = S.y-F.y-parseFloat(c.style.top), ms = api.fast || auto ? 1 : 460; Snd.play('paper',.25); say(''); frame.classList.add('turning'); go('out')
      const an = c.animate([{transform:'none'},{transform:'translate('+dx*.25+'px,-16px) rotate(-5deg) scale(1.06)',offset:.35},{transform:'translate('+dx+'px,'+dy+'px) scale('+S.width/W+','+S.height/H+')'}],{duration:ms,easing:'cubic-bezier(.5,0,.3,1)',fill:'forwards'})
      let done = false; const land = () => { if (done) return; done = true; c.remove(); slot.fill(); api.sound('click') }; an.onfinish = land; wait(land,ms+80)
      ri++; api.save({round:ri}); hit = null; if (ri < d.rounds.length) wait(show,300); else { ri = d.rounds.length-1; wait(fan,480) }
    }
    function fan() { // five cards for tonight
      if (over) return; over = true; frame.classList.add('fanned'); say(''); api.say(d.done); const box = el('div','c13-fan'), list = Object.values(d.keep); frame.append(box)
      list.forEach((x,i) => { const c = cardOf(x,t); c.classList.add('big'); c.append(el('small',null,t(x.tell))); c.style.setProperty('--i',i-(list.length-1)/2); c.style.setProperty('--d',Math.abs(i-(list.length-1)/2)); if (api.fast) c.style.animation = 'none'; else c.style.animationDelay = i*.11+'s'; box.append(c); c.draw(); if (!api.fast) wait(() => Snd.play('paper',.2),i*110) })
      wait(() => api.win(),2100)
    }
    // ---- the thumb
    const find = (s,x) => {
      const list = [d.rounds[ri].a,d.rounds[ri].b][s], box = e => [X(e.at),X(e.at+span(e))]
      const near = list.filter(e => e.k !== 'gap').map(e => { const [a,b] = box(e); return [e,x < a ? a-x : x > b ? x-b : 0] }).sort((p,q) => p[1]-q[1])[0], gap = list.find(e => e.k === 'gap' && x > box(e)[0] && x < box(e)[1])
      if (near && near[1] <= (gap ? 5 : 22)) return near[0].k === 'ask' && gap ? gap : near[0].k === 'ask' ? list.find(e => e.k === 'gap') : near[0]
      return gap || null
    }
    let down = null
    const pad = el('button','c13-pad'); pad.type = 'button'; pad.setAttribute('aria-label',t(api.scene.goal)); frame.append(pad)
    const side = y => y < geo.capY ? 0 : 1
    const scrub = (s,x) => {
      const list = [d.rounds[ri].a,d.rounds[ri].b][s], was = head && head.s === s ? head.at : null, now = clamp((x-geo.x0)/geo.pps,0,L); head = {s,at:now}
      const e = list.find(q => now >= q.at-.06 && now <= q.at+span(q)+.12 && q.k !== 'gap') || list.find(q => q.k === 'gap' && now >= q.at && now <= q.at+q.len)
      if (e && e !== prev && e.k === 'voice') Snd.voice(Math.min(.7,e.len),{f0:pitch[d.rounds[ri].who],seed:e.at+3})
      if (was != null && was !== now) for (const q of list) beats(q).forEach((z,i) => { const u = q.at+z; if ((u > was) !== (u > now)) { const f = flash.get(q) || []; f[i] = performance.now()/1000; flash.set(q,f); if (q.k !== 'voice') { if (q.k === 'gap') Snd.play('pearl'); else if (q.k !== 'ask') Snd.play(q.k,q); api.buzz(6) } } })
      prev = e; say(e ? t(e.t) || t(d.words?.[e.k === 'type' && e.n === 1 ? 'type1' : e.k]) || '' : '')
    }
    pad.onpointerdown = e => { if (hit || over || !geo) return; pad.setPointerCapture(e.pointerId); const [x,y] = local(e,frame); down = {x,y,s:side(y),t:performance.now(),moved:false}; touched = true; api.say(null); scrub(down.s,x) }
    pad.onpointermove = e => { if (!down || hit || over) return; const [x,y] = local(e,frame); if (Math.abs(x-down.x) > 9) down.moved = true; if (down.moved) scrub(down.s = side(y),x) }
    pad.onpointerup = e => { if (!down) return; const q = down; down = null; if (q.moved || hit || over) return; const f = find(q.s,q.x); if (f) choose(q.s,f); else api.sound('tick') }
    pad.onpointercancel = () => { down = null }
    let key = -1; pad.onkeydown = e => { const list = d.rounds[ri].a; if (e.key === 'ArrowRight' || e.key === 'ArrowLeft') { key = (key+(e.key === 'ArrowRight' ? 1 : -1)+list.length)%list.length; scrub(0,X(list[key].at+.05)); e.preventDefault() } else if (e.key === 'Enter' && list[key]) { e.preventDefault(); e.stopPropagation(); choose(0,list[key]) } }
    slots.forEach((s,i) => { if (i < ri) s.fill() })
    if (ri >= d.rounds.length) { ri = d.rounds.length-1; if (!api.part.solved) wait(fan,200); else fan() } else show()
    pic.first()
    return {solve() { if (over || auto) return; auto = true; if (!geo) geo = {w:frame.clientWidth,h:frame.clientHeight,x0:12,pps:1,hs:9,y:[0,0],capY:9}; phase = 'play'; answer() },stop() { pic.stop(); Snd.cut() }}
  }

  // ---- By night: four lines, five cards, no names
  function court(api) {
    const {frame,data:d,t} = api, L = d.len; frame.classList.add('c13-big','c13-play','c13-court')
    const saved = api.part.named || {}, rows = d.lines.map(x => { const who = x.named || saved[x.n]; return {...x,track:x.track || [],who,y:0,h:0,amp:x.wait ? 0 : 1,dim:x.wait ? .4 : 1,level:0,mask:who ? 0 : 1,wipe:null,flat:0,hiss:0,push:0} })
    let T = 7.2, solo = null, latch = null, sel = null, quiet = 0, over = false, bits = [], first = true
    const now = () => performance.now()/1000, left = () => rows.filter(r => r.answer && !r.who), done = () => rows.some(r => r.answer) && !left().length
    const pic = board(frame,(g,w,h,x,dt) => paint(g,w,h,x,dt),50)
    const cap = el('div','c13-cap line'), tell = el('div','c13-tell'), hand = el('div','c13-hand')
    const title = r => r.who ? t(d.cards[r.who].name) : 'Line '+r.n
    rows.forEach((r,i) => {
      const b = r.b = el('button','c13-row'+(r.wait ? ' wait' : '')+(r.who ? ' named' : '')), av = el('span','c13-av'), nm = r.nm = el('span','c13-nm',title(r)); b.type = 'button'; r.f1 = el('b',null,String(r.n)); r.f2 = el('b',null,r.who ? t(d.cards[r.who].name)[0] : ''); av.append(r.f1,r.f2); b.append(av,nm); b.disabled = !!r.wait; frame.append(b)
      let t0 = 0
      b.onpointerdown = e => { if (over) return; b.setPointerCapture(e.pointerId); t0 = performance.now(); if (!sel) listen(i) }
      b.onpointermove = e => { if (over || sel || !t0) return; const k = rowAt(local(e,frame)[1]); if (k != null && k !== solo && !rows[k].wait) listen(k) }
      b.onpointerup = () => { const quick = performance.now()-t0 < 330; t0 = 0; if (over) return; if (sel) { const id = sel; choose(null); return place(id,i) } if (quick && solo === i && latch !== i) latch = i; else { latch = null; listen(null) } }
      b.onpointercancel = () => { t0 = 0; latch = null; listen(null) }
      b.onclick = e => { if (e.detail || over) return; if (sel) { const id = sel; choose(null); place(id,i) } else { latch = latch === i ? null : i; listen(latch) } }
      b.oncontextmenu = e => e.preventDefault()
    })
    frame.append(cap,tell,hand)
    // ---- cards
    const cards = Object.entries(d.cards).map(([id,x],i) => {
      const b = el('button','c13-card'); b.type = 'button'; const f = wordsOf(x,t); b.append(f); b.style.setProperty('--r',(i-2)*1.1+'deg'); b.setAttribute('aria-label',t(x.name)+'. '+t(x.tell)); hand.append(b); f.draw(); b.id_ = id
      let from = null, fly = null, vx = 0, px = 0
      const spent = () => b.classList.contains('spent')
      b.onpointerdown = e => { if (over || spent()) return; b.setPointerCapture(e.pointerId); from = local(e,frame); px = from[0]; api.sound('click'); tell.textContent = t(x.tell) }
      b.onpointermove = e => {
        if (!from) return; const [mx,my] = local(e,frame)
        if (!fly) { if (Math.hypot(mx-from[0],my-from[1]) < 7) return; choose(null); fly = lift(b,x); b.classList.add('gone') }
        vx = lerp(vx,mx-px,.3); px = mx; fly.style.transform = 'translate('+clamp(mx-fly.w/2,2,frame.clientWidth-fly.w-2)+'px,'+clamp(my-fly.h*.6,3,frame.clientHeight-fly.h-3)+'px) rotate('+clamp(vx*1.7,-18,18)+'deg) scale(1.08)'
        const k = rowAt(my); rows.forEach((r,j) => r.b.classList.toggle('aim',j === k && !r.wait && !r.who)); fly.over = k
      }
      b.onpointerup = e => { if (!from) return; from = null; rows.forEach(r => r.b.classList.remove('aim')); if (!fly) return choose(sel === id ? null : id); const f = fly, k = f.over; fly = null; if (k != null && !rows[k].wait && !rows[k].who) place(id,k,f); else back(f) }
      b.onpointercancel = () => { from = null; if (fly) back(fly); fly = null }
      b.onclick = e => { if (!e.detail && !over && !spent()) { choose(sel === id ? null : id) } }
      return b
    })
    const cardEl = id => cards.find(b => b.id_ === id)
    const lift = (b,x) => { const f = wordsOf(x,t), r = b.getBoundingClientRect(), F = frame.getBoundingClientRect(); f.classList.add('c13-fly'); f.w = r.width; f.h = r.height; f.home = [r.x-F.x,r.y-F.y]; f.src = b; Object.assign(f.style,{width:r.width+'px',height:r.height+'px',transform:'translate('+f.home[0]+'px,'+f.home[1]+'px)'}); frame.append(f); f.draw(); return f }
    const back = f => { const b = f.src, a = f.animate([{transform:f.style.transform},{transform:'translate('+f.home[0]+'px,'+f.home[1]+'px)'}],{duration:api.fast ? 1 : 240,easing:'cubic-bezier(.3,1.3,.5,1)'}); const end = () => { f.remove(); b.classList.remove('gone') }; a.onfinish = end; setTimeout(end,300) }
    const choose = id => { sel = id; cards.forEach(b => b.setAttribute('aria-pressed',String(b.id_ === id))); frame.classList.toggle('picking',!!id); tell.textContent = id ? t(d.cards[id].tell) : ''; if (id) { latch = null; listen(null); api.sound('click') } }
    const spend = () => { const used = rows.map(r => r.who).filter(Boolean); cards.forEach(b => { const x = used.includes(b.id_); b.classList.toggle('spent',x); b.disabled = x }) }
    spend(); if (done() && !api.part.solved) api.later(() => api.win(),900)
    // ---- listening
    function listen(i) { if (solo === i) return; solo = i; Snd.side(i == null ? 0 : [0,-.85,0,.85,0][rows[i].n] || 0); const cue = i == null ? null : rows[i].cue; if (cue != null) { const z = T%L; T += (cue-z+L)%L } // the line starts at its first habit, so nobody waits for the loop
      first = false; Snd.cut(); frame.classList.toggle('solo',i != null); if (i != null) { api.say(null); api.sound('tick'); api.buzz(10) } cap.textContent = ''; cap.classList.remove('on') }
    const rowAt = y => { const k = rows.findIndex(r => y >= r.y && y < r.y+r.h); return k < 0 ? null : k }
    const heard = (r,e,i) => { // one beat passes the pen
      r.level = Math.max(r.level,force[e.k] || .4); if (rows[solo] !== r) return
      const who = r.who, human = !!who
      if (e.k === 'voice') { if (!i) Snd.voice(e.len,{human,f0:pitch[who] || 150,seed:e.at+r.n}) } else if (e.k === 'gap') { api.buzz(7) } else if (e.k !== 'ask') Snd.play(e.k,e)
      if (e.k !== 'gap' && e.k !== 'voice') api.buzz(e.k === 'glass' ? 16 : 6)
      if (e.k === 'gap' || !e.t && ['type','coin'].includes(e.k)) { cap.textContent = String(i+1); cap.classList.add('on','num'); clearTimeout(cap.off); cap.off = setTimeout(() => cap.classList.remove('on','num'),1100) }
      if (!i && e.t) { cap.classList.remove('num'); cap.textContent = t(e.t); cap.classList.add('on'); clearTimeout(cap.off); cap.off = setTimeout(() => cap.classList.remove('on'),Math.max(1500,(e.len || 1)*1000+500)) }
    }
    // ---- the mask
    // Two lines at once: nothing is confirmed until every line has a card, and a wrong set says only “not yet”.
    function set(id,i,fly) {
      const r = rows[i], open = left(); r.guess = id; if (fly) back(fly); choose(null); api.sound('click'); r.nm.textContent = title(r)+' · '+t(d.cards[id].name)+'?'; if (open.some(q => !q.guess)) return api.say(d.other)
      const ok = open.every(q => q.guess === q.answer); if (ok) return open.forEach((q,k) => api.later(() => place(q.answer,rows.indexOf(q),null,true),api.fast ? k*20 : 300+k*1700))
      open.forEach(q => { q.guess = null; q.hiss = now()+.6; api.later(() => { if (!q.who) q.nm.textContent = title(q) },900) }); Snd.play('hiss'); const paid = d.cost && api.flags[d.cost]; if (d.cost && !paid) api.set(d.cost); api.miss(d.toll && !paid ? d.notyet.map((x,k) => x+'\n'+d.toll[k]) : d.notyet)
    }
    function place(id,i,fly,sure) {
      const r = rows[i]; if (over || !r || r.wait || r.who) { if (fly) back(fly); return }
      if (d.together && r.answer && !sure) return set(id,i,fly)
      if (r.answer !== id) {
        r.hiss = now()+.6; Snd.play('hiss'); if (fly) back(fly); tell.textContent = ''
        if (!r.answer) { api.sound('tick'); api.buzz(20); return api.say(d.empty) } // an empty line is not a wrong name: it costs nothing
        const why = r.wrong?.[id] || Object.values(r.wrong || {})[0], paid = d.cost && api.flags[d.cost]; stamp(r,t(d.bad),'bad'); if (d.cost && !paid) api.set(d.cost)
        return api.miss(d.toll && !paid ? why.map((x,k) => x+'\n'+d.toll[k]) : why)
      }
      r.who = id; api.save({named:Object.fromEntries(rows.filter(x => x.who && !x.named).map(x => [x.n,x.who]))})
      latch = null; listen(null); choose(null); if (fly) { const b = fly.src; fly.animate([{transform:fly.style.transform,opacity:1},{transform:'translate('+frame.clientWidth*.42+'px,'+(r.y+r.h/2-fly.h/2)+'px) rotate(0deg) scale(.86)',opacity:0}],{duration:api.fast ? 1 : 260,easing:'ease-in',fill:'forwards'}); setTimeout(() => { fly.remove(); b.classList.remove('gone') },api.fast ? 1 : 270) }
      const s = now(); r.flat = s+.42; quiet = s+2.3; rows.forEach(q => { q.old = q.wipe != null }); r.old = false; r.wipe = 0; r.from = s+.42; r.said = false; tell.textContent = ''; api.sound('latch'); api.buzz(30); spend(); api.say(r.yes)
      api.later(() => { r.f2.textContent = t(d.cards[id].name)[0]; r.b.classList.add('named'); r.nm.textContent = title(r); stamp(r,t(d.cards[id].name)) },900)
      if (done()) { api.later(() => { over = true; frame.classList.add('over') },1250); api.later(() => { frame.classList.add('over'); api.win() },2700) }
    }
    const stamp = (r,name,cls = '') => { const s = el('div','c13-stamp '+cls,name); s.style.top = r.y+r.h/2+'px'; frame.append(s); Snd.play('stamp'); api.buzz([18,26,40]); frame.animate?.([{transform:'none'},{transform:'translate(0,3px)'},{transform:'translate(0,-2px)'},{transform:'none'}],{duration:200}); setTimeout(() => s.classList.add('gone'),1050); setTimeout(() => s.remove(),1500) }
    // ---- the picture
    let geo = null
    function paint(g,w,h,x,dt) {
      if (!geo || geo.w !== w || geo.h !== h) { const hh = Math.round(clamp(h*.235,76,128)); geo = {w,h,hand:hh,top:6,floor:h-hh-14-29,x0:clamp(w*.17,58,96),pen:w*.915}; geo.pps = (geo.pen-geo.x0)/8.3; hand.style.height = hh+'px'; tell.style.bottom = hh+23+'px' }
      const was = T; T += dt; if (over || api.part.solved) geo.floor = lerp(geo.floor,h-22,1-Math.pow(.02,dt)); const s = now(), calm = quiet > s, full = geo.floor-geo.top, weights = rows.map((r,i) => calm ? r.wipe != null && !r.old ? 2.7 : .7 : solo == null ? done() && !r.track.length ? 1.35 : 1 : i === solo ? 2.5 : .72), sum = weights.reduce((a,b) => a+b,0)
      const back = g.createLinearGradient(0,0,0,h); back.addColorStop(0,'#07090a'); back.addColorStop(.75,'#050606'); back.addColorStop(1,'#120d08'); g.fillStyle = back; g.fillRect(0,0,w,h)
      let y = geo.top; rows.forEach((r,i) => { const th = full*weights[i]/sum; r.h = r.h ? lerp(r.h,th,1-Math.pow(.0006,dt)) : th }); const k = full/rows.reduce((a,r) => a+r.h,0)
      rows.forEach((r,i) => {
        r.h *= k; r.y = y; y += r.h; r.b.style.transform = 'translateY('+r.y.toFixed(1)+'px)'; r.b.style.height = r.h.toFixed(1)+'px'
        const on = solo === i, mine = r.wipe != null && s < quiet, shy = on && !r.track.length, mid = r.y+r.h*(on ? .44 : .5), H = r.h*(on ? .72 : .8), {x0,pen,pps} = geo
        const wantAmp = r.wait || s < r.flat || calm && !mine ? 0 : 1, wantDim = r.wait ? .34 : mine ? 1 : calm ? .3 : solo == null ? 1 : on ? 1 : .24
        r.amp = lerp(r.amp,wantAmp,1-Math.pow(wantAmp ? .004 : .00001,dt)); r.dim = lerp(r.dim,wantDim,1-Math.pow(.002,dt)); r.level *= Math.pow(.02,dt)
        // light behind the row, in the rhythm of the line
        const lit = r.level*r.amp*(on ? .34 : .2)*r.dim; if (lit > .01) { const c = r.mask < .5 ? BRASS : GREY, gl = g.createRadialGradient(pen,mid,2,pen,mid,w*.6); gl.addColorStop(0,rgba(c,lit)); gl.addColorStop(1,rgba(c,0)); g.fillStyle = gl; g.fillRect(0,r.y,w,r.h) }
        g.fillStyle = 'rgba(255,240,215,.06)'; if (i) g.fillRect(12,r.y,w-24,1)
        if (r.wait) { wire(g,x0,pen,mid,x,{a:.16,shake:.4,seed:i}); return chain(g,(x0+pen)/2,mid,Math.min(r.h*.34,17),x+i) }
        const still = shy || s < r.flat, alive = r.track.length ? .7 : done() ? 2.1 : 1.35
        wire(g,x0,pen,mid,x,{ink:mixc(BRASS,GREY,r.mask),a:(r.track.length ? .4 : .75)*r.dim,shake:still ? 0 : alive,seed:i*3,wide:r.track.length ? 1 : 1.4})
        const draw = (look,ink) => strand(g,r.track,T,L,x0,pen,pps,mid,H,{look,ink,a:r.dim,amp:r.amp,u:clamp(r.h/72,.72,1.5),dots:on,dotY:H*.5+9})
        if (r.wipe != null && s >= r.from && r.mask > 0) { // the mask comes off, left to right
          r.wipe = clamp((s-r.from)/.7); const edge = lerp(x0-6,pen+6,smooth(r.wipe)); if (!r.said) { r.said = true; Snd.play('rip'); if (id0(r) !== 'mugdha') Snd.voice(1,{f0:pitch[r.who],peel:true,seed:r.n+11,vol:.7}) }
          g.save(); g.beginPath(); g.rect(0,r.y-20,edge,r.h+40); g.clip(); draw('human',BRASS); g.restore(); g.save(); g.beginPath(); g.rect(edge,r.y-20,w,r.h+40); g.clip(); draw('machine',GREY); g.restore()
          blob(g,edge,mid,26,r.h*.62,WHITE,.5); blob(g,edge,mid,5,r.h*.5,WHITE,.9)
          if (r.wipe < 1) for (let q=0;q<Math.ceil(dt*260);q++) bits.push({x:edge+Math.random()*7,y:mid+(Math.random()-.5)*H*.85,vx:20+Math.random()*90,vy:-90*Math.random(),s:3+Math.random()*4,r:Math.random()*3,t:s}); else r.mask = 0
        } else draw(r.mask > .5 ? 'machine' : 'human',mixc(BRASS,GREY,r.mask))
        { const q = g.createLinearGradient(x0-26,0,x0+16,0); q.addColorStop(0,'rgba(6,8,9,1)'); q.addColorStop(.55,'rgba(6,8,9,.86)'); q.addColorStop(1,'rgba(6,8,9,0)'); g.fillStyle = q; g.fillRect(0,r.y+1,x0+16,r.h-2) }
        // seconds, to count by
        if (on) { const by = mid+H*.5+9; for (let q=Math.ceil(T-(pen-x0)/pps);q<=T;q++) { g.fillStyle = rgba(WHITE,.2); g.beginPath(); g.arc(pen-(T-q)*pps,by,1.1,0,7); g.fill() } }
        if (r.hiss > s) { const a = (r.hiss-s)/.6; g.fillStyle = rgba(RED,.75*a); for (let q=x0;q<pen;q+=3) { const z = Math.random()*H*.8*a; g.fillRect(q,mid-z/2,1.6,z) } }
        // the pen
        const pc = r.mask < .5 ? BRASS : GREY, pr = 2.4+r.level*3.4*r.amp; g.fillStyle = rgba(pc,.9*r.dim); g.beginPath(); g.arc(pen,mid,pr,0,7); g.fill(); g.fillStyle = rgba(pc,.12*r.dim); g.beginPath(); g.arc(pen,mid,pr*3.4,0,7); g.fill()
        if (!r.wait && !(calm && !mine)) for (const e of r.track) beats(e).forEach((z,q) => { const u = e.at+z, n = Math.floor((T-u)/L); if (n >= 0 && n*L+u > was && n*L+u <= T) heard(r,e,q) })
        if (on) { cap.style.top = r.y+r.h-4+'px' }
      })
      // pieces of the mask fall
      bits = bits.filter(b => s-b.t < .8); for (const b of bits) { b.vy += 620*dt; b.x += b.vx*dt; b.y += b.vy*dt; b.r += dt*5; g.save(); g.translate(b.x,b.y); g.rotate(b.r); g.fillStyle = rgba(GREY,1-(s-b.t)/.8); g.fillRect(-b.s/2,-b.s/2,b.s,b.s); g.restore() }
      // before the first touch a ring breathes on the line that needs you
      if (first && !api.part.named && !sel) { const r = rows.find(q => q.answer && !q.who); if (r) { const z = (x%1.8)/1.8; g.strokeStyle = rgba(WHITE,.55*(1-z)); g.lineWidth = 2; g.beginPath(); g.arc(w*.52,r.y+r.h/2,10+z*20,0,7); g.stroke(); g.fillStyle = rgba(WHITE,.16*(1-z)+.06); g.beginPath(); g.arc(w*.52,r.y+r.h/2,11,0,7); g.fill() } }
    }
    const id0 = r => r.who
    pic.first()
    return {
      solve() { for (const r of left()) { const id = r.answer; choose(id); choose(null); place(id,rows.indexOf(r)) } if (done() && !over && !rows.some(r => r.wipe != null)) api.win() },
      stop() { pic.stop(); Snd.cut(); clearTimeout(cap.off) }
    }
  }
  // Someone is waiting behind a door chain
  function chain(g,x,y,r,t) { g.save(); g.translate(x,y); g.lineWidth = 2; g.strokeStyle = 'rgba(190,175,150,.55)'; const n = 7, w = r*1.05; for (let i=0;i<n;i++) { const k = i-(n-1)/2, sag = (1-(k*k)/((n/2)*(n/2)))*r*.55+Math.sin(t*1.4+i)*.6; g.beginPath(); g.ellipse(k*w*.86,sag-r*.2,w*.56,i%2 ? r*.12 : r*.32,k*-.09,0,7); g.stroke() } g.fillStyle = 'rgba(190,175,150,.5)'; for (const s of [-1,1]) { round(g,s*w*n*.47-4,-r*.75,8,r*1.3,2); g.fill() } g.restore() }

  // ================================================================ c13_milaan
  // Pull the ladder's sound along the night until it is the same sound.
  TAREEKH.play('c13_milaan',api => {
    const {frame,data:d,t,flags} = api, L = d.len, open = !!flags.c13_khuli; frame.classList.add('c13-big','c13-play','c13-milaan')
    const rows = d.rows.map(r => ({...r,track:open && r.open ? [...r.track,...r.open] : r.track,shake:0,heat:0})), okRow = rows.find(r => r.id === d.ok), widest = Math.max(...d.sample.map(e => e.at+span(e)))
    let at = api.part.at ?? d.start, shown = at, over = false, won = 0, geo = null, down = null, near = 0, sweep = null, buzzed = false
    const now = () => performance.now()/1000, fit = () => Math.abs(at-d.at) <= d.snap
    const pic = board(frame,(g,w,h,x,dt,fresh,dpr) => paint(g,w,h,x,dt,fresh,dpr),50)
    const pad = el('button','c13-pad'); pad.type = 'button'; pad.setAttribute('aria-label',t(d.label)); const names = rows.map(r => { const n = el('span','c13-tag',t(r.name)); return n }), tag = el('span','c13-tag red',t(d.label)), clock = d.ticks.map(([s,x]) => { const n = el('small','c13-sec',x); n.s = s; return n })
    const nudge = [-1,1].map(s => { const b = el('button','c13-nudge '+(s < 0 ? 'l' : 'r')); b.type = 'button'; b.setAttribute('aria-label',s < 0 ? '-' : '+'); b.append(TK.icon(s < 0 ? 'left' : 'right')); let rep; const go = () => { if (!over) { at = clamp(at+s*.25,0,L-widest); feel(); api.sound('tick') } }, end = () => { clearInterval(rep); rep = null; if (!over) settle() }; b.onpointerdown = e => { b.setPointerCapture(e.pointerId); go(); rep = setInterval(go,130) }; b.onpointerup = b.onpointercancel = () => { if (rep) end() }; b.onclick = e => { if (!e.detail) { go(); settle() } }; return b })
    frame.append(...names,...clock,tag,pad,...nudge)
    const X = s => geo.x0+s*geo.pps
    function layout(w,h) { const foot = clamp(h*.19,62,92), top = 24, x0 = 8, rh = (h-top-foot-16)/rows.length; geo = {w,h,x0,pps:(w-16)/L,top,rh,foot,fy:h-foot-12}; rows.forEach((r,i) => { r.y = top+i*rh; names[i].style.top = r.y+3+'px' }); clock.forEach(n => { n.style.left = X(n.s)+'px' }); tag.style.top = geo.fy+3+'px'; nudge.forEach(b => { b.style.top = geo.fy+foot/2+'px' }) }
    const feel = () => { near = clamp(1-Math.abs(at-d.at)/1.4); const k = fit(); if (k && !buzzed) { buzzed = true; api.buzz(14); Snd.play('hum',1) } if (!k) buzzed = false }
    let lane = null
    function paint(g,w,h,x,dt,fresh,dpr) {
      if (!geo || geo.w !== w || geo.h !== h) { layout(w,h); lane = null }
      const s = now(), W = won ? s-won : 0, end = won ? ease(W/.35) : 0; shown = lerp(shown,at,1-Math.pow(.00001,dt)); const gx = X(shown), hx = d.sample.map(e => X(shown+e.at)), same = near*near
      g.fillStyle = '#07090a'; g.fillRect(0,0,w,h)
      // when it fits, the lane opens behind the line: the sound was here
      if (won && W > .7) { const zam = shotOf('c13_zameen'); if (zam) lane ||= layer(w,h,Math.min(1.5,dpr),q => { cover(q,zam,w,h,.52,.5,.9); q.globalCompositeOperation = 'multiply'; q.fillStyle = '#4d6f96'; q.fillRect(0,0,w,h) }); if (lane) { g.globalAlpha = smooth((W-.7)/1.3)*.62; g.drawImage(lane,0,0,w,h); g.globalAlpha = 1 } }
      g.fillStyle = 'rgba(255,240,215,.07)'; for (const n of clock) g.fillRect(X(n.s),geo.top-4,1,geo.rh*rows.length+8)
      // four red threads through every line
      hx.forEach((q,i) => { g.fillStyle = rgba(mixc(RED,WHITE,end),(i ? .2 : .34)+same*.16); g.fillRect(q-.6,geo.top,1.2,geo.fy-geo.top) })
      rows.forEach((r,i) => {
        const mid = r.y+geo.rh*.58, H = geo.rh*.76, mine = r === okRow, stop = r.cut ? X(r.cut) : w-8, a = won ? mine ? 1 : lerp(1,.13,end) : 1, dx = r.shake > s ? Math.sin(x*70)*5*(r.shake-s)/.4 : 0
        g.fillStyle = 'rgba(255,240,215,.055)'; if (i) g.fillRect(8,r.y,w-16,1)
        if (mine && (near > .1 || won)) { g.fillStyle = rgba(won ? WHITE : RED,(won ? .05 : .07)*Math.max(end,same)); g.fillRect(0,r.y,w,geo.rh) }
        if (r.heat > s) { g.fillStyle = rgba(WHITE,.1*(r.heat-s)); g.fillRect(0,r.y,w,geo.rh) }
        const ink = mine ? GREY : r.id === 'me' ? WHITE : BRASS
        g.save(); g.beginPath(); g.rect(0,r.y,stop,geo.rh); g.clip(); wire(g,8,stop,mid,x,{ink,a:(mine ? .7 : .4)*a,shake:mine ? 1.3 : .6,seed:i*3,wide:mine ? 1.3 : 1})
        for (const e of r.track) { const lit = z => sweep ? sweepLight(e.at+(beats(e)[Math.max(0,z)] || 0)) : 0; mark(g,e,X(e.at)+dx,geo.pps,mid,H*(e.soft || 1),{look:mine && !won ? 'machine' : 'human',ink:mine ? mixc(mixc(GREY,WHITE,same*.8),WHITE,end) : ink,a:a*(e.soft ? .75 : 1),hot:z => won && mine ? pulse(W,e) : lit(z),u:clamp(geo.rh/64,.75,1.2)}) }
        g.restore()
        if (r.cut) { g.strokeStyle = rgba(mine ? GREY : BRASS,.8*a); g.lineWidth = 1.6; g.beginPath(); g.moveTo(stop-4,mid-6); g.lineTo(stop+3,mid+1); g.moveTo(stop-4,mid+6); g.lineTo(stop+3,mid-1); g.stroke() }
        // the ghost of the ladder on this line
        if (!won || mine) for (const e of d.sample) mark(g,e,X(shown+e.at),geo.pps,mid,H,{ink:mixc(RED,WHITE,mine ? Math.max(end,same*.45) : 0),a:won ? 0 : .3+(mine ? same*.35 : 0),hot:() => won ? pulse(W,e) : 0,u:clamp(geo.rh/64,.75,1.2)})
      })
      // the red strip
      const fy = geo.fy, fh = geo.foot, sh = won ? ease((W-.2)/.6) : 0; g.globalAlpha = 1-sh; g.fillStyle = '#1b0c09'; round(g,5,fy,w-10,fh,9); g.fill(); g.strokeStyle = '#7a2c1c'; g.lineWidth = 1; g.stroke()
      const mid = fy+fh*.6, a0 = gx-9, bw = widest*geo.pps+20; g.fillStyle = rgba(RED,.16); round(g,a0,fy+fh*.22,bw,fh*.72,6); g.fill(); g.strokeStyle = rgba(RED,.75); g.stroke(); g.fillStyle = rgba(RED,.8); for (const q of [-1,1]) for (let k=0;k<3;k++) g.fillRect((q < 0 ? a0-7 : a0+bw+3)+k*2.2,mid-6,1.1,12)
      wire(g,50,w-50,mid,x,{ink:RED,a:.35,shake:.5}); for (const e of d.sample) mark(g,e,X(shown+e.at),geo.pps,mid,fh*.62,{ink:RED,a:1,u:1.05,hot:() => sweep ? sweepLight(shown+e.at) : 0}); g.globalAlpha = 1
      if (sweep) { const q = s-sweep.t; if (q > sweep.d) sweep = null; else { g.fillStyle = rgba(WHITE,.7); g.fillRect(X(sweep.a+q),geo.top,1.4,geo.fy+geo.foot-geo.top) } }
      if (won) { // cold light runs along the line and stops where it stops
        const m = okRow.y+geo.rh*.58, q = X(d.at)+(X(okRow.cut)-X(d.at))*clamp((W-1.9)/.7); if (W > 1.9 && W < 2.7) { g.fillStyle = rgba(WHITE,.9); g.beginPath(); g.arc(q,m,3,0,7); g.fill() } }
    }
    const pulse = (W,e) => { const z = W-(e.at-d.at >= 0 ? e.at-d.at : e.at); return z < 0 ? .35 : Math.max(.35,1-z/.6) }
    const sweepLight = s => { const q = now()-sweep.t+sweep.a-s; return q < 0 ? 0 : clamp(1-q/.35) }
    // Let go: the two sounds play, as far apart as they really are.
    function settle() {
      if (fit()) { at = d.at; api.buzz(20); api.sound('latch'); okRow.heat = now()+1; tag.classList.add('fit') } else tag.classList.remove('fit')
      feel(); api.save({at}); const gap = Math.abs(at-d.at); if (gap > 3) return; const a = Math.min(at,d.at)-.3; sweep = {t:now(),a,d:gap+2.6}
      if (api.fast) return; const mine = sweep; for (const e of d.sample) { api.later(() => sweep === mine && Snd.play('ladder',{amp:(e.amp || 1)*.7}),(at+e.at-a)*1000); if (gap > .1) api.later(() => sweep === mine && Snd.play('ladder',{amp:(e.amp || 1)*.5}),(d.at+e.at-a)*1000) }
    }
    function tapRow(i) {
      const r = rows[i]; if (over || !r) return; r.heat = now()+.6
      const bad = p => { r.shake = now()+.4; api.miss(p) }
      if (r === okRow) return fit() ? win() : bad(d.miss)
      if (r.id === 'me' && open) return fit() ? (api.sound('note'),api.say(d.also)) : bad(d.miss)
      bad(r.why || d.miss)
    }
    function win() {
      over = true; at = shown = d.at; won = now(); sweep = null; api.say(null); frame.classList.add('won'); names[rows.indexOf(okRow)].classList.add('hit')
      api.slam(d.stamp); api.shake(); for (const e of d.sample) api.later(() => { Snd.play('ladder',e); if (e.at) { api.sound('step'); api.buzz(24) } },e.at*1000); api.later(() => Snd.play('cold'),900)
      api.later(() => { tag.style.top = okRow.y+geo.rh+5+'px'; tag.classList.add('home') },700); api.later(() => { api.win() },3000)
    }
    pad.onpointerdown = e => { if (over || !geo) return; pad.setPointerCapture(e.pointerId); const [x,y] = local(e,frame); down = {x,y,at,moved:false,t:performance.now()}; api.say(null); sweep = null }
    pad.onpointermove = e => { if (!down || over) return; const [x] = local(e,frame); if (Math.abs(x-down.x) > 6) down.moved = true; if (down.moved) { let v = clamp(down.at+(x-down.x)/geo.pps,0,L-widest); if (Math.abs(v-d.at) < .16) v = d.at; if (Math.floor(v*2) !== Math.floor(at*2)) api.sound('tick'); at = v; feel() } }
    pad.onpointerup = () => { if (!down) return; const q = down; down = null; if (over) return; if (q.moved) return settle(); const i = Math.floor((q.y-geo.top)/geo.rh); if (q.y >= geo.top && i < rows.length) tapRow(i) }
    pad.onpointercancel = () => { down = null }
    pad.onkeydown = e => { if (e.key === 'ArrowLeft' || e.key === 'ArrowRight') { e.preventDefault(); at = clamp(at+(e.key === 'ArrowLeft' ? -.25 : .25),0,L-widest); settle() } else if (/^[1-5]$/.test(e.key)) tapRow(+e.key-1) }
    feel(); if (api.part.solved) { over = true; at = shown = d.at; won = now()-3 }
    pic.first()
    return {solve() { if (over) return; at = d.at; settle(); tapRow(rows.indexOf(okRow)) },stop() { pic.stop(); Snd.cut() }}
  })

  // ================================================================ c13_ilzaam
  // Her own charge, word for word, with the name taken out. Put the right one in.
  TAREEKH.play('c13_ilzaam',api => {
    const {frame,data:d,t} = api, desk = el('div','t-visual desk c13-charge'), p = api.paper(d.paper), hole = el('i','c13-hole'), words = p.querySelectorAll('.t-paper-body p span')[d.blank]; let over = false
    words.textContent = t(d.paper.lines[d.blank]).replace(/_+/,''); words.prepend(hole); desk.append(p); frame.append(desk); const tray = el('div','c13-names'); frame.append(tray)
    const fill = quick => { hole.textContent = t(d.names.find(x => x.ok).t); hole.classList.add('in'); if (quick) hole.style.animation = 'none' }
    const put = (i,b) => {
      if (over) return; const x = d.names[i]
      if (!x.ok) { b.classList.add('no'); setTimeout(() => b.classList.remove('no'),420); return api.miss(x.why) }
      over = true; b.classList.add('gone'); tray.classList.add('done'); api.say(null); api.sound('paper'); api.buzz([18,30,40]); fill(); api.later(() => { api.slam(d.stamp); api.shake(); Snd.play('stamp') },620); api.later(() => api.win(),1650)
    }
    const slips = d.names.map((x,i) => {
      const b = el('button','c13-name'); b.type = 'button'; b.append(el('span',null,t(x.t))); tray.append(b); let from = null, far = false
      const home = () => { b.style.transform = ''; b.classList.remove('up'); hole.classList.remove('near') }
      const inside = e => { const r = p.getBoundingClientRect(); return e.clientX > r.x-12 && e.clientX < r.right+12 && e.clientY > r.y-12 && e.clientY < r.bottom+12 }
      b.onpointerdown = e => { if (over) return; b.setPointerCapture(e.pointerId); from = [e.clientX,e.clientY]; far = false; api.sound('click') }
      b.onpointermove = e => { if (!from) return; const x = e.clientX-from[0], y = e.clientY-from[1]; if (Math.hypot(x,y) > 7) far = true; if (far) { b.classList.add('up'); b.style.transform = 'translate('+x+'px,'+y+'px) rotate('+clamp(x*.05,-7,7)+'deg)'; hole.classList.toggle('near',inside(e)) } }
      b.onpointerup = e => { if (!from) return; from = null; const hit = !far || inside(e); home(); if (hit) put(i,b) }
      b.onpointercancel = () => { from = null; home() }; b.onclick = e => { if (!e.detail) put(i,b) }
      return b
    })
    if (api.part.solved) { over = true; fill(true); tray.classList.add('done') } else if (d.tip) api.controls.append(el('p','k-tip',t(d.tip)))
    return {solve() { const i = d.names.findIndex(x => x.ok); put(i,slips[i]) }}
  })

  // ================================================================ Drawings
  const shots = {}, shotOf = id => { const i = shots[id] ||= TK.photo(id); return i.complete && i.naturalWidth ? i : null }
  // Fill w x h with the part of a picture around (cx,cy); wide = share of its width. Gives back a map from picture to box.
  function cover(g,img,w,h,cx,cy,wide) { const W = img.naturalWidth, H = img.naturalHeight; let sw = W*wide, sh = sw*h/w; if (sh > H) { sh = H; sw = sh*w/h } const sx = clamp(cx*W-sw/2,0,W-sw), sy = clamp(cy*H-sh/2,0,H-sh); g.drawImage(img,sx,sy,sw,sh,0,0,w,h); return {at:(x,y) => [(x*W-sx)*w/sw,(y*H-sy)*h/sh],k:w/sw*H} }
  const blob = (g,x,y,rx,ry,c,a,mode = 'lighter') => { g.save(); g.globalCompositeOperation = mode; g.translate(x,y); g.scale(1,ry/rx); const q = g.createRadialGradient(0,0,0,0,0,rx); q.addColorStop(0,rgba(c,a)); q.addColorStop(.45,rgba(c,a*.42)); q.addColorStop(1,rgba(c,0)); g.fillStyle = q; g.fillRect(-rx,-rx,rx*2,rx*2); g.restore() }
  const veil = (g,w,h,a = .7) => { const q = g.createRadialGradient(w/2,h*.46,Math.min(w,h)*.3,w/2,h*.5,Math.hypot(w,h)*.56); q.addColorStop(0,'rgba(0,0,0,0)'); q.addColorStop(1,'rgba(0,0,0,'+a+')'); g.fillStyle = q; g.fillRect(0,0,w,h) }

  // A person, only as a dark shape with a little light on one edge. Feet at (x,y), h tall. Drawn small and enlarged, so the edge is as soft as in a photograph.
  const BODY = {
    m:[[.028,.875],[.058,.856],[.124,.826],[.144,.765],[.152,.665],[.142,.6],[.139,.505],[.128,.455],[.106,.47],[.104,.5],[.106,.4],[.088,.27],[.086,.16],[.062,.05],[.094,.012],[.09,0],[.026,0],[.03,.05],[.024,.25],[.006,.45],[-.02,.25],[-.034,.05],[-.032,0],[-.102,0],[-.106,.012],[-.072,.05],[-.092,.17],[-.1,.28],[-.106,.4],[-.104,.5],[-.108,.47],[-.13,.458],[-.142,.51],[-.146,.6],[-.156,.67],[-.146,.77],[-.122,.83],[-.056,.857],[-.028,.875]],
    folded:[[.028,.875],[.058,.856],[.124,.828],[.146,.77],[.166,.695],[.158,.655],[.11,.64],[.098,.58],[.104,.5],[.112,.4],[.1,.27],[.1,.16],[.076,.05],[.112,.012],[.106,0],[.036,0],[.042,.05],[.032,.25],[.004,.45],[-.016,.25],[-.02,.05],[-.02,0],[-.086,0],[-.088,.012],[-.058,.05],[-.076,.17],[-.088,.28],[-.1,.4],[-.1,.5],[-.096,.58],[-.108,.64],[-.156,.66],[-.166,.7],[-.146,.77],[-.122,.83],[-.056,.857],[-.028,.875]],
    w:[[.022,.872],[.046,.85],[.094,.822],[.112,.755],[.114,.65],[.11,.56],[.1,.485],[.084,.478],[.094,.44],[.126,.29],[.12,.262],[.06,.258],[.052,.05],[.072,.01],[.07,0],[.018,0],[.02,.05],[.012,.255],[-.012,.255],[-.022,.05],[-.02,0],[-.074,0],[-.076,.01],[-.056,.05],[-.062,.258],[-.12,.262],[-.13,.29],[-.096,.44],[-.086,.478],[-.102,.485],[-.114,.56],[-.118,.65],[-.112,.755],[-.094,.822],[-.046,.85],[-.022,.872]],
    phone:[[.022,.872],[.046,.85],[.096,.822],[.122,.75],[.15,.665],[.14,.65],[.1,.69],[.086,.6],[.088,.5],[.094,.44],[.126,.29],[.12,.262],[.06,.258],[.052,.05],[.072,.01],[.07,0],[.018,0],[.02,.05],[.012,.255],[-.012,.255],[-.022,.05],[-.02,0],[-.074,0],[-.076,.01],[-.056,.05],[-.062,.258],[-.12,.262],[-.13,.29],[-.096,.44],[-.086,.478],[-.102,.485],[-.114,.56],[-.118,.65],[-.112,.755],[-.094,.822],[-.046,.85],[-.022,.872]],
    sit:[[-.022,.645],[.026,.64],[.066,.606],[.09,.53],[.104,.44],[.14,.39],[.2,.372],[.246,.344],[.252,.3],[.236,.18],[.226,.055],[.284,.02],[.28,0],[.168,0],[.166,.06],[.158,.2],[.138,.248],[-.05,.236],[-.112,.256],[-.12,.36],[-.112,.5],[-.086,.598]],
    rise:[[.034,.802],[.078,.792],[.12,.742],[.134,.65],[.19,.56],[.176,.545],[.112,.59],[.1,.5],[.14,.38],[.17,.28],[.15,.17],[.136,.05],[.186,.016],[.182,0],[.07,0],[.074,.06],[.08,.2],[.03,.3],[-.07,.36],[-.12,.42],[-.116,.51],[-.076,.63],[-.044,.74],[-.012,.792]]
  }
  function figure(g,x,y,h,{pose = 'm',dir = 1,ink = '#07090b',rim = 'rgba(190,215,220,.5)',edge = .008,bag = false,hair = 'short',soft = 1.6,face = null} = {}) {
    const W = h*.62, H = h*1.08, cv = layer(W,H,Math.max(.5,1.5/soft),g => {
      const X = a => W/2+a*h*dir, Y = b => H-h*.03-b*h, head = pose === 'sit' ? [.012,.715] : pose === 'rise' ? [.062,.872] : [0,.935], lady = pose === 'w' || pose === 'phone' || pose === 'sit' || pose === 'rise'
      const body = (col,dx,dy) => {
        g.save(); g.translate(dx,dy); g.fillStyle = g.strokeStyle = col; g.lineCap = 'round'; const oval = (a,b,rx,ry,q = 0) => { g.beginPath(); g.ellipse(X(a),Y(b),rx*h,ry*h,q*dir,0,7); g.fill() }
        const p = BODY[pose]; g.beginPath(); p.forEach((q,i) => { const n = p[(i+1)%p.length], m = [X((q[0]+n[0])/2),Y((q[1]+n[1])/2)]; if (!i) { const l = p.at(-1); g.moveTo(X((l[0]+q[0])/2),Y((l[1]+q[1])/2)) } g.quadraticCurveTo(X(q[0]),Y(q[1]),...m) }); g.closePath(); g.fill()
        g.lineWidth = .046*h; g.beginPath(); g.moveTo(X(head[0]-.006),Y(head[1]-.03)); g.lineTo(X(head[0]-.01),Y(head[1]-.095)); g.stroke(); oval(head[0]+.004,head[1]-.004,.043,.057)
        if (hair === 'short') oval(head[0]-.004,head[1]+.014,.047,.048); else { oval(head[0]-.01,head[1]+.01,.05,.054); if (hair === 'bun') oval(head[0]-.052,head[1]-.012,.028,.03); else { g.lineWidth = .036*h; g.beginPath(); g.moveTo(X(head[0]-.038),Y(head[1]-.01)); g.quadraticCurveTo(X(head[0]-.075),Y(head[1]-.09),X(head[0]-.062),Y(head[1]-.2)); g.stroke() } }
        if (lady && pose !== 'sit' && pose !== 'rise') { g.lineWidth = .03*h; g.beginPath(); g.moveTo(X(-.05),Y(.85)); g.quadraticCurveTo(X(-.12),Y(.7),X(-.125),Y(.36)); g.stroke() }
        if (bag) { g.lineWidth = .011*h; g.beginPath(); g.moveTo(X(-.075),Y(.845)); g.quadraticCurveTo(X(.04),Y(.72),X(.12),Y(.55)); g.stroke(); g.beginPath(); g.moveTo(X(.075),Y(.57)); g.quadraticCurveTo(X(.15),Y(.585),X(.215),Y(.56)); g.quadraticCurveTo(X(.245),Y(.42),X(.225),Y(.35)); g.quadraticCurveTo(X(.14),Y(.325),X(.068),Y(.36)); g.closePath(); g.fill() }
        g.restore()
      }
      body(rim,edge*h*dir,-edge*h*.6); body(ink,0,0)
      if (pose === 'phone') { blob(g,X(.05),Y(.8),h*.13,h*.16,[150,200,240],.4); g.fillStyle = 'rgba(206,234,255,.98)'; round(g,X(.108)-.016*h,Y(.705)-.034*h,.032*h,.06*h,.006*h); g.fill() }
      if (face) blob(g,X(head[0]+.03),Y(head[1]),h*.05,h*.06,face,.4)
    }); g.imageSmoothingEnabled = true; g.imageSmoothingQuality = 'high'; g.drawImage(cv,x-W/2,y-H+h*.03,W,H)
  }
  // ---- Two windows. Both pictures are one photograph with a lamp switched off.
  TAREEKH.art('c13_khidki',(box,s,c) => {
    const born = performance.now()/1000, still = TK.fx.calm(); let clicked = false; shotOf('c13_ghar1'); shotOf('c13_ghar2')
    return board(box,(g,w,h,t) => {
      const one = shotOf('c13_ghar1'), two = shotOf('c13_ghar2'); g.fillStyle = '#05070a'; g.fillRect(0,0,w,h); if (!one || !two) return
      const W = 1000, H = 1060, z = Math.max(w/W,h/H), x0 = (w-W*z)/2, y0 = clamp(h*.36-H*z*.3226,h-H*z,0), T = t-born, off = s.lit === false ? T-(still ? 0 : .9) : -1, k = off < 0 ? .95+.05*Math.sin(t*2.3)*Math.sin(t*5.1) : off < .05 ? .15 : off < .11 ? .7 : off < .16 ? .1 : 0
      if (off >= 0 && !clicked) { clicked = true; if (!still && !window.TAREEKH_FAST) c.fx.sound('latch') }
      g.drawImage(one,x0,y0,W*z,H*z); if (k) { g.globalAlpha = k; g.drawImage(two,x0,y0,W*z,H*z); g.globalAlpha = 1 }
      g.save(); g.translate(x0,y0); g.scale(W*z/100,W*z/100); const cx = 69.2, cw = 5.6, top = 27.6, end = 46.4; g.beginPath(); g.moveTo(cx-cw,end); g.lineTo(cx-cw,top); g.arc(cx,top,cw,Math.PI,0); g.lineTo(cx+cw,end); g.closePath(); g.clip()
      if (k) { // whoever has been typing: a shape on the curtain, only now and then
        const a = s.lit === false ? 1 : .55+.45*smooth((Math.sin(t*.5)+.2)/.5), sx = cx+.4+Math.sin(t*.31)*.8, sy = 34.6-.7*smooth((Math.sin(t*.42)-.72)/.2); g.filter = 'none'
        for (const [q,b] of [[1.45,.10],[1.2,.16],[1,.26]]) { g.fillStyle = 'rgba(38,14,3,'+(b*a*k).toFixed(3)+')'; for (const [dx,dy,rx,ry] of [[0,0,1.45,1.85],[-1.2,-.9,.85,.85],[.1,7.6,4,5.2]]) { g.beginPath(); g.ellipse(sx+dx,sy+dy,rx*q,ry*q,0,0,7); g.fill() } }
      }
      g.restore(); if (off > 0 && off < 2.4) blob(g,x0+W*z*.692,y0+H*z*.32,w*.07,w*.11,[255,120,50],.15*(1-off/2.4))
      if (off > .16) { g.fillStyle = 'rgba(1,3,7,'+(.24*Math.min(1,(off-.16)/1.5)).toFixed(3)+')'; g.fillRect(0,0,w,h) }
    },30).stop
  })

  // ---- A photograph with one living light in it: a phone behind flowers, a bulb over a door
  TAREEKH.art('c13_foto',(box,s,c) => {
    const img = c.photo(s.id,'c13-foto'), glow = el('i','c13-live '+(s.live || '')); const [x,y] = s.at || [50,50]; if (s.pos) img.style.objectPosition = s.pos; glow.style.left = x+'%'; glow.style.top = y+'%'; box.append(img,glow)
  })

  // ---- The lines, as pictures
  const tap7 = at => [{at,k:'type',n:7,step:.2},{at:+(at+2.1).toFixed(2),k:'type',n:1}]
  const TRACK = {1:[{at:.3,k:'type',n:7,step:.2},{at:2.4,k:'type',n:1},{at:4,k:'type',n:7,step:.2},{at:6.1,k:'type',n:1},{at:7.6,k:'paper',len:.8}],2:[{at:.4,k:'voice',len:1.5},{at:5.6,k:'voice',len:2.1}],3:[{at:.9,k:'glass',n:2,step:.35},{at:2.6,k:'voice',len:2.4},{at:6.4,k:'glass',n:2,step:.35}],4:[]}
  const LADDER = [{at:0,k:'ladder',amp:1},{at:.75,k:'ladder',amp:.42},{at:1.25,k:'ladder',amp:.3},{at:1.6,k:'ladder',amp:.2}]
  TAREEKH.art('c13_lines',(box,s,c) => {
    const view = s.view || 'sab', names = s.names || {}, open = s.open || [1,2,3,4], still = TK.fx.calm(), born = performance.now()/1000, tags = []
    const tag = (text,cls = '') => { const n = el('span','c13-tag '+cls,text); box.append(n); tags.push(n); return n }
    const place = (n,x,y) => { n.style.left = x+'px'; n.style.top = y+'px' }
    if (view === 'sab') for (let i=1;i<5;i++) tag(names[i] || 'Line '+i,(names[i] ? 'brass' : '')+''); if (view === 'paas' || view === 'uchhli') tag('Line 4','big'); if (view === 'behnein') s.names.forEach((n,i) => tag(c.t(n),'thread t'+i)); if (view === 'ira') tag('Ira','brass'); if (view === 'akeli') { tag('Mugdha','brass'); if (s.ira) tag('Ira','brass') }
    const night = (g,w,h) => { const q = g.createLinearGradient(0,0,0,h); q.addColorStop(0,'#080b0c'); q.addColorStop(1,'#050504'); g.fillStyle = q; g.fillRect(0,0,w,h) }
    return board(box,(g,w,h,t) => {
      if (still) t = 5; const T = t-born; night(g,w,h)
      if (view === 'sab') { // all four
        const top = h > w*1.3 ? h*.1 : h*.05, all = h > w*1.3 ? h*.36 : h*.9, rh = all/4, x0 = w*.05, pen = w*.95, pps = (pen-x0)/8.6
        for (let i=1;i<5;i++) { const y = top+(i-1)*rh, mid = y+rh*.58, on = open.includes(i), who = names[i], ink = who ? BRASS : on ? GREY : WHITE, beat = s.flat ? 0 : 1, dim = 1; place(tags[i-1],x0,y+rh*.04)
          if (i > 1) { g.fillStyle = 'rgba(255,240,215,.06)'; g.fillRect(x0,y,pen-x0,1) }
          wire(g,x0,pen,mid,t,{ink,a:(s.flat ? .75 : .45)*dim,shake:s.flat ? 0 : i === 4 ? 1.5 : .6,seed:i*3,wide:s.flat ? 1.5 : 1}); if (!s.flat) strand(g,TRACK[i],t+i*1.7,9,x0,pen,pps,mid,rh*.7,{look:who ? 'human' : 'machine',ink,a:dim,u:clamp(rh/70,.7,1.3)}) }
        if (s.flat) { const k = .5+.5*Math.sin(t*1.05); veil(g,w,h,.35+.5*k); const x = lerp(x0,pen,(t*.143)%1); g.fillStyle = rgba(WHITE,.5); for (let i=0;i<4;i++) { g.beginPath(); g.arc(x,top+i*rh+rh*.58,1.7,0,7); g.fill() } }
      } else if (view === 'behnein') { // three sisters: one knot, one thread cut
        const k0 = [w*.07,h*.52], ends = [.2,.52,.84].map(y => h*y), ink = [[226,96,74],BRASS,[176,206,190]], P = (i,k) => [lerp(k0[0],w*1.02,k),lerp(k0[1],ends[i],smooth(k*2.1))+Math.sin(k*7+t*.8+i*2)*h*.012]
        for (let i=0;i<3;i++) { const stop = i ? 1 : .5; for (const [lw,a] of [[5,.12],[2,.95]]) { g.strokeStyle = rgba(ink[i],a); g.lineWidth = lw; g.lineCap = 'round'; g.beginPath(); for (let k=0;k<=stop;k+=.02) { const p = P(i,k), sh = i === 2 ? Math.sin(k*90+t*31)*1.1 : 0; g[k ? 'lineTo' : 'moveTo'](p[0],p[1]+sh) } g.stroke() } place(tags[i],w*(i ? .72 : .36),ends[i]-(i ? 25 : 27)) }
        const e = P(0,.5), sw = Math.sin(t*1.1)*w*.012; g.strokeStyle = rgba(ink[0],.95); g.lineWidth = 2; g.beginPath(); g.moveTo(...e); g.bezierCurveTo(e[0]+w*.05,e[1]+2,e[0]+w*.055+sw*.5,e[1]+h*.08,e[0]+w*.05+sw,e[1]+h*.17); g.stroke(); for (const q of [-4,0,4]) { g.lineWidth = 1; g.beginPath(); g.moveTo(e[0]+w*.05+sw,e[1]+h*.17); g.lineTo(e[0]+w*.05+sw*1.2+q,e[1]+h*.17+7); g.stroke() }
        g.strokeStyle = rgba(ink[0],.16); g.setLineDash([2,9]); g.beginPath(); g.moveTo(e[0]+w*.09,e[1]); g.lineTo(w,ends[0]); g.stroke(); g.setLineDash([])
        for (const e of TRACK[1]) beats(e).forEach(z => { if (e.k !== 'type') return; const a = (t%9-e.at-z)/2.6; if (a > 0 && a < 1) { const p = P(2,a); g.fillStyle = rgba(WHITE,1-a*.6); g.beginPath(); g.arc(p[0],p[1],2.6,0,7); g.fill() } }); const q = P(1,(t*.16)%1); blob(g,q[0],q[1],20,20,BRASS,.5)
        g.fillStyle = '#c9402e'; g.beginPath(); g.arc(...k0,6,0,7); g.fill(); g.strokeStyle = '#5d1a12'; g.lineWidth = 1.5; g.stroke(); for (const a of [2.5,3.3,3.9]) { g.strokeStyle = '#c9402e'; g.lineWidth = 2; g.beginPath(); g.moveTo(...k0); g.lineTo(k0[0]+Math.cos(a)*17,k0[1]+Math.sin(a)*17); g.stroke() }
      } else if (view === 'paas') { // Line 4, very near
        const mid = h*.6, br = .5+.5*Math.sin(t*1.35), jit = Math.pow(Math.max(0,Math.sin(t*.93)),14); for (let i=0;i<3;i++) { const y = h*(.1+i*.105); g.globalAlpha = .34; for (const o of [-2,0,2]) wire(g,0,w,y+o,t,{ink:BRASS,a:.22,shake:.5,wide:3,seed:i}); g.globalAlpha = 1 }
        blob(g,w*.5,mid,w*.62,h*.3,COLD,.1+.12*br); for (const [lw,a] of [[9,.07],[4,.16],[1.8,.95]]) wire(g,0,w,mid,t,{ink:mixc(GREY,WHITE,.45),a,shake:2.2+5*jit,wide:lw,seed:4}); place(tags[0],w*.05,mid-h*.27); g.fillStyle = rgba(WHITE,.13); for (let x=w*.05;x<w;x+=w*.075) g.fillRect(x,mid+h*.18,1,5); veil(g,w,h,.55)
      } else if (view === 'uchhli' || view === 'kata') { // the jump, and then nothing
        const up = view === 'kata' ? h > w*1.3 ? h*.24 : h*.4 : h*.55, H = view === 'kata' ? Math.min(h*.5,w*.42) : h*.92, X0 = w*.33, pps = w*.165, T2 = view === 'kata' ? 9 : T%7, at = (T2-.4)*1.25, end = X0+pps*2.1, pen = at < 0 ? X0*clamp(T2/.4) : Math.min(end,X0+at*pps), hit = at > 0 ? Math.exp(-at*1.5) : 0
        if (hit > .02) { blob(g,X0,up,w*.6,h*.7,RED,.5*hit); g.fillStyle = rgba(WHITE,.35*Math.exp(-at*11)); g.fillRect(0,0,w,h) }
        for (let i=0;i<3 && view !== 'kata';i++) wire(g,0,w,h*(.08+i*.075),t,{ink:BRASS,a:.16,shake:hit*3})
        for (const [lw,a] of [[6,.12],[1.8,.95]]) wire(g,0,pen,up,t,{ink:WHITE,a,shake:1.2+hit*5,wide:lw}); for (const e of LADDER) if (at >= e.at) mark(g,e,X0+e.at*pps,pps,up,H,{ink:mixc(WHITE,RED,.32),u:1.7,hot:() => clamp(1-(at-e.at)/.7),to:pen}) 
        if (pen >= end) { const f = view === 'kata' ? .5+.5*Math.sin(t*2.2) : clamp(1-(at-2.1)/2.2); g.strokeStyle = rgba(WHITE,.9); g.lineWidth = 1.8; for (const [a,b] of [[7,-8],[9,2],[5,9]]) { g.beginPath(); g.moveTo(end,up); g.lineTo(end+a,up+b); g.stroke() } blob(g,end,up,26,26,RED,.35+.5*f) } if (tags[0]) place(tags[0],w*.05,up-h*.32)
      } else if (view === 'akeli') { // three lines cut. One cursor, waiting
        const rows = s.ira ? [['cut',.11],['cut',.24],['me',.54],['ira',.84]] : [['cut',.11],['cut',.24],['me',.56],['cut',.87]], x0 = w*.05, pen = w*.62; blob(g,pen,h*rows[2][1],w*.42,h*.42,BRASS,.10+.05*Math.sin(t*1.4))
        rows.forEach(([k,y],i) => { const m = h*y
          if (k === 'cut') { const e = w*(.24+.11*i); wire(g,x0,e,m,t,{ink:GREY,a:.34,shake:0}); g.strokeStyle = rgba(RED,.7); g.lineWidth = 1.6; g.beginPath(); g.moveTo(e-5,m-6); g.lineTo(e+4,m+3); g.moveTo(e-5,m+6); g.lineTo(e+4,m-3); g.stroke(); return }
          if (k === 'ira') { wire(g,x0,w*.95,m,t,{ink:BRASS,a:.6,shake:.25}); place(tags[1],x0,m-26); return }
          for (const [lw,a] of [[6,.1],[1.8,.95]]) wire(g,x0,pen,m,t,{ink:mixc(BRASS,WHITE,.3),a,shake:1.5,wide:lw}); for (const e of tap7(0).slice(0,1)) mark(g,e,x0+w*.10,w*.12,m,h*.42,{ink:BRASS,a:.38,u:1.1}); if (t%1.1 < .62) { g.fillStyle = rgba(WHITE,.95); g.fillRect(pen+5,m-13,2.4,26) } place(tags[0],x0,m-h*.235)
        }); veil(g,w,h,.4)
      } else if (view === 'ira') { // her voice, while your finger is on mute
        const mid = h*.5, T2 = t%10; blob(g,w*.5,mid,w*.5,h*.4,BRASS,.05); wire(g,0,w,mid,t,{ink:BRASS,a:.5,shake:.7}); for (const [at,len,v] of [[.6,1.5,1],[3.4,2.2,.72],[6.6,.8,.34]]) { const k = T2-at, x = w-(k/3.4)*w; if (k > 0 && k < len+3.6) mark(g,{at,k:'voice',len},x,w/3.4,mid,h*.7,{ink:BRASS,a:.95,amp:v,u:1.3,to:w}) } place(tags[0],w*.05,h*.1)
        const x = w*.9, y = h*.17, r = Math.min(w*.052,20); g.strokeStyle = rgba(RED,.95); g.lineWidth = 2.2; g.lineCap = 'round'; round(g,x-r*.34,y-r*.8,r*.68,r*1.05,r*.34); g.stroke(); g.beginPath(); g.arc(x,y-r*.1,r*.62,.25,Math.PI-.25); g.stroke(); g.beginPath(); g.moveTo(x,y+r*.52); g.lineTo(x,y+r*.9); g.moveTo(x-r*.9,y-r*.95); g.lineTo(x+r*.9,y+r*.85); g.stroke()
      }
    },36).stop
  })

  // ---- Nandini Bhave has no picture. She has a glass.
  TAREEKH.art('c13_glass',(box,s) => {
    const still = TK.fx.calm(); let empty = 0; shotOf('c13_paani1'); shotOf('c13_paani0')
    return board(box,(g,w,h,t,dt) => {
      const full = shotOf('c13_paani1'), dry = shotOf('c13_paani0'), f = box.closest('.k-face'), hot = f?.classList.contains('sweat'), out = f?.classList.contains('broke'); g.fillStyle = '#080a0c'; g.fillRect(0,0,w,h); if (!full || !dry) return
      empty = lerp(empty,out ? 1 : 0,1-Math.pow(out ? .28 : .001,dt)); if (still) { t = 1; empty = out ? 1 : 0 }
      const W = 920, H = 840, z = Math.min(Math.max(w/W,h/H)*1.02,h/590), loop = t%(hot ? 1.9 : 3.4), a2 = loop-.35, k1 = Math.exp(-loop*5), k2 = a2 > 0 ? Math.exp(-a2*5) : 0, ring = Math.max(k1,k2), jx = ring > .3 && !still ? Math.sin(t*95)*1.5*ring : 0, x0 = (w-W*z)/2+jx, y0 = clamp(h*.47-H*z*.449,h-H*z,0), X = x => x0+x*z, Y = y => y0+y*z
      // on a wide frame only the soft edges are pulled out, never the glass
      const put = im => { const l = Math.max(0,X(260)), r = Math.min(w,X(665)); if (x0 <= 0) return g.drawImage(im,x0,y0,W*z,H*z); g.drawImage(im,0,0,260,H,0,y0,l+1,H*z); g.drawImage(im,665,0,W-665,H,r-1,y0,w-r+1,H*z); g.drawImage(im,260,0,405,H,l,y0,r-l,H*z) }
      put(full); if (empty > .01) { g.globalAlpha = empty; put(dry); g.globalAlpha = 1 }
      // the same sound as on Line 3, passing behind the glass
      const m = Y(222), line = (a,b,al,flip) => { g.save(); g.beginPath(); g.rect(a,0,b-a,h); g.clip(); g.globalCompositeOperation = 'lighter'; if (flip) { g.translate(0,m); g.scale(1,-.72); g.translate(0,-m) } const ink = out ? mixc(BRASS,RED,.6) : BRASS; wire(g,0,w,m,t,{ink,a:.4*al,shake:.6}); strand(g,[{at:0,k:'glass',n:2,step:.35},{at:1.3,k:'voice',len:1.6}],t+20,hot ? 3.8 : 3.4,-20,w,w/7.5,m,h*.26,{ink,a:.8*al,u:1}); g.restore() }
      line(0,X(290),1); line(X(290),X(632),.42,true); line(X(632),w,1)
      if (ring > .04) { for (const [k,a] of [[k1,loop],[k2,a2]]) if (k > .04 && empty < .5) for (const q of [.35,.7]) { const r = Math.min(1,a*2.2*q+.12); g.strokeStyle = rgba([255,232,190],k*.55); g.lineWidth = 1.2; g.beginPath(); g.ellipse(X(460),Y(312),150*z*r,11*z*r,0,0,7); g.stroke() }
        blob(g,X(318),Y(132),70*z,46*z,[255,226,170],.8*ring); blob(g,X(630),Y(134),46*z,34*z,[255,190,110],.5*ring) }
      if (out) { g.save(); g.globalCompositeOperation = 'multiply'; g.fillStyle = 'rgba(255,120,96,'+(.55*empty).toFixed(2)+')'; g.fillRect(0,0,w,h); g.restore() } veil(g,w,h,.42)
    },40).stop
  })

  // ---- Unit 9, one camera, one night
  TAREEKH.art('c13_bench',(box,s) => {
    shotOf('view08_1'); const step = s.step; let base, had
    const b = board(box,(g,w,h,t,dt,fresh,d) => {
      const img = shotOf('view08_1'), have = !!img
      if (fresh || had !== have) { had = have; base = layer(w,h,d,q => {
        q.fillStyle = '#0c1012'; q.fillRect(0,0,w,h); if (!img) return; const m = cover(q,img,w,h,.5,.5,1), P = m.at, H = m.k
        q.save(); q.globalCompositeOperation = 'saturation'; q.fillStyle = '#808080'; q.fillRect(0,0,w,h); q.globalCompositeOperation = 'multiply'; q.fillStyle = '#b3c0be'; q.fillRect(0,0,w,h)
        for (const [x,y,rx,ry,a] of [[.1,.12,.2,.3,.93],[.3,.18,.11,.3,.72],[.76,.86,.3,.3,.9],[.72,.78,.2,.14,.7]]) { const p = P(x,y); q.save(); q.translate(...p); q.scale(1,ry*H/(rx*w)); const z = q.createRadialGradient(0,0,0,0,0,rx*w); z.addColorStop(0,'rgba(18,22,24,'+a+')'); z.addColorStop(.62,'rgba(18,22,24,'+a*.8+')'); z.addColorStop(1,'rgba(18,22,24,0)'); q.globalCompositeOperation = 'source-over'; q.fillStyle = z; q.fillRect(-rx*w,-rx*w,rx*w*2,rx*w*2); q.restore() } q.restore()
        blob(q,...P(.85,.24),H*.42,H*.34,[220,240,236],.3); blob(q,...P(.84,.5),H*.36,H*.16,[210,230,228],.22)
        const man = (x,y,k,o) => { const p = P(x,y), hh = (y-.255)*H/1.6*k; q.save(); q.translate(p[0],p[1]); q.scale(1,1); blob(q,0,0,hh*.3,hh*.05,[0,0,0],.75,'source-over'); q.restore(); figure(q,p[0],p[1],hh,{rim:'rgba(170,192,190,.2)',ink:'#0c1113',soft:2.6,...o}) }
        const door = [.755,.61], seatA = [.475,.93], seatB = [.345,1.0]
        if (step === 'mugdha_in') man(...door,1.5,{pose:'phone',dir:-1,hair:'plait'})
        if (step === 'both') man(...seatB,1.68,{pose:'sit',hair:'bun'}); if (step === 'mugdha_sits' || step === 'both') man(...seatA,1.53,{pose:'sit',hair:'plait'})
        if (step === 'ira_in') { man(...door,1.68,{pose:'w',bag:true,dir:-1,hair:'bun'}); man(.5,.94,1.53,{pose:'rise',hair:'plait'}) }
        if (step === 'alag') { man(...seatB,1.68,{pose:'sit',hair:'bun'}); man(.655,.735,1.5,{pose:'w',hair:'plait'}) }
        if (step === 'ira_thandi') { man(...door,1.68,{pose:'w',bag:true,dir:-1,hair:'bun'}); man(...seatA,1.53,{pose:'sit',hair:'plait'}) }
        if (step === 'jagah_nahi') { const [bx,by] = P(.352,.70), u = H*.05; man(...seatA,1.53,{pose:'sit',hair:'plait'}); blob(q,bx,by+u*1.1,u*1.9,u*.5,[0,0,0],.7,'source-over'); q.fillStyle = 'rgba(178,200,198,.42)'; q.beginPath(); q.ellipse(bx+1,by-1.2,u*1.32,u*1.0,.06,0,7); q.fill(); q.fillStyle = '#0c1012'; q.beginPath(); q.ellipse(bx,by,u*1.3,u,.06,0,7); q.fill(); q.strokeStyle = '#0c1012'; q.lineWidth = u*.2; q.beginPath(); q.ellipse(bx,by-u*.8,u*.6,u*.85,0,Math.PI,0); q.stroke(); man(.635,.90,1.68,{pose:'w',bag:true,dir:-1,hair:'bun'}) }
        if (step === 'dehleez') { man(.80,.565,1.66,{pose:'w',bag:true,dir:-1,hair:'bun'}); man(...seatA,1.53,{pose:'sit',hair:'plait'}) }
        if (step === 'stranger') { man(...door,1.8,{pose:'m',dir:-1}); man(.52,.93,1.5,{pose:'w',hair:'plait'}) }
      }) }
      g.drawImage(base,0,0,w,h); const n = Math.floor(t*12); for (let i=0;i<150;i++) { g.fillStyle = rand(n,i) > .5 ? 'rgba(255,255,255,.07)' : 'rgba(0,0,0,.16)'; g.fillRect(rand(n,i+500)*w,rand(n,i+900)*h,1.6,1.3) }
      g.fillStyle = 'rgba(0,0,0,.2)'; for (let y=0;y<h;y+=3) g.fillRect(0,y,w,1); g.fillStyle = 'rgba(210,235,230,.05)'; g.fillRect(0,(t*46)%h,w,h*.05); if (rand(Math.floor(t*3),7) > .93) { g.fillStyle = 'rgba(0,0,0,.18)'; g.fillRect(0,0,w,h) } veil(g,w,h,.62)
    },20)
    return b.stop
  })

  // ---- Three small screens and papers
  TAREEKH.art('c13_ring',(box,s,c) => { // a dead man calls
    const n = el('div','c13-ring'), a = el('div','c13-ring-face'); for (let i=0;i<3;i++) a.append(el('i')); a.append(el('b',null,'?')); const w = el('div','c13-ring-words'); w.append(el('strong',null,c.t(s.name)),el('span',null,c.t(s.room)),el('small',null,c.t(s.sub))); const row = el('div','c13-ring-keys'), x = el('span','no'), y = el('span','yes'); x.append(TK.icon('phone')); y.append(TK.icon('phone')); row.append(x,y); n.append(a,w,row); box.append(n)
    if (TK.fx.calm() || window.TAREEKH_FAST) return; const id = setInterval(() => { if (n.isConnected) { c.fx.sound('ring'); c.fx.buzz([240,120,240]) } },2600); return () => clearInterval(id)
  })
  TAREEKH.art('c13_phool',(box,s,c) => { // a flower every morning
    const n = el('div','c13-phool'); s.items.forEach((it,i) => { const p = el('figure'), pic = TK.visual(it.art), f = el('figcaption',null,c.t(it.t)); const k = el('span','ticks','✓✓'); f.append(k); p.append(pic,f); p.style.setProperty('--i',i); n.append(p) }); box.append(n)
  })
  TAREEKH.art('c13_form',(box,s) => { // the form, with a real signature on it
    box.classList.add('desk'); const p = TK.paper(s.form); p.classList.add('c13-form'); const NS = 'http://www.w3.org/2000/svg', v = document.createElementNS(NS,'svg'); v.setAttribute('viewBox','0 0 200 70'); v.setAttribute('class','c13-sign')
    for (const [d,w] of [['M8 46 C14 20 24 8 30 14 C37 22 20 40 16 50 M16 32 C30 22 44 22 40 30 C36 38 24 36 24 34 C34 40 44 52 54 44 C62 38 64 30 60 30 C54 30 54 46 64 44 C74 42 76 30 72 32 C66 36 72 46 80 40 C84 36 84 32 82 32 C78 34 80 44 84 42 C88 40 88 52 80 60 C74 66 68 60 78 54 C90 46 100 40 108 32 C114 26 112 44 122 38',2.6],['M4 57 L150 50',1.8]]) { const q = document.createElementNS(NS,'path'); q.setAttribute('d',d); q.setAttribute('stroke-width',w); v.append(q) } p.append(v,el('i','c13-seal')); box.append(p)
  })
})()
