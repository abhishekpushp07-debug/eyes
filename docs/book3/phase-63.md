# Phase 63: The social app: posts, stories that burn down, reels, small print, a live room

**Goal.** People lie in public first. Give the story phone a place where they do it, with a look of our own, in which the *minute* and the
*small print* matter more than the picture, and in which a thing can be gone in the morning.

**The second.** You half looked at her story last night. This morning you go back for the watch on his wrist, and there is an empty ring.
If you kept it, you still hold it, and it stands nowhere else in the world.

**After this phase.** The phone has a feed, a page for every person, stories that burn down in story time, upright clips, comments with their
edits and deletions, and a live room. Anything on it can be kept as a pin, found by search and shown as a proof.

**Exit gate**
- A feed of 200 posts: projecting it costs under 4 ms on the JVM here (measured, median of 200 runs); scrolling at the chat's frame target on a
  mid-tier phone is `pending-device`
- A story is there one story minute before its end and gone at its end, in a virtual-time test, also when the end lies in the next episode
- One frame of a reel, kept as a pin, resolves a proof on the small title `p63`, played by the robot
- Nothing of a line that is not revealed yet reaches the feed, a count, a search, a badge or a spoken label (test on every prefix of the episode)
- A title without the tables plays the same lines as a plain feed; old packs and saves are unchanged byte for byte
- `docs/book3/social-look.md` shows, screen by screen, why this could not be mistaken for a real app; a second agent signs it
- Every screen at 360 dp and tall, dark and light, font 1.0 and 1.5, with a screen reader, without motion, sound and video

**Reads.** `CONTRACT.md` 3 to 6, `docs/laws.md`, `docs/design.md`, `docs/engine.md`, Book 2 P33.06 to P33.09, P48.03, P48.13, P48.16.

**Stands on.** `Op.Say`, `ThreadKind.APP`, `AppDef.kind`, `Item.Bubble`, `RevealedWorld`, `PlayerPin`, `HistoryItem`, `AppPlugin`, `ImageSlot`,
`SessionSearch`. From other crews: `EpisodePack.tables`, `SessionStoryIndex`, `Target.Post`, `Target.Comment` (S02), `EpisodeTable` (S01),
`VideoSlot`, `ClipPlayback`, `ClipRole.NEXT` (S04), the real-time span (S10), the module `:apps:social` (S11).

**Gives, frozen.** `Post`, `Story`, `Reel`, `Comment`, `Account`, `Tally`, `Watcher`, `SocialTable`, `StreamDef`, `StreamCue`, `StreamState`, `StreamPage`.

## Four decisions that carry the phase

1. **A post is a message.** It stands in a thread of kind `APP` whose host app has the kind `social`. The table says what a line *is*, never what
   it says. So reveal, search, pins, notices and level 0 work without a second road, and the writer writes a post like any line.
2. **The ring burns down.** A story's ring is a line around its card that shortens with the story time left, with the hours in words. When it is
   gone, the place stays for one story day as an empty ring: "Up until 08.10". The player learns the rule by losing something once.
   The compiler refuses a question that can only be answered with a story that is gone by then (P63.09), so a loss never ends the game.
3. **Time and small print first.** The feed hangs on a rail of minutes. Under a post stands one line of words, not a row of icons:
   "12 likes · 3 comments · edited 23.52". A comment that was taken down leaves its writer and its minute, and no words.
4. **What you kept is yours.** A kept thing stays with its words as they were when they were kept, after an edit, a deletion or an end.

**Who.** L lead, A, B, C workers. Ring: L is checked by A, A by B, B by C, C by L. Watcher: the one after the checker.

## P63.01 [U] :script:model: What stands in a feed, and a broadcast as data

Builder L. Files:
- `script/model/src/main/kotlin/studio/script/model/story/Social.kt`
- `script/model/src/main/kotlin/studio/script/model/StreamDef.kt`
- `script/model/src/test/kotlin/studio/script/model/story/SocialTableTest.kt`, `StreamsModelTest.kt`

