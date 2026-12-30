import { test } from "node:test"
import assert from "node:assert/strict"
import { collect, memoryStore, type Objects } from "../src/index.ts"
import { dailySnapshots, foldDay } from "../src/aggregate.ts"

const base = { title: "SampleA", episode: 1 }
const day = 12
const cell = { day, ...base, titleVersion: 2 }
const id = (i: number) => i.toString(16).padStart(32, "0")
const began = { ...base, kind: "began" }
const ended = { ...base, kind: "ended", lengthBucket: 7 }
const answer = { ...base, kind: "answered", ordinal: 1, skill: "Proof", missBucket: 0, hintSteps: 0,
  usedOptions: false, timeBucket: 0 }
const vote = { ...base, kind: "decision", ordinal: 1, option: 0 }

function batch(i: number) {
  return { id: id(i), day, appVersion: 1, titleVersion: 2, language: "En", events: [
    began,
    { ...answer, missBucket: i < 10 ? 0 : 3, hintSteps: i < 5 ? 15 : 0, usedOptions: i < 4 },
    { ...vote, option: i < 19 ? 0 : 1 },
    ...i < 49 ? [{ ...answer, ordinal: 2 }, { ...vote, ordinal: 2 }] : [],
    { ...answer, ordinal: 3 }, { ...base, kind: "comfort", setting: "Captions" }, ended
  ] }
}

const row = <T extends { id: string }>(b: T) => [day + "/" + b.id, JSON.stringify(b)] as const
const rows = Array.from({ length: 50 }, (_, i) => row(batch(i)))

async function fixtureDay(input = rows) {
  const staged = await dailySnapshots({
    async put() { assert.fail("unexpected put") },
    async remove() { assert.fail("unexpected remove") }
  }, async () => input).prepare(day)
  assert.ok(staged)
  return staged
}

test("fold a day's actual collector output, preserving only grouped counts", async () => {
  const objects = new Map<string, string>()
  const storage: Objects = {
    async put(day, id, raw) {
      objects.set(day + "/" + id, raw)
      return true
    },
    async remove() { assert.fail("unexpected delete") }
  }
  const admit = async (kind: string, body: string) => {
    const req = new Request("https://collector.invalid/" + kind, { method: "POST", body })
    assert.equal((await collect(req, storage)).status, 204)
  }
  for (const [, raw] of rows) await admit("usage", raw)
  await admit("crash", JSON.stringify({ id: id(1000), day, appVersion: 1, buildId: 1, model: "SampleModel",
    systemVersion: 34, tier: "Low", safeMode: false, kind: "Crash", exception: "SampleException",
    frames: [], otherFrames: 0, ...base }))
  const expected = (n: number) => ({ answered: n, misses: [n, 0, 0, 0],
    hintSteps: [n, ...Array(15).fill(0)], usedOptions: 0 })
  assert.deepEqual(foldDay(day, objects), [{
    ...cell, lengths: [0, 0, 0, 0, 0, 0, 0, 50],
    questions: {
      1: { answered: 50, misses: [10, 0, 0, 40], hintSteps: [45, ...Array(14).fill(0), 5], usedOptions: 4 },
      2: expected(49), 3: expected(50)
    },
    decisions: { 1: { 0: 19, 1: 31 }, 2: { 0: 49 } }
  }])
  assert.equal(objects.size, 51)
})

test("49 absent, 50 known distinct fixture players yield only rounded option shares", async () => {
  const staged = await fixtureDay()
  const docs = staged.choiceDocuments(scope => {
    assert.deepEqual(scope, { ...cell, ordinal: 1 })
    return { snapshot: staged.snapshot, distinctAtLeast: 50, optionCount: 3 }
  })
  assert.deepEqual(docs, [{ ...base, titleVersion: 2, decisions: { 1: [40, 60, 0] } }])
  assert.ok(docs![0].decisions[1].every(p => p % 5 === 0))
})

