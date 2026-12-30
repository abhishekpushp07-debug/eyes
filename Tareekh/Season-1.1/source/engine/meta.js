// The game around the story: points in hand, streak, tea, cards, tools, ghosts, the shrinking circle.
// One loop: catch what is wrong → points in hand grow → bank them or risk them → spend them on ways to play → harder chapter.
// Nothing here ever runs in a scene marked quiet (grief, confessions). The story comes first.
;(() => {
  'use strict'
  const TK = TAREEKH, {el,icon,button,face,t,fx} = TK, H = () => TK.host, fast = () => !!window.TAREEKH_FAST && !window.TAREEKH_META
  const T = (hi,en) => t([hi,en])
  const D = TK.metaData = {locks:[],suspects:[], // the rest is written with each chapter (chapters/cNN/context.txt)
    get facts() { return Object.fromEntries(Object.entries(TK.extra || {}).map(([n,x]) => [n,x.facts])) }, get memories() { return Object.fromEntries(Object.entries(TK.extra || {}).filter(([,x]) => x.memory).map(([n,x]) => [n,x.memory])) }}
  const S = TK.score, KIND = S.KIND // the rules of the points: engine/score.js
  const TAGS = {chai:['chai','tea','cup'],garam:['lagataar','streak','fire'],nazar:['nazar','eyes','eye'],sawaal:['sawaal','questions','chat'],waqt:['waqt','timing','time'],khatra:['khatra','risk','risk']}
  const CARDS = {
    kadak:{tags:S.TAGS.kadak,n:['Kadak chai','Strong tea'],d:['Abhi 2 chai milegi.','Two cups, right now.']},
    zidd:{tags:S.TAGS.zidd,n:['Zidd','Stubborn'],d:['Har hisse ki pehli galti maaf.','The first mistake in each part is forgiven.']},
    nazar:{tags:S.TAGS.nazar,n:['Teekhi nazar','Sharp eyes'],d:['Torch ka gola bada. Chhupi cheezein chamakti hain.','A wider torch. Hidden things glint.']},
    sakht:{tags:S.TAGS.sakht,n:['Sakht sawaal','Hard questions'],d:['Sahi andaaz se poochho, toh ek sach line hat jaati hai.','Ask the right way and one true line drops out.']},
    theek:{tags:S.TAGS.theek,n:['Theek waqt','On the dot'],d:['“Perfect” ka waqt dugna lamba.','The “perfect” window is twice as wide.']},
    himmat:{tags:S.TAGS.himmat,n:['Himmat','Nerve'],d:['Khatra ab 3 nahi, 4 guna deta hai.','Risk pays 4 times, not 3.']},
    adrak:{tags:S.TAGS.adrak,pack:1,n:['Adrak waali','With ginger'],d:['Har chai ke saath lagataar +1.','Every cup adds 1 to your streak.']},
    gawah:{tags:S.TAGS.gawah,pack:1,n:['Gawah ka darr','Shaken witness'],d:['Jhooth pakdo, toh haath ke point dugne.','Catch a lie and the points in your hand double.']},
    khoji:{tags:S.TAGS.khoji,pack:2,n:['Khoji','Snoop'],d:['Har chhupi cheez par ek chai.','A cup of tea for every hidden thing.']},
    ghadi:{tags:S.TAGS.ghadi,pack:2,n:['Ghadi ki tik','Clockwork'],d:['“Perfect” par lagataar +2.','A “perfect” adds 2 to your streak.']},
    beema:{tags:S.TAGS.beema,pack:3,n:['Beema','Insurance'],d:['Khatra haaro, toh bhi aadhe point bachte hain.','Lose a risk and you still keep half.']},
    tijori:{tags:S.TAGS.tijori,pack:3,n:['Tijori','Strongbox'],d:['Jama karne par bhi lagataar nahi tootta.','Banking no longer breaks your streak.']}
  }
  const TOOLS = {
    lens:{n:['Abhishek ka lens','Abhishek’s lens'],d:['Tasveer, video, kaagaz: jawab ke aas paas ka hissa chamka deta hai.','Pictures, footage, papers: it lights up the area around the answer.'],on:['search','spot','line','scrub'],cost:1500,icon:'tool'},
    carbon:{n:['Hira ka carbon paper','Hira’s carbon paper'],d:['Phate, kaale, ulte kaagaz: ek tukda apni jagah laga deta hai.','Torn, inked, muddled papers: it puts one piece right.'],on:['redact','tear','order','match','sort','lock'],cost:4000,icon:'book'},
    phones:{n:['Mini ke headphone','Mini’s headphones'],d:['Awaaz aur jodi waale puzzle: ek galat jawab hata deta hai.','Sounds and links: it takes away one wrong answer.'],on:['listen','pick','link'],cost:8000,icon:'on'}
  }
  const SHOP = [['tool','lens'],['cup',4,2500],['pack',1,2000],['tool','carbon'],['pack',2,5000],['cup',5,6000],['tool','phones'],['pack',3,9000]]
  const PACKN = {1:['Naye patte: Adrak waali, Gawah ka darr','New cards: With ginger, Shaken witness'],2:['Naye patte: Khoji, Ghadi ki tik','New cards: Snoop, Clockwork'],3:['Naye patte: Beema, Tijori','New cards: Insurance, Strongbox']}
  // ---------- state
  Object.assign(D,{cards:CARDS,tools:TOOLS,shop:SHOP,packs:PACKN,tags:TAGS})
  const own = () => { const db = H().db; return db.own ||= {points:0,tools:{},cup:3,packs:{},locks:{},mem:{},pick:{},seen:{},day:''} }
  const run = () => { const s = H().slot(H().c.n); return s.run ||= fresh() }
  const fresh = () => S.fresh(own().cup)
  const has = id => S.has(run(),id)
  const base = () => S.base(H().c.n)
  const partNo = () => { const r = H().route; for (let i = r.length-1; i >= 0; i--) { const s = H().c.map.get(r[i].id); if (s?.part) return s.part } return 1 }
  const scored = v => S.scored(H().c.n,v)
  const total = () => S.total(H().c)
  const par = () => S.par(H().c.n,total())
  const stars = p => S.stars(p,par())
  const goalAt = p => S.goal(p,par())
  const tagsHeld = tag => S.held(run(),tag)
  const save = () => H().store()
  // One new part of the game at a time (score.js: S.FROM)
  const reach = () => Math.max(0,...Object.entries(H().db.ch).filter(([,x]) => x.done).map(([n]) => +n))
  const is = (what,part) => S.on(what,H().c?.n || 1,part ?? partNo(),reach())
  const coach = (key,hi,en) => { if (own().seen[key] || fast()) return null; own().seen[key] = 1; save(); return el('p','m-coach',T(hi,en)) }
  const num = n => Math.round(n).toLocaleString('en-IN')
  const once = (key,hi,en) => { const o = own(); if (o.seen[key] || fast()) return false; o.seen[key] = 1; save(); return true }
  const M = TK.meta = {}
  M.scored = scored; M.is = is
  M.chapter = (n,isNew) => { if (isNew) { const s = H().slot(n); s.run = fresh() } }
  // ---------- the belt at the bottom: tea, streak, points in hand
  let belt, cool, heatAt = 0
  M.belt = (v,state) => {
    belt?.remove(); belt = null; clearInterval(cool); const page = H().page; page.classList.remove('belted')
    if (!v || v.end || !scored(v) || state.part?.solved && !state.part?.paid) return
    page.classList.add('belted'); belt = el('div','m-belt'); H().app.append(belt); paint()
    heatAt = Date.now()
    if (H().db.timer && state.part.started && !fast() && is('cool')) {
      const touch = () => { heatAt = Date.now() }; page.addEventListener('pointerdown',touch); page.addEventListener('pointermove',touch)
      cool = setInterval(() => { if (!belt?.isConnected || H().sheet.open || document.hidden || page.classList.contains('solved') || page.classList.contains('gate') || page.classList.contains('reread')) { if (!belt?.isConnected) clearInterval(cool); else heatAt = Date.now(); return } const r = run(), left = 1-(Date.now()-heatAt)/45000; belt.querySelector('.m-cool')?.style.setProperty('--left',Math.max(0,left)); if (left <= 0 && r.m > 1) { r.m--; heatAt = Date.now(); fx.sound('tick'); paint(); save() } },400)
    }
  }
  function paint(bump) {
    if (!belt) return; const r = run(), max = Math.max(own().cup,r.chai)
    const cups = button('m-cups',T('Chai','Tea'),() => help('chai')); cups.replaceChildren(...Array.from({length:max},(_,i) => { const x = icon('cup'); if (i >= r.chai) x.classList.add('empty'); return x })); cups.setAttribute('aria-label',T('Chai: ','Tea: ')+r.chai)
    const st = button('m-streak x'+r.m,'',() => help('streak')); st.replaceChildren(icon('fire'),el('b',null,'×'+r.m),el('i','m-cool')); st.setAttribute('aria-label',T('Lagataar ×','Streak ×')+r.m)
    const g = ghostGap(), pot = el('div','m-pot'); pot.append(el('small',null,g == null ? T('haath mein','in hand') : T('pichhli baar se ','last time ')+(g >= 0 ? '+' : '−')+num(Math.abs(g))),el('b',null,num(r.pot))); if (g != null) pot.classList.add(g >= 0 ? 'ahead' : 'behind')
    const bank = button('m-bank',T('Jama karo','Bank it'),() => deposit()); bank.disabled = !r.pot
    belt.replaceChildren(...(is('tea') ? [cups] : []),st,pot,...(is('bank') ? [bank] : [])); if (bump && !fx.calm()) pot.animate([{transform:'scale(1)'},{transform:'scale(1.18)'},{transform:'scale(1)'}],{duration:340})
  }
  M.paint = paint
  function deposit(silent) {
    const got = S.bank(run()); if (!got) return; own().points += got; save(); if (!silent) { fx.sound('coin'); fx.buzz([12,30,12]); H().toast('+'+num(got)+' '+T('case file mein jama','banked in your case file'),'purse') } paint(true)
  }
  M.deposit = deposit
  // How far ahead of your own best run you are, at this same puzzle
  function ghostGap() { const s = H().slot(H().c.n), g = s.ghost; if (!g || !g.trace?.length) return null; const r = run(), last = r.trace.at(-1)?.[0], here = last ? g.trace.find(x => x[0] === last)?.[1] ?? g.trace[Math.min(g.trace.length,r.trace.length)-1]?.[1] : 0; return r.score+r.pot-(here || 0) }
  // ---------- before a puzzle: calm, risk, or the back way
  M.gate = (v,state,start) => {
    const out = [], sec = v.timer?.sec ? ' · '+v.timer.sec+' '+T('second','seconds') : ''
    if (!scored(v)) { const b = H().option({label:H().U.begin},true); b.classList.add('p-begin'); if (sec) b.append(el('small','m-sub',sec.slice(3))); b.onclick = () => start({mode:'calm'}); return [b] }
    const r = run(), pay = base()*r.m, mult = has('himmat') ? 4 : 3; let edge = is('risk') && !!r.edge?.[partNo()]
    const go = H().option({label:H().U.begin},true), small = el('small','m-sub'); go.classList.add('p-begin'); go.append(small); go.onclick = () => start({mode:edge ? 'risk' : 'safe'}); out.push(go)
    const chip = el('button','m-chip'); chip.type = 'button'; const cs = el('span'); chip.append(el('b',null,'×'+mult),cs)
    const draw = () => { small.textContent = '+'+num(pay*(edge ? mult : 1))+sec; chip.setAttribute('aria-pressed',String(edge)); go.classList.toggle('edge',edge); cs.textContent = edge ? (r.pot ? T('Khatra on. Ek galti, aur haath ke '+num(r.pot)+' gaye.','Risk is on. One mistake and the '+num(r.pot)+' in hand is gone.') : T('Khatra on. Ek galti, aur lagataar khatam.','Risk is on. One mistake and the streak is over.')) : T('Khatra lo','Take the risk') }
    chip.onclick = () => { edge = !edge; fx.sound(edge ? 'latch' : 'click'); fx.buzz(12); draw() }
    if (is('risk')) out.push(chip); draw()
    if (cutReady()) { const b = way('cut','key',T('Chor raasta','The back way'),T('Tumne do chhupi cheezein dhoondhi. Ye puzzle seedha paar.','You found two hidden things. Walk straight past this one.')); b.onclick = () => start({mode:'cut'}); out.push(b) }
    const n = is('risk') ? coach('gate','Kadam kehte hain, jo pakka ho wahi likho. Tum pakki ho? Toh ×3 dabao. Par phir ek galti bhi nahi.','Kadam says you should only write down what you’re sure of. Are you sure? Tap ×3. But then you can’t afford one mistake.') : null; if (n) out.unshift(n)
    return out
  }
  const cutReady = () => is('risk') && !run().cut && H().slot(H().c.n).secrets.length >= 2
  // ---------- during a puzzle
  M.enter = (v,state,api) => {
    if (!scored(v)) return; const type = v.play.type
    if (state.part.mode === 'cut' && !state.part.cutUsed && !fast()) { state.part.cutUsed = true; run().cut = true; save(); setTimeout(() => TK.playing?.solve(),500) }
    for (const [id,x] of Object.entries(TOOLS)) if (own().tools[id] && x.on.includes(type) && !run().use[id+partNo()] ) {
      const b = el('button','t-text-btn m-tool'); b.type = 'button'; b.append(icon(x.icon),el('span',null,t(x.n))); b.onclick = () => { if (!TK.playing?.tool?.()) return api.say(['Yahaan ye kaam nahi aayega.','It’s no use here.']); run().use[id+partNo()] = 1; save(); fx.sound('whoosh'); b.remove() }
      setTimeout(() => { if (TK.playing?.tool && b) H().page.querySelector('.t-help')?.append(b) },0)
    }
  }
  // One cup, two uses: a hint now, or the points in your hand later
  M.hint = (b,state,given,set) => {
    const v = H().live(); if (!scored(v)) return; const show = b.onclick, label = b.querySelector('span')
    const free = () => !is('tea') || (state.part.misses || 0) >= 2 || run().chai < 1 && (state.part.misses || 0) >= 1
    const name = () => { label.textContent = !is('tea') ? t(H().U.hint) : free() ? T('Abhishek ka ishara · muft','A hint from Abhishek · free') : T('Ishara · 1 chai','Hint · 1 tea'); b.classList.toggle('dry',!free() && run().chai < 1) }
    M.freshHint = name; name()
    set(() => {
      const r = run()
      if (!free()) { if (r.chai < 1) return H().say(['Chai khatam. Ek baar koshish karo, phir ishara muft milega.','You’re out of tea. Try once, and then the hint is free.']); r.chai--; if (has('adrak')) r.m = Math.min(5,r.m+1); save(); paint(); fx.sound('sip') }
      show(); name()
    })
  }
  // A mistake. Safe: you lose a step. Risk: you lose what is in your hand, unless there is tea.
  M.miss = (state,api) => {
    const v = H().live(); if (!scored(v)) return; const r = run(); M.freshHint?.()
    const x = S.miss(r,{part:partNo(),risk:state.part.mode === 'risk',fell:state.part.fell,dropped:state.part.dropped}); if (x.kind === 'none') return
    if (x.kind === 'forgiven') { save(); H().toast(T('Zidd: ye galti maaf','Stubborn: that one is forgiven'),'card'); return }
    if (x.kind === 'safe') { if (x.dropped) state.part.dropped = true; if (x.lost) H().toast('−'+num(x.lost),'purse'); save(); paint(); return }
    state.part.fell = true; save(); paint(); if (!fast()) fell(state,x.lost,x.pot,x.m)
  }
  // How close it was, one tap to try again, and the tea
  function fell(state,lost,pot,m) {
    const r = run(), box = el('section','m-fell'), sc = r.score+r.pot, goal = goalAt(sc), best = H().slot(H().c.n).ghost?.score
    box.append(el('h2',null,T('Khatra haath se gaya','The risk didn’t pay')))
    box.append(el('p',null,lost ? T('Haath ke '+num(lost)+' point gaye.','The '+num(lost)+' points in your hand are gone.') : T('Lagataar ×1 par aa gaya.','Your streak is back to ×1.')))
    box.append(bar(sc,goal,best))
    const close = () => { box.classList.add('gone'); setTimeout(() => box.remove(),200) }
    if (pot && r.chai > 0) { const b = way('tea','cup',T('1 chai, aur sab wapas','1 tea, and it all comes back'),num(pot)+' · ×'+m,() => { S.back(r,pot,m); state.part.fell = false; state.part.mode = 'safe'; save(); fx.sound('sip'); paint(true); close() }); box.append(b) }
    box.append(way('again','replay',T('Turant phir se','Straight back in'),T('Wahi puzzle, wahi khatra','Same puzzle, same risk'),() => { close(); H().retry('risk') }))
    box.append(way('calm','check',T('Aaram se poora karo','Finish it calmly'),T('Aadhe point milenge','Half the points'),() => { state.part.mode = 'safe'; save(); close() }))
    H().app.append(box); fx.sound('sting')
  }
  const way = (cls,ic,name,sub,hit) => { const b = el('button','m-way '+cls); b.type = 'button'; const x = el('span'); x.append(el('b',null,name),el('small',null,sub)); b.append(icon(ic),x); b.onclick = hit; return b }
  function bar(p,goal,best) {
    const top = Math.max(goal || p,best || 0,p,1), box = el('div','m-bar'), track = el('div','m-track'); const fill = el('i'); fill.style.width = p/top*100+'%'; track.append(fill)
    if (best) { const g = el('u'); g.style.left = Math.min(100,best/top*100)+'%'; g.title = T('tumhara best','your best'); track.append(g) }
    box.append(track,el('small',null,goal ? T('Agle star se bas '+num(goal-p)+' door',num(goal-p)+' short of the next star') : T('Teeno star','All three stars'))); return box
  }
  // ---------- a puzzle is solved: points, perfect, surprises
  M.solve = (v,state,{miss,hint,perfect}) => {
    if (!scored(v) || state.part.paid) return null
    const r = run(), risk = state.part.mode === 'risk' && !state.part.fell, got = S.earn(r,{n:H().c.n,id:v.id,type:v.play.type,risk,miss:!!miss,perfect:!!perfect,cup:own().cup}), p = got.points
    const say = {streak:k => '×'+k,risk:k => T('khatra','risk')+' ×'+k,after:() => T('galti ke baad','after a mistake'),perfect:() => 'PERFECT ×3',three:() => T('Teen patti','Three of a kind')+' ×3',pair:() => T('Jodi','A pair')+' ×1.5',comeback:() => T('wapsi','comeback')+' ×2',gawah:() => T('Gawah ka darr: haath mein dugna','Shaken witness: hand doubled'),tea:() => '+1 '+T('chai','tea')}, why = got.why.map(x => say[x[0]](x[1]))
    state.part.paid = p; save(); if (!fast()) { fx.sound('rise'+Math.min(5,r.m)); setTimeout(() => paint(true),120) }
    const row = el('div','m-earn'+(risk || perfect ? ' hot' : '')); row.append(el('b',null,'+'+num(p)),el('span',null,why.filter(Boolean).join('  ·  '))); return row
  }
  // Between a solved puzzle and the next scene: the cross-questions, or a sealed memory
  M.after = (v,state,go) => {
    if (fast() && !window.TAREEKH_META || !scored(v)) return go(); const r = run(), n = H().c.n
    const facts = seenFacts(n)
    if (!r.spike && facts.length >= 5 && (v.play.type === 'confront' && (state.part.misses || 0) < 2 || r.m >= 5) && is('jirah')) { r.spike = 2; save() } // it waits for the end of the part: never between a clue and its answer
    const mem = D.memories[n]; if (mem && !r.mem && !own().mem[n] && is('tea') && (Math.random() < 1/14 || r.count >= Math.min(9,total()-1))) { r.mem = true; own().mem[n] = 1; save(); return reveal(mem,go) }
    if (is('cards') && r.chai < own().cup && Math.random() < .12) { r.chai++; save(); H().toast(T('Philo ne ek chai bhej di','Philo has sent in a tea'),'cup') }
    go()
  }
  const seenFacts = n => { const been = new Set(H().route.map(x => x.id)); return (D.facts[n] || []).filter(f => !f[3] || been.has(f[3])) }
  // ---------- ten seconds when everybody has to answer you
  function jirah(facts,done,opt = {}) {
    const box = el('section','m-jirah'), pool = facts.map(x => [Math.random(),x]).sort((a,b) => a[0]-b[0]).map(x => x[1]); let i = 0, good = 0, bad = 0, left = 10, on = false, timer
    const card = el('div','m-q'), clock = el('div','m-ghadi'); clock.append(el('i')); const row = el('div','m-two')
    const yes = button('m-yes',T('Sach','True'),() => say(true)), no = button('m-no',T('Jhooth','False'),() => say(false)); row.append(no,yes); const tally = el('b','m-tally','0')
    box.append(el('small','m-over',opt.head || T('Ab sawaal tumhare','Now you ask')),el('h2',null,T('10 second ki jirah','Ten seconds of cross-questions')),el('p','m-lead',opt.each ? T('Jo chapter tum khel chuki ho, unki baatein. Sach ya Jhooth dabao. Har sahi jawab '+opt.each+' point.','From the chapters you’ve played. True or false. Every right answer is worth '+opt.each+' points.') : T('Sab ghabraye hue hain. Jo tumhe pata hai, us par Sach ya Jhooth dabao. Har sahi jawab 3 guna.','They’re all rattled. True or false, on what you already know. Every right answer pays three times.')))
    const go = H().option({label:['Shuru','Start']},true); go.onclick = () => { box.querySelector('.m-lead').remove(); go.remove(); box.append(clock,card,row,tally); on = true; fx.mood('tense'); next(); const t0 = Date.now(); timer = setInterval(() => { left = 10-(Date.now()-t0)/1000; clock.firstChild.style.width = Math.max(0,left*10)+'%'; box.classList.toggle('last',left < 3); if (left < 3 && Math.floor(left*2) !== box.beat) { box.beat = Math.floor(left*2); fx.sound('heart') } if (left <= 0) end() },60) }; box.append(go)
    H().app.append(box); fx.sound('sting')
    const next = () => { if (i >= pool.length) return end(); card.textContent = t([pool[i][0],pool[i][1]]); if (!fx.calm()) card.animate([{opacity:0,transform:'translateX(40px)'},{opacity:1,transform:'none'}],{duration:130}) }
    const say = x => { if (!on) return; const ok = x === !!pool[i][2]; ok ? good++ : bad++; fx.sound(ok ? 'rise'+Math.min(5,1+good) : 'error'); fx.buzz(ok ? 10 : [30,30]); box.classList.remove('ok','no'); void box.offsetWidth; box.classList.add(ok ? 'ok' : 'no'); tally.textContent = good; i++; next() }
    const end = () => {
      if (!on) return; on = false; clearInterval(timer); const pts = good*(opt.each || Math.round(base()*.5)*3); box.replaceChildren(el('small','m-over',T('Jirah poori','Done')),el('h2',null,good+' / '+(good+bad)+' '+T('sahi','right')),el('p','m-big','+'+num(pts))); const b = H().option({label:['Aage badho','Carry on']},true); b.onclick = () => { box.remove(); fx.mood('quiet'); done(pts) }; box.append(b); fx.sound('win')
    }
  }
  function reveal(m,done) {
    const box = el('section','m-mem'), env = el('button','m-env'); env.type = 'button'; env.append(icon('seal'),el('b',null,T('Ek band lifaafa','A sealed envelope')),el('small',null,T('Kholo','Open it'))); box.append(env); H().app.append(box); fx.sound('note')
    env.onclick = () => { env.classList.add('shake'); fx.sound('heart'); setTimeout(() => fx.sound('heart'),650); setTimeout(() => { fx.sound('win'); box.replaceChildren(memory(m)); const b = H().option({label:['Sambhaal ke rakho','Keep it safe']},true); b.onclick = () => { box.remove(); done() }; box.append(b) },fx.calm() ? 200 : 1700) }
  }
  function memory(m,name) { const a = el('article','m-card'); const f = el('div','t-frame'); f.append(TK.visual(m.art)); a.append(...(name === false ? [] : [el('small','m-over',T('Purani yaad','An old memory'))]),f,...(name === false ? [] : [el('h2',null,t(m.title))]),el('p',null,t(m.text))); return a }
  // ---------- between two parts: breathe, bank, choose one of three
  M.breakTime = (scene,after) => {
    const r = run(), p = scene.part, n = H().c.n; const go = after; if (scene.nobreak || p < 2 || r.breaks[p] || fast() && !window.TAREEKH_META) return after()
    if (r.spike === 2) { r.spike = true; save(); return jirah(seenFacts(n),got => { if (got) { r.pot += got; save() } M.breakTime(scene,after) }) }
    r.breaks[p] = 1; r.use = {}; save(); const host = TK.more?.hosts?.[n]?.[p], bare = host?.bare; fx.mood(''); TK.extra2?.tea(true)
    const box = el('section','m-break'+(bare ? ' bare' : '')), inn = el('div','m-mid'); const bg = el('div','m-bg'); bg.append(TK.photo(host?.art || ['chai','plate','tiffin','dadar','chair'][(n+p)%5])); box.append(bg,inn)
    const flags = H().now?.flags || {}, cup = host?.cup && 'n_cup_'+host.cup
    if (!bare) inn.append(el('small','m-over',T('Saans lo. Ghadi ruki hui hai.','Breathe. The clock has stopped.')),el('h2',null,T('Chai break','Tea break')))
    if (host) { const who = host.who && TK.person(H().c,host.who), l = el('div','p-host'); if (who) l.append(face(who)); const w = el('p'); if (who) w.append(el('b',null,t(who.name))); w.append(document.createTextNode(t(host.line))); l.append(w); inn.append(l) }
    if (host?.last && (flags[cup] || 0) > 0) inn.append(el('p','p-saucer',T('22 February se ab tak iske haath ke cup: '+flags[cup],'Cups from her since 22 February: '+flags[cup])))
    const leave = () => { if (cup) { flags[cup] = (flags[cup] || 0)+1; H().keep() } TK.extra2?.tea(false); box.remove(); go() }
    const on = H().option({label:host?.last ? ['Cup lo','Take the cup'] : ['Aage badho','Carry on']},true); on.onclick = leave
    if (bare) { inn.append(on); H().app.append(box); return }
    if (is('bank',p)) { const money = el('div','m-money'); const draw = () => { money.replaceChildren(); const a = el('p'); a.append(el('span',null,T('Haath mein','In hand')),el('b',null,num(r.pot))); const b = el('p'); b.append(el('span',null,T('Jama','Banked')),el('b',null,num(r.score))); money.append(a,b); if (r.pot) { const k = button('m-bank big',has('tijori') ? T('Jama karo','Bank it') : T('Jama karo (lagataar ×1 ho jaayega)','Bank it (streak goes back to ×1)'),() => { deposit(true); fx.sound('coin'); draw() }); money.append(k) } }; draw(); if (r.count || r.score || r.pot) inn.append(money,...(reach() || n > 1 ? [bar(r.score+r.pot,goalAt(r.score+r.pot),H().slot(n).ghost?.score)] : [])) }
    const three = is('cards',p) ? deal() : []; let took = null
    if (three.length) { inn.append(el('h3',null,T('Is chapter ke liye ek chuno','Pick one for this chapter')))
      const row = el('div','m-three'); on.disabled = true
      for (const id of three) { const c = CARDS[id], b = el('button','m-pick'); b.type = 'button'; const tg = el('span','m-tags'); for (const x of c.tags) { const z = el('i',tagsHeld(x) ? 'fit' : ''); z.append(icon(TAGS[x][2]),el('span',null,t(TAGS[x]))); tg.append(z) } b.append(el('b',null,t(c.n)),el('p',null,t(c.d)),tg)
        b.onclick = () => { if (took) return; took = id; S.take(r,id); save(); b.classList.add('taken'); [...row.children].forEach(x => { if (x !== b) x.classList.add('lost') }); on.disabled = false; fx.sound('latch'); fx.buzz(20); const s = c.tags.map(x => [x,tagsHeld(x)]).filter(x => x[1] > 1).sort((a,z) => z[1]-a[1])[0]; if (s) { const n = el('p','m-syn',s[1] > 2 ? T('Teen patti! ','Three of a kind! ')+t(TAGS[s[0]])+' ×3' : T('Jodi bani! ','That’s a pair! ')+t(TAGS[s[0]])+' ×1.5'); row.after(n); fx.sound('win') } }; row.append(b) }
      inn.append(row) }
    if (is('risk',p) && TK.auto?.scored?.[n]?.[p]) { const e = el('button','m-chip p-edge'); e.type = 'button'; const sp = el('span',null,T('Agla poora hissa khatre par khelo','Play the whole next part on the edge')); e.append(el('b',null,'×3'),sp); e.setAttribute('aria-pressed','false'); e.onclick = () => { const x = (r.edge ||= {}); x[p] = x[p] ? 0 : 1; e.setAttribute('aria-pressed',String(!!x[p])); save(); fx.sound('latch') }; inn.append(e) }
    inn.append(on); const stop = el('button','t-text-btn p-stop'); stop.type = 'button'; stop.append(icon('home'),el('span',null,T('Aaj yahin roko. Jagah save hai.','Stop here for today. Your place is saved.'))); stop.onclick = () => { r.breaks[p] = 0; if (took) r.breaks[p] = 1; save(); TK.extra2?.tea(false); box.remove(); H().leave() }; inn.append(stop); H().app.append(box)
  }
  function deal() { const r = run(), pool = Object.keys(CARDS).filter(id => !r.cards.includes(id) && (!CARDS[id].pack || own().packs[CARDS[id].pack])).map(x => [Math.random(),x]).sort((a,b) => a[0]-b[0]).map(x => x[1]); const out = []; const fits = pool.find(id => CARDS[id].tags.some(x => tagsHeld(x))); if (fits) out.push(fits); for (const id of pool) { if (out.length === 3) break; if (!out.includes(id) && !out.some(o => CARDS[o].tags[0] === CARDS[id].tags[0])) out.push(id) } for (const id of pool) { if (out.length === 3) break; if (!out.includes(id)) out.push(id) } return out.sort() }
  // ---------- the end of a chapter: stars, ghost, one more go, the circle
  M.end = (content,choices,flags) => {
    const c = H().c, s = H().slot(c.n), r = run(); if (!r.closed) { deposit(true); r.closed = true; const old = s.ghost?.score || 0; r.was = old; if (r.score > old) s.ghost = {score:r.score,trace:r.trace}; s.stars = Math.max(s.stars || 0,stars(r.score)); save() }
    if (!total() || !r.count && fast()) return
    const box = el('section','m-end'), st = el('div','m-stars'); for (let i=0;i<3;i++) { const x = icon('star'); if (i < stars(r.score)) x.classList.add('on'); st.append(x) } const head = el('div','m-endrow'); head.append(st,el('b',null,num(r.score)+' '+T('point','points'))); box.append(head,bar(r.score,goalAt(r.score),r.was || null))
    if (r.was) box.append(el('p','m-note',r.score > r.was ? T('Pichhli baar se '+num(r.score-r.was)+' aage.',num(r.score-r.was)+' ahead of your last best.') : T('Tumhara best '+num(r.was)+' hai.','Your best is '+num(r.was)+'.')))
    const again = H().route.filter((x,i,a) => s.solved[x.id]?.miss && scored(TK.view(c,x.id,x.flags)) && a.findIndex(y => y.id === x.id) === i).slice(0,3)
    if (again.length) { box.append(el('h3',null,T('Turant phir se: ye haath se nikal gaye the','Try these again, right now'))); for (const x of again) { const v = TK.view(c,x.id,x.flags); box.append(way('again','replay',t(v.title),T('+'+num(base())+' point, ek hi baar mein karo toh','+'+num(base())+' points if you get it first time'),() => H().practice(x))) } }
    if (is('shop',9)) { const shop = way('shop','purse',T('Almaari kholo','Open the cabinet'),num(own().points)+' '+T('point kharch karne ke liye','points to spend'),() => M.shop()); box.append(shop) }
    content.insertBefore(box,choices); const g = circle(c.n); if (g) content.insertBefore(g,choices)
  }
  M.practised = (id,ok) => { if (!ok) return; const o = own(); o.points += base(); const s = H().slot(H().c.n); if (s.solved[id]) s.solved[id] = {...s.solved[id],miss:0}; const r = run(); r.score += base(); s.stars = Math.max(s.stars || 0,stars(r.score)); if (r.score > (s.ghost?.score || 0)) s.ghost = {score:r.score,trace:r.trace}; save(); H().toast('+'+num(base()),'purse') }
  // Who could be behind ~Khata? Every chapter the circle gets smaller.
  function circle(n) {
    const S = D.suspects.filter(x => (x.from || 1) <= n); if (!S.length || n >= 14) return null; const inside = S.filter(x => x.out > n), gone = S.filter(x => x.out === n), next = S.filter(x => x.out === n+1).length; if (inside.length < 1) return null
    const box = el('section','m-circle'); box.append(el('h2',null,T('Shak ka ghera','The circle')),el('p',null,T('~Khata ke peechhe kaun hai? Andar abhi '+inside.length+' naam hain.','Who is behind ~Khata? There are '+inside.length+' names left inside.')))
    const ring = el('div','m-ghera'); ring.style.setProperty('--shrink',.55+.45*inside.length/S.length)
    for (const x of inside) { const p = TK.person(H().c,x.id), b = el('button','m-sus'+(own().pick[n] === x.id ? ' on' : '')); b.type = 'button'; b.append(face(p),el('span',null,t(p?.name || x.id).replace(/^(Constable|Inspector) /,''))); b.onclick = () => { own().pick[n] = x.id; save(); [...ring.children].forEach(z => z.classList.toggle('on',z === b)); fx.sound('latch'); hint.textContent = T('Likh liya. Sach saamne aayega, tab dekhenge.','Noted. We’ll see when the truth comes out.') }; ring.append(b) }
    box.append(ring); if (gone.length) { const o = el('div','m-gone'); for (const x of gone) { const p = TK.person(H().c,x.id), l = el('p'); l.append(face(p),el('span',null,t(x.why))); o.append(l) } box.append(el('h3',null,T('Aaj ghere se bahar','Out of the circle today')),o) }
    const hint = el('p','m-note',T('Sabse zyada shak kis par? Chhuo.','Who do you suspect most? Tap.')+(next ? ' '+T('Agle chapter mein ghera aur chhota hoga.','The circle shrinks again in the next chapter.') : '')); box.append(hint); return box
  }
  M.verdict = right => { const p = own().pick, first = Object.keys(p).map(Number).sort((a,b) => a-b).find(k => p[k] === right); return first || null }
  // ---------- the cabinet: where points go
  M.shop = () => {
    const o = own(), body = H().panel(T('Almaari','The cabinet')); const top = el('p','m-purse'); top.append(icon('purse'),el('b',null,num(o.points)),el('span',null,T('point','points'))); body.append(top)
    const buy = (name,desc,cost,done,can,hit,ic) => { const b = el('button','m-buy'+(done ? ' done' : '')); b.type = 'button'; const x = el('span'); x.append(el('b',null,name),el('small',null,desc)); b.append(icon(ic),x,el('em',null,done ? T('hai','yours') : num(cost))); b.disabled = done || !can || o.points < cost; b.onclick = () => { o.points -= cost; hit(); save(); fx.sound('coin'); fx.buzz([14,30,14]); M.shop() }; body.append(b) }
    body.append(el('h3',null,T('Auzaar: har hisse mein ek baar','Tools: once in every part')))
    for (const [id,x] of Object.entries(TOOLS)) buy(t(x.n),t(x.d),x.cost,!!o.tools[id],true,() => { o.tools[id] = 1 },x.icon)
    body.append(el('h3',null,T('Zyada chai, naye patte','More tea, new cards')))
    buy(T('Chautha cup','A fourth cup'),T('Har chapter 4 chai se shuru.','Start each chapter with 4 teas.'),2500,o.cup >= 4,true,() => { o.cup = 4 },'cup')
    buy(T('Paanchva cup','A fifth cup'),T('Har chapter 5 chai se shuru.','Start each chapter with 5 teas.'),6000,o.cup >= 5,o.cup >= 4,() => { o.cup = 5 },'cup')
    for (const [k,cost] of [[1,2000],[2,5000],[3,9000]]) buy(t(PACKN[k]),T('Chai break mein ye bhi aane lagenge.','They’ll start turning up in tea breaks.'),cost,!!o.packs[k],k === 1 || !!o.packs[k-1],() => { o.packs[k] = 1 },'card')
    body.append(el('h3',null,T('Band lifaafe','Locked envelopes')),el('p','t-now',T('Kholne ke liye sahi auzaar chahiye. Andar kahani ke woh hisse hain jo khel mein kahin aur nahi milte.','Each needs the right tool. Inside are parts of the story you won’t find anywhere else in the game.')))
    for (const [i,x] of D.locks.entries()) { if (o.locks[i]) { const b = el('button','m-buy done open'); b.type = 'button'; const s = el('span'); s.append(el('b',null,t(x.title)),el('small',null,T('Phir se padho','Read it again'))); b.append(icon('book'),s); b.onclick = () => read(x); body.append(b); continue } const tool = !!o.tools[x.tool]; buy(t(x.title),tool ? T('Khol sakti ho.','You can open this.') : T('Chahiye: ','Needs: ')+t(TOOLS[x.tool].n),x.cost,false,tool,() => { o.locks[i] = 1; setTimeout(() => read(x),0) },'lock') }
    const mems = Object.entries(D.memories).filter(([n]) => o.mem[n]); if (mems.length) { body.append(el('h3',null,T('Purani yaadein ','Old memories ')+mems.length+' / '+Object.keys(D.memories).length)); for (const [,m] of mems) { const b = el('button','m-buy done open'); b.type = 'button'; const s = el('span'); s.append(el('b',null,t(m.title))); b.append(icon('seal'),s); b.onclick = () => read(m); body.append(b) } }
  }
  function read(m) { const body = H().panel(t(m.title)); body.append(memory(m,false)); const b = H().option({label:['Almaari','The cabinet']}); b.onclick = () => M.shop(); body.append(b) }
  function help(kind) { const body = H().panel(kind === 'chai' ? T('Chai','Tea') : T('Lagataar','Streak')); for (const x of kind === 'chai' ? [['Ek cup, do kaam. Ya ishara lo, ya khatra haarne par haath ke point bachao. Dono ke liye kabhi poori nahi padti.','One cup, two uses. A hint, or your points back when a risk goes wrong. There’s never enough for both.'],['Teen puzzle bina galti: ek chai. Do galti ke baad ishara waise bhi muft hai.','Three puzzles without a mistake: one tea. After two mistakes the hint is free anyway.']] : [['Bina galti har puzzle par point ek guna aur badhte hain, ×5 tak.','Every puzzle without a mistake raises your points by one more step, up to ×5.'],['Galti ek kadam neeche laati hai. “Jama karo” point bacha leta hai, par lagataar ×1 par aa jaata hai.','A mistake takes you down one step. “Bank it” makes the points safe, but the streak goes back to ×1.'],['Puzzle ke beech 45 second kuch na chhuo, toh lagataar thanda hota hai. Menu se ghadi band kar sakti ho.','Leave a puzzle alone for 45 seconds and the streak cools. You can turn the clock off in the menu.']]) body.append(el('p','t-now',t(x))) }
  // ---------- home: purse, cabinet, today's cross-questions
  M.home = f => {
    const db = H().db; if (!Object.values(db.ch).some(x => x.done || x.run?.count)) return null
    const o = own(), box = el('section','m-home'), today = new Date().toDateString(), pool = Object.entries(D.facts).filter(([n]) => db.ch[n]?.done).flatMap(x => x[1])
    if (reach() >= 2) { const shop = way('shop','purse',T('Almaari','The cabinet'),num(o.points)+' '+T('point · auzaar, patte, band lifaafe','points · tools, cards, locked envelopes'),() => { H().ready(); M.shop() }); box.append(shop) }
    if (pool.length >= 8 && reach() >= 4) { const done = o.day === today, b = way('daily','fire',done ? T('Aaj ki jirah ho gayi','Today’s questions: done') : T('Aaj ki jirah','Today’s cross-questions'),done ? T('Kal nayi milegi','New ones tomorrow') : T('10 second, din mein ek baar','Ten seconds, once a day'),() => { H().ready(); jirah(pool,pts => { o.points += pts; o.day = today; save(); H().unready() },{each:120}) }); b.disabled = done; box.append(b) }
    return box
  }
  // ---------- warnings
  M.windup = (sec,go) => { if (fast()) return go(); const n = el('div','m-wind'); n.append(icon('time'),el('b',null,sec+' '+T('second','seconds'))); H().app.append(n); fx.sound('sting'); fx.buzz([40,60,40]); setTimeout(() => { n.remove(); go() },1000) }
  M.drain = () => is('cool')
  M.torch = () => 1+(run().m-1)*.07+(has('nazar') ? .35 : 0)
  M.perfectWide = () => (has('theek') ? 2 : 1)*(1+(run().m-1)*.08)
  M.tones = () => is('tone')
  M.sakht = () => has('sakht')
  M.secret = () => { const r = run(), n = H().slot(H().c.n).secrets.length; if (has('khoji')) { r.chai++; save(); paint() } if (n === 1) setTimeout(() => H().toast(T('Ek aur chhupi cheez, phir ek chor raasta khulega','One more hidden thing and a back way opens'),'key'),2500); if (n === 2) setTimeout(() => H().toast(T('Chor raasta khul gaya. Agle puzzle par dekho.','The back way is open. Look at the next puzzle.'),'key'),2500) }
  M.mood = (v,i) => (TK.info(H().c.n).moods?.[v.id] || '')[i]
})()