Since S01's story tables a type is what the writer types, so the table `social` has the blocks `[[post]]`, `[[story]]`, `[[reel]]`, `[[comment]]` and
`[[account]]`, and the table `stream` has `[[stream]]`. A row holds the line it stands on as a `StoryLine` and no words. How many watch and what the
chat throws in is found by the compiler, by one rule (`StreamWords`), and stands in the row as `counts` (decision 74).
A line from before the first episode cannot be named by a row; it is a plain post.

Done when:
- [JVM] SocialTableTest: every kind round-trips; a damaged table is absent and no crash; each row that cannot stand alone is refused with a reason
- [JVM] StreamsModelTest: a broadcast round-trips and its effects have the names a writer types

## P63.02 [U] :engine: The feed, from what is revealed

Builder L. Depends on: P63.01. Files:
- `engine/src/main/kotlin/studio/engine/social/Social.kt`, `SocialFold.kt`
- `engine/src/test/kotlin/studio/engine/social/SocialFeedTest.kt`

One pure fold from revealed lines, tables, the story minute and the player's pins to a `Feed`: posts newest first, each with its comments oldest
first. Lines of finished episodes come first and carry their own episode's table. Likes and followers are the last tally at or before the minute.
A comment whose post is not revealed or is gone is not shown. A line no row names is a plain post. Ties of one minute keep the order of the script.

Contract:
```kotlin
public object Social { public fun feed(state: SessionState, app: AppId): Feed }
```

Done when:
- [JVM] SocialFeedTest: 12 lines in three threads and two episodes give the expected feed; for every prefix of the lines, nothing of a later line
  is in any field of the feed; a feed without a table equals the lines

## P63.03 [U] :engine: A story lives on story time

Builder L. Depends on: P63.02. Files: `engine/src/main/kotlin/studio/engine/social/StoryLife.kt`, `engine/src/test/kotlin/studio/engine/social/StoryLifeTest.kt`

A story is up while `minute < at + minutes`. Then it is an empty ring for one more story day, with the minute it ended and nothing else, not even
in a spoken label. The minute is the revealed clock, else the episode's opening minute, else the minute of the last line. A clock set
back at a change of phone shows what was up at that minute: the rule is the minute alone. An ended story that was not kept has no words, watchers or
comments left in the data. Kept, by the player's pin or by a pin of the story whose source is this line, it stands under
"Kept" for ever. The phone's own clock is never read.

Done when:
- [JVM] StoryLifeTest: up at 08.09, gone at 08.10, the empty ring until 08.10 the next day; posted in episode 1, gone in episode 2 before its first
  line; kept and gone still opens; a clock that goes back shows what was up at that minute, never more than a whole life

## P63.04 [S] :engine: Everybody's page

Builder L. Depends on: P63.02. Files: `engine/src/main/kotlin/studio/engine/social/Accounts.kt`, `engine/src/test/kotlin/studio/engine/social/SocialAccountTest.kt`

What a page says beside the posts: about, picture, followers at this minute. The posts, their number and their days are the feed's own, drawn in P63.16. The
number falls when a post is taken down: a careful player can notice it. A row of the writer opens no page before its owner has said a revealed word.

Done when:
- [JVM] SocialAccountTest: the number of followers at six minutes over two episodes; without a clock none; an account whose first line is not revealed is absent

## P63.05 [U] :engine: Edited, taken down

Builder A. Depends on: P63.02. Files:
- `script/model/src/main/kotlin/studio/script/model/story/Edits.kt`
- `engine/src/main/kotlin/studio/engine/edit/Wording.kt`
- `engine/src/test/kotlin/studio/engine/edit/WordingTest.kt`

The table `edits`: `Edit(item, of)`, the system line that changes and the message it changes. The kind of the system line says how: `msg.edited`
brings new words in its field `text`, `msg.deleted` takes the message down. The fold gives every message the words that stand *now*, the minutes of its
changes and the words before, never a change whose line is not revealed. An unbound `msg.edited` changes the last message of the person it names; if there
is none it stays a visible system line. The same fold serves posts, comments and chat messages (P63.26).