test("unverified reports, repeat votes and inconsistent option ranges stay private", async () => {
  const staged = await fixtureDay()
  assert.equal(staged.choiceDocuments(), null)
  for (const proof of [undefined, ...[49, 51, NaN].map(distinctAtLeast => ({ distinctAtLeast, optionCount: 2 })),
    ...[0, 1, 2.5, 257].map(optionCount => ({ distinctAtLeast: 50, optionCount }))]) {
    assert.equal(staged.choiceDocuments(() => proof && { ...proof, snapshot: staged.snapshot }), null)
  }
  const repeat = await fixtureDay([...rows, row(batch(50))])
  assert.equal(repeat.choiceDocuments(() => ({ snapshot: repeat.snapshot, distinctAtLeast: 50, optionCount: 2 })), null)
})

test("delete during listing, replay 49, then reject stale evidence even after an identical count of 50", async () => {
  const live = new Map(rows)
  const listed = Promise.withResolvers<void>()
  const resume = Promise.withResolvers<void>()
  let pause = false
  const daily = dailySnapshots({
    async put(d, i, raw) {
      live.set(d + "/" + i, raw)
      return true
    },
    async remove(ids) {
      for (const i of ids) live.delete(day + "/" + i)
    }
  }, async d => {
    assert.equal(d, day)
    const copy = [...live]
    if (pause) {
      listed.resolve()
      await resume.promise
    }
    return copy
  })
  const post = async (path: string, body: string) => {
    const req = new Request("https://collector.invalid/" + path, { method: "POST", body })
    assert.equal((await collect(req, daily.objects)).status, 204)
  }
  const first = (await daily.prepare(day))!
  const proof = { snapshot: first.snapshot, distinctAtLeast: 50, optionCount: 3 }
  first.privateCounts()![0].decisions[1][0] = 0
  const expected = first.choiceDocuments(() => proof)
  assert.deepEqual(expected![0].decisions[1], [40, 60, 0])

  pause = true
  const stale = daily.prepare(day)
  await listed.promise
  await post("delete", JSON.stringify({ ids: [id(49)] }))
  resume.resolve()
  assert.equal(await stale, null)
  assert.equal(first.privateCounts(), null)
  assert.equal(first.choiceDocuments(() => proof), null)

  const replay = (await daily.prepare(day))!
  assert.deepEqual(replay.privateCounts(), foldDay(day, rows.slice(0, 49)))
  assert.equal(replay.choiceDocuments(() => assert.fail("below threshold")), null)
  await post("usage", JSON.stringify(batch(50)))
  assert.equal(replay.privateCounts(), null)
  const replacement = (await daily.prepare(day))!
  assert.deepEqual(replacement.privateCounts(), foldDay(day, rows))
  assert.equal(replacement.choiceDocuments(() => proof), null)
  const fresh = { snapshot: replacement.snapshot, distinctAtLeast: 50, optionCount: 3 }
  assert.deepEqual(replacement.choiceDocuments(() => fresh), expected)
})

test("wait for every mutation to settle, discard failed reads and recheck after attestation", async () => {
  const removing = Promise.withResolvers<void>()
  let failed = false
  const daily = dailySnapshots({
    async put() { return false },
    async remove() { await removing.promise }
  }, async () => {
    if (failed) throw Error()
    return rows
  })
  const first = (await daily.prepare(day))!
  let removal: Promise<void> | undefined
  const docs = first.choiceDocuments(() => {
    removal = daily.objects.remove([id(500)])
    return { snapshot: first.snapshot, distinctAtLeast: 50, optionCount: 3 }
  })
  assert.equal(docs, null)
  assert.equal(await daily.objects.put(day, id(1), rows[0][1]), false)
  assert.equal(await daily.prepare(day), null)
  removing.reject(Error())
  await assert.rejects(removal!)
  failed = true
  assert.equal(await daily.prepare(day), null)
  failed = false
  assert.deepEqual((await daily.prepare(day))!.privateCounts(), foldDay(day, rows))
  assert.equal(first.privateCounts(), null)
})

