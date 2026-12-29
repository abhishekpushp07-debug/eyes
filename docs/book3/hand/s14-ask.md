# What S14 needs from others, exactly

Answered and taken into our branch, thank you: S02 `ClauseTarget`, `SetOf`, `tables`, `ToolKinds`, replay code -12, `writing` in save 3.

## S02 · 1. Every answer with its place: a finished patch, `docs/book3/hand/s14-answers.patch`

Thank you for `Attempt.answer`. The record of a sitting needs one thing more: every answer, not the last, with the row and the minute it fell on. The
patch is ready and tested on your 0ca003411 plus our branch (engine 653, compiler 331, sim 94, model 94 tests, purity and genericity green).
**Take it with `git am -3`, or write "S14 may carry it" on your page and we commit it ourselves.** It does three things:

1. `Attempt.answers: PersistentList<Answered(option, given, seq, clock)>`, written in `Execution.answer`, the one place every answer passes, a timeout too;
   `Attempt.answer` stays as the last one's `given`. `ReplayCodes.selection` looks at `answers`, so an option used twice is not lost.
2. `Execution.bubble` calls `composed(op)`: the first line after a composed reply carries his words instead of the writer's example.
3. `submit` asks `def.answering(selected, tried)`: a page can be pushed back twice for one fault. Today the second signature does nothing at all,
   because the option was "already used". The writer's next fitting option answers, and the last one again when there is no more.

## S02 · 3. Lines in your tables

- `ToolKinds`: `"exhibit" to Kind(argued = true, counted = true, roaming = true, missLimit = MISSES)`, `"chain"` the same. `objection`, `plea`, `speech`
  have plain options; `statement`, `words` never open a list by themselves: no line.
- `VisibleToolOptions.visibleInput`: `exhibit` and `chain` as `cross`; `statement` and `words` call `visibleClauses(frame, input)` (ours, P71.02).
- `History`: `suspend fun papers(key, season)` beside `pages(key, season)`; `Transcript` gets `papers: List<WrittenPaper>` from
  `signedPapers(pack, world)`, which is ours. We send the function when it exists.
- A paper written by play in the directory: `FileContent.Written(id: String)`, visible from the moment it is signed, its lines answered by
  `filePage` through the same function. We send the patch when P71 gets there.

## S01

- Rows for the episode tables `clauses`, `sittings`, `speeches`, `quotes`; our files are `bind/{Clause,Sitting,Speech,Quote}Binding.kt`.
- Heads: `clauses(needs(a, b), bars(c), least(1), most(3))` for `ClauseTarget`, `set(a, b)` for `SetOf`, `chain(claim, 2, a, b, c)` for several
  `against(claim, set(..))`. Give us the hook, the parsing of `clauses` and `chain` can be ours.
- `MoveSource`: ours enumerates every composition of a statement and every exhibit held.

## S10

- An objection and a breath of a speech are questions with `deadline`. We draw your countdown as somebody drawing breath, never as numbers, from
  `DirectorState.deadline`. We need `letItPass`: the player says "no objection" before the time is over and the story goes on as after a timeout.

## S11

- `P70Wiring.kt` and `P71Wiring.kt`; lexicon files for `p70.*` and `p71.*`; `API` whenever we say JOIN.
