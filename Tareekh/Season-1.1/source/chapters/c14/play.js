// Chapter 14 · the lamp, the two cups of water, the three papers, and the drawings.
// The still pictures (cups, lamp, key, door) are rendered by review/c14/render; the water, the shadows and the light move here.
;(() => {
'use strict'
const TK = TAREEKH, {el} = TK
const cl = (x,a = 0,b = 1) => x < a ? a : x > b ? b : x, mix = (a,b,t) => a+(b-a)*t, ss = (a,b,x) => { x = cl((x-a)/(b-a)); return x*x*(3-2*x) }
const still = () => TK.fx.calm(), quick = () => !!window.TAREEKH_FAST
const px = n => n+'%'

TK.fx.add?.('c14_horn',({tone}) => { for (const at of [0,.34]) { tone(392,388,at ? .5 : .2,.09,'sawtooth',at); tone(494,489,at ? .5 : .2,.07,'sawtooth',at) } }) // the car downstairs

// ───────────────────────────── water
// The four rendered views: where the camera stood, and where the two cups are. The water is a hole in the picture; we fill it.
const LEVEL = 6.15, R = 3.93
const VIEW = {
  table:{id:'c14_table',ratio:900/1060,top:.83333,cam:[0,37,20.6],f:[0,-.865202,-.501424],r:[1,0,0],u:[0,.501424,-.865202],th:.334595,her:[5.5,-3.7],you:[-7.6,4.2]},
  wide:{id:'c14_tablew',ratio:16/9,top:.5625,cam:[0,35.5,20],f:[0,-.862392,-.506242],r:[1,0,0],u:[0,.506242,-.862392],th:.383864,her:[9.2,-2.2],you:[-10.6,2]},
  cups:{id:'c14_cupsview',ratio:16/9,top:.5625,cam:[-1,25,33],f:[.032207,-.530169,-.84728],r:[.999278,0,.037984],u:[.020138,.847892,-.529787],th:.296214,her:[6.1,-4.2],you:[-6.6,3.6]},
  hercup:{id:'c14_hercup',ratio:1.2,top:.83333,cam:[-1,27,28],f:[.032163,-.653979,-.755829],r:[.999096,0,.042515],u:[.027804,.756513,-.653388],th:.277325,her:[2.6,-2.2]}
}
// world point → place in the picture, both in parts of the picture's width
const project = (v,x,y,z) => { const a = x-v.cam[0], b = y-v.cam[1], c = z-v.cam[2], w = a*v.f[0]+b*v.f[1]+c*v.f[2]; return [((a*v.r[0]+b*v.r[1]+c*v.r[2])/w/v.th+1)/2,(v.top-(a*v.u[0]+b*v.u[1]+c*v.u[2])/w/v.th)/2] }
const ray = (v,X,Y) => { const a = (X*2-1)*v.th, b = (v.top-Y*2)*v.th; return [v.f[0]+v.r[0]*a+v.u[0]*b,v.f[1]+v.r[1]*a+v.u[1]*b,v.f[2]+v.r[2]*a+v.u[2]*b] }

// A round pool: the wave equation on a small grid. A hand on the cup shakes the wall, so every ring is born at the rim, runs in, meets itself and runs out.
function pool(G = 88) {
  const N = G*G, h = new Float32Array(N), v = new Float32Array(N), cells = [], rim = new Float32Array(N), tx = new Float32Array(N), d = 2.08/G
  const inside = (i,j) => { const x = (i+.5)*d-1.04, y = (j+.5)*d-1.04; return x*x+y*y < 1 }
  for (let j=1;j<G-1;j++) for (let i=1;i<G-1;i++) if (inside(i,j)) { const k = j*G+i, r = Math.hypot((i+.5)*d-1.04,(j+.5)*d-1.04); rim[k] = ss(.86,1,r); tx[k] = (i+.5)*d-1.04; cells.push(k,inside(i-1,j) ? k-1 : k,inside(i+1,j) ? k+1 : k,inside(i,j-1) ? k-G : k,inside(i,j+1) ? k+G : k) }
  const C = Int32Array.from(cells), c2 = 1.12*1.12/(d*d), dt = 1/120
  let time = 0, left = 0, pulses = [], tremble = 0, want = 0, slosh = 0, energy = 0
  const step = () => {
    time += dt; tremble += (want-tremble)*dt*1.6
    let push = 0
    for (const p of pulses) { const s = (time-p.t)/.1; if (s > -4 && s < 4) push += p.a*-s*Math.exp(-s*s/2)*9.5 }
    pulses = pulses.filter(p => time < p.t+.5)
    push += tremble*(Math.sin(time*27)*1.9+Math.sin(time*20.3+1)*1.2)*(.72+.28*Math.sin(time*1.9))
    const lean = slosh*Math.sin(time*2.05)*.8
    let sum = 0
    for (let q=0;q<C.length;q+=5) { const k = C[q]; v[k] += (c2*(h[C[q+1]]+h[C[q+2]]+h[C[q+3]]+h[C[q+4]]-4*h[k])-1.25*v[k]+push*rim[k]+lean*tx[k])*dt }
    for (let q=0;q<C.length;q+=5) { const k = C[q]; h[k] += v[k]*dt; sum += h[k] }
    sum /= C.length/5; energy = 0; for (let q=0;q<C.length;q+=5) { h[C[q]] -= sum; energy += Math.abs(v[C[q]]) } energy /= C.length/5
  }
  return {G,h,rings(n,a = 1,gap = .44) { for (let i=0;i<n;i++) pulses.push({t:time+.18+i*gap,a:a*(1-.06*i)}) },tremble(x) { want = x },lean(x) { slosh = x },now() { tremble = want },
    run(sec) { left = Math.min(left+sec,.07); let any = false; while (left >= dt) { step(); left -= dt; any = true } return any },get energy() { return energy },get busy() { return energy > .0004 || pulses.length > 0 || want > 0 }}
}
// What the surface mirrors: a dark ceiling, and the shuttered window to the left. One picture for all cups.
let SKY
const sky = () => {
  if (SKY) return SKY
  const make = (n,z,plain) => { // z: how soft the edges are
    const a = new Float32Array(n*n*3), win = (x,y,l,r,t,b,s) => ss(l-s,l+s,x)*(1-ss(r-s,r+s,x))*ss(t-s,t+s,y)*(1-ss(b-s,b+s,y))
    for (let j=0;j<n;j++) for (let i=0;i<n;i++) {
      const x = (i/n-.5)*8, y = (j/n-.5)*8, sx = x+.18*y, f = ((y+3.38)/.262)%1, slat = plain ? .56 : ss(.02,.2,f)*(1-ss(.58,.78,f))
      const main = win(sx,y,-.72,.06,-.76,.54,.045+z)*slat*(plain ? .92 : 1-.8*win(sx,y,-.36,-.30,-2,2,.02)), side = win(sx,y,1.35,2.1,-1.5,1.2,.12+z)*.42, far = win(sx,y,-2.9,-1.9,-1.8,.9,.1+z)*slat, sun = Math.exp(-((x-1.0)**2+(y+1.55)**2)*16)*2+Math.exp(-((x+1.5)**2+(y-1.3)**2)*20)
      const w = main*(.66-.16*y)+far*.7+sun, g = .012+.022*ss(3,-3,y), k = (j*n+i)*3
      a[k] = g*.9+w*1.05+side*.42; a[k+1] = g*1.05+w*.80+side*.56; a[k+2] = g*1.35+w*.47+side*.74
    }
    return a }
  const n = 512, m = 128, a = make(n,0), b = make(m,.16,true)
  return SKY = {n,m,a,b}
}
// One cup's water as seen in one view. w = width of the drawing in points.
function surface(view,at,w = 180) {
  let l = 9, r = -9, t = 9, b = -9
  for (let i=0;i<64;i++) { const [x,y] = project(view,at[0]+Math.cos(i/32*Math.PI)*R*1.015,LEVEL,at[1]+Math.sin(i/32*Math.PI)*R*1.015); l = Math.min(l,x); r = Math.max(r,x); t = Math.min(t,y); b = Math.max(b,y) }
  const H = Math.round(w*(b-t)/(r-l)), n = w*H, U = new Float32Array(n), V = new Float32Array(n), A = new Float32Array(n), B = new Float32Array(n), F = new Float32Array(n), S = sky()
  const mid = ray(view,(l+r)/2,(t+b)/2), a0 = mid[0]/-mid[1], b0 = mid[2]/-mid[1]
  for (let j=0;j<H;j++) for (let i=0;i<w;i++) {
    const k = j*w+i, d = ray(view,l+(r-l)*(i+.5)/w,t+(b-t)*(j+.5)/H), s = (LEVEL-view.cam[1])/d[1], x = (view.cam[0]+d[0]*s-at[0])/R, y = (view.cam[2]+d[2]*s-at[1])/R
    U[k] = x; V[k] = y; A[k] = x*.92+(d[0]/-d[1]-a0)*1.5; B[k] = y*.92+(d[2]/-d[1]-b0)*1.5; F[k] = Math.hypot(x,y)
  }
  const draw = (p,out) => {
    const G = p?.G, h = p?.h, D = G ? G/2.08 : 0, calm = !p
    for (let k=0;k<n;k++) {
      const q = k*4, rr = F[k]; if (rr > 1.03) { out[q+3] = 0; continue }
      const x = U[k], y = V[k]; let gx = 0, gy = 0, lap = 0
      if (G) {
        const fi = (x+1.04)*D-.5, fj = (y+1.04)*D-.5; let i = fi|0, j = fj|0; const u = fi-i, v = fj-j; i = i < 1 ? 1 : i > G-3 ? G-3 : i; j = j < 1 ? 1 : j > G-3 ? G-3 : j
        const c = j*G+i, h00 = h[c], h10 = h[c+1], h01 = h[c+G], h11 = h[c+G+1], hl = h[c-1], hu = h[c-G], hr = h[c+2], hd = h[c+2*G]
        const inn = 1-ss(.95,1.01,rr)
        gx = ((h10-hl)*(1-u)+(hr-h00)*u)*D*.5*inn; gy = ((h01-hu)*(1-v)+(hd-h00)*v)*D*.5*inn
        lap = (hl+h10+hu+h01-4*h00)*inn; void h11
      }
      // the skin of the water climbs the wall
      const m = ss(.93,1,rr)*.085, soft = cl(ss(.93,.97,rr)+Math.abs(lap)*300), hard = 1-soft; const nx = gx-x*m, ny = gy-y*m
      let a = A[k]-nx*11, e = B[k]-ny*11; a = a/8+.5; e = e/8+.5; a = a < 0 ? 0 : a > .998 ? .998 : a; e = e < 0 ? 0 : e > .998 ? .998 : e
      const s = (((e*512)|0)*512+((a*512)|0))*3, z = (((e*128)|0)*128+((a*128)|0))*3, bx = x-nx*2.1, by = y-ny*2.1, br = Math.sqrt(bx*bx+by*by)
      // below: blue enamel, lit from the left, with the bright net that moving water throws on it
      const lit = .34+.5*ss(-.5,1.1,bx*.92+by*.38)*ss(.25,1,br)+.1*(1-br), net = cl(1-lap*240,.25,3.2), deep = lit*net, up = 1+gx*-1.3+gy*-1.1
      let r0 = S.a[s], g0 = S.a[s+1], b0 = S.a[s+2]
      if (calm) { const u = cl(a*512-.5,0,510), w1 = cl(e*512-.5,0,510), i = u|0, j = w1|0, fu = u-i, fv = w1-j, c = (j*512+i)*3, m0 = o => mix(mix(S.a[c+o],S.a[c+3+o],fu),mix(S.a[c+1536+o],S.a[c+1539+o],fu),fv); r0 = m0(0); g0 = m0(1); b0 = m0(2) }
      const R0 = .010*deep+r0*hard+S.b[z]*soft, G0 = .040*deep*up+g0*hard+S.b[z+1]*soft, B0 = .078*deep*up+b0*hard+S.b[z+2]*soft
      const T = c => { c *= 1.25; c = c*(2.51*c+.03)/(c*(2.43*c+.59)+.14); return c <= 0 ? 0 : Math.pow(c > 1 ? 1 : c,.4545)*255 }
      out[q] = T(R0); out[q+1] = T(G0); out[q+2] = T(B0); out[q+3] = 255
    }
  }
  return {box:{l,t,w:r-l,h:b-t},w,H,draw}
}
window.requestIdleCallback?.(sky) // ready before the player sits down at the desk
if (TK.c14test) Object.assign(TK.c14test,{pool,surface,VIEW}) // for review/c14/render/water.cjs, which draws the water without a browser
// The picture of a view, its water, drops and spill, in one box. Everything inside is placed in per cent of the picture.
function table(root,name,{you = true,her = true,top = 0,focusX = .5,live = 'her',near = 0} = {}) {
  let v = VIEW[name], stage = el('div','c14-stage'), sim = pool(), t0 = 0, dead = false, mood = {t:0}, drops = [], beads = [], wet = 0, wetTo = 0, shaking = 0, dirty = true, streak = 0
  const pic = TK.photo(v.id,'c14-pic'), twin = TK.photo(v.id,'c14-pic c14-twin'), fx = el('canvas','c14-fx'), layer = el('div','c14-pile')
  const waters = [], add = (who,w) => { const s = surface(v,v[who],w), c = el('canvas','c14-water'); c.width = s.w; c.height = s.H; Object.assign(c.style,{left:px(s.box.l*100),top:px(s.box.t*v.ratio*100),width:px(s.box.w*100),height:px(s.box.h*v.ratio*100)}); const g = c.getContext('2d'), d = g.createImageData(s.w,s.H); stage.append(c); const o = {who,s,c,paint(p) { s.draw(p,d.data); g.putImageData(d,0,0) }}; waters.push(o); o.paint(null); return o }
  if (you && v.you) add('you',name === 'cups' ? 250 : 170)
  const hers = her ? add('her',name === 'hercup' ? 250 : name === 'cups' ? 230 : 190) : null, mine = live === 'you' ? waters.find(o => o.who === 'you') : hers // mine: the cup whose water moves
  stage.append(pic,twin,layer,fx); root.append(stage); stage.style.aspectRatio = String(v.ratio)
  const mid = project(v,v.her[0]+.5,3.6,v.her[1]), side = project(v,v.her[0]+7.4,3.6,v.her[1]), low = project(v,v.her[0]+.5,-.6,v.her[1]+4.6); stage.style.setProperty('--mx',px((side[0]-mid[0])*100)); stage.style.setProperty('--my',px((low[1]-mid[1])*v.ratio*112)); stage.style.setProperty('--cx',px(mid[0]*100)); stage.style.setProperty('--cy',px(mid[1]*v.ratio*100))
  const fit = () => { const b = root.getBoundingClientRect(); if (!b.width) return; const w = Math.max(b.width,b.height*v.ratio)*(near || 1), h = w/v.ratio; stage.style.width = w+'px'; if (near) { const c = project(v,v.you[0]+.6,5,v.you[1]+.8); stage.style.left = Math.min(0,Math.max(b.width-w,b.width*.5-c[0]*w))+'px'; stage.style.top = Math.min(0,Math.max(b.height-h,b.height*.5-c[1]*w))+'px' } else { stage.style.left = (b.width-w)*focusX+'px'; stage.style.top = (b.height-h)*top+'px' } const q = Math.min(2,window.devicePixelRatio || 1); fx.width = Math.round(w*q); fx.height = Math.round(h*q); dirty = true }
  // the spill: how far each point of the desk is from where the water comes down
  const FLOW = {table:[4.6,1.4,-.35,1.25],wide:[8.2,2.2,-.7,1],cups:[5.2,.4,-.5,1.1],hercup:[1.4,2.4,-.55,1.05]}[name], W = 230, Hh = Math.round(W/v.ratio)
  let far; const wetc = document.createElement('canvas'); wetc.width = W; wetc.height = Hh; const wg = wetc.getContext('2d')
  const hash = (x,y) => { const s = Math.sin(x*127.1+y*311.7)*43758.5453; return s-Math.floor(s) }, vn = (x,y) => { const i = Math.floor(x), j = Math.floor(y), u = ss(0,1,x-i), w = ss(0,1,y-j); return mix(mix(hash(i,j),hash(i+1,j),u),mix(hash(i,j+1),hash(i+1,j+1),u),w) }
  const flow = () => { far = new Float32Array(W*Hh); for (let j=0;j<Hh;j++) for (let i=0;i<W;i++) { const d = ray(v,(i+.5)/W,(j+.5)/W), s = -v.cam[1]/d[1], x = v.cam[0]+d[0]*s-FLOW[0], z = v.cam[2]+d[2]*s-FLOW[1], a = x*FLOW[3]-z*FLOW[2], b = x*FLOW[2]+z*FLOW[3]; far[j*W+i] = Math.hypot(a*1.15,b < 0 ? b*2.2 : b*.8)*(1+.62*(vn(x*.34+7,z*.34+3)-.5)+.26*(vn(x*.9+2,z*.9)-.5)+.05*(vn(x*2.6,z*2.6)-.5)) } }
  // where the picture shows paper: there water soaks in and goes dark; on the varnished wood it lies and shines
  let sheet; const paperAt = () => { if (sheet !== undefined) return; if (!pic.complete || !pic.naturalWidth) return; sheet = null; try { const c = document.createElement('canvas'); c.width = W; c.height = Hh; const g = c.getContext('2d'); if ('filter' in g) g.filter = 'blur(1px)'; g.drawImage(pic,0,0,W,Hh); const d = g.getImageData(0,0,W,Hh).data, m = new Float32Array(W*Hh); for (let k=0;k<W*Hh;k++) { const r = d[k*4], b = d[k*4+2]; m[k] = ss(74,128,b)*ss(110,160,r)*(d[k*4+3]/255) } sheet = m } catch {} }
  const puddle = g => {
    if (wet < .05) return; if (!far) flow(); paperAt()
    const im = wg.createImageData(W,Hh), o = im.data
    for (let j=1;j<Hh-1;j++) for (let i=1;i<W-1;i++) {
      const k = j*W+i, f = wet-far[k]; if (f <= -.3) continue
      const P = sheet ? sheet[k] : .5, gx = far[k+1]-far[k-1], gy = far[k+W]-far[k-W], n = Math.hypot(gx,gy)+1e-4, li = (gx*.86+gy*.5)/n
      const cockle = vn(i*.055+4,j*.13)-.5, soak = ss(-.3,1.5,f)*(.245+.10*cockle)+.085*ss(-.25,.55,f)*(1-ss(.6,2.0,f)) // a stain: soft, a little darker where it stopped
      const rim = ss(0,.12,f)*(1-ss(.16,.5,f)), shine = ss(.45,1.3,f)*ss(.55,.66,vn(i*.030+2,j*.085))*.30+rim*cl(li)*.42, lay = ss(0,.10,f)*.42+rim*cl(-li)*.35
      const a = mix(cl(lay),soak,P), w = cl(shine)*(1-P*.86), A = a*(1-w)+w, q = k*4; if (A <= 0) continue
      const R = mix(16,70,P), G = mix(8,48,P), B = mix(4,14,P); o[q] = (R*a*(1-w)+236*w)/A; o[q+1] = (G*a*(1-w)+214*w)/A; o[q+2] = (B*a*(1-w)+178*w)/A; o[q+3] = A*255
    }
    wg.putImageData(im,0,0); g.imageSmoothingQuality = 'high'; g.drawImage(wetc,0,0,fx.width,fx.height)
  }
  const bead = (g,x,y,r,q) => { // a drop at rest: on the wood it darkens the grain, on paper it is only a clear dome
    paperAt(); const w = fx.width || 1, k = sheet ? sheet[cl(Math.round(y/w*W),0,Hh-1)*W+cl(Math.round(x/w*W),0,W-1)] : 0, on = k > .4
    g.save(); g.translate(x,y); g.scale(1,q); g.fillStyle = on ? '#5a482a45' : '#1a0a0480'; g.beginPath(); g.ellipse(r*.14,r*.24,r*1.05,r*1.02,0,0,7); g.fill(); const c = g.createRadialGradient(-r*.2,-r*.2,r*.1,0,0,r)
    for (const [at,col] of on ? [[0,'#b9ab8c'],[.6,'#cbbd9d'],[.88,'#e6dabd'],[1,'#fff8e6']] : [[0,'#5d3a22'],[.65,'#3a1e10'],[1,'#c99a62']]) c.addColorStop(at,col)
    g.fillStyle = c; g.beginPath(); g.arc(0,0,r,0,7); g.fill(); g.fillStyle = '#fffdf4'; g.beginPath(); g.ellipse(-r*.38,-r*.42,r*.24,r*.16,-.6,0,7); g.fill(); g.restore() }
  const drawFx = () => {
    const g = fx.getContext('2d'), w = fx.width; g.clearRect(0,0,w,fx.height); puddle(g)
    if (streak > 0) { // water running down the outside of the cup
      const a = [-.62,.72], pts = []; for (let i=0;i<=14;i++) { const k = i/14; if (k > streak) break; const y = mix(7.5,.2,k), rr = mix(4.3,3.35,k)+.12; const p = project(v,v.her[0]+a[0]*rr+Math.sin(k*5)*.12,y,v.her[1]+a[1]*rr); pts.push([p[0]*w,p[1]*w]) }
      if (pts.length > 1) { g.lineCap = g.lineJoin = 'round'; for (const [c,b,o] of [['#2a1a103d',.012,0],['#7f929c52',.008,0],['#fffaf0b3',.0022,-.0022]]) { g.strokeStyle = c; g.lineWidth = b*w; g.beginPath(); pts.forEach((p,i) => g[i ? 'lineTo' : 'moveTo'](p[0]+o*w,p[1])); g.stroke() } }
    }
    for (const b of beads) { const p = project(v,b.x,.05,b.z); bead(g,p[0]*w,p[1]*w,b.r*w,.74) }
    for (const d of drops) { const k = d.t/d.T; if (k < 0) continue; const x = mix(d.a[0],d.b[0],k), z = mix(d.a[2],d.b[2],k), y = mix(d.a[1],.1,k)+4*d.up*k*(1-k), p = project(v,x,y,z), s = project(v,x+.4,0,z+.2); g.fillStyle = '#12060233'; g.beginPath(); g.ellipse(s[0]*w,s[1]*w,d.r*w*1.2,d.r*w*.7,0,0,7); g.fill(); const st = 1+.5*Math.abs(k-.42); g.save(); g.translate(p[0]*w,p[1]*w); g.scale(1/Math.sqrt(st),st); const r = d.r*w*(1+.25*Math.sin(k*Math.PI)), c = g.createRadialGradient(-r*.3,-r*.35,r*.05,0,0,r); c.addColorStop(0,'#ffffff'); c.addColorStop(.2,'#cfe0e8e6'); c.addColorStop(.62,'#6f93a899'); c.addColorStop(.86,'#3a5566cc'); c.addColorStop(1,'#f3e3c4'); g.fillStyle = c; g.beginPath(); g.arc(0,0,r,0,7); g.fill(); g.restore() }
  }
  const jump = (to,r = .013,up = 5.4,T = .62,delay = 0,then) => drops.push({a:[v.her[0]+(to[0]-v.her[0])*.16,LEVEL+.3,v.her[1]+(to[1]-v.her[1])*.16],b:[to[0],0,to[1]],r,up,T,t:-delay,then})
  const tick = now => {
    if (dead || !stage.isConnected) return; requestAnimationFrame(tick)
    const dt = t0 ? Math.min(.05,(now-t0)/1000) : 0; t0 = now; if (document.hidden) return
    if (mine && !still() && (sim.busy || mood.on)) { if (sim.run(dt)) { mine.paint(sim); mood.on = sim.busy } }
    if (shaking && !still()) { const a = shaking*(.7+.3*Math.sin(now/310)), x = Math.sin(now/23)*a, y = Math.sin(now/31+1)*a*.6, m = 'translate('+x.toFixed(2)+'px,'+y.toFixed(2)+'px)'; twin.style.transform = m; mine.c.style.transform = m }
    if (wet < wetTo) { wet = Math.min(wetTo,wet+dt*(.9+(wetTo-wet)*1.05)); dirty = true }
    if (streak > 0 && streak < 1) { streak = Math.min(1,streak+dt*1.5); dirty = true }
    if (drops.length) { dirty = true; for (const d of drops) { d.t += dt; if (d.t >= d.T) { beads.push({x:d.b[0],z:d.b[2],r:d.r*1.25}); d.done = true; d.then?.() } } drops = drops.filter(d => !d.done) }
    if (dirty && fx.width) { dirty = false; drawFx() }
  }
  pic.addEventListener('load',() => { dirty = true },{once:true})
  const ro = new ResizeObserver(fit); ro.observe(root); fit(); requestAnimationFrame(tick)
  return {stage,layer,view:v,sim,
    // calm players get one still picture of the rings, then flat water
    rings(n,a,gap) { sim.rings(n,a,gap); if (still() && mine) { for (let i=0;i<24;i++) sim.run(.04); mine.paint(sim); setTimeout(() => { if (!dead) mine.paint(null) },1700) } },
    tremble(x,shake = 0) { sim.tremble(x); shaking = shake; twin.classList.toggle('on',shake > 0) }, lean:x => sim.lean(x), jump,
    spill(size,instant) { wetTo = size; if (instant) { wet = size; streak = 1 } else streak = .01; dirty = true }, bead(x,z,r = .015) { beads.push({x,z,r}); dirty = true }, dry() { wet = wetTo = 0; streak = 0; beads = []; dirty = true },
    stop() { dead = true; ro.disconnect() }}
}

// ───────────────────────────── the signature: two cups of water
const THING = {rice:'c14_i_photo',kangan:'c14_i_bangle',seat:'c14_i_ticket',phool:'c14_i_flower',phone:'c14_i_register',chaabi:'c14_i_key'}
TAREEKH.play('c14_paani',api => {
  const {frame,data:d,t} = api, page = frame.closest('.t-page'), root = el('div','c14-desk'), need = d.need, items = d.items; frame.append(root)
  const shape = () => { const b = frame.getBoundingClientRect(); return b.width/b.height > 1.42 ? 'wide' : 'table' }
  const name = shape(), T = table(root,name), v = T.view
  const SLOT = name === 'wide' ? [[.36,.235,-9],[.505,.20,6],[.62,.255,-7],[.475,.285,11]] : [[.455,.53,-10],[.655,.50,6],[.80,.555,-7],[.565,.585,11]], WIDE = name === 'wide' ? .165 : .27
  let put = [...api.part.put || []], away = new Set(api.part.away || []), busy = false, over = false, queue = [], pace = 1
  for (const who of ['you','her']) { const p = project(v,v[who][0]+(who === 'you' ? name === 'wide' ? 2.6 : .9 : -.1),name === 'wide' ? 6.6 : who === 'you' ? 5.5 : 4.5,v[who][1]+3.8), n = el('b','c14-who',t(d.cups[who])); n.style.left = px(p[0]*100); n.style.top = px(p[1]*v.ratio*100); T.stage.append(n) } // the names are painted on the cups
  const drop = el('div','c14-drop'); drop.append(el('span',null,t(d.drop))); Object.assign(drop.style,name === 'wide' ? {left:'29%',top:px(.125*v.ratio*100),width:'40%',height:px(.2*v.ratio*100)} : {left:'38%',top:px(.435*v.ratio*100),width:'57%',height:px(.2*v.ratio*100)}); T.stage.append(drop)
  const tray = el('div','c14-tray'), things = {}; root.append(tray)
  for (const it of items) { const b = el('button','c14-thing'); b.type = 'button'; b.dataset.id = it.id; const im = TK.photo(THING[it.id]); b.append(im,el('span',null,t(it.t))); tray.append(b); things[it.id] = {it,b,im}; grab(it.id) }
  const level = () => put.length
  const lay = (id,n,from) => { // the thing lies on the desk now
    const s = SLOT[n], im = TK.photo(THING[id],'c14-laid'); Object.assign(im.style,{left:px(s[0]*100),top:px(s[1]*v.ratio*100),width:px(WIDE*100),rotate:s[2]+'deg'}); T.layer.append(im); things[id].laid = im; things[id].b.classList.add('gone')
    if (from && !api.calm && !api.fast) { const a = im.getBoundingClientRect(), k = from.width/(a.width || 1), dx = from.x+from.width/2-a.x-a.width/2, dy = from.y+from.height/2-a.y-a.height/2; im.animate([{transform:'translate('+dx+'px,'+dy+'px) scale('+k+')',filter:'brightness(1.12)'},{transform:'translate('+dx*.1+'px,'+(dy*.1-8)+'px) scale(1.13)',offset:.72,filter:'brightness(1.08)'},{transform:'none',filter:'none'}],{duration:300,easing:'cubic-bezier(.3,.1,.5,1)'}) }
    drop.classList.add('used')
  }
  const answer = (id,n,now) => { // what her water does; n = how many of Anjali's things lie there
    const last = n >= need, k = last ? 4 : Math.max(n,things[id].it.ring || 1), J = name === 'wide' ? [[4.6,2.4],[7.4,4.2],[2.6,.2]] : [[1.6,.9],[5.2,2.6],[-.4,-.6]]
    if (now) { if (n >= 2) T.tremble(last ? .62 : n > 2 ? .3 : .07,last ? .55 : n > 2 ? .4 : 0); if (last) { T.rings(3,1.3); T.spill(3.1,true); J.forEach((p,i) => T.bead(p[0],p[1],[.016,.012,.010][i])) } return }
    T.rings([1,1,3,3,4][k],[0,1,1.05,1.3,1.7][k],[0,.44,.46,.4,.34][k])
    if (k >= 2) T.tremble(k > 3 ? .62 : k > 2 ? .3 : .07,k > 3 ? .55 : k > 2 ? .4 : 0)
    api.later(() => { api.sound('water'); if (k > 2) api.buzz([12,60,12,60,12]) },500)
    if (id === 'chaabi' || last) T.jump(J[0],.0135,5.8,.62,.95,() => { api.sound('water'); api.buzz(24) })
    if (last) { T.lean(1); T.jump(J[1],.0105,4.6,.55,1.2,() => api.sound('water')); T.jump(J[2],.009,3.8,.5,1.42); api.later(() => { T.spill(3.1); api.sound('water') },1250) }
  }
  const place = (id,from) => {
    if (over || put.includes(id)) return
    if (busy) { if (!queue.includes(id)) queue.push(id); return }
    const {it} = things[id]; busy = true; page.classList.add('c14-busy'); api.say(null); lay(id,put.length,from); api.sound('latch'); api.buzz(14)
    T.stage.classList.add('near')
    const free = ms => api.later(() => { busy = false; T.stage.classList.remove('near'); if (queue.length) place(queue.shift()) },ms*pace)
    api.later(() => {
      if (it.ok) {
        put.push(id); api.save({put}); answer(id,put.length); count(); api.later(() => api.say(it.say),api.fast ? 0 : 1500*pace)
        if (put.length >= need) { over = true; tray.classList.add('done'); api.later(() => api.win(),pace < 1 ? 1100 : 5200) } else free(2900)
      } else {
        api.sound('tick'); api.later(() => it.free ? api.say(it.say) : api.miss(it.say,{quiet:true}),api.fast ? 0 : 900*pace); away.add(id); api.save({away:[...away]})
        api.later(() => { const im = things[id].laid; const gone = () => { im.remove(); things[id].b.classList.remove('gone'); things[id].b.classList.add('no') }; if (api.fast || api.calm) return gone(); const a = im.getBoundingClientRect(), b = things[id].im.getBoundingClientRect(); im.animate([{transform:'none'},{transform:'translate('+(b.x+b.width/2-a.x-a.width/2)+'px,'+(b.y+b.height/2-a.y-a.height/2)+'px) scale('+b.width/a.width+')'}],{duration:420,easing:'ease-in-out',fill:'forwards'}).onfinish = gone },1900*pace); free(2500)
      }
    },api.fast ? 0 : 450*pace)
  }
  function grab(id) {
    const {b,im} = things[id]; let s = null, ghost = null
    b.oncontextmenu = e => e.preventDefault(); im.draggable = false
    b.onpointerdown = e => { if (over || put.includes(id)) return; s = {x:e.clientX,y:e.clientY,r:im.getBoundingClientRect()}; try { b.setPointerCapture(e.pointerId) } catch {} b.classList.add('held') }
    b.onpointermove = e => { if (!s) return; const dx = e.clientX-s.x, dy = e.clientY-s.y; if (!ghost && Math.hypot(dx,dy) < 7) return
      if (!ghost) { ghost = TK.photo(THING[id],'c14-ghost'); ghost.style.width = s.r.width+'px'; root.append(ghost); b.classList.add('gone'); T.stage.classList.add('open'); api.sound('click') }
      const f = root.getBoundingClientRect(); ghost.style.left = s.r.x+s.r.width/2-f.x+dx+'px'; ghost.style.top = s.r.y+s.r.height/2-f.y+dy-22+'px' }
    const end = e => { if (!s) return; const g = ghost, r = g?.getBoundingClientRect(); s = null; ghost = null; b.classList.remove('held'); T.stage.classList.remove('open'); if (!g) return e.type === 'pointerup' && place(id,im.getBoundingClientRect())
      const tr = tray.getBoundingClientRect(), mid = r.y+r.height/2; g.remove(); if (mid < tr.y+6 && e.type === 'pointerup') { if (busy) b.classList.remove('gone'); place(id,r) } else { b.classList.remove('gone'); api.sound('tick') } }
    b.onpointerup = b.onpointercancel = end
    b.onkeydown = e => { if (e.key === 'Enter' || e.key === ' ') { e.preventDefault(); place(id,im.getBoundingClientRect()) } }
    b.onclick = e => { if (e.detail === 0 && !s) place(id) } // a screen reader's tap
  }
  const n = el('b','c14-n'); root.append(n); const count = () => { n.textContent = put.length+' / '+need }
  count(); const had = put; put = []; for (const id of had) { lay(id,put.length); put.push(id) } if (put.length) { answer(put[put.length-1],put.length,true); page.classList.add('c14-busy') } away.forEach(id => things[id]?.b.classList.add('no'))
  if (put.length >= need) { over = true; tray.classList.add('done'); if (!api.part.solved) api.later(() => api.win(),900) }
  return {solve() { pace = .16; for (const it of items) if (it.ok) place(it.id) },stop() { T.stop(); page.classList.remove('c14-busy') }}
})

// ───────────────────────────── the cups in the scenes around it
// {near}: your own full cup, close. Nothing: both cups, hers never quite still. {mine}: both cups, and now it is yours.
// {alone}: her cup in the confrontation, the heat of the scene sets how much it shakes. {alone,after}: the same desk, a minute later.
TAREEKH.art('c14_cups',(box,s) => {
  box.classList.add('c14-scene'); const root = el('div','c14-desk'); box.append(root); let on = true, id, last = -1
  const T = table(root,s.alone ? 'hercup' : 'cups',s.near ? {near:1.75,live:'you'} : {top:s.alone ? .34 : .5,focusX:s.alone ? .62 : .5,live:s.mine ? 'you' : 'her'})
  const again = (n,a,gap,every) => { const f = () => { if (!on || !box.isConnected && last > 0) return; last = 1; T.rings(n,a,gap); id = setTimeout(f,every) }; id = setTimeout(f,500) }
  if (s.near) { T.rings(1,.5); T.tremble(.012) } // you have just been handed it
  else if (s.after) { T.spill(6.6,true); T.tremble(.05); again(1,.55,.5,2600) }
  else if (!s.alone) { if (s.mine) { T.spill(3.4,true); T.tremble(.10) } else T.tremble(.13); again(2,.8,.5,3300) }
  else {
    const watch = () => { if (!on) return; const page = box.closest('.t-page'), heat = page ? page.querySelectorAll('.k-heat i.on').length : 0
      if (heat !== last) { const up = heat > last; T.tremble([.03,.07,.15,.3,.45,.62][heat],[0,0,0,.35,.5,.6][heat]); if (up && last >= 0) T.rings(Math.min(4,heat+1),[0,.8,1,1.2,1.4,1.7][heat],.4)
        if (heat === 5) { T.lean(1); T.jump([-3.4,4.4],.014,5.6,.62,.5,() => TK.fx.sound('water')); T.jump([-.4,5.8],.011,4.6,.56,.75); T.jump([5.6,4],.009,4,.5,.9); setTimeout(() => { if (on) { T.spill(6.6); TK.fx.sound('water') } },800) }
        last = heat }
      id = setTimeout(watch,120) }
    watch()
  }
  return () => { on = false; clearTimeout(id); T.stop() }
})
// ───────────────────────────── Papa's lamp
// Where the front plate lies in the two pictures, in parts of the picture's width.
const PLATE = {now:{id:'c14_lampnow',l:.0928,t:.0902,w:.8144,h:.3461},was:{id:'album',l:.1467,t:.3926,w:.254,h:.1086}}, FLAT = PLATE.now.h/PLATE.now.w
const hang = (img,p,box) => { const W = box.w/p.w; Object.assign(img.style,{width:W+'px',left:box.x-p.l*W+'px',top:box.y-p.t*W+'px'}) }
function motes(box,speed) { // dust in the window light; it hangs still when the room holds its breath
  const cv = el('canvas','c14-motes'); box.append(cv); const g = cv.getContext('2d'); cv.width = 360; cv.height = 240; const p = Array.from({length:26},(_,i) => ({x:(i*97)%360,y:(i*61)%240,z:.4+((i*37)%60)/100,s:i*1.7})); let ph = 0
  return (dt,near) => { const k = speed*(1-near); ph += dt*k; g.clearRect(0,0,360,240); for (const m of p) { m.x = (m.x+dt*k*7*m.z+360)%360; m.y = (m.y+dt*k*(3+4*Math.sin(ph*.6+m.s))+240)%240; g.globalAlpha = .12+.3*m.z*Math.abs(Math.sin(ph*.5+m.s)); g.fillStyle = '#fff0cf'; g.beginPath(); g.arc(m.x,m.y,.7+m.z,0,7); g.fill() } }
}
TAREEKH.play('c14_lamp',api => api.data.mode === 'hand' ? holdHand(api) : lookAt(api))
function lookAt(api) {
  const {frame,controls,data:d,t} = api, root = el('div','c14-lamp'), was = el('div','c14-was'), now = el('div','c14-now'), need = d.need, got = new Set(api.part.got || []); frame.append(root); root.append(was,now)
  const photo = TK.photo(PLATE.was.id,'c14-shot'), lamp = TK.photo(PLATE.now.id,'c14-shot'), ringA = el('i','c14-eye'), marks = {}; was.append(photo,el('b','c14-tag',t(d.labels.before)),ringA); now.append(lamp,el('b','c14-tag',t(d.labels.now)))
  const dustOf = motes(now,1), dark = el('div','c14-hush'), lens = el('div','c14-lens'), glass = el('div','c14-glass'), big = TK.photo(PLATE.now.id,'c14-shot'), grip = el('i','c14-grip'), pad = el('div','c14-pad'), arc = el('i','c14-arc'); glass.append(big); lens.append(grip,glass,arc); now.append(dark,lens,pad)
  const left = el('b','k-count'); controls.append(left)
  let A = {x:0,y:0,w:1,h:1}, B = {x:0,y:0,w:1,h:1}, size = 90, x = 77, y = 14, tx = x, ty = y, path = null, stay = 0, over = false, lock = 0, beat = 0, clock = 0, last = 0, near = 0, seen = new Set(got), trail = []
  const fit = () => {
    const a = was.getBoundingClientRect(), b = now.getBoundingClientRect(); if (!b.width) return
    const box = (r,p,fill) => { const w = Math.min(r.width*fill,r.height*1.98), h = w*p.h/p.w; return {x:(r.width-w)/2,y:(r.height-h)/2,w,h} }
    A = box(a,PLATE.was,.8); A.y += a.height*.03; B = box(b,PLATE.now,.93); B.y += b.height*.02; hang(photo,PLATE.was,A); hang(lamp,PLATE.now,B)
    size = Math.max(78,Math.min(b.width*.27,b.height*.62)); lens.style.width = lens.style.height = size+'px'; hang(big,PLATE.now,{x:0,y:0,w:B.w*2,h:B.h*2}); for (const p of d.points) mark(p); draw() }
  const mark = p => { if (!seen.has(p.id)) return; for (const [k,box,to] of [['a',A,was],['b',B,now]]) { const m = marks[p.id+k] ||= to.insertBefore(el('i','c14-mark'+(p.ok ? ' ok' : '')),to.lastChild === ringA ? ringA : dark); m.style.left = box.x+box.w*p.x/100+'px'; m.style.top = box.y+box.h*p.y/100+'px'; m.style.width = m.style.height = (p.ok ? .15 : .1)*box.w+'px' } }
  const draw = () => { const X = B.x+B.w*x/100, Y = B.y+B.h*y/100; lens.style.transform = 'translate('+(X-size/2).toFixed(1)+'px,'+(Y-size/2).toFixed(1)+'px)'; big.style.transform = 'translate('+(size/2-B.w*2*x/100).toFixed(1)+'px,'+(size/2-B.h*2*y/100).toFixed(1)+'px)'; ringA.style.left = A.x+A.w*x/100+'px'; ringA.style.top = A.y+A.h*y/100+'px'; ringA.style.width = ringA.style.height = size/2*A.w/B.w+'px'; root.style.setProperty('--near',near.toFixed(3)); arc.style.setProperty('--p',cl(stay/d.hold)) }
  const dist = (a,b,p) => Math.hypot(a-p.x,(b-p.y)*FLAT), count = () => { const n = need-[...got].length; left.textContent = n > 0 ? n+' '+t(d.labels.left) : ''; left.hidden = n <= 0 }
  const go = (nx,ny) => { tx = cl(nx,2,98); ty = cl(ny,-4,104) }
  const take = p => { if (seen.has(p.id) && !p.ok || got.has(p.id)) return; seen.add(p.id); mark(p); api.say(p.t); if (p.ok) { got.add(p.id); api.save({got:[...got]}); api.sound('latch'); api.buzz(22); count(); if (got.size >= need) { over = true; api.later(() => api.win(),900) } } else api.sound('tick') }
  const scare = () => { // too close to the button: the room goes quiet, one heartbeat, and the lens slides back the way it came
    lock = 1; path = null; api.sound('heart'); api.buzz(60); api.miss(d.danger.t,{quiet:true}); const a = trail.find(p => dist(p[0],p[1],d.danger) > d.danger.r+11) || [x+(x < d.danger.x ? -14 : 14),y]; go(a[0],a[1]) }
  const glide = (gx,gy) => { // a tap: the lens goes there by itself and walks round the button
    const mid = [(x+gx)/2,(y+gy)/2], steps = []; let hits = false; for (let i=1;i<12;i++) if (dist(mix(x,gx,i/12),mix(y,gy,i/12),d.danger) < d.danger.r+6) hits = true
    if (hits && dist(gx,gy,d.danger) >= d.danger.r) steps.push([d.danger.x,mid[1] > d.danger.y ? 128 : -26]); steps.push([gx,gy]); path = steps }
  let s = null
  pad.onpointerdown = e => { if (over) return; pad.setPointerCapture(e.pointerId); s = {x:e.clientX,y:e.clientY,ox:x,oy:y,moved:false}; path = null }
  pad.onpointermove = e => { if (!s || over || lock > 0) { if (s) { s.x = e.clientX; s.y = e.clientY; s.ox = x; s.oy = y } return } const dx = e.clientX-s.x, dy = e.clientY-s.y; if (!s.moved && Math.hypot(dx,dy) < 5) return; s.moved = true; go(s.ox+dx/B.w*100,s.oy+dy/B.h*100) }
  pad.onpointerup = pad.onpointercancel = e => { if (!s) return; const m = s.moved; s = null; if (!m && e.type === 'pointerup' && !over && lock <= 0) { const r = now.getBoundingClientRect(); glide(cl((e.clientX-r.x-B.x)/B.w*100,2,98),cl((e.clientY-r.y-B.y)/B.h*100,-4,104)) } }
  pad.tabIndex = 0; pad.setAttribute('role','application'); pad.setAttribute('aria-label',t(api.scene.goal)); pad.onkeydown = e => { const k = {ArrowLeft:[-5,0],ArrowRight:[5,0],ArrowUp:[0,-10],ArrowDown:[0,10]}[e.key]; if (k && !over) { e.preventDefault(); go(tx+k[0],ty+k[1]) } }
  api.raf(ms => {
    const dt = last ? Math.min(.05,(ms-last)/1000) : 0; last = ms
    if (path) { const p = path[0], q = Math.hypot(p[0]-x,(p[1]-y)*FLAT), v = 150*dt; if (q <= v+.4) { tx = p[0]; ty = p[1]; path.shift(); if (!path.length) path = null } else { tx = x+(p[0]-x)/q*v; ty = y+(p[1]-y)/q*v } x = tx; y = ty }
    const k = Math.min(1,dt*(lock > 0 ? 5 : 16)), ox = x, oy = y; x += (tx-x)*k; y += (ty-y)*k; const move = Math.hypot(x-ox,(y-oy)*FLAT)
    if (lock > 0) lock -= dt*1.5
    if (move > .25) trail.unshift([x,y]); if (trail.length > 70) trail.length = 70
    const q = dist(x,y,d.danger); near += (1-ss(d.danger.r+1,d.danger.r+17,q)-near)*Math.min(1,dt*7)
    if (q < d.danger.r && lock <= 0 && !over && !path) scare()
    // a clock on the wall ticks; near the button it stops and you hear yourself
    if (near < .3) { clock += dt; if (clock > 1) { clock = 0; api.sound('tick') } beat = .6 } else { beat += dt; if (beat > 1.15-.55*near) { beat = 0; api.sound('heart') } }
    const on = !over && lock <= 0 && d.points.find(p => dist(x,y,p) < 9 && !(p.ok ? got : seen).has(p.id)); if (on && move < .3) { stay += dt; if (stay >= d.hold) { stay = 0; take(on) } } else stay = on ? Math.max(0,stay-dt*2) : 0
    dustOf(dt,near); draw() })
  const ro = new ResizeObserver(fit); ro.observe(frame); fit(); count(); if (got.size >= need && !api.part.solved) api.later(() => api.win(),300)
  return {solve() { for (const p of d.points) if (p.ok) { x = tx = p.x; y = ty = p.y; draw(); take(p) } },stop() { ro.disconnect() }}
}
function holdHand(api) {
  const {frame,controls,data:d,t} = api, root = el('div','c14-lamp close'), now = el('div','c14-now'), lamp = TK.photo(PLATE.now.id,'c14-shot'), dark = el('div','c14-hush'), hand = el('div','c14-hand'), cold = TK.photo('c14_hand'), warm = TK.photo('c14_hand_warm','warm'), pad = el('div','c14-pad'), grab = el('div','c14-grab'); hand.append(cold,warm); frame.append(root); root.append(now); now.append(lamp,hand); const dustOf = motes(now,.7); now.append(dark,pad,grab)
  const b = el('button','t-choice main k-press-hold c14-holdbtn'); b.type = 'button'; b.append(el('i','c14-fill'),el('span',null,t(d.labels.hold))); controls.append(b)
  // p: 0 far away, 1 on the button. The hand itself is the clock of this scene (ownTimer). With timed choices switched off she never quite gets there.
  const FULL = (api.scene.timer?.sec || 20)*1000, slow = api.timerOn === false; let p = api.part.p ?? (api.flags.c14_chilla ? .2 : 0), g = 0, held = false, over = false, last = 0, sx = 0, sy = 0, B = {x:0,y:0,w:1,h:1}, beat = 0, saved = 0
  const fit = () => { const r = now.getBoundingClientRect(); if (!r.width) return; const w = Math.min(r.width*1.42,r.height*2.5), h = w*FLAT; B = {x:r.width*.36-w*.506,y:(r.height-h)*.52,w,h}; hang(lamp,PLATE.now,B); draw() }
  // she talks while she reaches, so the hand stops twice on its way
  const pace = u => u < .34 ? u*1.08 : u < .40 ? .367 : u < .68 ? .367+(u-.40)*1.16 : u < .73 ? .692 : .692+(u-.73)*1.14
  const draw = ms => { const r = now.getBoundingClientRect(), q = pace(cl(p)), far = r.width*.33, tipX = B.x+B.w*.506+(1-q)*far, tipY = B.y+B.h*(.5-.10*(1-q))+(held || !ms ? 0 : Math.sin(ms/900)*2.2), w = Math.max(r.width*.80,r.height*1.02), shake = held && !api.calm ? Math.sin((ms || 0)/19)*1.1 : 0
    hand.style.width = w+'px'; hand.style.transform = 'translate('+(tipX-w*.052+shake).toFixed(1)+'px,'+(tipY-w*.332).toFixed(1)+'px)'; warm.style.opacity = cl(g*1.25); cold.style.opacity = 1-cl(g*1.1-.15)*.8
    const gs = Math.max(96,r.width*.34); grab.style.width = grab.style.height = gs+'px'; grab.style.transform = 'translate('+Math.min(r.width-gs*.72,tipX+w*.12-gs*.2).toFixed(1)+'px,'+(tipY-gs*.42).toFixed(1)+'px)'; root.style.setProperty('--near',(ss(.35,1,q)*(1-g)).toFixed(3)); root.style.setProperty('--g',g.toFixed(3)); b.style.setProperty('--g',g.toFixed(3)) }
  const down = e => { if (over) return; e.preventDefault(); held = true; sx = e.clientX; sy = e.clientY; try { e.currentTarget.setPointerCapture(e.pointerId) } catch {} api.pulse(true); api.buzz(18); api.say(null); b.classList.add('on') }
  const drop = () => { if (!held || over) return; held = false; b.classList.remove('on'); api.pulse(false); if (g > .05) api.miss(d.slip,{quiet:true}); api.sound('whoosh') }
  const move = e => { if (held && Math.hypot(e.clientX-sx,e.clientY-sy) > 60) drop() }
  for (const n of [grab,b]) { n.onpointerdown = down; n.onpointermove = move; n.onpointerup = n.onpointercancel = drop; n.oncontextmenu = e => e.preventDefault() }
  b.onkeydown = e => { if ((e.key === 'Enter' || e.key === ' ') && !e.repeat) { e.preventDefault(); held = true; api.pulse(true); b.classList.add('on') } }; b.onkeyup = e => { if (e.key === 'Enter' || e.key === ' ') drop() }
  pad.onpointerdown = () => { if (over) return; p = Math.min(.97,p+.04); api.sound('heart'); api.buzz(60); api.miss(d.lampTouch,{quiet:true}); hand.animate?.([{filter:'brightness(.5)'},{filter:'none'}],{duration:350}) }
  const end = () => { if (over) return; over = true; held = false; api.pulse(false); api.buzz([20,40,20]); let n = 0; const back = () => { if (!frame.isConnected || n++ > 40) return; p = Math.max(-.5,p-.045); g = Math.max(.25,g-.012); draw(1); requestAnimationFrame(back) }; if (!api.fast && !api.calm) back(); api.sound('tick'); setTimeout(() => api.sound('tick'),150); setTimeout(() => api.sound('breath'),380); api.later(() => api.win(),500) }
  api.raf(ms => { const dt = last ? Math.min(.05,(ms-last)/1000) : 0; last = ms; if (over) return
    if (held) { g += dt/d.hold; p = Math.max(0,p-dt*.05) } else { g = Math.max(0,g-dt*.9); p += dt*1000/FULL*(slow ? .6 : 1); if ((slow || api.fast) && p > .84) p = .84; if (p >= 1) { over = true; api.sound('sting'); api.buzz(80); return api.timeout() } beat += dt; if (beat > 1.5-1.0*p) { beat = 0; api.sound('heart') } }
    if (ms-saved > 900) { saved = ms; api.save({p}) }
    dustOf(dt,p*.9); draw(ms); if (g >= 1) end() })
  const ro = new ResizeObserver(fit); ro.observe(frame); fit()
  return {solve() { held = true; g = 1; end() },stop() { api.pulse(false); ro.disconnect() }}
}

// ───────────────────────────── drawings
// Room 6 from outside: the torch behind the door is light we can move. {off:true}: it has just gone out.
TAREEKH.art('c14_door',(box,s) => {
  box.classList.add('c14-scene'); const root = el('div','c14-door'), base = TK.photo('c14_room6'), light = TK.photo('c14_torch','light'); root.append(base,light); box.append(root); let on = true, t0 = 0
  if (still()) return () => {}
  const loop = ms => { if (!on) return; requestAnimationFrame(loop); if (!root.isConnected) return; t0 ||= ms; const x = (ms-t0)/1000, w = Math.sin(x*.62)*.62+Math.sin(x*1.37+1)*.3, k = .74+.2*Math.sin(x*2.1)+.06*Math.sin(x*13); light.style.transform = 'translateX('+(w*15).toFixed(2)+'%)'; light.style.opacity = s.off ? Math.max(0,1-x*1.6) : k }
  requestAnimationFrame(loop); return () => { on = false }
})
// Papa's chat on the last screen: two grey ticks turn blue, and one word lights up.
TAREEKH.art('c14_online',(box,s,{t}) => {
  box.classList.add('c14-scene'); const root = el('div','c14-chat'), head = el('header'), name = el('div'), on = el('small',null,'online'), body = el('div','c14-thread'); name.append(el('b',null,'Papa'),on); head.append(el('i',null,'P'),name)
  for (const [when,text] of s.old || []) { const p = el('p','old'); p.append(el('span',null,t(text)),el('small',null,when+'  ✓✓')); body.append(p) }
  const p = el('p'), tick = el('small'); const at = el('em',null,'19:29'), marks = el('b',null,'✓✓'); tick.append(at,marks); p.append(el('span',null,t(s.msg)),tick); body.append(p); root.append(head,body); box.append(root)
  const a = setTimeout(() => root.classList.add('on'),quick() ? 0 : 1200), b = setTimeout(() => { root.classList.add('read'); at.textContent = '19:30'; TK.fx.sound('note'); TK.fx.buzz(30) },quick() ? 0 : 6400); return () => { clearTimeout(a); clearTimeout(b) }
})
// Three papers on the bench. The one you lay on top is the one your hand will find at nine.
TAREEKH.play('c14_upar',api => {
  const {frame,controls,data:d,t} = api, root = el('div','c14-teen'), bg = TK.photo('view08_1','bg'), pile = el('div','pile'); root.append(bg,pile); frame.append(root)
  let top = api.part.top || null, over = false; const cards = {}
  const close = api.button('t-choice main',d.close,() => shutBag()); close.disabled = true; controls.append(close)
  const place = () => { let side = 0; d.papers.forEach((p,i) => { const n = cards[p.id], low = !!top && top !== p.id; n.classList.toggle('top',top === p.id); n.classList.toggle('under',low); n.classList.toggle('l',low && side === 0); n.classList.toggle('r',low && side === 1); if (low) side++; n.setAttribute('aria-pressed',String(top === p.id)); n.style.setProperty('--i',i) }); close.disabled = !top }
  const raise = (id,quiet) => { if (over) return; top = id; api.save({top}); place(); if (!quiet) { api.sound('paper'); api.buzz(16) } api.say(d.papers.find(p => p.id === id).say) }
  const shutBag = () => { if (over || !top) return; over = true; api.sound('latch'); api.buzz(24); root.classList.add('shut'); const i = d.papers.findIndex(p => p.id === top); setTimeout(() => api.choose(i),api.fast ? 0 : 420) }
  d.papers.forEach((p,i) => {
    const n = el('button','c14-paper p'+i+(p.dark ? ' dark' : '')); n.type = 'button'; if (p.seat) { const k = el('i','seat'); k.append(el('small',null,'ROW 3'),el('b',null,'10')); n.append(k) }
    n.append(el('b',null,t(p.t)),el('span',null,t(p.s))); cards[p.id] = n; pile.append(n)
    let s = null; n.oncontextmenu = e => e.preventDefault()
    n.onpointerdown = e => { if (over) return; s = {x:e.clientX,y:e.clientY,go:false}; try { n.setPointerCapture(e.pointerId) } catch {} n.classList.add('held') }
    n.onpointermove = e => { if (!s) return; const x = e.clientX-s.x, y = e.clientY-s.y; if (!s.go && Math.hypot(x,y) < 6) return; s.go = true; n.style.setProperty('--dx',x+'px'); n.style.setProperty('--dy',y+'px') }
    const end = e => { if (!s) return; const go = s.go; s = null; n.classList.remove('held'); const a = n.getBoundingClientRect(), b = pile.getBoundingClientRect(), mid = (a.x+a.width/2-b.x)/b.width; n.style.removeProperty('--dx'); n.style.removeProperty('--dy'); if (e.type === 'pointerup' && (!go || mid > .2 && mid < .8)) raise(p.id); else api.sound('tick') }
    n.onpointerup = n.onpointercancel = end; n.onclick = e => { if (e.detail === 0) raise(p.id) }
  })
  // what else lies in the bag
  const row = el('div','k-two'); for (const x of d.extra || []) if (!x.if || TK.test(x.if,api.flags)) row.append(api.button('t-choice c14-extra',x.t,() => { api.sound('note'); api.say(x.say) })); if (row.childNodes.length) controls.append(row)
  place(); if (top) api.say(d.papers.find(p => p.id === top).say)
  return {solve() { raise(d.papers[0].id,true); shutBag() }}
})
// The roti on the iron: it swells with the marker of the play underneath, and steams when it is ready.
TAREEKH.art('c14_roti',box => {
  box.classList.add('c14-scene'); const root = el('div','c14-roti'), stage = el('div','iron'), bg = TK.photo('c14_tawa'), puff = el('div','puff'), top = TK.photo('c14_roti'), shine = el('i'), cv = el('canvas'); puff.append(top,shine); stage.append(bg,puff,cv); root.append(stage); box.append(root); cv.width = 330; cv.height = 270; const g = cv.getContext('2d'); let on = true, p = [], last = 0
  const loop = ms => { if (!on) return; requestAnimationFrame(loop); const m = box.closest('.t-frame')?.querySelector('.k-beat .mark'), z = m?.parentNode.querySelector('.zone'); if (!m) return; const x = parseFloat(m.style.left)/100 || 0, a = parseFloat(z.style.left)/100, b = a+parseFloat(z.style.width)/100, c = (a+b)/2, k = x <= c ? ss(0,c,x) : 1-ss(c,1,x)*.55; puff.style.setProperty('--k',k.toFixed(3)); puff.style.setProperty('--burn',ss(b,1,x).toFixed(3)); if (still()) return
    if (ms-last > 40) { last = ms; if (x >= a && x <= b) for (let i=0;i<2;i++) { const q = Math.random()*6.28; p.push({x:164+Math.cos(q)*96,y:136+Math.sin(q)*92,r:5+Math.random()*8,a:.30}) } g.clearRect(0,0,330,270); for (const q of p) { q.y -= 2.2; q.x += Math.sin(q.y/14)*.8; q.r += .6; q.a -= .011; if (q.a <= 0) continue; const c2 = g.createRadialGradient(q.x,q.y,0,q.x,q.y,q.r); c2.addColorStop(0,'rgba(255,250,240,'+q.a+')'); c2.addColorStop(1,'rgba(255,250,240,0)'); g.fillStyle = c2; g.beginPath(); g.arc(q.x,q.y,q.r,0,7); g.fill() } p = p.filter(q => q.a > 0) } }
  requestAnimationFrame(loop); return () => { on = false }
})
// how far the ring of a "hold" has come, for the two pictures that move with it
const held = box => { const f = box.closest('.t-frame'), r = f?.querySelector('.k-hold'); return !r ? 0 : r.classList.contains('done') ? 1 : cl(parseFloat(r.style.getPropertyValue('--p')) || 0) }
// Papa's glasses. While you hold them, Maa clears her throat, and then his line comes word by word, in his ink.
TAREEKH.art('c14_awaaz',(box,s,{t}) => {
  box.classList.add('c14-scene'); const root = el('div','c14-awaaz'), pic = el('div','pic'), img = TK.photo('chair'), glow = el('i'), line = el('p'); pic.append(img); root.append(pic,glow,line); box.append(root)
  const words = t(s.words).split(' ').map(w => { const n = el('span',null,w+' '); line.append(n); return n }); let on = true, seen = 0, p = 0
  const loop = () => { if (!on) return; requestAnimationFrame(loop); const q = held(box); p = quick() ? q : p+(q-p)*.12; root.style.setProperty('--p',p.toFixed(3)); const n = Math.round(ss(.26,.97,q)*words.length); if (n !== seen) { if (n > seen && n % 3 === 1) TK.fx.sound('voice'); seen = n; words.forEach((w,i) => w.classList.toggle('in',i < n)) } }
  requestAnimationFrame(loop); return () => { on = false }
})
// Two shadows on the wall of the landing. While you hold on, there is one.
TAREEKH.art('c14_gale',box => {
  box.classList.add('c14-scene'); const root = el('div','c14-gale'), img = TK.photo('view14_1'), cv = el('canvas'), door = el('i'); root.append(img,door,cv); box.append(root); cv.width = 320; cv.height = 320; const g = cv.getContext('2d'), off = document.createElement('canvas'); off.width = off.height = 320; const o = off.getContext('2d'); let on = true, p = 0
  const body = (x,base,k,lean,bun) => { // a soft figure from behind: head, neck, shoulders, back
    o.save(); o.translate(x,base); o.rotate(lean); o.scale(k,k); o.beginPath(); o.ellipse(0,-158,23,29,0,0,7); o.fill(); o.beginPath(); o.ellipse(bun ? 19*bun : 0,bun ? -150 : -168,bun ? 15 : 25,bun ? 14 : 24,0,0,7); o.fill()
    o.beginPath(); o.moveTo(-9,-136); o.bezierCurveTo(-10,-116,-40,-116,-50,-90); o.bezierCurveTo(-60,-44,-52,16,-58,200); o.lineTo(58,200); o.bezierCurveTo(52,16,60,-44,50,-90); o.bezierCurveTo(40,-116,10,-116,9,-136); o.fill(); o.restore() }
  const draw = ms => { const b = Math.sin(ms/1500)*.7*(still() ? 0 : 1), q = ss(0,.6,p); o.clearRect(0,0,320,320); o.fillStyle = '#05070b'
    body(mix(84,122,q)+b,mix(268,272,q),1.10,mix(0,.10,q)); body(mix(252,226,q)-b,mix(296,302,q),.95,mix(0,-.17,q),1) // you, and Maa, a head shorter: hers comes to rest on your shoulder
    if (q > .5) { o.save(); o.globalAlpha = ss(.5,.9,q); o.lineCap = 'round'; o.strokeStyle = '#05070b'; o.lineWidth = 24; o.beginPath(); o.moveTo(96,204); o.quadraticCurveTo(170,250,262,226); o.stroke(); o.restore() }
    g.clearRect(0,0,320,320); if ('filter' in g) g.filter = 'blur('+mix(6.5,4,q).toFixed(1)+'px)'; g.globalAlpha = .66+.12*q; g.drawImage(off,0,0); g.filter = 'none'; g.globalAlpha = 1 }
  let fin = false; const loop = ms => { if (!on) return; requestAnimationFrame(loop); const q = held(box); if (q >= 1 && !fin) { fin = true; TK.fx.sound('c14_horn') } p = quick() ? q : p+(q-p)*.09; root.style.setProperty('--p',p.toFixed(3)); draw(ms) }
  requestAnimationFrame(loop); return () => { on = false }
})
})()
