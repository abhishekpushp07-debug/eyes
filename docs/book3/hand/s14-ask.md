# What S14 needs from others, exactly

Answered and taken into our branch, thank you: S02 `ClauseTarget`, `SetOf`, `tables`, `ToolKinds`, replay code -12, `writing` in save 3.

## S02 · 1. Every answer, with its place (changed 05:55, before you built it)

A record and a signed paper need every answer in order, where it happened and when; the last one alone is not enough when a question may be
answered again. Internal, in `Attempt`:

```kotlin
val answers: PersistentList<Answered> = persistentListOf()
internal class Answered(val option: Int, val item: Target?, val seq: Int, val clock: StoryInstant?)   // world.nextSeq and world.clock when it was given
```

Set at the one place every answer passes, `Execution.answer` (`ResolveCommit.kt`), and in the timeout. `item` is the selection that matched, from
`submit`, for the kinds in `ToolKinds.argued` and for `ClauseTarget`; else `null`. `World` is never saved, so this costs no format; leave it out of
`WorldHash`. The tag -13 for the target that was used stays as you planned it.

## S02 · 2. A composed reply is sent as he composed it

The first line of the option's outcome is the player's own bubble with the writer's example text. When the answer was a `ClauseTarget` for a statement
of kind `REPLY`, that one bubble carries the composed text instead, so chat, search, quotes and history have the right words without knowing why.
In `Execution.bubble`: `composed(op) ?: op.body`. `internal fun Execution.composed(op: Op.Say): Body.Text?` is ours
(`engine/vm/ComposedReply.kt`, it reads `world.cursor.frame` and `answers`); you add the one call, or tell us to.

## S02 · 2b. The same mistake twice

`pick` refuses an option that was tried. A page can be pushed back twice for one reason, with other words on it: today the second signature does
nothing at all. For a `ClauseTarget` the answer is the first fitting option that was not used yet, else the last fitting one again, so a writer can let
the officer say something else the second time and give up the third. In `submit`: `val option = if (selected is ClauseTarget)
def.composedOption(selected, tried) else ..`, and this road passes `pick`'s "already used". `composedOption` is ours (`engine/vm/ComposedReply.kt`).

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