Contract:
```kotlin
@Serializable public data class Edit(val item: Int, val of: Int)
internal data class Wording(val text: String?, val changedAt: StoryInstant?, val before: PersistentList<String>)
```

Done when:
- [JVM] WordingTest: two edits and a deletion of one message at each of five moments; the words a pin holds are the words of the moment it was kept;
  a change bound to a line of another thread is refused with a problem

## P63.06 [S] :engine: Found, unless it is gone

Builder A. Depends on: P63.03, P63.05. Files: `engine/src/main/kotlin/studio/engine/social/SocialSearch.kt`, `engine/src/test/kotlin/studio/engine/social/SocialSearchTest.kt`

Search over captions, comments, tags, writers and the words of a reel, folded like every other search. What is gone and not kept is not found, here or
in the phone's own search, and gives no count. The old words of an edited line are not found; a kept line is found by the words that were kept.

Done when:
- [JVM] SocialSearchTest: the same word before and after an end, an edit and a deletion; the phone search and this one agree on 40 generated cases

## P63.07 [U] :engine: The state of a broadcast

Builder A. Depends on: P63.01. Files: `engine/src/main/kotlin/studio/engine/session/StreamSelector.kt`, `engine/src/test/kotlin/studio/engine/StreamSelectorTest.kt`

`StreamState` of P33.08, derived only from which cued lines are revealed, so it is equal on replay and after a restore. The caption is the beats the
director has revealed and no more. Viewers is the last number the script states, or nothing. What people write in the room are the messages of the app's thread
between the opening and the end. `Ended` holds from the end line until the next scene, or 10 story minutes.

Contract:
```kotlin
sealed interface StreamState { data object None ; data class Live(id, app, viewers, caption, reactions, effect) ; data class Ended(id) }
```

Done when:
- [JVM] StreamSelectorTest: none, live with 0, 1 and 2 beats, a count, an effect, ended; equal after save and load in the middle; two roads, one of them without
  the end line, both end

## P63.08 [U] :script:compiler: Binding a feed

Builder B. Depends on: P63.01, S01's `EpisodeTable`. Files:
- `script/compiler/src/main/kotlin/studio/script/compiler/check/{SocialRules,SocialEvenings}.kt`
- `script/compiler/src/test/kotlin/studio/script/compiler/SocialRulesTest.kt`, `script/compiler/src/test/kotlin/studio/script/compiler/SocialEveningsTest.kt`, `docs/bindings/social.md`

`[[post]]`, `[[story]]`, `[[reel]]`, `[[comment]]`, `[[account]]`, `[[edit]]`. `at` is an ordinary message or event anchor. `lasts = "24h"` or `"90m"`; times of tallies and
watchers are story times. Refused: an anchor that is not a message of a thread whose app has the kind `social`; a comment on something that comes
later; a watcher before the post or after its end; a tally out of order; a story under 30 minutes. Every refusal names the line of the file.

Done when:
- [JVM] one of each kind compiles to the expected table; seven refusals, each with its own words and line; an episode without these blocks
  compiles to the same bytes as before

## P63.09 [U] :script:compiler: Nobody has to know what is gone

Builder B. Depends on: P63.08. Files: `script/compiler/src/main/kotlin/studio/script/compiler/check/SocialFairPlay.kt`, `script/compiler/src/test/kotlin/studio/script/compiler/SocialFairPlayTest.kt`

For every question with an answer in the feed: is there a right answer that is up at the question's latest minute, or that the story itself pinned on
every road before it? If not, `BIND_SOCIAL_GONE` names the question, the story and the minute it ends. A warning says when a story the player has never
been led to (no notice, no line that names it) is the only source of a pin.

Done when:
- [JVM] SocialFairPlayTest: gone by one minute is refused, up by one minute passes; saved by a pin on one road only is refused; saved on every road passes

