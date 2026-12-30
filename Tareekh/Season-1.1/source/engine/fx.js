// Sound, vibration, weather and force. Everything is synthesised; nothing here is needed to understand the game.
;(() => {
  'use strict'
  const TK = TAREEKH, fx = TK.fx = {}
  const calm = matchMedia('(prefers-reduced-motion:reduce)')
  fx.calm = () => calm.matches
  let ac, master, bed, muted = false, mood = '', heart
  const live = () => !muted && ac && ac.state === 'running'
  fx.unlock = () => {
    try {
      ac ||= new (window.AudioContext || window.webkitAudioContext)()
      if (!master) { master = ac.createGain(); master.gain.value = .5; master.connect(ac.destination) }
      if (ac.state !== 'running') ac.resume()
    } catch {}
  }
  let noiseBuffer
  function noise() {
    if (!noiseBuffer) {
      noiseBuffer = ac.createBuffer(1,ac.sampleRate*2,ac.sampleRate)
      const d = noiseBuffer.getChannelData(0)
      for (let i=0;i<d.length;i++) d[i] = Math.random()*2-1
    }
    const n = ac.createBufferSource(); n.buffer = noiseBuffer; n.loop = true
    return n
  }
  function tone(f,to,d,v = .1,type = 'sine',at = 0) {
    const t = ac.currentTime+at, o = ac.createOscillator(), g = ac.createGain()
    o.type = type; o.frequency.setValueAtTime(f,t); o.frequency.exponentialRampToValueAtTime(Math.max(20,to),t+d)
    g.gain.setValueAtTime(.0001,t); g.gain.exponentialRampToValueAtTime(v,t+.008); g.gain.exponentialRampToValueAtTime(.0001,t+d)
    o.connect(g); g.connect(master); o.start(t); o.stop(t+d+.05)
  }
  function hiss(f,to,d,v = .1,q = 1,type = 'bandpass',at = 0) {
    const t = ac.currentTime+at, n = noise(), b = ac.createBiquadFilter(), g = ac.createGain()
    b.type = type; b.Q.value = q; b.frequency.setValueAtTime(f,t); b.frequency.exponentialRampToValueAtTime(Math.max(30,to),t+d)
    g.gain.setValueAtTime(.0001,t); g.gain.exponentialRampToValueAtTime(v,t+Math.min(.02,d/4)); g.gain.exponentialRampToValueAtTime(.0001,t+d)
    n.connect(b); b.connect(g); g.connect(master); n.start(t); n.stop(t+d+.05)
  }
  const sounds = {
    click(){tone(640,420,.04,.05,'triangle')}, tick(){tone(1900,1500,.025,.035,'square')}, type(){hiss(2600,1800,.025,.05,2)},
    note(){tone(660,660,.12,.09); tone(990,990,.2,.08,'sine',.09)}, win(){tone(523,523,.12,.1); tone(659,659,.12,.1,'sine',.1); tone(784,784,.32,.12,'sine',.2)},
    error(){tone(170,110,.18,.14,'sawtooth')}, shutter(){hiss(4200,1500,.05,.14,1); hiss(2600,900,.05,.1,1,'bandpass',.07)},
    paper(){hiss(3200,1400,.16,.09,.7)}, whoosh(){hiss(500,2600,.28,.13,.8)}, slam(){tone(120,38,.42,.5); hiss(900,160,.3,.28,.6,'lowpass')},
    sting(){tone(92,88,1.5,.2,'sawtooth'); tone(138.5,131,1.5,.13,'sawtooth'); hiss(300,120,1.2,.07,.5,'lowpass')},
    heart(){tone(62,40,.16,.42); tone(56,38,.18,.32,'sine',.2)}, buzz(){for (let i=0;i<2;i++) tone(150,148,.26,.09,'square',i*.4)},
    door(){tone(95,55,.2,.32); hiss(700,200,.16,.14,1)}, latch(){hiss(3800,2400,.03,.15,3); tone(420,260,.06,.12,'triangle',.03)},
    thunder(){hiss(170,48,2.4,.5,.4,'lowpass')}, glass(){for (let i=0;i<7;i++) tone(2100+Math.random()*2800,1500,.16+.05*i,.05,'triangle',i*.028)},
    siren(){for (let i=0;i<3;i++) {tone(620,940,.42,.04,'triangle',i*.9); tone(940,620,.42,.04,'triangle',i*.9+.44)}},
    train(){for (let i=0;i<6;i++) {hiss(210,110,.09,.24,1.2,'lowpass',i*.42); hiss(210,110,.09,.2,1.2,'lowpass',i*.42+.12)}},
    bell(){tone(880,874,1.6,.13); tone(1764,1750,.9,.05)}, ring(){for (let i=0;i<2;i++) {tone(480,480,.36,.06,'sine',i*.55); tone(620,620,.36,.06,'sine',i*.55)}},
    clap(){for (let i=0;i<9;i++) hiss(1500,1100,.03,.09,1,'bandpass',Math.random()*.6)}, water(){for (let i=0;i<5;i++) tone(500+Math.random()*500,900,.07,.05,'sine',i*.09)},
    step(){tone(100,60,.08,.24); hiss(420,220,.05,.09,1,'bandpass',.01)}, engine(){tone(58,52,1.1,.16,'sawtooth')}, voice(){tone(190,150,.18,.06,'sawtooth'); tone(170,205,.2,.06,'sawtooth',.2)},
    coin(){tone(1320,1320,.07,.08,'triangle'); tone(1760,1760,.22,.09,'triangle',.07)}, sip(){hiss(900,2200,.22,.07,2); tone(300,220,.12,.06,'sine',.2)},
    ...Object.fromEntries([1,2,3,4,5].map(n => ['rise'+n,() => { const f = 440*2**(n*2/12); tone(f,f,.1,.09,'triangle'); tone(f*1.5,f*1.5,.24,.09,'triangle',.08) }])),
    seal(){hiss(5200,2600,.02,.22,5); tone(2300,900,.035,.16,'square'); tone(180,90,.07,.12,'sine',.012)}, ringtap(){tone(2350,2250,.05,.1,'triangle'); tone(3300,3200,.03,.04,'sine')}, heel(){tone(120,55,.07,.34); hiss(900,260,.05,.16,1,'bandpass',.005)}, sole(){hiss(520,240,.09,.05,1)}, thud(){tone(74,46,.14,.34)}, ringback(){tone(400,400,.9,.05); tone(450,450,.9,.05)}, dhun(){fx.hum(1)}, dhun2(){fx.hum(.4)},
    breath(){hiss(700,1300,.7,.05,.8); hiss(1200,500,.8,.045,.8,'bandpass',.8)}
  }
  // one soft plucked note, for the tune of the tea breaks
  fx.pluck = f => { if (live()) try { tone(f,f,.9,.05,'triangle'); tone(f*2,f*2,.5,.014,'sine') } catch {} }
  // Kunal's tune: eight bars written for this game, hummed. at: seconds to wait, part: how much of it
  fx.hum = (part = 1,at = 0) => { if (!live()) return; try { const N = [[0,1],[2,1],[4,2],[7,1],[4,1],[5,2],[4,1],[2,1],[0,2],[-3,1],[0,3]], g = ac.createGain(), lp = ac.createBiquadFilter(), o = ac.createOscillator(), v = ac.createOscillator(), vg = ac.createGain(); o.type = 'sawtooth'; lp.type = 'lowpass'; lp.frequency.value = 520; lp.Q.value = 3; v.frequency.value = 5.2; vg.gain.value = 2.2; v.connect(vg); vg.connect(o.frequency); o.connect(lp); lp.connect(g); g.connect(master); let x = ac.currentTime+at; g.gain.setValueAtTime(.0001,x); const list = N.slice(0,Math.ceil(N.length*part)); for (const [n,b] of list) { const f = 174.6*2**(n/12); o.frequency.linearRampToValueAtTime(f,x+.07); g.gain.linearRampToValueAtTime(.11,x+.09); g.gain.setValueAtTime(.11,x+b*.36-.08); g.gain.linearRampToValueAtTime(.02,x+b*.36); x += b*.36 } g.gain.linearRampToValueAtTime(.0001,x+.2); o.start(ac.currentTime+at); v.start(ac.currentTime+at); o.stop(x+.3); v.stop(x+.3) } catch {} }
  fx.sound = name => { if (live() && sounds[name]) try { sounds[name]() } catch {} }
  fx.names = Object.keys(sounds)
  // a chapter may add its own sound: fx.add('c03_lid',({tone,hiss}) => { tone(2400,1800,.6,.08); hiss(5200,3000,.1,.1,4) })
  fx.add = (name,make) => { sounds[name] = () => make({tone,hiss,ac,out:master}) }
  fx.buzz = (ms = 18) => { if (!muted && navigator.vibrate) try { navigator.vibrate(ms) } catch {} }
  // Background: recorded music and crowd, plus a low synthetic bed for tension.
  const file = id => { const a = new Audio(); a.preload = 'none'; a.loop = true; const src = TK.asset?.('audio',id); if (src) a.src = src; return a }
  let score, crowd, line
  function tense(on) {
    if (!live()) return
    if (on && !bed) {
      const g = ac.createGain(); g.gain.value = .0001; g.gain.exponentialRampToValueAtTime(.1,ac.currentTime+2.5); g.connect(master)
      const o = [55,58.3,82.4].map(f => { const x = ac.createOscillator(), y = ac.createGain(); x.type = 'sawtooth'; x.frequency.value = f; y.gain.value = .3; const lp = ac.createBiquadFilter(); lp.type = 'lowpass'; lp.frequency.value = 210; x.connect(lp); lp.connect(y); y.connect(g); x.start(); return x })
      bed = {g,o}
    } else if (!on && bed) { const {g,o} = bed; bed = null; g.gain.exponentialRampToValueAtTime(.0001,ac.currentTime+1); setTimeout(() => o.forEach(x => {try {x.stop()} catch {}}),1300) }
  }
  function sync() {
    score ||= file('theme'); crowd ||= file('crowd')
    const on = !muted && !document.hidden && mood && ac
    const run = (a,play,v) => { a.volume = v; if (!play) a.pause(); else if (a.paused && a.src) a.play().catch(() => {}) }
    run(score,on && ['quiet','rain','night'].includes(mood),mood === 'quiet' ? .26 : .16)
    run(crowd,on && mood === 'crowd',.38)
    tense(on && ['tense','night'].includes(mood))
  }
  fx.mood = m => { mood = m || ''; sync() }
  fx.muted = v => { if (v == null) return muted; muted = v; if (v) { tense(false); line?.pause() } sync() }
  fx.voice = id => { line?.pause(); if (!id || muted) return; const src = TK.asset('audio',id); if (!src) return; line = new Audio(src); line.volume = .9; line.play().catch(() => {}) }
  fx.pulse = on => { clearInterval(heart); heart = null; if (on) { fx.sound('heart'); heart = setInterval(() => fx.sound('heart'),on === true ? 900 : on) } }
  document.addEventListener('visibilitychange',sync)
  // Force on the picture
  fx.shake = node => { if (!node || calm.matches) return; node.animate([{transform:'none'},{transform:'translate(-7px,4px) rotate(-.4deg)'},{transform:'translate(6px,-5px) rotate(.4deg)'},{transform:'translate(-4px,-2px)'},{transform:'translate(2px,2px)'},{transform:'none'}],{duration:330,easing:'ease-out'}) }
  fx.slam = (node,text) => {
    if (!node) return
    const s = document.createElement('div'); s.className = 't-slam'; s.textContent = text; node.append(s)
    fx.sound('slam'); fx.buzz([26,30,60]); fx.shake(node)
    setTimeout(() => s.classList.add('gone'),1300); setTimeout(() => s.remove(),1900)
  }
  // Weather drawn over a picture
  fx.weather = (box,kind) => {
    const cv = document.createElement('canvas'); cv.className = 't-fx'; box.append(cv)
    const W = cv.width = 480, HH = cv.height = 270, g = cv.getContext('2d'), R = Math.random
    const p = Array.from({length:{rain:130,dust:40,embers:34,grain:0,flicker:0,lightning:110,tv:0}[kind] || 0},() => ({x:R()*W,y:R()*HH,z:.35+R()*.65,s:R()*9}))
    let id, last = 0, flash = 0
    const draw = t => {
      if (!cv.isConnected) return
      id = requestAnimationFrame(draw)
      if (t-last < 40) return
      last = t; g.clearRect(0,0,W,HH)
      if (kind === 'rain' || kind === 'lightning') { g.strokeStyle = '#d5e6ff'; for (const d of p) { d.y += 13*d.z+4; d.x -= 1.4*d.z; if (d.y > HH) {d.y = -12; d.x = R()*(W+30)} g.globalAlpha = .1+.24*d.z; g.lineWidth = .5+d.z*.6; g.beginPath(); g.moveTo(d.x,d.y); g.lineTo(d.x-1.4,d.y+8+9*d.z); g.stroke() } }
      if (kind === 'lightning') { if (R() < .009) {flash = 1; fx.sound('thunder')} if (flash > .02) { g.globalAlpha = flash*.6; g.fillStyle = '#e9f1ff'; g.fillRect(0,0,W,HH); flash *= .72 } }
      if (kind === 'dust') for (const d of p) { d.x += .22*d.z; d.y += Math.sin(t/1700+d.s)*.18; if (d.x > W) d.x = 0; g.globalAlpha = .1+.24*Math.abs(Math.sin(t/2100+d.s)); g.fillStyle = '#ffeccb'; g.beginPath(); g.arc(d.x,d.y,.6+d.z,0,7); g.fill() }
      if (kind === 'embers') for (const d of p) { d.y -= .5*d.z; d.x += Math.sin(t/600+d.s)*.35; if (d.y < 0) {d.y = HH; d.x = R()*W} g.globalAlpha = .55*Math.abs(Math.sin(t/500+d.s)); g.fillStyle = '#ffb45e'; g.beginPath(); g.arc(d.x,d.y,.8+d.z,0,7); g.fill() }
      if (kind === 'grain' || kind === 'tv') { for (let i=0;i<260;i++) { g.globalAlpha = .05+R()*.1; g.fillStyle = R() > .5 ? '#fff' : '#000'; g.fillRect(R()*W,R()*HH,1.6,1.6) } if (kind === 'tv') { g.globalAlpha = .12; g.fillStyle = '#cfe5ff'; g.fillRect(0,(t/11)%HH,W,7) } }
      if (kind === 'flicker') { const a = R() < .07 ? .55*R() : .06*Math.abs(Math.sin(t/90)); g.globalAlpha = a; g.fillStyle = '#000'; g.fillRect(0,0,W,HH) }
      g.globalAlpha = 1
    }
    if (calm.matches) { last = -100; draw(1000); cancelAnimationFrame(id) } else id = requestAnimationFrame(draw)
    return () => cancelAnimationFrame(id)
  }
})()
