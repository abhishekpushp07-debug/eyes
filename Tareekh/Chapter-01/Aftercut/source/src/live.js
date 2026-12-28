;(() => {
  'use strict'
  const W = 800, H = 450, FPS = 24
  const {sin, cos, PI} = Math
  const stage = document.querySelector('.tr-stage')
  const app = document.querySelector('#app')
  const sheet = document.querySelector('.tr-sheet')
  const reduced = matchMedia('(prefers-reduced-motion: reduce)')
  const cycle = n => n - Math.floor(n)
  const noise = n => cycle(31415.9265 * sin(n * 73.937))
  const warm = softSpot('#fff4cf', '#ffad48')
  const white = softSpot('#fffaee', '#fff1d5')
  const cool = softSpot('#e4faff', '#bde4ff')
  const shadow = softSpot('#180e09', '#160e09')
  let canvas, c, raf

  function softSpot(center, edge) {
    const stamp = document.createElement('canvas')
    stamp.width = stamp.height = 96
    const pen = stamp.getContext('2d')
    const falloff = pen.createRadialGradient(48, 48, 0, 48, 48, 48)
    falloff.addColorStop(0, center)
    falloff.addColorStop(.29, edge + '87')
    falloff.addColorStop(1, edge + '00')
    pen.fillStyle = falloff
    pen.fillRect(0, 0, 96, 96)
    return stamp
  }
  function spot(x, y, w, h, a, brush = warm) {
    c.globalAlpha = a
    c.drawImage(brush, x - w, y - h, w * 2, h * 2)
  }

  // Sample bulbs only in the selected runs of a garland. Never brighten a whole frame.
  const strings = {
    finale: [[8, 0, 775, 52], [93, 69, 172, 241], [631, 76, 689, 249]],
    clearwing: [[0, 54, 211, 118], [168, 0, 222, 30]],
    screen: [[0, 146, 239, 249]],
    vikrant: [[533, 0, 799, 139]],
    tiffin: [[300, 4, 563, 116]],
    distant: [[1, 0, 610, 62], [0, 91, 331, 194], [344, 135, 799, 191]],
    guest: [[1, 0, 610, 62], [0, 91, 331, 194], [344, 135, 799, 191]],
    offer: [[0, 0, 240, 39], [0, 47, 238, 210], [678, 18, 799, 201]],
    lawn: [[0, 2, 506, 126], [510, 53, 767, 85]],
    grief: [[96, 0, 228, 245], [619, 0, 792, 290]],
    wait: [[496, 197, 595, 234], [721, 104, 798, 265]],
    blackout: [[0, 0, 35, 151]]
  }
  function findBulbs(photo, areas) {
    const bulbs = []
    c.drawImage(photo, 0, 0, W, H)
    const pixels = c.getImageData(0, 0, W, H).data
    for (const [left, top, right, bottom] of areas) {
      for (let y = top; y < bottom; y += 2) {
        for (let x = left; x < right; x++) {
          const i = (y * W + x) * 4
          if (pixels[i] < 237 || pixels[i + 1] < 164 || pixels[i + 2] < 64) continue
          if (bulbs.some(([u, v]) => (u - x) ** 2 + (v - y) ** 2 < 540)) continue
          bulbs.push([x, y, noise(i), noise(y + i)])
        }
      }
    }
    c.clearRect(0, 0, W, H)
    return bulbs
  }
  function garland(t, bulbs, soft) {
    for (const [x, y, phase, pace] of bulbs) {
      const p = 2 * PI * phase + t * (1.45 + pace)
      const pulse = (.5 + .5 * sin(p)) ** 5
      const r = (soft ? 25 : 13) + 7 * pulse
      spot(x, y, r, r, .06 + pulse * (soft ? .38 : .55))
      if (!soft && pace > .66 && pulse > .6) {
        spot(x, y, 13, 1.1, (pulse - .6) * 1.5, white)
        spot(x, y, 1, 7, pulse - .6, white)
      }
    }
  }

  function petals(t, count, left, right, floor, scale, pale = false) {
    for (let i = 1; i <= count; i++) {
      const age = t / (4.2 + noise(i) * 2.9) + noise(i + 59)
      const s = i * 37 + Math.floor(age), u = cycle(age)
      const phase = noise(s + 1) * 13 + 18 * u
      const size = scale * (.56 + noise(s + 2) * .8)
      const x = left + (right - left) * noise(s) + 13 * sin(phase * .56) + 19 * sin(u * 5 + s)
      const y = -15 + (floor + 15) * (u * .88 + .12 * u * u) + 4 * sin(phase)
      const face = cos(phase * 1.21)
      c.save()
      c.translate(x, y)
      c.rotate(phase * .64 + .7 * sin(phase * .82))
      c.scale(size, size * (.15 + .85 * Math.abs(face)))
      c.globalAlpha = Math.min(.9, (1 - u) * 11)
      c.fillStyle = pale ? (face > 0 ? '#fff8d8' : '#d5af79') : (face > 0 ? '#fca02b' : '#cc550b')
      c.beginPath()
      c.moveTo(-1, .14)
      c.bezierCurveTo(-.67, -.78, .17, -.47, .95, -.24)
      c.bezierCurveTo(.56, .33, -.2, .86, -1, .14)
      c.fill()
      c.fillStyle = '#ffe2a1a8'
      c.beginPath()
      c.moveTo(-.95, .09)
      c.quadraticCurveTo(-.45, -.63, .82, -.24)
      c.quadraticCurveTo(-.23, -.33, -.95, .09)
      c.fill()
      c.restore()
    }
  }
  function steam(t, x, y, w, h, alpha) {
    for (let j = 0; j < 4; j++) {
      for (let i = 0; i < 29; i++) {
        const u = i / 29
        const ph = t * (1 + j * .12) - u * 5 + j
        const drift = (.4 + u) * sin(ph) + .6 * sin(1.72 * ph) + sin(t - u * 4) * u
        const px = x + w * (drift + j * .53 - .85)
        const py = y - h * u + 2 * sin(2 * ph)
        const radius = w * (.38 + u * .94)
        const density = (.55 + .43 * cos(ph * 1.6)) * sin(PI * u)
        spot(px, py, radius, radius * 1.42, alpha * density, white)
      }
    }
  }
  function ripple(t, x, y, w) {
    spot(x, y, w * .9, 12, .1 + .03 * cos(1.7 * t))
    for (let i = 0; i < 12; i++) {
      const v = i + 1.5 * t
      const dx = sin(v * 1.17) * w * .25
      spot(x + dx, y + i * 1.45 - 7, w * (.5 + .2 * sin(v)), .85, .2 + .16 * cos(v * 2))
    }
  }
  const panes = new Path2D('M314 0H430V78L314 64Z M451 0H772V109L451 80Z ' +
    'M314 79L430 93V206L314 192Z M451 94L769 125V242L451 210Z')
  function cups(t) {
    c.save()
    c.clip(panes)
    c.strokeStyle = '#daefff'
    c.lineWidth = .84
    for (let i = 1; i <= 126; i++) {
      const d = noise(i), y = cycle(t * (1.05 + d) + noise(44 + i)) * 280
      const x = 303 + 529 * noise(i + 151) - y * .13
      const h = 4 + d * 11
      c.globalAlpha = .085 + .22 * d
      c.beginPath()
      c.moveTo(x, y)
      c.lineTo(x - h * .13, y + h)
      c.stroke()
    }
    ripple(t, 401, 135, 23)
    for (let i = 0; i < 8; i++) {
      const u = cycle(.84 * t + .39 * i)
      c.globalAlpha = .23 * (1 - u)
      c.beginPath()
      c.ellipse(342 + noise(i + 4) * 83, 105 + noise(i) * 80, 1 + 11 * u, .5 + 2.2 * u, 0, 0, PI * 2)
      c.stroke()
    }
    c.restore()
    steam(t, 266, 257, 13, 99, .064)
    steam(t + 4, 508, 262, 14, 106, .048)
    spot(56, 138, 31, 30, .19 + .15 * sin(1.44 * t))
  }

  // The passing window light is clipped at the real iron bars and pitched with the tracks.
  const train = new Path2D('M99 140H167V165H118V160H99Z M176 140H274V165H176Z ' +
    'M284 140H328V165H284Z M336 140H459V165H336Z M466 140H476V165H466Z')
  function local(t) {
    c.save()
    c.transform(1, .011, 0, 1, 0, -1)
    c.clip(train)
    const body = c.createLinearGradient(0, 140, 0, 165)
    body.addColorStop(0, '#35476233')
    body.addColorStop(.17, '#283849')
    body.addColorStop(.79, '#27374a')
    body.addColorStop(1, '#3f4b60a0')
    c.fillStyle = body
    c.fillRect(96, 140, 390, 25)
    const run = (t * 241) % 317
    for (let j = 0; j < 3; j++) {
      const start = 33 + j * 317 - run
      for (const n of [0, 51, 104, 193, 244]) {
        const x = start + n
        if (x > 490 || x < 51) continue
        const glow = c.createLinearGradient(x - 6, 0, x + 42, 0)
        glow.addColorStop(0, '#ffe2a100')
        glow.addColorStop(.23, '#ffd37da0')
        glow.addColorStop(.48, n === 104 ? '#63707485' : '#ffedb8c9')
        glow.addColorStop(.79, '#ffce79b8')
        glow.addColorStop(1, '#f4bb6a00')
        c.fillStyle = glow
        c.globalAlpha = n === 193 ? .38 : 1
        c.fillRect(x - 6, 144, 48, 17)
        c.fillStyle = '#253345b0'
        c.fillRect(x - 6, 149, 48, 2)
        spot(x + 19, 146, 31, 2.6, .72, white)
        spot(x + 18, 155, 32, 9, .22)
      }
    }
    c.restore()
    spot(522, 172, 82, 90, .078 + .035 * sin(6.1 * t))
  }

  function dapple(t, x, y, w, h) {
    c.save()
    c.translate(x, y)
    c.rotate(-.37)
    for (let i = 0; i < 7; i++) {
      const dx = (noise(i) - .5) * w + sin(.84 * t + i) * 11
      const dy = (noise(i + 98) - .5) * h + cos(.72 * t + i) * 6
      spot(dx, dy, .34 * w, .18 * h, .17 + .07 * sin(i + t), shadow)
    }
    c.restore()
  }
  function distant(t) {
    petals(t, 4, 34, 199, 452, 5, true)
    petals(t + 2, 3, 589, 787, 469, 4)
  }
  const scenes = {
    finale(t) {
      petals(t, 10, 71, 732, 269, 4.8)
      ripple(t, 386, 254, 18)
      for (let i = 0; i < 3; i++) spot(327 + i * 80, 67, 29, 25, .16 + .12 * sin(1.7 * t + i))
    },
    clearwing(t) {
      petals(t, 4, 26, 162, 245, 3.7)
      ripple(t, 304, 220, 10)
    },
    lawn(t) {
      petals(t, 9, 22, 736, 428, 5.4, true)
      spot(368 + 48 * sin(.58 * t), 406, 140, 30, .09 + .056 * cos(.9 * t))
    },
    distant, guest: distant,
    blackout(t) {
      spot(375, 209, 36, 34, .24 + .08 * sin(2.2 * t))
      ripple(t, 378, 356, 20)
    },
    morning(t) {
      steam(t, 495, 199, 14, 101, .063)
      dapple(t, 407, 340, 205, 112)
    },
    wait: t => steam(t, 398, 362, 6, 59, .046),
    gate: t => dapple(t, 373, 374, 284, 95),
    chair: t => dapple(t, 558, 185, 265, 184),
    mysa: t => spot(73, 253, 94, 23, .1 + .07 * sin(1.6 * t)),
    abhicall: t => spot(742, 159, 52, 47, .25 + .2 * sin(t * 1.6)),
    vanity: t => spot(34, 166, 94, 86, .11 + .09 * cos(t * 1.35)),
    cooper(t) {
      const light = .15 + .14 * sin(2 * t) * cos(.89 * t)
      spot(262, 24, 101, 19, light, cool)
      spot(266, 358, 57, 9, light, cool)
    },
    chai: cups, dadar: local
  }

  function stop() {
    cancelAnimationFrame(raf)
    canvas?.remove()
    canvas = c = null
  }
  function start() {
    stop()
    if (reduced.matches || document.hidden || sheet.open || app.inert || app.hidden) return
    const frame = stage.querySelector('.tr-frame')
    const photo = frame?.querySelector('.tr-photo')
    if (!photo || frame.querySelector('.tr-film')) return
    const id = Object.keys(DATA.art).find(key => DATA.art[key] === photo.getAttribute('src'))
    const hand = frame.querySelector('.swipe .actions')
    if (frame.querySelector('.tr-game') && !hand) return
    const effect = scenes[id]
    if (!effect && !strings[id]) return
    if (!photo.complete) {
      photo.addEventListener('load', () => { if (photo.isConnected) start() }, {once: true})
      return
    }
    if (!photo.naturalWidth) return
    canvas = document.createElement('canvas')
    canvas.width = W
    canvas.height = H
    canvas.className = 'tr-atmosphere'
    canvas.setAttribute('aria-hidden', 'true')
    c = canvas.getContext('2d')
    if (!c) return
    const bulbs = strings[id] ? findBulbs(photo, strings[id]) : []
    const soft = ['screen', 'grief', 'wait', 'vikrant', 'offer', 'tiffin'].includes(id)
    if (hand) hand.before(canvas)
    else photo.after(canvas)
    const started = performance.now()
    let last = -1
    function tick(ms) {
      const n = Math.floor((ms - started) * FPS / 1000)
      if (n !== last) {
        last = n
        c.clearRect(0, 0, W, H)
        const t = n / FPS
        if (hand) canvas.style.opacity = hand.style.opacity
        if (bulbs.length) garland(t, bulbs, soft)
        c.globalAlpha = 1
        effect?.(t)
      }
      raf = requestAnimationFrame(tick)
    }
    tick(started)
  }
  const watch = new MutationObserver(start)
  watch.observe(stage, {childList: true})
  watch.observe(app, {attributes: true, attributeFilter: ['inert', 'hidden']})
  watch.observe(sheet, {attributes: true, attributeFilter: ['open']})
  document.addEventListener('visibilitychange', start)
  reduced.addEventListener('change', start)
  window.addEventListener('pagehide', stop)
  window.addEventListener('pageshow', e => { if (e.persisted) start() })
  start()
})()
