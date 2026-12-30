import { test } from "node:test"
import assert from "node:assert/strict"
import { collect, memoryStore, type Objects } from "../src/index.ts"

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

test("client timeout cannot let deletion overtake concurrent writes or a lost reply", async () => {
  for (const [path, body] of [["usage", batch], ["crash", crash]] as const) {
    const memory = new Memory()
    const keep = { ...batch, id: "c".repeat(32) }
    await send(memory, "usage", keep, 204)
    const started = Promise.withResolvers<void>()
    const gates = [Promise.withResolvers<void>(), Promise.withResolvers<void>()]
    let writes = 0
    const store: Objects = Object.freeze({
      async put(day: number, id: string, raw: string) {
        const index = writes++
        if (writes === 2) started.resolve()
        await gates[index].promise
        const ok = await memory.put(day, id, raw)
        if (index) throw new Error("reply lost after commit")
        return ok
      },
      remove: memory.remove.bind(memory)
    })
    const first = send(store, path, body, 204)
    const retry = send(store, path, body, 503)
    await started.promise
    await send(store, "delete", { ids: [keep.id, body.id] }, 503)
    assert.equal(memory.rows.size, 1)
    await send(store, "delete", { ids: [keep.id] }, 204)
    gates[0].resolve()
    await first
    await send(store, "delete", { ids: [body.id] }, 503)
    gates[1].resolve()
    await retry
    assert.equal(memory.rows.size, 1)
    await send(store, "delete", { ids: [body.id] }, 204)
    assert.equal(memory.rows.size, 0)
  }
})

function slowPost(store: Objects, path: string, payload: unknown) {
  const stream = new TransformStream<Uint8Array, Uint8Array>()
  const init = { method: "POST", body: stream.readable, duplex: "half" }
  const response = collect(new Request("https://collector.invalid/" + path, init), store)
  return async () => {
    const writer = stream.writable.getWriter()
    await writer.write(new TextEncoder().encode(JSON.stringify(payload)))
    await writer.close()
    return (await response).status
  }
}

test("a delete covers matching uploads still reading when removal completes", async () => {
  const memory = new Memory()
  const started = Promise.withResolvers<void>()
  const finish = Promise.withResolvers<void>()
  const store: Objects = {
    put: memory.put.bind(memory),
    async remove(ids) {
      started.resolve()
      await finish.promise
      await memory.remove(ids)
    }
  }
  const before = slowPost(store, "usage", batch)
  const other = slowPost(store, "usage", { ...batch, id: "d".repeat(32) })
  const deletion = send(store, "delete", { ids: [batch.id, crash.id] }, 204)
  await started.promise
  const during = slowPost(store, "crash", crash)
  await send(store, "usage", batch, 503)
  await send(new Memory(), "usage", batch, 204)
  finish.resolve()
  await deletion
  assert.equal(await before(), 503)
  assert.equal(await during(), 503)
  assert.equal(memory.rows.size, 0)
  assert.equal(await other(), 204)
  assert.equal(memory.rows.size, 1)
})

test("bound overlapping IDs per unread upload, fail closed only for the overrun reader", async () => {
  const memory = new Memory()
  const ids = Array.from({ length: 936 }, (_, i) => i.toString(16).padStart(32, "0"))
  const late = slowPost(memory, "usage", batch)
  const unrelated = slowPost(memory, "crash", crash)
  for (let i = 0; i < 2; i++) await send(memory, "delete", { ids: ids.slice(0, 935) }, 204)
  assert.equal(await unrelated(), 204)
  await send(memory, "delete", { ids: [ids[935]] }, 204)
  assert.equal(await late(), 503)
  await send(memory, "usage", batch, 204)
})

test("adapters sharing a storage scope order puts, unread posts and deletion in one handler", async () => {
  const memory = new Memory()
  const writing = Promise.withResolvers<void>()
  const release = Promise.withResolvers<void>()
  const adapter = () => Object.freeze({
    storageScope: memory,
    async put(day: number, id: string, raw: string) {
      writing.resolve()
      await release.promise
      return memory.put(day, id, raw)
    },
    remove: memory.remove.bind(memory)
  })
  const upload = send(adapter(), "usage", batch, 204)
  await writing.promise
  await send(adapter(), "delete", { ids: [batch.id] }, 503)
  await send(new Memory(), "delete", { ids: [batch.id] }, 204)
  const unread = slowPost(adapter(), "crash", crash)
  await send(memory, "delete", { ids: [crash.id] }, 204)
  release.resolve()
  await upload
  assert.equal(await unread(), 503)
  assert.equal(memory.rows.size, 1)
  await send(adapter(), "delete", { ids: [batch.id] }, 204)
  assert.equal(memory.rows.size, 0)
})

test("an uncertain delete also fences an upload first read through another adapter during removal", async () => {
  const memory = new Memory()
  const removing = Promise.withResolvers<void>()
  const finish = Promise.withResolvers<void>()
  const adapter: Objects = {
    storageScope: memory,
    put: memory.put.bind(memory),
    async remove(ids) {
      await memory.remove(ids)
      removing.resolve()
      await finish.promise
      throw new Error("lost completion")
    }
  }
  await send(memory, "usage", batch, 204)
  const deleting = send(adapter, "delete", { ids: [batch.id] }, 503)
  await removing.promise
  const delayed = slowPost(memory, "usage", batch)
  const independent = slowPost(memory, "crash", crash)
  finish.resolve()
  await deleting
  assert.equal(await delayed(), 503)
  assert.equal(memory.rows.size, 0)
  assert.equal(await independent(), 204)
  await send(memory, "delete", { ids: [batch.id] }, 204)
  assert.equal(memory.rows.size, 1)
})