test("separate episodes, titles and versions, replay once and reject conflicting bytes", () => {
  const other = (i: number, changes: object) => {
    const b = batch(i)
    return row({ ...b, events: b.events.map(e => ({ ...e, ...changes })) })
  }
  const mixed = [...rows, rows[0], other(51, { title: "SampleB" }), other(52, { episode: 2 }),
    row({ ...batch(53), titleVersion: 3 })]
  const result = foldDay(day, mixed)!
  assert.deepEqual(result, foldDay(day, mixed.toReversed()))
  assert.deepEqual(result.map(e => e.questions[1].answered), [50, 1, 1, 1])
  assert.equal(foldDay(day, [...rows, row({ ...batch(0), language: "Hi" })]), null)
  assert.equal(foldDay(day, [...mixed, row({ ...batch(60), day: 11 })]), null)
  assert.deepEqual(foldDay(day, []), [])
})

test("malformed storage, duplicate answers, unpaired decisions and mixed episodes fail closed", () => {
  const b = batch(50)
  const invalid = [
    [began, vote, ended], [began, answer, vote, vote, ended], [began, answer, answer, ended],
    [began, { ...answer, ordinal: 2 }, vote, ended], [began, answer, { ...ended, episode: 2 }],
    [began, { ...answer, hintSteps: 16 }, ended], [began, { ...vote, option: -1 }, ended],
    [began, { ...answer, extra: true }, ended], [began, answer], [began, ended, ended],
    [began, { ...base, kind: "comfort", setting: "ReducedMotion" },
      { ...base, kind: "comfort", setting: "Captions" }, ended],
    [began, ...Array(300).fill(answer), ended], [began], [null], []
  ]
  for (const events of invalid) assert.equal(foldDay(day, [...rows, row({ ...b, events })]), null)
  for (const raw of ["{", JSON.stringify(b) + " ", JSON.stringify({ ...b, distinctAtLeast: 50 })]) {
    assert.equal(foldDay(day, [[day + "/" + b.id, raw]]), null)
  }
  assert.equal(foldDay(day, [["wrong", JSON.stringify(b)]]), null)
})

test("nearest-five ties round up independently and excessive public documents are withheld", async () => {
  const withChoices = (n: number) => Array.from({ length: 80 }, (_, i) => row({ ...batch(i), events: [
    began, ...Array.from({ length: n }, (_, j) =>
      [{ ...answer, ordinal: j + 1 }, { ...vote, ordinal: j + 1, option: i < 2 ? 0 : 1 }]).flat(), ended
  ] }))
  const small = await fixtureDay(withChoices(1))
  const large = await fixtureDay(withChoices(65))
  const docs = small.choiceDocuments(() => ({ snapshot: small.snapshot, distinctAtLeast: 80, optionCount: 2 }))
  assert.deepEqual(docs![0].decisions[1], [5, 100])
  assert.equal(large.choiceDocuments(() => ({ snapshot: large.snapshot, distinctAtLeast: 80, optionCount: 256 })), null)
})

test("publication compares the original store version atomically across adapters, including replay", async () => {
  let live = new Map(rows)
  const storage: Objects = {
    async put(d, key, raw) {
      live = new Map(live).set(d + "/" + key, raw)
      return true
    },
    async remove(keys) {
      live = new Map(live)
      for (const key of keys) live.delete(day + "/" + key)
    }
  }
  const entered = Promise.withResolvers<void>()
  const resume = Promise.withResolvers<void>()
  const published: unknown[] = []
  function adapter() {
    return dailySnapshots(storage, async () => {
      const original = live
      return {
        rows: original,
        async publishIfCurrent(documents) {
          entered.resolve()
          await resume.promise
          // One indivisible compare and write in this in-memory store.
          if (live !== original) return false
          published.push(documents)
          return true
        }
      }
    })
  }
  const reader = adapter()
  const writer = adapter()
  const first = (await reader.prepare(day))!
  const attest = () => ({ snapshot: first.snapshot, distinctAtLeast: 50, optionCount: 3 })
  const attempt = first.publish(attest)
  await entered.promise
  const deletion = () => collect(new Request("https://collector.invalid/delete", {
    method: "POST", body: JSON.stringify({ ids: [id(49)] })
  }), writer.objects)
  assert.equal((await deletion()).status, 204)
  resume.resolve()
  assert.equal(await attempt, false)
  assert.equal(live.size, 49)
  const reduced = (await reader.prepare(day))!
  assert.equal(await reduced.publish(() => assert.fail("49 votes")), false)
  await writer.objects.put(day, id(49), rows[49][1])
  assert.equal(await first.publish(attest), false)
  const fresh = (await reader.prepare(day))!
  assert.equal(await fresh.publish(attest), false)
  assert.deepEqual(published, [])
  assert.equal(await fresh.publish(() => ({ ...attest(), snapshot: fresh.snapshot })), true)
  assert.equal((await deletion()).status, 204)
  assert.equal(await fresh.publish(() => ({ ...attest(), snapshot: fresh.snapshot })), false)
  assert.deepEqual(published, [[{ ...base, titleVersion: 2, decisions: { 1: [40, 60, 0] } }]])
})

