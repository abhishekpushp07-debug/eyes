// Chapter 9 · the crate you can hold, and the hand you close.
;(() => {
  'use strict'
  const TK = TAREEKH, el = TK.el
  const cache = {}, open = new Set(), pic = id => cache[id] ||= Object.assign(new Image(),{decoding:'async',onload:() => open.forEach(f => f()),src:TK.asset('art',id) || ''}) // a late picture is painted when it arrives
  const ok = i => i.complete && i.naturalWidth > 0
  const clamp = (v,a = 0,b = 1) => Math.max(a,Math.min(b,v)), mix = (a,b,k) => a+(b-a)*k, ease = k => k*k*(3-2*k)
  // A canvas that always has the size of its box. draw() is called after every change of size.
  const canvas = (api,box,draw) => {
    const cv = el('canvas','c9-cv'), g = cv.getContext('2d'), o = {cv,g,w:1,h:1,dpr:1}; box.append(cv)
    const size = () => { const w = box.clientWidth, h = box.clientHeight; if (!w || !h || w === o.w && h === o.h) return; o.w = w; o.h = h; o.dpr = Math.min(2,window.devicePixelRatio || 1); cv.width = Math.round(w*o.dpr); cv.height = Math.round(h*o.dpr); draw() }
    const again = () => { if (box.isConnected && o.w > 1) draw(); else if (!box.isConnected) open.delete(again) }, ro = new ResizeObserver(size); ro.observe(box); open.add(again); o.stop = () => ro.disconnect()
    return o
  }

  // ================= Ira's hand =================
  // One photograph (1672 x 941), taken apart: the palm, and thirteen steps of closing for each finger.
  // FRAMES[finger][step] = place in the sheet, size, place on the hand (photo x .6). JOINTS = tip, two joints, knuckle (photo).
  const FRAMES = [[[1076,1302,322,121,109,195],[231,1139,295,160,136,155],[0,763,253,194,177,120],[334,537,200,219,230,94],[767,291,159,235,271,78],[616,291,149,237,292,75],[1618,291,204,226,300,84],[1378,537,244,204,304,104],[821,959,263,170,311,132],[1312,1139,265,153,318,148],[392,1302,252,143,324,158],[646,1302,229,132,330,169],[877,1302,197,131,336,170]],[[1363,763,373,180,52,211],[0,537,332,224,93,167],[1416,0,276,258,148,132],[372,0,209,280,215,110],[0,0,165,289,258,100],[167,0,203,282,272,106],[937,0,253,262,284,125],[1146,291,289,230,296,154],[255,763,306,194,307,187],[0,959,304,178,317,203],[1444,959,282,162,328,219],[528,1139,250,159,336,222],[780,1139,216,157,338,224]],[[1086,959,356,166,74,273],[1052,537,324,206,105,232],[335,291,279,238,150,200],[1192,0,222,259,207,178],[583,0,179,268,250,169],[764,0,171,263,276,173],[1694,0,218,246,287,188],[536,537,253,219,299,213],[857,763,271,187,311,241],[306,959,274,175,321,253],[1728,959,260,162,331,266],[1579,1139,230,153,341,275],[1811,1139,204,152,343,276]],[[998,1139,312,155,148,339],[563,763,292,189,168,304],[791,537,259,217,201,276],[928,291,216,235,245,257],[0,291,177,244,284,247],[179,291,154,241,308,249],[1437,291,179,227,324,262],[1624,537,212,202,334,284],[1130,763,231,182,344,303],[582,959,237,172,353,313],[0,1139,229,161,362,324],[0,1302,208,152,371,333],[210,1302,180,150,379,335]]]
  const JOINTS = [[[[220,374],[392,409],[524,437],[654,442]],[[267,297],[410,374],[527,425],[654,441]],[[339,233],[437,342],[531,415],[655,440]],[[429,186],[471,316],[537,404],[655,439]],[[530,159],[511,295],[544,394],[655,439]],[[632,155],[554,281],[552,385],[655,438]],[[726,172],[597,275],[561,376],[655,437]],[[804,208],[640,276],[572,368],[655,436]],[[860,259],[679,283],[583,361],[656,436]],[[890,318],[712,296],[595,355],[656,435]],[[893,379],[738,314],[608,350],[656,434]],[[871,436],[757,335],[621,346],[657,433]],[[827,483],[767,358],[634,344],[657,433]]],[[[126,402],[300,462],[469,530],[639,568]],[[196,320],[334,419],[476,516],[639,567]],[[292,256],[379,383],[484,503],[640,566]],[[406,215],[432,356],[494,491],[640,566]],[[529,199],[491,338],[506,479],[640,565]],[[650,209],[553,330],[519,468],[641,564]],[[759,243],[613,332],[534,459],[641,564]],[[848,295],[669,343],[550,451],[642,563]],[[909,362],[718,363],[567,444],[642,562]],[[940,435],[759,389],[584,439],[643,562]],[[940,507],[788,419],[603,435],[643,561]],[[911,571],[806,452],[622,432],[644,560]],[[859,622],[813,484],[641,431],[645,560]]],[[[161,504],[329,562],[479,614],[654,654]],[[214,428],[353,523],[484,600],[654,653]],[[294,368],[386,489],[491,586],[654,652]],[[392,329],[429,462],[500,573],[654,651]],[[500,312],[477,443],[511,562],[654,651]],[[610,319],[529,433],[523,551],[655,650]],[[712,348],[582,432],[537,541],[655,649]],[[797,394],[634,439],[552,533],[655,649]],[[860,453],[681,453],[569,527],[656,648]],[[896,517],[721,473],[586,521],[656,647]],[[904,581],[754,497],[605,517],[657,647]],[[887,638],[778,524],[623,515],[657,646]],[[847,683],[792,552],[642,514],[657,645]]],[[[283,610],[433,665],[560,699],[704,737]],[[318,544],[445,631],[563,687],[704,736]],[[377,491],[467,601],[567,676],[705,735]],[[454,456],[497,577],[574,665],[705,735]],[[542,441],[532,559],[582,655],[706,734]],[[633,447],[573,548],[591,646],[706,733]],[[720,470],[616,544],[602,638],[707,733]],[[796,510],[659,547],[614,631],[707,732]],[[854,559],[700,557],[628,625],[708,732]],[[891,614],[737,572],[642,621],[708,731]],[[905,669],[769,592],[657,618],[709,731]],[[898,717],[794,614],[673,616],[709,730]],[[871,755],[812,637],[689,615],[710,730]]]]
  const STEP = .075, S = .6
  const step = c => clamp(Math.round(c/STEP),0,12)
  const palm = g => { const p = pic('c09_palm'); if (ok(p)) g.drawImage(p,0,0,1672,941) }
  const fingers = (g,curl) => { const a = pic('c09_fingers'); if (ok(a)) curl.forEach((c,i) => { const [x,y,w,h,px,py] = FRAMES[i][step(c)]; g.drawImage(a,x,y,w,h,px/S,py/S,w/S,h/S) }) }
  const quilt = g => { const q = pic('c09_quilt'); if (ok(q)) g.drawImage(q,1150,-260,330,1620) }

  // ---------- step 1: the phone, her palm, her fingers, your answer
  const round = (g,x,y,w,h,r) => { g.beginPath(); g.roundRect(x,y,w,h,r) }
  const spell = (node,text) => { // letters that can go one by one, words that do not break
    const all = []; node.replaceChildren()
    text.split(' ').forEach((w,i,a) => { const n = el('span','c9-w'); n.setAttribute('aria-hidden','true'); for (const ch of w) { const l = el('i',null,ch); n.append(l); all.push(l) } node.append(n); if (i < a.length-1) node.append(' ') })
    return all
  }
  function give(api) {
    const {frame,controls,data:d,t,part} = api, face = 'face-kadam'
    const FIST = [.84,.84,.82,.8], HELD = [.7,.72,.74,.76], REST = {x:905,y:612,a:4}, PW = 372, PH = 690, SQ = .73
    let phase = part.phase || 'give', n = part.round || 0, closed = part.closed || [0,0,0,0], lost = part.lost || [], auto = false, over = false
    let X0 = 52, Y0 = 0, VW = 1340, VH = 1200, k = .3, home = {x:260,y:980,a:-9}
    const cam = canvas(api,frame,() => {
      const a = cam.w/cam.h; VW = clamp(880*a,1340,1620); VH = VW/a; X0 = 1392-VW; Y0 = VH > 900 ? 64-(VH-900)*.3 : 64; k = cam.w/VW
      const was = home; home = {x:X0+218,y:Y0+VH-226,a:-9}; if (p.x === was.x && p.y === was.y) Object.assign(p,home); aim = near(aim,was) ? {...home} : aim; paint(0)
    })
    const near = (a,b) => Math.abs(a.x-b.x) < 1 && Math.abs(a.y-b.y) < 1
    let p = {...home}, aim = {...home}, curl = [.3,.34,.38,.42], lit = 1, level = 0, flat = false, last = 0, clock = 71, sway = 0
    const pad = el('button','k-pad c9-pad'); pad.type = 'button'
    const sub = el('div','c9-sub'); sub.setAttribute('aria-live','polite'); frame.append(pad,sub)
    const tip = el('p','k-tip c9-tip'), box = el('div','c9-answers'); controls.append(tip,box)
    const keep = () => api.save({phase:phase === 'out' ? 'round' : phase === 'ask' ? 'close' : phase,round:n,closed,lost})
    const lines = () => frame.closest('.t-page')?.classList.add('c9-given')
    const wait = (fn,ms) => api.later(fn,auto ? Math.min(ms,80) : ms)
    const speak = (pair,who) => { sub.replaceChildren(); if (!pair) return sub.classList.remove('on'); const x = t(pair), i = x.indexOf('|'); if (i > 0) sub.append(el('b',null,who || x.slice(0,i))); sub.append(el('span',null,x.slice(i+1))); sub.classList.remove('on'); void sub.offsetWidth; sub.classList.add('on') }
    const voice = () => { level = 1; api.sound('voice') }
    const say = pair => { tip.textContent = pair ? t(pair) : ''; tip.hidden = !pair; pad.setAttribute('aria-label',pair ? t(pair) : t(api.scene.goal)) }
    const flag = pair => { const g = frame.closest('.t-page')?.querySelector('.t-goal'), x = g?.querySelector('span'); if (!x || !pair || x.textContent === t(pair)) return; x.textContent = t(pair); g.hidden = false; if (!api.calm && !api.fast) g.animate([{opacity:.15},{opacity:1}],{duration:320}) } // it says what the thumb is about to do, not what was meant

    // ---- what the hands do
    const reach = () => Math.hypot(p.x-REST.x,p.y-REST.y), whole = () => Math.hypot(home.x-REST.x,home.y-REST.y)
    const land = () => {
      if (phase !== 'give') return
      phase = 'ask'; lines(); aim = {...REST}; if (auto) Object.assign(p,REST); drag = null; api.buzz(12); api.sound('click'); say(null); keep()
      wait(() => { voice(); speak(d.rounds[0].ask); wait(() => { phase = 'close'; flag(d.goals.close); say(d.close); keep() },650) },900)
    }
    const shut = i => {
      if (phase !== 'close' || closed[i] >= 1) return
      closed[i] = 1; if (hold && hold.i === i) hold.i = -1; api.buzz(16); api.sound('latch'); keep()
      if (closed.every(x => x >= 1)) { phase = 'take'; hold = null; say(null); keep(); if (auto) wait(slide,80); else wait(() => { if (phase === 'take') { flag(d.goals.take); say(d.take) } },700) }
    }
    let gone = 0, from = {...REST}, pull = null
    const slide = () => { if (phase !== 'take') return; phase = 'out'; from = {...p}; pull = null; say(null); api.say(null); speak(null); keep(); gone = performance.now(); api.sound('paper'); api.buzz(45); wait(() => { gone = 0; Object.assign(p,home); aim = {...home}; phase = 'round'; keep(); ask() },1500) }

    // ---- thumb on the picture
    let drag = null, hold = null
    const spot = e => { const b = cam.cv.getBoundingClientRect(); return {x:X0+(e.clientX-b.x)/b.width*VW,y:Y0+(e.clientY-b.y)/b.height*VH} }
    const seg = (q,a,b) => { const dx = b[0]-a[0], dy = b[1]-a[1], u = clamp(((q.x-a[0])*dx+(q.y-a[1])*dy)/(dx*dx+dy*dy || 1)); return Math.hypot(q.x-a[0]-u*dx,q.y-a[1]-u*dy) }
    const lane = (q,i) => { const j = JOINTS[i][0]; return Math.min(seg(q,j[0],j[1]),seg(q,j[1],j[2]),seg(q,j[2],j[3])) } // the finger where it lay open: that is where the thumb is
    const which = q => { let best = -1, far = 165; JOINTS.forEach((_,i) => { if (closed[i] >= 1) return; const m = lane(q,i); if (m < far) { far = m; best = i } }); return best }
    pad.onpointerdown = e => {
      e.preventDefault(); try { pad.setPointerCapture(e.pointerId) } catch {}
      const q = spot(e)
      if (phase === 'give') { if (Math.abs(q.x-p.x) < PW/2+70 && Math.abs(q.y-p.y) < PH*SQ/2+70) { drag = {x:p.x-q.x,y:p.y-q.y}; api.buzz(6) } else { tip.classList.remove('c9-nudge'); void tip.offsetWidth; tip.classList.add('c9-nudge') } }
      else if (phase === 'close') hold = {i:which(q),x:e.clientX,y:e.clientY}
      else if (phase === 'take' && Math.abs(q.x-p.x) < PW/2+150 && Math.abs(q.y-p.y) < PH*SQ/2+150) { pull = q; api.buzz(8) }
    }
    pad.onpointermove = e => {
      const q = spot(e)
      if (drag) { aim = {x:clamp(q.x+drag.x,X0+120,1290),y:clamp(q.y+drag.y,Y0+190,Y0+VH-90),a:0}; aim.a = mix(home.a,REST.a,1-clamp(Math.hypot(aim.x-REST.x,aim.y-REST.y)/whole())) }
      if (pull) { const dx = q.x-pull.x, dy = q.y-pull.y, far = Math.hypot(dx,dy); aim = {x:REST.x+dx*.22,y:REST.y+dy*.22,a:REST.a-dx*.012}; strain = clamp(far/210); if (far > 210) slide() } // her fingers hold on: the phone gives a fifth of what the thumb asks, then it goes
      if (hold) {
        const dx = e.clientX-hold.x, dy = e.clientY-hold.y; hold.x = e.clientX; hold.y = e.clientY
        let i = which(q)
        if (hold.i < 0) hold.i = i
        else if (i >= 0 && i !== hold.i && closed[hold.i] < 1 && lane(q,i) < lane(q,hold.i)-34) { const old = hold.i; if (closed[old] >= .6) shut(old); else closed[old] = 0; hold.i = i }
        i = hold.i
        if (i >= 0 && closed[i] < 1) { closed[i] = clamp(closed[i]+(dx+Math.abs(dy)*.9)/40); if (closed[i] >= 1) { closed[i] = .99; shut(i) } }
      }
    }
    pad.onpointerup = pad.onpointercancel = () => { drag = null; if (pull) { pull = null; strain = 0; aim = {...REST}; api.say(d.grip) } if (hold) { const i = hold.i; hold = null; if (i >= 0 && closed[i] < 1) { if (closed[i] >= .6) shut(i); else closed[i] = 0 } } }
    pad.oncontextmenu = e => e.preventDefault()
    pad.onkeydown = e => { if (e.key !== 'Enter' && e.key !== ' ') return; e.preventDefault(); if (phase === 'give') { aim = {...REST}; wait(land,500) } else if (phase === 'close') shut(closed.findIndex(x => x < 1)); else if (phase === 'take') slide() }

    // ---- two answers: one that will not stay, one that has to be held
    let now = null, quiet = [], strain = 0, stir = 0
    const hush = () => { quiet.forEach(clearTimeout); quiet = [] }
    const ask = () => {
      const r = d.rounds[n]; lines(); flag(d.goals.round); frame.closest('.t-page')?.classList.add('c9-busy'); box.replaceChildren(); speak(r.ask); hush()
      const truth = api.button('t-choice c9-truth',r.truth,() => tryTruth()), lie = el('button','c9-lie'); lie.type = 'button'; truth.setAttribute('aria-label',t(r.truth)); lie.setAttribute('aria-label',t(r.lie))
      const a = spell(truth.firstChild,t(r.truth)), word = el('span'), b = spell(word,t(r.lie)); lie.append(word,el('small',null,t(d.press)))
      now = {truth,lie,a,b,mode:null,fill:0,rub:0,q:0,held:false,done:false,r}
      if (lost[n]) { now.mode = 'gone'; box.append(lie) } else box.append(truth,lie)
      lie.onpointerdown = e => { if (now.done) return; try { lie.setPointerCapture(e.pointerId) } catch {} press() }
      lie.onpointerup = lie.onpointercancel = () => release(); lie.oncontextmenu = e => e.preventDefault()
      lie.onkeydown = e => { if (e.key === 'Enter' && !e.repeat) press() }; lie.onkeyup = e => { if (e.key === 'Enter') release() }
      box.scrollIntoView({block:'nearest',behavior:'instant'})
      if (!auto) quiet = [api.later(() => { voice(); speak(d.silence[0]) },6000),api.later(() => { voice(); speak(d.silence[1]) },12000)]
      if (api.fast) { hush() }
    }
    const tryTruth = () => { if (!now || now.mode || now.done) return; hush(); now.mode = 'fill'; now.truth.classList.add('try'); api.sound('click'); api.buzz(8) }
    const press = () => { hush(); now.held = true; now.lie.classList.add('on'); api.buzz(10); if (n > 0) api.pulse(620) }
    const release = () => { if (!now?.held) return; now.held = false; now.lie.classList.remove('on'); api.pulse(false); if (!now.done) { speak(d.let); api.later(() => { if (now && !now.held && !now.done) speak(now.r.ask) },1500) } }
    const told = () => {
      if (!now || now.done) return
      hush(); const m = now; m.done = true; m.held = false; m.q = 1; api.pulse(false); m.b.forEach(x => x.classList.add('on')); m.lie.classList.remove('on'); m.lie.classList.add('said'); if (m.truth.isConnected) m.truth.classList.add('void')
      voice(); api.buzz(n ? [30,70,40] : 28); speak(['Mysa|'+m.r.lie[0],'Mysa|'+m.r.lie[1]],t(TK.person(api.c,'mysa').label)); lost[n] = true; n++; keep()
      if (n < d.rounds.length) { if (m.r.after) { wait(() => { stir = performance.now(); speak(m.r.after) },1100) } wait(() => { voice(); ask() },m.r.after ? 3500 : 1300) }
      else { over = true; flat = true; wait(() => { speak(null); box.classList.add('c9-out'); wait(() => { phase = 'end'; api.win() },1000) },1100) }
    }
    const answers = dt => {
      const m = now; if (!m) return
      if (m.held && !m.done) { m.q += dt/m.r.sec; level = Math.max(level,.35+.5*m.q); if (m.q >= 1) return told() }
      else if (!m.done) m.q = Math.max(0,m.q-dt/.4)
      const on = Math.ceil(m.q*m.b.length-.001); m.b.forEach((x,i) => x.classList.toggle('on',i < on)); m.lie.style.setProperty('--p',m.q)
      if (m.mode === 'fill') { m.fill += dt/.95; if (m.fill >= .35) { m.mode = 'back'; api.sound('breath') } }
      else if (m.mode === 'back') { m.fill = Math.max(0,m.fill-dt/.8); m.rub += dt/.04; if (m.rub >= m.a.length) { m.mode = 'gone'; lost[n] = true; keep(); const g = el('p','c9-gone',t(d.gone)); m.truth.replaceWith(g); api.later(() => { g.classList.add('out'); api.later(() => g.remove(),380) },1300) } }
      if (m.mode !== 'gone') { const rub = m.mode ? m.rub : m.done ? 99 : m.q*m.a.length*1.12, L = m.a.length; m.a.forEach((x,i) => x.classList.toggle('off',i >= L-rub)); m.truth.style.setProperty('--p',m.fill) }
    }

    // ---- the picture
    const phoneShape = g => { g.save(); g.translate(p.x,p.y); g.scale(1,SQ); g.rotate(p.a*Math.PI/180) }
    const phone = g => {
      const air = phase === 'give' ? 1 : 0, w = PW, h = PH
      g.save(); g.filter = 'none'; g.globalAlpha = .5; g.fillStyle = '#000'; g.translate(p.x+10-26*air,p.y+22+34*air); g.scale(1,SQ); g.rotate(p.a*Math.PI/180); g.shadowColor = '#000'; g.shadowBlur = (26+22*air)*k*cam.dpr; round(g,-w/2,-h/2,w,h,56); g.fill(); g.restore()
      phoneShape(g); g.fillStyle = '#05080a'; round(g,-w/2,-h/2+30,w,h,56); g.fill(); g.fillStyle = '#39464c'; round(g,-w/2,-h/2+22,w,h,56); g.fill(); g.fillStyle = '#0b0f12'; round(g,-w/2,-h/2,w,h,56); g.fill(); g.strokeStyle = '#7f98a3'; g.lineWidth = 3; g.stroke()
      round(g,-w/2+15,-h/2+15,w-30,h-30,43); const bg = g.createLinearGradient(0,-h/2,0,h/2); bg.addColorStop(0,'#17485a'); bg.addColorStop(.55,'#0c2733'); bg.addColorStop(1,'#07161d'); g.fillStyle = bg; g.fill(); g.clip()
      g.fillStyle = '#000'; round(g,-38,-h/2+28,76,20,10); g.fill()
      const f = pic(face); g.save(); g.beginPath(); g.arc(0,-150,66,0,7); g.fillStyle = '#24495a'; g.fill(); g.clip(); if (ok(f)) g.drawImage(f,-66,-216,132,132); g.restore()
      g.textAlign = 'center'; g.fillStyle = '#f4fbff'; g.font = '700 38px Reader,sans-serif'; g.fillText(t(api.person('kadam').name),0,-32); g.fillStyle = '#9fe0c0'; g.font = '400 30px Mono,monospace'; g.fillText(String(Math.floor(clock/60)).padStart(2,'0')+':'+String(Math.floor(clock%60)).padStart(2,'0'),0,12)
      g.strokeStyle = '#ffd796'; g.lineWidth = 5; g.lineCap = 'round'; g.beginPath(); const T = performance.now(); for (let i=0;i<=46;i++) { const x = -140+i*280/46, a = flat ? 0 : (2+34*level)*Math.sin(i*.9+T/80)*Math.sin(i/46*Math.PI)*(.6+.4*Math.sin(i*2.3+T/130)); g[i ? 'lineTo' : 'moveTo'](x,82+a) } g.stroke()
      g.fillStyle = '#d3412c'; g.beginPath(); g.arc(0,222,46,0,7); g.fill(); g.strokeStyle = '#fff'; g.lineWidth = 9; g.beginPath(); g.arc(0,240,24,Math.PI*1.2,Math.PI*1.8); g.stroke()
      g.restore()
    }
    const glow = (g,mode,a,r) => { const x = p.x, y = p.y-20, q = g.createRadialGradient(x,y,60,x,y,r); q.addColorStop(0,'rgba(176,228,255,'+a+')'); q.addColorStop(.45,'rgba(140,205,245,'+a*.45+')'); q.addColorStop(1,'rgba(120,190,240,0)'); g.globalCompositeOperation = mode; g.fillStyle = q; g.fillRect(X0-10,Y0-10,VW+20,VH+20); g.globalCompositeOperation = 'source-over' }
    function paint(T) {
      const g = cam.g; g.setTransform(cam.dpr*k,0,0,cam.dpr*k,-X0*k*cam.dpr,-Y0*k*cam.dpr)
      g.fillStyle = '#0b1016'; g.fillRect(X0,Y0,VW,VH)
      const b = pic('c09_bed'); if (ok(b)) { const z = Math.max(VW/1300,VH/1000)*1.02; g.drawImage(b,1392-1300*z,Y0,1300*z,1000*z) }
      g.save(); const br = Math.sin(T/1500)*2.2; g.translate(0,br); palm(g); g.restore()
      glow(g,'overlay',.8*lit,780)
      if (phase !== 'give') phone(g)
      g.save(); g.translate(0,br); fingers(g,curl); g.restore(); quilt(g)
      if (phase !== 'give') { glow(g,'soft-light',.7*lit,430) }
      if (phase === 'close') JOINTS.forEach((f,i) => { if (closed[i] > .02) return; const [x,y] = f[step(curl[i])][0], a = (T/900+i*.18)%1; g.strokeStyle = 'rgba(255,226,170,'+(1-a)*.95+')'; g.lineWidth = 6; g.beginPath(); g.arc(x+26,y,24+44*a,0,7); g.stroke(); g.fillStyle = 'rgba(255,230,180,.95)'; g.beginPath(); g.arc(x+26,y,10,0,7); g.fill() })
      if (phase === 'take' && !pull) { const a = (T/1100)%1, e = ease(a), x = p.x-60-230*e, y = p.y+60+130*e; g.strokeStyle = 'rgba(255,226,170,'+.85*Math.sin(a*Math.PI)+')'; g.lineWidth = 9; g.lineCap = 'round'; g.beginPath(); g.moveTo(x+44,y-46); g.lineTo(x,y); g.lineTo(x+64,y+10); g.stroke() }
      if (phase === 'give') { if (!drag) { const a = (T/1300)%1, e = ease(a); g.strokeStyle = 'rgba(255,226,170,'+.75*(1-a)+')'; g.lineWidth = 7; g.beginPath(); g.arc(REST.x,REST.y,40+90*e,0,7); g.stroke() } phone(g) }
      const v = g.createRadialGradient(X0+VW*.56,Y0+VH*.42,VH*.36,X0+VW*.5,Y0+VH*.5,VW*.78); v.addColorStop(0,'rgba(3,5,9,0)'); v.addColorStop(.55,'rgba(3,5,9,.38)'); v.addColorStop(1,'rgba(3,5,9,.9)'); g.fillStyle = v; g.fillRect(X0,Y0,VW,VH)
    }
    api.raf(T => {
      const dt = Math.min(.05,last ? (T-last)/1000 : 0); last = T; clock += flat ? 0 : dt; level *= Math.exp(-dt*2.2)
      if (gone && !auto) { const u = clamp((T-gone-60)/1250), e = ease(u); const c = {x:from.x-150,y:home.y+70}; p.x = (1-e)*(1-e)*from.x+2*e*(1-e)*c.x+e*e*home.x; p.y = (1-e)*(1-e)*from.y+2*e*(1-e)*c.y+e*e*home.y; p.a = mix(from.a,home.a,e) }
      else { const f = 1-Math.exp(-dt*(drag ? 13 : 7)); p.x += (aim.x-p.x)*f; p.y += (aim.y-p.y)*f; sway = mix(sway,clamp((aim.x-p.x)*.05,-9,9),.2); p.a += ((aim.a ?? 0)+(drag ? sway : 0)-p.a)*f }
      if (phase === 'give' && reach() < 118) land()
      const open = ease(1-clamp((reach()-110)/(whole()-110))), out = phase === 'out' ? gone && clamp((T-gone-420)/500) : phase === 'round' || phase === 'end' ? 1 : 0
      const squeeze = now ? .07*now.q : 0, wake = stir ? .30*Math.sin(clamp((T-stir)/1500)*Math.PI) : 0 // she heard that: the fist comes open a little, and shuts again
      curl = curl.map((c,i) => { const want = phase === 'give' ? [.3,.34,.38,.42][i]*(1-open) : out ? mix(HELD[i],FIST[i]+squeeze,ease(out))-(out ? wake*(1-i*.16) : 0) : HELD[i]*ease(closed[i])+(phase === 'take' ? .05*strain : 0); return c+(want-c)*(1-Math.exp(-dt*(phase === 'close' ? 26 : 12))) })
      lit = mix(lit,flat ? .55 : 1,.06)
      answers(dt); paint(T)
    })
    if (phase === 'give') say(d.give)
    else if (phase === 'close' || phase === 'take') { lines(); p = {...REST}; aim = {...REST}; curl = closed.map((c,i) => c*HELD[i]); speak(d.rounds[0].ask); if (closed.every(x => x >= 1)) phase = 'take'; flag(d.goals[phase]); say(d[phase]) }
    else { p = {...home}; aim = {...home}; curl = [...FIST]; say(null); if (n >= d.rounds.length) api.later(() => api.win(),300); else ask() }
    return {
      solve() { auto = true; hush(); const go = () => { if (over || phase === 'end') return; if (phase === 'give') land(); else if (phase === 'close') shut(closed.findIndex(x => x < 1)); else if (phase === 'take') slide(); else if (phase === 'round' && now && !now.done) told(); api.later(go,40) }; go() },
      stop() { hush(); cam.stop(); api.pulse(false) }
    }
  }

  // ---------- step 2: the same thumb, on paper. What is true is there in pencil. What comes out is ink.
  function write(api) {
    const {frame,data:d,t,part} = api
    let line = part.line || 0, x = part.x || 0, lifts = part.lifts || 0, down = false, want = 0, last = 0, over = false, said = 0, tick = 0, blot = line > 0 ? 1 : 0, shine = 0
    let H = 900, k = .39, size = 70, L = []
    const cam = canvas(api,frame,() => { k = cam.w/1000; H = cam.h/k; lay(); paint(0) })
    const pad = el('button','k-pad c9-pad'); pad.type = 'button'; pad.setAttribute('aria-label',t(api.scene.goal)); frame.append(pad)
    const font = s => 'italic 400 '+s+'px Title,serif'
    const lay = () => { const g = cam.g; g.setTransform(1,0,0,1,0,0); size = Math.min(78,H*.115); for (let i=0;i<8;i++) { g.font = font(size); const w = Math.max(...d.write.map(a => g.measureText(t(a)).width),...d.truth.map(a => g.measureText(t(a)).width)); if (w <= 760) break; size *= 760/w*.995 } g.font = font(size); const y0 = H*.43, gap = Math.min(H*.2,size*2.35); L = d.write.map((a,i) => ({ink:t(a),lead:t(d.truth[i]),y:y0+i*gap,w:Math.max(g.measureText(t(a)).width,g.measureText(t(d.truth[i])).width)+14,own:g.measureText(t(a)).width})) }
    const LEFT = 118
    const grain = Array.from({length:150},(_,i) => [(i*397)%1000,(i*613)%1000,((i*71)%10)/10])
    function paint(T) {
      const g = cam.g; g.setTransform(cam.dpr*k,0,0,cam.dpr*k,0,0); g.fillStyle = '#080c11'; g.fillRect(0,0,1000,H)
      const b = pic('c09_bed'); if (ok(b)) { const z = Math.max(1.02,H/800); g.globalAlpha = .55; g.drawImage(b,1000-1300*z*.9,H-1000*z*.98,1300*z*.9,1000*z); g.globalAlpha = 1 }
      // the form
      const pw = 900, ph = Math.min(H*.9,L.at(-1).y+size*1.9); g.save(); g.translate(500,H*.47); g.rotate(-.012); g.translate(-500,-H*.47)
      const top = H*.045; g.shadowColor = '#000c'; g.shadowBlur = 40*k*cam.dpr; g.shadowOffsetY = 12*k*cam.dpr; g.fillStyle = '#e9e4d0'; g.fillRect(48,top,pw,ph); g.shadowColor = 'transparent'
      const sheet = g.createLinearGradient(48,top,48+pw,top+ph); sheet.addColorStop(0,'#f6f3e6'); sheet.addColorStop(.6,'#e4dec6'); sheet.addColorStop(1,'#b9b197'); g.fillStyle = sheet; g.fillRect(48,top,pw,ph); g.fillStyle = '#8b2f22'; g.fillRect(48,top,9,ph)
      g.fillStyle = '#6d5b3c'; for (const [gx,gy,a] of grain) { g.globalAlpha = .05+.08*a; g.fillRect(60+gx*.87,top+gy/1000*ph,2.2,2.2) } g.globalAlpha = 1
      g.fillStyle = '#33291c'; g.textAlign = 'left'; const hs = Math.min(40,H*.062); let hf = hs; g.font = '700 '+hf+'px Mono,monospace'; while (g.measureText(t(d.head)).width > 800 && hf > 16) { hf -= 1; g.font = '400 '+hf+'px Mono,monospace' } g.fillText(t(d.head),92,top+hs*1.75); g.fillRect(92,top+hs*2.35,810,2.5)
      g.font = font(size)
      L.forEach((l,i) => {
        const nib = i < line ? l.w : i === line ? x*l.w : 0, X = LEFT+nib, up = size*1.25
        g.strokeStyle = '#6b5a3d'; g.globalAlpha = .55; g.lineWidth = 2; g.beginPath(); g.moveTo(92,l.y+size*.3); g.lineTo(902,l.y+size*.3); g.stroke(); g.globalAlpha = 1
        // the pencil under the ink leaves only a smear
        g.save(); g.beginPath(); g.rect(60,l.y-up,X-60,up*1.6); g.clip(); g.fillStyle = '#5c564c'; g.globalAlpha = .05; g.fillText(l.lead,LEFT,l.y); g.globalAlpha = 1; g.fillStyle = '#14233f'; g.fillText(l.ink,LEFT,l.y); g.globalAlpha = .35; g.fillText(l.ink,LEFT+.9,l.y+.7); g.restore()
        g.save(); g.beginPath(); g.rect(X,l.y-up,1000,up*1.6); g.clip(); g.fillStyle = '#58524a'; g.globalAlpha = i <= line ? .72 : .42; g.fillText(l.lead,LEFT,l.y); g.restore()
      })
      if (blot > 0) { const q = L[0], bx = LEFT+q.own+size*.16, by = q.y+size*.12, r = size*.17*ease(blot); g.fillStyle = '#14233f'; g.beginPath(); for (let a=0;a<=20;a++) { const f = a/20*Math.PI*2, rr = r*(1+.16*Math.sin(f*3+1)+.1*Math.sin(f*5)); g[a ? 'lineTo' : 'moveTo'](bx+Math.cos(f)*rr,by+Math.sin(f)*rr*.92) } g.fill(); g.beginPath(); g.arc(bx+r*1.6,by+r*.9,r*.2,0,7); g.fill() }
      g.restore()
      // her hand, where you can see it while you write
      const z = H > 820 ? .44 : H > 640 ? .37 : .31; g.save(); g.translate(1010-1392*z,Math.max(H-835*z,L.at(-1).y+34-250*z)); g.scale(z,z); g.fillStyle = '#000'; g.globalAlpha = .4; g.filter = 'none'; palm(g); g.globalAlpha = 1; palm(g); fingers(g,[.86,.86,.84,.82]); quilt(g); g.restore()
      const v = g.createLinearGradient(1000,H,620,H-300); v.addColorStop(0,'rgba(4,7,12,.72)'); v.addColorStop(1,'rgba(4,7,12,0)'); g.fillStyle = v; g.fillRect(0,0,1000,H)
      // the nib
      if (line < L.length && !over) {
        const l = L[line], nx = LEFT+x*l.w, ny = l.y+size*.05-(nx-500)*.012
        if (!down) { const a = (T/1100)%1; g.strokeStyle = 'rgba(20,35,63,'+.8*(1-a)+')'; g.lineWidth = 4; g.beginPath(); g.arc(nx,ny,10+44*ease(a),0,7); g.stroke() }
        g.fillStyle = '#14233f'; g.beginPath(); g.arc(nx,ny,6,0,7); g.fill(); pen(g,nx,ny,down ? 0 : 10+3*Math.sin(T/420))
      }
    }
    function pen(g,x,y,lift) {
      g.save(); g.translate(x+lift*.5,y-lift); g.rotate(.62); const n = pic('c09_pen'), h = 330; if (ok(n)) { const w = h*n.naturalWidth/n.naturalHeight; g.globalAlpha = .98; g.drawImage(n,-w/2,-h,w,h) } g.restore()
    }
    const put = to => { // ink only goes forward
      if (over || line >= L.length) return
      const old = x; x = clamp(Math.max(x,to)); tick += (x-old); if (tick > .06) { tick = 0; api.sound('type'); api.buzz(4) }
      if (x >= .995) { x = 0; line++; tick = 0; api.sound('paper'); api.buzz(14); down = false; api.save({line,x}); if (line >= L.length) { over = true; api.later(() => api.win(),900) } }
    }
    const pos = e => { const b = cam.cv.getBoundingClientRect(); return {x:(e.clientX-b.x)/b.width*1000,y:(e.clientY-b.y)/b.height*H} }
    const on = q => line < L.length && Math.abs(q.y-(L[line].y-size*.3)) < Math.max(H*.16,150)
    pad.onpointerdown = e => { e.preventDefault(); try { pad.setPointerCapture(e.pointerId) } catch {} const q = pos(e); if (over || !on(q) || q.x < LEFT+x*L[line].w-170) return; down = true; want = q.x; api.say(null); frame.closest('.t-page')?.classList.add('c9-busy') }
    pad.onpointermove = e => { if (!down) return; const q = pos(e); if (on(q)) want = q.x; else lift() }
    const lift = () => { if (!down) return; down = false; api.save({line,x}); if (!over && line < L.length && x > .01) api.count('n_ruki',++lifts), api.save({lifts}); if (!over && x > .01 && performance.now()-said > 4000) { said = performance.now(); api.sound('voice'); api.say(d.lift) } }
    pad.onpointerup = pad.onpointercancel = lift; pad.oncontextmenu = e => e.preventDefault()
    pad.onkeydown = e => { if (['Enter',' ','ArrowRight'].includes(e.key)) { e.preventDefault(); put(x+.05) } }
    api.raf(T => { const dt = Math.min(.05,last ? (T-last)/1000 : 0); last = T; if (down && line < L.length) { const to = (want-LEFT)/L[line].w; if (to > x) put(Math.min(to,x+dt*1.1*1000/L[line].w*.62)) } if (line > 0 && blot < 1) blot = Math.min(1,blot+dt*1.6); paint(T) })
    document.fonts?.ready.then(() => { if (cam.cv.isConnected) { lay(); paint(0) } })
    if (line >= d.write.length) { over = true; api.later(() => api.win(),300) }
    return {solve() { let guard = 0; while (!over && guard++ < 400) put(x+.02) },stop() { cam.stop() }}
  }
  TAREEKH.play('c09_jhooth',api => (api.data.step === 2 ? write : give)(api))

  // ================= the crate =================
  const BOX = [1190,790], CELL = [255,235], CAP = [115,120,126]
  // place and size of each bottle in the picture of the crate, and the middle of its cap
  const B = [[124,63,242,223,234,128],[371,63,234,223,486,128],[610,63,231,223,729,128],[845,63,235,223,975,128],[112,285,249,230,226,352],[365,287,241,228,483,354],[610,287,238,228,732,354],[852,290,233,225,985,357],[100,522,255,235,221,597],[359,522,247,235,484,597],[611,522,243,235,746,599],[859,522,230,235,1001,604]]
  const CORNER = [[118,66],[372,66],[610,66],[845,66],[112,296],[368,296],[611,296],[852,296],[106,526],[364,526],[612,526],[862,526]]
  TAREEKH.play('c09_peti',api => {
    const {frame,controls,data:d,t,part} = api
    let slots = part.slots || [1,2,3,0,5,6,7,8,9,10,11,12], out = part.out || [4,0], phase = part.phase || 'a', busy = false, over = false, auto = false, sel = 0, s = .3, cx = 0, cy = 0, side = false, tray = {x:0,y:0,w:0,h:0}
    const root = el('div','c9-peti'), cloth = el('div','c9-cloth'), crate = api.photo('c09_crate','c9-crate'), strip = el('div','c9-tray'), label = el('b','c9-out',t(d.outside)); cloth.append(api.photo('envelopes')); strip.append(label); root.append(cloth,strip,crate); frame.append(root)
    const holes = slots.map((_,i) => { const h = el('button','c9-hole'); h.type = 'button'; h.setAttribute('aria-label',String(i+1)); h.onclick = () => goTo('in',i); root.append(h); return h })
    const tags = slots.map((_,i) => { const n = el('b','c9-no',String(i+1)); root.append(n); return n })
    const pads = out.map((_,i) => { const h = el('button','c9-hole c9-ring'); h.type = 'button'; h.setAttribute('aria-label',t(d.outside)); h.onclick = () => goTo('out',i); root.append(h); return h })
    const bottles = B.map((b,i) => { const n = el('button','c9-b'); n.type = 'button'; n.setAttribute('aria-label',i === 4 ? 'R' : i === 11 ? '/' : '·'); n.append(el('i')); root.append(n); grip(n,i+1); return n })
    const slide = el('div','c9-slide'), shot = api.photo('c09_2056'); slide.append(shot,el('b','k-when','20:56')); root.append(slide)
    const eye = api.button('t-choice c9-eye','20:56',() => peek(),'eye'); eye.append(el('span',null,'20:56'))
    const bar = el('div','c9-bar'), count = el('div','c9-count'), num = el('b'), go = api.button('t-choice main',d.compare,() => compare()); count.append(el('span',null,t(d.count)),num); bar.append(count,eye,go); controls.append(bar)
    const fresh = () => phase === 'a' && slots.join() === '1,2,3,0,5,6,7,8,9,10,11,12'; go.disabled = fresh(); if (go.disabled) { api.say(d.how); bottles[11].firstChild.classList.add('c9-try') }

    // ---- where everything is
    const rowOf = k => Math.floor(k/4)
    const spot = (where,k,id) => { // left, top and scale of bottle id when its cap sits in that place
      const b = B[id-1], own = CAP[rowOf(id-1)]
      const z = where === 'in' ? CAP[rowOf(k)]/own : (side ? 108 : 112)/own
      const c = where === 'in' ? [cx+B[k][4]*s,cy+B[k][5]*s] : side ? [tray.x+tray.w*.5,tray.y+tray.h*(k ? .73 : .36)-22*s] : [tray.x+tray.w*(k ? .8 : .55),tray.y+tray.h*.46]
      return {x:c[0]-(b[4]-b[0])*s*z,y:c[1]-(b[5]-b[1])*s*z,z,cx:c[0],cy:c[1]}
    }
    const place = id => { const k = slots.indexOf(id); if (k >= 0) return ['in',k]; const j = out.indexOf(id); return j >= 0 ? ['out',j] : null }
    const set = (n,x,y,z) => { n.style.transform = 'translate3d('+x.toFixed(1)+'px,'+y.toFixed(1)+'px,0) scale('+z.toFixed(3)+')' }
    const layout = () => {
      const w = frame.clientWidth, h = frame.clientHeight; if (!w || !h) return
      side = w/h > 1.5; s = side ? Math.min(h*.985/BOX[1],w*.8/BOX[0]) : Math.min(w/BOX[0],(h-74)/BOX[1])
      const cw = BOX[0]*s, ch = BOX[1]*s, open = phase !== 'a'
      cx = side ? (open ? 0 : (w-cw)/2) : (w-cw)/2; cy = side ? (h-ch)/2 : open ? 0 : (h-ch)*.45
      tray = side ? {x:open ? cw : w,y:0,w:w-cw,h} : {x:0,y:open ? ch : h,w,h:h-ch}
      Object.assign(crate.style,{width:cw+'px',height:ch+'px',transform:'translate3d('+cx+'px,'+cy+'px,0)'})
      Object.assign(slide.style,{width:cw+'px',height:ch+'px'}); slide.style.setProperty('--x',cx+'px'); slide.style.setProperty('--y',cy+'px'); Object.assign(shot.style,{width:cw+'px',height:ch+'px',left:0,top:0})
      Object.assign(strip.style,{width:tray.w+'px',height:tray.h+'px',transform:'translate3d('+tray.x+'px,'+tray.y+'px,0)'}); root.classList.toggle('side',side); root.classList.toggle('open',open)
      holes.forEach((n,k) => { const [x,y] = CORNER[k], x1 = k%4 < 3 ? CORNER[k+1][0] : 1078, y1 = k < 8 ? CORNER[k+4][1]-8 : 752; Object.assign(n.style,{left:cx+x*s+'px',top:cy+y*s+'px',width:(x1-x-6)*s+'px',height:(y1-y)*s+'px'}); Object.assign(tags[k].style,{left:cx+(x+4)*s+'px',top:cy+(y-2)*s+'px'}) })
      pads.forEach((n,k) => { const q = spot('out',k,6), r = Math.max(52,215*s); Object.assign(n.style,{left:q.cx-r/2+'px',top:q.cy-r*.32+'px',width:r+'px',height:r*.8+'px'}) })
      bottles.forEach((n,i) => { const b = B[i], f = CELL[0]*4*s; Object.assign(n.style,{width:b[2]*s+'px',height:b[3]*s+'px'}); const p = n.firstChild.style; p.backgroundImage = 'url("'+TK.asset('art','c09_bottles')+'")'; p.backgroundSize = f+'px '+CELL[1]*3*s+'px'; p.backgroundPosition = -(i%4)*CELL[0]*s+'px '+-rowOf(i)*CELL[1]*s+'px' })
      settle()
    }
    const settle = () => {
      bottles.forEach((n,i) => { const id = i+1, p = place(id); n.hidden = !p || p[0] === 'out' && phase === 'a'; if (!p) return; const q = spot(p[0],p[1],id); if (drag?.id !== id) set(n,q.x,q.y,q.z*(sel === id ? 1.1 : 1)); n.classList.toggle('sel',sel === id); n.style.zIndex = drag?.id === id || sel === id ? 40 : p[0] === 'in' ? 10+rowOf(p[1]) : 15 })
      holes.forEach((n,k) => n.classList.toggle('free',!slots[k])); pads.forEach((n,k) => { n.hidden = phase === 'a'; n.classList.toggle('free',!out[k]) }); root.classList.toggle('picking',!!(sel || drag?.live))
      num.textContent = slots.filter(Boolean).length
    }
    const keep = () => api.save({slots,out,phase})
    const move = (id,where,k) => { // the only way a bottle changes its place
      const list = where === 'in' ? slots : out; if (list[k] || where === 'out' && phase === 'a') return false
      const from = place(id); (from[0] === 'in' ? slots : out)[from[1]] = 0; list[k] = id; go.disabled = fresh(); bottles[11].firstChild.classList.remove('c9-try'); red([]); keep(); api.sound('latch'); api.buzz(14); return true
    }
    const goTo = (where,k) => { if (busy || over || !sel) return; const id = sel; if ((where === 'in' ? slots : out)[k]) return; sel = 0; move(id,where,k); settle() }

    // ---- one bottle in the hand
    let drag = null
    function grip(n,id) {
      n.onpointerdown = e => { if (busy || over) return; e.preventDefault(); try { n.setPointerCapture(e.pointerId) } catch {} const [w,k] = place(id), q = spot(w,k,id); drag = {id,x:e.clientX,y:e.clientY,q,live:false,to:null,dx:0,dy:0,lx:e.clientX,tilt:0}; n.classList.add('up'); n.style.zIndex = 40; set(n,q.x,q.y,q.z*1.08); api.sound('glass'); api.buzz(8); frame.closest('.t-page')?.classList.add('c9-busy') }
      n.onpointermove = e => {
        if (drag?.id !== id) return; drag.dx = e.clientX-drag.x; drag.dy = e.clientY-drag.y; if (!drag.live && Math.hypot(drag.dx,drag.dy) > 7) { drag.live = true; sel = 0; api.say(null); root.classList.add('picking') } if (!drag.live) return
        drag.tilt = drag.tilt*.8+clamp((e.clientX-drag.lx)*1.1,-9,9)*.2; drag.lx = e.clientX; const q = drag.q
        n.style.transform = 'translate3d('+(q.x+drag.dx).toFixed(1)+'px,'+(q.y+drag.dy-10).toFixed(1)+'px,0) scale('+(q.z*1.13).toFixed(3)+') rotate('+drag.tilt.toFixed(1)+'deg)'
        const X = q.cx+drag.dx, Y = q.cy+drag.dy; let best = null, far = Math.max(120*s,34)*1.25
        const look = (where,list) => list.forEach((v,k) => { if (v && v !== id || where === 'out' && phase === 'a') return; const p = spot(where,k,id), m = Math.hypot(p.cx-X,p.cy-Y); if (m < far) { far = m; best = [where,k] } }); look('in',slots); look('out',out)
        drag.to = best; holes.forEach((h,k) => h.classList.toggle('aim',!!best && best[0] === 'in' && best[1] === k)); pads.forEach((h,k) => h.classList.toggle('aim',!!best && best[0] === 'out' && best[1] === k))
      }
      n.onpointerup = n.onpointercancel = () => {
        if (drag?.id !== id) return; const g = drag; drag = null; n.classList.remove('up'); holes.concat(pads).forEach(h => h.classList.remove('aim'))
        if (!g.live) { sel = sel === id ? 0 : id; if (sel) api.sound('click') }
        else if (!g.to || place(id)[0] === g.to[0] && place(id)[1] === g.to[1] || !move(id,...g.to)) api.sound('tick')
        settle()
      }
      n.onkeydown = e => { if (e.key === 'Enter' || e.key === ' ') { e.preventDefault(); if (!busy && !over) { sel = sel === id ? 0 : id; settle() } } }
    }

    // ---- the real photo comes over it
    const wait = (fn,ms) => api.later(fn,auto ? Math.min(ms,90) : ms)
    const kind = id => !id ? 0 : id === 5 ? 'R' : id === 12 ? '/' : 1, wanted = k => k === 4 ? 'R' : k === 11 ? 0 : 1
    const wrong = () => slots.map((id,k) => kind(id) === wanted(k) ? -1 : k).filter(k => k >= 0)
    const red = list => holes.forEach((h,k) => h.classList.toggle('red',list.includes(k)))
    const peek = () => { if (busy || over) return; const on = slide.classList.toggle('full'); eye.setAttribute('aria-pressed',String(on)); api.sound('shutter') }
    const compare = () => {
      if (busy || over) return
      busy = true; sel = 0; go.disabled = true; slide.classList.remove('full'); eye.setAttribute('aria-pressed','false'); red([]); settle(); api.say(null); api.sound('whoosh'); slide.classList.add('on')
      const bad = wrong(), n = slots.filter(Boolean).length, first = phase === 'a'
      wait(() => { red(bad); if (bad.length) api.buzz(18); else { api.sound('shutter'); slide.classList.add('match') }; verdict(bad,n,first) },520)
    }
    const verdict = (bad,n,first) => {
      const done = () => { slide.classList.remove('on'); busy = false; go.disabled = false }
      if (first) { // an experiment, not a mistake
        const line = slots[3] === 12 ? d.first : d.hidden
        api.say(line); wait(() => { slide.classList.remove('on'); api.say([line,d.open]); api.sound('note'); phase = 'b'; if (!api.fast) root.classList.add('moving'); layout(); keep(); wait(() => { root.classList.remove('moving'); done() },650) },1900); return
      }
      if (bad.length || n !== 11) { api.miss(n > 11 ? d.more : n < 11 ? d.less : d.near); wait(done,1200); return }
      over = true; api.say(d.right); api.buzz([16,40,24]); wait(() => api.win(),1500)
    }
    const ro = new ResizeObserver(layout); ro.observe(frame); root.classList.add('still'); layout(); setTimeout(() => root.classList.remove('still'),250)
    return {
      solve() { auto = true; const has = place(12)
        const two = () => { if (over) return; if (busy) return void api.later(two,60); if (slots[3] && slots[3] !== 4) { const id = slots[3], j = out.indexOf(0); if (j >= 0) move(id,'out',j) } if (place(12)[0] === 'in') { const j = out.indexOf(0); if (j >= 0) move(12,'out',j) } if (!slots[3]) move(place(4) ? 4 : 1,'in',3); settle(); compare() }
        if (phase === 'a') { if (!slots[3] && has[0] === 'in') move(12,'in',3); settle(); compare(); api.later(two,60) } else two() },
      stop() { ro.disconnect() }
    }
  })

  // ================= sounds that only this chapter needs =================
  TK.fx?.add?.('c09_taala',({tone,hiss}) => { hiss(5200,3100,.05,.09,5); tone(1700,900,.03,.03,'square',.05); hiss(4300,2600,.07,.08,6,'bandpass',.18); hiss(3900,2200,.05,.07,6,'bandpass',.34); tone(300,190,.05,.1,'triangle',.46) })
  TK.fx?.add?.('c09_sur',({tone}) => { [[262,.26],[311,.24],[343,.42],[300,.22],[268,.5]].reduce((at,[f,d]) => { tone(f*.985,f*1.012,d,.055,'triangle',at); tone(f*2.01,f*2,d,.012,'sine',at+.02); return at+d*.92 },0) })
  TK.fx?.add?.('c09_thap',({tone,hiss}) => { tone(84,48,.13,.34); tone(97,55,.12,.2,'sine',.012); hiss(520,190,.09,.16,.8,'lowpass'); hiss(900,300,.05,.05,1,'bandpass',.02) })
  TK.fx?.add?.('c09_der',({tone,hiss}) => { tone(118,70,.08,.15); hiss(640,280,.05,.07,1) })
  TK.fx?.add?.('c09_sona',({tone,hiss}) => { for (let i=0;i<16;i++) tone(1900+Math.random()*3600,1500+Math.random()*1500,.2+Math.random()*.35,.02,'triangle',Math.random()*1.1); hiss(5200,2200,1.2,.04,.6,'highpass') })

  // ================= a hundred feet, one beat =================
  // The picture is the floor under the seats, lit by the screen. Everybody who stamps has a piece of it that is shown "down", "half up" or "up".
  // x0 x1 y0 y1: that piece, in parts of the picture. cx cy: where a thumb finds the pair.
  const FEET = [
    {k:'taal',late:-14,box:[.060,.2083,.2986,.7153],cx:.120,cy:.52},{k:'taal',late:16,box:[.300,.458,.2986,.7257],cx:.372,cy:.53},{k:'late',late:255,box:[.5556,.736,.2986,.7361],cx:.630,cy:.53},{k:'taal',late:4,box:[.7972,.9888,.2986,.7361],cx:.885,cy:.53},
    {k:'bachcha',cx:.225,cy:.41},{k:'revaa',cx:.500,cy:.46},{k:'uncle',cx:.765,cy:.46}
  ]
  TAREEKH.play('c09_taal',api => {
    const {frame,controls,data:d,t} = api, PW = 720, PH = 576, BEAT = 560, me = FEET.findIndex(f => f.k === 'late')
    let k = 1, ox = 0, oy = 0, start = 0, hits = -1, over = false, zoom = 0, asked = new Set(api.part.asked || []), light = 1, cut = 0, bump = 0
    const cam = canvas(api,frame,() => { k = Math.max(cam.w/PW,cam.h/PH)*1.01; ox = (cam.w-PW*k)/2; oy = (cam.h-PH*k)*.42; place(); paint(0) })
    const btns = FEET.map((f,i) => { const b = el('button','c9-foot'); b.type = 'button'; b.setAttribute('aria-label',String(i+1)); b.onclick = () => choose(i); frame.append(b); if (asked.has(i)) b.classList.add('asked'); return b })
    const close = el('div','c9-paas'); close.append(api.photo('c09_feete')); frame.append(close)
    function place() { FEET.forEach((f,i) => { const near = i < 4, w = Math.max(near ? PW*.17*k : PW*.115*k,46), h = Math.max(near ? PH*.36*k : PH*.22*k,60); Object.assign(btns[i].style,{left:ox+f.cx*PW*k-w/2+'px',top:oy+f.cy*PH*k-h/2+'px',width:w+'px',height:h+'px'}) }) }
    const dots = el('div','c9-dots'); for (let i=0;i<4;i++) dots.append(el('i',i === 3 ? 'rest' : '')); const row = el('div','c9-beat'); row.append(dots,el('p','k-tip',t(d.beat))); controls.append(row)
    let felt = 0; const tap = T => { if (over) return; const q = Math.floor((T-start)/BEAT), k = ((q%4)+4)%4; if (q !== felt) { felt = q; if (k < 3) api.buzz(26); if (k < 3) api.later(() => over || api.buzz(8),FEET[me].late || BEAT*.5) } }
    const lift = (T,f) => { // 0 on the floor, 1 up; three stamps, one rest
      const x = ((T-start-f.late)/BEAT)%4; let u = 0; for (const b of [0,1,2,4]) { const q = x-b; if (q > -.52 && q < 0) u = Math.max(u,q < -.2 ? ease(clamp((q+.52)/.26)) : 1-clamp((q+.13)/.13)) } return u
    }
    function paint(T) {
      const g = cam.g, a = pic('c09_pair0'), h = pic('c09_pair1'), u = pic('c09_pair2'); g.setTransform(cam.dpr,0,0,cam.dpr,0,0); g.fillStyle = '#050406'; g.fillRect(0,0,cam.w,cam.h)
      const z = 1+.9*ease(zoom), fx = ox+FEET[me].cx*PW*k, fy = oy+.60*PH*k; g.translate(fx,fy+bump); g.scale(z,z); g.translate(-fx,-fy); g.translate(ox,oy); g.scale(k,k); g.imageSmoothingQuality = 'high'
      if (ok(a)) g.drawImage(a,0,0,PW,PH)
      if (!over || zoom < .5) FEET.forEach(f => { if (!f.box) return; const v = lift(T,f), s = v > .62 ? u : v > .2 ? h : null; if (!s || !ok(s)) return; const [x0,x1,y0,y1] = f.box, w = s.naturalWidth/PW; g.drawImage(s,x0*PW*w,y0*PH*w,(x1-x0)*PW*w,(y1-y0)*PH*w,x0*PW,y0*PH,(x1-x0)*PW,(y1-y0)*PH) })
      g.setTransform(cam.dpr,0,0,cam.dpr,0,0); g.fillStyle = 'rgba(2,3,8,'+(.42*(1-light))+')'; g.fillRect(0,0,cam.w,cam.h) // the film goes on: its light jumps from shot to shot
      const v = g.createRadialGradient(cam.w*.5,cam.h*.55,cam.h*.25,cam.w*.5,cam.h*.55,cam.w*.75); v.addColorStop(0,'rgba(0,0,0,0)'); v.addColorStop(1,'rgba(0,0,0,.42)'); g.fillStyle = v; g.fillRect(0,0,cam.w,cam.h)
    }
    const choose = i => {
      if (over) return
      const f = FEET[i]; asked.add(i); btns[i].classList.add('asked'); api.save({asked:[...asked]})
      if (i !== me) return api.miss(d.say[f.k])
      over = true; frame.classList.add('c9-got'); api.say(d.got); api.sound('sting'); api.buzz([20,40,60]); btns.forEach(b => { b.hidden = true }); api.later(() => close.classList.add('on'),750); api.later(() => api.win(),3000)
    }
    let last = 0
    api.raf(T => {
      if (!start) start = T; const dt = Math.min(.05,last ? (T-last)/1000 : 0); last = T
      const b = Math.floor((T-start)/BEAT); if (b !== hits) { hits = b; const n = b%4; if (!over) { if (n < 3) { api.sound('c09_thap'); bump = 2.2; api.later(() => { if (!over) api.sound('c09_der') },FEET[me].late) } [...dots.children].forEach((x,i) => x.classList.toggle('on',i === n)) } }
      if (T > cut) { cut = T+500+Math.random()*1900; light = .55+Math.random()*.45 } bump *= Math.exp(-dt*16); if (over) zoom = Math.min(1,zoom+dt/1.0)
      tap(T); paint(T)
    })
    return {solve() { choose(me) },stop() { cam.stop() }}
  })

  // ================= until the baton drops =================
  // Her arm is up. She breathes, she trembles, once she nearly does it. Then it falls, a hundred people throw gold, and everybody looks up.
  TAREEKH.play('c09_dandi',api => {
    const {frame,controls,data:d,t} = api, R = Math.random, UP = -.10, DOWN = 1.12, OPEN = 2100
    let mode = 'up', at = 0, plan = [], ang = UP, over = false, tries = 0, gold = [], flash = 0, lean = 0, last = 0, told = 0, won = 0, W = 1, H = 1
    const cam = canvas(api,frame,() => { W = cam.w; H = cam.h; paint(0) }); const go = api.button('t-choice main c9-ab',d.button,() => press()); go.onclick = null; go.onpointerdown = e => { e.preventDefault(); press() }; go.onkeydown = e => { if (e.key === 'Enter' || e.key === ' ') { e.preventDefault(); press() } }; controls.append(go)
    const raise = T => { mode = 'up'; at = T; const n = 1+(tries < 3 ? Math.floor(R()*2) : 0); plan = []; let x = 900+R()*500; for (let i=0;i<n;i++) { plan.push([x,R() < .5 ? 'shake' : 'feint']); x += 1000+R()*800 } plan.push([x,'drop']) }
    const burst = (n,all) => { for (let i=0;i<n;i++) { const far = R(); gold.push({x:R()*1.1-.05,y:all ? 1.05+R()*.2 : -.05-R()*.5,vx:(R()-.5)*.12,vy:all ? -(1.15+R()*.95) : .12+R()*.2,z:.35+far*far*1.5,a:R()*6.3,w:(R()-.5)*9,b:R()*6.3,v:3+R()*7,c:R()}) } if (gold.length > 420) gold.splice(0,gold.length-420) }
    const press = () => {
      if (over) return
      const T = performance.now(); if (mode === 'gold' && T-at < OPEN+tries*150) { over = true; won = T; go.disabled = true; api.sound('whoosh'); api.buzz([25,30,60]); burst(150,true); burst(120); return void api.later(() => api.win(),1500) }
      tries++; if (mode === 'gold' || mode === 'rise') api.miss(d.late); else { api.miss(d.early); flash = 1; lean = Math.min(1,lean+.35) }
    }
    function paint(T) {
      const g = cam.g, m = Math.max(W,H); g.setTransform(cam.dpr,0,0,cam.dpr,0,0); g.fillStyle = '#050304'; g.fillRect(0,0,W,H)
      const b = pic('c09_parda'), airy = clamp(gold.length/160), z = 1.04+.05*(won ? ease(clamp((T-won)/1300)) : 0)
      if (ok(b)) { const k = Math.max(W/b.naturalWidth,H/b.naturalHeight)*z; g.drawImage(b,(W-b.naturalWidth*k)/2,(H-b.naturalHeight*k)/2,b.naturalWidth*k,b.naturalHeight*k) }
      if (airy > .02) { const q = g.createRadialGradient(W*.5,H*.2,10,W*.5,H*.3,m*.8); q.addColorStop(0,'rgba(255,196,96,'+.34*airy+')'); q.addColorStop(1,'rgba(255,160,60,0)'); g.globalCompositeOperation = 'lighter'; g.fillStyle = q; g.fillRect(0,0,W,H); g.globalCompositeOperation = 'source-over' }
      flakes(g,T,p => p.z < 1.05)
      // Revaa, and the man behind her. He comes closer while you wait.
      const r = pic('c09_revaa'), a = pic('c09_woh'), s = Math.min(H*.98,W*.92), go = won ? ease(clamp((T-won)/900)) : 0
      if (ok(r)) { const h = s*.60, w = h*r.naturalWidth/r.naturalHeight; g.globalAlpha = 1-go; g.drawImage(r,W*.44-w/2-go*W*.10,H-h*.86+go*h*.55,w,h); g.globalAlpha = 1 }
      if (ok(a)) { const e = ease(lean), h = s*(.86+.16*e), w = h*a.naturalWidth/a.naturalHeight, sway = Math.sin(T/900)*2; g.drawImage(a,W*(.13+.13*e)-w/2+sway,H-h*(.72+.06*e)-(flash > .05 ? 5*flash : 0),w,h) }
      // the arm with the baton turns about an elbow outside the picture
      const n = pic('c09_dandi'); if (ok(n)) { const h = H*.86, w = h*n.naturalWidth/n.naturalHeight; g.save(); g.translate(W*.985,H*1.10); g.rotate(ang); g.drawImage(n,-w*.90,-h,w,h); g.restore() }
      flakes(g,T,p => p.z >= 1.05)
      if (won) { const e = clamp((T-won-700)/700); if (e > 0) { g.fillStyle = 'rgba(255,190,96,'+.20*e+')'; g.fillRect(0,0,W,H) } }
    }
    function flakes(g,T,which) { const u = Math.min(W,H); for (const p of gold) { if (!which(p)) continue; const f = Math.abs(Math.cos(p.b)), s = u*.012*p.z, L = 38+34*f+(p.c > .6 ? 8 : 0); g.save(); g.translate(p.x*W,p.y*H); g.rotate(p.a); g.globalAlpha = p.z > 1.35 ? .55 : .95; g.fillStyle = 'hsl('+(38+8*p.c)+' '+(72+18*f)+'% '+L+'%)'; if (p.z > 1.35) { g.shadowColor = g.fillStyle; g.shadowBlur = s*1.6 } g.beginPath(); g.ellipse(0,0,s*1.25,Math.max(.6,s*.75*f),0,0,7); g.fill(); if (f > .8 && p.z < 1.35) { g.globalAlpha = (f-.8)*4; g.fillStyle = '#fff3cf'; g.beginPath(); g.ellipse(-s*.25,-s*.15*f,s*.6,s*.26*f,.3,0,7); g.fill() } g.restore() } }
    let flut = -1
    const step = T => {
      const dt = Math.min(.05,last ? (T-last)/1000 : 0); last = T; flash *= Math.exp(-dt*5)
      if (!over) lean = clamp(lean+dt*(mode === 'up' ? .045 : -.10)) // he leans in while everybody faces front
      if (!at) raise(T)
      const x = T-at; let want = UP+.018*Math.sin(T/700)
      if (mode === 'up' && !over) { const now = plan.filter(p => x >= p[0]).at(-1); if (now) { const y = x-now[0]; if (now[1] === 'shake' && y < 620 && Math.floor(y/90) !== flut) { flut = Math.floor(y/90); api.buzz(6) } if (now[1] === 'shake' && y < 620) want += .035*Math.sin(T/26)*Math.sin(y/620*Math.PI); if (now[1] === 'feint' && y < 760) want += .24*Math.sin(clamp(y/760)*Math.PI); if (now[1] === 'drop') { mode = 'gold'; at = T; api.sound('whoosh'); api.sound('clap'); api.sound('c09_sona'); api.buzz([70]); burst(190,true); told = 0 } } }
      if (mode === 'gold') { want = DOWN; if (x < 900 && R() < .6) burst(5,true); if (x > OPEN+tries*150 && !told && !over) { told = 1; api.say(d.late) } if (x > OPEN+tries*150+900 && !over) { mode = 'rise'; at = T } }
      if (mode === 'rise') { want = mix(DOWN,UP,ease(clamp(x/1100))); if (x > 1300) { api.say(null); gold = []; raise(T) } }
      ang += (want-ang)*(1-Math.exp(-dt*(mode === 'gold' ? 24 : 16)))
      for (const p of gold) { const quick = !over && (mode === 'rise' || mode === 'gold' && T-at > OPEN+tries*150); p.vy += dt*(p.vy < 0 ? 1.15 : quick ? 2.2 : .25); p.vy = Math.min(p.vy,quick ? 1.2 : .30+.12*p.z); p.vx *= Math.exp(-dt*.6); p.x += (p.vx+.03*Math.sin(p.b*.7))*dt; p.y += p.vy*dt; p.a += p.w*dt*.4; p.b += p.v*dt } gold = gold.filter(p => p.y < 1.3 || p.vy < 0)
      paint(T)
    }
    api.raf(step)
    return {solve() { over = false; mode = 'gold'; at = performance.now(); press() },stop() { cam.stop() }}
  })

  // ================= two photographs, side by side =================
  TAREEKH.art('c09_jodi',(box,s) => {
    const stops = []; box.classList.add('c9-jodi')
    ;[s.a,s.b].forEach((x,i) => { const half = el('div','c9-half h'+i), v = TK.visual(x); stops.push(v.stop); half.append(v,el('b',null,s.at[i])); box.append(half) })
    return () => stops.forEach(f => f?.())
  })
})()