test("a conflicting upload cannot win a race with the original writer", async () => {
  const memory = new Memory()
  const started = Promise.withResolvers<void>()
  const release = Promise.withResolvers<void>()
  const paused = {
    storageScope: memory,
    async put(day: number, key: string, body: string) {
      started.resolve()
      await release.promise
      return memory.put(day, key, body)
    },
    remove: memory.remove.bind(memory)
  }
  const original = send(paused, "usage", batch, 204)
  await started.promise
  try {
    await send(memory, "usage", { ...batch, day: 13 }, 400)
    await send(memory, "crash", { ...crash, id: batch.id }, 400)
    await send(memory, "crash", crash, 204)
    assert.deepEqual([...memory.rows.keys()], ["13/" + crash.id])
  } finally {
    release.resolve()
    await original
  }
  await send(memory, "usage", batch, 204)
  assert.equal(memory.rows.get("12/" + batch.id), JSON.stringify(batch))
  await send(memory, "delete", { ids: [batch.id] }, 204)
  assert.deepEqual([...memory.rows.keys()], ["13/" + crash.id])
})

test("an atomic day listing cannot replace shares after deletion, replay or a competing publication", async () => {
  const store = memoryStore<{ shares: number[] }>()
  const day = batch.day
  const before = await store.list(day)
  await send(store, "usage", batch, 204)
  await send(store, "crash", crash, 204)
  assert.equal(await before.publishIfCurrent([]), false)
  const first = await store.list(day)
  const concurrent = await store.list(day)
  assert.deepEqual([...first.rows], [[day + "/" + batch.id, JSON.stringify(batch)]])
  const documents = [{ shares: [40, 60] }]
  assert.equal(await first.publishIfCurrent(documents), true)
  documents[0].shares[0] = 0
  store.published(day)[0].shares[1] = 0
  assert.equal(await concurrent.publishIfCurrent([]), false)
  const held = await store.list(day)
  await send(store, "usage", batch, 204)
  await send(store, "usage", { ...batch, day: day + 1 }, 400)
  await send(store, "delete", { ids: [crash.id] }, 204)
  assert.deepEqual(store.published(day), [{ shares: [40, 60] }])
  assert.equal(await held.publishIfCurrent([{ shares: [45, 55] }]), true)
  const old = await store.list(day)
  await send(store, "delete", { ids: [batch.id] }, 204)
  assert.deepEqual(store.published(day), [])
  assert.equal((await store.list(day)).rows.size, 0)
  await send(store, "usage", batch, 204)
  assert.deepEqual((await store.list(day)).rows, old.rows)
  assert.equal(await old.publishIfCurrent(documents), false)
  assert.deepEqual(store.published(day), [])
})

test("raw expiry uses first receipt, never the report day or retry day", async () => {
  const store = memoryStore<number>()
  assert.equal(store.advanceTo(100), 0)
  await send(store, "usage", batch, 204)
  await send(store, "crash", { ...crash, day: 2147483647 }, 204)
  assert.equal(store.advanceTo(129), 0)
  await send(store, "usage", batch, 204)
  const fresh = { ...batch, id: "c".repeat(32) }
  await send(store, "usage", fresh, 204)
  const snapshot = await store.list(batch.day)
  assert.equal(snapshot.rows.size, 2)
  const competitor = await store.list(batch.day)
  assert.equal(await snapshot.publishIfCurrent([50]), true)
  assert.equal(competitor.isCurrent(), true)
  assert.equal(await competitor.publishIfCurrent([]), false)
  const pending = await store.list(batch.day)
  for (const bad of [128, -1, 129.5, NaN, Infinity]) assert.throws(() => store.advanceTo(bad), RangeError)
  assert.deepEqual(store.published(batch.day), [50])
  assert.equal(store.advanceTo(130), 2)
  assert.equal(store.advanceTo(130), 0)
  assert.equal(pending.isCurrent(), false)
  assert.equal(await pending.publishIfCurrent([55]), false)
  assert.deepEqual(store.published(batch.day), [])
  assert.equal((await store.list(2147483647)).rows.size, 0)
  assert.deepEqual([...(await store.list(batch.day)).rows.values()], [JSON.stringify(fresh)])
  await send(store, "delete", { ids: [batch.id, crash.id] }, 204)
  assert.equal(store.advanceTo(158), 0)
  assert.equal(store.advanceTo(159), 1)
})

test("crash system version matches the scrubber and reader before storage", async () => {
  const memory = new Memory()
  for (const systemVersion of [0, -1, 1.5, 2147483648, true, "1"]) {
    await send(memory, "crash", { ...crash, systemVersion }, 400)
  }
  assert.equal(memory.rows.size, 0)
  for (const systemVersion of [1, 2147483647]) {
    const report = { ...crash, systemVersion, id: systemVersion.toString(16).padStart(32, "0") }
    await send(memory, "crash", report, 204)
    assert.equal(memory.rows.get("13/" + report.id), JSON.stringify(report))
  }
})
