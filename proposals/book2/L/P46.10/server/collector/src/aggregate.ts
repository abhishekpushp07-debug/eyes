import { usage, type Objects } from "./index.ts"

type Rows = Iterable<readonly [string, string]>
type Question = { answered: number, misses: number[], hintSteps: number[], usedOptions: number }
type Cell = { day: number, title: string, titleVersion: number, episode: number }
type Episode = Cell & {
  lengths: number[]
  questions: Record<number, Question>
  decisions: Record<number, Record<number, number>>
}

const uint = (n: number) => Number.isInteger(n) && n >= 0 && n <= 2147483647
const bins = (size: number): number[] => Array(size).fill(0)

// Input is one day's snapshot of P46.09 objects. Never return partial totals for an invalid usage snapshot.
export function foldDay(day: number, rows: Rows): Episode[] | null {
  if (!uint(day)) return null
  const seen = new Map<string, string>()
  const groups = new Map<string, Episode>()
  for (const [key, raw] of rows) {
    if (seen.has(key)) {
      if (seen.get(key) !== raw) return null
      continue
    }
    if (typeof raw !== "string" || raw.length > 32768) return null
    let batch
    try {
      batch = JSON.parse(raw)
      if (JSON.stringify(batch) !== raw) return null
    } catch {
      return null
    }
    if (typeof batch?.id !== "string" || !/^[a-f0-9]{32}$/.test(batch.id) ||
        batch.day !== day || key !== day + "/" + batch.id) return null
    seen.set(key, raw)
    if (batch.kind === "Crash" && !Object.hasOwn(batch, "events")) continue
    if (!usage(batch)) return null
    const { titleVersion, events } = batch
    const { title, episode } = events[0]
    const group = JSON.stringify([title, titleVersion, episode])
    const totals: Episode = groups.get(group) ?? {
      day, title, titleVersion, episode, lengths: bins(8), questions: {}, decisions: {}
    }
    for (const e of events) {
      switch (e.kind) {
        case "answered": {
          const n = e.ordinal
          const q = totals.questions[n] ??= { answered: 0, misses: bins(4), hintSteps: bins(16), usedOptions: 0 }
          q.answered++
          q.misses[e.missBucket]++
          q.hintSteps[e.hintSteps]++
          if (e.usedOptions) q.usedOptions++
          break
        }
        case "decision": {
          const counts: Record<number, number> = totals.decisions[e.ordinal] ??= {}
          counts[e.option] = (counts[e.option] ?? 0) + 1
          break
        }
        case "ended":
          totals.lengths[e.lengthBucket]++
          break
      }
    }
    groups.set(group, totals)
  }
  return [...groups.keys()].sort().map(key => groups.get(key)!)
}

// An independent source must establish distinctness for the exact snapshot and supply the full option range.
type Attest = (cell: Cell & { ordinal: number }) =>
  { snapshot: symbol, distinctAtLeast: number, optionCount: number } | undefined

const minimumVotes = 50
const voteCount = (counts: Record<number, number>) => Object.values(counts).reduce((a, b) => a + b, 0)

function choiceDocument(totals: Episode, snapshot: symbol, attest: Attest) {
  const { day, title, titleVersion, episode } = totals
  const decisions: Record<number, number[]> = {}
  for (const [key, counts] of Object.entries(totals.decisions)) {
    const ordinal = Number(key)
    const votes = voteCount(counts)
    if (votes < minimumVotes) continue
    const proof = attest({ day, title, titleVersion, episode, ordinal })
    // Even an eligible population cannot justify player shares if repeat votes might skew the split.
    if (proof?.snapshot !== snapshot || proof.distinctAtLeast !== votes || !Number.isInteger(proof.optionCount) ||
        proof.optionCount < 1 || proof.optionCount > 256 || Object.keys(counts).some(i => +i >= proof.optionCount)) {
      continue
    }
    decisions[ordinal] = Array.from({ length: proof.optionCount }, (_, i) =>
      5 * Math.round(20 * (counts[i] ?? 0) / votes))
  }
  if (!Object.keys(decisions).length) return null
  const document = { title, titleVersion, episode, decisions }
  return JSON.stringify(document).length <= 32768 ? document : null
}

type StoreSnapshot = {
  rows: Rows
  // A storage rule can expire rows without entering either bound writer.
  isCurrent?(): boolean
  // Storage must compare the version captured with rows and replace the day's documents atomically.
  publishIfCurrent(documents: NonNullable<ReturnType<typeof choiceDocument>>[]): Promise<boolean>
}

// Adapters on the same store must also share the collector's in-flight deletion guard.
const writers = new WeakMap<Objects, ReturnType<typeof writer>>()

const revisions = new WeakMap<object, ReturnType<typeof revisionState>>()

function revisionState() {
  let revision = Symbol()
  let pending = 0
  async function mutate<T>(change: () => Promise<T>) {
    revision = Symbol()
    pending++
    try {
      return await change()
    } finally {
      pending--
    }
  }
  return { mutate, version: () => pending ? null : revision }
}

function writer(storage: Objects) {
  const storageScope = storage.storageScope ?? storage
  const state = revisions.get(storageScope) ?? revisionState()
  revisions.set(storageScope, state)
  const { mutate, version } = state
  const objects: Objects = {
    storageScope,
    put: (day, id, raw) => mutate(() => storage.put(day, id, raw)),
    remove: ids => mutate(() => storage.remove(ids))
  }
  const shared = { objects, version }
  writers.set(storage, shared)
  writers.set(objects, shared)
  return shared
}

export function dailySnapshots(storage: Objects, list: (day: number) => Promise<Rows | StoreSnapshot>) {
  const { objects, version } = writers.get(storage) ?? writer(storage)
  async function prepare(day: number) {
    const start = version()
    if (!start || !uint(day)) return null
    let totals: Episode[] | null
    let store: StoreSnapshot | undefined
    function current() {
      try {
        if (store?.isCurrent !== undefined && store.isCurrent() !== true) return false
        return version() === start
      } catch {
        return false
      }
    }
    try {
      const listing = await list(day)
      if ("rows" in listing) store = listing
      if (!current()) return null
      totals = foldDay(day, "rows" in listing ? listing.rows : listing)
    } catch {
      return null
    }
    if (!totals || !current()) return null
    return preparedDay(totals, store, current)
  }
  return { objects, prepare }
}

function preparedDay(counts: Episode[], store: StoreSnapshot | undefined, current: () => boolean) {
  const snapshot = Symbol()
  function choiceDocuments(attest?: Attest) {
    if (!attest || !current()) return null
    const docs = counts.map(t => choiceDocument(t, snapshot, attest)).filter(d => d !== null)
    return docs.length && current() ? docs : null
  }
  return {
    snapshot,
    privateCounts: () => current() ? structuredClone(counts) : null,
    choiceDocuments,
    async withdrawIfBelowThreshold() {
      if (!store || !current()) return false
      // Never infer a reduced population from missing or stale attestations.
      for (const episode of counts) {
        if (Object.values(episode.decisions).some(cell => voteCount(cell) >= minimumVotes)) return false
      }
      return store.publishIfCurrent([])
    },
    async publish(attest?: Attest) {
      if (!store) return false
      const docs = choiceDocuments(attest)
      return docs ? store.publishIfCurrent(docs) : false
    }
  }
}