## P63.10 [S] :script:compiler: Binding a broadcast

Builder B. Depends on: P63.01. Files: `script/compiler/src/main/kotlin/studio/script/compiler/check/StreamRules.kt`, `script/compiler/src/test/kotlin/studio/script/compiler/StreamRulesTest.kt`, `docs/bindings.md`

P33.07 as written: `[[stream]]` with `app`, `open`, `captions`, `effects`, `end`. A count comes only from a line that states a number before the title's word for
viewers, a reaction only from symbols the line quotes, an effect only from the closed set.

Done when:
- [JVM] StreamBindingTest: one opening with a count, a caption with one reaction, a caption on a message refused, an effect outside the set refused

## P63.11 [U] titles: A small title that lives in public

Builder B. Depends on: P63.08, P63.10, P63.19. Files: `titles/_fixtures/p63/**`, `sim/src/test/kotlin/studio/sim/SocialTitleTest.kt`

Two episodes, invented people, dull names. A story at night that is gone by the next episode; a post whose comment is edited and one that is taken down; a reel
with a clock in one frame; a list of who watched; a live room; four questions: a post, a comment before
its words were changed, a frame of the reel as a proof, a name from the watchers.
Every question has a right answer with the story kept and with it lost.

Done when:
- [SIM] 2,000 runs of both episodes end, on every ending, with 0 faults; each of the four questions is answered right and wrong at least 50 times
- [JVM] the robot that never keeps anything reaches the end

## P63.12 [U] docs: A look of our own

Builder C. Files: `docs/book3/social-look.md`, lexicon file of this phase (keys `social.*`, `stream.*`)

The rail of minutes, the caption above the picture, small print in words, the burning ring around an upright card, the page as a diary of days, the clip above its
words, no heart, no speech bubble, no paper plane, no row of round faces, no gradient ring. For each screen: what every known app does there, what ours
does, and why. Colours only from the title's tokens. All strings in English, Hindi and Hinglish.

Done when:
- [DOC] the page answers six screens; an agent who did not draw them names the real app he would mistake each for, and the answer is none
- [JVM] `apps/social/src/test/kotlin/studio/apps/social/SocialWordsTest.kt`: every `social.*` and `stream.*` key exists in three languages

## P63.13 [U] :apps:social: The feed

Builder C. Depends on: P63.02, P63.12, S11's module. Files: `apps/social/src/main/kotlin/studio/apps/social/feed/{FeedScreen,PostCard,MinuteRail}.kt`, `apps/social/src/test/kotlin/studio/apps/social/feed/FeedShotsTest.kt`

A lazy list with stable keys and content types, one for words, one for a picture, one for a clip. Text is measured outside the scroll. A new post does not move
what the player is reading: a quiet mark at the top says that something is there. Days are headings.

Done when:
- [SHOT] FeedShots: empty, one post, mixed, long caption in Hindi; 360 and tall, dark and light, 1.0 and 1.5
- [JVM] `apps/social/src/test/kotlin/studio/apps/social/feed/FeedScrollTest.kt`: a new post while scrolled leaves the first visible post where it was

## P63.14 [U] :apps:social: Rings that burn down

Builder C. Depends on: P63.03, P63.13. Files: `apps/social/src/main/kotlin/studio/apps/social/story/{StoryStrip,BurningRing}.kt`, `apps/social/src/test/kotlin/studio/apps/social/story/StoryStripShotsTest.kt`

Upright cards above the feed. The line around a card is its remaining life; under it the hours in words. Seen ones are thinner. An empty ring stands for one day.
When a story ends while the strip is on screen, the line runs out in 400 ms; with reduced motion it is simply empty.

Done when:
- [SHOT] StoryStripShots: full, half, last hour, just ended, seen, kept; reduced motion
- [JVM] `apps/social/src/test/kotlin/studio/apps/social/story/StoryStripTest.kt`: spoken: "Story by Ann. 3 hours left." and, ended, "Ann's story ended at 08.10."

