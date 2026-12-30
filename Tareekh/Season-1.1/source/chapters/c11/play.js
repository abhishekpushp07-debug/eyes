// Chapter 11 · the mirror. One room was made once, the right way round: the clock says seven, the crayon says SAI, the strap is on his right wrist.
// Everywhere else it is that same picture under scaleX(-1), or seen from behind. Nothing is ever made twice, so nothing can disagree. (Where the pictures come from: review/c11/art-src.)
;(() => {
  'use strict'
  const TK = TAREEKH, {el,t,photo} = TK, NS = 'http://www.w3.org/2000/svg'
  const svg = (tag,at = {},into) => { const n = document.createElementNS(NS,tag); for (const k in at) n.setAttribute(k,at[k]); into?.append(n); return n }
  const clamp = (x,a,b) => Math.max(a,Math.min(b,x)), rad = a => a*Math.PI/180
  // ---------- the room. Points are per cent of the 16:9 picture, in the TRUE room
  const AT = {clock:[83.1,21.9],sai:[65.4,18.9],lamp:[18.5,16.2],hand1:[31.8,24.4],strap:[30.2,36.6],hand2:[41.9,72.6],hand3:[39.6,91.8],
    arm1:[[8.5,53.6],[23.6,71],[30.2,36.6],[31.8,24.4]], arm2:[[65.4,54],[62.6,84],[51.7,76.4],[41.9,72.6]], arm3:[[100,132],[71.7,112.5],[53.3,99.6],[39.6,91.8]]}
  const seen = (p,flip) => [flip ? p[0] : 100-p[0],p[1]]
  const put = (n,[x,y]) => { n.style.left = x+'%'; n.style.top = 'calc(50% + '+(y-50)*.5625+'cqw)'; return n }
  const room = flip => { const n = el('div','c11-room'+(flip ? '' : ' mirror')), arm = photo('c11_arm','c11-arm'); n.append(photo('c11_room'),arm); n.arm = arm; n.append(put(el('i','c11-hour'),AT.clock)); return n }
  // look at one point of the picture, never past its edge
  const camera = (n,[x,y],z,w = 1) => { x = clamp(x,50/z,100-50/z); n.style.transform = 'translate('+(50-x)*z*w+'cqw,'+(50-y)*.5625*z*w+'cqw) scale('+z+')'; return p => [50+(p[0]-x)*z,(p[1]-y)*.5625*z] }
  const still = (flip,point,z = 1) => { const n = el('div','c11-cam'), r = room(flip); n.append(r); n.room = r; if (point) n.on = camera(n,seen(point,flip),z); return n }
  const far = (p,q) => Math.hypot(p[0]-q[0],(p[1]-q[1])*.5625)
  const toLine = (p,line) => { let best = 1e9; for (let i=1;i<line.length;i++) { const [ax,ay] = line[i-1],[bx,by] = line[i],dx = bx-ax,dy = (by-ay)*.5625,px = p[0]-ax,py = (p[1]-ay)*.5625,k = clamp((px*dx+py*dy)/(dx*dx+dy*dy),0,1); best = Math.min(best,Math.hypot(px-dx*k,py-dy*k)) } return best }

  TAREEKH.art('c11_still',(box,s) => { box.classList.add('c11-still'); const p = s.look && AT[s.look]; box.append(still(!!s.flip,p,s.zoom || (p ? 2.3 : 1)),el('i','c11-bevel'+(s.flip ? ' far' : ''))) })

  // ---------- the live picture. The mirror pane holds the same room, small and dim
  const CROWD = [['worli_boy',['PAANI DO KOI','SOMEBODY GET HER WATER']],['film_keeda',['arre paani','water!!']],['neha_w',['aa raha hai','it’s coming']],['sunny_t',['light gayi','light’s gone']]]
  const PANE = [89,37]
  const film = () => {
    const w = el('div','c11-world'), pane = put(el('div','c11-pane'),PANE); pane.append(room(false)); const mess = el('div','c11-mess t-fx')
    const live = el('b','c11-live'); live.append(el('span',null,'LIVE'),el('small',null,'90,312')); mess.append(live)
    const chat = el('div','c11-crowd'); for (const [who,x] of CROWD) { const p = el('p'); p.append(el('b',null,who),el('span',null,t(x))); chat.append(p) } mess.append(chat)
    for (let i=0;i<9;i++) { const h = el('i','c11-heart','♥'); h.style.cssText = '--x:'+(80+(i*37)%17)+'%;--d:'+(i*.83)%5+'s;--s:'+(2.6+(i*7)%5*.55)+'cqw;--h:'+[350,8,335][i%3]; mess.append(h) }
    w.append(photo('c11_film','c11-film'),pane,mess); w.mess = mess; return w
  }
  TAREEKH.art('c11_film',(box,s) => { const w = film(); if (s.tight) { w.style.transformOrigin = '50% 50%'; w.style.transform = 'translate(58cqw,-50cqw) scale(1.9)'; w.mess.remove(); w.classList.add('tight') } box.append(w) })

  // ---------- Judge Sahab's S. One pen stroke, used on the card, in the signature and on the butter paper
  const S_REGE = [[61,25],[67,11],[52,0],[30,5],[19,22],[29,41],[50,56],[60,75],[47,94],[22,100],[-4,92],[-18,99],[-8,114],[40,121],[120,119],[220,115],[320,118],[386,110],[402,90],[388,75],[371,85],[380,99]], S_MID = [38,50], INK = '#22306a'
  const curve = P => { const q = [], p = [P[0],...P,P[P.length-1]]; for (let i=1;i<p.length-2;i++) for (let k=0;k<12;k++) { const u = k/12, f = j => .5*(2*p[i][j]+(p[i+1][j]-p[i-1][j])*u+(2*p[i-1][j]-5*p[i][j]+4*p[i+1][j]-p[i+2][j])*u*u+(3*p[i][j]-p[i-1][j]-3*p[i+1][j]+p[i+2][j])*u*u*u); q.push([f(0),f(1)]) } q.push(P[P.length-1]); return q }
  const STROKE = curve(S_REGE), BODY = 10*12
  // a broad nib held at 40 degrees: thick one way, thin the other
  const nib = (q,upto = q.length,w = 9) => { const L = [],R = [],n = Math.max(2,Math.min(upto,q.length)); for (let i=0;i<n;i++) { const a = q[Math.max(0,i-1)],b = q[Math.min(q.length-1,i+1)],an = Math.atan2(b[1]-a[1],b[0]-a[0]),k = (.3+.7*Math.abs(Math.sin(an+rad(40))))*w/2*Math.min(1,i/12+.25)*Math.min(1,(q.length-1-i)/20+.2); L.push([q[i][0]-Math.sin(an)*k,q[i][1]+Math.cos(an)*k]); R.push([q[i][0]+Math.sin(an)*k,q[i][1]-Math.cos(an)*k]) } return 'M'+[...L,...R.reverse()].map(p => p[0].toFixed(1)+' '+p[1].toFixed(1)).join('L')+'Z' }
  const penS = (into,x,y,s,body) => svg('path',{d:nib(body ? STROKE.slice(0,BODY) : STROKE),fill:INK,opacity:.93,transform:'translate('+x+' '+y+') scale('+s+')'},into)

  // the card, 1400 x 788
  const card = () => { const n = el('div','c11-card'), en = TK.lang === 'en'; n.append(photo('c11_flower'),en ? photo('c11_ink_en') : photo('c11_ink_hi')); const g = svg('svg',{viewBox:'0 0 1400 788'},n); penS(g,664,148,1); if (!en) penS(g,668,369,.55,true); return n }
  TAREEKH.art('c11_phool',(box,s) => { box.classList.add('c11-phool'); const c = card(); if (s.dim) { box.classList.add('dim'); c.style.transform = 'translate(-16cqw,26cqw) scale(2.05)' } box.append(c); if (!s.dim) { const bar = el('div','c11-bar'); bar.append(el('b',null,'06:00')); box.append(bar) } })

  // ---------- drawings in pencil: Tambe's two sketches
  const shaky = (pts,seed,amp = .55) => { let s = seed*7919+13; const r = () => (s = (s*16807)%2147483647)/2147483647-.5, out = []; for (let i=1;i<pts.length;i++) { const [a,b] = pts[i-1],[c,d] = pts[i],n = Math.max(2,Math.round(Math.hypot(c-a,d-b)/3)); for (let k=i>1 ? 1 : 0;k<=n;k++) out.push([a+(c-a)*k/n+r()*amp,b+(d-b)*k/n+r()*amp]) } return 'M'+out.map(p => p[0].toFixed(2)+' '+p[1].toFixed(2)).join('L') }
  const pencil = (g,pts,seed,w = .5) => { svg('path',{d:shaky(pts,seed),class:'pc','stroke-width':w},g); svg('path',{d:shaky(pts,seed+40,.7),class:'pc','stroke-width':w*.6,opacity:.45},g) }
  const ring = (x,y,rx,ry = rx) => Array.from({length:19},(_,i) => [x+Math.cos(i/18*6.5)*rx,y+Math.sin(i/18*6.5)*ry]), rect = (x,y,w,h) => [[x,y],[x+w,y+.3],[x+w-.3,y+h],[x+.2,y+h-.2],[x,y-.5]]
  function plan(box,v) {
    box.classList.add('c11-plan'); const g = svg('svg',{viewBox:'0 0 100 56.25'},box), sh = svg('g',{transform:'rotate(-1.1 50 28)'},g); svg('rect',{x:6,y:1.6,width:88,height:53,class:'sheet'},sh); for (let y=7;y<54;y+=3.9) svg('line',{x1:6,x2:94,y1:y,y2:y,class:'rule'},sh); svg('line',{x1:12.5,x2:12.5,y1:1.6,y2:54.6,class:'margin'},sh)
    const y = p => p*.5625, name = (x,yy,pair,cls) => { const n = svg('text',{x,y:yy,class:'nm '+(cls || '')},sh); n.textContent = t(pair) }
    pencil(sh,[[15,5],[88,4.6],[88.4,20]],3,.55); pencil(sh,[[88.2,37],[87.8,51.5],[15.4,51.8],[15,5]],4,.55)
    pencil(sh,rect(46,y(20)-3.4,8,7),5); pencil(sh,[[46,y(20)-2],[54,y(20)-2.2]],6); name(56,y(20)+1,['Kursi','Chair'])
    pencil(sh,ring(20,y(44),2.7),7,.6); pencil(sh,[[20,y(44)],[20.4,y(44)+7.4]],8); pencil(sh,[[17.6,y(44)+8.6],[20.4,y(44)+7],[23.4,y(44)+8.8]],9); for (const k of [-1,0,1]) pencil(sh,[[23.4,y(44)-1+k*.8],[27.6,y(44)-3.4+k*2.8]],10+k,.3); name(16.6,y(44)-4.2,['Light','Light'])
    pencil(sh,rect(43,y(50)-2.6,14,5.8),12); pencil(sh,ring(47.4,y(50)+.1,1.6),13); pencil(sh,ring(52.8,y(50)+.2,.95),14); name(58.4,y(50)+1,['Jug','Jug'])
    pencil(sh,[[88,20],[79.6,25.6]],15,.7); pencil(sh,Array.from({length:9},(_,i) => [88-Math.sin(i/8*1)*9.4,37-17*(i/8)**1.4-1]),16,.25); name(77.500,18,['Darwaaza','Door'],'end')
    const [mx,my] = v === 2 ? [68,y(68)] : [31,y(64)]; pencil(sh,ring(mx,my,3.2),20+v,.85); pencil(sh,[[mx-1.9,my-1.9],[mx+1.9,my+1.9]],22+v,.85); pencil(sh,[[mx+1.9,my-1.9],[mx-1.9,my+1.9]],24+v,.85); name(mx+4.2,my+4.4,['Main','Me'],'me')
  }
  TAREEKH.art('c11_naksha',(box,s) => plan(box,s.v || 1))

  // ---------- a sealed envelope: a photograph, with his handwriting on it
  TAREEKH.art('c11_lifafa',box => { box.classList.add('c11-lifafa'); const w = el('div','c11-says'); w.append(el('span',null,t(['Sirf poochhe toh dena.','Only if she asks.'])),el('b',null,'A.')); box.append(photo('c11_lifafa'),w) })

  // ---------- a dead woman's phone. dead:true is the same phone before it wakes; the light grows with the finger on the button
  TAREEKH.art('c11_last',(box,s) => {
    box.classList.add('c11-last'); const ph = el('div','c11-phone'), scr = el('div','c11-scr'); ph.append(scr); const g = svg('svg',{viewBox:'0 0 100 60',preserveAspectRatio:'none',class:'crack'},ph); for (const d of ['M100 6L83 15L74 13L61 25L58 34','M83 15L79 27L72 33','M74 13L70 4']) svg('path',{d},g)
    box.append(ph)
    if (s.dead) { box.classList.add('dead'); scr.append(el('i','c11-batt')); const flood = el('div','c11-flood t-fx'); for (let i=0;i<12;i++) { const m = el('p',null,t([['RIP Revaa ji','RIP Revaa ji'],['RIP di','RIP di'],['Sach hai kya?? RIP','Is it true?? RIP'],['RIP. Bahut himmat thi','RIP. So brave']][i%4])); m.style.setProperty('--i',i); flood.append(m) } scr.append(flood); let r, woke = false; const loop = () => { if (!box.isConnected) return; const h = box.parentNode?.querySelector('.k-hold'), p = parseFloat(h?.style.getPropertyValue('--p')) || 0; if (!woke && h?.classList.contains('done')) { woke = true; box.classList.add('woke') } ph.style.setProperty('--p',woke ? 1 : p); r = requestAnimationFrame(loop) }; r = requestAnimationFrame(loop); return () => cancelAnimationFrame(r) }
    const top = el('header'); top.append(el('span',null,'22:41'),el('span','c11-one','1%')); const say = el('div','c11-msg'); say.append(el('small',null,t(['Kal, 18:58','Yesterday, 18:58'])),el('p',null,t(['Do minute mein paani doongi. Is baar dekhna.','I’ll give you water in two minutes. Watch this time.']))); scr.append(top,el('b','c11-from','••417'),say)
  })

  // her last message, and nothing else in the world
  TAREEKH.art('c11_aaya',box => { box.classList.add('c11-aaya'); const m = el('div','c11-akela'); m.append(el('b',null,'••417'),el('small',null,t(['Kal, 18:58','Yesterday, 18:58'])),el('p',null,t(['Do minute mein paani doongi. Is baar dekhna.','I’ll give you water in two minutes. Watch this time.']))); box.append(m,el('i','c11-ek','1%')) })
  // the battery is gone. A black screen is a mirror too, and nobody has to say so
  TAREEKH.art('c11_kaala',box => { box.classList.add('c11-kaala'); const g = svg('svg',{viewBox:'0 0 100 170',preserveAspectRatio:'none',class:'crack'}); for (const d of ['M100 9L86 24L77 21L63 41L60 55','M86 24L82 44L74 54','M77 21L72 6']) svg('path',{d},g); box.append(photo('c11_kaala'),g); const a = setTimeout(() => TK.fx.sound('step'),1300), b = setTimeout(() => TK.fx.sound('step'),2100); return () => { clearTimeout(a); clearTimeout(b) } })

  // ================================================================ find: a mirror at the edge of a live picture
  const L = {
    move:['Ungli se khisakao. Slider se bada karo.','Drag to look around. Slide to zoom.'], zoom:['Bada karo','Zoom'],
    face:['Kadam|Chehra poore desh ne dekh liya.','Kadam|The whole country has seen her face.'], jug:['Kazi|Jug hai. Haath nahi.','Kazi|That’s the jug. No hands.'], none:['Yahaan kuch nahi.','Nothing here.'], shine:['Yahaan kuch chamak raha hai. Aur paas jao.','Something’s shining here. Go closer.'],
    glass:['Ye almaari ka sheesha hai. Palla hil raha hai.','That’s the mirror on the wardrobe door. And the door is swinging.'], follow:['Hilti roshni par ungli rakho aur saath chalo.','Put a finger on the moving light and follow it.'], stay:['Aise hi. Saath chalo.','That’s it. Stay with it.'], lost:['Roshni ke saath raho.','Stay with the light.'],
    count:['Kitne haath hain? Har haath ko chhuo.','How many hands? Tap each one.'], clock:['Ghadi bhi hai. Baad mein.','There’s a clock too. Later.'], sai:['Bachche ki likhaai lagti hai. Baad mein.','Looks like a child did that. Later.'], bare:['Yahaan haath nahi hai.','No hand here.'], seenit:['Ye gin liya.','You’ve counted that one.'],
    top:['Upar. Safed aasteen, mudi hui. Kalai par patta.','Top. White sleeve, rolled up. A strap on the wrist.'], top2:['Upar. Wahi safed shirt. Kalai par patta.','Top. The same white shirt. A strap on the wrist.'], mid:['Beech mein. Safed aasteen, mudi hui.','Middle. White sleeve, rolled up.'], mid2:['Beech mein. Wahi safed shirt.','Middle. The same white shirt.'], low:['Neeche se ek haath. Poori aasteen. Khaaki.','A hand from below. Full sleeve. Khaki.'], low3:['Neeche se teesra haath. Poori aasteen. Khaaki.','A third hand, from below. Full sleeve. Khaki.'], three:['TEEN HAATH','THREE HANDS']
  }
  function find(api) {
    const {frame,controls,button} = api; let step = api.part.step || 1; const got = new Set(api.part.got || []); frame.classList.add('c11-find')
    const world = film(), glass = el('div','c11-glass'), cam = still(false), lines = svg('svg',{class:'c11-trace',viewBox:'0 0 100 100',preserveAspectRatio:'none'}); glass.append(cam,el('i','c11-bevel')); frame.append(world,glass)
    const ringEl = el('div','c11-ring'); ringEl.append(el('i')); const pins = el('div','c11-pins'), stamp = el('b','k-when','00:11'), pad = el('button','k-pad'); pad.type = 'button'; pad.setAttribute('aria-label',t(api.scene.goal)); frame.append(ringEl,pins,stamp,pad)
    const tip = el('p','k-tip'), row = el('div','k-row c11-zoom'), range = el('input','t-range'), count = el('b','c11-count'); Object.assign(range,{type:'range',min:1,max:6,step:.01,value:1}); range.setAttribute('aria-label',t(L.zoom)); row.append(api.icon('eye'),range); controls.append(tip,row,count); count.hidden = true
    const label = x => { tip.textContent = t(x) }
    // --- 1 · look around
    let z = 1, tx = 0, ty = 0, moving = false
    const W = () => frame.clientWidth || 1, H = () => frame.clientHeight || 1, half = () => W()*.475
    const lay = () => { tx = clamp(tx,W()*(1-z),0); const top = H()/2-half(), bot = H()/2+half(); ty = top*z > H()-bot*z ? clamp(ty,H()-bot*z,-top*z) : ty; world.style.transform = 'translate('+tx+'px,'+ty+'px) scale('+z+')'; world.mess.style.opacity = clamp(1.75-z*.8,.13,1); range.value = z; range.style.setProperty('--spent',(z-1)/5*100+'%') }
    const mid = () => [((W()/2-tx)/z)/W()*100,((H()/2-ty)/z-H()/2)/(W()*.5625)*100+50]
    const at = (cx,cy) => { const b = frame.getBoundingClientRect(); return [((cx-b.x-tx)/z)/W()*100,((cy-b.y-ty)/z-H()/2)/(W()*.5625)*100+50] }
    const zoomTo = (n,sx = W()/2,sy = H()/2) => { n = clamp(n,1,6); tx = sx-(sx-tx)*n/z; ty = sy-(sy-ty)*n/z; z = n; lay(); near() }
    const glide = (p,n,ms,then) => { moving = true; const a = [z,...mid()], go = k => { const e = k < .5 ? 4*k*k*k : 1-Math.pow(-2*k+2,3)/2; z = a[0]*Math.pow(n/a[0],e); const x = a[1]+(p[0]-a[1])*e,y = a[2]+(p[1]-a[2])*e; tx = W()/2-x/100*W()*z; ty = H()/2-((y-50)*.005625*W()+H()/2)*z; lay() }; if (api.fast || api.calm || !ms) { go(1); moving = false; return then?.() } const t0 = performance.now(), f = x => { if (!frame.isConnected) return; const k = Math.min(1,(x-t0)/ms); go(Math.max(0,k)); if (k < 1) requestAnimationFrame(f); else { moving = false; then?.() } }; requestAnimationFrame(f) }
    const near = () => { if (step !== 1 || moving) return; const m = mid(); if (z >= 3.4 && Math.abs(m[0]-PANE[0]) <= 10 && Math.abs(m[1]-PANE[1]) <= 19) snap() }
    const snap = () => { step = 2; api.save({step}); row.hidden = true; ptr.clear(); glide(PANE,100/17.5,300,() => { api.sound('latch'); api.buzz(24); api.say(L.glass); sway() }) }
    const tap = (cx,cy) => { const p = at(cx,cy); api.sound('tick'); if (Math.abs(p[0]-PANE[0]) < 11 && Math.abs(p[1]-PANE[1]) < 24) { api.say(L.shine); return glide([p[0]*.4+PANE[0]*.6,PANE[1]],Math.min(z*1.55,3.3),320) } api.say(far(p,[47,36]) < 10 ? L.face : p[0] < 27 && p[1] > 66 ? L.jug : L.none) }
    const ptr = new Map(); let start = null, last = null, pinch = 0
    // --- 2 · hold it still
    let time = 0, was = 0, p = 0, on = false, finger = null, tries = 0, told = false; const lampAt = seen(AT.lamp,false)
    const sway = () => { glass.classList.add('on'); world.classList.add('off'); ringEl.classList.add('on'); label(L.follow); was = 0 }
    const pose = () => { const k = Math.pow(1-p,1.15), a = api.calm ? .35 : 1, ox = (9*Math.sin(time/1.25)+3*Math.sin(time/.52))*k*a-34*k, oy = 3*Math.sin(time/.9)*k*a+8*k, s = 1+.27*k; cam.style.transform = 'translate('+ox+'cqw,'+oy+'cqw) scale('+s+') rotate('+Math.sin(time/1.25)*1.1*k*a+'deg)'; cam.style.filter = k > .02 ? 'blur('+(7*k*W()/390).toFixed(2)+'px) brightness('+(1-.12*k)+')' : ''; const x = 50+(lampAt[0]-50)*s+ox, y = (lampAt[1]-50)*.5625*s+oy; ringEl.style.left = x+'%'; ringEl.style.top = 'calc(50% + '+y+'cqw)'; ringEl.style.setProperty('--p',p); return [x/100*W(),H()/2+y/100*W()] }
    api.raf(x => {
      if (step !== 2 || !glass.classList.contains('on')) return
      const dt = was ? Math.min(.05,(x-was)/1000) : 0; was = x; time += dt*(1-.35*Math.min(1,tries/14)); const c = pose(), r = W()*(.125+Math.min(.07,tries*.005)), ok = finger && Math.hypot(finger[0]-c[0],finger[1]-c[1]) < r
      if (finger) tries += dt
      if (ok !== on) { on = ok; ringEl.classList.toggle('hold',!!on); api.pulse(on ? 640 : false); if (on && !told) { told = true; api.say(null); label(L.stay) } else if (!on && finger) label(L.lost) }
      p = clamp(p+(ok ? dt/3.6 : -dt*.25*Math.min(1,p*4)),0,1); if (p >= 1) freeze()
    })
    const freeze = () => { if (step !== 2) return; step = 3; p = 1; on = false; finger = null; api.pulse(false); api.save({step}); pose(); api.sound('shutter'); api.buzz(30); frame.classList.add('flash'); api.later(() => frame.classList.remove('flash'),260); api.say(null); counting() }
    // --- 3 · count
    const HANDS = [{pin:'hand1',line:'arm1'},{pin:'hand2',line:'arm2'},{pin:'hand3',line:'arm3'}]
    const counting = () => { glass.classList.add('on','sharp'); world.classList.add('off'); ringEl.classList.remove('on'); row.hidden = true; count.hidden = false; label(L.count); if (!lines.isConnected) glass.append(lines); show() }
    const show = () => { count.textContent = got.size || '0'; pins.replaceChildren(); lines.replaceChildren(); [...got].forEach((i,k) => { const h = HANDS[i]; pins.append(put(el('b','c11-pin'+(i === 2 ? ' khaki' : ''),String(k+1)),seen(AT[h.pin],false))); lines.setAttribute('viewBox','0 0 '+W()+' '+H()); svg('path',{d:'M'+AT[h.line].slice().reverse().map(q => { const [a,b] = seen(q,false); return (a/100*W()).toFixed(1)+' '+(H()/2+(b-50)*.005625*W()).toFixed(1) }).join('L'),class:i === 2 ? 'khaki' : '',pathLength:1},lines) }) }
    const hit = (x,y) => {
      if (got.size >= 3) return; const q = [100-x,y], d = HANDS.map(h => Math.min(far(q,AT[h.pin])*.8,toLine(q,AT[h.line]))), i = d.indexOf(Math.min(...d))
      if (far(q,AT.clock) < 9) return api.say(L.clock); if (far(q,AT.sai) < 8) return api.say(L.sai); if (d[i] > 7) { api.sound('tick'); return api.say(L.bare) } if (got.has(i)) return api.say(L.seenit)
      got.add(i); api.save({got:[...got]}); api.sound(got.size === 3 ? 'latch' : 'note'); api.buzz(20+got.size*8); show(); api.say(i === 0 ? got.has(1) ? L.top2 : L.top : i === 1 ? got.has(0) ? L.mid2 : L.mid : got.size === 3 ? L.low3 : L.low)
      if (got.size === 3) { tip.hidden = true; api.later(() => api.slam(L.three),950); api.later(() => api.win(),2300) }
    }
    // --- one finger, two fingers, a mouse wheel, arrow keys
    const local = e => { const b = frame.getBoundingClientRect(); return [e.clientX-b.x,e.clientY-b.y] }
    pad.onpointerdown = e => { try { pad.setPointerCapture(e.pointerId) } catch {} ptr.set(e.pointerId,[e.clientX,e.clientY]); if (ptr.size === 1) start = {x:e.clientX,y:e.clientY,t:performance.now(),far:0}; if (step === 2) finger = local(e); if (ptr.size === 2) { const [a,b] = [...ptr.values()]; pinch = Math.hypot(a[0]-b[0],a[1]-b[1]) } }
    pad.onpointermove = e => { const o = ptr.get(e.pointerId); if (!o) return; if (step === 2) finger = local(e); if (step === 1 && !moving) { if (ptr.size === 1) { tx += e.clientX-o[0]; ty += e.clientY-o[1]; lay() } } ptr.set(e.pointerId,[e.clientX,e.clientY]); if (start) start.far = Math.max(start.far,Math.hypot(e.clientX-start.x,e.clientY-start.y)); if (step === 1 && ptr.size === 2 && !moving) { const [a,b] = [...ptr.values()], d = Math.hypot(a[0]-b[0],a[1]-b[1]), f = frame.getBoundingClientRect(); if (pinch) zoomTo(z*d/pinch,(a[0]+b[0])/2-f.x,(a[1]+b[1])/2-f.y); pinch = d; if (start) start.far = 99 } }
    pad.onpointerup = pad.onpointercancel = e => {
      ptr.delete(e.pointerId); pinch = 0; if (ptr.size) return; const s = start; start = null; if (step === 2) { finger = null; return } if (!s || e.type === 'pointercancel') return
      if (s.far > 9 || performance.now()-s.t > 600) { if (step === 1) near(); return }
      if (step === 3) { const b = frame.getBoundingClientRect(); return hit((e.clientX-b.x)/b.width*100,(e.clientY-b.y-b.height/2)/(b.width*.5625)*100+50) }
      if (moving) return; const now = performance.now(); if (last && now-last.t < 320 && Math.hypot(e.clientX-last.x,e.clientY-last.y) < 34) { last = null; const q = at(e.clientX,e.clientY), on = Math.abs(q[0]-PANE[0]) < 11 && Math.abs(q[1]-PANE[1]) < 24; api.say(null); return glide(on ? PANE : q,z > 2.6 && !on ? 1 : on ? 3.6 : 3,280,near) } last = {x:e.clientX,y:e.clientY,t:now}; tap(e.clientX,e.clientY)
    }
    pad.onwheel = e => { if (step !== 1 || moving) return; e.preventDefault(); const [x,y] = local(e); zoomTo(z*Math.exp(-e.deltaY*.0016),x,y) }
    pad.onkeydown = e => { const k = {ArrowLeft:[1,0],ArrowRight:[-1,0],ArrowUp:[0,1],ArrowDown:[0,-1]}[e.key]; if (k && step === 1) { e.preventDefault(); tx += k[0]*W()*.12; ty += k[1]*W()*.12; lay(); near() } if (step === 2 && e.key === 'Enter') { p = Math.min(1,p+.12); if (p >= 1) freeze() } if (step === 3 && /^[123]$/.test(e.key)) { const a = seen(AT[HANDS[e.key-1].pin],false); hit(a[0],a[1]) } }
    // the slider zooms where the player is looking: into an edge if the picture is pushed against it, and gently towards a mirror that is already in view
    range.oninput = () => { if (step !== 1 || moving) return; const n = +range.value, sx = z > 1.04 && tx < W()*(1-z)+3 ? W()*.9 : z > 1.04 && tx > -3 ? W()*.1 : W()/2, q = [tx+PANE[0]/100*W()*z,ty+(H()/2+(PANE[1]-50)*.005625*W())*z]; if (n > z && n > 1.7 && q[0] > 0 && q[0] < W() && q[1] > 0 && q[1] < H()) { tx += (W()/2-q[0])*.09; ty += (H()/2-q[1])*.09 } zoomTo(n,sx,H()/2) }
    label(L.move); lay(); if (step === 2) { row.hidden = true; sway() } if (step === 3) { p = 1; pose(); counting(); if (got.size === 3) api.later(() => api.win(),300) }
    return {solve() { if (step === 1) { step = 2; api.save({step}); sway() } if (step === 2) freeze(); for (const h of ['hand1','hand2','hand3']) { const a = seen(AT[h],false); hit(a[0],a[1]) } },stop() { api.pulse(false) }}
  }

  // ================================================================ flip: one sheet, seen from the other side
  const F = {
    tip:['Kisi bhi cheez ko chhuo. Sheet haath mein bhi le sakti ho.','Tap anything. You can pick the sheet up, too.'], heavy:['Bhaari hai. Ek baar mein poora palto.','It’s heavy. Take it all the way over in one go.'], now:['Ab woh cheez chhuo jo jhooth nahi bol sakti.','Now tap the thing that can’t lie.'], turn:['Tasveer palto','Turn it over'],
    five:['DCP|Paanch baje? Live saat baje thi.','DCP|Five o’clock? The Live was at seven.'], what:['DCP|…Ruko. Kya kiya aapne?','DCP|…Wait. What did you just do?'], strap:['DCP|Haan. Ab daayein par hai. Par seedhi tasveer kaunsi hai? Ye ya pehle waali?','DCP|Yes. Now it’s on his right. But which way round is the real one? This, or the first?'], then:['Patta ho gaya. Ab woh cheez jo seedha ulta bata de.','The strap’s done. Now the thing that shows which way is right.'], khaki:['DCP|Woh Tambe hai. Maan chuka hoon.','DCP|That’s Tambe. I’ve accepted that.'], sai:['Kadam|Meri beti ne likha hai.','Kadam|My daughter wrote that.'], none:['Yahaan kuch nahi.','Nothing here.'], seven:['SAAT BAJE','SEVEN O’CLOCK'],
    tags:{clock:[['5:00','5:00'],['7:00','7:00']],strap:[['Baayein kalai','Left wrist'],['Daayein kalai','Right wrist']],khaki:[['Tambe','Tambe'],['Tambe','Tambe']],sai:[['???','???'],['SAI','SAI']]}
  }
  function flip(api) {
    const {frame,controls,button} = api; frame.classList.add('c11-turn')
    const desk = el('div','c11-desk'); desk.append(photo('c11_wood'),el('i')); const table = el('div','c11-table'), shade = el('i','c11-shade'), sheet = el('div','c11-sheet'), pic = el('div','c11-pic'), cam = still(false); pic.append(cam); sheet.append(pic,el('i','c11-gloss')); table.append(shade,sheet); const dust = el('div','c11-dust'); for (let i=0;i<16;i++) { const d = el('i'), a = i/16*6.283; d.style.cssText = '--dx:'+Math.cos(a)*(34+i%5*6)+'cqw;--dy:'+Math.sin(a)*(20+i%4*5)+'cqw;--dl:'+(i%4)*18+'ms'; dust.append(d) }
    const lens = el('div','c11-lens'), pad = el('button','k-pad'); pad.type = 'button'; pad.setAttribute('aria-label',t(api.scene.goal)); frame.append(desk,table,dust,lens,pad)
    const tip = el('p','k-tip',t(api.part.turned ? F.now : F.tip)), help = button('t-choice',F.turn,() => push()); help.hidden = true; controls.append(tip,help)
    let a = api.part.flipped ? 180 : 0, v = 0, side = api.part.flipped ? 1 : 0, drag = null, drive = 0, hush = false, moved = false, airborne = false, was = 0, over = false, first = !api.part.turned, wide = 1, lensTimer
    const parity = () => ((Math.round(a/180)%2)+2)%2
    const size = () => { const w = frame.clientWidth || 390, h = frame.clientHeight || 220; wide = Math.min(w*.885,h*.87*1.4); sheet.style.width = shade.style.width = wide+'px'; sheet.style.setProperty('--u',wide/100+'px'); shade.style.height = wide/1.4+'px' }
    const draw = () => {
      const r = rad(a), up = Math.abs(Math.sin(r)), dir = Math.sin(r) < 0 ? -1 : 1, k = up*dir
      sheet.style.transform = 'translateZ('+up*wide*.09+'px) rotateX('+up*6+'deg) rotateY('+a+'deg)'
      shade.style.transform = 'translate('+k*wide*.10+'px,'+(4+up*wide*.13)+'px) scaleX('+(Math.abs(Math.cos(r))*.94+.06)+')'; shade.style.opacity = .85-up*.42; shade.style.filter = 'blur('+(6+up*22)+'px)'
      // the desk goes with it: this is the floor turning over, not a card trick
      desk.style.transform = 'perspective(150cqw) rotateZ('+k*-7.5+'deg) rotateY('+k*-17+'deg) scale('+(1.18+up*.22)+')'; table.style.transform = 'rotateZ('+k*-3.2+'deg) scale('+(1-up*.05)+')'; frame.style.setProperty('--up',up); sheet.style.setProperty('--sheen',(a%180+180)%180/180)
    }
    const land = hard => {
      const s = parity(); a = Math.round(a/180)*180; v = 0; airborne = false; draw(); if (s === side) { if (hard) { api.sound('step'); api.pulse(false) } if (!side && first && moved) tip.textContent = t(F.heavy); return } side = s; api.save({flipped:!!side}); api.pulse(false)
      if (!side) { api.sound('paper'); tip.textContent = t(F.tip); return }
      if (!first) { api.sound('step'); api.buzz(24); tip.textContent = t(F.now); return }
      first = false; hush = true; api.say(null); tip.textContent = ' '; help.hidden = true; TK.fx.mood('still'); api.sound('slam'); api.buzz([90]); api.shake(); frame.classList.add('hit'); page()?.classList.add('c11-hush')
      // a second in which nothing at all happens. Then the clock speaks.
      api.later(() => { hush = false },1300); api.later(() => { if (over) return; frame.classList.add('says'); if (side) { api.sound('bell'); api.buzz(16) } },3600); api.later(() => { page()?.classList.remove('c11-hush'); if (over) return; api.save({turned:true}); if (side) { tip.textContent = t(F.now); api.say(F.what) } },4600)
    }
    const page = () => frame.closest('.t-page')
    const push = () => { if (hush || over || airborne) return; hide(); help.hidden = true; airborne = true; drive = 1; v = 120; api.sound('whoosh'); if (api.calm || api.fast) { a += 180; drive = 0; land(true) } }
    api.raf(x => {
      const dt = was ? Math.min(.033,(x-was)/1000) : 0; was = x; if (!dt || !airborne && !drag) return; const old = a
      const lean = Math.sin(rad(2*a))
      if (drag) { v += ((drag.goal-a)*70-v*15-lean*240)*dt }                              // it is heavy: it follows late, and wants to fall back
      else if (drive) { v += (drive*620-lean*120)*dt; if (v*drive > 0 && Math.abs(Math.sin(rad(a))) > .97) drive = 0 }
      else v += -lean*(1900+Math.abs(Math.cos(rad(a)))*900)*dt-v*.9*dt
      a += v*dt; const wall = Math.round(old/180)*180, c = Math.cos(rad(a)), c0 = Math.cos(rad(old))
      if (c0*c < 0) { api.sound('whoosh'); api.buzz(14) }
      if (!drag && !drive) { const flat = Math.round(a/180)*180; if ((old-flat)*(a-flat) <= 0 && Math.abs(a-old) < 90 && Math.abs(lean) < .9) return land(Math.abs(v) > 60) }
      draw(); void wall
    })
    // --- what is under the finger: always asked of the true room, through whichever side is up
    const what = (cx,cy) => { const b = pic.getBoundingClientRect(), x = (cx-b.x)/b.width*100, y = 50+(cy-b.y-b.height/2)/(b.width*.5625)*100; if (x < 0 || x > 100 || cy < b.y || cy > b.y+b.height) return null; const q = [side ? x : 100-x,y]; if (far(q,AT.clock) < 10.5) return 'clock'; if (far(q,AT.sai) < 9.5) return 'sai'; if (far(q,AT.strap) < 8 || far(q,AT.hand1) < 7) return 'strap'; if (far(q,AT.hand3) < 7 || toLine(q,AT.arm3) < 6.5) return 'khaki'; return 'none' }
    const hide = () => { clearTimeout(lensTimer); lens.classList.remove('on') }
    const show = k => { const p = k === 'khaki' ? [51,97] : AT[k]; const eye = still(!!side,p,k === 'clock' ? 4.6 : k === 'sai' ? 4.9 : 4.4); eye.classList.add('in-lens'); const box = el('div'); box.append(eye); const q = seen(p,!!side), b = pic.getBoundingClientRect(), f = frame.getBoundingClientRect(), x = (b.x-f.x+q[0]/100*b.width)/f.width*100, y = b.y-f.y+b.height/2+(q[1]-50)*.005625*b.width; lens.replaceChildren(box,el('b',null,t(F.tags[k][side]))); lens.style.left = clamp(x,21,79)+'%'; lens.style.top = clamp(y,f.width*.19,f.height-f.width*.24)+'px'; lens.classList.remove('on'); void lens.offsetWidth; lens.classList.add('on'); clearTimeout(lensTimer); lensTimer = setTimeout(hide,k === 'clock' && side ? 9000 : 2600) }
    const ask = k => {
      if (over || hush || airborne || !k) return; if (k === 'none') { hide(); api.sound('tick'); return api.say(F.none) } show(k); api.sound('click')
      if (!side) { if (k === 'clock') api.say(F.five); else api.say(null); return }
      if (k === 'strap') { if (!frame.classList.contains('patta')) { frame.classList.add('patta'); api.sound('latch'); api.buzz(26); api.save({patta:true}) } tip.textContent = t(F.then); return api.say(F.strap) } if (k === 'khaki') return api.say(F.khaki)
      over = true; page()?.classList.remove('c11-hush'); tip.hidden = true; const wait = k === 'sai' ? 1500 : 0; if (wait) { api.say(F.sai); api.later(() => { hide(); show('clock') },wait) } else api.say(null); api.later(() => { hide(); api.slam(F.seven) },wait+420); api.later(() => api.win(),wait+1700)
    }
    pad.onpointerdown = e => { if (over || hush) return; try { pad.setPointerCapture(e.pointerId) } catch {} drag = {id:e.pointerId,x:e.clientX,y:e.clientY,from:Math.round(a/180)*180,goal:a,t:performance.now(),live:false}; moved = false }
    pad.onpointermove = e => { if (!drag || drag.id !== e.pointerId) return; const dx = e.clientX-drag.x; if (!drag.live) { if (Math.abs(dx) < 9) return; drag.live = moved = true; airborne = true; drive = 0; hide(); api.say(null); api.sound('paper'); api.pulse(760) } drag.goal = clamp(drag.from+dx/(wide*.7)*180,drag.from-178,drag.from+178) }
    pad.onpointerup = pad.onpointercancel = e => { if (!drag || drag.id !== e.pointerId) return; const d = drag; drag = null; if (!d.live) { if (e.type === 'pointerup') ask(what(e.clientX,e.clientY)); return } const gone = a-d.from, want = d.goal-d.from, px = Math.abs(e.clientX-d.x), flick = px >= 44 && px/Math.max(1,performance.now()-d.t) > .22; api.pulse(false); if ((Math.abs(gone) >= 64 || Math.abs(want) >= 74 || flick || Math.abs(want) >= 40 && Math.abs(v) > 110) && (flick || Math.sign(want) === Math.sign(gone || want))) { const s = Math.sign(want); if (Math.abs(gone) < 92) { drive = s; v = s*Math.max(flick ? 210 : 150,Math.abs(v)) } } if (api.calm) { a = d.from+(Math.abs(want) >= 80 ? Math.sign(want)*180 : 0); land(true) } }
    pad.onkeydown = e => { if (['ArrowLeft','ArrowRight'].includes(e.key)) { e.preventDefault(); push() } }
    // the plain button: after two hints, or when nobody has thought of it for a while
    let hints = api.part.hints || 0; const offer = () => { if (!side && !over && !hush) help.hidden = false }, box = page()?.querySelector('.t-help'), asked = e => { if (e.target.closest('button') && ++hints >= 2) offer() }; box?.addEventListener('click',asked); if (hints >= 2) offer(); const slow = setTimeout(offer,api.scene.id === 'flip2' ? 12000 : 45000)
    const again = () => { size(); draw() }; addEventListener('resize',again); size(); draw(); if (side && api.part.turned) { frame.classList.add('says','quiet'); if (api.part.patta) frame.classList.add('patta') }
    return {solve() { drag = null; airborne = false; drive = 0; if (!side) { a = 180; land(true) } hush = false; page()?.classList.remove('c11-hush'); ask('clock') },stop() { removeEventListener('resize',again); clearTimeout(slow); clearTimeout(lensTimer); box?.removeEventListener('click',asked); api.pulse(false); page()?.classList.remove('c11-hush') }}
  }
  TAREEKH.play('c11_mirror', api => (api.data.mode === 'flip' ? flip : find)(api))

  // ================================================================ lunch with one hand: Mummy has the other one
  const KAUR = [[11.89,10.78,14.06,35.34],[12.13,42.53,14.78,32.18],[21.12,60.06,21.45,26.87]]
  TAREEKH.play('c11_roti', api => {
    const {frame,controls,data:d} = api, got = new Set(api.part.got || []); frame.classList.add('c11-khaana')
    const plate = el('div','c11-plate'); plate.append(photo('c11_thali')); const bits = KAUR.map((b,i) => { const n = i ? i === 1 ? photo('c11_kaur2','c11-kaur') : photo('c11_kaur3','c11-kaur') : photo('c11_kaur1','c11-kaur'); n.style.cssText = 'left:'+b[0]+'%;top:'+b[1]+'%;width:'+b[2]+'%;height:'+b[3]+'%'; n.hidden = got.has(i); plate.append(n); return n })
    const hold = el('b','c11-pakad'); hold.append(el('i'),el('span',null,t(d.left))); const pad = el('button','k-pad'); pad.type = 'button'; pad.setAttribute('aria-label',t(api.scene.goal)); frame.append(plate,hold,pad)
    const tip = el('p','k-tip',t(d.tip)), count = el('b','k-count'); controls.append(tip,count)
    // the plate is always 16:9; on a tall picture it is pushed so that roti and achaar stay in view
    const fit = () => { const w = frame.clientWidth || 390, h = frame.clientHeight || 220, W = Math.max(w,h*16/9), H = W*9/16; plate.style.width = W+'px'; plate.style.height = H+'px'; plate.style.left = -clamp(W*.07,0,W-w)+'px'; plate.style.top = (h-H)/2+'px' }
    const where = e => { const b = plate.getBoundingClientRect(); return [(e.clientX-b.x)/b.width*100,(e.clientY-b.y)/b.height*100] }
    const show = () => { count.textContent = got.size+' / 3' }
    const next = p => { let best = -1, far0 = 15; KAUR.forEach((b,i) => { if (got.has(i)) return; const r = Math.hypot(p[0]-b[0]-b[2]/2,(p[1]-b[1]-b[3]/2)*.5625); if (r < far0) { far0 = r; best = i } }); return best }
    let g = null, over = false
    const eat = (i,dip) => { if (got.has(i)) return; got.add(i); api.save({got:[...got]}); const n = bits[i]; n.classList.add('gone'); api.sound('breath'); api.buzz(18); if (dip) api.secret('achaar'); api.say(dip && !api.part.dip ? d.dip : d.says[got.size-1]); if (dip && !api.part.dip) { api.save({dip:true}); api.later(() => api.say(d.says[got.size-1]),2100) } show(); if (got.size >= 3) { over = true; tip.hidden = true; api.later(() => api.win(),dip ? 4300 : 2300) } }
    pad.onpointerdown = e => { if (over) return; if (g) { api.say(d.two); api.buzz([20,30,20]); return } const i = next(where(e)); if (i < 0) { api.sound('tick'); return api.say(d.near) } try { pad.setPointerCapture(e.pointerId) } catch {} g = {id:e.pointerId,i,x:e.clientX,y:e.clientY,off:false}; bits[i].classList.add('held'); api.say(null) }
    pad.onpointermove = e => { if (!g || g.id !== e.pointerId) return; const dx = e.clientX-g.x, dy = e.clientY-g.y, r = Math.hypot(dx,dy), n = bits[g.i]; if (!g.off && r < 34) { n.style.transform = 'translate('+dx*.22+'px,'+dy*.22+'px) rotate('+dx*.05+'deg)'; return } if (!g.off) { g.off = true; n.classList.add('off'); api.sound('paper'); api.buzz(24) } n.style.transform = 'translate('+dx+'px,'+dy+'px) rotate('+clamp(dx*.09,-24,24)+'deg) scale(1.08)' }
    pad.onpointerup = pad.onpointercancel = e => { if (!g || g.id !== e.pointerId) return; const k = g, n = bits[k.i]; g = null; n.classList.remove('held'); if (!k.off) { n.style.transform = ''; if (e.type === 'pointerup') api.say(d.near); return } const p = where(e); eat(k.i,Math.hypot(p[0]-60,(p[1]-83)*.5625) < 13) }
    pad.onkeydown = e => { if (e.key === 'Enter' && !over) { const i = [0,1,2].find(x => !got.has(x)); if (i != null) eat(i) } }
    // her hand tightens now and then
    const squeeze = setInterval(() => { if (!over && !document.hidden) { api.buzz(9); hold.classList.remove('beat'); void hold.offsetWidth; hold.classList.add('beat') } },2600)
    addEventListener('resize',fit); fit(); show(); if (got.size >= 3) api.later(() => api.win(),200)
    return {solve() { for (const i of [0,1,2]) eat(i) },stop() { clearInterval(squeeze); removeEventListener('resize',fit) }}
  })

  // ================================================================ the first hearing: you may not speak, so a paper travels under the desk
  const D = {
    write:['DCP likh rahe hain','The DCP is writing'], look:['DCP dekh rahe hain','The DCP is looking'], slide:['Dabaye rakho: kaagaz sarkega','Hold to slide it across'], freeze:['Hilna mat.','Don’t move.'], pick:['Kaagaz ko Kazi ke haath tak khisakao.','Slide the paper across to Kazi’s hand.']
  }
  TAREEKH.play('c11_parchi', api => {
    const {frame,controls,data:d,button} = api; frame.classList.add('c11-mez'); let over = false, on = null, x = 0, y = 0, drag = null, push = false
    const up = el('div','c11-saamne'); up.append(photo('c11_tambe')); const edge = el('div','c11-kinara'); edge.append(photo('c11_wood')); const nib0 = photo('c11_pen','c11-kalam'); const low = el('div','c11-neeche'); low.append(photo('c11_palm','c11-palm')); const light = el('i','c11-roshni'), eye = el('b','c11-nazar'); eye.append(api.icon('eye'),el('span'))
    frame.append(up,low,edge,nib0,light,eye); const slips = d.cards.map((c,i) => { const b = el('button','c11-slip'); b.type = 'button'; b.dataset.id = c.id; b.append(el('span',null,t(c.tag)),el('i'),el('i'),el('i')); b.style.setProperty('--k',i); frame.append(b); return b })
    const tip = el('p','k-tip',t(D.pick)), list = el('div','k-lines c11-suno'), slide = button('t-choice main c11-sarkao',D.slide); slide.hidden = true; const asked = new Set(api.part.asked || [])
    d.lines.forEach((l,i) => { const b = el('button','k-line'); b.type = 'button'; b.append(el('span',null,t(l.t))); if (asked.has(i)) b.classList.add('pressed'); b.onclick = () => { if (over) return; asked.add(i); api.save({asked:[...asked]}); b.classList.add('pressed'); list.querySelectorAll('.k-line').forEach(q => q.setAttribute('aria-pressed',String(q === b))); api.sound('click'); api.say(l.press) }; list.append(b) }); controls.append(slide,tip,list)
    // --- his eyes. While he writes, the dark under the desk is yours
    let state = 'write', left = 2.6, was = 0, scratch = 0, seed = 5; const rnd = () => (seed = (seed*16807)%2147483647)/2147483647
    const turn = s => { state = s; frame.classList.toggle('looks',s === 'look'); frame.classList.toggle('lifts',s === 'lift'); eye.lastChild.textContent = t(s === 'look' ? D.look : D.write); if (s === 'look') { left = 1.5+rnd()*.7; api.sound('click'); api.buzz(14); if (on != null && x > 4) { api.pulse(520); tip.textContent = t(D.freeze) } } else if (s === 'lift') left = .55; else { left = 2.3+rnd()*1.7; api.pulse(false); tip.textContent = t(D.pick) } }
    const W = () => frame.clientWidth || 390, H = () => frame.clientHeight || 300
    const put = () => { if (on == null) return; slips[on].style.transform = 'translate('+-x+'px,'+y+'px) rotate('+clamp(-x*.03,-9,4)+'deg) scale(1.12)' }
    const home = i => { const b = slips[i]; b.classList.add('back'); b.style.transform = ''; b.classList.remove('up'); setTimeout(() => b.classList.remove('back'),340) }
    const need = i => { const b = slips[i]; return b.offsetLeft+b.offsetWidth*.5-W()*.30 }
    const take = i => { if (over) return; if (on != null && on !== i) home(on); on = i; x = y = 0; slips[i].classList.add('up'); slide.hidden = false; const e = api.evidence(d.cards[i].id); api.say(e.text); api.sound('paper') }
    const caught = () => { push = false; drag = null; const i = on; on = null; slide.hidden = true; slide.classList.remove('on'); api.pulse(false); if (i != null) home(i); frame.classList.add('caught'); api.later(() => frame.classList.remove('caught'),500); api.miss(d.caught) }
    const gave = i => { push = false; drag = null; api.pulse(false); const c = d.cards[i], b = slips[i]; b.classList.add('given'); slide.hidden = true; api.sound('paper'); api.buzz(20)
      if (!c.ok) { on = null; api.later(() => { b.classList.remove('given'); home(i) },700); return api.miss(c.why) }
      over = true; frame.classList.remove('looks','lifts'); frame.classList.add('done'); eye.hidden = tip.hidden = list.hidden = true; const out = api.copy(d.win); out.classList.add('k-out'); [...out.children].forEach(q => q.classList.add('in')); api.later(() => { api.say(null); api.sound('breath'); controls.append(out); const n = button('t-choice main k-next',TK.words.next,() => api.win()); controls.append(n); n.scrollIntoView({block:'nearest'}) },700) }
    api.raf(q => {
      const dt = was ? Math.min(.05,(q-was)/1000) : 0; was = q; if (over || !dt) return
      left -= dt; if (state === 'write') { scratch -= dt; if (scratch < 0) { scratch = .16+rnd()*.24; if (rnd() < .7) api.sound('type') } } if (left <= 0) turn(state === 'write' ? 'lift' : state === 'lift' ? 'look' : 'write')
      if (push && on != null) { if (state === 'look' && left < 1.9) return caught(); x += dt*need(on)/2.6; y = Math.sin(x/19)*2; put(); if (x >= need(on)) gave(on) }
    })
    slips.forEach((b,i) => {
      b.onpointerdown = e => { if (over || push) return; e.preventDefault(); try { b.setPointerCapture(e.pointerId) } catch {} take(i); drag = {id:e.pointerId,x:e.clientX,y:e.clientY,px:e.clientX,py:e.clientY,t:performance.now(),x0:x} }
      b.onpointermove = e => { if (!drag || drag.id !== e.pointerId || on !== i) return; const step = Math.hypot(e.clientX-drag.px,e.clientY-drag.py), now = performance.now(), v = step/Math.max(8,now-drag.t); if (state === 'look') { drag.slip = (drag.slip || 0)+step; if (drag.slip > 16 && x > 4) return caught() } else drag.slip = 0; drag.px = e.clientX; drag.py = e.clientY; drag.t = now; if (state === 'write' && v > W()*.0026 && left > .3) { left = .12 }                      // too fast: paper rustles, he looks up
        x = clamp(drag.x0+drag.x-e.clientX,-6,W()); y = clamp(e.clientY-drag.y,-H()*.09,H()*.06); put(); if (x >= need(i)) gave(i) }
      b.onpointerup = b.onpointercancel = e => { if (!drag || drag.id !== e.pointerId) return; const moved = x > 14; drag = null; if (on === i && !over && moved) { on = null; slide.hidden = true; home(i); x = 0 } }
      b.onkeydown = e => { if (e.key === 'Enter') { e.preventDefault(); take(i) } }
    })
    const stop = () => { push = false; slide.classList.remove('on') }
    slide.onpointerdown = e => { if (over || on == null) return; try { slide.setPointerCapture(e.pointerId) } catch {} push = true; slide.classList.add('on'); api.say(null) }; slide.onpointerup = slide.onpointercancel = stop; slide.oncontextmenu = e => e.preventDefault(); slide.onkeydown = e => { if (e.key === 'Enter' && !e.repeat) push = true }; slide.onkeyup = stop
    turn('write'); return {solve() { if (over) return controls.querySelector('.k-next')?.click(); const i = d.cards.findIndex(c => c.ok); take(i); gave(i); setTimeout(() => controls.querySelector('.k-next')?.click(),api.fast ? 120 : 1500) },stop() { api.pulse(false) }}
  })

  // ================================================================ nine seconds: your finger on his wrist while the film runs
  TAREEKH.play('c11_nine', api => {
    const {frame,controls,data:d} = api, Z = 1.24, look = [42,50]; frame.classList.add('c11-nine')
    const box = el('div','c11-still'), cam = el('div','c11-cam'), r = room(true); cam.append(r); const on = camera(cam,look,Z); box.append(cam,el('i','c11-bevel far')); const veil = el('i','c11-veil'), ringEl = el('div','c11-ring on'), stamp = el('b','k-when rec','00:09'), pad = el('button','k-pad'); ringEl.append(el('i')); pad.type = 'button'; pad.setAttribute('aria-label',t(d.label)); frame.append(box,veil,ringEl,stamp,pad)
    const [sx,sy] = on(AT.strap); ringEl.style.left = sx+'%'; ringEl.style.top = 'calc(50% + '+sy+'cqw)'
    const tip = el('p','c11-say',t(d.label)); frame.insertBefore(tip,pad); let p = 0, down = false, was = 0, over = false, mark = 0, jolt = 0
    const ease = x => { x = clamp(x,0,1); return x*x*(3-2*x) }, cues = [[10,'water'],[11,'click'],[11.05,'door'],[16,'glass']]
    const paint = () => { const s = 9+p*9, k = ease((s-10.55)/.5)*(1-ease((s-13.3)/.9)), j = s > 11 && s < 12.4 ? Math.exp(-(s-11)*3.4)*Math.sin((s-11)*26) : 0; r.arm.style.transform = 'translate('+(1-k)*46+'%,'+(1-k)*22+'%)'; camera(cam,[look[0]+j*1.7,look[1]+j*1.1],Z); veil.style.opacity = s > 11 && s < 14 ? .30*(1-ease((s-13)/1)) : 0; ringEl.style.setProperty('--p',p); stamp.textContent = '00:'+String(Math.min(18,Math.floor(s+.001))).padStart(2,'0'); while (cues[mark] && s >= cues[mark][0]) { api.sound(cues[mark][1]); if (mark === 1) { api.buzz(26); if (!jolt++) api.shake() } mark++ } }
    const drop = () => { if (!down || over) return; down = false; ringEl.classList.remove('hold'); tip.classList.remove('off'); api.pulse(false); if (p > .03) { p = Math.max(0,p-.34); mark = cues.findIndex(c => c[0] > 9+p*9); if (mark < 0) mark = cues.length; api.miss(d.slip) } paint() }
    const end = () => { if (over) return; over = true; down = false; p = 1; mark = cues.length; paint(); api.pulse(false); tip.remove(); ringEl.classList.remove('hold'); ringEl.classList.add('done'); api.sound('breath'); api.win() }
    const inside = e => { const b = frame.getBoundingClientRect(), w = b.width; return Math.hypot(e.clientX-b.x-sx/100*w,e.clientY-b.y-b.height/2-sy/100*w) < w*.17 }
    pad.onpointerdown = e => { if (over) return; if (!inside(e)) { api.sound('tick'); ringEl.classList.remove('call'); void ringEl.offsetWidth; ringEl.classList.add('call'); return } try { pad.setPointerCapture(e.pointerId) } catch {} down = true; was = 0; tip.classList.add('off'); ringEl.classList.add('hold'); api.say(null); api.pulse(820); api.buzz(12) }
    pad.onpointermove = e => { if (down && !inside(e)) drop() }; pad.onpointerup = pad.onpointercancel = drop; pad.oncontextmenu = e => e.preventDefault(); pad.onkeydown = e => { if (e.key === 'Enter' && !e.repeat && !over) { down = true; was = 0; ringEl.classList.add('hold') } }; pad.onkeyup = e => { if (e.key === 'Enter') drop() }
    paint(); if (api.part.solved) { p = 1; mark = 9; paint() }
    api.raf(x => { if (down) { if (was) { p += Math.min(.05,(x-was)/1000)/d.sec; paint() } was = x; if (p >= 1) end() } })
    return {solve() { end() },stop() { api.pulse(false) }}
  })

  // ================================================================ the butter paper: trace the S, then lay it on other people's writing
  const B = {
    trace:['S par ungli chalao. Upar se shuru karo.','Trace the S. Start at the top.'], lay:['Butter paper khisakao aur S par rakho.','Slide the butter paper over the S.'], flip:['Palto','Flip it'], put:['Milao','Compare'], wrong:['Ulta pada hai.','It’s the wrong way round.'], pick:['Kiski likhaai se milaaogi?','Whose writing will you try?'], same:['EK HI HAATH','THE SAME HAND'],
    head:['Ira Deshmukh · 2026','Ira Deshmukh · 2026'], job:['Adv. M. Sahay ka office. Junior ki jagah.','Office of Adv. M. Sahay. Junior.'], by:['Sifarish','Recommended by'], mine:['Mera note: ek baar bolti hai, dohraati nahi. Rakh lo. - M.S.','My note: says it once, never repeats it. Hire her. - M.S.'],
    notes:[{id:'kazi',t:['Kazi ki chitthi','Kazi’s note'],why:['Poonchh hi nahi hai.','No tail on this one.']},{id:'tambe',t:['Tambe ka naksha','Tambe’s sketch'],why:['Kaanpta hua S. Ye nahi.','A shaky S. Not this.']},{id:'phool',t:['Subah ka phool','The flower'],ok:true},{id:'mini',t:['Mini ka dabba','Mini’s lunchbox'],why:['Mini ka S gol hai. Pencil se.','Mini’s S is round. And in pencil.']}]
  }
  const U = .18, TX = 25.5                                  // one unit of the S in cqw, and where every S waits for the paper
  const TOP = f => (f.clientHeight/f.clientWidth*50)-10     // its height, in cqw from the top of the picture
  const paperS = () => { const g = svg('svg',{class:'c11-pen',viewBox:'-30 -12 452 146'}); return g }
  TAREEKH.play('c11_trace', api => {
    const {frame,controls,button} = api; let step = api.part.step || 1, far0 = api.part.far || 0, which = api.part.which ?? null, back = api.part.back ?? true, pos = null, over = false, busy = false; frame.classList.add('c11-tracing')
    const place = (n,x,y) => { n.style.left = x+'cqw'; n.style.top = y+'cqw'; return n }, ty = TOP(frame)
    const under = el('div','c11-under'), sheet = el('div','c11-butter'), turn = el('div','c11-turned'); frame.append(under,sheet); sheet.append(turn); for (let i=0;i<5;i++) turn.append(el('i','spot'+i))
    const pen = paperS(), guide = svg('path',{class:'guide',d:'M'+STROKE.map(p => p[0].toFixed(1)+' '+p[1].toFixed(1)).join('L')},pen), inkp = svg('path',{fill:'#1d1b20',opacity:.9},pen), dot = svg('circle',{r:7,class:'dot'},pen); turn.append(pen)
    const pad = el('button','k-pad'); pad.type = 'button'; pad.setAttribute('aria-label',t(api.scene.goal)); frame.append(pad); const tip = el('p','k-tip'); controls.append(tip)
    const ink = () => { inkp.setAttribute('d',far0 > 0 ? nib(STROKE,far0+1,8) : ''); const p = STROKE[Math.min(STROKE.length-1,far0)]; dot.setAttribute('cx',p[0]); dot.setAttribute('cy',p[1]); dot.style.display = guide.style.display = step === 1 ? '' : 'none' }
    // the sheet is 92 x 40 cqw; the middle of its S lies at 18,15 from its corner (or 74,15 once it is turned over)
    const SW = 92, SX = 18, SY = 15, sAt = () => back ? SW-SX : SX
    const move = (x,y,soft) => { pos = [x,y]; sheet.style.transition = soft ? 'transform .32s cubic-bezier(.3,.1,.2,1)' : 'none'; sheet.style.transform = 'translate('+x+'cqw,'+y+'cqw) rotate('+(step === 1 ? 0 : -.8)+'deg)' }
    const face = soft => { turn.style.transition = soft && !api.fast ? 'transform .46s cubic-bezier(.4,0,.3,1)' : 'none'; turn.style.transform = 'rotateY('+(back && step === 2 ? 180 : 0)+'deg)' }
    const sheetSize = () => { const u = U; pen.style.width = 452*u+'cqw'; pen.style.left = SX-(S_MID[0]+30)*u+'cqw'; pen.style.top = SY-(S_MID[1]+12)*u+'cqw' }
    // --- 1 · the old typed page
    const page1 = () => { const p = el('div','c11-typed'); const flat = ty < 22; if (!flat) p.append(el('b',null,t(B.head)),el('em',null,t(B.mine))); if (ty > 31) p.insertBefore(el('span',null,t(B.job)),p.lastChild); p.append(place(el('small',null,(flat ? t(B.head)+' · ' : '')+t(B.by)),6,Math.max(1,ty-18.500))); const s = photo('c11_sign','c11-sign'), k = U/1.55; place(s,TX-(S_MID[0]*1.55+175)*k,ty-(S_MID[1]*1.55+65)*k).style.width = 900*k+'cqw'; const g = svg('svg',{class:'c11-pen',viewBox:'-30 -12 452 146'}); penS(g,0,0,1); g.style.cssText = 'width:'+452*U+'cqw;left:'+(TX-(S_MID[0]+30)*U)+'cqw;top:'+(ty-(S_MID[1]+12)*U)+'cqw'; under.replaceChildren(p,s,g) }
    const follow = e => { const b = pen.getBoundingClientRect(), k = 452/b.width, x = (e.clientX-b.x)*k-30, y = (e.clientY-b.y)*k-12, reach = 40; let best = -1; for (let i=far0;i<Math.min(STROKE.length,far0+30);i++) if (Math.hypot(STROKE[i][0]-x,STROKE[i][1]-y) < reach) best = i; if (best > far0) { const was = far0; far0 = best; if (Math.floor(was/9) !== Math.floor(far0/9)) { api.sound('type'); api.buzz(5) } ink(); if (far0 >= STROKE.length-4) lift() } }
    const lift = () => { if (step !== 1) return; far0 = STROKE.length-1; step = 2; back = true; api.save({step,far:far0,back}); ink(); api.sound('paper'); api.buzz(24); busy = true; const go = () => { busy = false; compare(true) }; if (api.fast) go(); else { sheet.classList.add('lift'); api.later(() => { sheet.classList.remove('lift'); go() },520) } }
    // --- 2 · other people's writing
    const strip = el('div','c11-notes'), row = el('div','k-two'); const cards = B.notes.map((n,i) => { const b = el('button','c11-note '+n.id); b.type = 'button'; b.append(el('i'),el('span',null,t(n.t))); b.onclick = () => choose(i); strip.append(b); return b })
    const flipb = button('t-choice',B.flip,() => turnIt()), putb = button('t-choice main',B.put,() => lay()); row.append(flipb,putb)
    const rest = soft => move(4,Math.max(ty+14,frame.clientHeight/frame.clientWidth*100-33),soft)
    const compare = soft => { frame.classList.add('two'); frame.closest('.t-page')?.classList.add('c11-lay'); if (!strip.isConnected) controls.append(strip,row); tip.textContent = t(which == null ? B.pick : B.lay); face(soft); if (which == null) { under.replaceChildren(photo('c11_wood')); row.hidden = true } else page2(); rest(soft) }
    const page2 = () => {
      const n = B.notes[which], box = el('div','c11-sample '+n.id), en = TK.lang === 'en'; cards.forEach((b,i) => b.setAttribute('aria-pressed',String(i === which))); row.hidden = false
      if (n.id === 'phool') { const c = card(), k = U; place(c,TX-(664+S_MID[0])*k,ty-(148+S_MID[1])*k).style.width = 1400*k+'cqw'; box.append(c) }
      else { const im = n.id === 'kazi' ? en ? photo('c11_kazi_en') : photo('c11_kazi_hi') : n.id === 'mini' ? en ? photo('c11_mini_en') : photo('c11_mini_hi') : photo('c11_switch'), k = n.id === 'kazi' ? .098 : .104; place(im,TX-200*k,ty-150*k).style.width = 900*k+'cqw'; if (n.id === 'tambe') { const g = svg('svg',{viewBox:'0 0 100 92',class:'c11-sw'}); pencil(g,rect(60,34,20,26),3,.9); pencil(g,rect(66,40,8,13),4,.8); pencil(g,[[68,44],[72,49]],6,.8); pencil(g,[[70,60],[70,90]],7,.7); pencil(g,[[4,74],[96,72]],8,.9); box.append(g) } if (n.id === 'mini') box.append(place(el('i','sticker'),TX-15,ty-15)); box.append(im) }
      under.replaceChildren(box)
    }
    const choose = i => { if (over || busy) return; which = i; api.save({which}); api.sound('paper'); api.say(null); tip.textContent = t(B.lay); page2(); rest(true) }
    const turnIt = () => { if (over || busy || step !== 2) return; back = !back; api.save({back}); api.sound('paper'); api.buzz(16); face(true) }
    const lay = () => { if (over || busy || which == null) return; busy = true; move(TX-sAt(),ty-SY,true); const go = () => { busy = false; judge() }; if (api.fast) go(); else api.later(go,360) }
    const judge = () => { const n = B.notes[which]; if (!n.ok) { api.miss(n.why); return api.later(() => rest(true),500) } if (back) { api.miss(B.wrong); return api.later(() => rest(true),900) } over = true; move(TX-sAt(),ty-SY,true); tip.hidden = strip.hidden = row.hidden = true; api.say(null); api.sound('latch'); api.buzz([18,40,30]); frame.classList.add('match'); api.later(() => { api.sound('sting'); api.slam(B.same) },620); api.later(() => api.win(),1900) }
    let grab = null
    pad.onpointerdown = e => { if (over || busy) return; try { pad.setPointerCapture(e.pointerId) } catch {} if (step === 1) { grab = true; return follow(e) } if (which == null) return; grab = {x:e.clientX,y:e.clientY,at:[...pos],t:performance.now()}; sheet.classList.add('held') }
    pad.onpointermove = e => { if (!grab) return; if (step === 1) return follow(e); if (grab === true) return; const k = 100/frame.clientWidth; move(clamp(grab.at[0]+(e.clientX-grab.x)*k,-70,70),clamp(grab.at[1]+(e.clientY-grab.y)*k,-26,90)) }
    pad.onpointerup = pad.onpointercancel = e => { const g = grab; grab = null; sheet.classList.remove('held'); if (!g || g === true || step !== 2) return; const dx = e.clientX-g.x, fast = performance.now()-g.t < 240 && Math.abs(dx) > 60; if (fast && Math.hypot(pos[0]+sAt()-TX,pos[1]+SY-ty) > 9) { rest(true); return turnIt() } if (Math.hypot(pos[0]+sAt()-TX,pos[1]+SY-ty) < 8) { api.save({pos}); judge() } }
    pad.onkeydown = e => { if (e.key === 'Enter') { if (step === 1) { far0 = Math.min(STROKE.length-1,far0+14); ink(); if (far0 >= STROKE.length-4) lift() } else lay() } }
    sheetSize(); page1(); ink(); tip.textContent = t(B.trace); move(TX-SX,ty-SY); if (step === 2) compare(false)
    return {solve() { if (step === 1) { step = 2; far0 = STROKE.length-1; api.save({step,far:far0,back}); ink(); compare(false) } busy = false; if (which !== 2) choose(2); if (back) turnIt(); busy = false; lay() }}
  })
})()
