#!/usr/bin/env node
// Looks at a shipped place through Filament's own web build, in the version of the app. Never part of the app.
//   FILAMENT_WEB=<folder with filament.js and filament.wasm> look.mjs <place folder> <place> <pictures> [poses.json]
// Without poses it stands on every stand, compares with the still, and walks once around the outside.
// A pose is {"name", "size": [w, h], "eye": [x, y, z], "at": [x, y, z], "high": degrees} and if wanted
// "horizon": 0 to 1 from the upper edge, "hide": [nodes] and "still": asset. Metres as in the GLB: x to the right of
// the plan, y up, z to its lower edge.
import { createServer } from "node:http"
import { createRequire } from "node:module"
import { mkdirSync, readFileSync, writeFileSync } from "node:fs"
import { extname, join } from "node:path"

const [folder, name, out, wanted] = process.argv.slice(2), web = process.env.FILAMENT_WEB
if (!out || !web) {
  console.error("usage: FILAMENT_WEB=folder look.mjs place-folder place pictures-folder [poses.json]")
  process.exit(2)
}
const BACKDROP = "#DDE1E4", SAME = 0.04
const HORIZON = 1 / 3 // of a still, from its upper edge, as in house.py
const place = JSON.parse(readFileSync(join(folder, `${name}.json`)))
const base = Object.fromEntries(place.floors.map(floor => [floor.id, floor.frame.base]))

const stands = place.stands.map(({ id, eye, facing, pictures }) => {
  const at = [eye.at.x / 100, (eye.up + base[eye.floor]) / 100, -eye.at.y / 100], turn = facing * Math.PI / 180
  const ahead = [at[0] + Math.sin(turn), at[1], at[2] - Math.cos(turn)]
  const lens = { size: [540, 720], high: 75, horizon: HORIZON }
  return { name: `stand-${id}`, ...lens, eye: at, at: ahead, still: pictures.still.asset }
})

function outside() {
  const { width, depth } = place.floors[0].frame, top = place.floors.at(-1).frame
  const high = (top.base + top.height) / 100, middle = [width / 200, high * 0.42, -depth / 200]
  const far = 2.05 * Math.hypot(width / 100, depth / 100, high) / 2 / Math.tan(21 * Math.PI / 180) * 0.62
  const from = (name, yaw, up, more) => {
    const [turn, rise] = [yaw, up].map(angle => angle * Math.PI / 180)
    const way = [Math.sin(turn) * Math.cos(rise), Math.sin(rise), -Math.cos(turn) * Math.cos(rise)]
    return { name, size: [540, 720], eye: middle.map((c, k) => c + way[k] * far), at: middle, high: 42, ...more }
  }
  const lifted = place.floors.slice(1).map(floor => `level.${floor.id}`)
  return [20, 110, 200, 290].map(yaw => from(`outside-${yaw}`, yaw, 34)).concat(
    from("outside-lifted", 200, 40, { hide: lifted }), from("above", 180, 89))
}

const files = {
  "/": new URL("index.html", import.meta.url),
  "/filament.js": join(web, "filament.js"),
  "/filament.wasm": join(web, "filament.wasm"),
}
const kinds = {
  ".js": "text/javascript", ".wasm": "application/wasm", ".webp": "image/webp", ".glb": "model/gltf-binary",
}
const server = createServer((asked, answer) => {
  const path = new URL(asked.url, "http://x").pathname
  try {
    const body = readFileSync(files[path] ?? join(folder, path))
    answer.writeHead(200, { "content-type": path === "/" ? "text/html" : kinds[extname(path)] }).end(body)
  } catch {
    answer.writeHead(404).end()
  }
}).listen(0, "127.0.0.1")
await new Promise(done => server.once("listening", done))

const { chromium } = createRequire(import.meta.url)("playwright")
const drawing = ["--use-gl=angle", "--use-angle=swiftshader", "--enable-unsafe-swiftshader"]
const browser = await chromium.launch({ args: drawing })
let failed = false
try {
  const page = await browser.newPage({ viewport: { width: 540, height: 720 } })
  page.on("pageerror", fault => console.error(String(fault)))
  await page.goto(`http://127.0.0.1:${server.address().port}/`)
  mkdirSync(out, { recursive: true })
  const load = await page.evaluate(([model, colour]) => open(model, colour), [`/${name}.glb`, BACKDROP])
  console.log(`first picture after ${load} ms, without a graphics card`)
  console.log("pose             draws triangles  from still")
  for (const pose of wanted ? JSON.parse(readFileSync(wanted)) : [...stands, ...outside()]) {
    const { draws, triangles } = await page.evaluate(pose => shot(pose), pose)
    const apart = pose.still ? await page.evaluate(still => window.apart(still), `/${pose.still}.webp`) : null
    failed ||= apart > SAME
    writeFileSync(join(out, `${pose.name}.png`), await page.locator("canvas").screenshot())
    const said = apart === null ? "" : `${(apart * 100).toFixed(2)} %`
    console.log(pose.name.padEnd(16), String(draws).padStart(5), String(triangles).padStart(9), said.padStart(11))
  }
} finally {
  await browser.close()
  server.close()
}
if (failed) {
  console.error(`a still differs by more than ${SAME * 100} % from what the renderer shows`)
  process.exit(1)
}
