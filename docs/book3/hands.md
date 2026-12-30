# A hand for your tool

The walk of Phase 66 plays every road of an episode on the real screens and compares the story with the engine after each answer. It can use a tool only when somebody has
brought a hand for it. You bring yours with the tool; without it the walk stops at your question and says `Nobody has brought a hand for "<kind>"`.

1. Write `app/src/test/kotlin/studio/app/walk/hands/<Tool>Hand.kt`, an `internal object` that is a `Hand`:
   - `answers`: the kinds of question it can answer, the names from `ToolKinds`.
   - `play(glass, asked)`: `glass.openTool(asked)` first, then what a finger does, then the button that hands it in.
2. Add it to the list in `Hands.standard`, one word.
3. Run `tools/book3/walk.sh <title> [episode] --film` (`docs/book3/walk.md`). Every stop leaves a picture in `app/build/walk/<walk>/`, and `app/build/walk/page.html` shows them in order; `lost.png` is the glass at which it stopped,
   and `lost.txt` lists what a finger could have touched there.

A test of your own is a `WalkCase`:

```kotlin
@Config(application = MyWalkTest.App::class)
internal class MyWalkTest : WalkCase() {
    @Test fun `my fixture on its best road`() = stage { it.play(it.season(), atStop = listOf(WalkSave(it.player))) }
    internal class App : WalkApp(TitleId("p99"))
}
```

`stage(HeldPhone("night", night = true))` holds the phone in another way. `it.title.evening(3, Road.WrongFirst)` is one evening after the best ones before it. What can happen at
each stop: `WalkSave` (the disc holds the same evening), `Interrupted` (a new process, a turned phone, the night), `StopFinding` (names, sizes, cut words), `Curious` (looks around first).

What a hand may use
- `asked.targets`: the things the road answers with. `asked.name`: what the list calls that answer. `asked.words.text(key)`: the word on a button. `asked.goTo(thread)`: opens a chat.
- `glass.shown`: what can be seen now, from top to bottom, with its words, its place and what a finger `Can` do with it. What is disabled or covered has an empty `can`.
- `openTool(asked)` opens the tool, `openList(asked)` brings a folded board back with the list of all he holds, `showWhereItStands` marks a line of a paper, a row of a log or a detail
  of a picture where it lies. `asked.open("files")` opens an app.
- `await("what", find)` waits until a thing is there and stands still. `find("what", match)` scrolls the lists for it. `button(name)` is the button that says exactly that.
- `press`, `hold`, `type`, `drag`, `act(it, name)` for a named action, `back`, `pause`.

What it may not
- Read the state of the story to find its way, or call anything but the glass. If a hand cannot do it, a player cannot either: then the tool is wrong and not the hand. The first
  walk found two such places in one hour: a clock with nothing to point at, and a search that wanted a word and had no way to hand it in.
- Know a title: no name, no number, no sentence of a story.

Model: `UnlockHand.kt`, twenty lines, a code pressed key by key.
