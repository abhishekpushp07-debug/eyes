// Chapter 10 · the Live (one honest film of 31 seconds), the plan of the room, and the pictures that move.
// What happens at which second: review/c10/live-spec.md. The film, the stills, the scrub and the clue all use paint() below.
;(() => {
  'use strict'
  const TK = TAREEKH, el = (tag,cls,text) => TK.el(tag,cls,text), div = (cls,text) => el('div',cls,text), t = x => TK.t(x)
  const clamp = (x,a = 0,b = 1) => x < a ? a : x > b ? b : x, lerp = (a,b,p) => a+(b-a)*p, ss = (a,b,x) => { const p = clamp((x-a)/(b-a)); return p*p*(3-2*p) }
  const canvas = (cls,w,h) => { const c = el('canvas',cls); c.width = w; c.height = h; return c }
  const mmss = s => '00:'+String(Math.min(31,Math.floor(s))).padStart(2,'0')
  const comma = n => String(Math.round(n)).replace(/(\d)(?=(\d\d\d)+$)/g,'$1,')
  // pictures are fetched once and shared by all stills
  const store = {}, pic = id => store[id] ||= TK.photo(id), ready = i => i.complete && i.naturalWidth > 0
  const whenReady = (ids,fn) => ids.forEach(id => { const i = pic(id); if (!ready(i)) i.addEventListener('load',fn,{once:true}) })

  // =====================================================================  the film
  const W = 640, H = 360, K = W/512
  const FILM = /*FILM*/[['D',18.2,116,24,232,264,464,0],['D',18.8,116,24,232,264,696,0],['D',19.3,116,24,232,264,928,0],['D',20.3,116,24,232,264,232,0],['D',22.4,116,24,232,264,1160,0],['D',22.95,116,24,232,264,1392,0],['D',23.1,116,24,232,264,1624,0],['D',23.3,116,24,232,264,0,0],['L',3.6,0,108,192,180,1724,264],['L',3.72,0,108,192,180,0,452],['L',3.84,0,108,192,180,192,452],['L',3.96,0,108,192,180,384,452],['L',4.1,0,108,192,180,576,452],['L',4.25,0,108,192,180,768,452],['L',4.4,0,108,192,180,960,452],['L',4.6,0,108,192,180,1152,452],['L',4.78,0,108,192,180,1344,452],['L',5.02,0,108,192,180,1536,452],['L',6.0,0,108,192,180,1340,264],['L',9.72,0,108,192,180,0,632],['L',9.9,0,108,192,180,192,632],['L',10.35,0,108,192,180,1728,452],['L',10.75,0,108,192,180,384,632],['L',10.9,0,108,192,180,576,632],['L',15.0,0,108,192,180,1532,264],['R',8.2,148,156,200,132,968,632],['R',8.6,148,156,200,132,768,632],['R',10.1,148,156,200,132,1168,632],['U',15.9,0,100,268,188,268,264],['U',16.1,0,100,268,188,536,264],['U',16.4,0,100,268,188,0,264],['U',17.62,0,100,268,188,804,264],['U',17.95,0,100,268,188,1072,264]]/*END*/
  const PLATES = ['c10_live','c10_film','c10_dark','c10_carpet','c10_mir0','c10_mir1','c10_mir2','c10_revaa']
  const by = k => FILM.filter(f => f[0] === k)
  const last = (list,s) => { let r = null; for (const f of list) if (f[1] <= s) r = f; return r }
  let tracks
  const pick = s => {
    tracks ||= {hand:by('L').filter(f => f[1] < 5.5),clear:by('L').find(f => f[1] === 6),pour:by('L').filter(f => f[1] > 9 && f[1] < 11),gone:by('L').find(f => f[1] === 15),lift:by('R'),give:by('U'),drink:by('D')}
    const T = tracks, out = []
    if (s < 5.1) out.push(last(T.hand,s)); else if (s < 9.66) out.push(T.clear); else if (s < 11.3) out.push(last(T.pour,s) || T.clear); else if (s < 15.8) out.push(T.gone); else if (s < 18.2) out.push(T.gone,last(T.give,s)); else out.push(T.gone,last(T.drink,s))
    if (s >= 8.12 && s < 10.35) out.push(last(T.lift,s))
    return out.filter(Boolean)
  }
  let grainTile, starTile, faceTile
  const tiles = () => {
    if (grainTile) return
    grainTile = canvas(null,160,160); { const g = grainTile.getContext('2d'), d = g.createImageData(160,160); for (let i=0;i<d.data.length;i+=4) { const v = Math.random()*255; d.data[i] = d.data[i+1] = d.data[i+2] = v; d.data[i+3] = 26 } g.putImageData(d,0,0) }
    starTile = canvas(null,200,200); { const g = starTile.getContext('2d'); g.translate(100,100); const c = g.createRadialGradient(0,0,0,0,0,60); c.addColorStop(0,'rgba(255,255,255,1)'); c.addColorStop(.07,'rgba(255,252,240,.95)'); c.addColorStop(.2,'rgba(255,238,205,.34)'); c.addColorStop(1,'rgba(255,220,170,0)'); g.fillStyle = c; g.fillRect(-100,-100,200,200); for (let i=0;i<6;i++) { g.save(); g.rotate(i*Math.PI/3+.32); const L = i%3 === 1 ? 98 : 62, q = g.createLinearGradient(0,0,L,0); q.addColorStop(0,'rgba(255,250,235,.95)'); q.addColorStop(1,'rgba(255,235,200,0)'); g.fillStyle = q; g.beginPath(); g.moveTo(0,-2.6); g.lineTo(L,0); g.lineTo(0,2.6); g.fill(); g.restore() } }
    faceTile = canvas(null,120,120); { const g = faceTile.getContext('2d'), c = g.createRadialGradient(56,56,0,60,60,58); c.addColorStop(0,'rgba(255,240,212,.80)'); c.addColorStop(.45,'rgba(255,232,196,.44)'); c.addColorStop(1,'rgba(255,220,176,0)'); g.fillStyle = c; g.fillRect(0,0,120,120) }
  }
  const darkness = s => s < 11 ? 0 : s < 11.25 ? ss(11,11.25,s) : s < 13.75 ? 1 : 1-ss(13.75,14.12,s)
  // her head: four looks in c10_revaa (mouth shut, speaking, eyes shut, turned to the hand), then the hand and glass that pass in front of it
  const said = [[0,3.6],[5,7.3],[8,9.1]], shut = [[1.32,1.44],[2.75,3.2],[6.55,6.65],[9.9,10.03],[15.2,15.33],[17.05,17.18],[19,22.25]]
  const inside = (list,s) => list.some(([a,b]) => s >= a && s < b)
  function headAt(g,s,img) {
    if (!ready(img)) return
    const drink = ss(18.7,19.2,s)*(1-ss(22.2,22.7,s)), turn = ss(22.78,22.98,s), breath = Math.sin(s*1.45)
    const talk = inside(said,s) && Math.sin(s*19)+Math.sin(s*12.3+1) < -.35, look = inside(shut,s) ? 2 : talk ? 0 : 1
    const put = (k,a) => { if (a <= 0) return; g.save(); g.globalAlpha *= a; g.translate(321-6*drink-5*turn*(1-turn)*4,182+3.5*drink+.5*breath); g.rotate(-.06*drink+.007*Math.sin(s*.9)+(look === 1 ? .006*Math.sin(s*5.1) : 0)); g.drawImage(img,k*128,0,128,140,-60,-104,128,140); g.restore() }
    put(look,1-turn); put(3,turn)
    if (s >= 19.3 && s < 22.4) g.drawImage(img,512+(s < 20.3 ? 0 : 64),0,64,64,218*K,104*K,64*K,64*K)
  }
  function paint(g,s,{sway = 0,still = false} = {}) {
    tiles(); g.save(); g.setTransform(1,0,0,1,0,0); g.globalAlpha = 1; g.globalCompositeOperation = 'source-over'; g.fillStyle = '#050607'; g.fillRect(0,0,W,H)
    const I = Object.fromEntries(PLATES.map(p => [p,pic(p)])), draw = i => { if (ready(i)) g.drawImage(i,0,0,W,H) }
    if (s >= 31) { g.fillStyle = '#000'; g.fillRect(0,0,W,H); g.restore(); return }
    const fall = s-24.6
    if (fall >= .34) {
      // on the floor: carpet, and the edge of the lamplight. nobody.
      const k = fall-.34, a = Math.exp(-k*5)*Math.cos(k*21)*.05; g.translate(W/2,H/2); g.rotate(a); g.scale(1.07,1.07); g.translate(-W/2+Math.exp(-k*6)*Math.sin(k*30)*9,-H/2-Math.exp(-k*5)*Math.abs(Math.sin(k*13))*20); draw(I.c10_carpet)
    } else {
      if (sway) { const a = s*1.15; g.translate(W/2+Math.sin(a)*2.4*sway+Math.sin(a*2.7+1)*1.1*sway,H/2+Math.sin(a*1.31+2)*2*sway+Math.sin(a*3.3)*.8*sway); g.rotate(Math.sin(a*.73+.4)*.0058*sway); g.scale(1.018,1.018); g.translate(-W/2,-H/2) }
      const blur = fall > 0 ? 7 : 1
      for (let b=0;b<blur;b++) {
        if (fall > 0) { const q = (fall+b*.02)/.34, z = q*q; g.setTransform(1,0,0,1,0,0); g.globalAlpha = b ? .34 : 1; g.translate(W/2+z*330,H/2+z*250); g.rotate(z*1.25); g.scale(1+z*.9,1+z*.9); g.translate(-W/2,-H/2) }
        draw(I.c10_live)
        const film = I.c10_film; if (ready(film)) for (const [,,x,y,w,h,ax,ay] of pick(s)) g.drawImage(film,ax+.5,ay+.5,w-1,h-1,(x+.5)*K,(y+.5)*K,(w-1)*K,(h-1)*K)
        if (fall <= 0) { g.save(); g.setTransform(1,0,0,1,0,0); g.globalAlpha = 1; soften(g); g.restore() }
        headAt(g,s,I.c10_revaa)
        const D = darkness(s)
        if (D > 0) { g.save(); g.globalAlpha *= D; draw(I.c10_dark); g.restore() }
        // the mirror on the cupboard door: always there, always half hidden by names and hearts
        const mx = .8025*W, my = .168*H, mw = .175*W, mh = .404*H, mir = (id,a) => { const i = I[id]; if (a > 0 && ready(i)) { g.save(); g.globalAlpha *= a; g.drawImage(i,mx,my,mw,mh); g.restore() } }
        g.save(); g.globalAlpha *= 1-.8*D; g.fillStyle = '#8d9492'; g.fillRect(mx-3,my-3,mw+6,mh+6); g.fillStyle = '#10181a'; g.fillRect(mx,my,mw,mh); g.restore()
        const up = ss(3.3,3.6,s)*(1-ss(5.7,6.7,s)), tip = ss(11,11.12,s)*(1-ss(12.6,13.6,s)), dim = .84-.56*D
        mir('c10_mir0',dim); mir('c10_mir1',dim*up); mir('c10_mir2',dim*tip)
        // for four seconds the empty glass throws the lamp straight into her eyes
        const star = 1-ss(4.05,4.42,s), hx = 51.4, hy = 32.6
        g.save(); g.globalCompositeOperation = 'lighter'; const fl = 1+.03*Math.sin(s*23)+.02*Math.sin(s*37); g.globalAlpha = (fall > 0 ? .2 : 1)*(1-D)*(.13+.34*star)*fl; g.drawImage(faceTile,hx/100*W-50,hy/100*H-52,96,104)
        if (star > 0 && fall <= 0) { const gx = lerp(24.4,20.4,ss(4.05,4.62,s))/100*W, gy = .672*H, r = (still ? 46 : 42+7*Math.sin(s*9)+3*Math.sin(s*31)); g.globalAlpha = star; g.drawImage(starTile,gx-r,gy-r,r*2,r*2); g.globalAlpha = star*.13; g.fillStyle = streak(g,gx,gy,hx/100*W,hy/100*H); g.beginPath(); g.moveTo(gx,gy); g.lineTo(hx/100*W-34,hy/100*H-46); g.lineTo(hx/100*W+42,hy/100*H+44); g.fill() }
        g.restore()
      }
      g.setTransform(1,0,0,1,0,0); g.globalAlpha = 1
    }
    // cheap phone: noise that is worse in the dark
    g.save(); g.setTransform(1,0,0,1,0,0); g.globalCompositeOperation = 'overlay'; g.globalAlpha = .75; const q = still ? 0 : Math.floor(s*14); const ox = (q*53)%160, oy = (q*97)%160; for (let x=-ox;x<W;x+=160) for (let y=-oy;y<H;y+=160) g.drawImage(grainTile,x,y); g.restore()
    const v = g.createRadialGradient(W/2,H/2,H*.42,W/2,H/2,W*.62); v.addColorStop(0,'rgba(0,0,0,0)'); v.addColorStop(1,'rgba(0,0,0,.42)'); g.fillStyle = v; g.fillRect(0,0,W,H); g.restore()
  }
  // a cheap phone focuses on the table: her sari and her arms stay a little soft
  let softTile
  function soften(g) {
    const c = softTile ||= canvas(null,86,120), q = c.getContext('2d'), x = .33*W, y = .30*H, w = .34*W, h = .74*H
    q.globalCompositeOperation = 'source-over'; q.clearRect(0,0,86,120); q.drawImage(g.canvas,x,y,w,h,0,0,86,120)
    q.globalCompositeOperation = 'destination-in'; q.save(); q.translate(43,62); q.scale(1,1.4); const m = q.createRadialGradient(0,0,26,0,0,43); m.addColorStop(0,'#000'); m.addColorStop(1,'#0000'); q.fillStyle = m; q.fillRect(-43,-60,86,120); q.restore()
    g.imageSmoothingQuality = 'high'; g.drawImage(c,x,y,w,h)
  }
  const streak = (g,x0,y0,x1,y1) => { const c = g.createLinearGradient(x0,y0,x1,y1); c.addColorStop(0,'rgba(255,240,210,.55)'); c.addColorStop(1,'rgba(255,240,210,0)'); return c }

  // ---- what the app writes over the picture
  const speech = () => scene()?.play
  const scene = () => { const c = TK.chapters?.[10]; return c?.map.get('live') }
  const at = (list,s) => { let v = list[0][1]; for (let i=1;i<list.length;i++) { const [a,x] = list[i-1], [b,y] = list[i]; if (s >= a) v = s >= b ? y : lerp(x,y,(s-a)/(b-a)) } return v }
  const bubble = c => { const b = div('c10-say'+(c.me ? ' me' : '')); b.append(el('b',null,c.who),el('span',null,t(c.t))); return b }
  // the hearts the player sent herself stay in the recording, under her own name
  const flagsNow = () => TK.debug?.route?.at(-1)?.flags || {}
  const mine = when => ({at:when,who:'mysa.s',me:true,t:['❤️','❤️']})
  const sent = () => { const f = flagsNow(); return [f.c10_love && mine(6.6),f.c10_heart && mine(16.9)].filter(Boolean) }
  const heart = (g,x,y,r,col,a) => { g.save(); g.translate(x,y); g.scale(r,r); g.globalAlpha = a; g.fillStyle = col; g.beginPath(); g.moveTo(0,.9); g.bezierCurveTo(-1.5,-.1,-.95,-1.15,0,-.42); g.bezierCurveTo(.95,-1.15,1.5,-.1,0,.9); g.fill(); g.restore() }
  function topbar(d) { const n = div('c10-top'), live = el('b','c10-pill','LIVE'), eye = el('span','c10-eye'), num = el('b',null,''); eye.append(TK.icon('eye'),num); n.append(live,eye); return {n,set:s => { num.textContent = comma(at(d.viewers,s)) }} }
  function side() { const n = div('c10-side'); for (const [d,f] of [['M12 20.500C5 15.500 2.500 12 2.500 8.500A4.800 4.800 0 0 1 12 6.500a4.800 4.800 0 0 1 9.500 2C21.500 12 19 15.500 12 20.500z','#ff6b7d'],['M21 4 3 11l7 2.500L13 21z','none']]) { const i = el('i'), v = document.createElementNS('http://www.w3.org/2000/svg','svg'), p = document.createElementNS(v.namespaceURI,'path'); v.setAttribute('viewBox','0 0 24 24'); p.setAttribute('d',d); p.setAttribute('fill',f); p.setAttribute('stroke',f === 'none' ? '#fff' : f); p.setAttribute('stroke-width','1.800'); p.setAttribute('stroke-linejoin','round'); v.append(p); i.append(v); n.append(i) } return n }

  // A still of the film: {draw:'c10_frame', at:4}. big:true = the left corner enlarged, with the right edge kept as a strip.
  TAREEKH.art('c10_frame',(box,s) => {
    const d = speech(), at = s.at ?? 0; box.classList.add('c10-still')
    if (at >= 31) { box.classList.add('c10-over'); box.append(el('p','c10-ended',t(d?.ended)),el('small',null,comma(d.viewers.at(-1)[1]))); return }
    const shot = (cls,crop) => { const hold = div('c10-shot '+cls), inner = div('c10-in'), cv = canvas(null,W,H), g = cv.getContext('2d'); if (crop) inner.style.cssText = crop; inner.append(cv); hold.append(inner); const draw = () => paint(g,at+.02,{still:true}); draw(); whenReady(PLATES,draw); return [hold,inner] }
    const words = () => { const list = div('c10-burnt'), now = [...d?.comments || [],...sent()].sort((a,b) => a.at-b.at).filter(c => c.at <= at+.5).slice(-4); for (const c of now) list.append(bubble(c)); return list }
    if (s.big) {
      const a = div('c10-shot c10-corner'); a.append(TK.photo('c10_hand')); const tag = el('b','c10-stamp',mmss(at)); a.append(tag)
      const [strip,inner] = shot('c10-strip'); inner.append(words(),side()); box.append(a,strip); return
    }
    const [hold,inner] = shot('c10-whole'); if (s.bare) { box.append(hold); return } const bar = topbar(d); bar.set(at); inner.append(words(),side(),bar.n); box.append(hold)
  })

  // =====================================================================  the signature: hold to see, let go to ring
  TAREEKH.play('c10_live', api => {
    const {frame,controls,data:d} = api, END = d.sec || 31
    const root = div('c10-live'); root.tabIndex = 0; root.setAttribute('role','button'); root.setAttribute('aria-label',t(d.press))
    const vid = div('c10-vid'), cv = canvas(null,W,H), g = cv.getContext('2d'); vid.append(cv)
    const hearts = canvas('c10-hearts',10,10), hg = hearts.getContext('2d'), bar = topbar(d), clock = el('time',null,'00:00'); bar.n.append(clock)
    const chat = div('c10-chat'), line = el('p','c10-line'), icons = side(), love = el('button','c10-love')
    const spin = () => div('c10-spin'), ring = div('c10-thumb'); ring.append(el('i'),el('i'),el('b'))
    const wait = div('c10-wait'); wait.append(spin(),el('p',null,t(d.start)),ring,el('strong',null,t(d.press)))
    const lost = div('c10-lost'), again = ring.cloneNode(true); lost.append(spin(),el('strong',null,t(d.lost)),again)
    const card = div('c10-card'); const who = api.person('kadam'), state = el('small',null,t(d.ringing)); { const w = div(); w.append(el('b',null,t(who.name)),state); card.append(api.face(who,'mid'),w) }
    const over = el('p','c10-ended',t(d.ended))
    love.type = 'button'; love.setAttribute('aria-label',t(d.love)); { const g = side().firstChild; love.append(g,el('span',null,t(d.love))) }
    const bars = div('c10-bars'); for (let i=0;i<4;i++) bars.append(el('i')); root.append(vid,icons,hearts,chat,line,bar.n,bars,love,wait,lost,card,over); frame.append(root)
    const call = api.button('t-choice c10-call',d.call,() => ring1(),'phone'); call.append(el('span',null,t(d.call))); call.classList.add('off'); call.onpointerdown = e => { e.preventDefault(); ring1() }; controls.append(call)  // pointerdown: a second thumb makes no click
    let s = 0, down = false, lock = false, started = false, mode = '', called = !!api.part.called, ringing = 0, ended = false, before = 0, seen = 0, shown = '', tapAt = 0, flying = [], owe = 0, heard = new Set(), frozen = false, kept = 0, grace = 0, hearts1 = !!api.part.love, hearts2 = !!api.part.heart, lastLove = -9
    const set = m => { if (m === mode) return; mode = m; root.dataset.mode = m }
    const holding = () => down || lock || performance.now() < grace
    // any thumb can send a heart, exactly like everybody else who is watching
    const give = () => {
      if (ended || !started) return
      grace = performance.now()+1500; api.sound('tick'); api.buzz(10); love.classList.remove('hit'); void love.offsetWidth; love.classList.add('hit')
      for (let i=0;i<3;i++) flying.push({x:.90+Math.random()*.05,y:.93+i*.03,v:.24+Math.random()*.07,r:13+Math.random()*6,p:Math.random()*7,c:'#ff3f63'})
      if (s-lastLove > 2.4) { lastLove = s; const b = bubble(mine(s)); if (!api.calm) b.classList.add('new'); chat.append(b); while (chat.childElementCount > 9) chat.firstChild.remove() }
      if (s >= 4.9 && s < 9) { hearts1 = true; api.save({love:true}) }
      if (s >= 15.8 && s < 19.4) { hearts2 = true; api.save({heart:true}) }
    }
    love.onpointerdown = e => { e.preventDefault(); e.stopPropagation(); give() }; love.onclick = e => { e.stopPropagation(); if (e.detail === 0) give() }; love.onkeydown = e => e.stopPropagation()
    const press = () => { if (ended) return; down = true; if (!started) { started = true; api.sound('click'); api.buzz(10) } }
    const release = () => { down = false; grace = Math.max(grace,performance.now()+260) }
    root.onpointerdown = e => { e.preventDefault(); const n = performance.now(); if (lock) lock = false; else if (n-tapAt < 320 && started) lock = true; tapAt = n; try { root.setPointerCapture(e.pointerId) } catch {} press() }
    root.onpointerup = root.onpointercancel = root.onlostpointercapture = () => release()
    root.oncontextmenu = e => e.preventDefault()
    root.onkeydown = e => { if (e.key === 'Enter' || e.key === ' ') { e.preventDefault(); if (e.repeat) return; lock = !lock; if (lock) press(); else release() } }
    function ring1() { if (called || ended || !started) return; called = true; ringing = 8.4; api.save({called:true}); call.classList.add('off'); state.textContent = t(d.ringing); card.classList.remove('ans'); api.sound('ring') }
    const cue = (k,when,fn) => { if (!heard.has(k) && before < when && s >= when) { heard.add(k); fn(holding() && ringing <= 0) } }
    const size = () => { const r = root.getBoundingClientRect(), k = Math.min(2,window.devicePixelRatio || 1); if (r.width && (hearts.width !== Math.round(r.width*k) || hearts.height !== Math.round(r.height*k))) { hearts.width = Math.round(r.width*k); hearts.height = Math.round(r.height*k) } return [r.width,r.height,k] }
    function overlay(dt) {
      while (seen < d.comments.length && d.comments[seen].at <= s) { const b = bubble(d.comments[seen++]); if (!api.fast && !api.calm) b.classList.add('new'); chat.append(b); while (chat.childElementCount > 9) chat.firstChild.remove() }
      const say = d.speech.find(x => s >= x.at && s < x.to), text = say ? t(say.t) : ''; if (text !== shown) { shown = text; line.textContent = text; line.classList.toggle('on',!!text); if (say && holding() && ringing <= 0) api.sound('voice') }
      clock.textContent = mmss(s); bar.set(s)
      const [w,h,k] = size(); if (!w) return
      const rate = s >= 24.6 ? 0 : s >= 5 && s < 7.2 ? 9 : s >= 16.2 && s < 19 ? 8 : 3; owe += rate*dt; while (owe > 1) { owe--; const big = rate > 5; flying.push({x:.87+Math.random()*.09,y:.96,v:.20+Math.random()*.12,r:(big ? 8 : 5)+Math.random()*6,p:Math.random()*7,c:['#ff5f74','#ff8a5c','#ffd0a8','#ff4f8b'][Math.floor(Math.random()*4)]}) }
      hg.setTransform(k,0,0,k,0,0); hg.clearRect(0,0,w,h); flying = flying.filter(f => f.y > .02); for (const f of flying) { f.y -= f.v*dt*1.5; heart(hg,(f.x+Math.sin(f.y*11+f.p)*.014)*w,f.y*h,f.r,f.c,clamp(f.y*3.4)*clamp((1-f.y)*9)*.9) }
    }
    function finish() {
      if (ended) return
      ended = true; s = END; set('over'); call.classList.add('off'); line.classList.remove('on'); api.save({t:END}); api.buzz(30)
      api.later(() => api.win({set:[called ? 'c10_called' : 'c10_watched',hearts1 && 'c10_love',hearts2 && 'c10_heart'].filter(Boolean)}),1800)
    }
    const step = dt => {
      if (ended || !started) return
      before = s; s = Math.min(END,s+dt)
      if (ringing > 0) { const was = ringing; ringing -= dt; if (ringing > 1.4 && Math.floor(was/2.4) > Math.floor(ringing/2.4)) api.sound('ring'); if (was > 1.2 && ringing <= 1.2) { const a = t(d.answer); state.textContent = a.slice(a.indexOf('|')+1); card.classList.add('ans'); api.sound('voice') } }
      cue('water',10,on => on && api.sound('water')); cue('drop',11,on => { if (on) api.sound('click'); api.buzz(12) }); cue('glass',16,on => on && api.sound('click')); cue('fall',24.6,on => { if (on) api.sound('step'); api.buzz(12) })
      call.classList.toggle('off',called || s < 11.2 || s > 22)
      love.classList.toggle('beat',s > 5.2 && s < 8.2 || s > 16.1 && s < 19.2); love.classList.toggle('name',s > 5.2 && s < 8.2 && !hearts1)
      if (Math.floor(s) !== kept) { kept = Math.floor(s); api.save({t:kept}) }
      set(ringing > 0 ? 'calling' : holding() ? 'hold' : 'lost')
      overlay(dt)
      if (mode !== 'lost' && ringing <= 0) { paint(g,s,{sway:api.calm ? 0 : 1}); frozen = false } else if (!frozen) { frozen = true }
      if (s >= END) finish()
    }
    let old = 0
    api.raf(x => { const dt = old ? Math.min(.1,(x-old)/1000) : 0; old = x; step(dt) })
    set('wait'); bar.set(0); whenReady(PLATES,() => {})
    if (d.peek != null) { started = true; down = true; s = d.peek; seen = 0; step(.001); before = s }  // only for looking at one second in a test copy
    if ((api.part.t || 0) >= END && !api.part.solved) { started = true; finish() }
    return {solve() { press(); s = END-.001; step(.01); finish() },stop() { ended = true }}
  })

  // =====================================================================  one signature, three papers
  // the player signs the plan with a finger at 07:04. the same line of ink is on the DCP's sheet at 21:10 and in the register at 22:14.
  const NS = 'http://www.w3.org/2000/svg'
  const packed = strokes => strokes.map(st => st.map(([x,y]) => Math.round(clamp(x,0,99)).toString(36).padStart(2,'0')+Math.round(clamp(y,0,35)).toString(36)).join('')).join('.')
  const unpacked = str => (str || '').split('.').filter(Boolean).map(st => (st.match(/.../g) || []).map(q => [parseInt(q.slice(0,2),36),parseInt(q[2],36)]))
  const curve = st => st.length < 2 ? 'M'+st[0]+'l.6 .3' : 'M'+st[0]+st.slice(1).map((q,i) => 'Q'+st[i]+' '+[(st[i][0]+q[0])/2,(st[i][1]+q[1])/2]).join('')+'L'+st.at(-1)
  const signature = (str = flagsNow().c10_sig) => {
    const n = el('span','c10-sig'); if (typeof str !== 'string' || !str) { n.classList.add('plain'); n.textContent = 'M. Sahay'; return n }
    const strokes = unpacked(str), xs = strokes.flat().map(q => q[0]), ys = strokes.flat().map(q => q[1]), x = Math.min(...xs)-2, y = Math.min(...ys)-2, w = Math.max(...xs)-x+3, h = Math.max(...ys)-y+3, v = document.createElementNS(NS,'svg')
    v.setAttribute('viewBox',[x,y,w,h].join(' ')); v.style.aspectRatio = w+'/'+h; for (const st of strokes) { const q = document.createElementNS(NS,'path'); q.setAttribute('d',curve(st)); v.append(q) } n.append(v); return n
  }
  // a paper that carries it: {draw:'c10_sheet', sheet:{…}, on:'foot' or the number of a line}
  TAREEKH.art('c10_sheet',(box,s) => {
    box.classList.add('desk','c10-sheet'); const n = TK.paper(s.sheet); box.append(n)
    const at = s.on === 'foot' ? n.querySelector('footer') : n.querySelectorAll('.t-paper-body p')[s.on]; at?.append(' ',signature()); at?.classList.add('c10-signed')
  })

  // =====================================================================  who stands where
  const svg = (vb,html,cls) => { const n = document.createElementNS(NS,'svg'); n.setAttribute('viewBox',vb); if (cls) n.setAttribute('class',cls); n.innerHTML = html; return n }
  TAREEKH.play('c10_room', api => {
    const {frame,controls,data:d} = api, put = {...api.part.put || {}}, posts = Object.fromEntries(d.posts.map(p => [p.id,p])), who = Object.fromEntries(d.people.map(p => [p.id,p]))
    const PX = x => x*1.1, PY = y => y   // the plan is 110 wide and 100 high; posts are in per cent
    const root = div('c10-room'), plan = div('c10-plan')
    const wood = 'fill="#f7edd6" stroke="#43525c" stroke-width=".55" stroke-linejoin="round"', thin = 'fill="none" stroke="#43525c" stroke-width=".4" stroke-linecap="round"'
    const L = posts.light, J = posts.jug, D = posts.door, lx = PX(L.x), ly = L.y, jx = PX(J.x), jy = J.y, dx = PX(D.x), dy = D.y
    const art = svg('0 0 110 100',`
      <defs><radialGradient id="c10sun" cx="78%" cy="4%" r="95%"><stop offset="0" stop-color="#ffd48a" stop-opacity=".62"/><stop offset=".5" stop-color="#ffdca0" stop-opacity=".14"/><stop offset="1" stop-color="#ffdca0" stop-opacity="0"/></radialGradient>
      <linearGradient id="c10ray" gradientUnits="userSpaceOnUse" x1="${lx}" y1="${ly}" x2="62" y2="40"><stop offset="0" stop-color="#ffc83d" stop-opacity=".85"/><stop offset="1" stop-color="#ffd96b" stop-opacity=".12"/></linearGradient>
      <filter id="c10pen" x="-5%" y="-5%" width="110%" height="110%"><feTurbulence type="fractalNoise" baseFrequency=".09" numOctaves="2" seed="4"/><feDisplacementMap in="SourceGraphic" scale=".75"/></filter></defs>
      <rect width="110" height="100" fill="url(#c10sun)"/>
      <g filter="url(#c10pen)">
        <path d="M9 18H101M101 18V${dy-7}M101 ${dy+7}V95H9V18" fill="none" stroke="#33424c" stroke-width="1.500" stroke-linecap="round"/>
        <path d="M9 13.500H101" stroke="#33424c" stroke-width=".45" stroke-dasharray="2 1.700"/>
        <path d="M101 ${dy-7}A14 14 0 0 0 87 ${dy+7}M101 ${dy+7}H87" ${thin}/>
        <path d="M78 16.800h15M78 19.200h15" stroke="#5d7f93" stroke-width=".8"/><path d="M85.500 15v6" stroke="#9a3323" stroke-width="1.100"/>
        ${Array.from({length:16},(_,i) => `<path d="M${18+i*3.500} 21q1.700 2.400 3.500 0" ${thin}/>`).join('')}
        <path class="c10-wedge" d="M${lx+3} ${ly-4}L52 32L73 45L${lx+5} ${ly+3}Z" fill="url(#c10ray)"/>
        <g ${wood}><rect x="55" y="33" width="14" height="13" rx="1.400"/><path d="M55 34.500h14" stroke-width="1.300"/><circle cx="62" cy="40" r="3.700" fill="#e9d3a9"/><circle cx="62" cy="41.500" r="1.900" fill="#43332a" stroke="none"/></g>
        <g ${wood}><rect x="54" y="80" width="15" height="9" rx="1"/><rect x="56" y="81.500" width="11" height="6" fill="#d9b98a"/><rect x="58" y="82.800" width="7.500" height="3.200" rx=".6" fill="#27323a"/></g>
        <g ${wood}><rect x="${jx-9}" y="${jy-7}" width="18" height="14" rx="1.200"/><circle cx="${jx-3}" cy="${jy-1}" r="3.500" fill="#cfd8dc"/><circle cx="${jx-3}" cy="${jy-1}" r="1.100" fill="#8fa3ad"/><path d="M${jx+.4} ${jy-1}h1.600" /><circle cx="${jx+4.500}" cy="${jy+2.500}" r="1.700" fill="#e8f3f5"/></g>
        <g ${wood}><rect x="86" y="21" width="13" height="11" rx=".8"/><path d="M86 32L79 37.500" stroke-width="1.400"/></g>
        <g class="c10-lamp"><path d="M${lx} ${ly}l-5 5.500M${lx} ${ly}l-6-3M${lx} ${ly}l1.500 7" stroke="#33424c" stroke-width=".8"/><circle cx="${lx}" cy="${ly}" r="3.400" fill="#ffd257" stroke="#33424c" stroke-width=".7"/><path d="M${lx+1} ${ly-3.300}l4.200 1.300v4.600l-4.200 1z" fill="#3d4a52"/></g>
        <g class="c10-ok" data-k="door"><path d="M101 ${dy-7}A15 15 0 0 0 88 ${dy+8}L101 ${dy+7}Z"/></g><g class="c10-ok" data-k="roof"><path d="M10 11.200H100V15.800H10Z"/></g><g class="c10-ok" data-k="jug"><circle cx="${jx}" cy="${jy}" r="13"/></g><g class="c10-ok" data-k="light"><circle cx="${lx}" cy="${ly}" r="9"/></g>
        <g class="c10-ira"><path d="M96 ${dy+4}C84 ${dy+14} 74 72 ${PX(d.after.x)+4} ${d.after.y}" fill="none" stroke="#43525c" stroke-width=".7" stroke-dasharray="1.800 1.400"/><path d="M${PX(d.after.x)+6.500} ${d.after.y-2.300}L${PX(d.after.x)+3.600} ${d.after.y}L${PX(d.after.x)+6.800} ${d.after.y+2}" ${thin}/></g>
      </g>`)
    plan.append(art); root.append(plan); frame.append(root)
    const night = div('c10-night'), dot = el('i','c10-dot'), cap = el('p','c10-cap'); plan.append(dot); root.append(night,cap)
    const tag = el('span','c10-after',t(d.after.t)); tag.style.left = d.after.x+'%'; tag.style.top = d.after.y+'%'; plan.append(tag)
    const pins = Object.fromEntries(d.posts.map(p => { const b = el('button','c10-post'); b.type = 'button'; b.dataset.id = p.id; b.style.left = p.x+'%'; b.style.top = p.y+'%'; b.append(el('i'),el('span',null,t(p.t))); b.onclick = () => place(sel,p.id); plan.append(b); return [p.id,b] }))
    const row = div('c10-people'), tip = el('p','k-tip',t(d.tip)); let sel = null, busy = false, testing = false
    const cards = Object.fromEntries(d.people.map(x => { const p = api.person(x.id), b = el('button','c10-who'); b.type = 'button'; b.append(api.face(p,'mid'),el('span',null,t(p.name).replace(/^(Constable|Inspector) /,''))); row.append(b); drag(b,x.id); return [x.id,b] }))
    controls.append(tip,row)
    const test = api.button('t-choice main',d.test,() => run()); test.hidden = true; controls.append(test)
    const line = (id,quiet) => { sel = id; for (const k in cards) cards[k].setAttribute('aria-pressed',String(k === id)); root.classList.toggle('pick',!!id); if (id && !quiet) { api.sound('click'); api.say(who[id].line) } }
    const at = post => Object.keys(put).find(k => put[k] === post)
    // a card can be tapped, or carried to its post. anybody can stand anywhere: only the test tells
    function drag(b,id) {
      let x0 = 0, y0 = 0, moved = false, ghost = null, on = false
      const over = e => d.posts.map(p => { const r = pins[p.id].querySelector('i').getBoundingClientRect(); return [p.id,Math.min(...[0,24].map(up => Math.hypot(e.clientX-r.x-r.width/2,e.clientY+up-r.y-r.height/2)))] }).sort((a,z) => a[1]-z[1])[0]
      const near = e => { const [k,far] = over(e); return far < Math.max(62,frame.clientWidth*.17) ? k : null }
      b.onpointerdown = e => { if (put[id] || testing) return; on = true; moved = false; x0 = e.clientX; y0 = e.clientY; b.setPointerCapture(e.pointerId); line(id) }
      b.onpointermove = e => { if (!on) return; if (!moved && Math.hypot(e.clientX-x0,e.clientY-y0) < 9) return; if (!ghost) { moved = true; ghost = b.firstChild.cloneNode(true); ghost.classList.add('c10-ghost'); document.getElementById('app').append(ghost); b.classList.add('away') } ghost.style.left = e.clientX+'px'; ghost.style.top = e.clientY-24+'px'; const k = near({clientX:e.clientX,clientY:e.clientY-24}); for (const p in pins) pins[p].classList.toggle('hot',p === k) }
      const end = e => { if (!on) return; on = false; b.classList.remove('away'); for (const p in pins) pins[p].classList.remove('hot'); if (ghost) { ghost.remove(); ghost = null; const k = near({clientX:e.clientX,clientY:e.clientY-24}); if (k) place(id,k) } }
      b.onpointerup = end; b.onpointercancel = () => { on = false; ghost?.remove(); ghost = null; b.classList.remove('away') }; b.onkeydown = e => { if (e.key === 'Enter') { e.preventDefault(); line(id) } }
    }
    function draw(fresh) {
      for (const p of d.posts) { const id = at(p.id), pin = pins[p.id], i = pin.querySelector('i'); pin.classList.toggle('full',!!id); pin.classList.toggle('drop',fresh === p.id); if (pin.dataset.who !== (id || '')) { pin.dataset.who = id || ''; i.replaceChildren(...id ? [api.face(api.person(id),'mid')] : []) } }
      for (const id in cards) { cards[id].disabled = !!put[id]; cards[id].classList.toggle('used',!!put[id]) }
      const full = Object.keys(put).length === d.people.length; test.hidden = !full || testing; row.hidden = tip.hidden = full
    }
    function place(id,post) {
      if (testing) return
      if (!id) { const back = at(post); if (!back) return api.say(d.tip); delete put[back]; root.classList.remove('bad'); pins[post].classList.remove('hole'); api.save({put}); draw(); line(back); return }  // take him off his post again
      const was = at(post); if (was) delete put[was]
      put[id] = post; pins[post].classList.remove('hole'); line(null); api.say(null); api.save({put}); draw(post); api.sound('latch'); api.buzz(18)
    }
    const walks = {door:[[112,dy],[96,dy]],roof:[[4,13.500],[PX(posts.roof.x)-9,13.500]],jug:[[PX(d.after.x)+4,d.after.y],[jx+12,jy+6]],light:[[PX(d.after.x),d.after.y+6],[lx+9,ly+3]]}, seat = [62,47]
    const lamp = (ms,then) => { api.later(() => { art.classList.add('sag'); night.classList.add('on'); api.sound('click'); api.buzz(24) },420); api.later(() => { art.classList.remove('sag'); night.classList.remove('on'); then?.() },420+ms) }
    const go = ([x,y],still) => { if (still) dot.style.transition = 'none'; dot.style.left = x/1.1+'%'; dot.style.top = y+'%'; if (still) { void dot.offsetWidth; dot.style.transition = '' } }
    function run() {
      if (testing) return
      testing = true; test.hidden = true; api.say(null); root.classList.add('test'); let i = 0; const holes = []
      const next = () => {
        dot.classList.remove('stop','in')
        if (i >= d.tests.length) {
          dot.classList.remove('on'); cap.replaceChildren(); testing = false; root.classList.remove('test')
          if (holes.length) { for (const k of holes) { delete put[at(k)]; pins[k].classList.add('hole') } api.save({put}); draw(); api.miss(d.fail); return }
          art.classList.add('steady'); for (const p of d.posts) art.querySelector('[data-k="'+p.id+'"]').classList.add('on')
          api.save({tested:true}); root.classList.add('ira'); api.sound('tick'); api.later(sign,1300); test.hidden = true; return
        }
        const x = d.tests[i++], ok = who[at(x.post)].post === x.post, [a,b] = walks[x.post]; cap.replaceChildren(api.copy([ok ? x.t : x.bad])); cap.classList.toggle('bad',!ok); go(a,true); dot.classList.add('on')
        api.later(() => go(b),30); if (x.post === 'light') lamp(ok ? 1000 : 2300)
        api.later(() => {
          if (ok) { dot.classList.add('stop'); pins[x.post].classList.remove('drop'); void pins[x.post].offsetWidth; pins[x.post].classList.add('drop'); api.sound(x.post === 'light' ? 'tick' : 'latch'); api.buzz(12); return }
          holes.push(x.post); pins[x.post].classList.add('hole'); go(seat); dot.classList.add('in'); api.sound('heart'); api.buzz([30,60,30])
        },620)
        api.later(next,x.post === 'light' ? (ok ? 2100 : 3300) : ok ? 950 : 2500)
      }
      next()
    }
    // ---- and she signs it
    function sign() {
      if (root.classList.contains('signing')) return
      root.classList.add('signing'); row.hidden = tip.hidden = test.hidden = true; api.say(d.signsay); api.sound('paper')
      const sheet = div('c10-form'), paper = api.paper(d.sheet), pad = canvas('c10-pen',600,216), box = div('c10-line-here'); const here = el('em',null,t(d.finger)); box.append(el('small',null,t(d.sheet.foot)),pad,here); paper.querySelector('footer')?.remove(); paper.append(box); sheet.append(paper); root.append(sheet)
      const g = pad.getContext('2d'); g.lineWidth = 7; g.lineCap = g.lineJoin = 'round'; g.strokeStyle = '#1d2c6b'; let strokes = [], cur = null, long = 0
      const pos = e => { const r = pad.getBoundingClientRect(); return [(e.clientX-r.x)/r.width*100,(e.clientY-r.y)/r.height*36] }
      const done = api.button('t-choice main',d.signed,() => finish(strokes)), clear = api.button('t-text-btn',d.again,() => { strokes = []; long = 0; g.clearRect(0,0,600,216); done.disabled = true; here.hidden = false; api.sound('paper') }), name = api.button('t-text-btn',d.typed,() => finish([])), links = div('c10-links'); done.disabled = true; links.append(clear,name); controls.append(done,links)
      pad.onpointerdown = e => { e.preventDefault(); try { pad.setPointerCapture(e.pointerId) } catch {} cur = [pos(e)]; strokes.push(cur); here.hidden = true; api.sound('type') }
      pad.onpointermove = e => { if (!cur) return; const q = pos(e), z = cur.at(-1), far = Math.hypot(q[0]-z[0],q[1]-z[1]); if (far < 1.6) return; cur.push(q); long += far; g.beginPath(); g.moveTo(z[0]*6,z[1]*6); g.lineTo(q[0]*6,q[1]*6); g.stroke(); if (long > 34) done.disabled = false }
      pad.onpointerup = pad.onpointercancel = () => { cur = null }
      const finish = list => { let sig = packed(list.map(st => st.filter((_,i) => i % 2 === 0 || i === st.length-1)).slice(0,14)); if (sig.length > 900) sig = packed(list.map(st => st.filter((_,i) => i % 5 === 0 || i === st.length-1)).slice(0,14)).slice(0,900); api.sound('latch'); api.buzz(20); api.win({set:{c10_sig:sig}}) }
      signNow = () => finish([])
    }
    let signNow = null
    draw(); if (api.part.tested && !api.part.solved) { root.classList.add('ira'); test.hidden = true; api.later(() => sign(),300) }
    return {solve() { for (const p of d.people) if (put[p.id] !== p.post) { line(p.id,true); place(p.id,p.post) } run(); const go2 = () => signNow ? signNow() : setTimeout(go2,40); go2() }}
  })

  // =====================================================================  three names, one pen
  // hold a proof, draw the line through a name. two of them take the ink. the third does not.
  TAREEKH.play('c10_strike', api => {
    const {frame,controls,data:d} = api, root = div('c10-strike'), sheet = div('c10-names'), gone = new Set(api.part.gone || []); let hold = null, over = false
    sheet.append(el('header',null,t(d.head))); const list = div('c10-rows'); sheet.append(list)
    const foot = el('footer'); foot.append(el('span',null,t(d.foot)),signature()); sheet.append(foot,el('b','t-stamp',t(d.stamp))); root.append(sheet); frame.append(root)
    const rows = d.names.map((x,i) => { const p = api.person(x.id), b = el('button','c10-name'); b.type = 'button'; b.append(api.face(p,'mid'),el('b',null,t(p.name).replace(/^(Constable|Inspector) /,'')),el('small',null,t(x.role))); const cv = canvas('c10-ink',600,90); b.append(cv); list.append(b); pen(b,cv,i); return {b,cv} })
    const tip = el('p','k-tip',t(d.tip)), tray = div('c10-tray'); controls.append(tip,tray)
    const slips = d.slips.map((x,i) => { const b = el('button','c10-slip'); b.type = 'button'; b.append(el('small',null,x.at),el('span',null,t(x.t))); b.onclick = () => { if (over) return; hold = hold === i ? null : i; api.sound('paper'); api.say(null); mark() }; tray.append(b); return b })
    const mark = () => { slips.forEach((b,i) => { b.setAttribute('aria-pressed',String(i === hold)); b.disabled = gone.has(d.slips[i].clears) }); root.classList.toggle('armed',hold != null) }
    const stroke = (cv,to,a = 1) => { const g = cv.getContext('2d'); g.clearRect(0,0,600,90); g.globalAlpha = a; g.strokeStyle = '#a82417'; g.lineCap = 'round'; for (const [y,w,k] of [[44,9,0],[50,4,2]]) { g.lineWidth = w; g.beginPath(); g.moveTo(8,y+k); for (let x=20;x<=600*to;x+=20) g.lineTo(x,y+Math.sin(x*.021+k)*5+Math.sin(x*.07)*1.6); g.stroke() } }
    function pen(b,cv,i) {
      let x0 = null, far = 0
      b.onpointerdown = e => { if (over || gone.has(i)) return; x0 = e.clientX; far = 0; try { b.setPointerCapture(e.pointerId) } catch {} }
      b.onpointermove = e => { if (x0 == null || hold == null) return; far = Math.max(far,Math.abs(e.clientX-x0)/b.clientWidth); if (far > .04) stroke(cv,clamp(far*1.25)) }
      b.onpointerup = () => { if (x0 == null) return; x0 = null; if (far > .04 && far < .3) { stroke(cv,0); return } judge(i) }
      b.onpointercancel = () => { x0 = null; if (!gone.has(i)) stroke(cv,0) }
      b.onkeydown = e => { if (e.key === 'Enter' || e.key === ' ') { e.preventDefault(); judge(i) } }
    }
    function judge(i) {
      if (over || gone.has(i)) return
      if (hold == null) return api.say(d.first)
      const slip = d.slips[hold], x = d.names[i], {b,cv} = rows[i]
      if (slip.clears === i && !x.stays) { gone.add(i); stroke(cv,1); b.classList.add('gone'); hold = null; api.save({gone:[...gone]}); api.sound('whoosh'); api.buzz(22); api.say(x.okIf && TAREEKH.test(x.okIf.if,api.flags) ? x.okIf.ok : x.ok); mark(); if (gone.size === d.names.length-1) { root.classList.add('last'); tip.textContent = t(d.last) } return }
      if (slip.clears === i && x.stays && gone.size === d.names.length-1) {
        // the ink does not hold
        over = true; stroke(cv,1); cv.classList.add('dry'); tray.hidden = tip.hidden = true; api.sound('breath'); api.buzz([20,80,20]); root.classList.add('left')
        api.later(() => { api.say(x.stays); const n = api.button('t-choice main',d.next,() => api.win()); controls.append(n); n.scrollIntoView({block:'nearest',behavior:'instant'}) },900); return
      }
      stroke(cv,1); cv.classList.add('dry'); api.later(() => { cv.classList.remove('dry'); if (!gone.has(i)) stroke(cv,0) },700)
      if (slip.clears === i) return api.say(d.early)
      api.miss(slip.why[i] || slip.why.all); hold = null; mark()
    }
    for (const i of gone) { stroke(rows[i].cv,1); rows[i].b.classList.add('gone') } mark(); if (gone.size === d.names.length-1) { root.classList.add('last'); tip.textContent = t(d.last) }
    return {solve() { d.names.forEach((x,i) => { if (!x.stays && !gone.has(i)) { hold = d.slips.findIndex(q => q.clears === i); judge(i) } }); const i = d.names.findIndex(x => x.stays); hold = d.slips.findIndex(q => q.clears === i); judge(i); setTimeout(() => controls.querySelector('.t-choice.main')?.click(),api.fast ? 90 : 1100) }}
  })

  // =====================================================================  a thousand candles
  // seen the way a phone sees it at night: nothing sharp, a thousand warm discs. then they go out, one after another, and one stays.
  const rand = n => { let s = n; return () => (s = (s*16807)%2147483647)/2147483647 }
  const glowTile = (() => { let c; return () => { if (c) return c; c = canvas(null,128,128); const g = c.getContext('2d'), q = g.createRadialGradient(64,64,0,64,64,64); q.addColorStop(0,'rgba(255,214,140,.95)'); q.addColorStop(.09,'rgba(255,184,94,.55)'); q.addColorStop(.3,'rgba(255,140,52,.20)'); q.addColorStop(1,'rgba(255,110,30,0)'); g.fillStyle = q; g.fillRect(0,0,128,128); return c } })()
  function flameShape(g,x,y,h,lean = 0,wide = 1) { g.beginPath(); const w = h*.24*wide; g.moveTo(x,y); g.bezierCurveTo(x-w*1.5,y-h*.10,x-w*1.05+lean*.3,y-h*.55,x+lean,y-h); g.bezierCurveTo(x+w*.95+lean*.3,y-h*.55,x+w*1.5,y-h*.10,x,y) }
  const discTile = (() => { let c; return () => { if (c) return c; c = canvas(null,96,96); const g = c.getContext('2d'), q = g.createRadialGradient(48,48,0,48,48,46); q.addColorStop(0,'rgba(255,206,132,.62)'); q.addColorStop(.62,'rgba(255,184,100,.60)'); q.addColorStop(.86,'rgba(255,196,118,.92)'); q.addColorStop(.95,'rgba(255,170,90,.42)'); q.addColorStop(1,'rgba(255,150,70,0)'); g.fillStyle = q; g.fillRect(0,0,96,96); return c } })()
  TAREEKH.art('c10_gate',box => {
    const w = 800, h = 450, cv = canvas('c10-fill',w,h), g = cv.getContext('2d'), R = rand(41), calm = TK.fx.calm(), back = canvas(null,w,h), b = back.getContext('2d'); box.append(cv)
    b.fillStyle = '#080a10'; b.fillRect(0,0,w,h)
    const far = () => { b.save(); if ('filter' in b) b.filter = 'blur(6px) brightness(.52) saturate(.85)'; const i = pic('line'); b.drawImage(i,0,0,i.naturalWidth,i.naturalHeight*.72,-20,-20,w+40,h*.56+20); b.restore(); const v = b.createLinearGradient(0,h*.16,0,h*.54); v.addColorStop(0,'#080a1000'); v.addColorStop(1,'#0b0c12'); b.fillStyle = v; b.fillRect(0,h*.16,w,h) }
    { const i = pic('line'); if (ready(i)) far(); else i.addEventListener('load',far,{once:true}) }
    // rows of people, far to near: their lights, then the dark of their heads and shoulders in front
    const rows = []
    for (let r=0;r<8;r++) {
      const f = r/7, size = lerp(5,62,f*f*.8+f*.2), y = h*(.40+.62*(f*f*.62+f*.38)), gap = size*2.4, list = [], cr = canvas(null,w,h), c = cr.getContext('2d'); if ('filter' in c) c.filter = 'blur('+lerp(2.4,13,f)+'px)'; c.fillStyle = ['#232838','#1e2230','#191d29','#141722','#10131b','#0c0e15','#090a10','#06070b'][r]
      for (let x=-gap*.5+R()*gap;x<w+gap;x+=gap*(.7+R()*.6)) { const yy = y+(R()-.5)*size; c.beginPath(); c.ellipse(x,yy,size*.62,size*.82,0,0,7); c.fill(); c.beginPath(); c.ellipse(x,yy+size*2.5,size*1.55,size*1.75,0,0,7); c.fill(); if (R() < (r > 5 ? .5 : .85)) list.push({x:x+size*(R()*2.2-1.1),y:yy+size*(.9-R()*1.5),r:lerp(2.6,24,f)*(.8+R()*.4),p:R()*9,o:R(),cold:R() < .07}) }
      rows.push({cr,list})
    }
    const one = {x:.29*w,y:.60*h,r:27,p:1,o:9}; const T0 = performance.now(); let id, lastDraw = 0, s0 = window.TAREEKH_FAST ? 3.6 : 0
    const frame = () => {
      g.globalCompositeOperation = 'source-over'; g.globalAlpha = 1; g.drawImage(back,0,0)
      const light = (c,k) => { const breath = calm ? 1 : .86+.09*Math.sin(s0*(2.1+c.p*.1)+c.p)+.05*Math.sin(s0*7.3+c.p*3), out = c === one || c.o > .93 ? 1 : 1-ss(0,.25,(calm ? 19 : s0-1.6)-c.o*9.5), a = breath*out; if (a < .01) return; g.save(); if (c.cold) { g.globalAlpha = .22*a; g.fillStyle = '#7fa6d8'; g.beginPath(); g.arc(c.x,c.y,c.r*.7,0,7); g.fill(); g.restore(); return } g.globalAlpha = .30*a; const q = c.r*3.4; g.drawImage(glowTile(),c.x-q,c.y-q,q*2,q*2); g.globalAlpha = k*a; g.drawImage(discTile(),c.x-c.r,c.y-c.r,c.r*2,c.r*2); g.restore() }
      rows.forEach((r,n) => { g.globalCompositeOperation = 'source-over'; g.globalAlpha = 1; g.drawImage(r.cr,0,0); g.globalCompositeOperation = 'lighter'; for (const c of r.list) light(c,lerp(.95,.36,n/7)) })
      g.globalCompositeOperation = 'lighter'; light(one,.9); g.globalCompositeOperation = 'source-over'; g.globalAlpha = 1
      const v = g.createRadialGradient(w/2,h*.55,h*.4,w/2,h*.55,w*.62); v.addColorStop(0,'rgba(0,0,0,0)'); v.addColorStop(1,'rgba(2,3,8,.62)'); g.fillStyle = v; g.fillRect(0,0,w,h)
      tiles(); g.save(); g.globalCompositeOperation = 'overlay'; g.globalAlpha = .5; const q = calm ? 0 : Math.floor(s0*12); for (let x=-(q*53)%160;x<w;x+=160) for (let y=-(q*97)%160;y<h;y+=160) g.drawImage(grainTile,x,y); g.restore()
    }
    const loop = now => { if (!cv.isConnected && now-T0 > 900) return; id = requestAnimationFrame(loop); if (now-lastDraw < 66) return; s0 += Math.min(.14,(now-(lastDraw || now))/1000); lastDraw = now; frame() }  // its own time: a slow phone still sees them go out one by one
    frame(); if (!calm && !window.TAREEKH_FAST) id = requestAnimationFrame(loop)
    return () => cancelAnimationFrame(id)
  })

  // One candle in your hands. It leans in the wind; while your thumb shields it, it stands up.
  TAREEKH.art('c10_flame',box => {
    const base = TK.photo('c10_candle','c10-fill'), cv = canvas('c10-fill',800,450), g = cv.getContext('2d'), calm = TK.fx.calm(); box.append(base,cv)
    const X = .5*800, Y = .47*450; let id, shield = 0, gust = 0, old = 0
    const draw = now => {
      const s = now/1000, dt = Math.min(.05,(now-old)/1000); old = now; const btn = box.closest('.t-page')?.querySelector('.k-press-hold'), on = btn?.classList.contains('on') || box.closest('.t-page')?.classList.contains('solved')
      shield = lerp(shield,on ? 1 : 0,1-Math.exp(-dt*(on ? 7 : 3))); gust = calm ? 0 : .55+.45*Math.sin(s*1.7)*Math.sin(s*.9+1); const wild = 1-shield*.90, lean = (gust*62+Math.sin(s*13)*9*wild)*wild, tall = lerp(74+Math.sin(s*17)*10*wild,104+Math.sin(s*5)*3,shield)*(1-gust*.22*wild), b = lerp(.62+.20*Math.sin(s*19)*wild,1,shield)
      base.style.filter = 'brightness('+(b*.98).toFixed(3)+')'; g.clearRect(0,0,800,450); g.globalCompositeOperation = 'lighter'; g.globalAlpha = .55*b; const q = 210+40*shield; g.drawImage(glowTile(),X-q+lean*.3,Y-q-30,q*2,q*2)
      g.globalCompositeOperation = 'source-over'; g.globalAlpha = 1; if ('filter' in g) g.filter = 'blur(1.6px)'
      const f = g.createLinearGradient(0,Y,0,Y-tall); f.addColorStop(0,'rgba(70,110,255,.55)'); f.addColorStop(.16,'rgba(255,140,40,.75)'); f.addColorStop(.55,'#ffc04f'); f.addColorStop(1,'rgba(255,150,40,.85)'); g.fillStyle = f; flameShape(g,X,Y+3,tall,lean,1.050); g.fill()
      const c = g.createLinearGradient(0,Y,0,Y-tall*.8); c.addColorStop(0,'rgba(255,240,200,.25)'); c.addColorStop(.3,'#fff6d8'); c.addColorStop(1,'rgba(255,226,150,.9)'); g.fillStyle = c; flameShape(g,X,Y-tall*.06,tall*.74,lean*.72,.85); g.fill(); if ('filter' in g) g.filter = 'none'
    }
    const t0 = performance.now(), loop = now => { if (!box.isConnected && now-t0 > 900) return; id = requestAnimationFrame(loop); if (now-old > 24) draw(now) }
    old = performance.now(); draw(old+16); if (calm) shield = 1; id = requestAnimationFrame(loop)
    return () => cancelAnimationFrame(id)
  })

  // He is behind bars. Only his face; the light is the corridor's.
  TAREEKH.art('c10_bars',box => {
    box.append(TK.visual({art:'abEdit',x:84,y:22,zoom:2.05,tint:'cold'})); const b = div('c10-bars'); for (let i=0;i<5;i++) b.append(el('i')); box.append(b)
  })
})()
