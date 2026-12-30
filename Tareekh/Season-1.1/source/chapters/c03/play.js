// Chapter 3 · the lunchbox, the three papers, and everything this chapter draws for itself.
;(() => {
  'use strict'
  const TK = TAREEKH, NS = 'http://www.w3.org/2000/svg'
  const clamp = (x,a,b) => Math.max(a,Math.min(b,x))
  const svg = (box,view,html,cls = '',fit = 'xMidYMid slice') => { const s = document.createElementNS(NS,'svg'); s.setAttribute('viewBox',view); s.setAttribute('preserveAspectRatio',fit); s.setAttribute('class',cls); s.setAttribute('aria-hidden','true'); s.innerHTML = html; box.append(s); return s }
  const watch = (box,fn) => { const r = new ResizeObserver(fn); r.observe(box); return () => r.disconnect() }
  // a loop that ends with its picture
  const loop = (box,fn) => { let id; const step = x => { if (!box.isConnected && step.on) return; step.on = box.isConnected; fn(x); id = requestAnimationFrame(step) }; id = requestAnimationFrame(step); return () => cancelAnimationFrame(id) }

  // The button after a green card says where it leads, in the words of the scene, and a broken liar gets a line of his own.
  // A thumb that is still down when the card arrives must not press the new button as it lifts.
  let down = false; for (const [k,v] of [['pointerdown',true],['pointerup',false],['pointercancel',false]]) addEventListener(k,() => { down = v },{capture:true,passive:true})
  const wait = b => { b.style.pointerEvents = 'none'; const free = () => setTimeout(() => { b.style.pointerEvents = '' },340); addEventListener('pointerup',free,{once:true,capture:true}); addEventListener('pointercancel',free,{once:true,capture:true}); setTimeout(free,3000) }
  new MutationObserver(list => { for (const m of list) for (const n of m.addedNodes) {
    if (n.nodeType !== 1 || !n.matches('.t-learn,.k-next') || n.closest('.t-page')?.dataset.ch !== '03') continue
    const v = TK.debug.live(), b = n.matches('.k-next') ? n : n.nextElementSibling, pair = n.matches('.k-next') ? v.play?.next : v.win?.label, span = b?.querySelector('span'); if (span && pair) span.textContent = TK.t(pair); if (b && down) wait(b)
  } }).observe(document.documentElement,{childList:true,subtree:true})

  // ---------- steel: thin sheet metal rings in uneven partials, so none of the engine's tones will do
  let ac, out
  const ready = () => { if (TK.fx.muted() || window.TAREEKH_FAST) return false; try { ac ||= new (window.AudioContext || window.webkitAudioContext)(); if (ac.state !== 'running') ac.resume(); if (!out) { out = ac.createGain(); out.gain.value = .55; const c = ac.createDynamicsCompressor(); out.connect(c); c.connect(ac.destination) } return true } catch { return false } }
  const ringing = (f,v,d,at = 0,parts = [1,1.51,2.33,3.42,4.61,6.13]) => { const t0 = ac.currentTime+at; parts.forEach((p,i) => { const o = ac.createOscillator(), g = ac.createGain(), dd = d/(1+i*.5); o.frequency.value = f*p*(1+(i%2 ? .003 : -.002)); g.gain.setValueAtTime(.0001,t0); g.gain.exponentialRampToValueAtTime(v/(1+i*.75),t0+.003); g.gain.exponentialRampToValueAtTime(.0001,t0+dd); o.connect(g); g.connect(out); o.start(t0); o.stop(t0+dd+.05) }) }
  const knock = (f,to,v,d,at = 0,q = 1.2) => { const n = ac.createBufferSource(), b = ac.createBuffer(1,Math.ceil(ac.sampleRate*(d+.05)),ac.sampleRate), x = b.getChannelData(0); for (let i=0;i<x.length;i++) x[i] = Math.random()*2-1; n.buffer = b; const fl = ac.createBiquadFilter(), g = ac.createGain(), t0 = ac.currentTime+at; fl.type = 'bandpass'; fl.Q.value = q; fl.frequency.setValueAtTime(f,t0); fl.frequency.exponentialRampToValueAtTime(to,t0+d); g.gain.setValueAtTime(v,t0); g.gain.exponentialRampToValueAtTime(.0001,t0+d); n.connect(fl); fl.connect(g); g.connect(out); n.start(t0) }
  const steel = {
    drop() { [[0,1],[.085,.55],[.15,.3],[.195,.16]].forEach(([at,k]) => { knock(2600,1500,.34*k,.035,at); ringing(1130+at*900,.13*k,.42,at) }) },
    shut() { knock(1200,240,.62,.09); ringing(418,.26,1.5); ringing(506,.14,1.1,.055); knock(3100,1800,.22,.03,.055); ringing(94,.34,.2,0,[1]) },
    lift() { knock(2700,5200,.10,.24,0,3); ringing(640,.13,1.6,.05); ringing(812,.05,1.1,.09) },
    slide() { knock(3800,2500,.045,.09,0,4) },
    slap() { knock(5200,900,.75,.055); ringing(742,.24,.5); ringing(70,.6,.32,0,[1,1.5]); ringing(1490,.10,1.2,.02) },
    tick() { ringing(2050,.045,.12,0,[1,2.7]) },
    hum() { const g = ac.createGain(); g.gain.setValueAtTime(.0001,ac.currentTime); g.gain.exponentialRampToValueAtTime(.075,ac.currentTime+1.6); g.connect(out); const o = [104.6,105.9,209.3,418.4].map((f,i) => { const x = ac.createOscillator(), y = ac.createGain(); x.frequency.value = f; y.gain.value = [.8,.8,.3,.12][i]; x.connect(y); y.connect(g); x.start(); return x }); return () => { g.gain.cancelScheduledValues(ac.currentTime); g.gain.setTargetAtTime(.0001,ac.currentTime,.03); setTimeout(() => o.forEach(x => { try { x.stop() } catch {} }),300) } },
    marimba() { [[784,0],[988,.13],[1175,.26],[988,.42]].forEach(([f,at]) => ringing(f,.10,.22,at,[1,3.9])) }
  }
  const hit = name => { if (ready()) try { return steel[name]() } catch {} }

  // =====================================================================================
  // 1 · The lunchbox. World units: 1000 x 590, the kitchen photo sits in it at (85,126).
  // =====================================================================================
  TAREEKH.play('c03_dabba', api => {
    const {frame,controls,data:d,el,t,later,calm,fast} = api, W = d.words, HOLD = d.hold || 7.4, TWO = HOLD*.42, BLUE = HOLD*.76
    let step = clamp(api.part.step || 1,1,6), over = false
    const page = frame.closest('.t-page')
    const room = el('div','d-room'), world = el('div','d-world'); room.append(world); frame.append(room)
    const plate = api.photo('c03_dabba','d-plate'), front = api.photo('c03_dabba','d-front'), glow = el('div','d-glow'), shine = el('div','d-shine'); shine.append(el('i'))
    const phone = el('button','d-phone'); phone.type = 'button'; phone.setAttribute('aria-label',t(W.off))
    const glass = el('span','d-glass'); glass.append(el('b',null,'07:04'),el('small',null,t(['Guruvaar, 24 February','Thursday, 24 February'])),el('i')); phone.append(glass,el('span','d-key'))
    const ring = svg(phone,'0 0 100 100','<circle cx="50" cy="50" r="44"/><circle class="go" cx="50" cy="50" r="44" pathLength="100"/>','d-ring','xMidYMid meet')
    const lid = el('button','d-lid'); lid.type = 'button'; lid.setAttribute('aria-label',t(W.lid)); lid.append(api.photo('c03_dhakkan')); const halo = el('i','d-halo'); lid.append(halo)
    world.append(plate,glow,phone,front,shine,lid)
    const maa = el('div','d-maa'), head = el('header'); head.append(api.face(api.person('mysa')),el('b',null,'Mysu')); const thread = el('div','d-thread'), bubble = el('p','d-bubble'), said = el('span',null,t(W.typed)); bubble.append(said)
    const ticks = svg(bubble,'0 0 34 20','<path class="one" d="M3 11 L9 17 L21 4"/><path class="two" d="M13 15 L15 17 L30 4"/>','d-ticks','xMidYMid meet'); thread.append(bubble)
    const row = el('footer'), field = el('span','d-field'), send = el('button','d-send'); send.type = 'button'; send.append(api.icon('next')); send.setAttribute('aria-label',t(W.send)); row.append(field,send); maa.append(head,thread,row); room.append(maa)
    const flash = el('div','d-flash'), tip = el('p','d-tip'); tip.setAttribute('aria-live','polite'); room.append(flash,tip)
    const bar = el('div','d-bar'); controls.append(bar)
    const say = pair => { tip.textContent = t(pair); tip.classList.remove('in'); void tip.offsetWidth; tip.classList.add('in') }
    const button = (pair,fn) => { const b = api.button('t-choice main',pair,fn); bar.replaceChildren(b); return b }

    // ---- camera
    let S = 1, tx = 0, ty = 0
    const shots = { 1:[600,302,575], 2:[575,300,575], 3:[540,262,520], 4:[509,292,540,.24], 5:[509,268,500,.25], 6:[509,215,470] }
    const cam = () => { const fw = frame.clientWidth || 390, fh = frame.clientHeight || 219; let [cx,cy,h,off] = shots[step]; S = Math.max(fh/h,fw/1000,fh/590); if (off) cx -= off*fw/S; tx = clamp(fw/2-cx*S,fw-1000*S,0); ty = clamp(fh/2-cy*S,fh-590*S,0); world.style.transform = 'translate('+tx+'px,'+ty+'px) scale('+S+')' }
    const at = e => { const b = frame.getBoundingClientRect(); return [(e.clientX-b.x-tx)/S,(e.clientY-b.y-ty)/S] }
    const unwatch = watch(frame,cam)

    // ---- things
    const lay = (x,y,rx,rz,s = 1) => { phone.style.transform = 'translate('+x+'px,'+y+'px) rotateX('+rx+'deg) rotateZ('+rz+'deg) scale('+s+')' }
    const lift = k => { lid.style.transform = 'translateY('+(-112*k)+'px) rotate('+(-7*k)+'deg)'; lid.style.setProperty('--k',k) }
    const rest = () => lay(742,432,44,-17,1.12)
    const place = () => {      // the room as it stands at this step, also after a reload
      page.classList.toggle('d-late',step > 3); room.dataset.step = step
      phone.classList.toggle('off',step > 1); phone.classList.toggle('inside',step > 2)
      if (step < 3) { rest(); lift(1) } else { lay(509,step === 6 && over ? 292 : 372,0,0); lift(step === 3 || step === 6 && over ? 1 : 0) }
      maa.classList.toggle('in',step > 3); bubble.hidden = step < 5; glow.classList.toggle('on',step === 1)
      cam()
    }
    const go = n => { step = n; api.save({step}); place(); tell() }
    const tell = () => {
      bar.replaceChildren()
      if (step === 1) say(W.off); else if (step === 2) say(W.drop); else if (step === 3) say(W.lid)
      else if (step === 4) type(); else if (step === 5) { say(W.keep); const b = button(W.keep); grip(b) } else if (step === 6 && !over) { say(W.open); button(W.open,open) }
    }

    // 1 · switch it off: keep the thumb on the phone
    let charge = 0, pressing = false, lastX = 0
    const off = () => { if (step !== 1) return; pressing = false; phone.classList.remove('press'); phone.classList.add('dying'); api.sound('latch'); api.buzz(18); step = 2; api.save({step}); glow.classList.remove('on'); later(() => { phone.classList.remove('dying'); if (step === 2) go(2) },fast ? 0 : 520) }
    // 2 · drop it in
    const drop = () => { if (step !== 2) return; phone.classList.remove('held'); phone.classList.add('fall'); lay(509,150,0,0); step = 3; api.save({step}); const sink = () => { if (over || step > 3) return; phone.classList.add('inside'); lay(509,372,0,0); later(() => { hit('drop'); api.sound('latch'); api.buzz([18,60,10]); world.classList.add('knock'); later(() => { world.classList.remove('knock'); phone.classList.remove('fall'); if (step === 3) go(3) },fast ? 0 : 420) },fast ? 0 : 230) }; if (calm || fast) sink(); else later(sink,260) }
    // 3 · shut it
    const shut = () => { if (step !== 3) return; lid.classList.remove('held'); lid.classList.add('slam'); lift(0); step = 4; api.save({step}); later(() => { hit('shut'); api.sound('door'); api.buzz(30); shine.classList.add('go'); if (!calm) TK.fx.shake(world.parentNode); later(() => { shine.classList.remove('go'); lid.classList.remove('slam'); if (step === 4) go(4) },fast ? 0 : 620) },fast ? 0 : 130) }
    // 4 · Maa types with one eye
    let typing
    const type = () => {
      const text = t(W.typed); let i = 0; field.textContent = ''; send.disabled = true; say(['',''])
      const done = () => { field.textContent = text; send.disabled = false; send.classList.add('on'); say(W.send); button(W.send,post) }
      if (fast || calm) return done()
      const next = () => { if (step !== 4) return; field.textContent = text.slice(0,++i); api.sound('type'); if (i < text.length) typing = later(next,text[i] === ' ' ? 190 : 90); else later(done,350) }
      typing = later(next,650)
    }
    const post = () => { if (step !== 4) return; field.textContent = t(W.typed); api.sound('note'); send.classList.remove('on'); field.textContent = ''; marks(0); go(5); say(W.one) }
    // 5 · keep the lid down and watch
    let clock = 0, held = false, seen = 0, hush
    const marks = n => { ticks.setAttribute('class','d-ticks n'+n) }
    const hold = on => {
      if (step !== 5 || over || held === on) return
      held = on; lid.classList.toggle('pressed',on); room.classList.toggle('holding',on)
      if (on) { hush = hit('hum'); api.buzz(10); hit('tick'); say(clock < TWO ? W.one : W.two); if (clock >= TWO) api.pulse(true) }
      else { hush?.(); hush = null; api.pulse(false); say(W.slip) }
    }
    const grip = node => { node.classList.add('d-keep'); node.onpointerdown = e => { e.preventDefault(); node.setPointerCapture(e.pointerId); hold(true) }; node.onpointerup = node.onpointercancel = node.onlostpointercapture = () => hold(false); node.onkeydown = e => { if ((e.key === 'Enter' || e.key === ' ') && !e.repeat) { e.preventDefault(); hold(true) } }; node.onkeyup = () => hold(false); node.oncontextmenu = e => e.preventDefault() }
    const second = () => { seen = 1; marks(1); hit('tick'); api.sound('tick'); api.buzz(12); say(W.two); api.pulse(true) }
    const slap = quick => {
      if (seen >= 2) return
      seen = 2; hush?.(); hush = null; api.pulse(false); marks(2); room.classList.add('slap'); hit('slap'); api.buzz([20,40,90])
      const last = () => { marks(3); room.classList.add('cold'); api.sound('sting'); hit('slap'); if (!quick) api.slam(W.slam); if (!calm) TK.fx.shake(maa) }
      if (quick || fast) { last(); return }
      later(last,340)
    }
    // 6 · lift the lid
    const open = () => {
      if (step !== 6 || over) return
      over = true; hit('lift'); api.sound('whoosh'); api.buzz(14); lid.classList.add('slam'); lift(1); maa.classList.remove('in'); bar.replaceChildren(); lay(509,292,0,0); phone.classList.add('risen'); say(W.black)
      later(() => { api.say(W.after); api.sound('voice'); button(W.done,() => api.win()) },calm ? 0 : 1300)
    }
    api.raf(x => {
      const dt = lastX ? Math.min(.1,(x-lastX)/1000) : 0; lastX = x
      if (step === 1) { charge = clamp(charge+(pressing ? dt/.9 : -dt*2.4),0,1); ring.style.setProperty('--p',charge*100); if (charge >= 1) off() }
      if (step === 5 && held && seen < 2) { clock += dt; if (!seen && clock >= TWO) second(); if (clock >= BLUE) { slap(); later(() => { held = false; lid.classList.remove('pressed'); room.classList.remove('holding','slap'); if (step === 5) go(6) },2300) } }
    })

    // ---- the thumb
    let from = null
    phone.onpointerdown = e => { e.preventDefault(); phone.setPointerCapture(e.pointerId); if (step === 1) { pressing = true; say(W.off); phone.classList.add('press'); api.sound('click') } else if (step === 2) { from = [...at(e),0]; phone.classList.add('held'); hit('slide') } }
    phone.onpointermove = e => { if (step !== 2 || !from) return; const [x,y] = at(e); from[2] = Math.max(from[2],Math.hypot(x-from[0],y-from[1])); lay(742+x-from[0],432+y-from[1],0,clamp((x-from[0])*.04,-9,4),1.04); room.classList.toggle('near',Math.hypot(742+x-from[0]-509,(432+y-from[1]-200)*.8) < 130) }
    phone.onpointerup = phone.onpointercancel = e => { if (step === 1) { pressing = false; phone.classList.remove('press') } else if (step === 2 && from) { const [x,y] = at(e), px = 742+x-from[0], py = 432+y-from[1], tap = from[2] < 9; from = null; room.classList.remove('near'); if (tap || Math.hypot(px-509,(py-200)*.8) < 165 || Math.abs(px-509) < 110 && py < 330) drop(); else { phone.classList.remove('held'); rest() } } }
    phone.onkeydown = e => { if (e.key === 'Enter' || e.key === ' ') { e.preventDefault(); if (step === 1) off(); else drop() } }; phone.oncontextmenu = e => e.preventDefault()
    let grab = null
    lid.onpointerdown = e => { e.preventDefault(); lid.setPointerCapture(e.pointerId); if (step < 3) return say(W.early); if (step === 5) return hold(true); if (step === 3 || step === 6 && !over) { grab = [at(e)[1],0,step === 3 ? 1 : 0]; lid.classList.add('held'); hit('slide') } }
    lid.onpointermove = e => { if (!grab) return; const dy = at(e)[1]-grab[0]; grab[1] = Math.max(grab[1],Math.abs(dy)); grab[3] = clamp(grab[2]-dy/112,0,1); lift(grab[3]) }
    lid.onpointerup = lid.onpointercancel = () => { if (step === 5) return hold(false); if (!grab) return; const [,far,k0,k = k0] = grab; grab = null; lid.classList.remove('held'); if (step === 3) { if (far < 7 || k < .4) shut(); else lift(1) } else if (step === 6) { if (far < 7 || k > .35) open(); else lift(0) } }
    lid.onkeydown = e => { if (e.repeat || e.key !== 'Enter' && e.key !== ' ') return; e.preventDefault(); if (step === 3) shut(); else if (step === 5) hold(true); else if (step === 6) open() }; lid.onkeyup = () => { if (step === 5) hold(false) }; lid.oncontextmenu = e => e.preventDefault()
    send.onclick = post

    marks(step > 5 ? 3 : 0); if (step === 6) room.classList.add('cold')
    place(); tell(); if (!calm && !fast) later(() => room.classList.add('live'),60)
    return {
      solve() { if (step === 1) off(); if (step === 2) drop(); if (step === 3) shut(); if (step === 4) { step = 4; place(); post() } if (step === 5) { seen = 0; second(); slap(true); room.classList.remove('slap'); go(6) } if (step === 6) open(); setTimeout(() => api.win(),fast ? 70 : 1500) },
      stop() { unwatch(); hush?.(); clearTimeout(typing); page.classList.remove('d-late') }
    }
  })

  // =====================================================================================
  // 2 · Three papers, one name
  // =====================================================================================
  TAREEKH.play('c03_teen', api => {
    const {frame,controls,data:d,el,t,later,calm,fast} = api, N = d.sheets.length, pins = api.part.pins || Array(N).fill(null); let top = api.part.front || 0, over = false
    const desk = el('div','n-desk'); frame.append(desk); const wood = api.photo('fort','n-wood'); desk.append(wood)
    const halves = (line,node) => { const s = t(line.t), k = s.indexOf(' · '); node.append(el('small',null,k > 0 ? s.slice(0,k) : ''),el('b',null,k > 0 ? s.slice(k+3) : s)) }
    const sheets = d.sheets.map((s,i) => {
      const n = el('div','n-sheet '+s.style); n.style.setProperty('--i',i); const tab = el('button','n-tab',t(s.tab)); tab.type = 'button'; tab.onclick = () => front(i)
      const page = el('div','n-page'); page.append(el('header',null,t(s.head))); const list = el('div','n-lines')
      const rows = s.lines.map((l,k) => { const b = el('button','n-line'); b.type = 'button'; halves(l,b); b.append(el('i','n-pin')); b.onclick = () => { if (moved) return; if (top !== i) return front(i); mark(i,k) }; list.append(b); return b })
      page.append(list,el('span','n-dirt')); n.append(tab,page); desk.append(n); n.rows = rows; return n
    })
    const strip = el('div','n-pins'), slots = d.sheets.map((s,i) => { const b = el('button','n-slot'); b.type = 'button'; b.append(el('small',null,t(s.tab)),el('span')); b.onclick = () => front(i); strip.append(b); return b }); controls.append(strip)
    const save = () => api.save({pins:[...pins],front:top})
    const draw = () => {
      sheets.forEach((n,i) => { const z = (i-top+N)%N; n.dataset.z = z; n.style.zIndex = N-z; n.rows.forEach((r,k) => { r.classList.toggle('mark',pins[i] === k); r.setAttribute('aria-pressed',String(pins[i] === k)); r.tabIndex = z ? -1 : 0 }) })
      slots.forEach((b,i) => { b.classList.toggle('on',pins[i] != null); b.setAttribute('aria-pressed',String(top === i)); b.lastChild.textContent = pins[i] == null ? '?' : t(d.sheets[i].lines[pins[i]].t).split(' · ').pop() })
    }
    const front = i => { i = (i+N)%N; if (over || i === top) return; top = i; api.sound('paper'); api.buzz(8); save(); draw() }
    const mark = (i,k) => {
      if (over) return; api.say(null); pins[i] = pins[i] === k ? null : k; api.sound('click'); api.buzz(12); save(); draw()
      if (pins.every(x => x != null)) return check()
      if (pins[i] != null) { const j = pins.findIndex(x => x == null); slots[j].classList.remove('call'); void slots[j].offsetWidth; slots[j].classList.add('call') }
    }
    const check = () => {
      const got = pins.map((k,i) => d.sheets[i].lines[k].c)
      if (got.every(x => x === d.ok)) return finish()
      over = true
      later(() => {
        over = false; const twin = got.find((x,i) => got.indexOf(x) !== i)
        if (twin) { const odd = got.findIndex(x => x !== twin); pins[odd] = null; save(); draw(); api.miss(d.why[twin === d.ok ? got[odd] : twin] || d.mixed) }
        else { pins.fill(null); save(); draw(); api.miss(d.mixed) }
      },fast ? 0 : 420)
    }
    const finish = () => {      // the three lines leave their papers and lie down one under the other
      over = true; api.say(null); const pile = el('div','n-pile'+(fast || calm ? ' still in' : ''))
      d.sheets.forEach((s,i) => { const r = el('div','n-cut '+s.style); r.style.setProperty('--i',i); const text = t(s.lines[pins[i]].t), k = text.indexOf(' · '), name = text.slice(k+3), a = name.indexOf('Kale'); const w = el('b'); w.append(el('i',null,name.slice(0,a)),el('em',null,'Kale'),document.createTextNode(name.slice(a+4))); r.append(el('small',null,t(s.tab)),w,el('span','n-pin on')); pile.append(r) })
      desk.append(pile); const w = desk.clientWidth, h = desk.clientHeight, q = [...pile.children].map(r => [r.offsetLeft+r.offsetWidth*.07,r.offsetTop+r.offsetHeight*.5-3])
      const line = svg(pile,'0 0 '+w+' '+h,'<path d="M'+q[0]+q.slice(1).map((p,i) => ' C'+[q[i][0]+(i%2 ? 20 : -20),q[i][1]+34,p[0]+(i%2 ? -20 : 20),p[1]-34,...p]).join('')+'"/>','n-thread','none')
      desk.classList.add('done'); later(() => { pile.classList.add('in'); api.sound('paper') },40); later(() => { line.classList.add('go'); api.sound('whoosh') },calm ? 60 : 620); later(() => { pile.classList.add('ring'); api.sound('latch'); api.buzz([14,30,30]) },calm ? 90 : 1280); later(() => api.win(),calm ? 500 : 2300)
    }
    // swipe the front sheet away
    let x0 = null, dx = 0, moved = false
    desk.onpointerdown = e => { if (e.button > 0) return; x0 = e.clientX; dx = 0; moved = false }
    desk.onpointermove = e => { if (x0 == null || over) return; dx = e.clientX-x0; if (Math.abs(dx) > 10) { moved = true; if (!desk.hasPointerCapture(e.pointerId)) desk.setPointerCapture(e.pointerId); sheets[top].style.setProperty('--dx',dx+'px') } }
    desk.onpointerup = desk.onpointercancel = () => { if (x0 == null) return; sheets.forEach(n => n.style.removeProperty('--dx')); x0 = null; if (Math.abs(dx) > 46) front(top+(dx < 0 ? 1 : -1)); setTimeout(() => { moved = false },0) }
    draw(); if (pins.every(x => x != null)) check()
    return {solve() { over = false; d.sheets.forEach((s,i) => { const k = s.lines.findIndex(l => l.c === d.ok); front(i); if (pins[i] !== k) { pins[i] = null; mark(i,k) } }) }}
  })

  // =====================================================================================
  // 3 · The map. One picture for the road she draws and for the dot that walks it.
  //     x and y in per cent of a 16:9 picture. A taller box shows more sea and more city.
  // =====================================================================================
  const P = {dadar:[16,86],park:[30,66],chadhaav:[43,48],lakeer:[56,32],bandra:[78,13],matunga:[50,80],dharavi:[74,54]}
  const south = [[-8,82],[1,70],[6,57],[11,48],[18,39],[25,32.5],[32,27],[38,22.5],[43.5,20.2],[46.5,21.8],[48,24.4],[54,26.6],[62,25.4],[70,26.2],[80,28.4],[92,27.2],[110,31]]
  const north = [[57,-30],[59,-14],[62.5,-3],[65,5],[67.4,10],[70.6,14.2],[77,16.6],[86,18.2],[97,16.6],[110,19]]
  function city(cv,w,h,q) {
    const k = w*q/100, oy = (h*q-56.25*k)/2; cv.width = w*q; cv.height = h*q; const g = cv.getContext('2d'); g.setTransform(k,0,0,k,0,oy); const T = -oy/k, B = (h*q-oy)/k, small = w < 170
    let s = 77; const R = () => (s = (s*16807)%2147483647)/2147483647
    const curve = pts => { g.moveTo(...pts[0]); for (let i=1;i<pts.length-1;i++) g.quadraticCurveTo(pts[i][0],pts[i][1],(pts[i][0]+pts[i+1][0])/2,(pts[i][1]+pts[i+1][1])/2); g.lineTo(...pts.at(-1)) }
    const land = which => { g.beginPath(); if (which !== 'n') { curve(south); g.lineTo(110,B+9); g.lineTo(-10,B+9); g.closePath() } if (which !== 's') { curve(north); g.lineTo(110,T-9); g.lineTo(57,T-9); g.closePath() } }
    const at = id => [P[id][0],P[id][1]*.5625]
    // water
    let f = g.createLinearGradient(0,T,45,B); f.addColorStop(0,'#0d2a38'); f.addColorStop(.45,'#091c27'); f.addColorStop(1,'#050e14'); g.fillStyle = f; g.fillRect(0,T,100,B-T)
    g.lineJoin = 'round'; for (const [lw,a] of [[9,.05],[5.4,.07],[2.6,.10],[.5,.30]]) { g.strokeStyle = 'rgba(126,190,200,'+a+')'; g.lineWidth = lw; land('s'); g.stroke(); land('n'); g.stroke() }
    if (!small) { g.lineWidth = .09; for (let i=0;i<340;i++) { const x = R()*60-2, y = T+R()*(B-T), l = .5+R()*1.7; g.strokeStyle = 'rgba(160,214,222,'+(.03+R()*.10)+')'; g.beginPath(); g.moveTo(x,y); g.quadraticCurveTo(x+l/2,y-.22,x+l,y); g.stroke() } }
    // ground
    g.save(); land(); g.clip(); f = g.createLinearGradient(20,B,90,T); f.addColorStop(0,'#1a1c1b'); f.addColorStop(1,'#141a1d'); g.fillStyle = f; g.fillRect(-9,T-9,130,B-T+18)
    const roads = [['dadar','park'],['park','chadhaav'],['chadhaav','lakeer'],['lakeer','bandra'],['dadar','matunga'],['matunga','dharavi'],['dharavi','bandra'],['park','matunga']].map(([a,b]) => [...at(a),...at(b)])
    const far = (x,y) => Math.min(...roads.map(([a,b,c,e]) => { const vx = c-a, vy = e-b, t = clamp(((x-a)*vx+(y-b)*vy)/(vx*vx+vy*vy),0,1); return Math.hypot(x-a-t*vx,y-b-t*vy) }))
    const cell = small ? 3.4 : 1.62, ca = Math.cos(-.585), sa = Math.sin(-.585)
    for (let i=-60;i<90;i++) for (let j=-52;j<72;j++) { const u = i*cell+(j%5 ? 0 : .3), v = j*cell*.82, x = 40+u*ca-v*sa, y = 30+u*sa+v*ca; if (x < -2 || x > 102 || y < T-2 || y > B+2) continue; const r1 = R(), r2 = R(), r3 = R(); if (far(x,y) < 1.15 || i%7 === 0 || j%9 === 0 || r1 < .07) continue; const px = Math.hypot(x-24.5,y-42); if (px < 3.6) continue
      g.save(); g.translate(x,y); g.rotate(-.585); const bw = cell*(.52+r2*.34), bh = cell*.82*(.5+r3*.36), c = 26+r1*20|0; g.fillStyle = 'rgb('+(c+3)+','+(c+5)+','+(c+7)+')'; g.fillRect(-bw/2,-bh/2,bw,bh); g.fillStyle = 'rgba(190,205,205,.10)'; g.fillRect(-bw/2,-bh/2,bw,.12)
      if (!small && r2 > .46) { const m = 1+(r3*3|0); for (let n=0;n<m;n++) { const q1 = R(), q2 = R(); g.fillStyle = q1 > .82 ? 'rgba(190,226,235,.85)' : q1 > .3 ? 'rgba(255,200,120,'+(.45+q2*.55)+')' : 'rgba(255,164,82,.7)'; g.fillRect((q1-.5)*bw*.8,(q2-.5)*bh*.8,.2,.2) } } g.restore() }
    // the park: a dark lawn with lamps round it
    g.fillStyle = '#14281f'; g.beginPath(); g.ellipse(24.5,42,3.3,2.7,-.5,0,7); g.fill(); if (!small) for (let i=0;i<16;i++) { g.fillStyle = 'rgba(255,214,150,.8)'; g.beginPath(); g.arc(24.5+3.4*Math.cos(i/16*6.283-.5),42+2.8*Math.sin(i/16*6.283-.5),.13,0,7); g.fill() }
    g.restore()
    // mangroves on the creek
    if (!small) for (let i=0;i<150;i++) { const x = 60+R()*42, y = 25+R()*3.4+(x-60)*.05; g.fillStyle = 'rgba(28,'+(52+R()*22|0)+',40,.75)'; g.beginPath(); g.arc(x,y,.3+R()*.5,0,7); g.fill() }
    // railway, a little east of the road
    g.strokeStyle = 'rgba(170,186,190,.34)'; g.lineWidth = .16; for (const o of [-.22,.22]) { g.beginPath(); rail.forEach(([x,y],i) => g[i ? 'lineTo' : 'moveTo'](x+o,y+o)); g.stroke() }
    // side roads, then the road itself
    const lamps = (a,b,c,e,gap,o,r,col) => { const L = Math.hypot(c-a,e-b), nx = -(e-b)/L, ny = (c-a)/L; for (let q=gap/2;q<L;q+=gap) for (const z of [-o,o]) { g.fillStyle = col; g.beginPath(); g.arc(a+(c-a)*q/L+nx*z,b+(e-b)*q/L+ny*z,r,0,7); g.fill() } }
    g.lineCap = 'round'; for (const [a,b,c,e] of roads.slice(4)) { g.strokeStyle = '#23282a'; g.lineWidth = .8; g.beginPath(); g.moveTo(a,b); g.lineTo(c,e); g.stroke(); if (!small) lamps(a,b,c,e,2.3,.55,.10,'rgba(255,205,140,.55)') }
    const main = ['dadar','park','chadhaav','lakeer','bandra'].map(at), trace = () => { g.beginPath(); g.moveTo(-6,66); main.forEach(p => g.lineTo(...p)); g.lineTo(98,-4) }
    // lamps of the bridge in the water, before the bridge
    if (!small) { const [a,b] = at('chadhaav'), [c,e] = at('bandra'); for (let q=.13;q<.76;q+=.034) { const x = a+(c-a)*q, y = b+(e-b)*q, l = g.createLinearGradient(0,y,0,y+4.6); l.addColorStop(0,'rgba(255,190,110,.40)'); l.addColorStop(1,'rgba(255,190,110,0)'); g.fillStyle = l; g.fillRect(x-.13,y+.7,.26,4.4) } }
    g.strokeStyle = 'rgba(255,170,90,.10)'; g.lineWidth = 3.6; trace(); g.stroke(); g.strokeStyle = '#6d6f6c'; g.lineWidth = 1.55; trace(); g.stroke(); g.strokeStyle = '#2c2e2e'; g.lineWidth = 1.22; trace(); g.stroke(); g.strokeStyle = 'rgba(240,226,190,.28)'; g.lineWidth = .08; g.setLineDash([.7,.7]); trace(); g.stroke(); g.setLineDash([])
    if (!small) for (let i=1;i<main.length;i++) { const [a,b] = main[i-1], [c,e] = main[i]; lamps(a,b,c,e,1.75,.92,.34,'rgba(255,180,96,.13)'); lamps(a,b,c,e,1.75,.92,.13,'rgba(255,222,168,.95)') }
    // night at the edges
    f = g.createRadialGradient(54,24,14,54,28,72); f.addColorStop(0,'rgba(3,6,9,0)'); f.addColorStop(1,'rgba(3,6,9,.62)'); g.fillStyle = f; g.fillRect(-2,T-2,104,B-T+4)
    return {g,k,oy,at,T,B,small}
  }
  const rail = [[12,66],[25,49.5],[38,37.5],[50,28.5],[58,22.6],[68,16.8],[79,12.6],[92,1],[104,-14]]
  const along = (pts,q) => { let L = 0; const d = pts.slice(1).map((p,i) => { const l = Math.hypot(p[0]-pts[i][0],p[1]-pts[i][1]); L += l; return l }); let r = clamp(q,0,1)*L; for (let i=0;i<d.length;i++) { if (r <= d[i] || i === d.length-1) { const k = r/d[i]; return [pts[i][0]+(pts[i+1][0]-pts[i][0])*k,pts[i][1]+(pts[i+1][1]-pts[i][1])*k] } r -= d[i] } }
  // While the dot walks you can ring him. It rings. That is all it does.
  const ringKunal = (c,over) => {
    const b = c.el('button','m-ring'), text = c.el('span'); b.type = 'button'; b.append(TK.icon('phone'),text); let tries = 0, busy
    const set = pair => { text.textContent = c.t(pair) }, idle = () => { b.classList.remove('on'); if (over() && tries) { set(['Usne call kaat di','He cut the call']); b.disabled = true } else set(tries ? ['Nahi uthaya. Phir se','No answer. Try again'] : ['Usko phone karo','Ring him']) }
    b.onclick = e => { e.stopPropagation(); if (busy || b.disabled) return; tries++; b.classList.add('on'); set(['Ghanti jaa rahi hai…','Ringing…']); c.fx.sound('ring'); c.fx.buzz([40,60,40]); busy = setTimeout(() => { busy = 0; if (b.isConnected) idle() },2100) }
    idle(); return b
  }
  const mapArt = (box,s,c,{dot = false} = {}) => {
    const way = dot || s.way
    box.classList.add('m-box'); const cam = c.el('div','m-cam'), base = c.el('canvas'), live = c.el('canvas'); cam.append(base,live); box.append(cam)
    const names = way && !s.said ? [...s.sec ? [] : [['Dadar','dadar',2.4,3.4]],['Mahim','chadhaav',2.6,3.2],['Bandra','bandra',-2.4,-2.6]] : [], calm = c.fx.calm() || !!window.TAREEKH_FAST
    let m, w = 0, h = 0, q = 1
    const paint = () => { w = box.clientWidth; h = box.clientHeight; if (!w || !h) return; q = Math.min(2.6,(devicePixelRatio || 1)*(s.said || s.sec ? 1.7 : 1)); if (w < 170) q = 1.5; m = city(base,w,h,q); live.width = w*q; live.height = h*q
      const {g,at,small} = m
      if (way) {
        const way = ['dadar','park','chadhaav','lakeer'].map(at); g.lineCap = g.lineJoin = 'round'; for (const [lw,col] of [[3.4,'rgba(240,178,84,.14)'],[1.5,'rgba(60,38,12,.85)'],[small ? 2.2 : .95,'#d9a453']]) { g.strokeStyle = col; g.lineWidth = lw; g.beginPath(); way.forEach((p,i) => g[i ? 'lineTo' : 'moveTo'](...p)); g.stroke() }
        g.fillStyle = '#d9a453'; g.beginPath(); g.arc(...way[0],small ? 1.9 : 1,0,7); g.fill(); bar(g,1)
        if (!small) { g.textBaseline = 'middle'; g.font = '600 '+Math.max(2.7,11.5/(w/100))+'px Reader, sans-serif'; for (const [n,id,x,y] of names) { const p = at(id); g.textAlign = x < 0 ? 'right' : 'left'; g.fillStyle = 'rgba(3,7,9,.75)'; g.fillText(n,p[0]+x+.16,p[1]+y+.2); g.fillStyle = '#e9dcc4'; g.fillText(n,p[0]+x,p[1]+y) } }
      }
      if (calm || m.small) frameAt(0,true)
    }
    const bar = (g,a) => { const [x,y] = m.at('lakeer'); g.save(); g.translate(x,y); g.rotate(Math.atan2(7.3-18,78-56)); g.fillStyle = 'rgba(255,255,255,'+a+')'; g.fillRect(m.small ? -.6 : -.3,-3,m.small ? 1.2 : .6,6); g.restore() }
    // the dot comes down from Bandra: quick, a stop, slow, slower, there
    const SEC = s.sec || 0, stopAt = SEC*.98; let t0 = 0, rested = !SEC || calm, restAt = 0, beat = false
    const where = x => { const u = x/stopAt; if (u < .30) return .40*(1-(1-u/.30)**1.7); if (u < .382) return .40; const v = clamp((u-.382)/.618,0,1); return .40+.60*(1-(1-v)**1.4) }
    const clock = s.sec || s.still && dot && !s.said ? c.el('b','m-clock',s.sec && !calm ? '23:46' : '23:49') : null; if (clock && !box.closest('.k-thumb')) box.append(clock)
    const frameAt = (x,quiet) => {
      if (!m) return; const g = live.getContext('2d'); g.setTransform(1,0,0,1,0,0); g.clearRect(0,0,live.width,live.height); g.setTransform(m.k,0,0,m.k,0,m.oy)
      if (!quiet) {
        for (let i=0;i<34;i++) { const a = Math.sin(x/900+i*2.4)*.5+.5, px = 3+((i*37.7)%46), py = m.T+2+((i*23.3)%Math.max(8,(24-m.T))); if (py > 40-px*.62) continue; g.strokeStyle = 'rgba(196,232,238,'+(.05+.26*a*a)+')'; g.lineWidth = .11; g.beginPath(); g.moveTo(px,py); g.lineTo(px+.9+a,py); g.stroke() }
        const tq = (x/46000+.18)%1.16-.08; for (let i=0;i<9;i++) { const p = along(rail,tq-i*.0098); if (tq-i*.0098 <= 0 || tq-i*.0098 >= 1) continue; g.fillStyle = i ? 'rgba(255,226,170,.85)' : '#fff6da'; g.beginPath(); g.arc(...p,i ? .19 : .27,0,7); g.fill() }
      }
      if (!dot) return
      const from = m.at('bandra'), to = m.at('lakeer'); let u = 1
      if (!rested && !quiet) {
        t0 ||= x; let e = (x-t0)/1000; const n = document.querySelectorAll('.k-thread .k-bubble').length
        if (n >= 5 && e < stopAt-.2) t0 -= 60; if (n < 5 && e > stopAt*.985 && document.querySelector('.k-thread')) t0 += 16      // the chat and the dot arrive together
        e = (x-t0)/1000; u = where(Math.min(e,stopAt)); if (clock) clock.textContent = '23:4'+(u < .22 ? 6 : u < .5 ? 7 : u < .985 ? 8 : 9)
        if (e >= stopAt) { rested = true; restAt = x }
      }
      const since = quiet ? 9e9 : x-restAt, p = [from[0]+(to[0]-from[0])*u,from[1]+(to[1]-from[1])*u], hush = rested && !quiet && SEC && since < 1000
      if (rested && !beat && !quiet && SEC) { beat = true; c.fx.sound('heart'); c.fx.buzz(30) }
      if (rested && since < 900 && SEC) { const a = 1-since/900, [lx,ly] = to, f = g.createRadialGradient(lx,ly,0,lx,ly,9); f.addColorStop(0,'rgba(255,255,255,'+.8*a+')'); f.addColorStop(1,'rgba(255,255,255,0)'); g.fillStyle = f; g.fillRect(lx-9,ly-9,18,18); bar(g,1) }
      const br = quiet ? .5 : hush ? 0 : (x/1400)%1, r = m.small ? 3.6 : s.sec || s.said ? 1.5 : 2
      if (!u || u < 1) { const tail = .10; const f = g.createLinearGradient(p[0]+(from[0]-to[0])*tail,p[1]+(from[1]-to[1])*tail,...p); f.addColorStop(0,'rgba(74,168,255,0)'); f.addColorStop(1,'rgba(74,168,255,.65)'); g.strokeStyle = f; g.lineWidth = .9; g.beginPath(); g.moveTo(p[0]+(from[0]-to[0])*Math.min(tail,u),p[1]+(from[1]-to[1])*Math.min(tail,u)); g.lineTo(...p); g.stroke() }
      g.fillStyle = 'rgba(74,168,255,.22)'; g.beginPath(); g.arc(...p,r*1.75,0,7); g.fill(); g.strokeStyle = 'rgba(120,192,255,'+(.75*(1-br))+')'; g.lineWidth = .22; g.beginPath(); g.arc(...p,r*(1.1+br*2.3),0,7); g.stroke()
      g.fillStyle = '#fff'; g.beginPath(); g.arc(...p,r*1.12,0,7); g.fill(); g.fillStyle = '#2f8fee'; g.beginPath(); g.arc(...p,r*.94,0,7); g.fill(); g.fillStyle = '#fff'; g.font = '700 '+r*1.25+'px Reader, sans-serif'; g.textAlign = 'center'; g.textBaseline = 'middle'; g.fillText('K',p[0],p[1]+r*.06); g.textAlign = 'left'
    }
    const stops = [watch(box,() => { if (box.clientWidth !== w || box.clientHeight !== h) paint() })]; paint(); document.fonts?.ready.then(() => box.isConnected && paint())
    if (!calm) stops.push(loop(box,x => { if (m && !m.small) frameAt(x) }))
    if (s.sec) { cam.classList.add('follow'); if (!box.closest('.k-thumb')) box.append(ringKunal(c,() => rested)) }
    if (s.said) { cam.classList.add('closer'); const talk = c.el('div','m-said'); (s.lines || [['aa ja.','come.'],['akeli.','alone.']]).forEach((p,i) => { const b = c.el('p',null,c.t(p)); b.style.setProperty('--i',i); talk.append(b) }); talk.prepend(c.el('small',null,s.who || 'Kunal')); box.append(talk) }
    return () => stops.forEach(f => f())
  }
  TAREEKH.art('c03_map',(box,s,c) => mapArt(box,s,c))
  TAREEKH.art('c03_dot',(box,s,c) => mapArt(box,s,c,{dot:true}))

  // =====================================================================================
  // 4 · Sewri
  // =====================================================================================
  // A call with a clock: the clock starts when he has finished talking and the answers are there, not before.
  const lateClock = (box,c) => {
    let node, num, bar, left, last = 0, beat = 0
    return loop(box,x => {
      const v = TK.debug.live(), page = box.closest('.t-page'), to = page?.querySelector('.t-choices'), dt = last ? Math.min(.25,(x-last)/1000) : 0; last = x
      if (!v?.timer || !to?.querySelector('button') || !TK.debug.db().timer || window.TAREEKH_FAST || document.hidden || document.getElementById('sheet')?.open) return
      const part = TK.debug.route.at(-1).part
      if (!node?.isConnected) { left ??= part.left ?? v.timer.sec; node = c.el('div','t-clock'); num = c.el('b'); bar = c.el('i'); node.append(TK.icon('time'),c.el('span',null,c.t(v.timer.say)),num,bar); to.before(node); to.scrollIntoView({block:'nearest',behavior:'instant'}) }
      left -= dt; num.textContent = Math.max(0,Math.ceil(left)); bar.style.transform = 'scaleX('+Math.max(0,left/v.timer.sec)+')'; node.classList.toggle('hot',left < 8); part.left = left
      if (left < 8 && x-beat > 800) { beat = x; c.fx.sound('heart'); c.fx.buzz(20) }
      if (left <= 0) { c.fx.sound('sting'); TK.act({label:['Waqt nikal gaya','Time ran out'],...v.timer}) }
    })
  }
  // A picture with a paper lying in front of it, or a picture that shakes with an engine.
  TAREEKH.art('c03_over',(box,s,c) => { box.classList.add('o-box'); if (s.engine) box.classList.add('engine'); if (s.side) box.classList.add(s.side); box.append(c.photo(s.bg,'o-bg')); if (s.sheet) box.append(TK.paper(s.sheet))
    if (s.clock) return lateClock(box,c)
    if (s.pick) for (const i of [0,1]) { const b = c.el('button','o-pick'); b.type = 'button'; b.setAttribute('aria-label',c.t(TK.debug.live().actions?.[i]?.label)); b.onclick = e => { e.stopPropagation(); const a = TK.debug.live().actions?.[i]; if (a) TK.act(a) }; box.append(b) } })

  // Somebody stands behind the paper moon. The lamp behind them is the only light.
  TAREEKH.art('c03_saans',(box,s,c) => {
    box.classList.add('s-box'); const moon = c.el('div','s-moon'); moon.append(c.photo('c03_peeche'))
    svg(moon,'0 0 900 900','<defs><clipPath id="c03half"><path d="M560 48A409 409 0 1 0 842 690A328 328 0 0 1 560 48Z"/></clipPath></defs><g clip-path="url(#c03half)"><g class="s-man"><image width="900" height="900" href="'+TK.asset('art','c03_sunta')+'"/></g></g>','s-shadow')
    box.append(moon); const cold = s.phone ? c.el('div','s-phone') : null; if (cold) box.append(cold)
    if (window.TAREEKH_FAST) return
    return loop(box,() => { const page = box.closest('.t-page'), ring = page?.querySelector('.k-hold'), p = parseFloat(ring?.style.getPropertyValue('--p')) || 0; box.style.setProperty('--gone',clamp((p-.55)/.42,0,1)); box.classList.toggle('held',!!page?.querySelector('.k-press-hold.on')) })
  })

  // Raju stands in the torch beam. What we see is his shadow on the paper moon: nobody has a picture of him.
  // Head and shoulders are the outline of a real waiter. The light comes through his plastic pen and through the note.
  TAREEKH.art('c03_raju',(box,s,c) => {
    box.classList.add('r-box'); if (s.bare) box.classList.add('bare'); const back = c.photo('c03_raju','r-back'), cast = c.el('div','r-cast'); box.append(back,cast,c.el('div','r-beam'))
    const man = c.el('div','r-lay r-body'); man.append(c.photo('c03_ladka')); svg(man,'0 0 400 360','<defs><linearGradient id="c03pen" x1="0" x2="1"><stop offset="0" stop-color="#0d1c5c"/><stop offset=".45" stop-color="#3f6be0"/><stop offset="1" stop-color="#0d1c5c"/></linearGradient></defs><g class="r-pen" transform="rotate(27 236 78)"><rect x="231.5" y="30" width="7" height="62" rx="3" fill="url(#c03pen)"/><rect x="231" y="26" width="8" height="19" rx="3" fill="#0b1233"/><rect x="237.500" y="30" width="2" height="22" rx="1" fill="#0b1233"/></g>','r-pens','xMidYMid meet')
    const fly = c.el('div','r-lay r-fly'); svg(fly,'0 0 400 360','<defs><linearGradient id="c03note" x1="0" y1="0" x2="1" y2="1"><stop offset="0" stop-color="#8d887c"/><stop offset=".5" stop-color="#6d695f"/><stop offset="1" stop-color="#545048"/></linearGradient></defs><g class="r-note"><path d="M276 36Q330 24 384 34L387 82Q330 72 281 86Z" fill="url(#c03note)"/><path d="M352 31L356 77" stroke="#2f4a3a" stroke-width="1.6" stroke-dasharray="5 2.500"/><ellipse cx="331" cy="55" rx="11" ry="14" fill="#4a463e" opacity=".75"/><path d="M325 69Q331 60 337 69" fill="none" stroke="#4a463e" stroke-width="3" opacity=".7"/><text x="285" y="72" font-family="Reader, sans-serif" font-weight="700" font-size="21" fill="#24211c" opacity=".85" transform="rotate(-7 285 72)">500</text></g>','','xMidYMid meet')
    const arm = c.el('div','r-lay r-arm'); arm.append(c.photo('c03_haath'))
    cast.append(man,fly,arm)
    for (const [x,y,a,b] of [[156,64,-70,-26],[196,22,-14,-50],[250,60,64,-34]]) { const d = c.el('i','r-drop'); d.style.cssText = 'left:'+x/4+'%;top:'+y/3.6+'%;--a:'+a+'%;--b:'+b+'%'; cast.append(d) }
  })

  // The back of Kale's board: real planks. The page writes on them.
  TAREEKH.art('c03_board',(box,s,c) => { box.classList.add('t-board'); box.append(c.photo('c03_hawa','b-bg'),c.photo('c03_takhta','b-wood')) })
  // A strip cut off a print. Only an edge of her.
  TAREEKH.art('c03_patti',(box,s,c) => { box.classList.add('p-box'); const strip = c.el('div','p-strip'); strip.append(c.photo('mysa')); box.append(c.photo('phoneAbhishek','p-bg'),strip) })

  // =====================================================================================
  // 5 · Fort, and the phone at night
  // =====================================================================================
  // Three case files. The last line is the same on all of them.
  TAREEKH.art('c03_files',(box,s,c) => {
    box.classList.add('f-files'); const {el,t} = c; box.append(c.photo('fort','f-desk'))
    ;[['2016','Daksh Raizada'],['2012','Kunal Sethi'],['2014','Lata Pawar']].forEach(([y,name],i) => { const f = el('div','f-file'); f.style.setProperty('--i',i); f.append(c.photo('c03_kraft','f-kraft'),el('i','f-string'),el('small',null,t(['Case','Case'])+' '+y),el('b',null,name),el('span',null,t(['Vakeel','Lawyer'])),el('em',null,'Mysa Sahay')); box.append(f) })
  })

  // Two calls at once. The answer buttons below never move; everything else does.
  TAREEKH.art('c03_ring',(box,s,c) => {
    const {el,t} = c; box.classList.add('c-box'); const phone = el('div','c-phone'); box.append(phone)
    const half = (id,name,i) => { const [who,note] = t(name).split(' ('), b = el('button','c-call '+id); b.type = 'button'; const p = TK.person(TK.debug.chapter,id), av = el('span','c-av'); av.append(el('i'),el('i'),TK.face(p,'mid')); const text = el('span','c-name'); text.append(el('b',null,who),el('small',null,note ? '('+note : '')); b.append(av,text,TK.icon('phone')); b.onclick = () => { const a = TK.debug.live().actions?.[i]; if (a) TK.act(a) }; b.tabIndex = -1; phone.append(b); return b }
    const calls = [half('kunal',s.a,0),half('abhishek',s.b,1)]
    if (window.TAREEKH_FAST) { calls[0].classList.add('now'); return }
    let next = 0, k = 1, n = 0, wait = 0, gone = false, seen = false
    return loop(box,x => {
      const num = document.querySelector('.t-clock b')?.textContent; if (num && !seen) { seen = true; document.querySelector('.t-choices')?.scrollIntoView({block:'nearest',behavior:'instant'}) }
      if (num && +num <= 5 && !gone) { gone = true; calls[0].classList.remove('now'); calls[0].classList.add('gone'); calls[0].disabled = true; calls[0].querySelector('.c-name small').textContent = t(['Missed call','Missed call']); c.fx.sound('tick'); const b = document.querySelector('.t-choices button'); if (b) { b.disabled = true; b.classList.add('c-gone') } }
      wait ||= x+250; if (x < wait || x < next) return; const left = +(num || 15), gap = clamp(560+left*42,560,1300); next = x+gap; k = gone ? 1 : 1-k; n++; calls.forEach((b,i) => { b.classList.remove('now'); if (i === k) { void b.offsetWidth; b.classList.add('now') } }); phone.style.setProperty('--shift',((n%4)-1.5)*.7+'cqw'); phone.style.setProperty('--turn',((n*7)%5-2)*.5+'deg'); if (n > 1) { if (k) hit('marimba'); else c.fx.sound('ring') } c.fx.buzz(left < 8 ? [60,40,60] : 60) })
  })

  // Kunal is online for two seconds at a time. The word at the top follows the marker of the game below it.
  TAREEKH.art('c03_online',(box,s,c) => {
    const {el,t} = c; box.classList.add('w-box'); const head = el('header'); const state = el('small'); const name = el('span'); name.append(el('b',null,t(s.name)),state); head.append(TK.face(TK.person(TK.debug.chapter,'kunal')),name); const body = el('div','w-thread')
    for (const [at,k] of [['21:12',.62],['21:13',.8],['21:15',.5]]) { const p = el('p'); p.style.setProperty('--w',k); p.append(TK.icon('del'),el('span',null,t(['Ye message mita diya gaya','This message was deleted'])),el('small',null,at)); body.append(p) }
    const dots = el('p','w-dots'); dots.append(el('i'),el('i'),el('i')); body.append(dots); box.append(head,body)
    const set = (k,text) => { if (box.dataset.now !== k) { box.dataset.now = k; state.textContent = t(text) } }; set('off',['last seen 21:15','last seen 21:15'])
    if (window.TAREEKH_FAST) return
    return loop(box,() => { const f = box.parentNode, m = f?.querySelector('.k-beat .mark'), z = f?.querySelector('.k-beat .zone'); if (!m || !z) return; const x = parseFloat(m.style.left), a = parseFloat(z.style.left), b = a+parseFloat(z.style.width); if (x >= a && x <= b) set('on',['online','online']); else if (x > a-13 && x < b+13) set('type',['likh raha hai…','typing…']); else set('off',['last seen 21:15','last seen 21:15']) })
  })
})()
