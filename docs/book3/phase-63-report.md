# Phase 63, the gate

A line is closed only with its number and the test that gave it. Everything else is open and says so. Numbers from the commit named under JOIN on the hand page.

| Exit gate, `phase-63.md` | State | Number, and where it comes from |
|---|---|---|
| A feed of 200 posts under 4 ms | closed | median 1.7 ms of 200 runs with 600 comments and 40 changes, own thread: `engine/src/test/kotlin/studio/engine/social/SocialBudgetTest.kt` |
| … scrolling on a mid-tier phone | open | needs a phone; the benchmark compiles: `apps/social/src/benchmark/kotlin/studio/apps/social/BenchmarkFeed.kt` |
| A story is there a minute before its end, gone at its end, also in the next episode | closed | `engine/src/test/kotlin/studio/engine/social/StoryLifeTest.kt`; taken down earlier: `TakenDownTest.kt` |
| One kept frame of a reel resolves a proof on `p63` | closed | frames 284 to 292 answer, 283 and 293 do not: `sim/src/test/kotlin/studio/sim/SocialTitleTest.kt` |
| Nothing unrevealed in feed, count, search, badge or spoken label | open | feed and counts on every prefix: `SocialFeedTest.kt`; search and badge with P63.06 |
| Without the tables a plain feed; old packs and saves byte for byte | closed | plain feed: `SocialFeedTest.kt`; 11 titles, 65 files compiled at e8a74bea3 with and without this phase, and 12 titles, 70 files with and without the hook of P63.27: 0 differ |
| The look could not be mistaken for a real app, signed by a second agent | open | `docs/book3/social-look.md`; B signs it with the walk (P63.24) |
| Every screen at 360 and tall, dark and light, 1.0 and 1.5, reader, no motion, no sound, no video | closed | 0 findings at 1.0, 1.5 and 2.0: `apps/social/src/test/kotlin/studio/apps/social/SocialA11yTest.kt`, and the recorded pictures; a real reader on a device is not heard yet |

| Exit gate, `phase-63-forms.md` | State | Number, and where it comes from |
|---|---|---|
| A message set for later goes without a tap; the sheet says when it was set | closed | engine: `engine/src/test/kotlin/studio/engine/SetForLaterTest.kt`; from the binding to the pack: `script/compiler/src/test/kotlin/studio/script/compiler/LaterBindingTest.kt`; the sheet: `apps/chat/src/test/kotlin/studio/apps/chat/SetForLaterUiTest.kt` |
| A changed message changes where it stands; what was kept keeps the old words | closed | `engine/src/test/kotlin/studio/engine/social/WordingTest.kt`, 209 tests of `:apps:chat`, `:surfaces` and `:apps:evidence` |
| A word in a paper of 2,000 lines under 4 ms | closed | median 1.2 ms of 200 runs: `engine/src/test/kotlin/studio/engine/find/PaperFindTest.kt` |
| Nothing found can be kept and shown as a proof; a stated number contradicts nothing | open | numbers: `script/compiler/src/test/kotlin/studio/script/compiler/FindRulesTest.kt`; the proof is in work with A |
| Without the four forms the same bytes as before | closed | the same two comparisons, 0 files differ |