## P63.15 [U] :apps:social: Inside a story, and keeping it

Builder A. Depends on: P63.14, S02's pins. Files: `apps/social/src/main/kotlin/studio/apps/social/story/{StoryScreen,StoryA11y}.kt`, `apps/social/src/test/kotlin/studio/apps/social/story/StoryScreenTest.kt`

Full height, no timer and no bar that runs: the player may look as long as he wants. Left and right by touch, swipe or key. "Keep" is a word, one touch, felt; the
ring closes. Who watched, when the story is the player's own or the script shows the list. Opening it is an act the script can answer (`Input.Act`).

Done when:
- [JVM] `apps/social/src/test/kotlin/studio/apps/social/story/StoryScreenTest.kt`: keep, leave, end, open again; back returns to the same card; a story that ends while it is open stays open until he leaves, and says so
- [SHOT] StoryScreenShots: picture, words only, kept after its end, watchers

## P63.16 [S] :apps:social: A person's page

Builder A. Depends on: P63.04, P63.13. Files: `apps/social/src/main/kotlin/studio/apps/social/profile/ProfileScreen.kt`, `apps/social/src/test/kotlin/studio/apps/social/profile/ProfileShotsTest.kt`

A diary: a tile with the day, then that day's pictures, so a missing day is something one can see. Kept things on a shelf of their own.

Done when:
- [SHOT] ProfileShotsTest: many days, a gap, nobody, kept shelf
- [JVM] `apps/social/src/test/kotlin/studio/apps/social/profile/PageRowsTest.kt`: a deletion lowers the number of posts by one

## P63.17 [U] :apps:social: Small print

Builder A. Depends on: P63.05, P63.13. Files: `apps/social/src/main/kotlin/studio/apps/social/comments/{PostScreen,SmallPrint}.kt`, `apps/social/src/test/kotlin/studio/apps/social/comments/SmallPrintTest.kt`

The post with its comments, each with its minute. "Edited 23.52" opens the words before, when the story lets them be seen. Taken down: writer and minute, no words. A long
press keeps a comment, a word menu gives the same to a screen reader.

Done when:
- [JVM] `apps/social/src/test/kotlin/studio/apps/social/comments/SmallPrintTest.kt`: 6 states of a comment give 6 labels in three languages; the words of a deleted comment are in no node of the tree unless kept

## P63.18 [U] :apps:social: Reels, one decoder

Builder L. Depends on: P63.13, S04's seam. Files: `apps/social/src/main/kotlin/studio/apps/social/reel/{ReelDeck,ReelPager,ReelStage,ReelPanel}.kt`,
`apps/social/src/test/kotlin/studio/apps/social/reel/{ReelPagerTest,ReelScreenTest,ReelShotsTest}.kt`

The clip above, its words below on paper, never over the picture. One playback in `MAIN`; the next is opened paused in `NEXT` when the page settles, only if two decoders are
permitted, else its poster waits. Leaving closes both. Without video: poster, still strip and words, the same story. It plays once and stands on its
last picture: no loop, it is there to be looked at. With a screen reader or without motion the player starts it.

Done when:
- [JVM] `apps/social/src/test/kotlin/studio/apps/social/reel/ReelPagerTest.kt`: 30 fast swipes never hold more playbacks than permitted (0, 1, 2); the next one is ready before the swipe ends when two are permitted
- [JVM] `apps/social/src/test/kotlin/studio/apps/social/reel/ReelScreenTest.kt`: a touch holds it, the hands come and step, without motion nothing starts by itself, without a player the hands move the stills
- [SHOT] ReelShotsTest: playing, held, strip without a decoder, failed, poster only

## P63.19 [U] :apps:social: One frame, kept

Builder C. Depends on: P63.18, `Target.Moment`. Files: `apps/social/src/main/kotlin/studio/apps/social/reel/ReelDeck.kt`, `engine/src/test/kotlin/studio/engine/social/SocialFrameTest.kt`

