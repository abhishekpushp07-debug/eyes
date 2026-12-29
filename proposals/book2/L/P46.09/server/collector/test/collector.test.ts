import { test } from "node:test"
import assert from "node:assert/strict"
import { collect, type Objects } from "../src/index.ts"

class Memory implements Objects {
  rows = new Map<string, string>()
  async put(day: number, id: string, body: string) {
    for (const [key, old] of this.rows) if (key.endsWith("/" + id)) return old === body
    this.rows.set(day + "/" + id, body)
    return true
  }
  async remove(ids: string[]) {
    const wanted = new Set(ids)
    for (const key of this.rows.keys()) if (wanted.has(key.split("/")[1])) this.rows.delete(key)
  }
}

const address = "192.0.2.57"
const base = { title: "SampleA", episode: 1 }
const answered = { ...base, kind: "answered", ordinal: 1, skill: "Proof", missBucket: 3, hintSteps: 15,
  usedOptions: false, timeBucket: 7 }
const batch = { id: "a".repeat(32), day: 12, appVersion: 1, titleVersion: 2, language: "En", events: [
  { ...base, kind: "began" }, answered, { ...base, kind: "decision", ordinal: 1, option: 0 },
  { ...base, kind: "comfort", setting: "Captions" }, { ...base, kind: "ended", lengthBucket: 3 }
] }
const crash = { id: "b".repeat(32), day: 13, appVersion: 2, buildId: 1, model: "SampleModel",
  systemVersion: 34, tier: "Low", safeMode: false, kind: "Crash", exception: "SampleException",
  frames: ["studio.sample.Main.run"], otherFrames: 3, ...base }

async function send(store: Objects, path: string, payload: unknown, expected: number) {
  const body = typeof payload === "string" || payload instanceof Uint8Array ? payload : JSON.stringify(payload)
  const result = await collect(new Request("https://collector.invalid/" + path, {
    method: payload === undefined ? "GET" : "POST", body, headers: { "CF-Connecting-IP": address }
  }), store)
  assert.equal(result.status, expected)
  assert.equal(result.headers.has("set-cookie"), false)
  assert.equal(await result.text(), "")
}

test("health, five kinds, replay, collision and address isolation", async t => {
  const memory = new Memory()
  const logs = ["log", "info", "warn", "error", "debug"].map(k =>
    t.mock.method(console, k as "log", () => {}))
  await send(memory, "health", undefined, 200)
  await send(memory, "other", undefined, 404)
  await send(memory, "usage", batch, 204)
  await send(memory, "usage", batch, 204)
  await send(memory, "usage", { ...batch, day: 13 }, 400)
  assert.deepEqual([...memory.rows], [["12/" + batch.id, JSON.stringify(batch)]])
  assert.ok(!JSON.stringify([...memory.rows]).includes(address))
  assert.ok(logs.every(log => log.mock.callCount() === 0))
})

test("closed keys, types, bounds, malformed JSON and UTF-8", async () => {
  const memory = new Memory()
  for (const v of [{ ...batch, extra: 1 }, { ...batch, language: "unknown" }, { ...batch, day: -1 },
    { ...batch, events: [] }, { ...batch, id: "short" }, { ...batch, titleVersion: true },
    JSON.stringify(batch).replace('"day":12', '"day":4,"day":12'), new Uint8Array([255]), null,
    ...[{ skill: "unknown" }, { skill: 1 }, { hintSteps: 16 }, { usedOptions: 0 }, { missBucket: 4 },
      { ordinal: 0 }, { timeBucket: -1 }, { title: "unknown" }, { episode: 256 }, { extra: address },
      { kind: "unknown" }, { skill: undefined }].map(change => ({ ...batch, events:
        batch.events.map(e => e === answered ? { ...e, ...change } : e) }))
  ]) await send(memory, "usage", v, 400)
  await send(memory, "crash", { ...crash, message: address }, 400)
  await send(memory, "crash", { ...crash, frames: [address] }, 400)
  assert.equal(memory.rows.size, 0)
})

test("require a complete episode before writing, allowing skipped or out-of-order questions", async () => {
  const memory = new Memory()
  const [start, answer, vote, comfort, end] = batch.events
  const other = { ...comfort, setting: "ReducedMotion" }
  for (const events of [
    [start], [end], [start, start, end], [start, end, end], [start, end, answer, end],
    [start, { ...end, title: "SampleB" }], [start, answer, { ...end, episode: 2 }],
    [start, vote, end], [start, answer, { ...vote, ordinal: 2 }, end], [start, answer, vote, vote, end],
    [start, answer, vote, answer, end], [start, comfort, answer, end], [start, comfort, comfort, end],
    [start, other, comfort, end]
  ]) await send(memory, "usage", { ...batch, events }, 400)
  assert.equal(memory.rows.size, 0)
  await send(memory, "usage", { ...batch, events: [start, { ...answer, ordinal: 3 }, answer, vote,
    comfort, other, end] }, 204)
  await send(memory, "usage", { ...batch, id: "d".repeat(32), events: [start, end] }, 204)
  assert.equal(memory.rows.size, 2)
})

test("935 deletion IDs fit, 936 occupy 32769 bytes", async () => {
  const memory = new Memory()
  const ids = Array.from({ length: 936 }, (_, i) => i.toString(16).padStart(32, "0"))
  assert.equal(JSON.stringify({ ids }).length, 32769)
  await send(memory, "usage", { ...batch, id: ids[0] }, 204)
  await send(memory, "delete", { ids }, 400)
  assert.equal(memory.rows.size, 1)
  await send(memory, "delete", { ids: ids.slice(0, 935) }, 204)
  assert.equal(memory.rows.size, 0)
})

test("delete exactly the named objects, including crash, atomically validate first", async () => {
  const memory = new Memory()
  const keep = { ...batch, id: "c".repeat(32) }
  await send(memory, "usage", batch, 204)
  await send(memory, "usage", keep, 204)
  await send(memory, "crash", crash, 204)
  await send(memory, "delete", { ids: [batch.id, "bad"] }, 400)
  assert.equal(memory.rows.size, 3)
  for (let i = 0; i < 2; i++) await send(memory, "delete", { ids: [batch.id, crash.id] }, 204)
  assert.deepEqual([...memory.rows], [["12/" + keep.id, JSON.stringify(keep)]])
})

test("storage errors retain retry semantics", async () => {
  const fail = async () => { throw new Error(address) }
  const unavailable = { put: fail, remove: fail }
  await send(unavailable, "usage", batch, 503)
  await send(unavailable, "delete", { ids: [batch.id] }, 503)
})
