// Chapter 2 · the plays c02_nabz, c02_glass, c02_genda and c02_naam, and the pictures drawn in code. All words come from story.js.
;(() => {
  'use strict'
  const TK = TAREEKH, el = TK.el, t = TK.t
  const clamp = (x,a = 0,b = 1) => Math.max(a,Math.min(b,x)), mix = (a,b,q) => a+(b-a)*q, soft = q => { q = clamp(q); return q*q*(3-2*q) }
  const dice = seed => () => (seed = (seed*16807)%2147483647)/2147483647
  const picture = (id,then) => { const i = TK.photo(id); if (i.complete && i.naturalWidth) Promise.resolve().then(() => then?.()); else i.addEventListener('load',() => then?.()); return i }
  const ready = i => i.complete && i.naturalWidth > 0
  const fit = (cv,box,max = 2) => { const w = box.clientWidth, h = box.clientHeight, d = Math.min(max,window.devicePixelRatio || 1); if (!w || !h) return null; const W = Math.round(w*d), H = Math.round(h*d); if (cv.width !== W || cv.height !== H) { cv.width = W; cv.height = H } return {w,h,d} }

  // ===================================================================== the tent behind the marigolds
  // The world is 1280 x 900. Window on the left, table below, Daksh's crate on the right. One slot is empty until 18:03:41.75.
  const WW = 1280, WH = 900, BASE = 36, HALF = 90
  const FOCUS = {window:[256,505],air:[614,560],crate:[934,690]}
  const PATH = [[38.7,.03,430],[39,.212,446],[39.25,.230,452],[39.5,.246,458],[39.75,.29,470],[40,.36,486],[40.25,.468,506],[40.5,.492,512],[40.75,.514,518],[41,.62,548],[41.25,.726,592],[41.5,.726,658],[41.75,.726,712],[42,.712,636],[42.25,.60,556],[42.5,.46,506],[42.75,.30,466],[43,.16,440],[43.25,.03,430]]
  const LAND = 41.7
  function arm(time) {
    if (time <= PATH[0][0] || time >= PATH.at(-1)[0]) return null
    const i = PATH.findIndex(k => k[0] > time)-1, a = PATH[i], b = PATH[i+1], q = (time-a[0])/(b[0]-a[0])
    return {x:mix(a[1],b[1],q)*WW,y:mix(a[2],b[2],q),rot:-10*soft((time-40.75)/.5)*(1-soft((time-41.75)/.4)),empty:time >= LAND}
  }
  const gust = time => { const hump = (m,w,h) => h*Math.exp(-(((time-m)/w)**2)); return .20+hump(37,.75,.5)+hump(40.4,1.9,1)+hump(43.75,.65,.45) }

  function Tent(onload) {
    const tambu = picture('c02_tambu',onload), khaana = picture('c02_khaana',onload), haath = picture('c02_haath',onload), khaali = picture('c02_khaali',onload), genda = picture('c02_genda',() => { shade(); onload?.() })
    let dark = null
    const shade = () => { dark = document.createElement('canvas'); dark.width = genda.naturalWidth; dark.height = genda.naturalHeight; const g = dark.getContext('2d'); g.drawImage(genda,0,0); g.globalCompositeOperation = 'source-atop'; g.fillStyle = '#1c0803a8'; g.fillRect(0,0,dark.width,dark.height) }
    if (ready(genda)) shade()
    const loaded = () => [tambu,khaana,haath,khaali,genda].every(ready)
    // What the camera saw at one moment, without the flowers.
    function back(g,time) {
      if (!ready(tambu)) { g.fillStyle = '#15181a'; g.fillRect(0,0,WW,WH); return }
      g.drawImage(tambu,0,0,WW,WH)
      if (time >= LAND && ready(khaana)) g.drawImage(khaana,892,699,80,73)
      const a = arm(time), hand = a?.empty ? khaali : haath; if (!a || !ready(hand)) return
      g.save()
      // the arm comes through the window, never through the cloth
      g.beginPath(); g.moveTo(108,274); g.lineTo(403,274); g.lineTo(403,0); g.lineTo(WW,0); g.lineTo(WW,WH); g.lineTo(108,WH); g.closePath(); g.clip()
      if (time > 41 && time < LAND) { g.beginPath(); g.rect(0,0,WW,768); g.rect(0,768,868,WH); g.rect(992,768,WW,WH); g.clip() }
      g.translate(a.x,a.y); g.rotate(a.rot*Math.PI/180); g.drawImage(hand,-853.2/1.5,-389.25/1.5,1022/1.5,693/1.5)
      g.restore()
    }
    // Eleven strands in front, ten darker ones behind them.
    const R = dice(77), HUE = [[0,2,5],[1,4,6],[2,5,0],[3,7,0],[4,6,1]]
    const strand = (x,size,behind,k) => { const set = HUE[(k*3+(behind ? 1 : 0))%5], s = {x,behind,size,off:0,v:0,phase:R()*6.28,heavy:.8+R()*.5,blooms:[]}; let y = -70+R()*60; while (y < WH+520) { const z = size*(.82+R()*.36); s.blooms.push({y,z,dx:(R()-.5)*size*.20,rot:R()*6.28,cell:set[Math.floor(R()*3)]}); y += z*(.60+R()*.14) } return s }
    const strands = [...Array.from({length:10},(_,i) => strand(64+i*128,186,true,i)),...Array.from({length:11},(_,i) => strand(i*128,172,false,i))]
    function open(x,c,amount,wide) { if (!amount) return 0; const d = x-c, a = Math.abs(d), reach = 620, need = HALF+wide; if (a >= reach) return 0; return ((d < 0 ? -1 : 1)*(need+a*(1-need/reach))-d)*amount }
    // dt in ms. push = {x,y,v,on}: the thumb brushing through the flowers.
    function sway(dt,now,power,push) {
      const h = Math.min(40,dt)/1000
      for (const [i,s] of strands.entries()) {
        const A = (5+34*power)*(s.behind ? .7 : 1)*s.heavy, want = A*(Math.sin(now*.00135+i*.6+s.phase*.3)+.45*Math.sin(now*.0031+s.phase))+power*9
        let f = (want-s.off)*46-s.v*6.5
        if (push?.v) f += push.v*2600*Math.exp(-(((s.x-push.x)/190)**2))
        s.v += f*h; s.off = clamp(s.off+s.v*h,-120,120)
      }
    }
    function flowers(g,{gaps = [],push,away = 0,top = 0,bottom = WH} = {}) {
      if (!dark) return
      for (const s of strands) {
        const src = s.behind ? dark : genda; let part = 0; for (const k of gaps) part += open(s.x,k.x,k.o,s.size*(s.behind ? .52 : .47))
        const gone = away*(s.x < WW/2 ? -1 : 1)*(900+Math.abs(s.x-WW/2)*.5)
        for (let i=s.blooms.length-1;i>=0;i--) {
          const b = s.blooms[i]; if (b.y+b.z < top || b.y-b.z > bottom) continue
          const hang = clamp((b.y+110)/WH,0,1.3), reach = soft((b.y+60)/380)
          let x = s.x+b.dx+part*reach+s.off*hang**1.2+gone
          if (push?.on) { const dx = x-push.x, dy = b.y-push.y, q = 1-Math.hypot(dx,dy)/170; if (q > 0) x += (dx < 0 ? -1 : 1)*q*30*push.on }
          const tilt = b.rot+s.off*.0016; g.save(); g.translate(x,b.y); g.rotate(tilt); g.drawImage(src,(b.cell%4)*208,Math.floor(b.cell/4)*208,208,208,-b.z/2,-b.z/2,b.z,b.z); g.restore()
        }
      }
    }
    return {loaded,back,flowers,sway,shade}
  }
  let noise; const weave = new WeakMap()
  function grain(g,W,H,a) { if (!noise) { noise = document.createElement('canvas'); noise.width = noise.height = 160; const n = noise.getContext('2d'), d = n.createImageData(160,160); for (let i=0;i<d.data.length;i+=4) { const v = Math.random()*255; d.data[i] = d.data[i+1] = d.data[i+2] = v; d.data[i+3] = 255 } n.putImageData(d,0,0) } g.save(); g.setTransform(1,0,0,1,0,0); g.globalAlpha = a; g.globalCompositeOperation = 'overlay'; const p = weave.get(g) || g.createPattern(noise,'repeat'); weave.set(g,p); g.translate(-Math.floor(Math.random()*160),-Math.floor(Math.random()*160)); g.fillStyle = p; g.fillRect(0,0,W+160,H+160); g.restore() }
  const stampAt = time => { const s = Math.floor(time), q = Math.round((time-s)*100); return '18:03:'+String(s).padStart(2,'0')+'.'+String(q).padStart(2,'0') }
  // Three moments beside each other: window, air, crate. grow 0 = slits, 1 = the whole picture.
  const BANDS = [{c:256,a:0,b:446,t:39.25},{c:614,a:446,b:790,t:40.5},{c:934,a:790,b:WW,t:41.5}]
  function composite(g,tent,{grow = 1,lit = [1,1,1],times} = {}) {
    BANDS.forEach((k,i) => {
      const x0 = mix(k.c-HALF,k.a,grow), x1 = mix(k.c+HALF,k.b,grow); g.save(); g.beginPath(); g.rect(x0,-2000,x1-x0,4000); g.clip(); tent.back(g,times ? times[i] : k.t)
      g.fillStyle = 'rgba(6,8,10,'+(.72*(1-lit[i]))+')'; g.fillRect(x0,-10,x1-x0,WH+20); g.restore()
      g.fillStyle = 'rgba(255,236,204,'+(.25+.6*lit[i])+')'; for (const x of [x0,x1]) if (x > 3 && x < WW-3) g.fillRect(x-1.6,-10,3.2,WH+20)
    })
  }
  const chevrons = (g,a,y = 236) => { g.save(); g.globalAlpha = a; g.strokeStyle = '#ffd27d'; g.lineWidth = 9; g.lineCap = g.lineJoin = 'round'; g.shadowColor = '#000'; g.shadowBlur = 10; for (const x of [446,790]) for (const d of [-14,12]) { g.beginPath(); g.moveTo(x+d-9,y-20); g.lineTo(x+d+11,y); g.lineTo(x+d-9,y+20); g.stroke() } g.restore() }

  // The still of the three moments, for the scene after the play.
  TAREEKH.art('c02_hand',box => {
    box.classList.add('c02-tv'); const cv = el('canvas','c02-cv'); box.append(cv); const g = cv.getContext('2d')
    const marks = BANDS.map(k => { const b = el('b','c02-when',stampAt(k.t)); box.append(b); return b })
    const draw = () => {
      const f = fit(cv,box); if (!f) return; const s = f.w/WW, y0 = Math.max(0,(f.h-Math.min(f.h,WH*s))*.5), cut = Math.max(0,WH*s-f.h)
      g.setTransform(1,0,0,1,0,0); g.fillStyle = '#07090a'; g.fillRect(0,0,cv.width,cv.height); g.setTransform(s*f.d,0,0,s*f.d,0,(y0-cut)*f.d); g.save(); g.beginPath(); g.rect(0,0,WW,WH); g.clip(); composite(g,tent); chevrons(g,1); g.restore(); grain(g,cv.width,cv.height,.16)
      marks.forEach((m,i) => { m.style.left = (BANDS[i].a/WW*100+1.6)+'%'; m.style.top = Math.max(y0,0)+8+'px' })
    }
    const tent = Tent(() => draw()), ro = new ResizeObserver(draw); ro.observe(box); draw(); return () => ro.disconnect()
  })
  // Nine minutes of flowers, run fast.
  TAREEKH.art('c02_phool',(box,spec,{fx}) => {
    box.classList.add('c02-tv','c02-warm'); const cv = el('canvas','c02-cv'), cam = el('b','c02-cam','CAM 4'), clock = el('b','c02-clock','17:59:02'); box.append(cv,cam,clock); const g = cv.getContext('2d'); let id, last = 0, t0
    const frame = now => {
      if (!cv.isConnected && last) return
      id = fx.calm() ? 0 : requestAnimationFrame(frame); if (now-last < 30) return; t0 ??= now; tent.sway(last ? now-last : 16,now,.55+.4*Math.sin(now/2300)); last = now
      const f = fit(cv,box,1.5); if (!f) return; const s = Math.max(f.w/WW,f.w < f.h ? f.w/820 : 0); g.setTransform(1,0,0,1,0,0); g.fillStyle = '#0d0603'; g.fillRect(0,0,cv.width,cv.height); g.setTransform(s*f.d,0,0,s*f.d,0,0); tent.flowers(g,{bottom:f.h/s}); grain(g,cv.width,cv.height,.18)
      const sec = 17*3600+59*60+2+Math.floor((now-t0)/1000*36)%540; clock.textContent = [sec/3600,sec/60%60,sec%60].map(x => String(Math.floor(x)).padStart(2,'0')).join(':')
    }
    const tent = Tent(() => { if (fx.calm()) { last = 0; frame(60) } }); id = requestAnimationFrame(frame); return () => cancelAnimationFrame(id)
  })

  TAREEKH.play('c02_genda',api => {
    const {frame,controls,data:d,button} = api, page = frame.closest('.t-page'), good = d.gaps.filter(x => x.ok), at = {wall:.45*WW,window:256,air:614,crate:934,cloth:.40*WW}
    const wrap = el('div','c02-play'), view = el('div','c02-view'), cv = el('canvas','c02-cv'), film = el('div','c02-film'); view.append(cv); wrap.append(view); frame.append(wrap)
    const cam = el('b','c02-cam',d.cam), clock = el('b','c02-clock'), thumb = el('i','c02-thumb'); view.append(cam,clock,thumb); const g = cv.getContext('2d',{alpha:false})
    let step = clamp(api.part.step ?? d.start ?? 0,0,d.steps), pos = step, seen = step, kept = [...api.part.kept || []], shut = 0, over = false, last = 0, dead = false, final = null
    const push = {x:0,y:0,v:0,on:0,want:0}, timeAt = p => BASE+p*d.step
    // ---- film strip with three empty frames
    const title = el('small',null,t(d.kept)); film.append(title); const cells = good.map(k => { const b = el('span','c02-cell'); b.append(el('canvas'),el('small')); film.append(b); return b })
    const home = () => { const tall = frame.clientHeight/frame.clientWidth > .62; if (tall && film.parentNode !== wrap) wrap.append(film); if (!tall && film.parentNode !== controls) controls.prepend(film) }
    // ---- time bar, arrows, button
    const row = el('div','k-row c02-row'), back = button('t-tool','<',() => jump(step-1),'left'), next = button('t-tool','>',() => jump(step+1),'right'), mid = el('div','c02-bar'), wind = el('canvas','c02-wind'), range = el('input','t-range')
    Object.assign(range,{type:'range',min:0,max:d.steps,step:1}); range.setAttribute('aria-label',t(api.scene.goal)); range.oninput = () => { busy(); go(+range.value) }; range.onchange = save; mid.append(wind,range); row.append(back,mid,next)
    const keep = button('t-choice main c02-keep',t(d.button),() => press(),'eye'); keep.append(el('span',null,t(d.button))); controls.append(row,keep)
    function save() { api.save({step,kept}) }
    function busy() { page?.classList.add('c02-busy'); thumb.hidden = true }
    const openAt = (k,p) => { const [a,b] = k.at, far = p < a ? a-p : p > b ? p-b : 0; return far <= .05 ? 1 : far >= 1.8 ? 0 : (1-far/1.8)**1.9 }
    const here = () => d.gaps.find(k => step >= k.at[0] && step <= k.at[1])
    function go(n,float) {
      const was = step; pos = clamp(float ?? n,0,d.steps); step = Math.round(pos); shut = 0
      if (step !== was) { api.sound('tick'); const k = here(), before = d.gaps.find(x => was >= x.at[0] && was <= x.at[1]); if (k && k !== before) api.buzz(14) }
      paint()
    }
    function jump(n) { busy(); go(n); save() }
    function paint() {
      range.value = step; range.style.setProperty('--spent',step/d.steps*100+'%'); clock.textContent = stampAt(timeAt(step))
      const k = here(); keep.disabled = over || !!k && kept.includes(k.id); keep.classList.toggle('ready',!!k && !kept.includes(k.id))
    }
    function press() {
      if (over || dead) return
      busy(); const k = here()
      if (!k) { api.sound('tick'); return api.say(d.closed) }
      if (kept.includes(k.id)) return
      if (!k.ok) { api.miss(k.why,{quiet:true}); api.sound('paper'); api.buzz(12); shut = 1; return }
      const i = good.indexOf(k); kept.push(k.id); save(); api.sound('shutter'); api.buzz(20); api.say(k.t); flash(); still(i,true); paint()
      if (kept.length === good.length) { over = true; paint(); page?.classList.add('c02-over'); api.fast || api.calm ? end() : api.later(end,520) }
    }
    function flash() { if (api.fast || api.calm) return; const f = el('i','c02-flash'); view.append(f); setTimeout(() => f.remove(),160) }
    // ---- one kept frame: cut from the recording with the flowers still at its sides
    function still(i,fly) {
      const k = good[i], c = cells[i], cc = c.querySelector('canvas'); c.querySelector('small').textContent = ':'+stampAt(BANDS[i].t).slice(6); const f = fit(cc,c); c.classList.add('on'); if (!f) return
      const w = 330, s = f.w/w, [fx,fy] = FOCUS[k.id], q = cc.getContext('2d'); q.setTransform(s*f.d,0,0,s*f.d,-(fx-w/2)*s*f.d,-(fy-f.h/s/2)*s*f.d); tent.back(q,BANDS[i].t); tent.flowers(q,{gaps:[{x:at[k.id],o:1}]}); grain(q,cc.width,cc.height,.14)
      if (!fly || api.fast || api.calm) return
      const v = view.getBoundingClientRect(), r = c.getBoundingClientRect(), scale = v.width/WW, x = v.x+(fx-w/2)*scale, y = v.y+(fy-off)*scale-r.height/2; c.animate([{transform:'translate('+(x-r.x)+'px,'+(y-r.y)+'px) scale('+w*scale/r.width+')',zIndex:6},{transform:'none',zIndex:6}],{duration:430,easing:'cubic-bezier(.5,0,.2,1)'})
    }
    // ---- drawing
    let off = 0
    function draw(now) {
      const f = fit(cv,view); if (!f) return
      const s = Math.max(f.w/WW,f.h/WH), ox = (f.w-WW*s)/2; off = WH-f.h/s
      g.setTransform(s*f.d,0,0,s*f.d,ox*f.d,-off*s*f.d)
      if (final != null) {
        const q = now-final, away = soft(q/760), grow = soft((q-260)/620), lit = [0,1,2].map(i => soft((q-880-i*430)/260)), run = (a,b,i,l) => mix(a,b,clamp((q-880-i*430)/l))
        g.fillStyle = '#060809'; g.fillRect(0,0,WW,WH); if (away < 1) { g.save(); tent.back(g,43.9); g.fillStyle = 'rgba(6,8,9,'+.8*away+')'; g.fillRect(0,0,WW,WH); g.restore() }
        composite(g,tent,{grow,lit,times:[run(39,39.5,0,420),run(40.25,40.75,1,420),run(41.25,LAND+.05,2,560)]}); if (away < 1) tent.flowers(g,{away,top:off}); chevrons(g,lit[2]*.95,off+128)
      } else {
        const p = seen, gaps = d.gaps.map(k => ({x:at[k.id],o:openAt(k,p)*(1-shut)})).filter(k => k.o > .004)
        tent.back(g,timeAt(p)); tent.flowers(g,{gaps,push:push.on > .02 ? push : null,top:off})
        for (const id of kept) { const b = BANDS[good.findIndex(k => k.id === id)]; g.save(); g.shadowColor = '#000c'; g.shadowBlur = 16*s*f.d; g.fillStyle = '#000'; g.fillRect(b.c-HALF+8,off,HALF*2-16,WH); g.shadowBlur = 0; g.beginPath(); g.rect(b.c-HALF+8,off,HALF*2-16,WH); g.clip(); tent.back(g,b.t); g.restore(); g.fillStyle = '#ffeccc'; g.fillRect(b.c-HALF+6,off,3,WH); g.fillRect(b.c+HALF-9,off,3,WH) }
      }
      grain(g,cv.width,cv.height,.13)
    }
    function end() {
      if (dead) return; api.say(null)
      const settle = () => { dead = true; final = -1e6; draw(1e6); page?.classList.add('c02-done'); clock.textContent = stampAt(41.75) }
      if (api.fast || api.calm) { settle(); api.later(() => api.win(),700); return }
      final = performance.now(); api.sound('whoosh')
      ;[0,1].forEach(i => api.later(() => { api.sound('click'); clock.textContent = stampAt(BANDS[i].t) },900+i*430)); api.later(() => { clock.textContent = stampAt(41.75); api.sound('latch'); api.buzz([18,30,46]) },900+860+520)
      api.later(() => { settle(); api.slam(d.done) },2420); api.later(() => api.win(),3450)
    }
    const tent = Tent(() => { if (tent) { good.forEach((k,i) => { if (kept.includes(k.id)) still(i) }); draw(performance.now()) } })
    api.raf(now => {
      const dt = last ? now-last : 16; if (dt < 15) return
      const quiet = !push.want && Math.abs(seen-pos) < .01 && final == null && !shut; if (quiet && dt < 30) return
      last = now; seen += (pos-seen)*Math.min(1,dt/45); push.on += (push.want-push.on)*Math.min(1,dt/110); if (shut) { shut = Math.max(0,shut-dt/1900) }
      if (!api.calm) tent.sway(dt,now,final != null ? 1 : gust(timeAt(seen))*.8,push); push.v *= .72; if (!dead) draw(now)
    })
    // ---- the thumb: 9 px is one step, a tap keeps what you see
    let from = null
    view.tabIndex = 0; view.setAttribute('role','slider'); view.setAttribute('aria-label',t(api.scene.goal))
    view.onpointerdown = e => { if (over) return; view.setPointerCapture(e.pointerId); from = {x:e.clientX,p:pos,at:e.timeStamp,far:0,lx:e.clientX,lt:e.timeStamp}; place(e); push.want = 1 }
    const place = e => { const r = view.getBoundingClientRect(), s = Math.max(r.width/WW,r.height/WH); push.x = (e.clientX-r.x-(r.width-WW*s)/2)/s; push.y = (e.clientY-r.y)/s+off; return s }
    view.onpointermove = e => { if (!from) return; const dx = e.clientX-from.x; from.far = Math.max(from.far,Math.abs(dx)); const s = place(e), dt = Math.max(8,e.timeStamp-from.lt); push.v = clamp((e.clientX-from.lx)/s/dt,-6,6); from.lx = e.clientX; from.lt = e.timeStamp; if (from.far > 5) { busy(); go(0,from.p+dx/9) } }
    view.onpointerup = view.onpointercancel = e => { if (!from) return; const tap = from.far <= 5 && e.type === 'pointerup' && e.timeStamp-from.at < 500; from = null; push.want = 0; go(step); save(); if (tap) press() }
    view.onkeydown = e => { const k = {ArrowLeft:-1,ArrowRight:1}[e.key]; if (k) { e.preventDefault(); jump(step+k) } else if (e.key === 'Enter' || e.key === ' ') { e.preventDefault(); e.stopPropagation(); press() } }
    // ---- how windy it is, along the time bar
    const breeze = () => { const f = fit(wind,wind); if (!f) return; const q = wind.getContext('2d'); q.setTransform(f.d,0,0,f.d,0,0); q.clearRect(0,0,f.w,f.h); q.beginPath(); q.moveTo(0,f.h); for (let x=0;x<=f.w;x+=2) { const p = x/f.w*d.steps, a = gust(timeAt(p)); q.lineTo(x,f.h-1-(f.h-3)*a*.72*(.82+.18*Math.sin(x*.9))) } q.lineTo(f.w,f.h); q.fillStyle = '#efbd7238'; q.fill() }
    const ro = new ResizeObserver(() => { home(); breeze(); good.forEach((k,i) => { if (kept.includes(k.id)) still(i) }); if (dead) draw(1e6) }); ro.observe(frame); ro.observe(wind)
    home(); paint(); if (kept.length || step) busy()
    if (kept.length === good.length) { over = true; paint(); page?.classList.add('c02-over'); if (api.part.solved) { dead = true; final = -1e6; requestAnimationFrame(() => draw(1e6)); page?.classList.add('c02-done') } else end() }
    return {solve() { for (const k of good) { if (kept.includes(k.id)) continue; jump(Math.round((k.at[0]+k.at[1])/2)); press() } },stop() { ro.disconnect() }}
  })

  // ===================================================================== your pulse, under your own finger
  TAREEKH.play('c02_nabz',api => {
    const {frame,controls,data:d} = api, N = d.words.length, pic = api.visual(api.scene.art), said = el('div','c02-said'), words = d.words.map(x => { const b = el('b',null,t(x)); said.append(b); return b }); pic.classList.add('c02-gaze'); frame.append(pic,said)
    const pad = el('div','c02-nabz'), cv = el('canvas','c02-cv'), dot = el('i','c02-dot'), tip = el('span','c02-tip',t(d.tip)); pad.append(cv,dot,tip); pad.tabIndex = 0; pad.setAttribute('role','button'); pad.setAttribute('aria-label',t(d.tip)); controls.append(pad)
    let p = api.part.word || 0, down = false, auto = false, at = [0,0], away = 0, last = 0, clock = 0, kick = 0, kv = 0, over = false, tries = api.part.misses || 0, rang = false, x = .5, y = .5
    const show = () => { words.forEach((b,i) => b.classList.toggle('on',over || p > i || down && p >= i)); pic.style.scale = 1+Math.min(1,p/N)*.17 }
    const start = () => { if (over) return; down = true; away = 0; last = 0; tip.hidden = true; pad.classList.add('on'); api.say(null); api.pulse(true); jump() }
    const jump = () => { kv = (Math.floor(p)%2 ? -1 : 1)*(2.6+Math.floor(p)*.7)*.84**tries; api.sound('heart'); api.buzz(26) }
    const lose = () => { down = auto = false; tries++; p = Math.floor(p); rang = rang && p > 1; pad.classList.remove('on'); tip.hidden = false; api.pulse(false); api.save({word:p}); api.miss(d.slip); show() }
    const end = () => { if (over) return; over = true; down = false; p = N; api.pulse(false); pad.classList.remove('on'); pad.classList.add('done'); show(); api.sound('breath'); api.win() }
    const place = e => { const r = pad.getBoundingClientRect(); at = [e.clientX-r.x,e.clientY-r.y] }
    pad.onpointerdown = e => { if (over) return; const w = pad.clientWidth, h = pad.clientHeight; place(e); if (Math.hypot(at[0]-x*w,at[1]-y*h) > 62) return api.sound('tick'); pad.setPointerCapture(e.pointerId); start() }
    pad.onpointermove = e => { if (down) place(e) }; pad.onpointerup = pad.onpointercancel = () => { if (down && !auto) lose() }; pad.oncontextmenu = e => e.preventDefault()
    pad.onkeydown = e => { if ((e.key === 'Enter' || e.key === ' ') && !e.repeat) { e.preventDefault(); auto = true; start() } }; pad.onkeyup = e => { if (auto && (e.key === 'Enter' || e.key === ' ')) lose() }
    api.raf(now => {
      const dt = Math.min(50,last ? now-last : 16)/1000; last = now; const f = fit(cv,pad); if (!f) return; const {w,h,d:q} = f
      if (down) {
        clock += dt; const was = Math.floor(p); p += dt/d.each; if (p >= N) return end(); if (Math.floor(p) !== was) { api.save({word:Math.floor(p)}); jump() } show()
        if (!rang && p > N-.55) { rang = true; api.sound('buzz'); api.buzz([90,60,90]); api.say(d.buzz) }
        kv += (-70*kick-7*kv)*dt; kick += kv*dt; const A = (.55+.45*p/N)*.84**tries*(api.calm ? .4 : 1)
        x = clamp(.5+A*(.23*Math.sin(clock*1.75)+.10*Math.sin(clock*3.1+1))+kick*1.25,.1,.9); y = clamp(.5+A*.21*Math.sin(clock*2.5+.6)-Math.abs(kick)*.8,.24,.76)
        if (!auto) { away = Math.hypot(at[0]-x*w,at[1]-y*h) > 48+7*tries ? away+dt : 0; if (away > .3) return lose() }
      } else { clock += dt*.6; kick = kv = 0; x += (.5-x)*.2; y += (.5-y)*.2 }
      dot.style.transform = 'translate('+(x*w-32)+'px,'+(y*h-32)+'px)'
      const g = cv.getContext('2d'); g.setTransform(q,0,0,q,0,0); g.clearRect(0,0,w,h); g.lineWidth = 2; g.lineJoin = 'round'; g.strokeStyle = down ? '#ff6a50' : '#efbd7299'; g.beginPath(); const rate = down ? 1.5+p*.34 : 1.05
      for (let i=0;i<=w;i+=2) { const u = ((clock*rate-(w-i)/w*3.2)%1+1)%1, z = u < .06 ? u/.06*-.25 : u < .11 ? -.25+(u-.06)/.05*1.25 : u < .17 ? 1-(u-.11)/.06*1.5 : u < .23 ? -.5+(u-.17)/.06*.5 : u > .4 && u < .56 ? .18*Math.sin((u-.4)/.16*Math.PI) : 0; g[i ? 'lineTo' : 'moveTo'](i,h*.5-z*h*(down ? .34 : .2)) }
      g.stroke()
    })
    show(); return {solve() { p = N; end() },stop() { api.pulse(false) }}
  })

  // ===================================================================== two glasses of tea and a man with his back to you
  // While he talks he looks out of the window. When he stops, his shadow comes over the table.
  TAREEKH.play('c02_glass',api => {
    const {frame,controls,data:d,button} = api, page = frame.closest('.t-page'), table = el('div','c02-table'), him = TK.photo('c02_saaya','c02-him'), LIMIT = 66
    const glass = i => { const n = el('div','c02-pyaala'); n.append(el('i'),TK.photo('c02_chai'),el('b',null,t(d.tags[i]))); return n }, two = [glass(0),glass(1)], ring = el('i','c02-ghumao')
    table.append(TK.photo('c02_lakdi','c02-lakdi'),ring,...two,him); frame.append(table); table.tabIndex = 0; table.setAttribute('role','slider'); table.setAttribute('aria-label',t(api.scene.goal))
    const bol = el('div','c02-bol'), row = el('div','k-two c02-do'); row.append(...[0,1].map(i => button('t-choice',t(api.scene.actions[i].label),() => api.choose(i)))); controls.append(bol,row)
    let turn = api.part.turn || 0, seen = turn, grab = null, phase = 'away', left = 2.8, line = 0, words = 0, shade = 0, from = 0, slop = 0, last = 0, back = false, over = false, drops = 0, caught = api.part.caught || 0
    const speak = pair => { bol.replaceChildren(); if (pair) { const n = api.copy([pair]); n.firstChild.classList.add('in'); bol.append(n); api.sound('voice') } }
    const go = (to,sec) => { phase = to; left = sec; if (to === 'away') speak(d.away[line < d.away.length ? line : 1+(line-1)%(d.away.length-1)]), line++; if (to === 'warn') { bol.replaceChildren(); api.sound('step'); api.buzz(18) } if (to === 'look') { from = turn; speak(d.look[words++%d.look.length]) } api.pulse(to !== 'away' && Math.abs(turn) > 8) }
    const angle = e => { const r = table.getBoundingClientRect(), x = (e.clientX-r.x)/r.width-.5, y = ((e.clientY-r.y)/r.height-.54)*r.height/r.width; return {a:Math.atan2(y,x)*180/Math.PI,far:Math.hypot(x,y),x:e.clientX/r.width} }
    table.onpointerdown = e => { if (over || back) return; table.setPointerCapture(e.pointerId); const q = angle(e); grab = {...q,flat:q.far < .1}; ring.hidden = true; page?.classList.add('c02-busy'); api.sound('click') }
    table.onpointermove = e => { if (!grab || over || back) return; const q = angle(e); let m = grab.flat || q.far < .07 ? (q.x-grab.x)*190 : ((q.a-grab.a+540)%360)-180; if (Math.abs(m) > 60) m = 0; Object.assign(grab,q); turn = clamp(turn+m,-180,180) }
    table.onpointerup = table.onpointercancel = () => { if (!grab) return; grab = null; api.save({turn:Math.round(turn)}) }
    table.onkeydown = e => { const k = {ArrowLeft:-7,ArrowRight:7}[e.key]; if (k && !over && !back) { e.preventDefault(); ring.hidden = true; turn = clamp(turn+k,-180,180) } }
    function saw() {
      caught++; api.save({caught}); grab = null; api.sound('sting'); api.buzz([60,40,60]); api.shake()
      if (caught > 1) { over = true; api.pulse(false); shade = 1; set(); api.later(() => api.choose(2),900); return }
      bol.replaceChildren(); api.miss(d.caught,{quiet:true}); back = true; phase = 'look'; left = 1.7
    }
    function spill() { slop = 0; const n = el('i','c02-boond'), g = two[0], r = 9+Math.random()*7; n.style.left = g.offsetLeft+g.offsetWidth*(.1+Math.random()*.8)+'px'; n.style.top = g.offsetTop+g.offsetHeight*.86+'px'; n.style.width = r*1.5+'px'; n.style.height = r+'px'; if (drops++ < 6) table.insertBefore(n,two[0]); api.sound('water'); if (phase === 'away') { api.say(d.spill); go('warn',.55) } }
    function done() { if (over) return; over = true; grab = null; api.pulse(false); turn = turn < 0 ? -180 : 180; phase = 'away'; shade = 0; table.classList.add('done'); set(); api.say(null); bol.replaceChildren(); api.sound('latch'); api.buzz(24); api.later(() => api.win(),api.fast ? 10 : 900) }
    function set() {
      const w = table.clientWidth, h = table.clientHeight; if (!w) return; const size = Math.min(w*.28,h*.35)
      two.forEach((n,i) => { const a = (90+turn+i*180)*Math.PI/180, s = Math.sin(a), k = .86+.14*(s+1)/2, z = size*k; n.style.width = z+'px'; n.style.transform = 'translate('+(w*.5+Math.cos(a)*Math.min(w*.29,h*.5)-z/2)+'px,'+(h*.455+s*h*.225-z*.58)+'px)'; n.style.zIndex = s > 0 ? 3 : 2 })
      const H = Math.min(w*1.02,h*1.18); him.style.width = H+'px'; him.style.opacity = .28+.56*shade; him.style.transform = 'translate('+(w*.5-H*.5-(1-shade)*w*.62)+'px,'+(-h*.1-(1-shade)*h*.34)+'px)'; table.style.setProperty('--dim',shade)
    }
    api.raf(now => {
      const dt = Math.min(60,last ? now-last : 16)/1000; last = now; if (over) return
      if (back) { from = 0; turn *= Math.max(0,1-dt*5); if (Math.abs(turn) < .6) { turn = 0; if (left < .4) back = false } }
      const moved = Math.abs(turn-seen); seen = turn; if (!back) { slop = Math.max(0,slop+moved-LIMIT*dt); if (slop > 20) spill() }
      left -= dt; shade = clamp(shade+(phase === 'away' ? -dt/.55 : dt/.5))
      if (left <= 0) { if (phase === 'away') go('warn',.55); else if (phase === 'warn') go('look',1.5+Math.random()*.7); else { back = false; go('away',2+Math.random()*.9) } }
      if (phase === 'look' && !back && Math.abs(turn-from) > 6) return saw()
      if (phase !== 'look' && Math.abs(turn) >= 163) return done()
      set()
    })
    const ro = new ResizeObserver(() => set()); ro.observe(table); set(); if (!api.fast) speak(d.away[line]); line++; if (api.part.solved) { over = true; turn = 180; set() }
    return {solve() { ring.hidden = true; done() },stop() { ro.disconnect(); api.pulse(false) }}
  })

  // ===================================================================== the blank
  function form(d) { const p = el('div','c02-form'), line = el('div','c02-line'), ink = el('span','c02-ink'), cur = el('i','c02-cur'); line.append(ink,cur); p.append(el('b','c02-label',t(d.blank)),line); return {p,line,ink,cur} }

  TAREEKH.play('c02_naam',api => {
    const {frame,controls,data:d,button} = api, page = frame.closest('.t-page'), timed = TK.debug?.db?.().timer !== false, {p,ink,cur} = form(d); frame.append(p)
    let left = api.part.left ?? d.sec, spent = api.part.spent || 0, last = 0, done = false, text = [], idle, fade, turn = api.part.turn || 0, pulsing = false
    const seen = new Set(api.part.seen || [])
    // ---- thin ring, counting up to 23:41
    const NS = 'http://www.w3.org/2000/svg', ring = el('div','c02-ring'), svg = document.createElementNS(NS,'svg'), now = el('b'); svg.setAttribute('viewBox','0 0 40 40'); const arcs = ['bg','fg'].map(c => { const a = document.createElementNS(NS,'circle'); for (const [k,v] of [['cx',20],['cy',20],['r',17],['class',c],['pathLength',100]]) a.setAttribute(k,v); svg.append(a); return a }); ring.append(svg,now); p.append(ring)
    const note = el('p','c02-note'), kunal = el('p','c02-kunal'), sum = el('ul','c02-sum'), leave = button('c02-leave',t(d.leave),() => stop()); note.setAttribute('role','status'); leave.hidden = true; kunal.hidden = true; p.append(note,kunal,sum,leave)
    const look = el('div','c02-look'); look.hidden = true; frame.append(look); let shown = null, undo = null
    // ---- three places to look
    const row = el('div','c02-places'), cards = d.places.map(x => {
      const b = button('c02-place',t(x.t),() => shown === x ? close() : show(x)); b.prepend(x.lines ? api.face(api.person('philo')) : TK.icon(x.paper ? 'book' : 'eye')); b.append(TK.icon('check')); b.classList.toggle('new',!!x.lines && !seen.has(x.id)); b.classList.toggle('seen',seen.has(x.id)); row.append(b); return b })
    // ---- the keyboard: our own, so the phone's keyboard never covers the clock
    const keys = el('div','c02-keys'); for (const r of ['qwertyuiop','asdfghjkl','zxcvbnm<']) { const n = el('div'); for (const k of r) { const b = el('button',k === '<' ? 'del' : ''); b.type = 'button'; if (k === '<') { b.append(TK.icon('del')); b.setAttribute('aria-label','delete') } else b.textContent = k.toUpperCase(); b.onpointerdown = e => { e.preventDefault(); key(k) }; b.onclick = e => { if (!e.detail) key(k) }; n.append(b) } keys.append(n) }
    controls.append(row,keys)
    function key(k) {
      if (done) return
      if (shown) close(); clearTimeout(idle); if (fade) { clearInterval(fade); fade = null; text = []; ink.replaceChildren() }
      if (k === '<') { text.pop(); ink.lastChild?.remove() } else if (text.length < 10) { const c = text.length ? k : k.toUpperCase(); text.push(c); ink.append(el('span',null,c)) }
      api.sound('type'); api.buzz(6); note.classList.remove('on'); cur.classList.add('busy'); idle = setTimeout(() => { if (frame.isConnected) doubt() },api.fast ? 20 : 1300)
    }
    // Every name goes the same way. Nothing here says right or wrong.
    function doubt() {
      cur.classList.remove('busy'); if (!text.length || done) return
      if (text.length > 1) { note.textContent = t(d.doubt[turn%d.doubt.length]).replace('{x}',text.join('')); note.classList.add('on'); turn++; api.save({turn}) }
      const spans = [...ink.children]; fade = setInterval(() => { const s = spans.pop(); if (!s) { clearInterval(fade); fade = null; text = []; ink.replaceChildren(); return } s.classList.add('gone'); if (text.length > 1) api.sound('type') },api.calm ? 30 : 120)
    }
    function show(x) {
      if (done) return; close(); shown = x; const i = d.places.indexOf(x); cards[i].setAttribute('aria-expanded','true'); cards[i].classList.remove('new'); cards[i].classList.add('seen'); seen.add(x.id); api.save({seen:[...seen]}); api.sound(x.lines ? 'note' : 'paper'); api.buzz(10)
      look.className = 'c02-look '+x.id; const say = x.say && el('p','c02-say',t(x.say))
      if (x.paper) { const n = api.paper(x.paper); look.append(n,say); say.classList.add('on') }
      else if (x.lines) { const box = el('div','c02-chat'), put = l => { const s = t(l), k = s.indexOf('|'), b = el('p',null,s.slice(k+1)); box.append(b); api.sound('note') }; const h = el('header'); h.append(api.face(api.person('philo')),el('b',null,t(api.person('philo').name))); look.append(h,box); put(x.lines[0]); const id = setTimeout(() => put(x.lines[1]),api.fast ? 10 : 900); undo = () => clearTimeout(id) }
      else { look.append(say); undo = memory(look,x.art,() => say.classList.add('on'),api) }
      const off = button('c02-x',t(TK.words.close),() => close(),'exit'); look.append(off); look.hidden = false; free()
    }
    function close() { if (!shown) return; undo?.(); undo = null; const i = d.places.indexOf(shown); cards[i].setAttribute('aria-expanded','false'); shown = null; look.hidden = true; look.replaceChildren() }
    const free = () => { if (seen.size === d.places.length || spent >= 25 || !timed) leave.hidden = false }
    const face = () => { const sec = Math.min(d.sec,Math.ceil(d.sec-left)); now.textContent = left <= 0 ? '23:41:00' : '23:40:'+String(Math.min(59,sec)).padStart(2,'0'); arcs[1].style.strokeDashoffset = 100-(1-left/d.sec)*100 }
    // ---- one minute
    api.raf(x => {
      const dt = Math.min(120,last ? x-last : 0)/1000; last = x; if (done) return
      const was = Math.floor(spent); spent += dt; if (timed) left = Math.max(0,left-dt)
      face(); if (Math.floor(spent) !== was) { api.save({left,spent}); free() }
      if (timed && left <= 20 && !pulsing) { pulsing = true; api.pulse(1000); p.classList.add('late') }
      if (timed && left <= 12) { kunal.hidden = false; const s = t(left <= 6 ? d.stop : d.almost); if (kunal.textContent !== s) { kunal.textContent = s; kunal.classList.toggle('typing',left > 6); if (left > 6) api.buzz(10) } }
      if (left <= 0) stop()
    })
    // ---- the only loud thing is that the cursor stops
    function stop() {
      if (done) return; done = true; close(); clearTimeout(idle); clearInterval(fade); text = []; api.pulse(false); TK.fx.mood('')
      cur.classList.remove('busy'); cur.classList.add('dead'); ink.replaceChildren(); note.classList.remove('on'); kunal.hidden = true; leave.hidden = true; p.classList.remove('late'); p.classList.add('still'); page?.classList.add('c02-still'); [...keys.querySelectorAll('button'),...cards].forEach(b => { b.disabled = true })
      if (left > 0) now.textContent = '23:41:00'; arcs[1].style.strokeDashoffset = 0
      ;(d.sum || []).forEach((x,i) => { const li = el('li',null,t(x)); sum.append(li); api.later(() => li.classList.add('on'),1200+i*620) })
      api.later(() => api.win({set:{n_naam:Math.max(1,Math.round(spent))}}),1200+(d.sum || []).length*620+900)
    }
    const typed = e => { if (done || e.ctrlKey || e.metaKey || e.altKey || document.querySelector('.t-sheet[open]')) return; if (/^[a-z]$/i.test(e.key)) { e.stopPropagation(); key(e.key.toLowerCase()) } else if (e.key === 'Backspace') { e.preventDefault(); e.stopPropagation(); key('<') } }
    window.addEventListener('keydown',typed,true); face(); free(); if (api.part.solved) { done = true; cur.classList.add('dead'); p.classList.add('still'); leave.hidden = true; page?.classList.add('c02-still'); now.textContent = '23:41:00'; for (const x of d.sum || []) sum.append(el('li','on',t(x))) }
    return {solve() { for (const x of d.places) show(x); close(); leave.hidden = false; leave.click() },stop() { window.removeEventListener('keydown',typed,true); clearTimeout(idle); clearInterval(fade); undo?.() }}
  })
  // An old, blurred picture. You think somebody is sitting there. Rub it sharp and the bench is empty.
  function memory(box,a,then,api) {
    const base = el('canvas','c02-cv'), fog = el('canvas','c02-cv fog'), hint = el('i','c02-thumb rub'); box.prepend(base,fog,hint); const hit = new Set(); let down = false, over = false, size
    const crop = (g,W,H) => { const iw = img.naturalWidth, ih = img.naturalHeight, s = Math.max(W/iw,H/ih)*(a.zoom || 1), w = W/s, h = H/s, x = (iw-w)*(a.x ?? 50)/100, y = (ih-h)*(a.y ?? 50)/100; g.drawImage(img,x,y,w,h,0,0,W,H); g.save(); g.globalCompositeOperation = 'color'; g.fillStyle = '#8d6a3e'; g.globalAlpha = .82; g.fillRect(0,0,W,H); g.restore(); return (u,v) => [(u*iw-x)*s,(v*ih-y)*s,s*iw] }
    const paint = () => {
      const f = size = fit(base,box); if (!f || !ready(img)) return; fog.width = base.width; fog.height = base.height; const W = base.width, H = base.height; crop(base.getContext('2d'),W,H)
      const big = document.createElement('canvas'); big.width = W; big.height = H; const g = big.getContext('2d'), P = crop(g,W,H), [x,y,s] = P(.375,.60); const blob = (c,dx,dy,rx,ry,r = 0) => { g.fillStyle = c; g.beginPath(); g.ellipse(x+dx*s,y+dy*s,rx*s,ry*s,r,0,7); g.fill() }, sari = '#b08a57', pale = '#dcbd86', deep = '#1a0f08'
      blob(sari,.004,-.09,.052,.088); blob(sari,.05,-.012,.078,.036,.10); blob(sari,.104,.062,.031,.086); blob(pale,-.004,-.205,.032,.038); blob(deep,.012,-.198,.020,.028); blob(pale,-.022,-.12,.022,.088,-.12); blob(deep,.050,-.055,.050,.014,.35); blob(deep,.110,.150,.034,.012)
      // soft focus without ctx.filter: down and up in two steps
      const half = (src,w) => { const c = document.createElement('canvas'); c.width = Math.round(w); c.height = Math.max(1,Math.round(w*H/W)); const q = c.getContext('2d'); q.imageSmoothingQuality = 'high'; q.drawImage(src,0,0,c.width,c.height); return c }
      const q = fog.getContext('2d'); q.imageSmoothingQuality = 'high'; q.drawImage(half(half(half(half(big,W/3),W/9),44),150),0,0,W,H); q.fillStyle = '#d9b98221'; q.fillRect(0,0,W,H); if (over) fog.classList.add('gone')
    }
    const img = picture(a.art,() => paint()); requestAnimationFrame(paint)
    const rub = e => { const r = fog.getBoundingClientRect(), x = e.clientX-r.x, y = e.clientY-r.y, d = size?.d || 1, q = fog.getContext('2d'), rad = r.width*.15; const m = q.createRadialGradient(x*d,y*d,0,x*d,y*d,rad*d); m.addColorStop(0,'#000c'); m.addColorStop(.5,'#0008'); m.addColorStop(1,'#0000'); q.globalCompositeOperation = 'destination-out'; q.fillStyle = m; q.fillRect((x-rad)*d,(y-rad)*d,rad*2*d,rad*2*d); const cell = Math.floor(x/r.width*6)+','+Math.floor(y/r.height*4), n = hit.size; hit.add(cell); if (hit.size !== n && hit.size%2) api.sound('paper'); if (hit.size >= 11) finish() }
    const finish = () => { if (over) return; over = true; fog.classList.add('gone'); hint.hidden = true; api.sound('breath'); then() }
    fog.onpointerdown = e => { down = true; hint.hidden = true; fog.setPointerCapture(e.pointerId); rub(e) }; fog.onpointermove = e => { if (down) rub(e) }; fog.onpointerup = fog.onpointercancel = () => { down = false }
    const id = setTimeout(finish,api.fast ? 10 : 9000); return () => clearTimeout(id)
  }

  // ===================================================================== pictures drawn in code
  // Kadam's desk from your chair. His sheet is upside down for you.
  TAREEKH.art('c02_desk',(box,s) => {
    box.classList.add('c02-mez'); box.append(TK.photo('c02_lakdi','c02-lakdi')); const sheet = el('div','c02-sheet'), menu = el('div','c02-menu'); for (const x of s.menu) menu.append(el('span',null,t(x))); sheet.append(menu)
    s.lines.forEach((x,i) => { const p = el('p','l'+i,t(x)); sheet.append(p) }); const glass = TK.photo('c02_chai','c02-glass'), diary = el('div','c02-diary'); s.pen.forEach(x => diary.append(el('b',null,t(x)))); box.append(sheet,el('i','c02-wet'),glass,diary,el('i','c02-lamp'))
  })
  // A phone seen close. mode: sms, call, compose.
  TAREEKH.art('c02_phone',(box,s) => {
    box.classList.add('c02-ph',s.mode || 'sms',s.tone || 'khaki'); if (s.bg) { const b = TK.photo(s.bg,'c02-bg'); box.append(b) }
    const slab = el('div','c02-slab'), bar = el('div','c02-stat'), head = el('header'), who = el('div'); bar.append(el('b',null,s.at || ''),el('i')); who.append(el('b',null,t(s.head)),el('small',null,t(s.sub))); head.append(el('span','c02-av',s.av || '?'),who); slab.append(bar)
    if (s.mode === 'call') { const face = el('div','c02-ringing'); face.append(el('i'),el('i'),el('span','c02-av',s.av || '?')); slab.append(el('small','c02-in',t(s.sub)),face,el('b','c02-name',t(s.head))); const two = el('div','c02-two'); for (const c of ['no','yes']) { const b = el('span',c); b.append(TK.icon('phone')); two.append(b) } slab.append(two) }
    else { slab.append(head); const body = el('div','c02-body'); for (const x of s.lines || []) { const v = t(x), me = v[0] === '>', sys = v[0] === '*'; body.append(el('p',me ? 'me' : sys ? 'sys' : 'in',me || sys ? v.slice(1) : v)) } if (s.mode === 'compose') { const f = el('div','c02-field'); f.append(el('i','c02-cur')); body.append(f) } slab.append(body) }
    box.append(slab); if (s.bag) box.append(el('i','c02-bag'))
  })
  // A television with somebody's words already on it.
  TAREEKH.art('c02_tv',(box,s) => {
    box.classList.add('c02-set'); const clip = el('div','c02-clip'); clip.append(TK.photo(s.bg)); const line = el('div','c02-onair'), wave = el('span','c02-bars'); for (let i=0;i<9;i++) wave.append(el('i')); line.append(el('span','c02-av',s.av),TK.icon('phone'),el('b',null,t(s.name)),el('small',null,t(s.sub)),wave)
    const strip = el('div','c02-strip'); strip.append(el('b','c02-live',t(s.live)),el('span',null,t(s.strip))); if (s.quote) strip.classList.add('quote'); box.append(clip,line,strip,el('i','c02-scan'))
  })
  // The deleted line, cut in two, on your own desk.
  TAREEKH.art('c02_cut',(box,s) => { box.classList.add('c02-cutting'); box.append(TK.photo('c02_lakdi','c02-lakdi'),el('div','c02-slip a',t(s.rest)),el('div','c02-slip b',t(s.cut))) })
  // Kunal's breath: a circle that fills and empties with the mark on the bar, and a ring that will not keep still.
  TAREEKH.art('c02_saans',(box,s,{fx}) => {
    box.classList.add('c02-breath'); if (s.bg) box.append(TK.photo(s.bg,'c02-bg')); const cv = el('canvas','c02-cv'); box.append(cv); const g = cv.getContext('2d'); let id
    const frame = now => {
      if (!fx.calm()) id = requestAnimationFrame(frame); const f = fit(cv,box); if (!f) return; const {w,h,d} = f, x = w/2, y = h*.37, u = Math.min(w,h*1.22); g.setTransform(d,0,0,d,0,0); g.clearRect(0,0,w,h)
      const k = .5-.5*Math.cos(now/1000*.9*Math.PI/1.2), r = u*(.13+.10*Math.sin(k*Math.PI))
      for (let i=4;i>=0;i--) { const q = r*(1+i*.34); const m = g.createRadialGradient(x,y,q*.2,x,y,q); m.addColorStop(0,'rgba(150,196,176,'+(.20-.03*i)+')'); m.addColorStop(1,'rgba(70,110,104,0)'); g.fillStyle = m; g.beginPath(); g.arc(x,y,q,0,7); g.fill() }
      g.strokeStyle = 'rgba(214,240,226,.55)'; g.lineWidth = 1.5; g.beginPath(); g.arc(x,y,r,0,7); g.stroke()
      // the ring: two taps, a rest, two taps
      const b = now%2100, hit = q => b > q && b < q+150 ? Math.sin((b-q)/150*Math.PI) : 0, tap = Math.max(hit(120),hit(400)), ry = y+u*.02+tap*u*.022, rr = u*.052; g.save(); g.translate(x,ry); g.rotate(-.18+tap*.1); const m = g.createLinearGradient(-rr,-rr,rr,rr); m.addColorStop(0,'#fdf6e4'); m.addColorStop(.35,'#a9adb0'); m.addColorStop(.6,'#f4f1e6'); m.addColorStop(1,'#6f7476'); g.strokeStyle = m; g.lineWidth = u*.017; g.beginPath(); g.ellipse(0,0,rr,rr*.92,0,0,7); g.stroke(); g.restore()
      for (const q of [120,400]) { const z = (b-q)/520; if (z > 0 && z < 1) { g.strokeStyle = 'rgba(255,226,170,'+.6*(1-z)+')'; g.lineWidth = 1.6; g.beginPath(); g.arc(x,ry,rr*1.4+z*u*.12,-2.6,-.55); g.stroke() } }
    }
    id = requestAnimationFrame(frame); return () => cancelAnimationFrame(id)
  })
})()
