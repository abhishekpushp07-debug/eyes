// Chapter 7 · the walk behind his back, the writing on the glass, and the pictures of the floor.
// The pictures come from one small three-dimensional model of the ward, so every reflection in the glass is a true one.
;(() => {
  'use strict'
  const TK = TAREEKH, NS = 'http://www.w3.org/2000/svg'
  const sv = (tag,o = {},...kids) => { const n = document.createElementNS(NS,tag); for (const [k,v] of Object.entries(o)) n.setAttribute(k,v); n.append(...kids); return n }
  const calm = () => TK.fx.calm() || !!window.TAREEKH_FAST
  // His walk. One heel is worn away: a hard knock, then a soft one. The sound and the phone's own motor use the same two beats, so you know him before you see him.
  const limp = k => ({tone,hiss}) => { tone(210,96,.07,.34*k); hiss(1900,900,.035,.15*k,2); tone(84,56,.10,.17*k,'sine',.36); hiss(320,170,.08,.07*k,1,'lowpass',.36) }
  if (TK.fx?.add) { TK.fx.add('c07_tak',limp(1)); TK.fx.add('c07_tak2',limp(.55)); TK.fx.add('c07_tak3',limp(.26)); TK.fx.add('c07_boot',({tone,hiss}) => { for (const at of [0,.34]) { tone(98,58,.09,.17,'sine',at); hiss(420,220,.05,.07,1,'bandpass',at) } }) }
  const HIS = ['c07_tak','c07_tak2','c07_tak3'], tread = far => { TK.fx.sound(HIS[far]); TK.fx.buzz(far > 1 ? [9,330,4] : far ? [18,330,7] : [34,320,12]) }
  const busyPage = frame => { const p = frame.closest('.t-page'); if (p && !p.classList.contains('c07-busy')) { p.classList.add('c07-busy'); const s = p.querySelector('.t-story'); if (s) s.scrollTop = 0 } }
  // One photograph-like plate, with a drawing layer in the same crop. zoom, x and y work as for the photographs.
  function plate(box,id,s = {}) {
    const w = document.createElement('div'); w.className = 'c07-plate'; const z = s.zoom || 1, x = s.x ?? 50, y = s.y ?? 50
    w.style.transform = z === 1 ? '' : 'scale('+z+')'; w.style.transformOrigin = x+'% '+y+'%'
    const img = TK.photo(id,'t-image'+(s.tint ? ' tint-'+s.tint : '')); img.style.objectPosition = x+'% '+y+'%'
    const g = sv('svg',{viewBox:'0 0 100 56.25',preserveAspectRatio:(x < 34 ? 'xMin' : x > 66 ? 'xMax' : 'xMid')+'YMid slice','class':'c07-over','aria-hidden':'true'})
    if (x < 34) img.style.objectPosition = '0% 50%'; else if (x > 66) img.style.objectPosition = '100% 50%'; else img.style.objectPosition = '50% 50%'
    if (s.free) img.style.objectPosition = x+'% '+y+'%'
    w.append(img,g); box.append(w); return {g,img,w}
  }
  // The sign on the store door, or the same sign as the glass shows it. q: top left, top right, bottom left of the words.
  function sign(g,q,{kx = 1,ky = 1,lit = 1,dim = 0} = {}) {
    const words = TK.lang === 'en' ? ['STAFF','ONLY'] : ['SIRF','STAFF'], [a,b,c] = q, ux = b[0]-a[0], uy = b[1]-a[1], vx = c[0]-a[0], vy = c[1]-a[1], mx = a[0]+(ux+vx)/2, my = a[1]+(uy+vy)/2
    const n = sv('g',{transform:'matrix('+[ux*kx/100,uy*kx/100,vx*ky/50,vy*ky/50,mx,my].map(v => v.toFixed(5)).join(' ')+')','class':'c07-sign'+(lit ? ' lit' : '')})
    if (lit) n.append(sv('rect',{x:-50,y:-25,width:100,height:50,rx:3,fill:'#f6e7c2',stroke:'#3a2a1c','stroke-width':2.4}))
    words.forEach((t,i) => { const e = sv('text',{x:0,y:i ? 19 : -3,'text-anchor':'middle',textLength:82,lengthAdjust:'spacingAndGlyphs',fill:lit ? '#a11d10' : '#2a0b08',opacity:1-dim}); e.textContent = t; n.append(e) })
    g.append(n); return n
  }
  const beat = (n,frames,ms) => { if (calm() || !n.animate) return () => {}; const a = n.animate(frames,{duration:ms,iterations:Infinity,direction:'alternate',easing:'ease-in-out'}); return () => a.cancel() }
  const glow = (g,id,x,y,r,stops) => { const d = sv('radialGradient',{id}); for (const [o,c,a] of stops) d.append(sv('stop',{offset:o,'stop-color':c,'stop-opacity':a})); const e = sv('circle',{cx:x,cy:y,r,fill:'url(#'+id+')'}); g.append(sv('defs',{},d),e); return e }

  // ───────── the floor from the linen curtain, and the glass when the lights are out
  TAREEKH.art('c07_baithak',(box,s) => {
    if (s.v === 'torch') {
      const {g} = plate(box,'c07_torch',s); sign(g,[[88.18,19.84],[78.12,20],[88.14,22.87]],{kx:1.12,ky:2.1})
      const e = glow(g,'c07t',83.2,24.8,13,[[0,'#fff3cf',.55],[.45,'#ffe2a0',.16],[1,'#ffd98a',0]]); return beat(e,[{opacity:.75},{opacity:1},{opacity:.6}],1300)
    }
    const {g} = plate(box,'c07_hall',s); sign(g,[[19.29,13.49],[12.83,13.26],[19.38,15.55]],{kx:1.75,ky:2.7})
    // two socks on a string, inside the glass
    g.append(sv('path',{d:'M0 24.6Q8 27.4 16.6 25.2',fill:'none',stroke:'#c7dcff','stroke-width':.22,opacity:.8}),...[[5.2,26.2,5],[8.3,26.5,-6]].map(([x,y,r]) => sv('path',{d:'M-.75 0h1.5v2.6q1.6 .3 1.700 1.100 0 .8-1.100 .8H-.2Q-.8 4.400-.75 3.600z',fill:'#6fb2ff',stroke:'#dcebff','stroke-width':.12,transform:'translate('+x+' '+y+') rotate('+r+')'})))
    // the heel that is worn to the white
    g.append(sv('path',{d:'M46 49.500q.4-1.300 1.400-1.200 1.100 .2 1 1.400l-.2.8q-1.100.4-2.200 0z',fill:'#cfcab9',opacity:.72,style:'filter:blur(.16px)'}))
  })

  // ───────── the ward
  TAREEKH.art('c07_ward',(box,s) => {
    if (s.v !== 'beep') { const {g} = plate(box,'c07_ward',s); g.append(sv('path',{d:'M36.6 33.2l3 .5v2.4l-3-.4z',fill:'#efe6cf',opacity:.95}),sv('path',{d:'M37 34l2.1.35M37 34.7l1.3.2',stroke:'#4a3a2a','stroke-width':.22})); return }
    const {g} = plate(box,'c07_beep',s), id = 'c07b', q = [[47.6,18.6],[80.3,17.5],[77.6,36.6],[47.9,38.1]]
    g.append(sv('defs',{},sv('clipPath',{id},sv('polygon',{points:q.map(p => p.join()).join(' ')}))))
    const line = sv('path',{fill:'none',stroke:'#ff5a42','stroke-width':.62,'stroke-linejoin':'round'}), dot = sv('circle',{r:.75,fill:'#ffd0c4'}), box2 = sv('g',{'clip-path':'url(#'+id+')'})
    for (let i=1;i<6;i++) box2.append(sv('path',{d:'M'+(47+i*5.6)+' 16v26',stroke:'#ff5a42',opacity:.1,'stroke-width':.18})); box2.append(line,dot); g.append(box2)
    const label = sv('text',{x:49.4,y:22,fill:'#ff8f7c','font-size':2.6,'font-family':'Mono'}); label.textContent = TK.lang === 'en' ? 'BED 2' : 'BISTAR 2'; g.append(label)
    const wave = t => { const k = (t%1+1)%1; return k < .10 ? Math.sin(k/.10*Math.PI)*.9 : k < .2 ? 0 : k < .235 ? 1.2 : k < .285 ? -6.6 : k < .33 ? 2.7 : k < .50 ? 0 : k < .66 ? -Math.sin((k-.5)/.16*Math.PI)*1.5 : 0 }
    const draw = ms => { const head = ms/1000*13%30; let d = ''; for (let x=0;x<=30;x+=.3) { const age = head-x < 0 ? head-x+30 : head-x; if (age > 27) { d += ' '; continue } d += (d && d.at(-1) !== ' ' ? 'L' : 'M')+(48.6+x).toFixed(1)+' '+(30.4-x*.035+wave(x/5.4+Math.floor((ms/1000*13-age)/30)*.37)).toFixed(2) } line.setAttribute('d',d); dot.setAttribute('cx',48.6+head); dot.setAttribute('cy',30.4-head*.035+wave(head/5.4+Math.floor(ms/1000*13/30)*.37)) }
    if (calm()) { draw(1900); return } let r; const loop = ms => { if (!g.isConnected) return; draw(ms); r = requestAnimationFrame(loop) }; draw(1900); r = requestAnimationFrame(loop); return () => cancelAnimationFrame(r)
  })

  // ───────── him, through the glass. A shape, never a face.
  TAREEKH.art('c07_face',(box,s) => {
    const v = s.v || 'day'
    if (v === 'day') { const {g} = plate(box,'c07_day',s); sign(g,[[18.32,18.32],[31.66,18.22],[18.36,22.49]],{kx:1.04,ky:1.95}); return }
    if (v === 'five') { const {g} = plate(box,'c07_five',s); return beat(glow(g,'c07p',36,32,11,[[0,'#bcd6ff',.26],[.6,'#a9c9ff',.12],[1,'#9fc2ff',0]]),[{opacity:.35},{opacity:1}],1900) }
    const {g} = plate(box,'c07_dark',s); return beat(glow(g,'c07d',61.4,21,3.4,[[0,'#dcebff',.30],[1,'#dcebff',0]]),[{opacity:.3},{opacity:1}],2400)
  })
  // ───────── the other corners of the same night
  const SHOTS = {lift:'c07_lift',lane:'c07_lane',seedhi:'c07_seedhi',zameen:'c07_zameen',khaali:'c07_khaali'}
  TAREEKH.art('c07_shot',(box,s) => {
    const {g} = plate(box,SHOTS[s.v],s)
    if (s.v === 'lift') { const n = sv('text',{x:56.3,y:8.95,'text-anchor':'middle','font-size':2.5,'font-family':'Mono',fill:'#2a0500'}); n.textContent = '3'; g.append(n); return beat(glow(g,'c07l',56.3,8.1,9,[[0,'#ff6a3c',.55],[.4,'#ff4a20',.18],[1,'#ff4a20',0]]),[{opacity:.5},{opacity:1}],900) }
    if (s.v === 'seedhi') return beat(glow(g,'c07s',45.25,26.4,14,[[0,'#fffbe8',.95],[.16,'#fff0c4',.5],[.45,'#ffdf9a',.14],[1,'#ffd98a',0]]),[{opacity:.6},{opacity:1},{opacity:.72}],420)
    if (s.v === 'zameen') return beat(glow(g,'c07z',47.6,45.6,16,[[0,'#fff3cf',.5],[.4,'#ffe6b0',.13],[1,'#ffe6b0',0]]),[{opacity:.6},{opacity:1}],1700)
    if (s.v === 'khaali') { // he is gone from the glass. Five more steps, each one softer
      if (calm()) return; const ids = [0,1,1,2,2].map((far,i) => setTimeout(() => box.isConnected && tread(far),900+i*1050)); return () => ids.forEach(clearTimeout) }
    if (s.v === 'lane') return beat(glow(g,'c07k',89.9,17,20,[[0,'#ffd99a',.5],[.35,'#ffc46a',.16],[1,'#ffc46a',0]]),[{opacity:.8},{opacity:1},{opacity:.7}],700)
  })
  TAREEKH.art('c07_feet',(box,s) => { const {g} = plate(box,['c07_feet0','c07_feet1','c07_feet2','c07_feet3','c07_feet4','c07_feet5'][s.v || 0],s); if (s.v === 3) g.append(sv('path',{d:'M42.4 38.2q1.500-1.700 2.700.4 1.900-2.800 4.400-.4l.4 4.700q-3.700 1.500-7.500 0z',fill:'#cfcdc4',opacity:.42,style:'filter:blur(.4px)'})) })

  // ───────── the cold open: the bottom of a curtain, and what stands behind it
  // view: {shoes, near 0..1 (he comes up to the cloth), away 0..1 (he walks off to the right), lean 0..1 (his shadow bends down), push 0..1 (one finger on the cloth), lift 0..1 (the light of the lift on the floor)}
  function curtain(cv) {
    const W = cv.width = 960, H = cv.height = 720, c = cv.getContext('2d')
    const cloth = document.createElement('canvas'); cloth.width = W; cloth.height = H; const k = cloth.getContext('2d'), R = (() => { let a = 7; return () => (a = a*16807%2147483647)/2147483647 })()
    const im = k.createImageData(W,H), hem = x => 545+7*Math.sin(x/47)+5*Math.sin(x/19+1)+4*Math.sin(x/111)
    for (let x=0;x<W;x++) { const f = .5+.5*Math.sin(x/21+1.7*Math.sin(x/93)+.6*Math.sin(x/37)), f2 = .5+.5*Math.sin(x/8.3+x/61), b = hem(x); for (let y=0;y<H;y++) { const i = (y*W+x)*4; if (y > b) continue; const low = Math.max(0,1-(b-y)/210), l = (.35+.65*f**1.4)*(.78+.22*f2), n = (R()-.5)*7; im.data[i] = 15+17*l+20*low*low*l+n; im.data[i+1] = 21+23*l+44*low*low*l+n; im.data[i+2] = 27+31*l+98*low*low*l+n; im.data[i+3] = 255 } }
    k.putImageData(im,0,0)
    // his shadow on the cloth, painted once and then only moved
    const man = document.createElement('canvas'); man.width = 700; man.height = 760; const m = man.getContext('2d'); if ('filter' in m) m.filter = 'blur(15px)'; m.fillStyle = '#01030a'; m.beginPath(); m.ellipse(350,150,64,84,0,0,7); m.fill(); m.beginPath(); m.moveTo(318,200); m.bezierCurveTo(316,262,186,262,158,330); m.bezierCurveTo(140,420,150,560,166,760); m.lineTo(534,760); m.bezierCurveTo(550,560,560,420,542,330); m.bezierCurveTo(514,262,384,262,382,200); m.closePath(); m.fill()
    // his hand flat on the cloth: it touches, so its shadow is sharper than the rest of him
    const palm = document.createElement('canvas'); palm.width = 380; palm.height = 340; const h = palm.getContext('2d'); if ('filter' in h) h.filter = 'blur(5px)'; h.strokeStyle = h.fillStyle = '#01030a'; h.lineCap = h.lineJoin = 'round'
    for (const [w,...q] of [[33,168,196,136,118,122,64],[34,190,186,182,98,178,32],[33,214,190,226,104,232,44],[29,234,206,262,134,276,86],[35,150,232,106,206,72,170]]) { h.lineWidth = w; h.beginPath(); h.moveTo(q[0],q[1]); h.quadraticCurveTo(q[2],q[3],q[4],q[5]); h.stroke() }
    h.beginPath(); h.moveTo(146,186); h.bezierCurveTo(176,164,226,166,250,196); h.bezierCurveTo(262,238,244,270,226,300); h.lineTo(214,340); h.lineTo(160,340); h.bezierCurveTo(158,300,128,262,146,186); h.fill()
    // toes towards us
    const shoe = (x,turn,z = 1,dy = 0) => { c.save(); c.translate(x,530+dy); c.scale(turn*z,z); c.translate(0,-530); c.fillStyle = '#03050a'; c.beginPath(); c.moveTo(-27,530); c.bezierCurveTo(-30,556,-38,574,-43,598); c.bezierCurveTo(-49,632,-22,644,4,643); c.bezierCurveTo(38,643,50,626,43,597); c.bezierCurveTo(38,574,29,556,26,530); c.closePath(); c.fill(); const s = c.createRadialGradient(-6,604,2,-6,606,34); s.addColorStop(0,'#7fa9ff20'); s.addColorStop(1,'#7fa9ff00'); c.fillStyle = s; c.beginPath(); c.ellipse(-6,604,30,16,-.1,0,7); c.fill(); c.strokeStyle = '#6f97e826'; c.lineWidth = 2; c.beginPath(); c.moveTo(-41,624); c.bezierCurveTo(-24,640,26,640,42,622); c.stroke(); c.restore() }
    return (ms,{shoes = true,near = 0,away = 0,lean = 0,push = 0,lift = 0} = {}) => {
      const sway = calm() ? 0 : Math.sin(ms/1500)*3, g = c.createLinearGradient(0,520,0,H); g.addColorStop(0,'#2b62c8'); g.addColorStop(.35,'#17387e'); g.addColorStop(1,'#050a18'); c.fillStyle = g; c.fillRect(0,500,W,H-500)
      const q = c.createRadialGradient(480,560,20,480,580,420); q.addColorStop(0,'#7fb0ff88'); q.addColorStop(1,'#0000'); c.fillStyle = q; c.fillRect(0,500,W,H-500)
      if (lift) { const l = c.createLinearGradient(W,0,W*(1-.86*lift),0); l.addColorStop(0,'rgba(255,186,92,'+.75*lift+')'); l.addColorStop(1,'rgba(255,170,80,0)'); c.fillStyle = l; c.fillRect(0,540,W,H-540) }
      const mid = 478+away*620, gap = 60+26*near, z = 1+.62*near, step = away > 0 && away < 1 ? Math.abs(Math.sin(away*Math.PI*5))*-14 : 0
      if (shoes && away < 1) {
        for (const x of [mid-gap,mid+gap]) for (let i=0;i<9;i++) { const h = c.createLinearGradient(0,630,0,H); h.addColorStop(0,'#02040a3c'); h.addColorStop(1,'#02040a00'); c.fillStyle = h; c.beginPath(); c.moveTo(x-26*z-i*2.500,634); c.lineTo(x+26*z+i*2.500,634); c.lineTo(x+(x-480)*.55+44+i*6,H); c.lineTo(x+(x-480)*.55-44-i*6,H); c.fill() }
        shoe(mid-gap,1,z,step); shoe(mid+gap,-1,z,-step*.6)
      }
      c.drawImage(cloth,sway,0,W+6,H)
      if (near && away < 1) { c.save(); c.globalAlpha = near*(1-away*.5); c.globalCompositeOperation = 'screen'; const b = c.createRadialGradient(mid,330,60,mid,360,470); b.addColorStop(0,'#1c3f86'); b.addColorStop(1,'#00000000'); c.fillStyle = b; c.fillRect(0,0,W,552); c.globalCompositeOperation = 'source-over'; c.globalAlpha = near*.93*(1-away*.4); c.beginPath(); c.rect(0,0,W,548); c.clip(); const sz = 1+.10*lean; c.drawImage(man,mid-350*sz,-34+lean*66,700*sz,760*sz); c.restore() }
      if (push) { c.save(); c.globalAlpha = push; const p = c.createRadialGradient(676,392,20,676,392,190); p.addColorStop(0,'#1f468f80'); p.addColorStop(1,'#1f468f00'); c.globalCompositeOperation = 'screen'; c.fillStyle = p; c.fillRect(470,190,420,358); c.globalCompositeOperation = 'source-over'; c.drawImage(palm,486,222-(1-push)*10); c.restore() }
      const v = c.createRadialGradient(480,470,160,480,430,640); v.addColorStop(0,'#0000'); v.addColorStop(1,'#000000d0'); c.fillStyle = v; c.fillRect(0,0,W,H)
    }
  }
  TAREEKH.art('c07_parda',(box,s) => {
    const cv = document.createElement('canvas'); cv.className = 'c07-full'; box.append(cv); const draw = curtain(cv), how = {shoes:s.v !== 'gone'}; let r
    draw(0,how); if (calm()) return; const loop = ms => { if (!cv.isConnected) return; draw(ms,how); r = requestAnimationFrame(loop) }; r = requestAnimationFrame(loop); return () => cancelAnimationFrame(r)
  })

  // ───────── Maa's clock: 28 rolls over and lands on 1
  TAREEKH.art('c07_clock',(box,s) => {
    const {g} = plate(box,'c07_clock',s), X = 50, Y = 36.02, t = (n,dy) => { const e = sv('text',{x:X,y:Y+1.45+dy,'text-anchor':'middle','font-size':4.2,'font-family':'Title',fill:'#2a1a12'}); e.textContent = n; return e }
    g.append(sv('defs',{},sv('clipPath',{id:'c07c'},sv('rect',{x:X-3,y:Y-2,width:6,height:4})))); const roll = sv('g'), clip = sv('g',{'clip-path':'url(#c07c)'},roll); g.append(clip)
    if (s.v === '29') { roll.append(t('1',0)); const p = sv('g',{transform:'rotate(-7 50 36)'}); p.append(sv('rect',{x:X-5.2,y:Y-3.6,width:10.4,height:7.2,fill:'#f7efd8',stroke:'#c9b48a','stroke-width':.15}),sv('rect',{x:X-2.6,y:Y-4.7,width:5.2,height:1.9,fill:'#e9dcae',opacity:.75})); const n = t('29',.3); n.setAttribute('font-size',5.6); n.setAttribute('font-style','italic'); n.setAttribute('fill','#1c3f8c'); p.append(n); g.append(p); return }
    roll.append(t('28',0),t('1',4.6)); const hand = sv('path',{d:'M50 28.6L50 9.4',stroke:'#8d2115','stroke-width':.32}); g.append(hand); let id, i = 0; const at = n => { hand.setAttribute('transform','rotate('+n*6+' 50 26.03)') }; at(0)
    const land = () => { roll.style.transform = 'translateY(-4.6px)' }; if (calm()) { land(); return }
    roll.style.transition = 'transform .5s cubic-bezier(.5,0,.3,1.5)'; const one = setTimeout(() => { if (roll.isConnected) { land(); TK.fx.sound('latch') } },1100); id = setInterval(() => at(++i),1000); return () => { clearTimeout(one); clearInterval(id) }
  })

  // ───────── Kadam's pencil map, on the back of a child's drawing
  TAREEKH.art('c07_map',(box,s) => {
    const L = TK.lang === 'en', g = sv('svg',{viewBox:'0 0 100 56.25',preserveAspectRatio:'xMidYMid slice','class':'c07-over','aria-hidden':'true'}); box.classList.add('c07-paper'); box.append(g)
    const u = 'c07m'+Math.random().toString(36).slice(2,7); g.append(sv('defs',{},sv('filter',{id:u,x:'-5%',y:'-5%',width:'110%',height:'110%'},sv('feTurbulence',{type:'fractalNoise',baseFrequency:'.11',numOctaves:3,seed:4,result:'n'}),sv('feDisplacementMap',{in:'SourceGraphic',in2:'n',scale:.95}))))
    const cray = sv('g',{fill:'none','stroke-linecap':'round','stroke-linejoin':'round',filter:'url(#'+u+')',opacity:.62})
    const c = (d,col,w = .95) => cray.append(sv('path',{d,stroke:col,'stroke-width':w})); c('M71 50.5h22.5l-.4-5.2-6.200-.9-3.300-4.700H74l-.7 5-2.300.8z','#c4452f'); c('M75.200 44.500l.5-3.400h6.300l2.300 3.400z','#3a6fb5',.8); c('M73 47.200h18M72.500 48.800h19','#c4452f',.7); c('M76.500 50.500a2.400 2.400 0 1 0 .1 0M88 50.500a2.400 2.400 0 1 0 .1 0','#3b3430',1.050); c('M66 53.600q6 .9 12 0t19 .3','#5d8f4e',1.1); c('M95 38.500a2.600 2.600 0 1 0 .1 0M95 34.800v-1.200M91.500 37l-1-.7','#e0a32c',.9); g.append(cray)
    const jeep = sv('text',{x:82,y:37.400,'text-anchor':'middle','font-size':3.3,'font-family':'Title',fill:'#3a6fb5',opacity:.68,transform:'rotate(-5 82 37)'}); jeep.textContent = L ? 'BABA’S JEEP' : 'BABA KI JEEP'; g.append(jeep)
    const pen = sv('g',{fill:'none',stroke:'#3c3a3d','stroke-width':.42,'stroke-linecap':'round',filter:'url(#'+u+')'}), p = (d,o = {}) => pen.append(sv('path',{d,...o}))
    p('M4 4.200h89.500v30.200M4 4.200v45.500h25.500M4 4.700l89 .1'); p('M31 4.200v7M31 15.500v25.500M31.900 15.500v25.500',{'stroke-width':.75}); p('M31 11.200l-4.600 3.400',{'stroke-width':.5}); p('M31 41v8.500h7M61 49.500h8M69 49.500V34'); p('M69 4.200v13.300M69 26.500V34h24.500M69 17.500l5-2.600')
    p('M38 49.500v4.500h23v-4.500M42 49.500q1.300 1.500 2.600 0t2.600 0 2.600 0 2.600 0 2.600 0'); for (let i=0;i<4;i++) p('M8 '+(12+i*8.600)+'h8.500v4.600H8zM8 '+(13.300+i*8.600)+'h8.500'); p('M8 37.800l8.500 4.600M16.500 37.800L8 42.400',{'stroke-width':.25}); for (const [x,y] of [[50,33],[45,13]]) p('M'+x+' '+y+'h10.500v2.700h-10.500zM'+(x+3.500)+' '+y+'v2.700M'+(x+7)+' '+y+'v2.700')
    p('M32.500 18l3 3M32.500 24l3 3M32.500 30l3 3',{'stroke-width':.22,opacity:.7}); p('M75 7.500h9v7h-9zM79.500 7.500v7M87 7v8M88.500 7v8M90 7v8'); p('M60 27q4-4.500 8.300-5M68.300 22l-2.600-.4M68.300 22l-1.400 2.200',{stroke:'#a53222','stroke-width':.5}); g.append(pen)
    const w = (x,y,hi,en,o = {}) => { const e = sv('text',{x,y,'text-anchor':'middle','font-size':3.2,'font-family':'Title','font-style':'italic',fill:'#33302f',...o}); e.textContent = L ? en : hi; g.append(e) }
    w(21.500,9.800,'Ward','Ward',{'font-size':3.7}); w(36.500,8.900,'sheesha','glass',{'font-size':2.7}); w(81,31.500,'Store','Store',{'font-size':3.7}); w(49.500,52.900,'Kapdon ka kamra','Linen room',{'font-size':2.9}); w(50,20,'Baithak','Waiting area',{'font-size':3.1}); w(79.500,17.900,'lift, seedhi','lift, stairs',{'font-size':2.6})
    w(52,29,'','01:47',{'font-size':4.4,fill:'#a53222'}); if (!L) g.lastChild.textContent = '01:47'
  })

  // ═════════ 0 · The breath between the bells ═════════
  // He is on the other side of the cloth. You must breathe. The lift bell is the only noise that covers it.
  TAREEKH.play('c07_saans',api => {
    const {el,frame,controls,data:d,t} = api, NEED = 3, WAIT = [2300,3300,2500,3900,2800,3500], COME = 850, RING = 1450, LATE = 260, AIR = 8800
    let got = api.part.got || 0, air = 1, on = false, over = false, phase = 'wait', clock = WAIT[got], n = got, last = 0, late = 0, drew = {near:0,lean:0,push:0,lift:0,away:0}, want = {near:1,lean:0,push:0,lift:0}, calmTill = 0, leaving = 0
    frame.classList.add('c07-saans'); const cv = el('canvas','c07-full'); frame.append(cv); const paint = curtain(cv)
    const lungs = el('div','c07-lungs'); frame.append(lungs)
    const cap = el('div','c07-cap c07-bell'); cap.setAttribute('aria-live','polite'); cap.append(sv('svg',{viewBox:'0 0 32 32','aria-hidden':'true'},sv('path',{d:'M16 4c-6 0-8 5-8 10 0 6-3 7-3 9h22c0-2-3-3-3-9 0-5-2-10-8-10zM13 26q3 3 6 0'}),sv('path',{'class':'ray',d:'M3 9Q1 13 2 17M29 9q2 4 1 8'}))); const words = el('b',null,''), txt = el('span'); txt.append(el('small',null,t(['Lift','The lift'])),words); cap.append(txt); frame.append(cap)
    const go = el('button','t-choice main c07-go'); go.type = 'button'; const label = el('span',null,t(d.start)), bar = el('i','c07-air'); go.append(bar,label); const dots = el('div','c07-breaths'); dots.setAttribute('role','img'); for (let i=0;i<NEED;i++) dots.append(el('i')); controls.append(dots,go)
    const tell = (pair,kind) => { words.textContent = t(pair); if (cap.dataset.bell !== kind) { cap.dataset.bell = kind; cap.classList.remove('pop'); void cap.offsetWidth; cap.classList.add('pop') } }
    const marks = () => { [...dots.children].forEach((x,i) => x.classList.toggle('on',i < got)); dots.setAttribute('aria-label',got+' / '+NEED) }
    const lung = () => { lungs.style.setProperty('--a',Math.max(0,air).toFixed(3)); bar.style.transform = 'scaleX('+Math.max(0,air)+')'; go.classList.toggle('low',air < .34) }
    const to = (x,ms) => { phase = x; clock = ms; want.lift = x === 'wait' ? 0 : 1; tell(x === 'wait' ? d.wait : x === 'come' ? d.come : d.ring,x); if (x === 'ring') { api.sound('bell'); api.buzz(16) } }
    const leave = () => { over = true; go.disabled = true; api.pulse(false); want.push = want.lean = want.lift = 0; tell(d.go,'wait'); if (api.fast || api.calm) return api.win(); leaving = 1; [0,1,2].forEach(i => api.later(() => tread(i),150+i*700)); api.later(() => api.win(),2450) }
    const start = () => { if (on) return; on = true; label.textContent = t(d.label); busyPage(frame); api.say(null); api.pulse(760); to('wait',WAIT[n%WAIT.length]) }
    const good = () => { got++; n++; air = 1; late = 0; api.sound('breath'); api.buzz(8); api.save({got}); marks(); lung(); api.say(null); if (got >= NEED) return leave(); to('wait',WAIT[n%WAIT.length]) }
    const heard = pair => { n++; air = Math.min(1,air+.6); calmTill = 1500; want.push = 1; want.lean = 1; api.sound('breath'); api.later(() => api.sound('heart'),420); api.miss(pair,{quiet:true}); api.buzz([40,60,40]); lung(); to('wait',WAIT[n%WAIT.length]) }
    const breathe = () => { if (over) return; if (!on) return start(); if (calmTill > 0) return; phase === 'ring' || late > 0 ? good() : heard(d.slip) }
    // the finger counts when it comes down, not when it lifts; the keyboard still clicks
    let finger = false; go.style.touchAction = 'manipulation'; go.addEventListener('pointerdown',() => { finger = true; breathe() }); go.onclick = () => { if (finger) finger = false; else breathe() }; tell(d.first,'wait'); marks(); lung(); paint(0,drew)
    api.raf(ms => {
      const dt = last ? Math.min(90,ms-last) : 0; last = ms; for (const [k,s] of [['near',900],['lean',520],['push',150],['lift',420]]) drew[k] += (want[k]-drew[k])*Math.min(1,dt/s*2.4); if (leaving) drew.away = Math.min(1,drew.away+dt/2150); paint(ms,drew); if (!on || over) return
      if (calmTill > 0) { calmTill -= dt; if (calmTill <= 0) { want.push = 0; want.lean = 0 } return }
      late -= dt; air -= dt/AIR; lung(); if (air <= 0) return heard(d.gasp); clock -= dt; if (clock > 0) return
      if (phase === 'wait') to('come',COME); else if (phase === 'come') to('ring',RING); else { n++; to('wait',WAIT[n%WAIT.length]); late = LATE }
    })
    return {solve() { if (over) return; on = true; while (got < NEED) good() },stop() { api.pulse(false) }}
  })

  // ═════════ 1 · Past him, behind his back ═════════
  // Hold to walk. His face comes up in the glass; you stop. That is the whole rule.
  const WALK = ['c07_w00','c07_w01','c07_w02','c07_w03','c07_w04','c07_w05','c07_w06','c07_w07','c07_w08','c07_w09','c07_w10','c07_w11','c07_w12','c07_w13']
  const FACE = ['c07_glassfaceL','c07_glassfaceR'] // what the glass shows of him, seen from before him and from past him
  // where to look in each frame (between his back and his face in the glass), and where the face is
  const LOOK = [45,46,47,49,51,52,52,52,52,53,53,52,53,56], AT = [32.5,34,36.7,40.3,44.4,44.8,60.2,59.4,63,66.7,68.8,70.7,73.9,78.1]
  const COVER = [[.29,.39],[.61,.71]]
  TAREEKH.play('c07_corridor',api => {
    const {el,frame,controls,data:d,t} = api, SEC = 7.5, GRACE = 450
    let p = api.part.p || 0, hearts = api.part.hearts ?? 3, down = false, over = false, started = p > 0, looking = false, clock = started ? 1600 : 2600, n = 0, since = 0, safeTill = 0, last = 0, shown = -1, joked = !!api.part.joked, blocked = false, glare = 0, seed = 29, steps = 0, kept = p
    const rnd = () => (seed = seed*16807%2147483647)/2147483647
    const PLAN = [[2600,1500],[2000,1800],[2400,1300],[1500,2800]]
    frame.classList.add('c07-walk')
    const cam = el('div','c07-cam'), a = [0,1].map(() => { const b = el('div','c07-shot'), i = api.photo(WALK[0]), f = api.photo(FACE[0],'c07-his'); b.append(i,f); cam.append(b); return {b,i,f} }); frame.append(cam)
    const keep = [...WALK,...FACE].map(id => { const i = new Image(); const src = TK.asset('art',id); if (src) i.src = src; return i }); void keep
    const chairs = el('div','c07-chairs'), vig = el('div','c07-vig'), blue = el('div','c07-blue'); frame.append(chairs,vig,blue)
    const cap = el('div','c07-cap'); cap.setAttribute('aria-live','polite'); const eye = sv('svg',{viewBox:'0 0 40 24','aria-hidden':'true'},sv('path',{'class':'lid',d:'M2 12Q20 -6 38 12'}),sv('path',{'class':'low',d:'M2 12Q20 30 38 12'}),sv('circle',{'class':'ball',cx:20,cy:12,r:5.4}),sv('path',{'class':'lash',d:'M7 16l-3 4M14 19.500l-1.500 4M20 20.500v4M26 19.500l1.500 4M33 16l3 4'})), words = el('b',null,''); const who = el('small',null,'Lata'); const txt = el('span'); txt.append(who,words); cap.append(eye,txt); frame.append(cap)
    const lives = el('div','c07-lives'); lives.setAttribute('role','img'); for (let i=0;i<3;i++) lives.append(sv('svg',{viewBox:'0 0 24 22'},sv('path',{d:'M12 21C-4 10 3 0 8.500 1.500 10.500 2 12 4.500 12 4.500S13.500 2 15.500 1.500C21 0 28 10 12 21z'}))); frame.append(lives)
    const track = el('div','c07-track'); track.setAttribute('aria-hidden','true'); const run = el('i','run'), me = el('i','me'); track.append(el('i','rail'),run); for (const [x,k] of [[0,'cloth'],[34,'chair'],[66,'chair'],[100,'door']]) { const m = el('i','stop '+k); m.style.left = x+'%'; const pic = {cloth:'M4 3h16M6 3q2 9 0 18M11 3q-2 9 0 18M16 3q2 9 0 18',chair:'M6 3v11h11v7M6 14v7M9 4v7',door:'M6 21V3h12v18M4 21h16M14.500 12v2'}[k]; m.append(sv('svg',{viewBox:'0 0 24 24'},sv('path',{d:pic}))); track.append(m) } track.append(me)
    const go = el('button','t-choice main c07-go'); go.type = 'button'; go.append(el('span',null,t(['Dabaye rakho: chalo','Hold to walk']))); controls.append(track,go)
    const cover = () => COVER.some(([x,y]) => p >= x && p <= y)
    const tell = (pair,kind) => { words.textContent = t(pair).replace(/\s*\n\s*/g,' '); cap.dataset.eye = kind; cap.classList.remove('pop'); void cap.offsetWidth; cap.classList.add('pop') }
    const paint = force => {
      const k = Math.min(WALK.length-1,Math.round(p*(WALK.length-1)))
      if (k !== shown || force) { const walk = shown >= 0 && !force, [on,off] = a[0].b.classList.contains('on') ? [a[1],a[0]] : [a[0],a[1]]; shown = k; on.i.src = TK.asset('art',WALK[k]) || ''; on.f.src = TK.asset('art',FACE[k > 5 ? 1 : 0]) || ''; on.i.style.objectPosition = LOOK[k]+'% 50%'; const cut = Math.min(1,frame.clientWidth/Math.max(1,frame.clientHeight)*.5625); on.f.style.left = (AT[k]-(1-cut)*LOOK[k])/cut+'%'; on.f.style.width = 9.2/cut+'%'; on.b.classList.add('on'); off.b.classList.remove('on'); if (walk) { steps++; api.sound('step'); if (!api.calm) cam.animate([{transform:'translateY(0) scale(1.035)'},{transform:'translateY(1.1%) rotate('+(steps%2 ? .35 : -.35)+'deg) scale(1.05)'},{transform:'translateY(0) scale(1.035)'}],{duration:430,easing:'ease-out'}) } }
      run.style.width = me.style.left = p*100+'%'; const c = cover(); frame.classList.toggle('safe',c); track.classList.toggle('safe',c); [...lives.children].forEach((x,i) => x.classList.toggle('out',i >= hearts)); lives.setAttribute('aria-label',hearts+' / 3')
    }
    const face = on => { looking = on; since = 0; frame.classList.toggle('looking',on); if (on) { tell(n%4 === 3 ? d.long : d.face,'open'); api.sound('breath'); api.pulse(620); api.buzz(24) } else { tell(d.gone,'shut'); api.pulse(false) } }
    const caught = ms => {
      hearts--; blocked = true; down = false; go.classList.remove('on'); safeTill = ms+1500; glare = ms+900; frame.classList.add('seen'); api.sound('heart'); api.buzz(40); tell(d.seen,'open'); api.save({p,hearts,joked})
      if (hearts <= 0) api.later(() => { p = [...COVER].reverse().map(x => x[0]+.04).find(x => x <= p) || 0; hearts = 3; api.save({p,hearts,joked}); frame.classList.remove('seen'); looking = false; clock = 1900; since = 0; face(false); paint(true); api.miss(d.back) },1100)
    }
    const arrive = () => { if (over) return; over = true; p = 1; paint(); api.pulse(false); frame.classList.remove('looking','seen'); frame.classList.add('home'); tell(d.gone,'shut'); api.sound('latch'); api.buzz(30); api.save({p:.7,hearts}); setTimeout(() => api.win(),api.fast ? 20 : 750) }
    const press = e => { if (over || blocked && e?.type !== 'pointerdown') return; blocked = false; down = true; go.classList.add('on'); if (!started) { started = true; tell(d.gone,'shut') } busyPage(frame); api.say(null) }
    const lift = () => { down = false; go.classList.remove('on') }
    for (const x of [go,frame]) { x.style.touchAction = 'none'; x.addEventListener('pointerdown',e => { e.preventDefault(); try { x.setPointerCapture(e.pointerId) } catch {} press(e) }); for (const k of ['pointerup','pointercancel','lostpointercapture']) x.addEventListener(k,lift); x.addEventListener('contextmenu',e => e.preventDefault()) }
    go.onkeydown = e => { if ((e.key === 'Enter' || e.key === ' ') && !e.repeat) { e.preventDefault(); e.stopPropagation(); press({type:'pointerdown'}) } }; go.onkeyup = e => { if (e.key === 'Enter' || e.key === ' ') lift() }
    paint(true); tell(d.gone,'shut')
    api.raf(ms => {
      const dt = Math.min(80,last ? ms-last : 0); last = ms; if (over || !started) return
      since += dt; clock -= dt; if (glare && ms > glare) { glare = 0; if (hearts > 0) frame.classList.remove('seen') }
      if (!looking && clock < 260) frame.classList.add('twitch')
      if (clock <= 0) { frame.classList.remove('twitch'); if (looking) { n++; clock = n < PLAN.length ? PLAN[n][0] : 1800+rnd()*800; face(false) } else { clock = n < PLAN.length ? PLAN[n][1] : 1200+rnd()*700; face(true) } }
      if (down && hearts > 0) { p = Math.min(1,p+dt/1000/SEC); const was = p; paint(); if (cover() && was > kept+.12) { kept = was; api.save({p,hearts,joked}) }; if (p >= 1) return arrive(); if (looking && since > GRACE && !cover() && ms > safeTill) caught(ms) }
      else if (!joked && p > .45 && p < .6 && !looking && clock > 900) { joked = true; tell(d.joke,'shut'); api.save({p,hearts,joked}) }
    })
    return {solve() { started = true; arrive() },stop() { api.pulse(false) }}
  })

  // ═════════ 2 · Writing for the man on the other side ═════════
  // Finger strokes in a unit box, 0 to 1. Drawn once the right way round; the mirror is only x → 1-x.
  const PEN = {
    G:[[[.88,.2],[.7,.06],[.42,.03],[.18,.2],[.1,.5],[.18,.8],[.42,.97],[.7,.94],[.88,.78],[.89,.55],[.58,.55]]], A:[[[.06,.98],[.5,.03],[.94,.98]],[[.24,.64],[.76,.64]]], N:[[[.12,.98],[.12,.03],[.88,.97],[.88,.02]]],
    E:[[[.86,.05],[.14,.05],[.14,.95],[.88,.95]],[[.14,.5],[.7,.5]]], S:[[[.86,.18],[.66,.04],[.36,.04],[.14,.18],[.18,.38],[.5,.49],[.82,.61],[.87,.81],[.66,.96],[.34,.96],[.1,.8]]], H:[[[.12,.03],[.12,.97]],[[.88,.03],[.88,.97]],[[.12,.5],[.88,.5]]],
    R:[[[.14,.98],[.14,.04],[.6,.04],[.84,.17],[.84,.36],[.6,.5],[.14,.5]],[[.5,.5],[.9,.98]]], U:[[[.12,.03],[.12,.68],[.28,.92],[.5,.97],[.72,.92],[.88,.68],[.88,.03]]], K:[[[.14,.03],[.14,.97]],[[.86,.03],[.16,.55]],[[.38,.4],[.9,.97]]],
    O:[[[.5,.03],[.2,.14],[.08,.5],[.2,.86],[.5,.97],[.8,.86],[.92,.5],[.8,.14],[.5,.03]]], T:[[[.06,.05],[.94,.05]],[[.5,.05],[.5,.98]]], P:[[[.14,.98],[.14,.04],[.62,.04],[.87,.18],[.87,.38],[.62,.54],[.14,.54]]]
  }
  const SAME = 'AHOTUIMVWXY'
  const glyph = (ch,flip,w = 34,h = 40) => { const s = sv('svg',{viewBox:'-10 -10 '+(w*2+20)+' '+(h*2+20),'aria-hidden':'true'}); for (const line of PEN[ch]) s.append(sv('polyline',{points:line.map(([x,y]) => (flip ? 1-x : x)*w*2+','+y*h*2).join(' ')})); return s }
  TAREEKH.play('c07_glass',api => {
    const {el,frame,controls,data:d,t,button} = api, word = [...t(d.word)], N = word.length, doc = d.who === 'wadhwa', timer = api.scene.timer
    let slots = Array.from({length:N},(_,i) => api.part.slots?.[i] || null), dir = api.part.dir || 0, cur = -1, fog = api.part.slots ? 1 : 0, over = false, tries = api.part.tries || 0, busy = false, spent = 0, drops = [], strokes = []
    frame.classList.add('c07-glass',doc ? 'doc' : 'him')
    // outside
    const out = el('div','c07-out'), HANDS = ['c07_gw0','c07_gw1','c07_gw2'], pics = (doc ? [HANDS[0],HANDS[1],HANDS[2]] : ['c07_gd']).map((id,i) => { const n = api.photo(id); n.classList.toggle('on',!i); out.append(n); return n }); frame.append(out)
    const beam = el('i','c07-beam'), stairs = el('i','c07-stairs'); frame.append(stairs)
    const cv = el('canvas','c07-fog'); frame.append(cv,beam); const g = cv.getContext('2d'); let W,H,box
    // the small round window: the same glass, from his side
    const lens = el('div','c07-lens'), lcv = el('canvas'), lg = lcv.getContext('2d'); lcv.width = 300; lcv.height = 170; lens.append(lcv,el('small',null,t(['Us paar se','From out there']))); frame.append(lens)
    const row = el('div','c07-slots'); row.style.setProperty('--n',N); const holes = slots.map((_,i) => { const b = el('button','c07-slot'); b.type = 'button'; b.setAttribute('aria-label',String(i+1)); b.onclick = () => tapSlot(i); row.append(b); return b }); frame.append(row)
    const breathe = el('button','c07-breathe'); breathe.type = 'button'; breathe.append(el('span',null,t(['Sheeshe par saans chhodo','Breathe on the glass']))); breathe.onclick = () => mist(); frame.append(breathe)
    // the tray: a column for each letter. Above, the way you know it. Below, turned round. Letters that look the same both ways get one tall tile.
    const tray = el('div','c07-tray'); tray.style.setProperty('--n',N); const mix = N === 6 ? [3,0,5,2,4,1] : [2,0,3,1], keys = []
    mix.forEach((k,col) => { const ch = word[k], both = SAME.includes(ch); for (const flip of both ? [false] : [false,true]) { const b = el('button','c07-key'+(both ? ' both' : '')); b.type = 'button'; b.style.gridColumn = col+1; b.style.gridRow = both ? '1 / span 2' : flip ? 2 : 1; b.setAttribute('aria-label',ch+(flip ? ' ⇄' : '')); b.append(glyph(ch,flip)); b.onclick = () => place(ch,flip); keys.push({b,ch,flip}); tray.append(b) } })
    controls.append(tray); if (api.scene.actions?.length) api.put()
    const note = el('p','c07-ask'); frame.append(note)
    const size = () => { const b = frame.getBoundingClientRect(), k = Math.min(2,devicePixelRatio || 1); W = cv.width = Math.max(2,Math.round(b.width*k)); H = cv.height = Math.max(2,Math.round(b.height*k)); box = holes.map(h => { const r = h.getBoundingClientRect(); return [(r.x-b.x)*k,(r.y-b.y)*k,r.width*k,r.height*k] }); fogTile = null; layer(); draw() }
    let fogTile
    const tile = () => { if (fogTile) return fogTile; const c = el('canvas'); c.width = W; c.height = H; const q = c.getContext('2d'), s = el('canvas'); s.width = 64; s.height = 44; const sg = s.getContext('2d'), im = sg.createImageData(64,44); for (let y=0;y<44;y++) for (let x=0;x<64;x++) { const i = (y*64+x)*4, dx = (x-32)/33, dy = (y-26)/20, e = Math.max(0,1-(dx*dx*dx*dx*.75+dy*dy*dy*dy)), v = .74+.26*Math.random(); im.data[i] = 150; im.data[i+1] = 178; im.data[i+2] = 212; im.data[i+3] = 255*Math.min(1,e*1.7)*v*.52 } sg.putImageData(im,0,0); q.imageSmoothingQuality = 'high'; q.drawImage(s,0,0,W,H)
      for (let i=0;i<260;i++) { const x = Math.random()*W, y = H*(.2+.78*Math.random()), r = (.4+Math.random()*1.4)*W/390; q.globalAlpha = .10+.16*Math.random(); q.fillStyle = '#eef6ff'; q.beginPath(); q.arc(x,y,r,0,7); q.fill() } return fogTile = c }
    const line = (q,b,ch,flip,part,width) => { const [x,y,w,h] = b, px = w*.13, py = h*.12, iw = w-2*px, ih = h-2*py; let total = 0; const segs = []; for (const s of PEN[ch]) for (let i=1;i<s.length;i++) { const l = Math.hypot((s[i][0]-s[i-1][0])*iw,(s[i][1]-s[i-1][1])*ih); segs.push([s[i-1],s[i],l,i === 1]); total += l } let left = total*part; q.lineWidth = width; q.lineCap = q.lineJoin = 'round'; q.beginPath(); for (const [a,b2,l,first] of segs) { if (left <= 0) break; const k = Math.min(1,left/l), X = v => x+px+(flip ? 1-v : v)*iw, Y = v => y+py+v*ih; if (first) q.moveTo(X(a[0]),Y(a[1])); q.lineTo(X(a[0]+(b2[0]-a[0])*k),Y(a[1]+(b2[1]-a[1])*k)); left -= l } q.stroke() }
    const mask = el('canvas') // fog with the letters rubbed out of it
    const layer = () => { mask.width = W; mask.height = H; const q = mask.getContext('2d'); q.globalAlpha = fog; q.drawImage(tile(),0,0); q.globalAlpha = 1; slots.forEach((s,i) => { if (!s) return; const part = s.part ?? 1, w = box[i][2]*.17; q.globalCompositeOperation = 'source-over'; q.strokeStyle = '#dcebfa66'; line(q,box[i],s.ch,s.flip,part,w*1.34); q.globalCompositeOperation = 'destination-out'; q.strokeStyle = '#000'; line(q,box[i],s.ch,s.flip,part,w) }); q.globalCompositeOperation = 'destination-out'; q.lineCap = 'round'; for (const o of drops) { q.globalAlpha = o.a ?? 1; q.lineWidth = o.w; q.beginPath(); q.moveTo(o.x,o.y0); q.lineTo(o.x,o.y); q.stroke() } q.globalAlpha = 1; q.globalCompositeOperation = 'source-over' }
    const draw = () => {
      g.clearRect(0,0,W,H); g.drawImage(mask,0,0); for (const o of drops) { g.fillStyle = '#e8f3ffcc'; g.beginPath(); g.ellipse(o.x,o.y,o.w*.62,o.w*.85,0,0,7); g.fill() }
      // from out there: blue light behind, her shape, and the same letters the other way round
      lg.save(); const b = lg.createRadialGradient(150,70,10,150,90,190); b.addColorStop(0,'#5b93f5'); b.addColorStop(.6,'#234fb0'); b.addColorStop(1,'#0c1f52'); lg.fillStyle = b; lg.fillRect(0,0,300,170); lg.fillStyle = '#0a1738b0'; lg.beginPath(); lg.ellipse(150,50,23,29,0,0,7); lg.fill(); lg.beginPath(); lg.moveTo(84,170); lg.quadraticCurveTo(92,86,150,84); lg.quadraticCurveTo(208,86,216,170); lg.fill()
      if (box?.length) { const x0 = box[0][0]-6, x1 = box[N-1][0]+box[N-1][2]+6, bw = x1-x0, k = 284/bw, bh = box[0][3]*k; lg.fillStyle = '#a9c4e866'; if (fog) lg.fillRect(0,85-bh*.72,300,bh*1.44*Math.min(1,fog)); lg.lineCap = lg.lineJoin = 'round'; slots.forEach((s,i) => { if (!s) return; const [x,,w] = box[i]; lg.strokeStyle = '#061029'; line(lg,[300-8-(x-x0+w)*k,85-bh/2,w*k,bh],s.ch,!s.flip,s.part ?? 1,w*k*.17) }) } lg.restore()
    }
    const look = () => { holes.forEach((h,i) => { h.classList.toggle('here',i === cur && !over); h.classList.toggle('full',!!slots[i]); h.classList.toggle('end',!dir && cur < 0 && !over && fog >= 1 && (i === 0 || i === N-1)) }); row.classList.toggle('ready',fog >= 1); const idle = cur < 0; note.hidden = over || fog < 1 || !idle || slots.every(Boolean); note.textContent = t(['Ungli kahan rakhogi? Ek jagah chhuo.','Where do you put your finger? Tap a place.']); keys.forEach(k => { const have = slots.filter(s => s?.ch === k.ch).length; k.b.classList.toggle('used',have > 0) }); tray.classList.toggle('wait',idle || fog < 1); holes.forEach((h,i) => h.setAttribute('aria-label',(i+1)+' / '+N+(slots[i] ? ' '+slots[i].ch : ''))) }
    const keepIt = () => api.save({slots:slots.map(s => s && {ch:s.ch,flip:s.flip}),dir,tries})
    const anim = (ms,step,done) => { if (api.fast || api.calm) { step(1); layer(); draw(); done?.(); return } const t0 = performance.now(); strokes.push({t0,ms,step,done}) }
    function mist() { if (fog) return; busyPage(frame); breathe.classList.add('gone'); api.sound('breath'); fog = .01; anim(650,k => { fog = Math.max(.01,k) },() => { fog = 1; keepIt(); look() }) }
    function tapSlot(i) { if (over || busy) return; if (fog < 1) return mist(); if (slots[i]) { slots[i] = null; api.sound('whoosh'); layer(); draw() } else api.sound('click'); if (!dir) dir = i > (N-1)/2 ? -1 : 1; cur = i; api.say(null); keepIt(); look() }
    function place(ch,flip) {
      if (over || busy) return; if (fog < 1) return mist(); if (cur < 0) { api.sound('tick'); row.classList.remove('nudge'); void row.offsetWidth; row.classList.add('nudge'); return }
      const old = slots.findIndex(s => s?.ch === ch); if (old >= 0) slots[old] = null
      const s = slots[cur] = {ch,flip,part:0}; api.sound('type'); api.buzz(9); let j = cur; do j += dir || 1; while (j >= 0 && j < N && slots[j]); if (j < 0 || j >= N) { const free = slots.map((x,i) => x ? -1 : i).filter(i => i >= 0); j = free.length ? (dir < 0 ? free.at(-1) : free[0]) : -1 } cur = j; keepIt(); look()
      anim(230,k => { s.part = k },() => { s.part = 1; if (slots.every(Boolean)) { cur = -1; busy = true; look(); api.later(check,api.fast ? 0 : 420) } })
    }
    const reads = s => s && (SAME.includes(s.ch) || s.flip) // looks right from out there
    function check() {
      busy = false; const from = i => slots[N-1-i], order = word.every((c,i) => from(i)?.ch === c), plain = !order && word.every((c,i) => slots[i]?.ch === c), turned = word.map((c,i) => reads(from(i)))
      if (order && turned.every(Boolean)) return right()
      // An honest try: the right way across, a letter or two still facing us. He gets it the second time.
      if (order && tries >= 1 && turned.filter(x => !x).length <= Math.ceil(N/3)) { slots.forEach(s => { s.flip = !SAME.includes(s.ch) }); layer(); draw(); return right() }
      tries++; busy = true; frame.classList.add('no'); api.later(() => {
        frame.classList.remove('no'); let run = []; slots.forEach((s,i) => { const ok = s.ch === word[N-1-i] && reads(s); if (!ok) run.push(i) })
        run.forEach(i => { const [x,y,w,h] = box[i]; drops.push({x:x+w*(.3+.4*Math.random()),y0:y+h*.4,y:y+h*.4,to:y+h*1.5,w:w*.09}) })
        anim(520,k => { for (const o of drops) o.y = o.y0+(o.to-o.y0)*k },() => { run.forEach(i => { slots[i] = null }); drops = []; busy = false; if (plain || run.length === N) dir = 0; const free = slots.map((x,i) => x ? -1 : i).filter(i => i >= 0); cur = dir ? (dir < 0 ? free.at(-1) : free[0]) ?? -1 : -1; if (tries >= 2 && cur < 0) { dir = -1; cur = free.at(-1) } keepIt(); layer(); draw(); look() })
        api.miss(order ? ['Kram sahi hai. Par ye akshar abhi tumhari taraf dekh rahe hain. Neeche wale chuno.','Right order. But these letters are still facing you. Pick the ones from the lower row.'] : plain ? d.wrong : tries > 2 ? ['Us paar se padhna daayein kone se shuru hota hai. Pehla akshar wahan.','From out there, reading starts at your right-hand end. Put the first letter there.'] : d.wrong)
      },plain ? 950 : 650)
    }
    function right() {
      over = true; cur = -1; look(); keepIt(); frame.classList.add('done'); pics.forEach(x => { x.style.opacity = '' }); if (api.fast) return api.win()
      const order = Array.from({length:N},(_,i) => N-1-i), k = W/frame.clientWidth
      if (d.torch) { // the beam goes over the letters, one by one, and stops
        order.forEach((i,j) => api.later(() => { beam.classList.add('on'); beam.style.left = (box[i][0]+box[i][2]/2)/k+'px'; beam.style.top = (box[i][1]+box[i][3]/2)/k+'px'; api.sound('tick') },250+j*300))
        api.later(() => { pics.forEach((x,i) => x.classList.toggle('on',i === 2)); api.sound('latch'); api.shake(); api.buzz([20,40,60]) },450+N*300); api.later(() => api.win(),1450+N*300); return
      }
      order.forEach((i,j) => api.later(() => { const f = el('i','c07-tip-out'); f.style.left = (box[i][0]+box[i][2]/2)/k+'px'; f.style.top = (box[i][1]+box[i][3]*.55)/k+'px'; frame.querySelectorAll('.c07-tip-out').forEach(x => x.classList.add('past')); frame.append(f); api.buzz(6) },400+j*250))
      api.later(() => { api.sound('breath'); const [x,y,w,h] = box[0]; const o = {x:x+w*.5,y0:y+h*.9,y:y+h*.9,to:Math.min(H,y+h*1.9),w:w*.10}; drops.push(o); anim(1100,q => { o.y = o.y0+(o.to-o.y0)*q*q }) },450+N*250); api.later(() => api.win(),1750+N*250)
    }
    // his hand and the handle: it comes nearer only while somebody is counting
    let gone = timer ? timer.sec-(api.part.left ?? timer.sec) : 0, prev = 0
    const hand = k => { if (!doc || over) return; pics[1].style.opacity = k; pics[1].classList.add('on') }
    hand(timer ? 0 : .35); if (doc && d.help) stairs.classList.add('on')
    api.raf(ms => {
      const dt = prev ? Math.min(100,ms-prev) : 0; prev = ms; if (strokes.length) { const now = performance.now(); for (const s of [...strokes]) { const k = Math.min(1,(now-s.t0)/s.ms); s.step(k); if (k >= 1) { strokes.splice(strokes.indexOf(s),1); s.done?.() } } layer(); draw() }
      if (doc && !over) { if (timer && api.timerOn) { gone += dt/1000; const st = Math.floor(gone/timer.sec*8)/8; if (st !== spent) { spent = st; hand(Math.min(1,.05+st*.95)) } } else if (!timer) hand(.35+.08*Math.sin(ms/900)) }
    })
    size(); const ro = new ResizeObserver(() => { const b = frame.getBoundingClientRect(); if (Math.abs(b.width*Math.min(2,devicePixelRatio || 1)-W) > 2 || Math.abs(b.height*Math.min(2,devicePixelRatio || 1)-H) > 2) size() }); ro.observe(frame); document.fonts?.ready.then(() => { if (frame.isConnected) size() })
    if (fog) { breathe.classList.add('gone'); busyPage(frame) } look(); const allThere = slots.every(Boolean); if (allThere) { busy = true; api.later(check,300) }
    return {solve() { if (over) return; fog = 1; breathe.classList.add('gone'); busy = false; slots.fill(null); dir = 0; tapSlot(N-1); word.forEach(c => place(c,!SAME.includes(c))) },stop() { ro.disconnect() }}
  })
})()