test("a plain listing may preview shares but cannot publish", async () => {
  const preview = await fixtureDay()
  assert.equal(await preview.publish(() => assert.fail("no atomic storage")), false)
})

function expiryFixture() {
  const store = memoryStore<{ decisions: Record<number, number[]> }>()
  const writer = dailySnapshots(store, store.list)
  const listed = Promise.withResolvers<void>()
  const committing = Promise.withResolvers<void>()
  const resume = Promise.withResolvers<void>()
  let attempts = 0
  const reader = dailySnapshots({ storageScope: store, put: store.put, remove: store.remove }, async d => {
    const captured = await store.list(d)
    if (attempts > 0) {
      listed.resolve()
      await resume.promise
    }
    return {
      ...captured,
      async publishIfCurrent(documents) {
        attempts++
        committing.resolve()
        await resume.promise
        return captured.publishIfCurrent(documents)
      }
    }
  })
  return { store, writer, reader, listed, committing, resume, attempts: () => attempts }
}

test("raw expiry during listing and publication retires both bound adapters' previews", async () => {
  const { store, writer, reader, listed, committing, resume, attempts } = expiryFixture()
  // Same report day, different receipt days. Only vote 50 expires on the first tick.
  store.advanceTo(day)
  assert.ok(await writer.objects.put(day, id(49), rows[49][1]))
  store.advanceTo(day + 1)
  for (let i = 0; i < 49; i++) assert.ok(await writer.objects.put(day, id(i), rows[i][1]))
  const original = (await writer.prepare(day))!
  const proof = (snapshot: symbol) => () => ({ snapshot, distinctAtLeast: 50, optionCount: 2 })
  assert.ok(await original.publish(proof(original.snapshot)))
  assert.equal(store.advanceTo(day + 29), 0)
  assert.deepEqual(store.published(day)[0].decisions, { 1: [40, 60] })
  assert.equal(original.privateCounts()![0].questions[1].answered, 50)

  const held = (await reader.prepare(day))!
  const publish = held.publish(proof(held.snapshot))
  await committing.promise
  const listing = reader.prepare(day)
  await listed.promise
  assert.equal(store.advanceTo(day + 30), 1)
  resume.resolve()
  assert.equal(await publish, false)
  assert.deepEqual(store.published(day), [])
  assert.equal(await listing, null, "expired listing returned a prepared day")
  for (const view of [original, held]) {
    assert.equal(view.privateCounts(), null)
    assert.equal(view.choiceDocuments(() => assert.fail("stale preview")), null)
    assert.equal(await view.publish(() => assert.fail("stale publication")), false)
  }
  const reduced = (await reader.prepare(day))!
  assert.equal(reduced.privateCounts()![0].questions[1].answered, 49)
  assert.equal(reduced.choiceDocuments(() => assert.fail("49 votes")), null)
  assert.ok(await reduced.withdrawIfBelowThreshold())
  assert.equal(store.advanceTo(day + 31), 49)
  assert.equal(await reduced.withdrawIfBelowThreshold(), false)
  assert.equal(attempts(), 2)
  assert.deepEqual((await writer.prepare(day))!.privateCounts(), [])
})

