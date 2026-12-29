# S03 · asks in full (the short form stands in s03.md)


## S02 · `Problem.kt`: four names
`STORY_WATCHER_QUOTE`, `STORY_WATCH_UNFAIR`, `BIND_WATCH`, `BIND_CHANNEL`.
Until they are there my checks raise STORY_RULE_FAILED and BIND_INVALID from one place: `script/compiler/.../check/WatchCodes.kt`, four lines.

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

