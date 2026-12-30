// Every picture in the game: photographs, crops, papers, phone screens, camera frames, faces and code drawings.
;(() => {
  'use strict'
  const TK = TAREEKH, t = TK.t
  const el = TK.el = (tag,cls,text) => { const n = document.createElement(tag); if (cls) n.className = cls; if (text != null) n.textContent = text; return n }
  // asset('art','x') gives a URL. English pictures and films replace the Hindi ones of the same name.
  TK.asset = (kind,id) => {
    const A = window.ASSETS || {}
    if (TK.lang === 'en' && A[kind+'_en']?.[id]) return A[kind+'_en'][id]
    return A[kind]?.[id]
  }
  // pictures that only one chapter uses arrive with that chapter
  TK.pictures = map => { const A = window.ASSETS ||= {}; A.art = Object.assign(A.art || {},map) }
  const paths = {
    chat:'M4 5h16v11H10l-5 4v-4H4z',cup:'M4 8h12v6a5 5 0 0 1-5 5H9a5 5 0 0 1-5-5zM16 10h2a2 2 0 0 1 0 5h-2M8 5V3m4 2V3',fire:'M12 3c1 4 5 5 5 10a5 5 0 0 1-10 0c0-2 1-3 2-4 0 2 1 3 2 3 1-3-1-5 1-9z',purse:'M5 9h14l1 11H4zM8 9a4 4 0 0 1 8 0',risk:'M12 3l10 18H2zM12 10v5m0 3v.5',ghost:'M5 21V10a7 7 0 0 1 14 0v11l-3-2-2 2-2-2-2 2-2-2zM9 10v1m6-1v1',key:'M14 10a4 4 0 1 0-3 4l1 1h2v2h2v2h4v-3z',tool:'M10 4a6 6 0 1 0 0 12 6 6 0 0 0 0-12zM15 15l6 6',card:'M6 3h12v18H6zM9 7h6m-6 4h6',ring3:'M12 3a9 9 0 1 0 0 18 9 9 0 0 0 0-18zM12 8a4 4 0 1 0 0 8 4 4 0 0 0 0-8z',
    next:'M4 12h16m-7-7 7 7-7 7', undo:'M9 4 3 10l6 6M3 10h11a6 6 0 0 1 0 12h-4', book:'M4 19V5a2 2 0 0 1 2-2h13v18H6a2 2 0 0 1 0-4h13M9 3v14m3-10h4m-4 4h2',
    on:'M3 9h4l5-5v16l-5-5H3zM16 8q4 4 0 8M19 4q7 8 0 16', off:'M3 9h4l5-5v16l-5-5H3zM16 9l6 6m-6 0 6-6', menu:'M3 7h18M3 12h18M3 17h18', exit:'M6 6l12 12M6 18 18 6',
    back:'M20 12H4m7-7-7 7 7 7', expand:'M4 9V4h5m6 0h5v5m0 6v5h-5M9 20H4v-5', play:'M6 4v16l14-8z', pause:'M8 4v16M16 4v16', left:'M15 5l-7 7 7 7', right:'M9 5l7 7-7 7',
    check:'M4 12l5 5L20 6', replay:'M4 4v6h6M4 10a8.4 8.4 0 1 1 .7 6', time:'M21 12a9 9 0 1 1-18 0 9 9 0 1 1 18 0M12 6v6l4 2', home:'M3 11 12 3l9 8m-16-1v11h5v-7h4v7h5V10',
    light:'M9 21h6M9 17c0-3-4-3-4-8a7 7 0 1 1 14 0c0 5-4 5-4 8H9z', more:'M5 8l7 7 7-7', goal:'M5 21V4M5 4h13l-3 4.500 3 4.500H5', people:'M9 11a4 4 0 1 0 0-8 4 4 0 0 0 0 8zM2 21c0-9 14-9 14 0M16 3.500a4 4 0 0 1 0 7M18 14q4 1.500 4 7',
    eye:'M2 12Q12 -3 22 12 12 27 2 12z M15 12a3 3 0 1 0-6 0 3 3 0 1 0 6 0', seal:'M3 6h18v13H3zM3 6l9 8 9-8', phone:'M6 3h4l2 5-3 2a12 12 0 0 0 5 5l2-3 5 2v4a2 2 0 0 1-2 2A17 17 0 0 1 4 5a2 2 0 0 1 2-2z', lock:'M6 11h12v10H6zM8 11V8a4 4 0 0 1 8 0v3', star:'M12 3l2.700 5.800 6.300.8-4.600 4.300 1.200 6.200L12 17l-5.600 3.100 1.200-6.200L3 9.600l6.300-.8z', del:'M9 5h12v14H9l-7-7zM12 9l6 6m0-6-6 6'
  }
  TK.icon = name => { const s = document.createElementNS('http://www.w3.org/2000/svg','svg'), p = document.createElementNS(s.namespaceURI,'path'); s.setAttribute('viewBox','0 0 24 24'); s.setAttribute('aria-hidden','true'); s.setAttribute('class','t-icon'); p.setAttribute('d',paths[name] || paths.next); s.append(p); return s }
  // The thumb that finishes a play may be lifted over a choice that has only just appeared. That lift is not a press.
  let lastDown = null
  addEventListener('pointerdown',e => { lastDown = e.target },true)
  addEventListener('click',e => { const b = e.target.closest?.('.t-choice'); if (e.detail && b && lastDown && !b.contains(lastDown)) { e.stopImmediatePropagation(); e.preventDefault() } },true)
  TK.button = (cls,label,hit,icon) => { const b = el('button',cls); b.type = 'button'; if (icon) { b.append(TK.icon(icon)); b.setAttribute('aria-label',label); b.title = label } else b.append(el('span',null,label)); if (hit) b.onclick = hit; return b }
  TK.photo = (id,cls,alt = '') => { const i = el('img',cls); i.alt = alt; i.draggable = false; const src = TK.asset('art',id); if (src) i.src = src; return i }
  // Pictures and clips made later drop in by name, with no change to the story: art/shot-04-rail.webp, movies/clip-04-rail.mp4, art/face-kunal.webp
  TK.slot = (n,id,art,spots) => { if (art && typeof art === 'object' && (art.paper || art.screen || art.cctv || art.draw && spots)) return null; const A = window.ASSETS || {}, own = String(n).padStart(2,'0')+'-'+id, has = k => A.movies?.['clip-'+k] || A.art?.['shot-'+k], key = has(own) ? own : A.same?.[own] || own; return A.movies?.['clip-'+key] ? {film:'clip-'+key} : A.art?.['shot-'+key] ? {art:'shot-'+key} : null }
  TK.face = (p,cls = '') => {
    const n = el('span','t-face '+cls); n.setAttribute('aria-hidden','true')
    const own = p && TK.asset('art','face-'+p.id) ? 'face-'+p.id : p?.face
    if (own && TK.asset('art',own)) n.append(TK.photo(own)); else n.textContent = !p || p.id === 'khata' || p.id === 'n417' ? '?' : (t(p.name) || '·').replace(/^(Constable|Mrs|Dr|Inspector) /,'')[0] || '·'
    if (p) n.style.setProperty('--hue',[...p.id].reduce((a,c) => a*31+c.charCodeAt(0),7)%360)
    return n
  }
  TK.paper = p => {
    const n = el('div','t-paper '+(p.style || 'note')+(p.hand ? ' hand' : ''))
    if (p.head) n.append(el('header',null,t(p.head)))
    const body = el('div','t-paper-body')
    p.lines.forEach((x,i) => { const l = el('p',(p.strike || []).includes(i) ? 'strike' : (p.mark || []).includes(i) ? 'mark' : null); l.append(el('span',null,t(x))); l.dataset.i = i; body.append(l) })
    n.append(body)
    if (p.foot) n.append(el('footer',null,t(p.foot)))
    if (p.stamp) n.append(el('b','t-stamp',t(p.stamp)))
    const long = Math.max(...p.lines.map(x => t(x).length)), size = p.lines.length*(long > 40 ? 1.7 : 1)+(p.head ? 1.400 : 0)+(p.foot ? 1 : 0)
    const fs = size > 11 ? 2.900 : size > 8.500 ? 3.300 : size > 6 ? 3.900 : 4.600; n.style.setProperty('--size',fs)
    return n
  }
  TK.screen = s => {
    const n = el('div','t-screen'), h = el('header'); h.append(el('b',null,t(s.head) || ''),el('small',null,t(s.sub) || '')); n.append(h)
    const body = el('div','t-screen-body')
    for (const x of s.lines || []) { const text = t(x), i = text.indexOf('|'), who = i > 0 ? text.slice(0,i) : null, me = /^(Mysa|Tum|You)$/.test(who || ''); const b = el('p',me ? 'me' : who ? 'in' : 'sys'); if (who && !me) b.append(el('small',null,who)); b.append(who ? text.slice(i+1) : text); body.append(b) }
    n.append(body); return n
  }
  // spec -> picture. Returns the node; node.stop() ends its animation.
  TK.visual = (spec,c,{cover = false,move = false} = {}) => {
    const box = el('div','t-visual'), stops = []
    const s = typeof spec === 'string' ? {art:spec} : spec || {}
    if (s.art) {
      const img = TK.photo(s.art,'t-image'+(move && !TK.fx.calm() ? ' alive' : ''))
      const z = s.zoom || 1, x = s.x ?? 50, y = s.y ?? 50
      img.style.objectPosition = x+'% '+y+'%'; img.style.setProperty('--z',z); img.style.transformOrigin = x+'% '+y+'%'
      if (s.tint) img.classList.add('tint-'+s.tint)
      if (s.flip) { const m = el('div','t-flip'); m.append(img); box.append(m) } else box.append(img)
    } else if (s.film) { const v = el('video','t-video'); v.muted = true; v.loop = true; v.playsInline = true; v.autoplay = true; v.src = TK.asset('movies',s.film) || ''; box.append(v); v.play?.().catch(() => {}) }
    else if (s.paper && !s.draw) { box.classList.add('desk'); box.append(TK.paper(s.paper)) }
    else if (s.screen) { box.classList.add('dark'); box.append(TK.screen(s.screen)) }
    else if (s.cctv) {
      box.classList.add('cctv'); if (s.cctv.art) { const inner = TK.visual(s.cctv.art,c); stops.push(inner.stop); box.append(inner) }
      box.append(el('b','cam',s.cctv.cam || 'CAM'),el('b','at',s.cctv.at || '')); if (s.cctv.note) box.append(el('b','cctv-note',t(s.cctv.note))); stops.push(TK.fx.weather(box,'tv'))
    } else if (s.face) { box.classList.add('dark','portrait'); box.append(TK.face(TK.person(c,s.face),'huge')) }
    else if (s.draw && TK.arts[s.draw]) { const stop = TK.arts[s.draw](box,s,{el,t,photo:TK.photo,fx:TK.fx,lang:TK.lang}); if (typeof stop === 'function') stops.push(stop) }
    if (s.fx) stops.push(TK.fx.weather(box,s.fx))
    box.stop = () => stops.forEach(f => f?.())
    return box
  }
  TK.visual.wide = spec => typeof spec === 'string' || !!spec?.art
})()