test("expiry during a withdrawal cannot clear a later fresh publication", async () => {
  const { store, reader, writer, committing, resume, attempts } = expiryFixture()
  store.advanceTo(day)
  for (let i = 0; i < 49; i++) assert.ok(await writer.objects.put(day, id(i), rows[i][1]))
  const stale = (await reader.prepare(day))!
  assert.equal(stale.privateCounts()![0].questions[1].answered, 49)
  const withdrawal = stale.withdrawIfBelowThreshold()
  await committing.promise
  assert.equal(store.advanceTo(day + 30), 49)
  assert.equal(stale.privateCounts(), null)
  assert.equal(await stale.withdrawIfBelowThreshold(), false)
  assert.equal(attempts(), 1)
  const empty = (await writer.prepare(day))!
  assert.deepEqual(empty.privateCounts(), [])
  assert.ok(await empty.withdrawIfBelowThreshold())

  for (let i = 50; i < 100; i++) {
    assert.ok(await writer.objects.put(day, id(i), JSON.stringify(batch(i))))
  }
  const fresh = (await writer.prepare(day))!
  const proof = (snapshot: symbol) => () => ({ snapshot, distinctAtLeast: 50, optionCount: 2 })
  assert.equal(await fresh.publish(proof(stale.snapshot)), false)
  assert.ok(await fresh.publish(proof(fresh.snapshot)))
  resume.resolve()
  assert.equal(await withdrawal, false)
  assert.equal(await empty.withdrawIfBelowThreshold(), false)
  assert.equal(await stale.withdrawIfBelowThreshold(), false)
  assert.equal(attempts(), 1)
  assert.deepEqual(store.published(day), [{ ...base, titleVersion: 2, decisions: { 1: [0, 100] } }])
})

test("raw version changes during attestation and failed version reads suppress output", async () => {
  let current = true
  let failed = false
  const daily = dailySnapshots(memoryStore(), async () => ({
    rows,
    isCurrent() {
      if (failed) throw Error("storage unavailable")
      return current
    },
    async publishIfCurrent() { return assert.fail("stale publication") }
  }))
  const view = (await daily.prepare(day))!
  assert.equal(view.choiceDocuments(() => {
    current = false
    return { snapshot: view.snapshot, distinctAtLeast: 50, optionCount: 2 }
  }), null)
  assert.equal(view.privateCounts(), null)
  failed = true
  assert.equal(await daily.prepare(day), null)
  assert.equal(await view.publish(() => assert.fail("no version")), false)
})

for (const nested of [false, true]) {
  const source = nested ? "returned writer" : "backing store"
  test(`two adapters using the ${source} cannot acknowledge deletion over a pending upload`, () => deletionRace(nested))
}

test("bound wrappers preserve their own adapter and invalidate a shared preview", () => deletionRace(false, true))

async function deletionRace(nested: boolean, wrapped = false) {
  const live = new Map(rows.slice(0, 49))
  const writing = Promise.withResolvers<void>()
  const resume = Promise.withResolvers<void>()
  const storage: Objects = {
    async put(d, key, raw) {
      writing.resolve()
      await resume.promise
      live.set(d + "/" + key, raw)
      return true
    },
    async remove(keys) {
      for (const key of keys) live.delete(day + "/" + key)
    }
  }
  const a = dailySnapshots(storage, async () => live)
  let removals = 0
  const alias: Objects = {
    storageScope: storage,
    async put() { return assert.fail("wrong write adapter") },
    async remove(keys) {
      removals++
      await storage.remove(keys)
    }
  }
  const b = dailySnapshots(wrapped ? alias : nested ? a.objects : storage, async () => [...live])
  const erase = () => collect(new Request("https://collector.invalid/delete", {
    method: "POST", body: JSON.stringify({ ids: [id(49)] })
  }), b.objects)
  const upload = collect(new Request("https://collector.invalid/usage", {
    method: "POST", body: rows[49][1]
  }), a.objects)
  await writing.promise
  const early = await erase()
  const during = await b.prepare(day)
  resume.resolve()
  assert.equal((await upload).status, 204)
  assert.equal(early.status, 503)
  assert.equal(removals, 0)
  assert.equal(during, null)
  const full = (await a.prepare(day))!
  const proof = () => ({ snapshot: full.snapshot, distinctAtLeast: 50, optionCount: 3 })
  assert.equal(full.choiceDocuments(proof)?.length, 1)
  assert.equal((await erase()).status, 204)
  assert.equal(removals, wrapped ? 1 : 0)
  assert.equal(full.privateCounts(), null)
  assert.equal(full.choiceDocuments(proof), null)
  assert.equal(live.size, 49)
  assert.equal((await a.prepare(day))!.choiceDocuments(() => assert.fail("49 votes")), null)
}

