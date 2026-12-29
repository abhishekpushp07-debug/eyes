# What S14 needs from others, exactly

## S02 · 1. `Target.Clauses` (new file `script/model/.../ir/ClauseTarget.kt`)

A composed text is its clause ids in the order they were written. `~id` is a line written and then struck out: it stays on the
paper, so it is part of the answer. A declaration carries one valid example in `picked`, so it matches itself; the compiler (ours)
computes the example and refuses an option that nothing can reach.

```kotlin
@Serializable @SerialName("clauses") @ConsistentCopyVisibility
public data class Clauses private constructor(                     // the frozen-list pattern of Sequence
    val picked: List<String>,
    @EncodeDefault(NEVER) val needs: List<List<String>> = emptyList(),  // of every group at least one is picked
    @EncodeDefault(NEVER) val bars: List<String> = emptyList(),         // none of these is picked
    @EncodeDefault(NEVER) val least: Int = 0,
    @EncodeDefault(NEVER) val most: Int? = null,                        // struck lines do not count
) : Target
```

Match, in `Targets.kt`: `is Clauses -> submitted is Clauses && accepts(submitted)`; `accepts` = every group of `needs` meets
`submitted.picked`, no `bars` in it, and the number of its ids without `~` lies in `least..(most ?: MAX)`. The submitted one has no rules.
`hasText()` stays `false` for it: the session journal must keep the Submit as it is, never turn it into a `Choose`.

## S02 · 2. Every answer, with its place (changed 05:55, before you built it)

A record and a signed paper need every answer in order, where it happened and when; the last one alone is not enough when a question may be
answered again. Internal, in `Attempt`:

```kotlin
val answers: PersistentList<Answered> = persistentListOf()
internal class Answered(val option: Int, val item: Target?, val seq: Int, val clock: StoryInstant?)   // world.nextSeq and world.clock when it was given
```

Set at the one place every answer passes, `Execution.answer` (`ResolveCommit.kt`), and in the timeout. `item` is the selection that matched, from
`submit`, for the kinds in `ToolKinds.argued` and for `Clauses`; else `null`. `World` is never saved, so this costs no format; leave it out of
`WorldHash`.

## S02 · 2b. A composed reply is sent as he composed it

The first line of the option's outcome is the player's own bubble with the writer's example text. When the answer was `Clauses` for a statement of
kind `REPLY`, that one bubble carries the composed text instead, so chat, search, quotes and history have the right words without knowing why.
In `Execution.bubble`: `val body = composed(op) ?: op.body`. `internal fun Execution.composed(op: Op.Say): Body.Text?` is ours
(`engine/vm/ComposedReply.kt`, it reads `world.cursor.frame` and `answers`); you add the one call, or tell us to.

## S02 · 3. A finished episode keeps it too

`ReplayCodes` keeps only the option of a `Submit`, so a statement would lose its words at the end of the episode. Two tags, written only for
those two cases, so every old journal keeps its bytes:

- `ANSWER = -12`: `interaction, flat target index` (the numbering of `Target.Pick`), when the option of an argued tool has more than one target.
- `COMPOSED = -13`: `interaction, n, position...`, a position is `2 * index` in the clause table, `+ 1` when struck. Read back with
  `Clauses.read(pack.tables)`: the entry whose `ask` is this interaction (`script/model/.../story/Clauses.kt`, already on `book3/s14`).

## S02 · 4. Smaller things

- `SetOf`: members match by their own rule (a declared message fragment meets the whole visible bubble), one to one. Proof chains stand on it.
- `ToolKinds`: `argued` + `roaming` + `counted`: `exhibit`, `chain`. No list by default and not counted: `statement`, `words`. `objection` and
  `plea` have plain options and need nothing.
- `VisibleToolOptions` and `permitsAnswer`: one line for `exhibit`, `chain` (as `cross`), one for `statement`, `words`. We hand in
  `internal fun TitleSession.visibleClauses(frame, input): Boolean` and you call it.
- `ViewState.Player`, optional, for save 3: `writing: Writing? = null` with `Writing(ask: Int, picked: List<Int>)`: a half-written statement is still
  there after the phone killed the app.
- `History`: `suspend fun papers(key, season)` beside `pages(key, season)`; `Transcript` gets `papers: List<WrittenPaper>` from
  `signedPapers(pack, world)`, which is ours. We send the function when it exists.
- A paper written by play in the directory: `FileContent.Written(id: String)`, visible from the moment it is signed, its lines answered by
  `filePage` through the same function. We send the patch when P71 gets there.

## S01

- Rows for two episode tables, `clauses` and `sittings`; our files `bind/ClauseBinding.kt` and `bind/SittingBinding.kt`.
- Heads: `clauses(needs(a, b), bars(c), least(1), most(3))`, `set(a, b)` for `SetOf`. Give us the hook, the parsing of `clauses` can be ours.
- `MoveSource`: ours enumerates every composition of a statement and every exhibit held.

## S10

- An objection is a question with `deadline` seconds and a waiting world. We draw your countdown as the witness drawing breath, never as numbers.
  Give us the running state for one question (`total`, `remaining`, paused, policy) and `letItPass`.

## S11

- `P70Wiring.kt` and `P71Wiring.kt`; lexicon files for `p70.*` and `p71.*`; `API` whenever we say JOIN.
