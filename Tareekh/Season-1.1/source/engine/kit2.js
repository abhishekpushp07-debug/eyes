// Plays that came with version 1.1: write with your own finger, build a sentence, touch nothing, join the blanks, keep a thumb over something.
;(() => {
  'use strict'
  const TK = TAREEKH, K = TK.kit, {el,icon,t,face,fx} = TK, T = (hi,en) => t([hi,en]), clamp = (x,a = 0,b = 1) => Math.max(a,Math.min(b,x))
  // ---------- ink: what the player wrote by hand, kept for later chapters. A stroke is a flat list of shares of the line: x,y,x,y…
  const ink = TK.ink = {
    draw(cv,strokes,color = 'rgba(30,46,120,.93)',upto = 1e9) {
      const k = Math.min(2,devicePixelRatio || 1), W = cv.clientWidth || 300, H = cv.clientHeight || 60, g = cv.getContext('2d'); if (cv.width !== Math.round(W*k)) { cv.width = Math.round(W*k); cv.height = Math.round(H*k) } g.setTransform(k,0,0,k,0,0); g.clearRect(0,0,W,H); g.lineCap = g.lineJoin = 'round'; g.strokeStyle = g.fillStyle = color
      let left = upto; for (const s of strokes) { if (s.length === 2) { g.beginPath(); g.arc(s[0]*W,s[1]*H,1.8,0,7); g.fill() } for (let i=2;i<s.length;i+=2) { if (left-- <= 0) return; const x = s[i]*W, y = s[i+1]*H, a = s[i-2]*W, b = s[i-1]*H; g.lineWidth = clamp(4.2-Math.hypot(x-a,y-b)*.14,1.8,4)*Math.max(.7,H/64); g.beginPath(); g.moveTo(a,b); g.lineTo(x,y); g.stroke() } }
    },
    // about 200 points are enough to know a handwriting again
    save(key,strokes) { const all = strokes.reduce((n,s) => n+s.length/2,0), step = Math.max(1,Math.ceil(all/220)); const out = strokes.map(s => { const o = []; for (let i=0;i<s.length;i+=2) if (i/2 % step === 0 || i === s.length-2) o.push(Math.round(s[i]*1000)/1000,Math.round(s[i+1]*1000)/1000); return o }); (TK.host.db.ink ||= {})[key] = out; TK.host.store() },
    get(key) { const x = TK.host.db.ink?.[key]; return x?.length ? x : null },
    view(o) { const list = (Array.isArray(o) ? o : [o]).map(x => typeof x === 'string' ? {key:x} : x).filter(x => ink.get(x.key)); if (!list.length) return null
      const box = el('div','p-ink'); for (const x of list) { const row = el('div','p-inkrow'), cv = el('canvas'); if (x.head) row.append(el('small',null,t(x.head))); cv.setAttribute('role','img'); cv.setAttribute('aria-label',t(x.head) || T('Tumhari likhaai','Your handwriting')); row.append(cv); if (x.cut) row.classList.add('cut'); box.append(row); const paint = () => ink.draw(cv,ink.get(x.key)); setTimeout(paint,0); new ResizeObserver(paint).observe(cv) } return box }
  }
  // A place to write: ghost letters underneath, the player's strokes on top
  ink.pad = (api,word,{key,onlift,onwrite,done,idle = 1200} = {}) => {
    const box = el('div','p-pad'), ghost = el('span','p-ghost',word), cv = el('canvas'); box.append(ghost,cv); let strokes = [], cur = null, over = false, lifts = 0, timer
    const cols = Math.max(6,Math.min(16,word.length)), share = () => { const seen = new Set(); for (const s of strokes) for (let i=0;i<s.length;i+=2) { const x = (s[i]-.04)/.92; if (x >= 0 && x < 1) seen.add(Math.floor(x*cols)) } return seen.size/cols }
    const at = e => { const r = cv.getBoundingClientRect(); return [clamp((e.clientX-r.left)/r.width),clamp((e.clientY-r.top)/r.height)] }, paint = () => ink.draw(cv,strokes)
    cv.onpointerdown = e => { if (over) return; e.preventDefault(); clearTimeout(timer); try { cv.setPointerCapture(e.pointerId) } catch {} cur = at(e); strokes.push(cur); ghost.classList.add('faint'); api.sound('tick'); paint() }
    cv.onpointermove = e => { if (!cur || over) return; const [x,y] = at(e), n = cur.length; if (Math.hypot((x-cur[n-2])*cv.clientWidth,(y-cur[n-1])*cv.clientHeight) < 2.4) return; cur.push(x,y); if (n % 28 === 0) { api.sound('type'); api.buzz(5) } paint(); onwrite?.(share()) }
    cv.onpointerup = cv.onpointercancel = () => { if (!cur || over) return; cur = null; const s = share(); if (s >= .8) timer = setTimeout(finish,idle); else { lifts++; onlift?.(s,lifts) } }
    const finish = () => { if (over) return; over = true; clearTimeout(timer); box.classList.add('dry'); if (key && strokes.length) ink.save(key,strokes); done?.({lifts,own:strokes.length > 0}) }
    const auto = () => { if (over) return; over = true; clearTimeout(timer); strokes = []; paint(); ghost.classList.remove('faint'); ghost.classList.add('typed'); done?.({lifts,own:false}) }
    const ro = new ResizeObserver(paint); ro.observe(cv)
    return {box,finish,auto,share,wipe() { if (!over) { strokes = []; paint(); onwrite?.(0) } },stop() { ro.disconnect(); clearTimeout(timer) },get lifts() { return lifts }}
  }

  // ---- Write it with your own finger. {word, ink, paper:{head,lines,foot}, at:line, tip, pause, count:{key}, echo:[{at,t}]}
  K.pen = api => {
    const {frame,controls,data:d,button} = api, heard = new Set(), n = api.paper(d.paper), desk = el('div','t-visual desk'); if (d.desk) { desk.classList.add('photo'); desk.style.isolation = 'isolate'; desk.append(api.visual(d.desk)) } desk.append(n); frame.append(desk)
    const row = n.querySelectorAll('.t-paper-body p')[d.at ?? 0]; row.classList.add('p-line'); const end = r => { bar.hidden = tip.hidden = true; api.sound('note'); api.buzz(18); if (d.count) api.count(d.count.key,r.lifts); api.later(() => api.win(d.count ? {set:{[d.count.key]:r.lifts}} : undefined),1300) }
    const pad = ink.pad(api,t(d.word),{key:d.ink,onlift:(s,k) => { if (s > .03) api.say(k > 1 && d.pause2 || d.pause) },onwrite:s => (d.echo || []).forEach((e,i) => { if (!heard.has(i) && s >= e.at) { heard.add(i); api.say(e.t) } }),done:end}); row.replaceChildren(pad.box)
    const tip = el('p','k-tip',t(d.tip) || T('Ungli se likho','Write with your finger')), bar = el('div','k-two'); bar.append(button('t-choice',T('Mitao','Wipe'),() => { pad.wipe(); api.sound('paper') }),button('t-choice',T('Mere liye likh do','Write it for me'),() => pad.auto())); controls.append(tip,bar); if (api.scene.actions?.length) api.put()
    return {solve() { pad.auto() },stop() { pad.stop() }}
  }

  // ---- Say it in your own sentence. {line with {0} {1}, chips:[…], ok:[chip for each gap] or free:true, gives:[flag for each chip of gap `by`], by, wrong, button}
  K.build = api => {
    const {frame,controls,data:d,button} = api, N = (t(d.line).match(/\{\d\}/g) || []).length; let put = api.part.put || Array(N).fill(null), cur = 0, over = false
    if (api.scene.art) frame.append(api.visual(api.scene.art)); const card = el('div','p-build'); frame.append(card); const pool = el('div','p-chips'); controls.append(pool); const ok = button('t-choice main',d.button ? t(d.button) : T('Yahi bolna hai','Say it'),() => check()); controls.append(ok)
    const chips = d.chips.map((x,i) => { const b = el('button','p-chip'); b.type = 'button'; b.append(el('span',null,t(x))); b.onclick = () => tap(i); pool.append(b); return b })
    const draw = () => { card.replaceChildren(); const p = el('p'); t(d.line).split(/(\{\d\})/).forEach(x => { const m = /^\{(\d)\}$/.exec(x); if (!m) return p.append(x); const k = +m[1], b = el('button','p-gap'+(put[k] != null ? ' full' : '')+(cur === k ? ' cur' : ''),put[k] != null ? t(d.chips[put[k]]) : '……'); b.type = 'button'; b.onclick = () => { if (over) return; if (put[k] != null) { put[k] = null; api.sound('paper') } cur = k; draw() }; p.append(b) }); card.append(p); chips.forEach((b,i) => { b.disabled = over || put.includes(i); b.classList.toggle('used',put.includes(i)) }); ok.disabled = put.some(x => x == null) }
    const tap = i => { if (over || put.includes(i)) return; const k = put[cur] == null ? cur : put.findIndex(x => x == null); if (k < 0) return; put[k] = i; api.sound('latch'); api.buzz(10); const next = put.findIndex(x => x == null); cur = next < 0 ? k : next; api.save({put}); api.say(null); draw() }
    const check = () => { if (put.some(x => x == null) || over) return; if (d.free) { over = true; draw(); api.sound('note'); const g = d.gives?.[put[d.by || 0]]; return api.later(() => api.win(g ? {set:g} : undefined),900) }
      const bad = put.findIndex((x,k) => ![].concat(d.ok[k]).includes(x)); if (bad < 0) { over = true; draw(); card.classList.add('right'); api.sound('latch'); api.buzz([14,30,14]); return api.later(() => api.win(),1200) } const good = put.filter((x,k) => [].concat(d.ok[k]).includes(x)).length; api.miss(d.why?.[put[bad]] || d.wrong); put[bad] = null; cur = bad; api.save({put}); draw(); if (good) api.near(N+' mein se '+good+' sahi.',good+' of '+N+' right.') }
    draw(); return {solve() { put = Array(N).fill(null); cur = 0; const w = d.free ? d.chips.map((_,i) => i).slice(0,N) : d.ok.map(x => [].concat(x)[0]); w.forEach((x,k) => { cur = k; tap(x) }); check() },tool() { const k = put.findIndex((x,i) => ![].concat(d.ok?.[i] ?? []).includes(x)); if (d.free || k < 0) return false; put[k] = null; cur = k; tap([].concat(d.ok[k])[0]); return true }}
  }

  // ---- The right move is to touch nothing. {sec, label, slip, sound}
  K.still = api => {
    const {frame,controls,data:d} = api; if (api.scene.art) frame.append(api.visual(api.scene.art)); const ring = el('div','p-still'), glow = el('i'), word = el('b',null,t(d.label)); ring.append(glow,word); frame.append(ring); controls.append(el('p','k-tip',T('Kuch mat chhuo. Haath hata lo.','Touch nothing. Take your hands off.')))
    let left = d.sec, last = 0, over = false, bell = 0, armed = false; const go = () => { armed = true }; api.later(go,900)
    const slip = () => { if (over || !armed) return; if (left < d.sec-.4) { api.say(d.slip); api.sound('breath'); api.buzz([20,30,20]) } left = d.sec }
    const down = e => { if (!frame.isConnected || e.target.closest?.('.t-hud,.t-help,.t-sheet')) return; slip() }
    addEventListener('pointerdown',down,true); addEventListener('keydown',down,true)
    const end = () => { if (over) return; over = true; ring.classList.add('done'); api.later(() => api.win(),700) }
    api.raf(x => { const dt = last ? Math.min(.1,(x-last)/1000) : 0; last = x; if (over || !armed) return; left -= dt; bell += dt; if (d.sound && bell > 1.6 && left > d.sec*.35) { bell = 0; api.sound(d.sound); api.buzz([40,50,40]); glow.classList.remove('on'); void glow.offsetWidth; glow.classList.add('on') } ring.style.setProperty('--p',clamp(1-left/d.sec)); if (left <= 0) end() })
    return {solve() { end() },stop() { removeEventListener('pointerdown',down,true); removeEventListener('keydown',down,true) }}
  }

  // ---- One line of a page can be read for two seconds. {paper, at, wait, sec, got, gone, set}
  K.glimpse = api => {
    const {frame,controls,data:d,button} = api, desk = el('div','t-visual desk'), n = api.paper(d.paper); desk.append(n); frame.append(desk); const rows = [...n.querySelectorAll('.t-paper-body p')]; let seen = false, open = false
    n.classList.add('p-blur'); const row = rows[d.at]; row.tabIndex = 0; row.setAttribute('role','button'); const take = () => { if (!open || seen) return; seen = true; row.classList.add('kept'); api.sound('latch'); api.buzz([20,30,20]); api.say(d.got) }; n.onclick = take; row.onkeydown = e => { if (e.key === 'Enter') take() }
    api.later(() => { open = true; row.classList.add('clear'); api.sound('tick') },(d.wait || 1.6)*1000); api.later(() => { open = false; if (!seen) { row.classList.remove('clear'); api.say(d.gone) } },((d.wait || 1.6)+(d.sec || 2))*1000)
    const b = button('t-choice main',api.scene.win.label,() => { b.disabled = true; api.win(seen ? {set:d.set} : undefined) }); controls.append(b)
    return {solve() { if (Math.random() < .5) { seen = true } b.onclick() }}
  }

  // ---- Three blanks, one face. {who, blanks:[{t,key}], note}
  K.join = api => {
    const {frame,controls,data:d} = api, p = api.person(d.who), box = el('div','p-join'), mid = el('button','p-joinface'); mid.type = 'button'; const pic = d.art ? api.visual(d.art) : null; if (pic) mid.append(pic); else mid.append(face(p,'big')); mid.append(el('span',null,t(d.name))); const done = new Set(api.part.done || []); let sel = null, over = false
    const notes = d.blanks.map((x,i) => { const b = el('button','p-note'); b.type = 'button'; const pin = x.key && api.flags[x.key], who = pin && api.person(pin), when = TK.host.db.pins?.[x.key]?.d; b.append(el('span',null,t(x.t))); if (who) b.append(el('small',pin === d.who ? 'yes' : '',T('Tumne lagaya: ','You pinned: ')+t(who.name)+(when ? ' · '+when : ''))); b.onclick = () => tap(i); box.append(b); return b }); box.append(mid); frame.append(box); controls.append(el('p','k-tip',t(d.tip)))
    const draw = () => notes.forEach((b,i) => { b.classList.toggle('on',done.has(i)); b.setAttribute('aria-pressed',String(sel === i)) })
    const tap = i => { if (over || done.has(i)) return; sel = sel === i ? null : i; api.sound('click'); draw() }
    mid.onclick = () => { if (over) return; if (sel == null) { const k = d.blanks.findIndex((_,i) => !done.has(i)); if (k < 0) return; sel = k; draw(); return api.say(d.first) } done.add(sel); sel = null; api.save({done:[...done]}); api.sound(['latch','sting','slam'][done.size-1] || 'latch'); api.buzz([20,30,20*done.size]); draw(); api.say(d.say?.[done.size-1]); if (done.size === d.blanks.length) { over = true; mid.classList.add('known'); api.later(() => api.win(),1700) } }
    draw(); if (done.size === d.blanks.length) { over = true; api.later(() => api.win(),200) }
    return {solve() { d.blanks.forEach((_,i) => { if (!done.has(i)) { sel = i; mid.onclick() } }) }}
  }

  // ---- Keep a thumb over something while somebody reads. Lifting it is the choice. {x,y,sec,label,reads:[…]} actions: [lift…, hide]
  K.cover = api => {
    const {frame,controls,data:d} = api; frame.append(api.visual(d.art)); const b = el('button','p-thumb'); b.type = 'button'; b.style.left = d.x+'%'; b.style.top = d.y+'%'; b.append(el('span',null,t(d.label))); frame.append(b); const read = el('p','p-reads'); frame.append(read); const bar = el('i','p-coverbar'); frame.append(bar)
    let down = false, held = 0, last = 0, over = false, line = -1; api.put(); setTimeout(() => { if (frame.isConnected) api.arrive() },60)
    const n = () => (api.scene.actions || []).filter(a => TK.open(TK.host.now,a)).length, end = i => { if (over) return; over = true; api.choose(i) }
    b.onpointerdown = e => { e.preventDefault(); try { b.setPointerCapture(e.pointerId) } catch {} down = true; b.classList.add('on'); api.sound('click'); api.buzz(12) }; b.oncontextmenu = e => e.preventDefault()
    b.onpointerup = b.onpointercancel = () => { if (!down || over) return; down = false; b.classList.remove('on'); if (held > 1.2) { b.classList.add('off'); api.sound('sting'); end(0) } else held = 0 }
    api.raf(x => { const dt = last ? Math.min(.1,(x-last)/1000) : 0; last = x; if (!down || over) return; held += dt; const k = Math.min(d.reads.length-1,Math.floor(held/d.sec*d.reads.length)); if (k !== line) { line = k; read.textContent = t(d.reads[k]); read.classList.remove('in'); void read.offsetWidth; read.classList.add('in'); api.sound('voice') } bar.style.width = Math.min(100,held/d.sec*100)+'%'; if (held >= d.sec) end(n()-1) })
    return {solve() { end(Math.random() < .5 ? 0 : n()-1) }}
  }
})()