test("lost deletion reply retires a bound listing and a slow upload of vote 50", async () => {
  const live = new Map(rows)
  const removing = Promise.withResolvers<void>()
  const resume = Promise.withResolvers<void>()
  const captured = Promise.withResolvers<void>()
  const release = Promise.withResolvers<void>()
  const store: Objects = {
    async put(d, key, raw) {
      live.set(d + "/" + key, raw)
      return true
    },
    async remove(keys) {
      for (const key of keys) live.delete(day + "/" + key)
      removing.resolve()
      await resume.promise
      throw Error("uncertain replacement")
    }
  }
  const reader = dailySnapshots(store, async () => {
    const copy = [...live]
    captured.resolve()
    await release.promise
    return copy
  })
  const writer = dailySnapshots({ ...store, storageScope: store }, async () => live)
  const first = (await writer.prepare(day))!
  const listing = reader.prepare(day)
  await captured.promise
  const deletion = collect(new Request("https://collector.invalid/delete", {
    method: "POST", body: JSON.stringify({ ids: [id(49)] })
  }), writer.objects)
  await removing.promise
  const stream = new TransformStream<Uint8Array, Uint8Array>()
  const init = { method: "POST", body: stream.readable, duplex: "half" }
  const upload = collect(new Request("https://collector.invalid/usage", init), reader.objects)
  resume.resolve()
  assert.equal((await deletion).status, 503)
  release.resolve()
  assert.equal(await listing, null)
  assert.equal(first.privateCounts(), null)
  const body = stream.writable.getWriter()
  await body.write(new TextEncoder().encode(rows[49][1]))
  await body.close()
  assert.equal((await upload).status, 503)
  const reduced = (await reader.prepare(day))!
  assert.deepEqual(reduced.privateCounts(), foldDay(day, rows.slice(0, 49)))
  assert.equal(reduced.choiceDocuments(() => assert.fail("49 votes")), null)
})

test("withdraw an already published day below threshold, but survive a lost reply and keep fresh mixed shares", async () => {
  let live = new Map(rows)
  let visible: unknown[] = []
  let loseReply = false
  let attempts = 0
  const bound = dailySnapshots({
    async put(d, key, raw) {
      live = new Map(live).set(d + "/" + key, raw)
      return true
    },
    async remove(keys) {
      live = new Map(live)
      for (const key of keys) live.delete(day + "/" + key)
    }
  }, async () => {
    const captured = live
    return {
      rows: captured,
      async publishIfCurrent(documents) {
        attempts++
        if (captured !== live) return false
        visible = documents
        if (!documents.length && loseReply) {
          loseReply = false
          throw Error("reply lost after replacing the day")
        }
        return true
      }
    }
  })
  const full = (await bound.prepare(day))!
  const attest = () => ({ snapshot: full.snapshot, distinctAtLeast: 50, optionCount: 3 })
  assert.equal(await full.publish(attest), true)
  assert.equal(visible.length, 1)
  assert.equal(await full.withdrawIfBelowThreshold(), false)
  assert.equal(attempts, 1)
  await bound.objects.remove([id(49)])
  const reduced = (await bound.prepare(day))!
  assert.equal(reduced.choiceDocuments(attest), null)
  // A different worker restores the row without touching the local writer.
  live = new Map(live).set(day + "/" + id(49), rows[49][1])
  assert.equal(await reduced.withdrawIfBelowThreshold(), false)
  assert.equal(attempts, 2)
  assert.equal(visible.length, 1)
  await bound.objects.remove([id(49)])
  assert.equal(await reduced.withdrawIfBelowThreshold(), false)
  assert.equal(attempts, 2)
  assert.equal(await (await bound.prepare(day))!.withdrawIfBelowThreshold(), true)
  assert.deepEqual(visible, [])
  await bound.objects.remove(rows.map((_, i) => id(i)))
  assert.equal(live.size, 0)
  assert.equal(await (await bound.prepare(day))!.withdrawIfBelowThreshold(), true)
  assert.equal(await (await fixtureDay()).withdrawIfBelowThreshold(), false)

  live = new Map(rows)
  const restored = (await bound.prepare(day))!
  const proof = { snapshot: restored.snapshot, distinctAtLeast: 50, optionCount: 3 }
  assert.equal(await restored.publish(() => proof), true)
  assert.equal(visible.length, 1)
  await bound.objects.remove([id(49)])
  const retry = (await bound.prepare(day))!
  loseReply = true
  await assert.rejects(retry.withdrawIfBelowThreshold(), /reply lost/)
  assert.deepEqual(visible, [])
  // A different writer restores the complete snapshot. Only the first decision has 50 votes.
  live = new Map(rows)
  const mixed = (await bound.prepare(day))!
  assert.equal(await mixed.withdrawIfBelowThreshold(), false)
  assert.equal(await mixed.publish(() => proof), false)
  assert.equal(await mixed.publish(c => {
    assert.deepEqual(c, { ...cell, ordinal: 1 })
    return { snapshot: mixed.snapshot, distinctAtLeast: 50, optionCount: 3 }
  }), true)
  assert.equal(await retry.withdrawIfBelowThreshold(), false)
  assert.deepEqual(visible, [{ ...base, titleVersion: 2, decisions: { 1: [40, 60, 0] } }])
})

