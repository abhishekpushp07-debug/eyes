# Story tables: one type, one line

Book 1's blocks are explained in `../bindings.md`. Every newer kind of data is a **story table**. A page here is named after its table
and explains its keys to the writer in the same form, one row `| \`table\` | \`key\` | what it means |` for each key, blocks inside a
row as `table.key`. A test fails when a key has no row.

## For the crew that adds one

1. **The type**, in `:script:model`, package `studio.script.model.story`, one file per phase. It is the only schema there is: names, defaults
   and what is required come from it, the names of its fields are the blocks the writer types, and rules inside a row stand in its `init`.

   ```kotlin
   @Serializable
   public data class WallTable(val wall: List<Wall> = emptyList())   // [[wall]] in eNN.bind.toml

   @Serializable
   public data class Wall(
       val id: String,                              // two rows with one id are a fault
       val at: StoryLine,                           // typed as words of the script, arrives as (season, episode, op)
       val proof: Target,                           // typed as in a question's options: 'hotspot(yard, gate)'
       @property:Shows("image") val feeds: List<AssetId>,   // missing: a placeholder in debug, no release
       val seconds: Int = 150,
       @property:WriterOnly val why: String = "",   // read by the checks, never packed
   ) {
       init { require(feeds.size in FEEDS) { "A wall takes two to six feeds" } }
   }
   public val Walls: StoryTable<WallTable> = StoryTable("walls", WallTable.serializer())
   ```
   A type with ids of its own file starts with `@file:UseSerializers(AssetIdSerializer::class)`, as the types beside it do.
2. **One line** in `script/compiler/.../bind/StoryTables.kt` under the number of your phase, `WriterTable(Walls)`: in the first list for blocks of
   an episode's binding file, in the second for a file of the whole title, `book/walls.toml`. And the page here.
   A file of the whole title that says anything about a later evening needs its `part`, or the first pack tells the end:
   `WriterTable(Walls, part = { all, episode -> all.until(episode.episode) })`, null for an episode that gets nothing. The title's pack then has none of it.
3. **Read it back** with `Walls.of(pack)` or `Walls.of(title)`, decoded once.
4. **Rules across rows and episodes** are a `SeasonCheck`, one line under your number in `check/SeasonCheck.kt`. It gets a `SeasonInput`: the
   script, every episode's instructions with their lines, `episode.tables.of(Walls)` and `books.of(Lanes)`; their `at("wall[2].id")` is the
   line to blame. It runs only when every episode and file could be read, so it never sees half a season.
5. **Tables nobody types** (who has read what, who was told) are a `TableMaker` in the same file: it gets the `SeasonInput` and writes
   `into.put(episode, Table, value)`. The checks run after it and read such a table with `Table.of(episode.pack)`. What the writer types for it is then a `WriterTable(Source, packed = false)`.

An `AssetId` says what it names with `@property:Shows("clip")` (or `image`, `place`, `bench`, `voice`, `model`; `Shows.PAPER` for an entry of
`files.toml`). The file then counts as used, gets its placeholder while it is missing, and stops a release.

A plain `String` says whether the player reads it: `@Words val name: String` for what stands on his screen, `@Words(false)` for a name
of yours, a code or a note. One day the story speaks a second language, and whoever collects its texts finds them by this mark.

A table is part of the hash that protects saved games. One that changes nothing but the picture is a `StoryTable(name, type, picture = true)`.

## What is checked for you, each fault at its own line

Unknown keys with the nearest right one, missing keys, wrong kinds of value; every `PinId`, `FlagId`, `FlagExpr`, `MeterId`, `ThreadId`,
`ContactId` and `AppId` against what the title declares; a `StoryLine` or a `Target` against the script; a second row with the same `id`.

## What the writer types

| For | He types |
|---|---|
| a line of the script | `'message(anna, 14.05, "Where")'`, `"pin(P07)"`, `'event("Call")'`, or the first words of a question |
| one of several phones | nothing: `anna` is her conversation on the phone the line stands on. `ravi-anna` names one phone, and is needed only where two could be meant |
| the same in `book/<name>.toml` | the episode in front, `"e2 pin(P07)"`; with several seasons `"s2 e1 pin(P07)"` |
| an answer | as in a question's options: `'message(anna, 14.05, "Where")'`, `"hotspot(yard, gate)"` |
| a moment | `"28 Feb 2028, 23.49"` |
| a point on his road (`Moment`) | a line of the script as above, or `"flag KEPT-LEFT"`: from when his choices make it hold |
| a time of day | `"23.49"` |
| a condition | `"KEPT-LEFT"`, as in the script |
