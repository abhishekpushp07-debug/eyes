;(() => {
  'use strict'
  const {art, movies, scenes} = window.DATA
  const games = window.GAMES ||= {}
  const lookup = new Map(scenes.map(s => [s.id, s]))
  const app = document.querySelector('#app')
  const key = 'tareekh.01.recut.v1'
  const paths = {
    undo: 'M9 4 3 10l6 6M3 10h11a6 6 0 0 1 0 12H9',
    book: 'M5 4a2 2 0 0 1 2-2h12v20H7a2 2 0 0 1-2-2zM5 19q0-2 2-2h12M9 2v15M13 6h3',
    on: 'M3 9h4l5-5v16l-5-5H3zM16 8q4 4 0 8M19 4q7 8 0 16',
    off: 'M3 9h4l5-5v16l-5-5H3zM16 9l6 6m-6 0 6-6',
    menu: 'M3 6h18M3 12h18M3 18h18',
    close: 'M5 5l14 14M19 5 5 19',
    expand: 'M4 9V4h5m6 0h5v5m0 6v5h-5M9 20H4v-5',
    plus: 'M5 12h14M12 5v14',
    minus: 'M5 12h14',
    go: 'M3 12h17m-7-7 7 7-7 7',
    talk: 'M4 18C-3 5 11 0 18 5c7 5 2 16-9 14l-6 2zM8 10h8m-8 4h5',
    look: 'M18 10.5a7.5 7.5 0 1 0-15 0 7.5 7.5 0 1 0 15 0M16 16l5 5',
    play: 'M6 4l14 8-14 8z',
    pause: 'M8 4v16m8-16v16',
    captions: 'M2 5h20v14H2zM10 10H7v4h3m7-4h-3v4h3',
    prev: 'M5 5v14M19 5 8 12l11 7z',
    next: 'M19 5v14M5 5l11 7-11 7z',
    time: 'M21 12a9 9 0 1 1-18 0 9 9 0 1 1 18 0M12 6v6l4 2',
    eye: 'M2 12Q12 -3 22 12 12 27 2 12zM15 12a3 3 0 1 0-6 0 3 3 0 1 0 6 0',
    hide: 'M2 12Q12 -3 22 12 12 27 2 12zM3 3l18 18',
    reset: 'M4 4v6h6M4 10a8.5 8.5 0 1 1 .8 7'
  }
  function el(tag, cls, text) {
    const node = document.createElement(tag)
    if (cls) node.className = 'tr-' + cls
    if (text != null) node.textContent = text
    return node
  }
  function icon(name) {
    const svg = document.createElementNS('http://www.w3.org/2000/svg', 'svg')
    const line = document.createElementNS(svg.namespaceURI, 'path')
    line.setAttribute('d', paths[name] || paths.go)
    svg.setAttribute('viewBox', '0 0 24 24')
    svg.setAttribute('class', 'tr-icon')
    svg.setAttribute('aria-hidden', 'true')
    svg.append(line)
    return svg
  }
  function label(btn, name) {
    btn.setAttribute('aria-label', name)
    btn.title = name
  }
  function button(cls, name, fn, glyph) {
    const btn = el('button', cls)
    btn.type = 'button'
    if (glyph) {
      label(btn, name)
      btn.append(icon(glyph))
    } else btn.textContent = name
    btn.onclick = fn
    return btn
  }
  function lines(text) {
    const box = el('div', 'lines')
    for (const part of (text || '').split('\n')) {
      if (!part.trim()) continue
      const sep = part.indexOf('|')
      const p = el('p')
      if (sep > 0) p.append(el('b', 'speaker', part.slice(0, sep)), part.slice(sep + 1))
      else p.textContent = part
      box.append(p)
    }
    return box
  }

  const fresh = () => [{id: scenes[0].id, flags: {}, used: []}]
  let saved, storage = true
  try {
    saved = JSON.parse(localStorage.getItem(key))
  } catch {
    storage = false
  }
  const valid = Array.isArray(saved?.route) && saved.route.length &&
    saved.route.every(s => s && lookup.has(s.id) && s.flags && Array.isArray(s.used))
  let route = valid ? saved.route : fresh()
  let audible = saved?.audible ?? true
  let ctx, cleanup, musicScene, activeClip, enlarged, resumeClip, lastArt
  const now = () => route[route.length - 1]
  function save() {
    try {
      localStorage.setItem(key, JSON.stringify({route, audible}))
      storage = true
    } catch {
      storage = false
    }
  }
  function matches(expr, flags) {
    if (Array.isArray(expr)) return expr.every(e => matches(e, flags))
    if (expr?.any) return expr.any.some(e => matches(e, flags))
    if (typeof expr === 'boolean') return expr
    return Boolean(flags[expr])
  }
  function visible(item, flags) {
    return (item.if == null || matches(item.if, flags)) && (item.unless == null || !matches(item.unless, flags))
  }
  function resolve(state) {
    const base = lookup.get(state.id)
    const view = {...base}
    for (const v of base.variants || []) if (visible(v, state.flags)) Object.assign(view, v)
    return Object.assign(view, state.media)
  }
  function notes() {
    const found = new Map()
    for (const {note} of route) if (note) found.set(note.id || note.title, note)
    return [...found.values()].reverse()
  }

  // Short, dry mechanical sounds. The ambience is supplied by the scene.
  function sound(kind = 'click') {
    if (!audible || !window.AudioContext) return
    ctx ||= new AudioContext()
    if (ctx.state === 'suspended') ctx.resume()
    const [seconds, freq, gain, gap] = ({
      paper: [.19, 88, .12, .09],
      note: [.095, 670, .095, .06],
      latch: [.12, 235, .19, .05],
      error: [.12, 105, .18, .07],
      shutter: [.08, 335, .21, .1]
    })[kind] || [.05, 415, .12, 0]
    const sr = ctx.sampleRate
    const buffer = ctx.createBuffer(1, Math.floor(seconds * sr), sr)
    const data = buffer.getChannelData(0)
    let seed = 1, noise = 0
    for (let i = 0; i < data.length; i++) {
      seed = seed * 16807 % 2147483647
      noise = noise * .7 + (seed / 1073741824 - 1) * .3
      const t = i / sr, f = 2 * Math.PI * freq * t
      const body = kind === 'paper' ? 0 : Math.sin(f) * .5 + Math.sin(f * 2.29) * .23
      data[i] = gain * (noise * 2 + body) * Math.min(1, 1200 * t) * Math.exp(-6 * t / seconds)
    }
    for (const delay of gap ? [0, gap] : [0]) {
      const src = ctx.createBufferSource()
      src.buffer = buffer
      src.playbackRate.value = delay ? .76 : 1
      src.connect(ctx.destination)
      src.start(ctx.currentTime + delay)
    }
  }
  function syncSound(view) {
    const mode = audible ? 'on' : 'off'
    audioButton.replaceChildren(icon(mode))
    label(audioButton, audible ? 'Awaaz band karo' : 'Awaaz chalao')
    document.querySelectorAll('.tr-film').forEach(video => video.muted = !audible)
    musicScene = view.id
    window.soundtrack?.(mode, view, now().flags)
  }
  function toggleAudio() {
    audible = !audible
    syncSound(resolve(now()))
    sound()
    save()
  }

  const head = el('header', 'mast')
  const brand = el('div', 'brand')
  brand.append(el('strong', '', 'Tareekh'), el('span', 'number', '01'), el('span', 'chapter', 'Shaadi Mein Qatl'))
  const undoButton = button('tool', 'Ek kadam peechhe', undo, 'undo')
  const diaryButton = button('tool', 'Diary kholo', () => diary(), 'book')
  const count = el('span', 'count')
  diaryButton.append(el('span', 'diary-label', 'Diary'), count)
  const audioButton = button('tool', 'Awaaz', toggleAudio, 'on')
  head.append(brand, undoButton, diaryButton, audioButton, button('tool', 'Menu', menu, 'menu'))
  const page = el('div', 'page')
  page.tabIndex = -1
  page.setAttribute('aria-labelledby', 'tr-title')
  const stage = el('section', 'stage')
  const backdrop = el('img', 'backdrop')
  backdrop.alt = ''
  const rail = el('section', 'rail')
  const content = el('div', 'content')
  const feedback = el('div', 'feedback')
  feedback.setAttribute('aria-live', 'polite')
  const sheet = el('dialog', 'sheet')
  const viewer = el('dialog', 'viewer')
  rail.append(content)
  page.append(stage, rail)
  app.replaceChildren(backdrop, head, page, sheet, viewer)

  function say(text) {
    feedback.replaceChildren()
    if (text) feedback.append(lines(text))
    const hint = app.querySelector('.tr-hint')
    if (hint) hint.textContent = feedback.textContent
  }
  function useKey(a) {
    return now().id + '/' + (a.id || a.label)
  }
  function available(a) {
    return visible(a, now().flags) && !(a.once && now().used.includes(useKey(a)))
  }
  function act(a) {
    if (!available(a)) return
    const state = now()
    const flags = {...state.flags}
    if (typeof a.set === 'string') flags[a.set] = true
    else if (Array.isArray(a.set)) a.set.forEach(f => flags[f] = true)
    else Object.assign(flags, a.set)
    const used = a.once ? [...state.used, useKey(a)] : state.used
    const media = {}
    if (a.art) Object.assign(media, {art: a.art, movie: null})
    if (a.movie) media.movie = a.movie
    route.push({id: a.goto ?? state.id, flags, used, media, choice: a.label, note: a.note, feedback: a.feedback})
    sound(a.note ? 'note' : 'click')
    render()
  }
  function undo() {
    if (route.length < 2) return
    route.pop()
    sound('paper')
    render()
  }
  function option(a) {
    const btn = button('choice', a.label, () => act(a))
    if (a.primary) btn.classList.add('tr-primary')
    if (a.kind && paths[a.kind]) btn.prepend(icon(a.kind))
    if (a.kind !== 'go') btn.append(icon('go'))
    return btn
  }
  function hot(a) {
    const btn = button('spot', '', () => act(a))
    btn.setAttribute('aria-label', a.label)
    btn.style.left = a.x + '%'
    btn.style.top = a.y + '%'
    btn.style.setProperty('--tr-x', a.x + 'cqw')
    if (a.y > 75) btn.classList.add('tr-above')
    btn.append(el('span', 'pin'), el('span', 'tag', a.label))
    return btn
  }

  function render() {
    const view = resolve(now())
    const spots = (view.hotspots || []).filter(available)
    const keyboard = document.activeElement?.matches(':focus-visible')
    if (viewer.open) enlarged.close()
    if (sheet.open) dismiss(false)
    if (typeof cleanup === 'function') cleanup()
    cleanup = null
    activeClip?.pause()
    activeClip = null
    stage.replaceChildren()
    undoButton.disabled = route.length < 2
    const found = notes()
    count.textContent = found.length || ''
    label(diaryButton, 'Diary · ' + found.length + ' suraag')
    stage.classList.toggle('tr-change', lastArt !== view.art)
    if (lastArt !== view.art) {
      if (view.art) backdrop.src = art[view.art]
      else backdrop.removeAttribute('src')
      lastArt = view.art
    }
    const meta = el('div', 'meta')
    if (view.time) meta.append(icon('time'), el('span', '', view.time), el('i'))
    meta.append(el('span', '', view.place || 'Mumbai'))
    const title = el('h1', 'title', view.title)
    title.id = 'tr-title'
    content.replaceChildren(meta)
    if (view.final) content.append(el('div', 'fin', 'Adhyaay 01 · Samaapt'))
    content.append(title, lines(view.text), feedback)
    if(window.hasVoice(view.id)){
      const hear=button('vo','Mysa ko suno',()=>{
       if(!audible)toggleAudio()
       window.replayVo()
      })
      hear.prepend(icon('on'))
      feedback.before(hear)
    }
    say(now().feedback)
    const choices = el('div', 'choices')
    for (const a of view.actions || []) if (available(a)) choices.append(option(a))
    if (view.final) {
      choices.append(button('choice', 'Apni diary dekho', () => diary()))
      choices.append(button('choice', 'Phir se khelo', confirmReset))
    }
    content.append(choices)
    media(stage, view, spots, true)
    const note = now().note
    if (note) {
      const link = button('saved', 'Diary mein dekho · ' + note.title, () => diary('notes', note), 'book')
      link.append(el('span', '', note.title), icon('go'))
      if (view.movie || view.caption) choices.before(link)
      else stage.querySelector('.tr-tools').prepend(link)
    }
    if (musicScene !== view.id) syncSound(view)
    rail.scrollTop = 0
    window.scrollTo(0, 0)
    if (keyboard) page.focus({preventScroll: true})
    save()
  }

  // The same screen, including transport controls and puzzles, moves into the viewer.
  function media(host, item, spots = [], live = false) {
    const box = el('div', 'media')
    const screen = el('div', 'screen')
    const frame = el('div', 'frame')
    const tools = el('div', 'tools')
    const picture = el('img', 'photo')
    picture.draggable = false
    picture.alt = item.alt || item.title || ''
    if (item.art) {
      picture.src = art[item.art]
      frame.append(picture)
    }
    screen.append(frame)
    box.append(screen, tools)
    host.append(box)
    if (item.movie) transport(item, frame, tools, live)
    else if (item.caption) tools.append(el('span', 'caption', item.caption))
    if (spots.length) {
      spots.forEach(a => frame.append(hot(a)))
      const show = button('tool', 'Nishaan chhupao', () => {
        const hidden = frame.classList.toggle('tr-clear')
        label(show, hidden ? 'Nishaan dikhao' : 'Nishaan chhupao')
        show.replaceChildren(icon(hidden ? 'hide' : 'eye'))
        frame.querySelectorAll('.tr-spot').forEach(btn => btn.disabled = hidden)
      }, 'eye')
      tools.append(show)
    }
    const video = frame.querySelector('video')
    const expand = button('tool', 'Bada karke dekho', () => viewer.open ? close() : open(), 'expand')
    let zoom = 1, drag
    const minus = button('tool', 'Chhota karo', () => resize(zoom - 1), 'minus')
    const plus = button('tool', 'Bada karo', () => resize(zoom + 1), 'plus')
    const zooms = el('div', 'zooms')
    zooms.append(minus, plus)
    if (!item.game) tools.append(zooms)
    tools.append(expand)
    function resize(n, x, y) {
      const w = screen.clientWidth, h = screen.clientHeight
      const cx = (screen.scrollLeft + (x ?? w / 2)) / frame.clientWidth
      const cy = (screen.scrollTop + (y ?? h / 2)) / frame.clientHeight
      zoom = Math.max(1, Math.min(n, 3))
      minus.disabled = zoom === 1
      plus.disabled = zoom === 3
      box.style.setProperty('--tr-zoom', zoom)
      box.classList.toggle('tr-magnified', zoom > 1)
      screen.scrollLeft = frame.clientWidth * cx - screen.clientWidth / 2
      screen.scrollTop = frame.clientHeight * cy - screen.clientHeight / 2
    }
    function moveTo(parent, glyph, text) {
      const playing = video && !video.paused
      parent.append(box)
      if (playing) video.play().catch(() => {})
      expand.replaceChildren(icon(glyph))
      label(expand, text)
      expand.focus({preventScroll: true})
    }
    function open() {
      enlarged = {close}
      viewer.showModal()
      moveTo(viewer, 'close', 'Waapas')
      resize(1)
    }
    function close() {
      resize(1)
      viewer.close()
      moveTo(host, 'expand', 'Bada karke dekho')
      enlarged = null
    }
    if (!item.game && !video) picture.onclick = e => {
      if (drag?.moved) return
      const r = picture.getBoundingClientRect()
      const x = (e.clientX - r.left) / r.width, y = (e.clientY - r.top) / r.height
      if (!viewer.open) open()
      if (zoom > 1) resize(1)
      else resize(2, x * screen.clientWidth, y * screen.clientHeight)
    }
    screen.onpointerdown = e => {
      drag = null
      if (zoom === 1 || e.pointerType !== 'mouse' || e.target.closest('button') || e.button) return
      drag = {x: e.clientX, y: e.clientY}
      screen.setPointerCapture(e.pointerId)
    }
    screen.onpointermove = e => {
      if (!drag || !screen.hasPointerCapture(e.pointerId)) return
      const dx = drag.x - e.clientX, dy = drag.y - e.clientY
      if (!drag.moved && Math.abs(dx) + Math.abs(dy) < 4) return
      drag = {moved: true, x: e.clientX, y: e.clientY}
      screen.scrollBy(dx, dy)
    }
    if (item.game && live) {
      const hint = el('span', 'hint', feedback.textContent)
      hint.setAttribute('aria-live', 'polite')
      tools.prepend(hint)
      const layer = el('div', 'game')
      frame.append(layer)
      cleanup = games[item.game](layer, {
        scene: item, flags: now().flags, act, art: id => art[id], sound, say, refresh: render
      })
    }
  }
  viewer.oncancel = e => {
    e.preventDefault()
    enlarged.close()
  }

  function transport(item, frame, tools, live) {
    const video = el('video', 'film')
    video.playsInline = true
    video.muted = !audible
    video.preload = 'auto'
    video.src = movies[item.movie]
    if (item.art) video.poster = art[item.art]
    if (live) activeClip = video
    const subtitle = el('span', 'subtitle')
    const playback = el('div', 'transport')
    const toggle = () => {
      if (!video.paused) return video.pause()
      if (video.ended) video.currentTime = 0
      video.play().catch(() => {})
    }
    const play = button('tool', 'Chalao', toggle, 'play')
    const scrub = el('input', 'seek')
    scrub.type = 'range'
    scrub.min = 0
    scrub.max = 0
    scrub.step = 1
    scrub.value = 0
    scrub.setAttribute('aria-label', 'Frame chuno')
    const time = el('output', 'counter')
    time.title = 'Second · Frame'
    const fps = item.fps || 24
    const seek = index => {
      video.pause()
      video.currentTime = (Math.max(0, Math.min(+scrub.max, index)) + .1) / fps
    }
    const step = direction => seek(+scrub.value + direction)
    const prev = button('tool', 'Pichhla frame', () => step(-1), 'prev')
    const next = button('tool', 'Agla frame', () => step(1), 'next')
    function update() {
      const t = video.currentTime
      scrub.value = Math.floor(t * fps + .001)
      const pad = n => String(n).padStart(2, '0')
      time.textContent = pad(Math.floor(+scrub.value / fps)) + ':' + pad(+scrub.value % fps)
      subtitle.textContent = item.captions?.find(c => t >= c.start && t < c.end)?.text || item.caption || ''
    }
    video.onloadedmetadata = () => {
      scrub.max = Math.max(0, Math.round(video.duration * fps) - 1)
      update()
    }
    function loop() {
      update()
      if (video.isConnected && !video.paused) requestAnimationFrame(loop)
    }
    video.onplay = () => {
      label(play, 'Roko')
      play.replaceChildren(icon('pause'))
      loop()
    }
    video.onpause = () => {
      label(play, video.ended ? 'Dobara dekho' : 'Chalao')
      play.replaceChildren(icon(video.ended ? 'reset' : 'play'))
      update()
    }
    video.onerror = () => {
      video.hidden = true
      subtitle.textContent = item.caption || 'Yeh clip is browser mein nahin chal rahi.'
      playback.hidden = true
    }
    video.onseeked = video.ontimeupdate = update
    video.onclick = toggle
    scrub.oninput = () => seek(+scrub.value)
    playback.append(play, prev, scrub, next, time)
    if (item.captions?.length || item.caption) {
      const cc = button('tool', 'Caption chhupaao', () => {
        subtitle.hidden = !subtitle.hidden
        cc.setAttribute('aria-pressed', String(!subtitle.hidden))
        label(cc, subtitle.hidden ? 'Caption dikhaao' : 'Caption chhupaao')
      }, 'captions')
      cc.setAttribute('aria-pressed', 'true')
      playback.append(cc)
    }
    tools.append(playback)
    frame.append(video, subtitle)
    if(item.movie==='local')window.rainWindow(frame,video)
    if(live&&app.inert)video.dataset.hold='yes'
    if (live && !app.inert) video.play().catch(error => {
      if (error.name !== 'NotAllowedError' || !video.isConnected) return
      video.muted = true
      video.play().catch(() => {})
    })
  }

  function dismiss(resume = true) {
    sheet.querySelector('video')?.pause()
    sheet.close()
    sheet.replaceChildren()
    if (resume && resumeClip) resumeClip.play().catch(() => {})
    resumeClip = null
  }
  function panel(name) {
    const top = el('div', 'sheet-head')
    top.append(el('h2', '', name), button('tool', 'Band karo', () => dismiss(), 'close'))
    const body = el('div', 'paper')
    sheet.querySelector('video')?.pause()
    sheet.replaceChildren(top, body)
    sheet.setAttribute('aria-label', name)
    if (!sheet.open) {
      if (activeClip && !activeClip.paused) {
        resumeClip = activeClip
        activeClip.pause()
      }
      sheet.showModal()
    }
    top.querySelector('button').focus({preventScroll: true})
    return body
  }
  sheet.oncancel = e => {
    e.preventDefault()
    dismiss()
  }
  sheet.onclick = e => {
    if (e.target !== sheet) return
    const r = sheet.getBoundingClientRect()
    if (e.clientX < r.left || e.clientX > r.right || e.clientY < r.top || e.clientY > r.bottom) dismiss()
  }
  function diary(tab = 'notes', detail) {
    sound('paper')
    const body = panel('Diary')
    const tabs = el('nav', 'tabs')
    const found = notes()
    const evidence = button('tab', 'Suraag · ' + found.length, () => diary())
    const events = button('tab', 'Baatcheet', () => diary('log'))
    tabs.append(evidence, events)
    const current = tab === 'notes' ? evidence : events
    current.setAttribute('aria-current', 'page')
    body.before(tabs)
    if (detail) {
      body.append(el('h3', '', detail.title), lines(detail.text))
      if (detail.art || detail.movie) media(body, detail)
      body.append(button('back', 'Saare suraag', () => diary()))
      return
    }
    if (tab === 'notes') {
      if (!found.length) body.append(el('p', '', 'Jo suraag milenge, woh yahaan rahenge.'))
      for (const note of found) {
        const row = button('entry', '', () => diary('notes', note))
        const thumb = el('div', 'thumb')
        if (note.art) {
          const img = el('img')
          img.alt = ''
          img.loading = 'lazy'
          img.src = art[note.art]
          thumb.append(img)
        }
        if (note.movie || !note.art) thumb.append(icon(note.movie ? 'play' : 'book'))
        row.append(thumb, el('span', '', note.title), icon('go'))
        body.append(row)
      }
      return
    }
    let last, block
    for (const state of route) {
      const view = resolve(state)
      if (state.choice && block) block.append(el('p', 'decision', state.choice))
      if (!last || view.id !== last.id || view.text !== last.text || view.title !== last.title) {
        block = el('article', 'log')
        block.append(el('div', 'meta', [view.time, view.place || 'Mumbai'].filter(Boolean).join(' · ')))
        block.append(el('h3', '', view.title), lines(view.text))
        body.append(block)
      }
      if (state.feedback) block.append(lines(state.feedback))
      last = view
    }
    body.scrollTop = body.scrollHeight
  }
  function menu() {
    const body = panel('Menu')
    const help = el('div', 'help')
    const tips = [
      ['look', 'Tasveer mein nishaan chhuo. Aur kareeb dekhne ke liye tasveer par tap karo.'],
      ['book', 'Diary mein suraag aur ab tak ki baatcheet milenge.'],
      ['undo', 'Ek kadam peechhe jaakar apna faisla badal sakte ho.'],
      ['play', 'Clip roko aur teeron se ek-ek frame dekho.']
    ]
    for (const [glyph, tip] of tips) {
      const p = el('p')
      p.append(icon(glyph), tip)
      help.append(p)
    }
    const status = storage ? 'Khel is browser mein apne aap save hota hai.' : 'Is browser mein khel save nahin ho raha.'
    body.append(help, el('p', 'keys', 'D  Diary    ·    M  Awaaz    ·    Ctrl + Z  Peechhe'), el('p', 'status', status))
    body.append(button('choice', 'Khel jaari rakho', () => dismiss()))
    if (typeof window.replayFilm === 'function') {
      body.append(button('choice', 'Film dobara dekho', () => {
        dismiss(false)
        window.replayFilm()
      }))
    }
    body.append(button('back', 'Shuru se khelo', confirmReset))
  }
  function confirmReset() {
    const body = panel('Shuru se khelein?')
    body.append(el('p', '', 'Ab tak ke faisle aur diary ke saare suraag mit jaayenge.'))
    body.append(button('choice', 'Nahin, waapas', () => dismiss()), button('back', 'Haan, shuru se', () => {
      route = fresh()
      render()
    }))
  }
  document.addEventListener('keydown', e => {
    if (app.inert || app.hidden || e.defaultPrevented || e.repeat || e.altKey) return
    const k = e.key.toLowerCase()
    if (e.target.matches('textarea, select, [contenteditable], input:not([type=range])')) return
    if ((e.ctrlKey || e.metaKey) && k === 'z' && !sheet.open && !viewer.open) {
      e.preventDefault()
      undo()
      return
    }
    if (e.ctrlKey || e.metaKey) return
    if (k === 'm') toggleAudio()
    if (!sheet.open && !viewer.open && k === 'd') diary()
    if (e.target.matches('input')) return
    const scope = viewer.open ? viewer : sheet.open ? sheet : stage
    const controls = scope.querySelector('.tr-transport')
    if (!controls) return
    if (k === ' ' && !e.target.closest('button')) {
      e.preventDefault()
      controls.firstChild.click()
    } else if (k === 'arrowleft' || k === 'arrowright') {
      e.preventDefault()
      controls.children[k === 'arrowleft' ? 1 : 3].click()
    }
  })
  render()
})()