test("one deletion spanning two days retires both snapshots and each needs its own fresh proof", async () => {
  const store = memoryStore<{ decisions: Record<number, number[]> }>()
  const first = dailySnapshots(store, store.list)
  const second = dailySnapshots({ storageScope: store, put: store.put, remove: store.remove }, store.list)
  const post = async (objects: Objects, path: string, data: unknown) => {
    const reply = await collect(new Request("https://fixture.invalid/" + path, {
      method: "POST", body: JSON.stringify(data)
    }), objects)
    assert.equal(reply.status, 204)
  }
  const next = day + 1
  const proof = (snapshot: symbol) => () => ({ snapshot, distinctAtLeast: 50, optionCount: 2 })
  for (let i = 0; i < 50; i++) {
    await post(first.objects, "usage", batch(i))
    await post(second.objects, "usage", { ...batch(i + 50), day: next })
  }
  const a = (await first.prepare(day))!
  const b = (await second.prepare(next))!
  assert.equal(await a.publish(proof(a.snapshot)), true)
  assert.equal(await b.publish(proof(a.snapshot)), false)
  assert.equal(await b.publish(proof(b.snapshot)), true)
  const slowA = (await first.prepare(day))!
  const slowB = (await second.prepare(next))!
  await post(second.objects, "delete", { ids: [id(49), id(99)] })
  for (const stale of [slowA, slowB]) {
    assert.equal(stale.privateCounts(), null)
    assert.equal(await stale.publish(proof(stale.snapshot)), false)
  }
  for (const d of [day, next]) {
    assert.deepEqual(store.published(d), [])
    const reduced = (await first.prepare(d))!
    assert.equal(reduced.privateCounts()![0].questions[1].answered, 49)
    assert.equal(await reduced.withdrawIfBelowThreshold(), true)
  }
  await post(first.objects, "usage", batch(100))
  const replacement = (await second.prepare(day))!
  assert.equal(await replacement.publish(proof(a.snapshot)), false)
  assert.equal(await replacement.publish(proof(replacement.snapshot)), true)
  await post(second.objects, "usage", { ...batch(101), day: next })
  const fresh = (await first.prepare(next))!
  assert.equal(await fresh.publish(proof(replacement.snapshot)), false)
  assert.deepEqual(store.published(next), [])
  assert.equal(await fresh.publish(proof(fresh.snapshot)), true)
  assert.deepEqual(store.published(day)[0].decisions, { 1: [40, 60] })
  assert.deepEqual(store.published(next)[0].decisions, { 1: [0, 100] })
})
