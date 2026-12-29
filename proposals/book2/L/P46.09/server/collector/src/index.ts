import { languages, shapes } from "./schema.ts"

type Fields = Record<string, unknown>
export interface Objects {
  put(day: number, id: string, body: string): Promise<boolean>
  remove(ids: string[]): Promise<void>
}

function fields(value: unknown, keys: string[]): value is Fields {
  return typeof value === "object" && value !== null && !Array.isArray(value) &&
    Object.keys(value).length === keys.length && keys.every(k => Object.hasOwn(value, k))
}

function int(n: unknown): n is number {
  return typeof n === "number" && Number.isInteger(n) && n >= 0 && n <= 2147483647
}

function id(value: unknown): value is string {
  return typeof value === "string" && /^[a-f0-9]{32}$/.test(value)
}

function event(value: unknown): value is Fields {
  return shapes.some(shape => fields(value, Object.keys(shape)) &&
    Object.entries(shape).every(([k, rule], index) => {
      if (Object.keys(value)[index] !== k) return false
      const v = value[k]
      if (typeof rule === "boolean") return typeof v === "boolean"
      if (typeof rule[0] === "number") return int(v) && v >= rule[0] && v <= Number(rule[1])
      return rule.some(name => name === v)
    }))
}

function usage(v: unknown): v is Fields {
  return fields(v, ["id", "day", "appVersion", "titleVersion", "language", "events"]) &&
    int(v.titleVersion) && languages.some(name => name === v.language) &&
    Array.isArray(v.events) && v.events.length > 0 && v.events.every(event)
}

// Closed synthetic diagnostics fixture pending the P46.14 scrubber and build registries.
function crash(v: unknown): v is Fields {
  return fields(v, ["id", "day", "appVersion", "buildId", "model", "systemVersion", "tier", "safeMode",
    "kind", "exception", "frames", "otherFrames", "title", "episode"]) &&
    int(v.buildId) && v.model === "SampleModel" && int(v.systemVersion) && v.tier === "Low" &&
    typeof v.safeMode === "boolean" && v.kind === "Crash" && v.exception === "SampleException" &&
    Array.isArray(v.frames) && v.frames.length <= 32 && v.frames.every(f => f === "studio.sample.Main.run") &&
    int(v.otherFrames) && event({ title: v.title, episode: v.episode, kind: "began" })
}

async function read(request: Request): Promise<string> {
  const reader = request.body?.getReader()
  if (!reader) return ""
  const bytes = new Uint8Array(32768)
  let size = 0
  try {
    while (true) {
      const { value, done } = await reader.read()
      if (done) break
      if (size + value.length > bytes.length) {
        await reader.cancel()
        return ""
      }
      bytes.set(value, size)
      size += value.length
    }
  } finally {
    reader.releaseLock()
  }
  return new TextDecoder("utf-8", { fatal: true, ignoreBOM: true }).decode(bytes.subarray(0, size))
}

const reply = (status: number) => new Response(null, { status })

export async function collect(request: Request, objects: Objects): Promise<Response> {
  const path = new URL(request.url).pathname
  if (request.method === "GET" && path === "/health") return reply(200)
  if (request.method !== "POST" || !["/usage", "/crash", "/delete"].includes(path)) return reply(404)
  let raw: string
  let data: unknown
  try {
    raw = await read(request)
    data = JSON.parse(raw)
    // Compact canonical JSON excludes duplicate keys and ambiguous number spellings.
    if (JSON.stringify(data) !== raw) return reply(400)
  } catch {
    return reply(400)
  }
  try {
    if (path === "/delete") {
      if (!fields(data, ["ids"]) || !Array.isArray(data.ids) || !data.ids.length ||
          !data.ids.every(id) || new Set(data.ids).size !== data.ids.length) return reply(400)
      await objects.remove(data.ids)
      return reply(204)
    }
    if (path === "/usage") {
      if (!usage(data)) return reply(400)
    } else if (!crash(data)) return reply(400)
    if (!id(data.id) || !int(data.appVersion) || !int(data.day)) return reply(400)
    return reply(await objects.put(data.day, data.id, raw) ? 204 : 400)
  } catch {
    return reply(503)
  }
}
