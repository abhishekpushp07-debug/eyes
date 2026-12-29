# A hand for your tool

The walk of Phase 66 plays every road of an episode on the real screens and compares the story with the engine after each answer. It can use a tool only when somebody has
brought a hand for it. You bring yours with the tool; without it the walk stops at your question and says `Nobody has brought a hand for "<kind>"`.

1. Write `app/src/test/kotlin/studio/app/walk/hands/<Tool>Hand.kt`, an `internal object` that is a `Hand`:
   - `answers`: the kinds of question it can answer, the names from `ToolKinds`.
   - `play(glass, asked)`: `glass.openTool(asked)` first, then what a finger does, then the button that hands it in.
2. Add it to the list in `Hands.standard`, one word.
3. Run `bash tools/book3/g.sh :app:testDebugUnitTest --tests '*WalkTest*'`, for another title with `-Dstudio.walk=<title>`. With `STUDIO_WALK=all` in the environment every stop
   leaves a picture in `app/build/walk`; `lost.png` is the glass at which it stopped.

What a hand may use
- `asked.targets`: the things the road answers with. `asked.name`: what the list calls that answer. `asked.words.text(key)`: the word on a button. `asked.goTo(thread)`: opens a chat.
- `glass.shown`: what can be seen now, from top to bottom, with its words, its place and what a finger `Can` do with it. What is disabled or covered has an empty `can`.
- `await("what", find)` waits until a thing is there and stands still. `find("what", match)` scrolls the lists for it. `button(name)` is the button that says exactly that.
- `press`, `hold`, `type`, `drag`, `act(it, name)` for a named action, `back`, `pause`.

What it may not
- Read the state of the story to find its way, or call anything but the glass. If a hand cannot do it, a player cannot either: then the tool is wrong and not the hand. The first
  walk found two such places in one hour: a clock with nothing to point at, and a search that wanted a word and had no way to hand it in.
- Know a title: no name, no number, no sentence of a story.

Model: `UnlockHand.kt`, twenty lines, a code pressed key by key.
