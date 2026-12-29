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

## S01 · `ClockBinding.file` and `ClockArtifact.contains` (P61.14): a register that goes over midnight
Every row gets the date of the file, so `time(23:00,00:00)` on a book with the rows 22:00, 23:00, 00:00, 01:00 is refused ("Check the clock artifact, its rows and time span"). PaperLines (P61.07) and the engine (GapAnswer.kt) both read: an hour that goes backwards is the next day. The same three lines here, in `file`:
```kotlin
var last = StoryInstant(entry.details.date, StoryClock(0))
val times = doc.block.children("rows").map { row ->
    val time = StoryClock.parse(row["time"].orEmpty()).getOrNull() ?: return null
    last = StoryInstant(last.date, time).let { if (it < last) it + DAY else it }
    last
}
```
A label over more than a day: two lines under each other are always less than a day apart, so in `contains`, before `if (last - first >= DAY)`:
`if (timestamps.zipWithNext().any { (a, b) -> a.clock == target.from && b.clock == target.to }) return true`
On such a label two stretches that share half of their hours are ONE answer for the machine (`Target.Time` has no date: 09:00-21:00 and 08:00-20:00 the next day). Worth BIND_TARGET_SHARED.

## S06 · Files app: the night book, and any two lines can be marked

`form = "book"` on a `[[log]]` is a register that a person kept by hand (P61.20, `log/NightBook.kt`, new, touches nothing of yours). It needs one line in `EpisodeFiles.reading`, at `logScreen(file.id, rows, headers, answers = answers)`:

```kotlin
if (pack.isBook(content)) nightBook(file.id, rows, headers, answers) else logScreen(file.id, rows, headers, answers = answers)
```

In the printed form 01:00 to 03:00 counts as the right answer 01:00 to 02:00, because `Target.Time.overlaps` is content with half, and 23:00 to 00:00 becomes 00:00 to 23:00 (`LogViewer.gap` sorts its two ends). `Ledgers.name(owner, frame, stretch, miss)` (P61.14) refuses what is not a pair of neighbours; `Ledgers.gaps(owner, frame)` says which pairs there are. For a question that is not about a register `gaps` is null and the old way stays.

## S01 · `BindingKeys`: one word for the night book

`"log" to setOf("id", "rows", "columns", "form")`, and only `"book"` is a value of it.

## S01 · `:script:cli`: a verb for the writer's ledger page (P61.22)
`LedgerReport.of(source, season): Outcome<String>` is there and has no caller, since `Commands.kt` is yours. As `missing` does it:

```kotlin
"ledger" -> ledger(source)

private fun ledger(source: TitleSource): List<Problem> {
    val directory = Files.createDirectories(reports(source))
    return source.manifest.seasons.map { checkSeason(source, it) }.flatMap { season ->
        val page = LedgerReport.of(source, season)
        page.getOrNull()?.ifEmpty { null }?.let { Files.writeString(directory.resolve("ledger-${season.tree.season.id.value}.md"), it) }
        page.problemsOrEmpty()
    }
}
```
The page is private text. It belongs under `build/reports/titles`, never beside a pack, and `PrivateLines` should know the name `ledger-*.md`.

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

## S01 · read, please: `Binder.kt`, 8 lines (P61.18, decision 83)
A question may now name a register of an earlier episode as its `artifact`. `Binder.apply` hands the `[[log]]` blocks of the episodes before to `ClockBinding`, nothing else changes.
Before: BIND_TARGET_NOT_IN_ARTIFACT, "Check the clock artifact, its rows and time span". Whether the later pack has the rows is checked by `EarlierPapers.check` (ours):
a register that no `[[paper]]` of `book/ledger.toml` names is still refused, with a sentence that says so. Of 105 files in `build/titles` two changed, p61's `e03.pack` and its `index.json`.

## S02, S06 and S12 · the paper of last week (P61.18)
Corrected: we wrote here that such a file "opens empty". That is only so with `visibleFrom = "always"`. Every other file is GONE from the directory of the next episode.
Measured in p61, four seasons played: `bag-31` is there in e2 and never in e3. `FileTimeline` starts anew in every episode, and `RevealedFiles` opens an anchored file only on a step of its own episode.
- Done by us: a register that the ledger names stands in every later pack of its season as `log.<season>.<episode>.<id>`; `FileContent.Log.recordIn(header)` in `:script:model` gives the key for any pack.
  `Ledgers.page` and `Ledgers.gaps` use it. A later season has nothing: the makers see one season at a time.
- S02, `RevealedFiles.kt`: what he had in his hands at the end of an episode he still has in the next. With the lead and the CTO.
- S06, two lines, NOT COMPILED. `LogTable.of` in `log/LogViewer.kt`: `return read(pack.direction[source.recordIn(pack.header)])` instead of its last two lines.
  `isBook` in `log/NightBook.kt`: `direction[register.recordIn(header)]` instead of `direction["log.${register.id}"]`.
- S12, NOT COMPILED. `EpisodePack.log` in `surfaces/clock/ClockArtifact.kt`: `val record = direction[content.recordIn(header)]?.takeIf { it["id"].text() == content.id } ?: return null`.
  `ClockPlugin.kt` closes the page for another episode by itself (`pack.takeIf { ... origin ... }`), so that line has to let a register through too.

## S06 and S12 · a register that is also a label (P61.18)
A stranger signs a label with a scrawl: `Ledgers.page(frame, file)` gives his cell no words, only a number. The Files app (`LogTable.of`) and the clock sheet (`ClockArtifact.log`) print the same rows
from the pack, so there the name stands in print: p61, `bag-31`, "Lund". Please take the cells from `Ledgers.page` where a session is at hand, and print `P61Words.PAPER_UNREAD` with the number of the hand for
a cell without words. A search over registers should read the same cells. Only for files that hang on a thing (`Ledgers.label` finds them).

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
