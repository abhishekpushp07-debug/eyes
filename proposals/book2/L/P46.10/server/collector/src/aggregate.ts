import { languages, shapes } from "./schema.ts"

type Question = { answered: number, misses: number[], hintSteps: number[], usedOptions: number }
type Cell = { day: number, title: string, titleVersion: number, episode: number }
type Episode = Cell & {
  lengths: number[]
  questions: Record<number, Question>
  decisions: Record<number, Record<number, number>>
}

function validEvent(value: Record<string, unknown>) {
  if (!value || typeof value !== "object") return false
  const keys = Object.keys(value)
  return shapes.some(shape => keys.length === Object.keys(shape).length &&
    Object.entries(shape).every(([key, rule], i) => {
      if (keys[i] !== key) return false
      const field = value[key]
      if (typeof rule === "boolean") return typeof field === "boolean"
      if (typeof rule[0] === "number") {
        return typeof field === "number" && Number.isInteger(field) && field >= rule[0] && field <= Number(rule[1])
      }
      return rule.some(name => name === field)
    }))
}

const uint = (n: number) => Number.isInteger(n) && n >= 0 && n <= 2147483647
const bins = (size: number): number[] => Array(size).fill(0)

// Input is one day's snapshot of P46.09 objects. Never return partial totals for an invalid usage snapshot.
export function foldDay(day: number, rows: Iterable<readonly [string, string]>): Episode[] | null {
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
    const { titleVersion, events } = batch
    if (Object.keys(batch).length !== 6 || !uint(batch.appVersion) || !uint(titleVersion) ||
        !languages.includes(batch.language) || !Array.isArray(events) || !events.every(validEvent) ||
        events[0]?.kind !== "began" || events.at(-1).kind !== "ended") return null

    const { title, episode } = events[0]
    const group = JSON.stringify([title, titleVersion, episode])
    const totals: Episode = groups.get(group) ?? {
      day, title, titleVersion, episode, lengths: bins(8), questions: {}, decisions: {}
    }
    const answered = new Set<number>()
    const comfort = new Set<string>()
    for (let i = 1; i < events.length; i++) {
      const e = events[i]
      if (e.title !== title || e.episode !== episode) return null
      const n = e.ordinal
      switch (e.kind) {
        case "answered": {
          if (comfort.size || answered.has(n)) return null
          answered.add(n)
          const q = totals.questions[n] ??= { answered: 0, misses: bins(4), hintSteps: bins(16), usedOptions: 0 }
          q.answered++
          q.misses[e.missBucket]++
          q.hintSteps[e.hintSteps]++
          if (e.usedOptions) q.usedOptions++
          break
        }
        case "decision": {
          if (events[i - 1].kind !== "answered" || events[i - 1].ordinal !== n) return null
          const counts: Record<number, number> = totals.decisions[n] ??= {}
          counts[e.option] = (counts[e.option] ?? 0) + 1
          break
        }
        case "comfort":
          if (comfort.has(e.setting)) return null
          comfort.add(e.setting)
          break
        case "ended":
          if (i !== events.length - 1) return null
          totals.lengths[e.lengthBucket]++
          break
        default:
          return null
      }
    }
    groups.set(group, totals)
  }
  return [...groups.keys()].sort().map(key => groups.get(key)!)
}

// An independent source must establish distinctness for the exact snapshot and supply the full option range.
type Attest = (cell: Cell & { ordinal: number }) => { distinctAtLeast: number, optionCount: number } | undefined

export function choiceDocument(totals: Episode, attest?: Attest) {
  const { day, title, titleVersion, episode } = totals
  const decisions: Record<number, number[]> = {}
  for (const [key, counts] of Object.entries(totals.decisions)) {
    const ordinal = Number(key)
    const votes = Object.values(counts).reduce((a, b) => a + b, 0)
    if (votes < 50) continue
    const proof = attest?.({ day, title, titleVersion, episode, ordinal })
    // Even an eligible population cannot justify player shares if repeat votes might skew the split.
    if (!proof || proof.distinctAtLeast !== votes || !Number.isInteger(proof.optionCount) ||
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
