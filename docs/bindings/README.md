# Story tables: one type, one line

Book 1's blocks are explained in `../bindings.md`. Every newer kind of data is a **story table**. A page here is named after its table
and explains its keys to the writer in the same form, one row `| \`table\` | \`key\` | what it means |` for each key, blocks inside a
row as `table.key`. A test fails when a key has no row.

## For the crew that adds one

1. **The type**, in `:script:model`, package `studio.script.model.story`, one file per phase. It is the only schema there is: names, defaults
   and what is required come from it, and rules about one row stand in its `init`.

   ```kotlin
   @Serializable
   public data class WallRow(
       val id: String,                              // two rows with one id are a fault
       val at: StoryLine,                           // typed as words of the script, arrives as (episode, op)
       val feeds: List<AssetId>,
       val seconds: Int = 150,
       @property:WriterOnly val why: String = "",   // read by the checks, never packed
   ) {
       init { require(feeds.size in FEEDS) { "A wall takes two to six feeds" } }
   }
   public val Walls: EpisodeTable<WallRow> = EpisodeTable("wall", WallRow.serializer())
   ```
2. **One line** in `script/compiler/.../bind/StoryTables.kt` under the number of your phase, and the page here.
3. **Read it back** with `Walls.rows(..)`, once when the episode loads. A row an older build cannot read is left out, never thrown.

`TableUse.RULE` (the default) is packed and protects saved games; `PICTURE` is packed outside that hash; `WRITER` stays in the compiler, for
data that is only checked, or that you turn into something else first. A whole file of the title, `book/<name>.toml`, is a `TitleTable`.

## What is checked for you, each fault at its own line

Unknown keys with the nearest right one, missing keys, wrong kinds of value; every `PinId`, `FlagId`, `FlagExpr`, `MeterId`, `ThreadId`,
`ContactId` and `AppId` against what the title declares; a `StoryLine` against the script; a second row with the same `id`.

## What the writer types

| For | He types |
|---|---|
| a line of the script | `'message(anna, 14.05, "Where")'`, `"pin(P07)"`, `'event("Call")'`, or the first words of a question |
| a moment | `"28 Feb 2028, 23.49"` |
| a time of day | `"23.49"` |
| a condition | `"KEPT-LEFT"`, as in the script |