Hold still, step by one frame, keep. The pin is named by the clip and its time and shows that frame. As a proof it wins inside the tolerance of the story and loses outside.

Done when:
- [JVM] `engine/src/test/kotlin/studio/engine/social/SocialFrameTest.kt`, `apps/social/src/test/kotlin/studio/apps/social/reel/ReelScreenTest.kt`: one frame inside and one outside the tolerance; the kept frame opens at the same frame after a restore
- [SIM] `sim/src/test/kotlin/studio/sim/SocialTitleTest.kt`: the reel question of `p63` falls to a kept frame

## P63.20 [U] :apps:social: The live room

Builder A. Depends on: P63.07. Files: `apps/social/src/main/kotlin/studio/apps/social/live/{StreamPage,StreamDesk}.kt`, `apps/social/src/test/kotlin/studio/apps/social/live/StreamPageTest.kt`

The page of P33.09: account, live mark, viewers, stage, beats, reactions at one edge, what people write below. The stage is a slot: still or field here, a clip from Phase 64.
There is no pause. When it ends the player is told, and it does not come back.

Done when:
- [JVM] `apps/social/src/test/kotlin/studio/apps/social/live/StreamPageTest.kt`: beats never exceed the revealed ones; comments keep their order and the last one is announced politely, not every one
- [SHOT] StreamPageShots: live with two beats, live without a number, ended, idle

## P63.21 [S] :apps:social: Mounted

Builder B. Depends on: P63.13 to P63.17, S11's `P63Wiring`. Files: `apps/social/src/main/kotlin/studio/apps/social/SocialPlugin.kt`, `app/src/main/kotlin/studio/app/book3/P63Wiring.kt`, `apps/social/src/test/kotlin/studio/apps/social/SocialPluginTest.kt`

App kind `social`. A notice, a pin and a search result open the right post, story or comment. The badge counts new posts and stories, never what is not revealed.

Done when:
- [JVM] `apps/social/src/test/kotlin/studio/apps/social/SocialPluginTest.kt`: five routes; badge at each reveal; an unknown place opens the feed and not a crash
- [BUILD] `:app:assembleDebug` with the module

## P63.22 [U] :apps:social: Without eyes, without sound, without motion

Builder B. Depends on: P63.13 to P63.20. Files: `apps/social/src/test/kotlin/studio/apps/social/SocialA11yTest.kt`

Done when:
- [JVM] `apps/social/src/test/kotlin/studio/apps/social/SocialA11yTest.kt`: A11yAudit on every screen at 1.0, 1.5 and 2.0: 0 findings; reading order feed, post, comment; every gesture has a named action
- [SHOT] every screen with reduced motion equals its end state

## P63.23 [S] :benchmark: Two hundred posts

Builder B. Files: `engine/src/test/kotlin/studio/engine/social/SocialBudgetTest.kt`, `apps/social/src/benchmark/kotlin/studio/apps/social/BenchmarkFeed.kt`

Done when:
- [JVM] 200 posts with 600 comments: median projection under 4 ms, nothing projected when nothing changed
- [DEV] scroll at the chat's frame target on a mid-tier phone

## P63.24 [U] :apps:social: The player's walk

Walked by who built least of it. Through the real interface: see the story at night, do not keep it, sleep, look for it, find the empty ring; again, keep it, use it. Find the edited comment.
Keep the frame. Sit in the live room until it ends.

Done when:
- [JVM] `apps/social/src/test/kotlin/studio/apps/social/SocialWalkTest.kt`: both roads through the interface, their hashes equal to the engine-only runs
- [DOC] a page of what the walker felt, what he misread, and what was changed

## P63.25 [S] docs: The gate

Done when:
- [DOC] `docs/book3/phase-63-report.md`: every line of the exit gate with its number, or honestly open
- [BUILD] S11's gate for the modules of this phase, compared before and after

# The promised message forms

P63.26 to P63.37 stand in `docs/book3/phase-63-forms.md`.
