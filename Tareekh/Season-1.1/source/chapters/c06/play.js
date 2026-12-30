// Chapter 6 · the rice and the black strip (one engine, one gesture), the dance, and the drawn pictures.
;(() => {
  'use strict'
  const TK = TAREEKH, {el} = TK
  const clamp = (x,a = 0,b = 1) => x < a ? a : x > b ? b : x, mix = (a,b,t) => a+(b-a)*t, ease = t => t*t*(3-2*t)
  const seeded = s => () => (s = (s*16807)%2147483647)/2147483647
  const canvas = (w,h) => { const c = document.createElement('canvas'); c.width = Math.max(1,Math.round(w)); c.height = Math.max(1,Math.round(h)); return c }
  const DPR = () => Math.min(2,window.devicePixelRatio || 1)

  // ───────────────────────── Hira's stamp: the same strokes everywhere, half a circle, ink that missed in places
  const STAMP = [[4.6,'M4 50A46 46 0 0 1 96 50'],[2,'M12.5 50A37.5 37.5 0 0 1 87.5 50'],[1.7,'M4 50 13 49 19 51.5 28 49.5 37 51 46 49 57 51.5 66 49.5 76 51 87 49 96 50'],
    [4.3,'M35 28.5A6.8 8 0 1 0 35 40.5'],[4.3,'M39.5 34.5a5 7.7 0 1 0 10 0a5 7.7 0 1 0 -10 0'],[4.3,'M55 42V27h4.5a4.3 4.3 0 0 1 0 8.7H55'],[4.3,'M67 27l5 7.5 5-7.5M72 34.5V42']]
  function stamp(size,color = '#2f5fd0') {
    const c = canvas(size*2,size*1.12), g = c.getContext('2d'), k = c.width/100, R = seeded(77)
    g.scale(k,k); g.strokeStyle = color; g.lineCap = g.lineJoin = 'round'
    for (const [w,d] of STAMP) { g.lineWidth = w; g.stroke(new Path2D(d)) }
    g.globalCompositeOperation = 'destination-out'
    for (let i=0;i<240;i++) { g.globalAlpha = .25+R()*.6; g.beginPath(); g.arc(R()*100,R()*54,R()*1.1,0,7); g.fill() }
    c.className = 'c06-stamp'; return c
  }

  // ───────────────────────── grains: hundreds of small bodies, one brush
  // every grain is two circles on a stick. They push, turn, pile up and lie still.
  const ANG = 48, KINDS = 4, atlases = new Map()
  function atlas(L,dark) {
    const dpr = DPR(), key = Math.round(L*10)+(dark ? 'd' : 'l')+dpr
    if (atlases.has(key)) return atlases.get(key)
    const S = Math.ceil((L*1.34+5)*dpr), c = canvas(S*ANG,S*KINDS), g = c.getContext('2d'), im = g.createImageData(c.width,c.height), D = im.data, R = seeded(5)
    for (let k=0;k<KINDS;k++) {
      const a = L*(.47+.05*R())*dpr, b = L*(.158+.03*R())*dpr, tone = .92+.12*R(), off = R()*.5
      for (let q=0;q<ANG;q++) {
        const an = q/ANG*Math.PI, ca = Math.cos(an), sa = Math.sin(an)
        const at = (x,y) => { const u = x*ca+y*sa, v = -x*sa+y*ca, t = Math.abs(u/a); return t >= 1 ? [-(t-1)*a-1,u,v,.1] : [b*Math.pow(1-Math.pow(t,2.5),.56)-Math.abs(v),u,v,b*Math.pow(1-Math.pow(t,2.5),.56)] }
        for (let y=0;y<S;y++) for (let x=0;x<S;x++) {
          const px = x+.5-S/2, py = y+.5-S/2, [e,u,v,r] = at(px,py), i = ((k*S+y)*c.width+q*S+x)*4
          const [es] = at(px-L*.085*dpr,py-L*.12*dpr), sh = clamp((es+2.2*dpr)/(3.6*dpr))*(dark ? .3 : .42)
          const cov = clamp(e+.5)
          if (cov <= 0) { if (sh > 0) { D[i] = 26; D[i+1] = 14; D[i+2] = 6; D[i+3] = sh*255 } continue }
          const nv = clamp(v/r,-1,1), nu = u/a*.62, nz = Math.sqrt(Math.max(0,1-nv*nv))*.92, nx = ca*nu-sa*nv, ny = sa*nu+ca*nv, n = Math.hypot(nx,ny,nz)
          const dif = clamp((-.52*nx-.5*ny+.7*nz)/n), sp = Math.pow(clamp((-.33*nx-.31*ny+.89*nz)/n),dark ? 20 : 30), tip = Math.pow(Math.abs(u/a),3)
          let cr,cg,cb
          if (dark) { const w = 14+26*dif; cr = w+150*sp; cg = w+152*sp; cb = w+6+168*sp }
          else { const chalk = Math.exp(-Math.pow((u/a-off+.25)*3.2,2))*Math.exp(-nv*nv*3)*.1, w = (.5+.55*dif)*tone; cr = 250*w+70*sp-10*tip+255*chalk; cg = 238*w+66*sp-22*tip+250*chalk; cb = 206*w+66*sp-46*tip+235*chalk }
          const al = cov+sh*(1-cov); D[i] = cr*cov/al; D[i+1] = cg*cov/al; D[i+2] = cb*cov/al; D[i+3] = al*255
        }
      }
    }
    g.putImageData(im,0,0); const out = {c,S}; atlases.set(key,out); return out
  }
  function Heap({L,dark,list,keep}) {
    const N = list.length, A = atlas(L,dark), dpr = DPR(), F = () => new Float32Array(N)
    const x = F(), y = F(), vx = F(), vy = F(), a = F(), va = F(), hop = F(), hx = F(), hy = F(), ha = F(), kind = new Uint8Array(N), on = new Uint8Array(N)
    const la = L*.5, lb = L*.175, rc = L*.17, off = L*.27, gap = rc*2*.62, cell = L*.9
    list.forEach((p,i) => { x[i] = hx[i] = p[0]; y[i] = hy[i] = p[1]; a[i] = ha[i] = p[2]; kind[i] = i%KINDS })
    let grid = new Map(), awake = 0, home = 0
    const key = (px,py) => (Math.floor(px/cell)+500)*4096+Math.floor(py/cell)+500
    const index = () => { grid = new Map(); for (let i=0;i<N;i++) { const k = key(x[i],y[i]), l = grid.get(k); if (l) l.push(i); else grid.set(k,[i]) } }
    function touch(i,j,k) {
      const ci = Math.cos(a[i])*off, si = Math.sin(a[i])*off, cj = Math.cos(a[j])*off, sj = Math.sin(a[j])*off
      for (let p=-1;p<2;p+=2) for (let q=-1;q<2;q+=2) {
        const ox = ci*p, oy = si*p, ux = cj*q, uy = sj*q; let dx = x[j]+ux-x[i]-ox, dy = y[j]+uy-y[i]-oy; const d2 = dx*dx+dy*dy
        if (d2 >= gap*gap) continue
        const d = Math.sqrt(d2)+1e-4, pen = (gap-d)*k; dx /= d; dy /= d
        if (!on[j] && pen < gap*.045) { x[i] -= dx*pen; y[i] -= dy*pen; a[i] -= (ox*dy-oy*dx)*pen/(L*L)*2; continue }
        const m = pen*.5; x[i] -= dx*m; y[i] -= dy*m; x[j] += dx*m; y[j] += dy*m
        a[i] -= (ox*dy-oy*dx)*m/(L*L)*2.4; a[j] += (ux*dy-uy*dx)*m/(L*L)*2.4
        vx[j] += dx*m*.22; vy[j] += dy*m*.22; if (!on[j]) on[j] = 1
      }
    }
    function solve(all) { index(); for (let i=0;i<N;i++) { if (!all && !on[i]) continue; const gx = Math.floor(x[i]/cell), gy = Math.floor(y[i]/cell); for (let u=-1;u<2;u++) for (let v=-1;v<2;v++) { const l = grid.get((gx+u+500)*4096+gy+v+500); if (l) for (const j of l) if (j !== i && (j > i || !on[j])) touch(i,j,.5) } } for (let i=0;i<N;i++) if (all || on[i]) keep?.(i,x,y,vx,vy,la) }
    for (let r=0;r<14;r++) solve(true); for (let i=0;i<N;i++) { hx[i] = x[i]; hy[i] = y[i]; ha[i] = a[i] } on.fill(0); vx.fill(0); vy.fill(0)
    const H = {
      N,L,x,y,a,hop,
      put(i,px,py,an) { x[i] = hx[i] = px; y[i] = hy[i] = py; a[i] = ha[i] = an; on[i] = 0 },
      // the thumb: everything under it goes sideways and a little along
      push(x0,y0,x1,y1,r) {
        const len = Math.hypot(x1-x0,y1-y0), n = Math.max(1,Math.ceil(len/(r*.4))), sx = (x1-x0)/n, sy = (y1-y0)/n; let hit = 0, fast = Math.min(1,len/(r*1.6))
        for (let s=1;s<=n;s++) { const fx = x0+sx*s, fy = y0+sy*s
          for (let i=0;i<N;i++) { let dx = x[i]-fx, dy = y[i]-fy; const d = Math.hypot(dx,dy); if (d >= r) continue; dx = d < .01 ? (i%2 ? -sy : sy) : dx/d; dy = d < .01 ? (i%2 ? sx : -sx) : dy/d; const p = r-d
            x[i] += dx*p*.52+sx*.34; y[i] += dy*p*.52+sy*.34; vx[i] += dx*p*.05+sx*.16; vy[i] += dy*p*.05+sy*.16; va[i] += (dx*sy-dy*sx)*.006+(i%5-2)*.004; hop[i] = Math.max(hop[i],fast*.7*(i%3 ? .5 : 1)); on[i] = 1; hit++ } }
        home = 0; return hit
      },
      back(v) { home = v; if (v) on.fill(1) },
      step(dt) {
        const f = Math.pow(.86,dt); awake = 0
        for (let i=0;i<N;i++) { if (!on[i]) continue
          if (home) { const dx = hx[i]-x[i], dy = hy[i]-y[i], d = Math.hypot(dx,dy); if (d < .4) { x[i] = hx[i]; y[i] = hy[i]; vx[i] = vy[i] = 0; on[i] = 0; continue } const q = Math.min(d,home*dt*(1+.6*Math.sin(i*7+d*.6))); x[i] += dx/d*q; y[i] += dy/d*q; a[i] += (ha[i]-a[i])*.07*dt+Math.sin(d*.9+i)*.035; awake++; continue }
          x[i] += vx[i]*dt; y[i] += vy[i]*dt; a[i] += va[i]*dt; vx[i] *= f; vy[i] *= f; va[i] *= f; hop[i] *= Math.pow(.8,dt); if (hop[i] < .02) hop[i] = 0
          if (Math.abs(vx[i])+Math.abs(vy[i]) < .05 && !hop[i]) { on[i] = 0; vx[i] = vy[i] = va[i] = 0 } else awake++ }
        if (awake && !home) solve(false); return awake
      },
      covers(px,py,from = 0) { for (let i=from;i<N;i++) { const dx = px-x[i], dy = py-y[i]; if (dx*dx+dy*dy > la*la) continue; const c = Math.cos(a[i]), s = Math.sin(a[i]), u = (dx*c+dy*s)/la, v = (-dx*s+dy*c)/lb; if (u*u+v*v < 1) return true } return false },
      draw(g) { const {c,S} = A; for (let i=0;i<N;i++) { let q = Math.round(a[i]/Math.PI*ANG)%ANG; if (q < 0) q += ANG; const z = 1+hop[i]*.3, s = S*z; g.drawImage(c,q*S,kind[i]*S,S,S,Math.round(x[i]*dpr-s/2),Math.round((y[i]-hop[i]*7)*dpr-s/2),s,s) } }
    }
    return H
  }

  // ───────────────────────── a name in somebody's hand
  const HAND = {A:[[[.04,1],[.28,.52],[.5,.02]],[[.5,.02],[.73,.5],[.97,.97]],[[.17,.66],[.5,.61],[.86,.63]]],N:[[[.07,1],[.1,.5],[.1,.03]],[[.1,.03],[.5,.52],[.88,.97]],[[.88,.97],[.9,.5],[.93,0]]],J:[[[.2,.05],[.6,.02],[.98,.05]],[[.66,.04],[.68,.42],[.66,.74],[.5,.97],[.26,.97],[.08,.76]]],L:[[[.16,.01],[.13,.5],[.12,.95]],[[.12,.95],[.5,.97],[.93,.9]]],I:[[[.24,.04],[.5,.02],[.78,.05]],[[.51,.03],[.49,.5],[.5,.96]],[[.2,.97],[.5,.96],[.82,.94]]]}
  function letter(g,ch,x,y,w,h,t) {
    const s = HAND[ch]; if (!s) { g.font = 'italic '+h*1.2+'px Title,serif'; g.textAlign = 'center'; g.fillText(ch,x+w/2,y+h); return }
    s.forEach((p,k) => { const at = u => { const n = p.length-1, i = Math.min(n-1,Math.floor(u*n)), f = u*n-i, q = j => p[clamp(j,0,n)], c = z => { const [a0,a1,a2,a3] = [q(i-1)[z],q(i)[z],q(i+1)[z],q(i+2)[z]]; return .5*(2*a1+(a2-a0)*f+(2*a0-5*a1+4*a2-a3)*f*f+(3*a1-a0-3*a2+a3)*f*f*f) }; return [c(0),c(1)] }
      for (let u=0;u<=1.0001;u+=.012) { const [px,py] = at(u), r = t*(.72+.4*Math.sin(u*2.6+.4+k)+.1*Math.sin(u*31+k*5)); g.beginPath(); g.arc(x+px*w+Math.sin(u*9+k*3)*w*.014,y+py*h,r,0,7); g.fill() } })
  }
  function inks(name) {
    const n = name.length, CW = 96, H1 = 132, one = canvas(CW*n,H1), g = one.getContext('2d'); g.fillStyle = '#000'
    ;[...name].forEach((ch,i) => letter(g,ch,i*CW+14,12,68,106,5.6))
    const two = canvas(56*n+24,100), q = two.getContext('2d'); q.fillStyle = '#000'; [...name].forEach((ch,i) => letter(q,ch,12+i*56+6,12+(i%2 ? 3 : 0),43,72,4))
    const read = (c,b) => { const s = canvas(c.width,c.height), k = s.getContext('2d',{willReadFrequently:true}); k.drawImage(c,0,0); let d = k.getImageData(0,0,c.width,c.height).data, o = new Float32Array(c.width*c.height); for (let i=0;i<o.length;i++) o[i] = d[i*4+3]/255; for (let t=0;t<b;t++) { const m = new Float32Array(o.length), W = c.width; for (let y=2;y<c.height-2;y++) for (let x=2;x<W-2;x++) { const i = y*W+x; m[i] = (o[i]*2+o[i-2]+o[i+2]+o[i-2*W]+o[i+2*W])/6 } o = m } return {w:c.width,h:c.height,d:o} }
    return {n,CW,sharp:read(one,0),soft:read(one,7),name:read(two,0)}
  }
  let fibre
  function fibres() { if (fibre) return fibre; const R = seeded(31), n = 128, f = new Float32Array(n*n); for (let x=0;x<n;x++) { let v = R(); for (let y=0;y<n;y++) { v = clamp(v+(R()-.5)*.16); f[y*n+x] = v } } for (let y=0;y<n;y++) for (let x=1;x<n;x++) f[y*n+x] = f[y*n+x]*.6+f[y*n+x-1]*.4; return fibre = f }
  // one grain under the glass, pixel by pixel: rot in letters, turn 0 upright, 1 lying along its name
  function grain(im,ink,{rot = 0,turn = 0,sharp = []}) {
    const W = im.width, H = im.height, D = im.data, f = fibres(), R = W/2, ph = turn*Math.PI/2, cp = Math.cos(ph), sp = Math.sin(ph), B = R*mix(.52,.4,turn), LL = B*2.42, step = Math.PI*2/ink.n, n = ink.n
    for (let y=0;y<H;y++) for (let x=0;x<W;x++) {
      const i = (y*W+x)*4; let X = x+.5-R, Y = y+.5-R; const rr = (X*X+Y*Y)/(R*R); if (rr > 1.02) { D[i+3] = 0; continue }
      const w = .93+.1*rr; X *= w; Y *= w; const s = Y*cp+X*sp, c = X*cp-Y*sp, t = Math.abs(s/LL); D[i+3] = 255
      const bg = 34+26*(1-rr)+16*Math.sin(X*.045+Y*.03); let cr = bg*1.15, cg = bg*.92, cb = bg*.72
      if (t < 1) { const r = B*Math.pow(1-Math.pow(t,3),.5), k = c/r
        if (Math.abs(k) < 1) {
          const th = Math.asin(k), nz = Math.cos(th), u = th+rot*step, fx = ((Math.floor(u/6.2832*128*3)%128)+128)%128, fy = ((Math.floor(s*.32)%128)+128)%128, fb = f[fy*128+fx]
          // light from upper left, in the frame of the picture
          const nx = cp*k+sp*(s/LL)*.4, ny = -sp*k+cp*(s/LL)*.4, dif = clamp(-.5*nx-.45*ny+.72*nz), spc = Math.pow(clamp(-.36*nx-.33*ny+.87*nz),26), edge = Math.pow(1-nz,2.4)
          const chalk = .5+.5*Math.sin(u*1.0+1.2), b = .46+.5*dif+.1*(fb-.5)+.05*chalk
          cr = 255*b+34*edge+88*spc; cg = 243*b+18*edge+84*spc; cb = 210*b-6*edge+80*spc
          let I = 0
          if (turn < .5) { const q = ((u/step)%n+n)%n+.5, li = Math.floor(q)%n, mx = Math.floor((q%n)*ink.CW), my = Math.floor((s/(B*1.44)+.5)*ink.sharp.h+(fb-.5)*3); if (my >= 0 && my < ink.sharp.h) { const o = my*ink.sharp.w+mx, z = sharp[li] || 0; I = (ink.sharp.d[o]*z+ink.soft.d[o]*(1-z))*(1-turn*2) } }
          else { const mx = Math.floor((s/(LL*1.62)+.5)*ink.name.w), my = Math.floor((.5-th/1.25*1)*ink.name.h+(fb-.5)*2); if (mx >= 0 && mx < ink.name.w && my >= 0 && my < ink.name.h) I = ink.name.d[my*ink.name.w+mx]*(turn*2-1) }
          I = clamp(I*(.86+.24*fb)); cr = mix(cr,26,I); cg = mix(cg,22,I); cb = mix(cb,30,I)
          const cov = clamp((1-Math.abs(k))*r); if (cov < 1) { cr = mix(bg*1.15,cr,cov); cg = mix(bg*.92,cg,cov); cb = mix(bg*.72,cb,cov) }
        } }
      const v = 1-.5*rr*rr*rr; D[i] = cr*v; D[i+1] = cg*v; D[i+2] = cb*v
    }
  }
  // Hira's glasses: one lens at (x,y), the bridge and the other lens running out to the right
  function glasses(g,x,y,r,alpha = 1) {
    g.save(); g.globalAlpha = alpha
    const rim = (cx,cy) => { g.lineWidth = r*.13; const c = g.createLinearGradient(cx-r,cy-r,cx+r,cy+r); c.addColorStop(0,'#5b4636'); c.addColorStop(.32,'#231812'); c.addColorStop(.7,'#120c09'); c.addColorStop(1,'#3b2a20'); g.strokeStyle = c; g.beginPath(); g.arc(cx,cy,r*1.05,0,7); g.stroke(); g.lineWidth = r*.022; g.strokeStyle = '#ffe9c966'; g.beginPath(); g.arc(cx,cy,r*1.095,3.5,5.1); g.stroke(); g.strokeStyle = '#0008'; g.beginPath(); g.arc(cx,cy,r*.985,0,7); g.stroke() }
    g.shadowColor = '#000a'; g.shadowBlur = r*.2; g.shadowOffsetY = r*.1; g.lineCap = 'round'; g.strokeStyle = '#1c130e'; g.lineWidth = r*.13; g.beginPath(); g.moveTo(x+r*1.03,y-r*.22); g.quadraticCurveTo(x+r*1.35,y-r*.5,x+r*1.68,y-r*.22); g.stroke(); rim(x+r*2.7,y); rim(x,y); g.shadowColor = 'transparent'
    g.fillStyle = '#dff1ff12'; g.beginPath(); g.arc(x+r*2.7,y,r*.98,0,7); g.fill()
    g.restore()
  }
  const shine = (g,x,y,r) => { g.save(); g.beginPath(); g.arc(x,y,r*.98,0,7); g.clip(); const c = g.createLinearGradient(x-r,y-r,x+r*.4,y+r*.6); c.addColorStop(0,'#ffffff3d'); c.addColorStop(.3,'#ffffff10'); c.addColorStop(.31,'#ffffff00'); g.fillStyle = c; g.fillRect(x-r,y-r,r*2,r*2); g.restore() }

  // ───────────────────────── c06_rice: 'rice' in the morning, 'ink' at 23:59
  TAREEKH.play('c06_rice',api => {
    const {frame,controls,data:d,part,fast} = api, page = frame.closest('.t-page'), dpr = DPR()
    const W = frame.clientWidth || 360, H = frame.clientHeight || 330, cv = canvas(W*dpr,H*dpr), g = cv.getContext('2d'); cv.className = 'c06-table'; frame.append(cv)
    const at = e => { const b = cv.getBoundingClientRect(); return [(e.clientX-b.x)/b.width*W,(e.clientY-b.y)/b.height*H] }
    const start = () => page?.classList.add('c06-on')
    let tickAt = 0; const tick = now => { if (now-tickAt > 125) { tickAt = now; api.sound('tick') } }
    return d.mode === 'ink' ? night() : morning()

    function morning() {
      const R = Math.min(W*.485,H*.485), cx = W/2, cy = H/2, L = R*.13, RIM = R*.915, brush = R*.165, rnd = seeded(41)
      // the tin on a cotton cloth, painted once
      const bg = canvas(W*dpr,H*dpr), b = bg.getContext('2d'); b.scale(dpr,dpr)
      { const c = b.createLinearGradient(0,0,W,H); c.addColorStop(0,'#c98a2c'); c.addColorStop(1,'#6e3f12'); b.fillStyle = c; b.fillRect(0,0,W,H)
        b.globalAlpha = .5; b.strokeStyle = '#8f1f16'; b.lineWidth = 3; for (let k=-3;k<H/26+3;k++) { b.beginPath(); for (let x=-10;x<W+20;x+=8) b.lineTo(x,k*30+9*Math.sin(x*.045+k)); b.stroke() }
        b.globalAlpha = .1; for (let i=0;i<W;i+=2) { b.fillStyle = i%4 ? '#fff' : '#000'; b.fillRect(i,0,1,H) } for (let i=0;i<H;i+=2) { b.fillStyle = i%4 ? '#fff' : '#000'; b.fillRect(0,i,W,1) } b.globalAlpha = 1
        b.save(); b.shadowColor = '#1a0a02d9'; b.shadowBlur = R*.16; b.shadowOffsetX = R*.05; b.shadowOffsetY = R*.08; b.fillStyle = '#777'; b.beginPath(); b.arc(cx,cy,R*.995,0,7); b.fill(); b.restore()
        const steel = (r,lo,hi,turn) => { const c = b.createConicGradient ? b.createConicGradient(turn,cx,cy) : b.createLinearGradient(cx-r,cy-r,cx+r,cy+r); for (let i=0;i<=16;i++) { const v = .5+.5*Math.sin(i/16*Math.PI*4+.6)*Math.cos(i/16*Math.PI*2); const q = Math.round(mix(lo,hi,v)); c.addColorStop(i/16,'rgb('+q+','+Math.round(q*.97)+','+Math.round(q*.91)+')') } b.fillStyle = c; b.beginPath(); b.arc(cx,cy,r,0,7); b.fill() }
        steel(R,96,250,.4); steel(R*.965,70,170,2.2); steel(R*.93,120,205,1.1)
        const s = b.createRadialGradient(cx+R*.12,cy+R*.16,R*.5,cx,cy,R*.95); s.addColorStop(0,'#0000'); s.addColorStop(.82,'#0002'); s.addColorStop(1,'#140a04c0'); b.fillStyle = s; b.beginPath(); b.arc(cx,cy,R*.93,0,7); b.fill()
        b.globalAlpha = .16; b.strokeStyle = '#fff'; b.lineWidth = .6; for (let i=0;i<34;i++) { b.beginPath(); const r = R*(.05+rnd()*.86), q = rnd()*6; b.arc(cx,cy,r,q,q+1+rnd()*2); b.stroke() } b.globalAlpha = 1 }
      const list = [], n = d.grains || 900
      for (let i=0;i<n;i++) { const r = RIM*.96*Math.pow(rnd(),.56), q = rnd()*Math.PI*2; list.push([cx+r*Math.cos(q),cy+r*Math.sin(q),rnd()*Math.PI]) }
      const keep = (i,x,y,vx,vy,la) => { const dx = x[i]-cx, dy = y[i]-cy, q = Math.hypot(dx,dy), m = RIM-la*.45; if (q > m) { x[i] = cx+dx/q*m; y[i] = cy+dy/q*m; const v = (vx[i]*dx+vy[i]*dy)/q; if (v > 0) { vx[i] -= dx/q*v*1.3; vy[i] -= dy/q*v*1.3 } } }
      const heap = Heap({L,list,keep}), ink = inks(d.name)
      // the one that matters lies still, lower left, under the others; and something that is not rice
      const gem = {x:cx-R*.42,y:cy+R*.44,a:-.5,seen:false,glint:0}, bug = {x:cx+R*.46,y:cy-R*.3,a:2.2,run:0,gone:false,seen:false}
      // nothing shows until a thumb has been there
      ;[[-.3,-.04,.5],[.26,.05,-1.05],[0,.02,-.35],[-.12,.1,.1]].forEach(([u,v,t],k) => heap.put(heap.N-1-k,gem.x+u*L,gem.y+v*L,gem.a+t)); [[-.1,0,.4],[.15,.05,-.6],[0,-.1,.05]].forEach(([u,v,t],k) => heap.put(heap.N-5-k,bug.x+u*L,bug.y+v*L,bug.a+t))
      const lens = {x:W*.5,y:H*.5,r:Math.min(W*.36,H*.4),in:0}, glassRest = {x:W*1.02,y:H*.2}
      let phase = part.found ? 'lens' : 'search', down = null, moved = 0, held = false, px = gem.x, py = gem.y, lastFast = 0, zoom = part.found ? 1 : 0, rot = part.rot ?? 2.5, spin = 0, turn = 0, still = 0, done = false, dirty = true, shown = null, prev = 0, slow = 0
      const read = new Set(part.read || []), clear = d.name.split('').map((_,i) => read.has(i) ? 1 : 0), G = canvas(fast ? 120 : 250,fast ? 120 : 250), gg = G.getContext('2d'); let im = gg.createImageData(G.width,G.height)
      const row = el('div','c06-name'), marks = [...d.name].map(ch => { const s = el('span',null,ch); row.append(s); return s }); frame.append(row)
      const tools = el('div','c06-turn'); tools.append(api.button('t-tool','‹',() => nudge(-1),'left'),api.button('t-tool','›',() => nudge(1),'right')); controls.append(tools)
      const letters = () => { marks.forEach((m,i) => m.classList.toggle('on',read.has(i))); row.classList.toggle('show',phase !== 'search'); tools.hidden = phase !== 'lens' }
      const free = () => { let k = 0; const c = Math.cos(gem.a)*L*.4, s = Math.sin(gem.a)*L*.4; for (let i=-2;i<3;i++) if (!heap.covers(gem.x+c*i/2,gem.y+s*i/2)) k++; return k/5 }
      const take = () => { if (phase !== 'search') return; phase = 'carry'; held = !!down; start(); api.sound('note'); api.buzz(18); api.say(d.say.found); api.save({found:true}); letters(); dirty = true }
      const snap = () => { if (phase !== 'carry') return; phase = 'lens'; held = false; api.sound('latch'); api.buzz(14); api.say(d.say.lens); shown = null; letters() }
      const nudge = k => { if (phase === 'lens') { spin = 0; still = 0; rot = Math.round(rot)+k; api.sound('tick') } }
      const got = k => { if (read.has(k) || done) return; read.add(k); api.save({read:[...read],rot}); api.sound('click'); api.buzz(12); letters(); if (read.size === d.name.length) finish() }
      const finish = () => { done = true; tools.hidden = true; api.say(null); phase = 'name'; const go = () => { api.sound('bell'); row.classList.add('whole'); api.later(() => api.win(),1100) }; if (fast) { turn = 1; go() } else name0 = performance.now(), named = go }
      let name0 = 0, named = null
      cv.onpointerdown = e => { cv.setPointerCapture?.(e.pointerId); const [x,y] = at(e); down = [x,y]; moved = 0
        if (phase === 'search' && free() >= .4 && Math.hypot(x-gem.x,y-gem.y) < 24) { px = x; py = y; return take() }
        if (phase === 'carry') { if (Math.hypot(x-lens.x,y-lens.y) < lens.r && Math.hypot(x-px,y-py) > 40) return snap(); held = true; px = x; py = y }
        if (phase === 'lens') spin = 0 }
      cv.onpointermove = e => { if (!down) return; const [x,y] = at(e), dx = x-down[0], dy = y-down[1], l = Math.hypot(dx,dy); moved += l
        if (phase === 'search') { if (moved < 6) return; start(); if (heap.push(down[0],down[1],x,y,brush)) tick(e.timeStamp); if (l > R*.2 && e.timeStamp-lastFast > 4000) { lastFast = e.timeStamp; api.say(d.say.fast) } if (!bug.gone && Math.hypot(x-bug.x,y-bug.y) < brush*1.5) bug.run = 26; dirty = true }
        else if (phase === 'carry' && held) { px = x; py = y; if (Math.hypot(px-lens.x,py-34-lens.y) < lens.r*.75 && lens.in > .8) snap() }
        else if (phase === 'lens') { spin = -dx/46; rot += spin; still = 0 }
        down = [x,y] }
      cv.onpointerup = cv.onpointercancel = e => { if (!down) return; const [x,y] = at(e); down = null; held = false
        if (phase === 'search' && moved < 6) { if (!bug.gone && Math.hypot(x-bug.x,y-bug.y) < 24 && bug.seen) { bug.run = 90; api.say(d.say.bug); api.secret('bug'); api.buzz(20); dirty = true } else if (free() >= .4 && Math.hypot(x-gem.x,y-gem.y) < 24) { px = x; py = y; take() } else if (free() > 0 && Math.hypot(x-gem.x,y-gem.y) < 26) { for (let k=0;k<4;k++) heap.push(gem.x,gem.y,gem.x+.1,gem.y,L*.75); dirty = true } else if (heap.covers(x,y)) api.say(d.say.plain) } }
      const loop = now => {
        const dt = clamp((now-prev)/16.7,.4,2.4); if (prev && now-prev > 26) slow++; prev = now
        if (phase === 'search') {
          if (heap.step(dt)) dirty = true
          bug.seen = !heap.covers(bug.x,bug.y)
          if (bug.run > 0 && !bug.gone) { bug.run -= dt; bug.a += Math.sin(now/90)*.05; bug.x += Math.cos(bug.a)*1.5*dt; bug.y += Math.sin(bug.a)*1.5*dt; if (Math.hypot(bug.x-cx,bug.y-cy) > RIM*.96) { if (bug.run > 26) bug.gone = true; bug.a += 2.4 } dirty = true }
          const f = free(); if (f >= .4 && !gem.seen) { gem.seen = true; gem.glint = 1; api.sound('note'); api.buzz(10) } if (gem.glint > 0) { gem.glint -= .02*dt; dirty = true }
          if (gem.seen && !dirty && Math.sin(now/500) > .97) { gem.glint = .7; dirty = true }
        } else { zoom = Math.min(1,zoom+dt/24); lens.in = Math.min(1,lens.in+dt/26); dirty = true }
        if (phase === 'lens') { if (!down) { const k = Math.round(rot); rot += spin; spin *= Math.pow(.9,dt); if (Math.abs(spin) < .02) rot += (k-rot)*.16*dt } const k = Math.round(rot), i = ((k%6)+6)%6; if (Math.abs(rot-k) < .2) { still += dt*16.7; if (still > 180 && !read.has(i)) got(i) } else still = 0 }
        if (phase === 'name' && name0) { const t = clamp((now-name0)/1500); turn = ease(t); rot += (1-t)*.09*dt; if (t >= 1 && named) { const f = named; named = null; f() } }
        clear.forEach((v,i) => { const to = read.has(i) ? 1 : 0; if (v !== to) clear[i] = v+Math.sign(to-v)*Math.min(.06*dt,Math.abs(to-v)) })
        if (dirty || !shown) { dirty = false; paint(now) }
      }
      function paint(now) {
        g.setTransform(1,0,0,1,0,0); g.imageSmoothingEnabled = true
        const z = 1+.22*ease(zoom); g.save(); if (z > 1) { g.translate(cv.width/2,cv.height/2); g.scale(z,z); g.translate(-cv.width/2,-cv.height/2) }
        g.drawImage(bg,0,0)
        g.save(); g.scale(dpr,dpr); if (phase === 'search') special(gem.x,gem.y,1,gem.a); if (!bug.gone) insect(now); g.restore()
        heap.draw(g)
        if (gem.glint > 0 && phase === 'search') { g.save(); g.scale(dpr,dpr); g.globalCompositeOperation = 'lighter'; const c = g.createRadialGradient(gem.x,gem.y,0,gem.x,gem.y,L*1.5); c.addColorStop(0,'rgba(255,226,150,'+.75*gem.glint+')'); c.addColorStop(1,'#0000'); g.fillStyle = c; g.fillRect(gem.x-L*2,gem.y-L*2,L*4,L*4); g.restore() }
        g.restore(); g.save(); g.scale(dpr,dpr)
        const li = g.createLinearGradient(0,0,W,H); li.addColorStop(0,'#ffe2a02e'); li.addColorStop(.6,'#0000'); li.addColorStop(1,'#1a08004d'); g.fillStyle = li; g.fillRect(0,0,W,H)
        if (zoom) { g.fillStyle = 'rgba(12,7,4,'+.62*zoom+')'; g.fillRect(0,0,W,H) }
        const q = ease(lens.in), gx = mix(glassRest.x,lens.x,q), gy = mix(glassRest.y,lens.y,q), gr = mix(R*.36,lens.r,q)
        if (phase === 'lens' || phase === 'name') { grain(im,ink,{rot,turn,sharp:clear}); gg.putImageData(im,0,0); shown = true; g.save(); g.beginPath(); g.arc(gx,gy,gr,0,7); g.clip(); g.drawImage(G,gx-gr,gy-gr,gr*2,gr*2); g.restore() }
        else if (phase === 'carry') { g.save(); g.beginPath(); g.arc(gx,gy,gr,0,7); g.clip(); g.fillStyle = '#ffe9c420'; g.fillRect(0,0,W,H); g.restore(); shown = true }
        else shown = true
        shine(g,gx,gy,gr); glasses(g,gx,gy,gr)
        if (phase === 'carry') { const k = 1+zoom*1.5; special(px,held ? py-34 : py,k,-.5+Math.sin(now/400)*.08) }
        g.restore()
      }
      function special(x,y,k,an) { g.save(); g.translate(x,y); g.rotate(an); const a = L*.52*k, b = L*.19*k; g.fillStyle = '#1a0a0480'; g.beginPath(); g.ellipse(L*.07*k,L*.13*k,a,b,0,0,7); g.fill(); const c = g.createLinearGradient(0,-b,0,b); c.addColorStop(0,'#fffaf0'); c.addColorStop(.55,'#f1e4c6'); c.addColorStop(1,'#b59a6b'); g.fillStyle = c; g.beginPath(); g.ellipse(0,0,a,b,0,0,7); g.fill(); g.strokeStyle = '#15110f'; g.lineCap = 'round'; g.lineWidth = Math.max(.9,L*.045)*k; for (let i=0;i<6;i++) { const u = (i-2.5)*a*.29, v = b*(.42+.12*(i%2)); g.beginPath(); g.moveTo(u-(i%3-1)*k*.6,-v); g.lineTo(u+(i%2 ? .8 : -.6)*k,v*.8); g.stroke() } g.restore() }
      function insect(now) { g.save(); g.translate(bug.x,bug.y); g.rotate(bug.a); const w = bug.run > 0 ? Math.sin(now/28)*.5 : 0; g.strokeStyle = '#24120a'; g.lineWidth = 1.1; for (let s=-1;s<2;s+=2) for (let i=-1;i<2;i++) { g.beginPath(); g.moveTo(i*3,0); g.lineTo(i*4+w*2*s,s*L*.3); g.stroke() } g.fillStyle = '#5b2a12'; g.beginPath(); g.ellipse(0,0,L*.34,L*.17,0,0,7); g.fill(); g.fillStyle = '#37180a'; g.beginPath(); g.ellipse(L*.33,0,L*.13,L*.1,0,0,7); g.fill(); g.strokeStyle = '#d99a5a88'; g.beginPath(); g.moveTo(-L*.3,0); g.lineTo(L*.2,0); g.stroke(); g.restore() }
      letters(); if (part.found) start(); api.raf(loop)
      return {solve() { take(); zoom = lens.in = 1; snap(); for (let i=0;i<d.name.length;i++) { rot = i; got(i) } },stop() { page?.classList.remove('c06-on') }}
    }

    function night() {
      const wide = W > H*1.35, fs = Math.min(W*(wide ? .034 : .05),H*.062), cw = fs*.6, lh = fs*1.62, L = Math.min(W,H)*.063, brush = Math.min(W,H)*.08, sw = cw*9.5, sh = fs*2.05
      const seen = new Set(part.done || []); let p = Math.min(part.page || 0,d.pages.length-1), sheet, strip, heap, scroll = 0, slide = 0, old = null, down = null, idle = 0, open = false, busy = false, prev = 0, dirty = true, lensIn = 0, lensTo = 0, dim = 0, foldUp = 0, inkOn = false, pressed = 0, ended = false, quick = false
      const wait = (fn,ms) => quick ? setTimeout(() => { if (frame.isConnected) fn() },30) : api.later(fn,ms)
      const dots = el('div','c06-dots'); d.pages.forEach(() => dots.append(el('i'))); frame.append(dots)
      const ink = stamp(Math.min(W*.3,H*.34),'#3f74ff'), seal = el('button','c06-seal'); seal.type = 'button'; seal.setAttribute('aria-label',api.t(['Neeli mohar','The blue stamp'])); seal.append(ink); seal.hidden = true; seal.onclick = () => finish(); frame.append(seal)
      const wrap = (text,x0,max) => { const rows = [[]]; let x = 0; for (const w of text.split(/(?<=\s)/)) { const isGap = w.includes('#'), n = isGap ? sw+(w.length-1)*cw : w.length*cw; if (x+n-cw > max && x > 0) { rows.push([]); x = 0 } rows.at(-1).push({w,x:x0+x,gap:isGap}); x += n } return rows }
      function make(i) {
        const q = d.pages[i], last = i === d.pages.length-1, tall = last ? H*1.62 : H, c = canvas(W*dpr,tall*dpr), k = c.getContext('2d'), R = seeded(90+i*7); k.scale(dpr,dpr); let hole = null
        k.fillStyle = '#0b0c10'; k.fillRect(0,0,W,tall); k.save(); k.translate(W/2,H/2); k.rotate((i === 1 ? 1.2 : -1.6)*Math.PI/180); k.translate(-W/2,-H/2)
        const m = W*.035, bot = tall-H*.05, pg = k.createLinearGradient(0,0,W,tall); pg.addColorStop(0,'#cfc8b4'); pg.addColorStop(.5,'#b9b19b'); pg.addColorStop(1,'#8f8772'); k.shadowColor = '#000'; k.shadowBlur = 18; k.fillStyle = pg; k.fillRect(m,H*.03,W-m*2,bot-H*.03); k.shadowBlur = 0
        k.globalAlpha = .05; for (let j=0;j<900;j++) { k.fillStyle = R() > .5 ? '#fff' : '#3a2a10'; k.fillRect(m+R()*(W-2*m),H*.03+R()*(bot-H*.03),1+R()*9,.7) } k.globalAlpha = 1
        k.strokeStyle = '#a5402f66'; k.lineWidth = 1; k.beginPath(); k.moveTo(m+fs*1.5,H*.03); k.lineTo(m+fs*1.5,bot); k.stroke()
        k.fillStyle = '#23211f'; k.font = fs+'px Mono,monospace'; k.textBaseline = 'middle'; k.textAlign = 'right'; k.fillText(q.no,W-m-fs,H*.03+fs*1.6); k.textAlign = 'left'
        k.globalAlpha = .28; for (let j=0;j<2;j++) k.fillRect(m+fs*2.2,H*.03+fs*(1.2+j*.7),W*(.42-.12*j),1.5); k.globalAlpha = 1
        let y = H*.03+fs*(wide ? 3.6 : 4.3); const x0 = m+fs*2.3, max = W-m-fs-x0
        for (const pair of q.lines) { for (const r of wrap(api.t(pair),x0,max)) { const g2 = r.find(z => z.gap); if (g2) y += fs*.34
            for (const z of r) { if (!z.gap) { for (let c2=0;c2<z.w.length;c2++) { k.globalAlpha = .72+.28*R(); k.fillText(z.w[c2],z.x+c2*cw,y+(R()-.5)*.9) } } else { const pre = z.w.indexOf('#'); if (pre) k.fillText(z.w.slice(0,pre),z.x,y); hole = {x:z.x+pre*cw+cw*.2,y:y-sh/2,w:sw-cw*.4,h:sh}; k.fillText(z.w.slice(pre+1),z.x+pre*cw+sw,y) } } k.globalAlpha = 1; y += lh+(g2 ? fs*.36 : 0) } y += fs*.55 }
        // the page goes on: more questions, too far down to read
        k.globalAlpha = .3; for (let yy = y+fs*.4; yy < (last ? tall-H*.52 : bot-fs*1.4); yy += lh*.8) { let x = x0; const e = x0+max*(.45+.55*R()); while (x < e) { const w = cw*(2+Math.floor(R()*7)); k.fillRect(x,yy,w,fs*.2); x += w+cw } } k.globalAlpha = 1
        if (last) { k.fillStyle = '#23211f'; k.fillText(api.t(d.foot),x0,tall-H*.36) }
        if (q.fold) { const z = W*.17; k.fillStyle = '#0b0c10'; k.beginPath(); k.moveTo(W-m+2,bot+2); k.lineTo(W-m-z,bot+2); k.lineTo(W-m+2,bot-z); k.fill() }
        // cut out, not blacked out: clean edges, the thickness of paper, and nothing behind it
        { const {x,y:hy,w,h} = hole; k.fillStyle = '#030303'; k.fillRect(x,hy,w,h); const s = k.createLinearGradient(0,hy,0,hy+h*.35); s.addColorStop(0,'#000'); s.addColorStop(1,'#0000'); k.fillStyle = s; k.fillRect(x,hy,w,h); k.strokeStyle = '#f7efd9'; k.lineWidth = 1.3; k.beginPath(); k.moveTo(x,hy+h); k.lineTo(x+w,hy+h); k.lineTo(x+w,hy); k.stroke(); k.strokeStyle = '#4d462f'; k.lineWidth = 1; k.beginPath(); k.moveTo(x-3,hy); k.lineTo(x+w+4,hy); k.moveTo(x,hy-4); k.lineTo(x,hy+h+3); k.stroke() }
        k.restore()
        const fl = k.createRadialGradient(W*.86,H*.1,0,W*.86,H*.1,W*.62); fl.addColorStop(0,'#fff8e08c'); fl.addColorStop(.25,'#fff3d02e'); fl.addColorStop(1,'#fff0'); k.fillStyle = fl; k.fillRect(0,0,W,tall)
        const v = k.createRadialGradient(W/2,H/2,H*.35,W/2,H/2,Math.max(W,H)*.75); v.addColorStop(0,'#0000'); v.addColorStop(1,'#00000099'); k.fillStyle = v; k.fillRect(0,0,W,tall)
        return {c,hole,tall}
      }
      function lay(i) {
        sheet = make(i); strip = sheet.hole; open = seen.has(i); const rnd = seeded(300+i*11), n = Math.round(strip.w*strip.h/(L*L*.34)*3.3), list = []; for (let k=0;k<n;k++) list.push([strip.x+rnd()*strip.w,strip.y+rnd()*strip.h,(rnd()-.5)*1.5+(rnd() > .85 ? 1.4 : 0)])
        const s = strip, keep = (k,x,y,vx,vy) => { x[k] = clamp(x[k],open || down ? 8 : s.x-L*.1,open || down ? W-8 : s.x+s.w+L*.1); y[k] = clamp(y[k],open || down ? 8 : s.y-L*.1,open || down ? H-8 : s.y+s.h+L*.1) }
        heap = Heap({L,dark:true,list,keep}); [...dots.children].forEach((x,k) => { x.classList.toggle('on',k === p); x.classList.toggle('was',seen.has(k)) }); dirty = true
      }
      const gapShown = () => { let k = 0; for (let i=0;i<14;i++) for (let j=0;j<4;j++) if (!heap.covers(strip.x+(i+.5)/14*strip.w,strip.y+(j+.5)/4*strip.h)) k++; return k/56 }
      const opened = () => {
        if (open || busy) return; open = true; busy = true; seen.add(p); heap.back(0); api.buzz(16); api.save({page:p,done:[...seen]}); [...dots.children][p].classList.add('was')
        if (p < d.pages.length-1) {  wait(() => { api.sound('whoosh'); old = {c:sheet.c}; slide = fast || quick ? 0 : 1; p++; api.save({page:p}); lay(p); busy = false },p ? 1100 : 2100) }
        else { api.say(null); wait(() => { lensTo = 1; api.sound('breath') },500); wait(() => { lensTo = 0 },3400); wait(foot,4100) }
      }
      const foot = () => { api.say(d.say.last); inkOn = true; if (!fast && !quick) wait(() => finish(),9000); if (fast || quick) { scroll = 1; seal.hidden = false; dirty = true } }
      const finish = () => { if (ended) return; ended = true; seal.classList.add('beat'); api.sound('heart'); api.buzz(30); wait(() => api.win(),900) }
      const rub = (x0,y0,x1,y1) => { if (busy && !open) return; start(); if (heap.push(x0,y0,x1,y1,brush)) { tick(performance.now()); dirty = true } if (!open && gapShown() >= .6) opened() }
      cv.onpointerdown = e => { cv.setPointerCapture?.(e.pointerId); down = at(e); pressed = performance.now(); heap.back(0); const m = W*.2; if (d.pages[p].fold && down[0] > W-m && down[1] > H-m) { foldUp = 1; api.sound('paper'); dirty = true } }
      cv.onpointermove = e => { if (!down || scroll) return; const q = at(e); if (Math.hypot(q[0]-down[0],q[1]-down[1]) < 2) return; rub(down[0],down[1],q[0],q[1]); down = q; pressed = performance.now() }
      cv.onpointerup = cv.onpointercancel = () => { down = null; idle = performance.now() }
      const loop = now => {
        const dt = clamp((now-prev)/16.7,.4,2.4); prev = now
        if (heap.step(dt)) dirty = true
        if (down && !open && strip && now-pressed > 500 && down[0] > strip.x-20 && down[0] < strip.x+strip.w+20 && down[1] > strip.y-24 && down[1] < strip.y+strip.h+24) { const t = now/90, r = brush*.9*((now-pressed)/800); rub(down[0]-Math.cos(t)*r,down[1],down[0]+Math.cos(t)*r*1.5,down[1]+Math.sin(t)*4) }
        if (!down && !open && idle && now-idle > 900) { idle = 0; heap.back(1.5) }
        if (slide > 0) { slide = Math.max(0,slide-dt/22); dirty = true } if (foldUp > 0) { foldUp = Math.max(0,foldUp-dt/26); dirty = true }
        if (lensIn !== lensTo) { lensIn += Math.sign(lensTo-lensIn)*Math.min(dt/34,Math.abs(lensTo-lensIn)); dirty = true } else if (lensIn) dirty = true
        if (inkOn && scroll < 1) { scroll = Math.min(1,scroll+dt/80); dirty = true; if (scroll >= 1) { seal.hidden = false; api.sound('breath') } } if (inkOn || lensTo) { const to = inkOn ? .62 : .45; if (dim < to) { dim = Math.min(to,dim+dt/70); dirty = true } }
        if (dirty) { dirty = false; paint(now) }
      }
      function paint(now) {
        g.setTransform(1,0,0,1,0,0); g.fillStyle = '#07080b'; g.fillRect(0,0,cv.width,cv.height); const s = ease(slide), sc = ease(scroll)*(sheet.tall-H)*dpr
        g.save(); g.translate(s*cv.width,-sc); g.drawImage(sheet.c,0,0); heap.draw(g)
        if (d.pages[p].fold) { g.scale(dpr,dpr); const z = W*.17, m = W*.035, b = H*.95, k = 1-.2*Math.sin(foldUp*Math.PI); g.save(); g.translate(W/2,H/2); g.rotate(1.2*Math.PI/180); g.translate(-W/2,-H/2); g.shadowColor = '#000b'; g.shadowBlur = 9; const c = g.createLinearGradient(W-m-z,b-z,W-m,b); c.addColorStop(0,'#9d957f'); c.addColorStop(1,'#d9d2bd'); g.fillStyle = c; g.beginPath(); g.moveTo(W-m-z,b); g.lineTo(W-m,b-z); g.lineTo(W-m-z*.94*k,b-z*.94*k); g.fill(); g.restore() }
        g.restore(); if (s > 0 && old) g.drawImage(old.c,(s-1)*cv.width,0); else old = null
        g.save(); g.scale(dpr,dpr); if (dim) { g.fillStyle = 'rgba(3,4,8,'+dim+')'; g.fillRect(0,0,W,H) }
        // the morning's glasses come back, and there is nothing in them
        if (lensIn > 0) { const q = ease(lensIn), r = Math.min(W,H)*.3, tx = clamp(strip.x+strip.w/2,r*1.1,W-r*1.1), ty = clamp(strip.y+strip.h/2,r*1.12,H-r*1.12), x = mix(W*1.6,tx,q), y = mix(H*.1,ty,q)
          g.save(); g.beginPath(); g.arc(x,y,r,0,7); g.clip(); g.fillStyle = '#020203'; g.fillRect(x-r,y-r,r*2,r*2)
          const ed = (yy,sg) => { const c = g.createLinearGradient(0,yy,0,yy+sg*r*.3); c.addColorStop(0,'#cfc6aa'); c.addColorStop(.6,'#8d846c'); c.addColorStop(1,'#1a1712'); g.fillStyle = c; g.beginPath(); g.moveTo(x-r,yy-sg*r); g.lineTo(x-r,yy); for (let i=0;i<=30;i++) g.lineTo(x-r+i/30*r*2,yy+Math.sin(i*2.7)*1.6+Math.sin(i*7.1)*1.1); g.lineTo(x+r,yy-sg*r); g.fill() }; ed(y-r*.74,1); ed(y+r*.76,-1)
          const v = g.createRadialGradient(x,y,r*.2,x,y,r); v.addColorStop(0,'#0000'); v.addColorStop(1,'#000b'); g.fillStyle = v; g.fillRect(x-r,y-r,r*2,r*2); g.restore(); shine(g,x,y,r); glasses(g,x,y,r) }
        g.restore()
      }
      lay(p); if (open && p === d.pages.length-1) foot(); else if (open) { open = false; seen.delete(p) }
      document.fonts?.load(fs+'px Mono').then(() => { if (cv.isConnected && !open) lay(p) }).catch(() => {})
      api.raf(loop)
      return {solve() { quick = true; const go = () => { if (ended) return; if (!seal.hidden) return finish(); if (!busy && !open) { const y = strip.y+strip.h/2; for (let k=0;k<10 && !open;k++) rub(strip.x-6,y+(k%2 ? 5 : -5),strip.x+strip.w+6,y+(k%2 ? -5 : 5)); if (!open) opened() } setTimeout(go,60) }; go() },stop() { page?.classList.remove('c06-on') }}
    }
  })

  // ───────────────────────── c06_dance: the beat comes up through the floor. Nobody is in the picture: only two shadows, the boards, the light and the dust.
  // outlines of two heads in profile, looking right
  const HEADS = {her:[[250,183],[285,197],[318,230],[335,255],[345,281],[349,300],[362,324],[351,333],[352,345],[350,358],[345,376],[326,380],[300,378],[284,388],[273,404],[270,470],[196,470],[190,380],[188,352],[166,350],[149,328],[143,297],[158,270],[180,240],[204,206]],
    him:[[246,166],[272,158],[300,160],[322,166],[342,184],[356,206],[350,230],[345,252],[350,282],[364,307],[352,316],[353,330],[349,342],[353,360],[342,384],[318,394],[296,402],[286,430],[284,480],[186,480],[190,400],[172,384],[156,356],[158,336],[144,314],[150,290],[140,264],[152,238],[156,212],[176,196],[190,176],[216,174]]}
  TAREEKH.play('c06_dance',api => {
    const {frame,controls,data:d,fast,part} = api, page = frame.closest('.t-page'), dpr = DPR(), W = frame.clientWidth || 360, H = frame.clientHeight || 330, cv = canvas(W*dpr,H*dpr), g = cv.getContext('2d'); cv.className = 'c06-table'; frame.append(cv)
    // the lamp stands behind them, so the shadows fall towards the player: feet at the top edge, heads at the bottom
    const beat = 60000/(d.bpm || 92), TALL = H*1.0/1.78, U = Math.min(TALL*.86,W*.42), YF = -H*.035, GAP = U*.93, HX = W/2+GAP/2, MX0 = W/2-GAP/2, GX = U*.17, RY = H*.15, MX = W/2, MY = YF+1.33*TALL
    const wide = y => .86+.34*clamp(y/H)
    const foot = () => ({x:0,lift:0,tx:0,glow:0}), her = [foot(),foot()], him = [foot(),foot()], kick = []
    const S = {her:{up:0,hop:0,bow:0,lean:0,off:0,flail:0,sway:0},him:{up:0,hop:0,bow:0,lean:0,off:0,flail:0,sway:0}}
    // four steps in shoes, six barefoot, three alone, one clap
    const plan = [1,0,1,0].map((s,i) => ({r:1,s,crash:i === 2})).concat([1,0,1,0,1,0].map(s => ({r:2,s})),[1,0,1].map((s,i) => ({r:3,s,first:!i})),[{r:3,clap:true}])
    let i = part.i || 0, due = 0, step = beat*2, state = 'intro', warm = plan[i].r > 1 ? .5 : .2, late = 0, slowed = 0, lastLate = 0, lastEarly = -9e9, right = 0, quick = false, t0 = 0, now = 0, lastBeat = -1, bursts = [], dust = [], prev = 0, meet = 0, begun = false, over = false
    const wait = (fn,ms) => quick ? setTimeout(() => { if (frame.isConnected) fn() },12) : api.later(fn,ms)
    const floor = TK.photo('c06_farsh'), SH = canvas(W/1.5,H/1.5), sg = SH.getContext('2d'), FAR = canvas(W/3.4,H/3.4), fg = FAR.getContext('2d')
    const motes = Array.from({length:34},(_,k) => { const R = seeded(k*31+7); return {x:R()*W,y:R()*H,z:.3+R()*.7,s:R()*9} })
    // pads
    const SOLE = 'M12 2c5 0 7 5 6 11-1 5-2 7-1 11 1 5-1 9-5 9s-6-4-5-9c0-4-2-6-3-11C3 6 7 2 12 2z', pad = el('div','k-two c06-pads'), keys = [['Baaya pair','Left foot'],['Seedha pair','Right foot']].map((n,s) => { const b = el('button','c06-pad'); b.type = 'button'; const v = document.createElementNS('http://www.w3.org/2000/svg','svg'), q = document.createElementNS(v.namespaceURI,'path'); v.setAttribute('viewBox','0 0 24 36'); q.setAttribute('d',SOLE); if (!s) q.setAttribute('transform','translate(24 0) scale(-1 1)'); v.append(q); b.append(el('i'),v,el('span',null,api.t(n))); b.onpointerdown = e => { e.preventDefault(); tap(s) }; b.onclick = e => { if (!e.detail) tap(s) }; pad.append(b); return b }); controls.append(pad)
    cv.onpointerdown = e => { const b = cv.getBoundingClientRect(); tap(e.clientX-b.x < b.width*(cur()?.clap ? .5 : HX/W) ? 0 : 1) }
    const keydown = e => { if (e.repeat || document.querySelector('.t-sheet[open]')) return; if (e.key === 'ArrowLeft') tap(0); if (e.key === 'ArrowRight') tap(1) }; addEventListener('keydown',keydown)
    const cur = () => plan[i], say = k => { if (d.say[k]) api.say(d.say[k]) }
    const burst = (x,y,c,n = 14) => { bursts.push({x,y,t:now,c}); for (let k=0;k<n;k++) { const q = Math.random()*6.28, v = .6+Math.random()*2.2; dust.push({x,y,vx:Math.cos(q)*v,vy:Math.sin(q)*v*.45-.5,t:0}) } }
    const place = (f,his,s) => [(his ? MX0 : HX)+(s ? GX : -GX)+f.x*.5,RY]
    // a foot goes somewhere, both people sway
    const move = (s,ok) => { const dir = s ? 1 : -1, out = ok ? dir*U*.11*(i%4 < 2 ? 1 : -.5) : 0; for (const [f,his] of [[her[s],0],[him[s],1]]) { if (his && cur()?.r === 3) continue; f.tx = out; f.lift = 1; f.glow = ok ? 1 : 0 } S.her.lean = S.him.lean = dir; S.her.sway = S.him.sway = dir; S.her.bow = S.him.bow = 1 }
    const toBeat = ms => { const n = Math.ceil((now+ms-t0)/beat); due = t0+n*beat }
    const go = ms => { state = 'step'; toBeat(ms); keys.forEach((b,s) => b.classList.toggle('want',!!cur().clap || cur().s === s)) }
    function advance() { i++; api.save({i:plan.findIndex(x => x.r === cur().r)}); const a = plan[i-1], b = cur(); keys.forEach(k => k.classList.remove('want'))
      if (a.r === 1 && b.r === 2) { state = 'rest'; wait(() => { say('shoes'); api.sound('whoosh'); [0,1,2,3].forEach(k => kick.push({x:(k > 1 ? MX0 : HX)+(k%2 ? GX : -GX),y:RY,vx:k === 2 ? 1.5 : (k%2 ? 5 : -5.5)+Math.random(),vy:k === 2 ? 2.6 : 2.2+k*.7,r:k,vr:k%2 ? .13 : -.15,z:1,vz:k === 2 ? .045 : .01,t:0})); warm = .5; wait(() => go(500),1500) },700); return }
      if (a.r === 2 && b.r === 3) { state = 'rest'; wait(() => { say('turn'); wait(() => { S.him.off = .01; api.sound('whoosh'); S.her.up = .01; wait(() => go(500),1300) },1100) },500); return }
      if (b.clap) { state = 'rest'; S.him.off = -1; wait(() => go(300),900); return }
      due += step; state = 'step'; if (due < now+beat) toBeat(step*.8); keys.forEach((k,s) => k.classList.toggle('want',b.s === s)) }
    function tap(s,sure) {
      page?.classList.add('c06-on'); if (over) return; const c = cur(), key = keys[s]; key.classList.remove('hit'); void key.offsetWidth; key.classList.add('hit')
      if (state !== 'step') { her[s].lift = Math.max(her[s].lift,.6); api.sound('step'); return }
      const off = now-due, win = c.clap ? 450 : 320+slowed*90
      if (c.clap) { if (sure || Math.abs(off) <= win) return clap(); S.her.flail = .5; return }
      if (s !== c.s && !sure && off > -step*.62) { begun = true; right = 0; bump(s); api.miss(d.say.wrong || d.say.late); lateStep(true); return }
      if (!sure && Math.abs(off) > win) { her[s].lift = Math.max(her[s].lift,.6); api.sound('step'); if (off < -win && off > -step*.5) { key.classList.add('early'); api.later(() => key.classList.remove('early'),260); if (now-lastEarly > 3500) { lastEarly = now; say('early') } } return }
      begun = true; late = 0
      if (c.crash) { state = 'rest'; move(s,true); him[1].tx = GAP*.62; him[1].lift = 1.6; S.him.lean = 2.6; wait(() => { api.sound('slam'); api.buzz([30,20,60]); api.shake(); S.her.hop = 1; S.him.flail = 1; const [x,y] = place(her[0],0,0); burst(x,y,'255,120,80',10); say('crash') },260); wait(() => { him[1].tx = 0; him[1].lift = 1; S.her.hop = 0; advance() },beat*4); keys.forEach(k => k.classList.remove('want')); return }
      right++; warm = Math.min(1,warm+.07); move(s,true); const [x,y] = place(her[s],0,s); burst(x,y,c.r > 1 ? '255,214,140' : '255,236,200'); api.sound('step'); api.buzz([16,20,10]); if (c.r === 2 && right === 3) say('good'); if (c.first) say('alone'); advance()
    }
    const bump = s => { her[s].lift = him[1].lift = 1; her[s].tx = -U*.1; him[1].tx = U*.3; S.him.flail = S.her.flail = 1; S.him.lean = 1.6; api.shake(); api.later(() => { her[s].tx = him[1].tx = 0 },260) }
    function lateStep() { late++; warm = Math.max(.2,warm-.05); if (late >= 3 && slowed < 2) { slowed++; late = 0; step *= 1.15 } due += step; while (due < now+step*.55) due += beat; state = 'step' }
    function clap() { state = 'clap'; over = true; keys.forEach(k => k.classList.remove('want')); meet = 1; warm = 1; S.her.up = S.him.up = 1; wait(() => { api.sound('clap'); api.buzz([20,30,40]); burst(MX,MY,'255,232,170',46); say('clap'); const f = () => api.win(); if (quick || fast) setTimeout(f,30); else setTimeout(() => frame.isConnected && f(),1300) },150) }
    // ---- one shadow. f: towards the partner, h: up the body. Both in units of the body.
    const round = (c,p) => { const n = p.length, m = (a,b) => [(a[0]+b[0])/2,(a[1]+b[1])/2]; c.beginPath(); let q = m(p[n-1],p[0]); c.moveTo(q[0],q[1]); for (let k=0;k<n;k++) { q = m(p[k],p[(k+1)%n]); c.quadraticCurveTo(p[k][0],p[k][1],q[0],q[1]) } c.closePath(); c.fill() }
    function figure(o,his) {
      const off = his ? o.off : 0; if (off >= 1) return
      const k = sg.canvas.width/W, spin = off ? Math.cos(Math.min(1,Math.abs(off)*1.3)*Math.PI) : 1, dir = (his ? 1 : -1)*(Math.abs(spin) < .16 ? .16 : spin), X = (his ? MX0 : HX)+o.lean*U*.045-Math.abs(off)*W*.46, L = o.lean*.03*(his ? 1 : -1), fs = his ? him : her
      sg.save(); sg.globalAlpha = 1-Math.pow(Math.abs(off),3); sg.setTransform(dir*U*k,0,o.lean*U*.025*k,TALL*k,X*k,YF*k); sg.lineCap = sg.lineJoin = 'round'
      const limb = (w,...p) => { sg.lineWidth = w; sg.beginPath(); p.forEach((q,j) => sg[j ? 'lineTo' : 'moveTo'](q[0],q[1])); sg.stroke() }, hop = o.hop ? Math.abs(Math.sin(now/95))*.08 : 0, bow = o.bow*.018, sw = (o.sway*.05+.012*Math.sin(now/420+(his ? 2 : 0)))*(his ? 1 : -1)
      // legs: side 0 is the left of the screen
      fs.forEach((q,s) => { const out = (s ? 1 : -1)*(his ? 1 : -1), f = out*.115+q.x/U*(his ? 1 : -1), up = Math.min(1.2,q.lift)*.15+hop, knee = out*.10+(f-out*.115)*.6+(q.lift > .2 ? .05*q.lift : 0); limb(his ? .125 : .10,[L+out*.055,.86],[knee,.44+up*.8]); limb(his ? .10 : .078,[knee,.46+up*.8],[f,.05+up]); limb(his ? .075 : .058,[knee,.3+up],[f,.0+up]); limb(.06,[f,.02+up],[f+.085,-.01+up]) })
      const M = (f,h) => [f+L*(h > .9 ? 1.6 : 1),h+hop-bow*(h > 1.1 ? 1 : 0)]
      if (his) round(sg,[M(.13,1.44),M(.185,1.27),M(.135,1.02),M(.15+sw*.6,.80),M(.13+sw*.6,.73),M(-.12+sw*.6,.72),M(-.15+sw*.6,.80),M(-.125,1.02),M(-.175,1.27),M(-.13,1.44),M(0,1.5)])
      else round(sg,[M(.115,1.41),M(.16,1.26),M(.095,1.07),M(.16,.88),M(.21+sw*1.4,.66),M(.285+sw*2.2,.47),M(.21+sw*2.4,.425),M(.09+sw*2.6,.47),M(-.04+sw*2.7,.42),M(-.15+sw*2.6,.465),M(-.255+sw*2.4,.42),M(-.275+sw*2.2,.48),M(-.20+sw*1.4,.68),M(-.165,.88),M(-.09,1.07),M(-.135,1.26),M(-.115,1.41),M(0,1.47)])
      const u = .00140; round(sg,HEADS[his ? 'him' : 'her'].map(([x,y]) => M((x-240)*u*.94,1.365+(468-y)*u)))
      const fl = o.flail ? Math.sin(now/55)*.26*o.flail : 0, up = o.up*(1-Math.abs(off)*.6), a0 = M(.05,1.37), b0 = M(-.03,1.36), reach = up > .5 ? (meet ? .455 : .37+.015*Math.sin(now/300)) : .40, hh = mix(1.06,1.33,up)
      if (o.hop) { limb(.07,a0,M(.22,1.05),M(.13,.60)); limb(.07,b0,M(-.24,1.3+fl),M(-.40,1.55+fl)) }
      else { limb(.074,a0,M(.22,mix(1.05,1.14,up)+fl)); limb(.056,M(.22,mix(1.05,1.14,up)+fl),M(reach-.02,hh+fl)); limb(.07,b0,M(.17,mix(.98,1.20,up)-fl)); limb(.052,M(.17,mix(.98,1.20,up)-fl),M(reach-.03,hh+.03-fl))
        if (up > .4) { for (let q=0;q<4;q++) limb(.021,M(reach-.012,hh+.01+q*.017),M(reach+.006+q*.003,hh+.12+q*.022-(q === 3 ? .02 : 0))); limb(.026,M(reach-.02,hh),M(reach-.075,hh+.075)); limb(.05,M(reach-.02,hh-.01),M(reach-.004,hh+.05)) } else limb(.055,M(reach-.02,hh+fl),M(reach+.02,hh+.012+fl)) }
      sg.restore()
    }
    function loop(ts) {
      now = ts; if (!t0) { t0 = ts+300; prev = ts; wait(() => go(700),1400) } const dt = clamp((ts-prev)/16.7,.3,2.5); prev = ts
      const ph = (ts-t0)/beat, n = Math.floor(ph), f = ph-n; if (n !== lastBeat && n >= 0) { lastBeat = n; api.buzz(34); S.her.bow = Math.max(S.her.bow,.7); S.him.bow = Math.max(S.him.bow,.7); if (state === 'step' && begun) api.sound('thud') }
      if (state === 'step' && !quick && !fast) { const c = cur(), win = c.clap ? 450 : 320+slowed*90; if (now > due+win) { if (c.clap) { due += step; while (due < now+beat*1.2) due += beat } else { if (begun && now-lastLate > 5000) { lastLate = now; say('late'); S.him.flail = 1 } if (begun) lateStep(); else { due += step } } } }
      for (const o of [S.her,S.him]) { o.bow *= Math.pow(.88,dt); o.flail *= Math.pow(.95,dt); if (o.flail < .02) o.flail = 0; o.lean *= Math.pow(.972,dt); o.sway *= Math.pow(.95,dt); if (o.up && o.up < 1) o.up = Math.min(1,o.up+.05*dt) } if (S.him.off > 0) S.him.off = Math.min(1,S.him.off+.030*dt); if (S.him.off < 0) { S.him.up = 1; S.him.off = Math.min(0,S.him.off+.028*dt) }
      for (const q of [...her,...him]) { q.x += (q.tx-q.x)*.24*dt; q.lift *= Math.pow(.88,dt); q.glow *= Math.pow(.95,dt) }
      for (const k of kick) { k.x += k.vx*dt; k.y += k.vy*dt; k.r += k.vr*dt; k.z += k.vz*dt; k.t += dt } for (const p of dust) { p.x += p.vx*dt; p.y += p.vy*dt; p.vx *= .94; p.vy *= .95; p.t += dt } dust = dust.filter(p => p.t < 46); bursts = bursts.filter(b => now-b.t < 900)
      const c = cur(), lead = state === 'step' ? clamp(1-(due-now)/step) : 0; keys.forEach((b,s) => b.style.setProperty('--p',state === 'step' && (c.clap || c.s === s) ? lead.toFixed(3) : 0)); paint(f,lead)
    }
    const disc = (x,y,r,sq,stops) => { g.save(); g.translate(x,y); g.scale(1,sq); const q = g.createRadialGradient(0,0,0,0,0,r); stops.forEach(([a,c]) => q.addColorStop(a,c)); g.fillStyle = q; g.fillRect(-r,-r,r*2,r*2); g.restore() }
    function paint(f,lead) {
      const c = cur(), thump = Math.pow(1-f,2.2); g.setTransform(dpr,0,0,dpr,0,0); g.imageSmoothingQuality = 'high'; const jump = api.calm ? 0 : thump*1.8
      if (floor.complete && floor.naturalWidth) { const a = floor.naturalWidth/floor.naturalHeight, w = Math.max(W,H*a), h = w/a; g.drawImage(floor,(W-w)/2,(H-h)/2-jump,w,h+jump*2) } else { g.fillStyle = '#3a1f10'; g.fillRect(0,0,W,H) }
      // the lamp behind them: warmer with every right step, and it breathes with the drum
      g.save(); g.globalCompositeOperation = 'multiply'; const mu = g.createRadialGradient(W*.5,-H*.12,H*.1,W*.5,H*.1,Math.max(W*.95,H*1.05)); mu.addColorStop(0,'#fff6e4'); mu.addColorStop(.5,warm > .6 ? '#d9b489' : '#c39a72'); mu.addColorStop(1,'#3a2417'); g.fillStyle = mu; g.fillRect(0,0,W,H); g.restore()
      g.save(); g.globalCompositeOperation = 'screen'; disc(W*.5,-H*.02,Math.max(W,H)*.86,.8,[[0,'rgba(255,212,138,'+(.46+.20*warm+.12*thump)+')'],[.45,'rgba(255,160,80,'+(.13+.12*warm)+')'],[1,'rgba(255,140,60,0)']])
      for (let s=0;s<2;s++) for (const his of [0,1]) { const q = (his ? him : her)[s]; if (q.glow > .03 && !(his && S.him.off)) { const [x,y] = place(q,his,s); disc(x,y,U*.55,.42,[[0,'rgba(255,222,150,'+.7*q.glow+')'],[.5,'rgba(255,170,90,'+.25*q.glow+')'],[1,'rgba(255,150,70,0)']]) } } g.restore()
      // the drum: a swell that runs through the boards on every beat
      g.save(); g.globalCompositeOperation = 'overlay'; for (let k=0;k<2;k++) { const r = (f+k)*H*.62, a = (1-(f+k)/2)*(.42+.35*warm); if (r < 2) continue; g.save(); g.translate(W*.5,0); g.scale(1.5,.85); const q = g.createRadialGradient(0,0,Math.max(0,r-26),0,0,r+12); q.addColorStop(0,'rgba(255,240,200,0)'); q.addColorStop(.62,'rgba(255,236,190,'+a+')'); q.addColorStop(.8,'rgba(20,6,0,'+a*.7+')'); q.addColorStop(1,'rgba(0,0,0,0)'); g.fillStyle = q; g.fillRect(-W,0,W*2,H*1.4); g.restore() } g.restore()
      // the two shadows: sharp where they start, soft and wide at the heads
      sg.setTransform(1,0,0,1,0,0); sg.clearRect(0,0,SH.width,SH.height); sg.fillStyle = sg.strokeStyle = '#0b0402'; figure(S.him,true); figure(S.her,false)
      { const k = SH.width/W; for (const q of kick) if (q.t < 100) { sg.setTransform(k,0,0,k,q.x*k,q.y*k); sg.rotate(q.r); sg.scale(q.z,q.z); sg.globalAlpha = Math.max(0,1-q.t/100); round(sg,[[-13,-5],[-2,-6],[6,-3],[15,-1],[17,5],[2,7],[-14,6]]) } sg.globalAlpha = 1 }
      fg.clearRect(0,0,FAR.width,FAR.height); fg.imageSmoothingQuality = 'high'; fg.drawImage(SH,0,0,FAR.width,FAR.height)
      for (let k=0,n=44;k<n;k++) { const y = Math.round(k/n*H*dpr)/dpr, h = Math.round((k+1)/n*H*dpr)/dpr-y, p = wide(y+h/2), t = clamp((k/n-.30)/.42), x = W/2-W/2*p; for (const [src,a] of [[SH,1-t],[FAR,t]]) if (a > .01) { g.globalAlpha = a*.84; const sy = k/n*src.height, sh = src.height/n; g.drawImage(src,0,sy,src.width,sh,x,y,W*p,h) } } g.globalAlpha = 1
      // where the foot goes: a ring of light closing on the boards
      if (state === 'step' && !c.clap) { const s = c.s; for (const his of [0,1]) { if (his && c.r === 3) continue; const [x,y] = place(his ? him[s] : her[s],his,s), e = mix(2.5,1,Math.pow(lead,1.35)), hot = Math.abs(now-due) < 320; g.lineWidth = his ? 1.4 : hot ? 5 : 3; g.strokeStyle = hot ? '#fff3cf' : 'rgba(255,226,160,'+(his ? .3 : .35+.6*lead)+')'; g.shadowColor = '#ffc46a'; g.shadowBlur = his ? 0 : 10; g.beginPath(); g.ellipse(x,y,U*.19*e,U*.085*e,0,0,7); g.stroke(); if (!his) { g.shadowBlur = 0; g.lineWidth = 1.4; g.strokeStyle = '#fff0c8a0'; g.beginPath(); g.ellipse(x,y,U*.19,U*.085,0,0,7); g.stroke() } } g.shadowBlur = 0 }
      if (state === 'step' && c.clap) { const e = mix(2.4,1,lead), hot = Math.abs(now-due) < 450; g.shadowColor = '#ffc46a'; g.shadowBlur = 12; g.lineWidth = hot ? 5 : 3; g.strokeStyle = hot ? '#fff3cf' : '#ffe0a0cc'; g.beginPath(); g.ellipse(MX,MY,U*.24*e,U*.2*e,0,0,7); g.stroke(); g.shadowBlur = 0; g.lineWidth = 1.4; g.beginPath(); g.ellipse(MX,MY,U*.24,U*.2,0,0,7); g.stroke() }
      g.globalCompositeOperation = 'lighter'
      for (const b of bursts) { const t = (now-b.t)/900, m = b.y === MY; disc(b.x,b.y,U*(.35+t*.7),m ? .85 : .42,[[0,'rgba('+b.c+','+(1-t)*.55+')'],[1,'rgba('+b.c+',0)']]) }
      for (const p of dust) { g.fillStyle = 'rgba(255,220,160,'+(1-p.t/46)*.8+')'; g.beginPath(); g.arc(p.x,p.y,1.6,0,7); g.fill() }
      for (const m of motes) { const a = Math.abs(Math.sin(now/1900+m.s)); g.fillStyle = 'rgba(255,226,170,'+.30*a*m.z+')'; g.beginPath(); g.arc((m.x+now*.006*m.z)%W,(m.y+Math.sin(now/1500+m.s)*9+H)%H,.7+m.z,0,7); g.fill() }
      g.globalCompositeOperation = 'source-over'
    }
    if (plan[i].r === 3) { S.him.off = 1; S.her.up = 1 }
    api.raf(loop)
    return {solve() { quick = true; let guard = 0; const run = () => { if (over || guard++ > 400 || !frame.isConnected) return; if (state === 'step') tap(cur().clap ? 0 : cur().s,true); setTimeout(run,24) }; run() },stop() { removeEventListener('keydown',keydown); page?.classList.remove('c06-on') }}
  })

  // ───────────────────────── c06_khidki: a lie typed on your own phone, and a window on the other side of the city
  TAREEKH.play('c06_khidki',api => {
    const {frame,controls,data:d,fast} = api, page = frame.closest('.t-page'), cam = el('div','c06-cam'), pic = el('div','c06-pic'); pic.style.setProperty('--f',.17); const back = TK.photo('c06_khidki','back'), dark = TK.photo('c06_khidki','shade'); pic.append(back,dark); cam.append(pic); { const who = 'url("'+TK.asset('art','c06_koi')+'")'; dark.style.webkitMaskImage = who; dark.style.maskImage = who }
    const label = el('div','c06-video'); label.append(el('b',null,'Hira'),el('span',null,'VIDEO · 19:17')); const bubble = el('p','c06-sent'); bubble.hidden = true; const count = el('b','c06-count'); frame.append(cam,label,bubble,count)
    let busy = false, over = false, rate = 1, sent = null
    const list = el('div','k-list'), pick = [null,null], line = el('p','c06-line'), paint = () => { line.replaceChildren(); api.t(d.line).split(/(\{\d\})/).forEach(x => { const m = /^\{(\d)\}$/.exec(x); line.append(m ? el('b',null,pick[+m[1]] == null ? '……' : api.t(d.chips[+m[1]][pick[+m[1]]])) : x) }); go.disabled = busy || over || pick.some(x => x == null) }
    const sets = d.chips.map((set,k) => { const r = el('div','p-chips'); set.forEach((x,i) => { const b = el('button','p-chip'); b.type = 'button'; b.append(el('span',null,api.t(x))); b.onclick = () => { if (busy || over) return; pick[k] = i; [...r.children].forEach((c,j) => c.setAttribute('aria-pressed',String(j === i))); api.sound('click'); paint() }; r.append(b) }); return r })
    const go = el('button','t-choice main'); go.type = 'button'; go.append(el('span',null,api.t(['Abhishek ko bhejo','Send it to Abhishek']))); go.onclick = () => send(); list.append(line,...sets,go); controls.append(list)
    const rows = [], _ = paint()
    const set = (x,y,a) => { const at = (x-14).toFixed(2)+'cqw '+(y*.5625-10).toFixed(2)+'cqw'; dark.style.webkitMaskPosition = at; dark.style.maskPosition = at; dark.style.opacity = a }
    set(25,140,0)
    function send(i) {
      if (busy || over) return; busy = true; const right = pick[0] === d.ok[0] && pick[1] === d.ok[1], x = {t:d.line.map((w,l) => w.replace(/\{(\d)\}/g,(_,k) => d.chips[k][pick[k]][l])),ok:right,first:right ? d.first : null,say:pick[0] !== d.ok[0] ? d.wrong[0] : d.wrong[1]}; go.disabled = true
      bubble.textContent = api.t(x.t); bubble.hidden = false; bubble.classList.remove('pop'); void bubble.offsetWidth; bubble.classList.add('pop'); api.sound('whoosh'); api.say(x.first || null); api.later(() => api.sound('note'),420)
      const tick = n => { count.textContent = n; count.classList.remove('go'); void count.offsetWidth; count.classList.add('go'); api.sound('heart'); api.buzz(24) }
      api.later(() => tick('1'),1500/rate); api.later(() => tick('2'),2500/rate)
      api.later(() => { if (x.ok) return rise(); busy = false; count.textContent = ''; paint(); api.miss(x.say,{quiet:true}); api.buzz(20) },3500/rate)
    }
    // somebody gets up from the chair, stands, and walks out behind the glass
    function rise() {
      over = true; list.hidden = true; count.textContent = ''; let t0 = 0, spoke = 0; api.sound('sting'); api.pulse(true); if (fast) { set(26,44,.94); return api.win() }
      const say = (n,p) => { if (spoke < n) { spoke = n; api.say(p) } }
      api.raf(now => { if (!t0) t0 = now; const t = (now-t0)/1000*rate, up = ease(clamp(t/1.25)), go = clamp((t-3.3)/2.6), y = mix(128,43,up)+Math.sin(t*2.1)*.7, x = 25+go*go*78, bob = go > 0 && go < 1 ? Math.abs(Math.sin(t*5.2))*1.6 : 0
        set(x,y-bob,.95); back.style.filter = 'brightness('+(1-.08*up*(1-go)+.03*Math.sin(now/60)*(go > 0 && go < 1 ? 1 : 0)).toFixed(3)+')'
        if (t > .9) say(1,d.say.up); if (t > 5.4) say(2,d.say.gone); if (t > 7.6) { api.pulse(false); api.win() } })
    }
    return {solve() { rate = 2.8; pick[0] = d.ok[0]; pick[1] = d.ok[1]; send() },stop() { api.pulse(false) }}
  })

  // ───────────────────────── pictures
  // a picture that always keeps 16:9 and is cut by the frame at the place that matters (f: 0 left, 1 right)
  const sheet = (box,ids,{f = .5,cls = ''} = {}) => { const w = el('div','c06-pic '+cls); w.style.setProperty('--f',f); const imgs = ids.map((id,i) => { const p = TK.photo(id,i ? 'over' : ''); w.append(p); return p }); box.append(w); return {w,imgs} }
  const every = fn => { let r; const go = t => { fn(t); r = requestAnimationFrame(go) }; r = requestAnimationFrame(go); return () => cancelAnimationFrame(r) }
  const near = (box,sel) => box.closest('.t-frame')?.querySelector(sel)

  // the wall Mummy reads from: a nail, a clean oblong, her shadow. The letters she says turn up where the chart is not.
  TAREEKH.art('c06_deewar',(box) => {
    const {w} = sheet(box,['c06_deewar'],{f:.50,cls:'c06-wall'}), chart = el('div','c06-chart'), rows = ['E','F P','T O Z'].map(x => { const p = el('p'); for (const ch of x.split(' ')) p.append(el('b',null,ch)); chart.append(p); return p }); w.append(chart)
    const sh = TK.photo('c06_saaya','c06-saaya'); w.append(sh); const fit = () => { const W = box.clientWidth, H = box.clientHeight; if (!W || !H) return; const n = Math.max(W,H*16/9); w.style.cssText = 'width:'+n+'px;height:'+n*9/16+'px;left:'+-(n-W)*.5+'px;top:'+-(n*9/16-H)*.36+'px;min-width:0;transform:none' }, seen0 = new ResizeObserver(fit); seen0.observe(box); const letters = [...chart.querySelectorAll('b')]; letters.forEach((b,i) => { b.style.setProperty('--i',i); b.style.setProperty('--r',(i*47%5-2)*17+'deg') })
    // they come when she is asked to say it again
    let seen = false; const stop = every(() => { if (seen) return; const l = box.closest('.t-page')?.querySelectorAll('.k-line')[1]; if (l?.classList.contains('pressed')) { seen = true; chart.classList.add('said') } })
    return () => { stop(); seen0.disconnect() }
  })
  TAREEKH.art('c06_eyes',(box) => { const {w} = sheet(box,['c06_board'],{f:1}); for (let i=0;i<7;i++) { const n = el('i','c06-drip'); n.style.left = 72+i*1.9+(i%3)*.5+'%'; n.style.animationDelay = -i*.83+'s'; n.style.animationDuration = 2.6+(i%3)*.7+'s'; w.append(n) } })
  TAREEKH.art('c06_locker',(box,s,{fx}) => {
    const {w,imgs} = sheet(box,['c06_tala','c06_tala2'],{f:.55,cls:'c06-lock'}); if (!s.lit) return
    let last = -1; return every(t => { const h = near(box,'.k-hold'), p = h ? +h.style.getPropertyValue('--p') || 0 : 0, on = p > .01 && !h.classList.contains('done'); const k = t/1000%2, ring = k < .42 || k > .62 && k < 1.04; const lit = h ? on && p < .97 : true; imgs[1].style.opacity = lit ? ring ? 1 : .5 : 0; w.classList.toggle('ring',lit && ring && !fx.calm()); const n = Math.floor(t/2000); if (h && lit && n !== last) { last = n; fx.sound('ring'); fx.buzz([40,60,40]) } })
  })
  TAREEKH.art('c06_inside',(box) => { const {imgs} = sheet(box,['c06_patti','c06_patti2'],{f:.12}); let v = 0; return every(() => { const h = near(box,'.k-hold'), p = h ? +h.style.getPropertyValue('--p') || 0 : .5, to = p > .16 && p < .86 && !h?.classList.contains('done') ? 1 : 0; v += (to-v)*.14; imgs[1].style.opacity = v.toFixed(3) }) })
  // the ledge: one camera, six moments. The clock is the hall's.
  TAREEKH.art('c06_ledge',(box,s) => {
    const {w} = sheet(box,[s.lit ? 'c06_ledge2' : s.hand ? 'c06_ledge3' : 'c06_ledge'],{f:.12,cls:'c06-ledge'}), [h,m,c] = (s.at || '18:43:38').split(':').map(Number), NS = 'http://www.w3.org/2000/svg', v = document.createElementNS(NS,'svg'); v.setAttribute('viewBox','-50 -50 100 100'); v.setAttribute('class','c06-clock')
    for (const [a,l,wd,col] of [[(h%12+m/60)*30,22,5,'#1b1713'],[(m+c/60)*6,33,3.6,'#1b1713'],[c*6,37,1.7,'#c2281a']]) { const q = document.createElementNS(NS,'line'); q.setAttribute('x1',0); q.setAttribute('y1',7); q.setAttribute('x2',0); q.setAttribute('y2',-l); q.setAttribute('stroke',col); q.setAttribute('stroke-width',wd); q.setAttribute('stroke-linecap','round'); q.setAttribute('transform','rotate('+a+')'); v.append(q) }
    const digits = el('b','c06-digits',s.at || ''); w.append(v,digits); if (!s.still) { const cam = el('i','c06-rec'); w.append(cam) }
    // Mini's zoom on the phone: dark, a message with its dot, the same message without it
    if (s.zoom) { const z = el('div','c06-zoom '+s.zoom), m = el('div'); m.append(el('i'),el('b',null,'Hira'),el('span',null,TK.t(['Madam main kal aapke…','Madam shall I bring…']))); z.append(m); box.append(z) }
  })
  TAREEKH.art('c06_typewriter',(box,s) => { if (!s.cover) { const {w} = sheet(box,['c06_type2'],{f:.5}); w.append(el('i','c06-ting')); return } const {w} = sheet(box,['c06_type2','c06_type'],{f:.5,cls:'c06-type'}); w.append(el('i','c06-key'),el('i','c06-ting')) })
  TAREEKH.art('c06_stamp',(box,s,{fx}) => {
    if (s.box) { sheet(box,['c06_dibba']); return }
    if (s.sheets) { sheet(box,['c06_teen'],{f:.8}); return }
    if (!s.page) { const {w} = sheet(box,['c06_teen'],{f:.9,cls:'c06-close'}); return void w }
    // the last picture: her own page on her phone in the dark, a hole for a name, and half a circle
    box.classList.add('c06-last'); const ph = el('div','c06-phone'), pg = el('div','c06-page'); ph.append(pg); box.append(ph)
    pg.append(el('b','no','33')); const hole = el('i','hole'), p1 = el('p',null), en = TK.lang === 'en'; p1.append(en ? 'Prosecutor: ' : 'Sarkari vakeel: ',hole,en ? ' is still speaking.' : ' abhi bol rahi hain.'); pg.append(p1,el('p',null,en ? '113. Did anyone refuse to let you leave?' : '113. Nikalne ke liye kisi ne mana kiya tha?')); 
    pg.append(el('small',null,en ? 'Questions: M. Sahay' : 'Sawaal: M. Sahay'),stamp(190,'#4a82ff'))
    const R = seeded(8); for (let i=0;i<26;i++) { const g = el('i','gr'); g.style.left = R()*118-9+'%'; g.style.top = (R() > .5 ? 100+R()*70 : -R()*70)+'%'; g.style.rotate = R()*180+'deg'; hole.append(g) }
  })
  TAREEKH.art('c06_grain',(box) => {
    const c = canvas(360,360), g = c.getContext('2d'), im = g.createImageData(360,360); grain(im,inks('ANJALI'),{turn:1}); g.putImageData(im,0,0); const v = canvas(1000,562), k = v.getContext('2d'), b = k.createRadialGradient(420,180,40,500,281,620); b.addColorStop(0,'#8a5a22'); b.addColorStop(1,'#1c0e05'); k.fillStyle = b; k.fillRect(0,0,1000,562)
    const L = 74, R = seeded(3), h = Heap({L:L/DPR(),list:Array.from({length:150},() => [R()*1000/DPR(),R()*562/DPR(),R()*3.1]),keep() {}}); h.draw(k); k.fillStyle = '#140904a6'; k.fillRect(0,0,1000,562); k.save(); k.beginPath(); k.arc(430,281,222,0,7); k.clip(); k.drawImage(c,208,59,444,444); k.restore(); shine(k,430,281,222); glasses(k,430,281,222); v.className = 'c06-fill'; box.append(v)
  })
  // a photograph in a frame of its own, for faces that a tall phone would cut in half
  TAREEKH.art('c06_photo',(box,s,{photo}) => { const i = photo(s.pic,'c06-fill t-image'+(s.tint ? ' tint-'+s.tint : '')), z = s.zoom || 1; i.style.objectPosition = (s.x ?? 50)+'% '+(s.y ?? 50)+'%'; i.style.setProperty('--z',z); i.style.transformOrigin = (s.x ?? 50)+'% '+(s.y ?? 50)+'%'; box.append(i) })
})()
