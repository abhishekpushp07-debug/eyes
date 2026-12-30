import { languages, shapes } from "./schema.ts"

type Fields = Record<string, unknown>
export interface Objects {
  readonly storageScope?: object
  put(day: number, id: string, body: string): Promise<boolean>
  remove(ids: string[]): Promise<void>
}

// In-process reference for one writer. Reopening loses all rows and published shares.
export function memoryStore<Document>() {
  let today = 0
  const objects = new Map<string, { day: number, body: string, received: number }>()
  const revisions = new Map<number, { raw: symbol | undefined }>()
  const shares = new Map<number, readonly Document[]>()

  function invalidate(day: number) {
    revisions.set(day, { raw: Symbol() })
    shares.delete(day)
  }

  function drop(id: string) {
    const old = objects.get(id)
    if (old) {
      objects.delete(id)
      invalidate(old.day)
    }
  }

  return {
    // Simulate a storage lifecycle tick independent of the client-supplied report day.
    advanceTo(day: number) {
      if (!int(day) || day < today) throw new RangeError("Expected a monotonic storage day")
      today = day
      const before = objects.size
      for (const [id, row] of objects) if (today - row.received >= 30) drop(id)
      return before - objects.size
    },
    async put(day: number, id: string, body: string) {
      const old = objects.get(id)
      if (old) return old.day === day && old.body === body
      objects.set(id, { day, body, received: today })
      invalidate(day)
      return true
    },
    async remove(ids: string[]) {
      for (const id of ids) drop(id)
    },
    published(day: number) {
      return structuredClone(shares.get(day) ?? [])
    },
    async list(day: number) {
      const revision = revisions.get(day)
      const rows = new Map<string, string>()
      for (const [id, obj] of objects) if (obj.day === day) rows.set(day + "/" + id, obj.body)
      return {
        rows,
        isCurrent: () => revision?.raw === revisions.get(day)?.raw,
        async publishIfCurrent(documents: readonly Document[]) {
          const copy = structuredClone(documents)
          if (revision !== revisions.get(day)) return false
          revisions.set(day, { raw: revision?.raw })
          if (copy.length) shares.set(day, copy)
          else shares.delete(day)
          return true
        }
      }
    }
  }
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

type UsageEvent = { title: string, episode: number } & (
  { kind: "began" } | { kind: "ended", lengthBucket: number } | { kind: "comfort", setting: string } |
  { kind: "answered", ordinal: number, missBucket: number, hintSteps: number, usedOptions: boolean } |
  { kind: "decision", ordinal: number, option: number }
)

const settings = shapes.find(shape => Object.hasOwn(shape, "setting"))!.setting as string[]

// P46.05 emits final answers in play order, then comfort settings in enum order.
export function usage(v: unknown): v is Fields & { titleVersion: number, events: UsageEvent[] } {
  if (!fields(v, ["id", "day", "appVersion", "titleVersion", "language", "events"]) ||
      !id(v.id) || !int(v.day) || !int(v.appVersion) || !int(v.titleVersion) ||
      !languages.some(name => name === v.language) || !Array.isArray(v.events) ||
      !v.events.every(event)) return false
  const events = v.events
  if (events[0]?.kind !== "began" || events.at(-1).kind !== "ended") return false
  const answered = new Set<number>()
  let lastSetting = -1
  for (let i = 1; i < events.length; i++) {
    const e = events[i]
    if (e.title !== events[0].title || e.episode !== events[0].episode) return false
    switch (e.kind) {
      case "answered":
        if (lastSetting >= 0 || !int(e.ordinal) || answered.has(e.ordinal)) return false
        answered.add(e.ordinal)
        break
      case "decision":
        if (events[i - 1].kind !== "answered" || events[i - 1].ordinal !== e.ordinal) return false
        break
      case "comfort": {
        const next = settings.indexOf(e.setting as string)
        if (next <= lastSetting) return false
        lastSetting = next
        break
      }
      case "ended":
        return i === events.length - 1
      default:
        return false
    }
  }
  return false
}

// Closed synthetic diagnostics fixture pending the P46.14 scrubber and build registries.
function crash(v: unknown): v is Fields {
  return fields(v, ["id", "day", "appVersion", "buildId", "model", "systemVersion", "tier", "safeMode",
    "kind", "exception", "frames", "otherFrames", "title", "episode"]) &&
    int(v.buildId) && v.model === "SampleModel" && int(v.systemVersion) && v.systemVersion > 0 && v.tier === "Low" &&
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

// Scope concurrent requests to one backing store in this handler. Keep no history for future requests.
type Upload = { writing?: { id: string, raw: string }, blocked: Set<string> | null }
type Active = { uploads: Set<Upload>, removals: Set<Set<string>> }
const active = new WeakMap<object, Active>()

async function remove(objects: Objects, ops: Active, ids: string[]): Promise<Response> {
  const targets = new Set(ids)
  for (const upload of ops.uploads) {
    if (upload.writing && targets.has(upload.writing.id)) return reply(503)
  }
  ops.removals.add(targets)
  try {
    await objects.remove(ids)
    return reply(204)
  } finally {
    ops.removals.delete(targets)
    // Storage may have deleted the rows before failing. Fence unread uploads in either case.
    for (const upload of ops.uploads) {
      if (!upload.blocked) continue
      for (const key of targets) {
        upload.blocked.add(key)
        if (upload.blocked.size > 935) {
          upload.blocked = null
          break
        }
      }
    }
  }
}

export async function collect(request: Request, objects: Objects): Promise<Response> {
  const path = new URL(request.url).pathname
  if (request.method === "GET" && path === "/health") return reply(200)
  if (request.method !== "POST" || !["/usage", "/crash", "/delete"].includes(path)) return reply(404)
  const scope = objects.storageScope ?? objects
  let ops = active.get(scope)
  if (!ops) {
    ops = { uploads: new Set(), removals: new Set() }
    active.set(scope, ops)
  }
  const upload: Upload = { blocked: new Set() }
  if (path !== "/delete") ops.uploads.add(upload)
  try {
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
    if (path === "/delete") {
      if (!fields(data, ["ids"]) || !Array.isArray(data.ids) || !data.ids.length ||
          !data.ids.every(id) || new Set(data.ids).size !== data.ids.length) return reply(400)
      return await remove(objects, ops, data.ids)
    }
    if (path === "/usage") {
      if (!usage(data)) return reply(400)
    } else if (!crash(data)) return reply(400)
    if (!id(data.id) || !int(data.appVersion) || !int(data.day)) return reply(400)
    if (!upload.blocked || upload.blocked.has(data.id)) return reply(503)
    for (const targets of ops.removals) if (targets.has(data.id)) return reply(503)
    // Allow exact retries, but a different body cannot take the ID while the original put is pending.
    for (const { writing } of ops.uploads) {
      if (writing?.id === data.id && writing.raw !== raw) return reply(400)
    }
    upload.blocked = null
    upload.writing = { id: data.id, raw }
    return reply(await objects.put(data.day, data.id, raw) ? 204 : 400)
  } catch {
    return reply(503)
  } finally {
    ops.uploads.delete(upload)
  }
}
