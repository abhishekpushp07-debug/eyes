# S03 · asks in full (the short form stands in s03.md)


## S01 · the hook for a table that is written once for a season and stored per episode
Our file is `book/watch.toml`, one for the title. One row spans several episodes, and `over = "app:chat"` needs the threads of the whole season.
So a hook that sees one episode at a time is not enough. What fits (names are yours):

    internal fun interface SeasonTable {
        /** After every episode of the season is lowered, before the hashes. Key: episode number. */
        fun lower(source: TitleSource, season: SeasonTree, episodes: List<LoweredEpisode>): Outcome<Map<Int, TableData>>
    }
    internal class TableData(
        val tables: Map<String, JsonObject>,      // into EpisodePack.tables, here "watch"
        val direction: Map<String, JsonObject>,   // merged into EpisodePack.direction, here "watch.<id>" and "choice.<pc>"
    )

1. An episode that is not in the answer keeps its pack byte for byte; the hashes are taken once, after the merge.
2. `LoweredEpisode.sources` (OpSourceMap) must be there: an anchor becomes the first op whose ref is the anchor's line.
3. `direction` must be able to ADD keys to an existing `choice.<pc>` (we write `words` and `ways` into it).
4. The same for a check: `fun interface SeasonCheck { fun check(source: TitleSource, season: SeasonTree, episodes: List<LoweredEpisode>): List<Problem> }`,
   run once per season after lowering, in `checkBoundSeason`, so that `Compiler`, `:script:cli` and the release all see it.
   A warning of ours becomes an error in a release: does the hook get `CompileOptions.release`, or do you raise severities centrally?

## S01 · `book/*.toml`
- `TitleWalker` lets `book/<name>.toml` through; `TitleSource.book("watch"): Outcome<TomlSource?>`, lazy like `fileManifest`, null when the file is not there.
- `TomlSource.read(path)` names the file by `path.fileName`. For these files please `book/watch.toml` in the `SourceRef`: a title may also have `seasons/.../watch.toml` one day.
- My reader is `WatchReader(source: TomlSource, file: String).read(cast, seasonTree...)`: it takes your TomlSource as it is.

## S01 · `BindingFile` and `TargetBinding`
- Block `stage`: key `quotes` (string, a message anchor, `e2 · message(...)` for another episode allowed). P53.06 reads it from
  `Overrides.stage[ref].block["quotes"]`; it must not travel into `direction["stage.<pc>"]` (it is the writer's note, not the player's).
- `TargetBinding.reference`: head `contact(<id>)` -> `Target.Contact(ContactId)`, the id must be in the cast (S02's type).


## S02 · SessionStoryIndex: the exact shape Phase 53 can be wired to
Windows are borders in *time*, not in op numbers: a border inside a branch that was not taken must not count, and an optional answer that comes
late belongs to the moment it was given, not to the op of its question. So `pcOf(seq)` alone is not enough. Please keep, one fold, rebuilt by replay:
1. `playedAt(pc: Int): Int?` · the seq of the first item that came with op `pc` or after it; null while the op was not played (also: a branch not taken).
   Fold: for every pc of `Step.visited`, in order: last item so far + 1 (its own item has exactly that seq). Lines of an answer come before the step's main ops.
2. `setAt(flag: FlagId): Int?` · the last item before the flag was set (`Emit.FlagSet` carries no seq: it is the seq of the last `ItemAdded` before it);
   0 when carried in; null when not set.
3. `pills(kind: String): List<Item.Pill>` · every pill of one kind in order of seq. We read `watch.opened`, `watch.closed`, `watch.seen`, `contact.gone`,
   `presence.gone`; 52 (`phone.handover`), 61 (`fact.learned`) and 67 will want the same, and nobody then has to walk 20,000 items per frame.
4. Reachable from the frame alone: `SessionState.view.story` (a field of `RevealedWorld` beside `pack`), because `Watch` takes a `SessionState` only.
   All answers may be ahead of the reveal; readers cut at `view.revealed` themselves (I do).
(`pcOf(seq)` and question/option of an answer's item: 61 wants them, 53 does not.)

## S02 · EpisodePack.tables: a typed read that is decoded once
`Watch` is called on every recomposition. Decoding a JsonObject each time is out of the question, and a cache per crew is five caches. Please:
`public fun <T : Any> EpisodePack.table(name: String, form: KSerializer<T>): T?`, memoized inside the pack instance (a private transient map; not in equality, not encoded).

## S02 · `ui/phone/.../shell/SurfaceDrawing.kt`: one statement (P53.20)
In `InstalledSurfaces.dialog`, before the last two lines. A request with the words of the app is drawn by `AskedPermission.kt` (ours);
every other dialog stays as it is. Nothing else in your file was touched. If you move `dialog`, take the statement with you:

    interaction.permission(permission, name)?.let { asked ->
        return askedPermission(asked, choose) { installedAppIcon(mount.host, app?.icon, fallback, Studio.colors.accent) }
    }

## S02 · `apps/chat/.../MessengerScreen.kt`: two frames and one move (P53.19, P53.21)
No owner in section 5, but P52.19 works there. `watcherPages(host) { ... }` stands around the conversation, `devicesEntry(host) { ... }`
around the list. With them the file had 301 lines, so `messengerListHeader` stands in `list/ListHeader.kt` now, word for word, plus `listMenu()`.

## S02 · `ui/phone/.../shell/InstalledQuestion.kt`: three lines (P53.15, P53.16)
No owner in section 5, but it stands beside your files. A question with `tool = "channel"` that was asked in a conversation lies in its composer, so there
the phone shows neither the bar nor the introduction. Elsewhere the bar stays. Outside a conversation the sheet comes by itself. The rules are in
`ChannelQuestion.kt` (ours): `inComposer`, `toIntroduce`, `ownToolName`. Every other tool behaves as before.
`tool = "devices"` is the second kind that explains itself: its page comes by itself, once, and the bar leads back to it.

## S01 and S06 · the paper of last week is empty (found by P61.18, checked in the code)
The rows of a register lie only in the pack of its own episode (`direction["log.<id>"]`, `LogTable.of`: "One of an earlier episode has no rows here"). In the next episode the file still stands in his directory, but it opens empty, and the label is gone from the bag although he still has the bag. The player reads that as "they have wiped it".
Proposal: lowering also copies every register that is visible in a later episode into that episode, under a name that says where it comes from: `log.<season>.<episode>.<id>`. `LogTable.of`, `GapAnswer.kt` and `Ledgers.page` then ask by the file's origin, one line each. Until then ours refuse another episode on purpose, so nothing false is shown.

## S01 · a hint when a question about a device stays on a card (P53.23)
A question of which an option shuts a `[[device]]` or a window on the player's own account should have `present = "tool"` and `tool = "devices"`.
Without them it stands on a card, which works, but the page of devices with its buttons is then never used. A warning in the binding step would
say so. The rule for "can be answered there" is `Watch.answeredByDevices` in the engine; `docs/bindings/watch.md` has it in words.

## S01 · a row without a minute after a conditional block has a minute that is too early (found in the whole phone, P53.23)
`* The laptop is awake.` stood after a block with 00:02 and 00:03 and got 23:20, the minute of the last line outside the block. The chat then shows
"Yesterday" between 00:03 and 00:05. Proposal: without a minute of its own a row takes the latest minute of any branch before it. The fixture has a minute now.

## Worker A, `WatchCodes.kt` · a `watch.seen` row without words (found in the whole phone, P53.23)
When the pattern has no group `text`, the row in the chat is an empty button. A warning at the `[[eventPatterns]]` entry would have found it before the phone did.

## S01 · `Emitter.prepare`: a warning that is an error in a release (P53.08)
`STORY_WATCH_UNFAIR` is a warning while the season is written and an error in a release. `SeasonInput` does not know the mode, so the place is where the emitter collects, before `problems.none { it.severity == ERROR }`:

```kotlin
if (options.release) problems.replaceAll { if (it.code in shipped) it.copy(severity = Severity.ERROR) else it }

private val shipped = setOf(ProblemCode.STORY_WATCH_UNFAIR)
```

## S01 · read, please: three small pieces of ours in your files (decision 83)
- `ClockBinding.file`: a register is read downwards, a time that goes back belongs to the next day. On a page longer than a day two lines under each other are a
  stretch, two far ones are not. An info page keeps the old rule. `ClockBindingTest`: 2 new tests, red before.
- `DocBinding`: `form = "book"` on a `[[log]]`, any other word is refused with a sentence. `DocBindingTest`: 1 new test, red before.
- `:script:cli`: `studioc ledger <title>` writes `build/reports/titles/<title>/ledger-<season>.md` (`LedgerCommand.kt`, one line each in `Args`, `Commands`, `Main`). On your
  branch `Args` has another shape; the only line that counts there is `"ledger"` in the set of commands. `PrivateLines` needs nothing: no line of the page can stand in a pack.

## S14 · could he have seen the paper he quotes? (HOLES G58, G59; P71.12)
Built (b8cd7c0a5): one internal function in `script/compiler`, package `check`, on `Readable` (`WatchBooks.readable(input)` gives it once a season):
`fun signed(ask: SourceRef, person: ContactId, by: SourceRef): Reach`: was he there, or did he read along, when the question at `ask` was answered for good, before `by` is played?
You pass the line of `[[statement]] at`, the speaker of the quoting line, and that line. `Yes` is silent, `No` and `Unless(flags)` are a **warning** with the road, never an error.
A road on which the player did not sign is left out, because your own check speaks there already. A scene that names nobody counts as "anybody can have been there".
What the ledger cannot know is who was shown the paper later. The writer needs one word for it. Our proposal, the name is yours: an optional `through = 'e2 message(rask, "I gave it
to Kit")'` in the row of the quote. With it you call `reaches(through, speaker, at)`, which exists, and `signed` is not asked. Whether the sentence stood on the page stays with you.
Every answer that settles the question counts as signing, because your `signed()` makes a paper of each. If "I don't sign" stands as an option on the same question, tell us.
